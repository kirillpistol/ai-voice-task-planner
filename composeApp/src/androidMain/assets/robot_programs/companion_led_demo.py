"""Simulator only. No robot, actuator, or GPIO access."""

steps = ("idle", "greeting", "idle")

if __name__ == "__main__":
    for tick, state in enumerate(steps, start=1):
        print(f"{tick}: simulated LED = {state}")
