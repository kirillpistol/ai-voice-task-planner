"""GENESIS x Unitree Go2 EDU telemetry pilot. Read-only; no motion or firmware API."""

from argparse import ArgumentParser
from contextlib import redirect_stdout
from datetime import datetime, timezone
import json
import math
import re
import sys
from types import SimpleNamespace


def telemetry(sample, source):
    voltage, current = float(sample.power_v), float(sample.power_a)
    if not math.isfinite(voltage) or not math.isfinite(current) or voltage < 0:
        raise ValueError("Invalid power telemetry")
    return {
        "schema_version": 1,
        "profile": "unitree-go2-edu",
        "source": source,
        "power": {"voltage_v": voltage, "current_a": current},
    }


def read_once(subscriber, timeout):
    subscriber.Init()
    try:
        sample = subscriber.Read(timeout)
        if sample is None:
            raise TimeoutError("No Go2 telemetry received before the timeout")
        result = telemetry(sample, "device")
        result["captured_at"] = datetime.now(timezone.utc).isoformat()
        return result
    finally:
        subscriber.Close()


def go2_status(interface, timeout):
    from unitree_sdk2py.core.channel import ChannelFactoryInitialize, ChannelSubscriber
    from unitree_sdk2py.idl.unitree_go.msg.dds_ import LowState_

    ChannelFactoryInitialize(0, interface)
    return read_once(ChannelSubscriber("rt/lowstate", LowState_), timeout)


def main(argv=None):
    parser = ArgumentParser(description=__doc__)
    source = parser.add_mutually_exclusive_group(required=True)
    source.add_argument("--demo", action="store_true", help="Use synthetic data; no SDK or network")
    source.add_argument("--interface", metavar="NAME", help="Explicit interface on the approved robot LAN")
    parser.add_argument("--timeout", type=float, default=3.0, metavar="SECONDS")
    args = parser.parse_args(argv)
    if not 0.1 <= args.timeout <= 15:
        parser.error("--timeout must be between 0.1 and 15 seconds")
    if args.interface and not re.fullmatch(r"[A-Za-z0-9][A-Za-z0-9_.-]{0,62}", args.interface):
        parser.error("Use a valid local interface name")
    try:
        if args.demo:
            status = telemetry(SimpleNamespace(power_v=28.1, power_a=1.2), "demo")
        else:
            with redirect_stdout(sys.stderr):
                status = go2_status(args.interface, args.timeout)
    except ImportError:
        print("The official Unitree Python SDK2 is required for device mode.", file=sys.stderr)
        return 2
    except (TimeoutError, ValueError) as error:
        print(error, file=sys.stderr)
        return 1
    except Exception as error:
        print(f"Unitree SDK unavailable: {type(error).__name__}", file=sys.stderr)
        return 1
    print(json.dumps(status, allow_nan=False))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
