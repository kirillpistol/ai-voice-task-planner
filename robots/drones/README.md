# GENESIS drone flight summary (v1)

The Android **Robots → Drones** card reads a small offline JSON summary. It neither connects to an aircraft nor sends commands. The built-in example is synthetic.

```json
{"schema_version":1,"profile":"genesis-drone-flight-summary","source":"demo","duration_seconds":742,"battery_start_pct":96,"battery_end_pct":24,"warning_count":1}
```

- `schema_version`: integer 1; `profile`: exactly `genesis-drone-flight-summary`.
- `source`: `demo` for synthetic data or `file` for an unverified summary exported from a log.
- `duration_seconds`: integer 1–86,400. Battery percentages: integers 0–100.
- `warning_count`: integer 0–1,000,000. The original log remains the source for warning details.
- Limit: 4096 bytes. No storage permission, upload, or account linking is needed to open the report while the Robots UI is accessible.
- This version does not accept a vendor's raw flight log. A validated vendor-specific adapter is a separate step.

Future automation starts with app-level reminders and review suggestions. New behaviors should be tested on recorded or synthetic data, versioned, and approved by a person before activation. A report never authorizes or schedules an aircraft command.
