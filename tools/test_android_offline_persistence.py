#!/usr/bin/env python3
"""Exercise the guest calendar UI on a fresh, disconnected CI emulator."""
import re
import subprocess
import time
import xml.etree.ElementTree as ET

PACKAGE = "dem.dev.genesis"
ACTIVITY = f"{PACKAGE}/dem.dev.timeflame.MainActivity"
UI_PATH = "/sdcard/genesis-ci-window.xml"
TITLE = "GenesisOfflinePersistence"


def adb(*args, timeout=20):
    run = subprocess.run(["adb", *args], check=True, capture_output=True,
                         text=True, timeout=timeout)
    return run.stdout.strip()


def ui_nodes():
    # Do not parse a stale dump when the accessibility service is busy.
    adb("shell", "rm", "-f", UI_PATH)
    adb("shell", "uiautomator", "dump", UI_PATH, timeout=15)
    return list(ET.fromstring(adb("exec-out", "cat", UI_PATH)).iter("node"))


def matches(node, *labels):
    return node.get("text") in labels or node.get("content-desc") in labels


def wait_node(label, predicate):
    deadline = time.monotonic() + 55
    visible = []
    while time.monotonic() < deadline:
        try:
            nodes = ui_nodes()
            visible = [node.get("text") for node in nodes if node.get("text")]
            match = next((node for node in nodes if predicate(node)), None)
            if match is not None:
                return match
        except (ET.ParseError, subprocess.SubprocessError):
            pass
        time.sleep(0.5)
    raise AssertionError(f"Did not find {label}. Last visible text: {visible}")


def tap(node):
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.attrib["bounds"]))
    assert x2 > x1 and y2 > y1, node.attrib
    adb("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))


def start():
    output = adb("shell", "am", "start", "-W", "-n", ACTIVITY)
    assert "Status: ok" in output, output


def main():
    assert adb("get-serialno").startswith("emulator-"), "Use a fresh CI emulator only"
    assert adb("shell", "getprop", "ro.kernel.qemu") == "1", "Android emulator required"
    adb("shell", "cmd", "connectivity", "airplane-mode", "enable")
    adb("shell", "svc", "wifi", "disable")
    adb("shell", "svc", "data", "disable")
    assert adb("shell", "settings", "get", "global", "airplane_mode_on") == "1"
    # Scope the smoke test to storage; never change permissions on a real device.
    if int(adb("shell", "getprop", "ro.build.version.sdk")) >= 33:
        adb("shell", "pm", "grant", PACKAGE, "android.permission.POST_NOTIFICATIONS")
    start()
    tap(wait_node("guest sign-in", lambda n: matches(
        n, "Continue without an account", "Продолжить без аккаунта"
    )))
    tap(wait_node("manual task button", lambda n: matches(n, "Type a task", "Ввести задачу")))
    editor = wait_node("task editor", lambda n: n.get("class") == "android.widget.EditText")
    tap(editor)
    adb("shell", "input", "text", TITLE)
    wait_node("typed task", lambda n: n.get("class") == "android.widget.EditText"
              and (n.get("text") or "").strip() == TITLE)
    # Dismiss the soft keyboard if it obscures the form's Create button.
    ime = adb("shell", "dumpsys", "input_method")
    if re.search(r"\bmInputShown=true\b", ime):
        adb("shell", "input", "keyevent", "KEYCODE_BACK")
    tap(wait_node("enabled create button", lambda n: n.get("enabled") == "true"
                  and matches(n, "Create task", "Создать задачу")))
    # The success screen can cover the calendar until the app is relaunched.
    wait_node("save confirmation or task row", lambda n:
              matches(n, "Task created!", "Задача создана!") or
              (n.get("class") != "android.widget.EditText" and matches(n, TITLE)))

    old_pid = adb("shell", "pidof", PACKAGE)
    assert old_pid
    adb("shell", "am", "force-stop", PACKAGE)
    # pidof returns nonzero if the terminated app has no running process.
    assert not adb("shell", f"pidof {PACKAGE} || true")
    start()
    wait_node("persisted task after force-stop", lambda n: matches(n, TITLE))
    assert adb("shell", "settings", "get", "global", "airplane_mode_on") == "1"
    tap(wait_node("return to account", lambda n: matches(
        n, "Back to account calendar", "К календарю аккаунта"
    )))
    tap(wait_node("guest sign-in after returning to login", lambda n: matches(
        n, "Continue without an account", "Продолжить без аккаунта"
    )))
    wait_node("persisted task after calendar mode round trip", lambda n: matches(n, TITLE))
    assert adb("shell", "settings", "get", "global", "airplane_mode_on") == "1"
    print("Guest calendar task survived force-stop and a calendar mode round trip in airplane mode.")


if __name__ == "__main__":
    main()
