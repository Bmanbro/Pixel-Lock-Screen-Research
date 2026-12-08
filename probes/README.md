# Permission-gate probes

These separate debug APKs investigate narrow questions about the installed SystemUI. Neither is part of Prism and neither implements a replacement clock.

- `clockprobe`: declares a plugin service and requests SystemUI's signature permission. Its binder is intentionally empty; the experiment tests discovery and the earlier production/permission gates, not clock rendering.
- `overlayprobe`: requests an unsigned runtime resource overlay for SystemUI's large-clock dimension, using the existing 200 dp value to avoid a visual change if accepted. It has no named overlayable target.

Build and lint:

```sh
./gradlew :clockprobe:assembleDebug :clockprobe:lintDebug :overlayprobe:assembleDebug :overlayprobe:lintDebug
python3 probes/run_package_probes.py --serial DEVICE_SERIAL --evidence-dir /PRIVATE/PATH/probe-evidence --install-and-test
```

The script refuses to overwrite existing probe packages, records raw evidence outside Git, and attempts cleanup in `finally`. Installation/permission denials are expected observations, not script success criteria. Evaluate the recorded outcomes. Interruptions, USB removal or process termination can prevent cleanup; remove only `dev.prism.clockprobe` and `dev.prism.overlayprobe` if necessary. It does not alter secure clock settings or wallpaper.

Observed outcomes and limitations: [live-clock investigation](../docs/research/2026-12-07-live-clock-replacement.md).

## Native keyguard layer probe

`skinprobe` tests a non-touchable accessibility artwork layer above secure keyguard, and records SystemUI IDs/classes/bounds only. It is separate from Prism and never authenticates or performs node actions.

```sh
./gradlew :skinprobe:assembleDebug :skinprobe:lintDebug
python3 probes/run_skin_probe.py --serial DEVICE_SERIAL --evidence-dir /PRIVATE/NEW_DIRECTORY
python3 probes/run_skin_probe.py --serial DEVICE_SERIAL --evidence-dir /PRIVATE/NEW_DIRECTORY --install-and-test
```

The first command is a dry run. The opted-in helper checks the tested Pixel model/build, refuses an existing probe package, saves exact accessibility settings, installs/enables the probe, sleeps/wakes the phone, saves metadata outside Git, then restores settings and removes the probe in `finally`. If interrupted, recover from the private `accessibility-backup.json` and remove only `dev.prism.skinprobe`. Never run it during another accessibility-setting experiment. The optional `ProbeStart` boolean `sensorTrial` is a manual opaque fingerprint-disc experiment; normal helper runs leave it off. Actual authentication and appearance require human verification. See [observations and limitations](../docs/research/2026-12-07-native-control-skins.md).
