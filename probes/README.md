# Permission-gate probes

These separate debug APKs answer two narrow questions about the installed SystemUI. Neither is part of Prism and neither implements a replacement clock.

- `clockprobe`: declares a plugin service and requests SystemUI's signature permission. Its binder is intentionally empty; the experiment tests discovery and the earlier production/permission gates, not clock rendering.
- `overlayprobe`: requests an unsigned runtime resource overlay for SystemUI's large-clock dimension, using the existing 200 dp value to avoid a visual change if accepted. It has no named overlayable target.

Build and lint:

```sh
./gradlew :clockprobe:assembleDebug :clockprobe:lintDebug :overlayprobe:assembleDebug :overlayprobe:lintDebug
python3 probes/run_package_probes.py --serial DEVICE_SERIAL --evidence-dir /PRIVATE/PATH/probe-evidence --install-and-test
```

The script refuses to overwrite existing probe packages, records raw evidence outside Git, and attempts cleanup in `finally`. Installation/permission denials are expected observations, not script success criteria. Evaluate the recorded outcomes. Interruptions, USB removal or process termination can prevent cleanup; remove only `dev.prism.clockprobe` and `dev.prism.overlayprobe` if necessary. It does not alter secure clock settings or wallpaper.

Observed outcomes and limitations: [live-clock investigation](../docs/research/2026-12-07-live-clock-replacement.md).
