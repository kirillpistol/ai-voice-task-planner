"""Simulator only. All status readings below are synthetic."""

samples = (("ready", 82), ("ready", 81), ("resting", 80))

if __name__ == "__main__":
    for mode, battery in samples:
        print(f"mode={mode} synthetic_battery={battery}%")
