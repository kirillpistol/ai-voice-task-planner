# GENESIS / Unitree integration pilot

This is an independent integration prototype, not an official Unitree partnership.

## Go2 EDU: read-only power telemetry

The downloadable Python program is [unitree_go2_telemetry.py](../../composeApp/src/androidMain/assets/robot_programs/unitree_go2_telemetry.py). It returns one JSON snapshot (voltage and current), does not issue motion commands, upload software to the robot, or change firmware. Battery percentage is not inferred from voltage.

- Run `python3 unitree_go2_telemetry.py --demo` on a computer to see synthetic output without hardware, cloud, or SDK.
- Device mode: use an authorized Go2 EDU on its local network and install the [official Unitree Python SDK2](https://github.com/unitreerobotics/unitree_sdk2_python) on the connected computer. Follow [Unitree's developer setup](https://support.unitree.com/home/en/developer/Quick_start), then run `python3 unitree_go2_telemetry.py --interface YOUR_INTERFACE`. The app exports the script; Android does not run it.
- To test phone display without a network bridge: write a JSON report to a file (for example `python3 unitree_go2_telemetry.py --demo > go2-demo.json`, or run in device mode on authorized hardware and save its standard output). Transfer the file to your phone, open **Robots → Robot dogs → Unitree Go2 EDU → Open JSON report**, and select it. GENESIS displays a static report, not a verified live connection.
- Device compatibility is pending validation on a physical Go2 EDU. The local demo and the mocked subscriber are not hardware certification.

The JSON output has `schema_version`, `profile`, `source` (`demo` or `device`), and `power` with volt and ampere fields. Device reports also include the capture time in UTC. A future paired GENESIS companion can consume this format without bundling the SDK into Android. It should report stale/offline states and never execute arbitrary downloaded scripts.

## Proposed support matrix

| Model | Initial program | Status |
| --- | --- | --- |
| [Go2 EDU](https://www.unitree.com/go2/) | Power snapshot | Demo and test fixture; physical verification pending |
| Go2 Air / Pro | No hardware package yet | Do not assume SDK parity with EDU; confirm with vendor |
| Go2-W / B2 / B2-W | Model-specific diagnostics | Planned, not packaged or tested |
| G1 / H1-2 / R1 | Model-specific diagnostics | Planned; separate SDK message profiles and hardware validation required |

Model message families differ; see [Unitree's official simulator documentation](https://github.com/unitreerobotics/unitree_mujoco). Promote each package only after the hardware/firmware combination and installed SDK revision are recorded.

## Partnership demo

Show the Android catalog, export the Go2 program, run a synthetic snapshot, and then repeat with read-only telemetry on a supported test unit. Ask Unitree to confirm supported SDK revisions and editions, and provide access to a development unit or a supervised compatibility session. No vendor communication or endorsement is implied by this repository.
