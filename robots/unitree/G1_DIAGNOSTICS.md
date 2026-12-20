# Unitree G1 EDU diagnostics in GENESIS

Use **Robots → Humanoid robots → Unitree G1 EDU**. The first release is offline and reads only GENESIS JSON reports of at most 4096 bytes; it does not connect to a robot or send commands.

```json
{"schema_version":1,"profile":"unitree-g1-edu-diagnostics","source":"demo","battery_pct":83,"max_joint_temperature_c":57.5,"warnings":["joint_overtemperature"]}
```

The example is synthetic. External summaries use `"source":"file"` and are displayed as unverified. Maximum joint motor temperature is in Celsius. Warnings are producer-reported codes, not inferred from temperature. `joint_overtemperature` enables an optional editable calendar task draft. Opening the draft neither saves a task nor uploads the report. Only confirming the task in the calendar saves the localized text using the existing calendar path. Demo task text is labeled as demo.

Live read-only ingestion is not implemented. Verify supported hardware and firmware against Unitree's documentation before adding an SDK adapter.
