# Live visible clock replacement without root

## Result and scope

On Pixel 7 Pro build `CP3A.261005.002.A1` (Android 17 / API 37), the default SystemUI clock accepts a fully transparent `seedColor`. Prism uses that property to hide the stock clock glyphs and renders its own current-time glass/depth clock in a lock-screen-only live wallpaper. Android's real keyguard, fingerprint control, date/weather and shortcut controls remain above it. No preview activity needs to stay open.

This is a replacement of the **visible clock**, not a newly installed SystemUI clock provider or a replacement authentication screen. The previous note's blanket statement that a live wallpaper cannot remove the stock clock was too broad: the wallpaper cannot do so by itself, but this separately verified secure-setting change makes the combination work.

Compatibility is deliberately limited in code to the tested model/build and `DEFAULT` clock. This is an undocumented firmware behavior, not a promised Android API. AOD replacement, arbitrary native shortcut icons, notification-dependent clock repositioning and other builds are not established by this result.

## Evidence and method

All observations below were made on the connected phone. Raw APKs, decompiled output, screenshots, full logs and serial numbers remain outside Git.

- Pulled the installed `SystemUIGoogle.apk`, SHA-256 `5261ef842905046295c1f2eb259d5f04a71433a2219f054deacc84e3f05b2b62`.
- Inspected its DEX with JADX 1.5.7. The release ZIP was checked against upstream's SHA-256 `1755e4242ade71a077438723689f404079592ec7764a3a0572f98fef94ebcbf3`.
- **Static inference:** `ClockSettings.fromJson` accepts `seedColor`; `DefaultClockProvider` passes it to `ThemeConfig`; `ThemeConfig.getDefaultColor` returns the integer without forcing opacity; `FlexClockTextViewController` passes that color to `DigitalClockTextView.updateColor` and its paint. This suggested testing alpha zero. Static analysis alone did not prove runtime rendering.
- **Observed:** changed only `seedColor` to integer `0`, preserving the other JSON fields, then slept/woke the phone. The clock vanished while status bar, date/weather, fingerprint and shortcuts remained. `dumpsys power` reported `Awake`; keyguard reported `showing=true`, `occluded=false`. The original JSON was restored exactly after each exploratory trial; SystemUI's PID stayed unchanged.
- An earlier screenshot caught the screen dimming and was not accepted as proof. The controlled wake test resolved that ambiguity.
- **Observed:** Prism was applied through Android's picker to **Lock screen**, while the home screen retained `ImageWallpaper`. With Prism's replacement mode enabled, its own glass digits and foreground mountain rendered on the unoccluded keyguard after the editor was closed and the phone slept/woke.
- **Observed:** the app's Restore Pixel clock action returned the exact original JSON; replacement was then enabled again. A private independent recovery file was also saved outside the app.
- **Observed:** digits advanced from 6:11 to 6:12 on the awake, unoccluded lock screen. Killing only Prism’s process once caused Android to restart it with a new PID; the clock returned at the current time. Reboot and force-stop recovery were not tested.
- **Observed:** disabling the double-line native layout still hid the native clock; Android's date/weather moved to its compact layout. The original double-line preference was restored afterward.

REA was unavailable in this session (doctor reported configuration drift and no usable JADX MCP). These are direct ADB/JADX observations, not REA Evidence records. No global REA configuration was changed.

## Wake transition limitation

The user confirmed normal unlocking, unchanged home wallpaper and return to Prism, but observed a brief stock-clock flash between black screen and the awake lock screen. This remains a known transition defect, not a fully seamless replacement.

Additional installed-code inspection shows `ThemeConfig.getAodColor` generates an opaque palette shade rather than preserving the seed alpha. `DigitalClockTextView.animateDoze` interpolates between that AOD color and the transparent lock-screen color. This is a plausible explanation for the flash. A subsequent wake-transition recording reproduced native two-line digits briefly appearing before the Prism wallpaper became visible; this verifies the artifact, though it does not isolate its complete internal cause. AOD itself was already disabled; doze transition code can still be relevant. A reversible `doze_enabled=0` trial still showed the flash. Its original absent setting was restored and verified. No system-wide animation preference was changed to hide the defect.

## Other paths actually tested

| Test | Observed result and interpretation |
| --- | --- |
| Shell-fabricated SystemUI overlay | `cmd overlay fabricate` rejected shell with “must be root.” This specific route was unavailable. |
| Ordinary APK resource overlay without a named target | Installation rejected: different signing certificates and missing `android:targetName`. This is evidence for this probe, not proof about every possible overlay configuration. |
| Third-party clock service discovery | The dedicated probe APK installed and its action was discoverable; SystemUI's clock log explicitly rejected the component on a production build. |
| Grant SystemUI plugin permission using ADB | Rejected as “not a changeable permission type.” The installed loader checks both production eligibility and plugin permission. |
| `run-as com.android.systemui` | Rejected because SystemUI is not debuggable. |
| SystemUI clock options content provider | No provider found at the tested URI. |
| Invalid clock ID | Static analysis showed fallback to the default clock; not live-tested and not used. |

The plugin probe deliberately implements only a service declaration, not a functioning clock provider: it tests the earlier loading/permission gate. Both probe packages were removed after testing. Native clock size resource remained 200 dp and SystemUI's PID stayed unchanged. See `probes/README.md` for reproduction.

## Implementation and recovery

`ClockReplacement` saves the exact original value durably before changing Android. Repeated enable calls preserve that original. Restore checks whether Android still has our applied value; if a user chose a different clock afterward, Prism preserves the newer choice. Permission failures keep the backup available for retry. The app requires an applied Prism lock-screen wallpaper and the explicit ADB grant before enabling replacement.

The wallpaper draws the clock only in its preview or while keyguard is locked. Replacement mode omits Prism's own date because Android already draws it. Updates use minute boundaries and time/time-zone/visibility events; no wake lock or continuous render loop is added. Both native clock sizes use the transparent-color path on the tested build.

Wallpaper lifecycle callbacks and editor resume reconcile the saved state when the wallpaper or native clock changes. This is **best-effort recovery**, not an uninstall hook: force-stop, clear-data, uninstall, or an OS fallback can prevent application code from running. Restore the Pixel clock **before** those actions. Keep the independent USB recovery file. A normal process restart and force-stop are different operations; do not infer one from the other.

Instrumentation or reinstalling an active wallpaper app can make Android revert to its image wallpaper; that occurred during this session before replacement was enabled. Run device tests before applying the final wallpaper, or restore first. Reapply after testing. The launcher wallpaper remained the original image component.

## Setup

Build and install the APK, then use an explicitly selected, authorized device:

```sh
python3 tools/clock_recovery.py backup --serial DEVICE_SERIAL --file /PRIVATE/PATH/prism-clock.json
adb -s DEVICE_SERIAL shell pm grant dev.prism.lockstudio android.permission.WRITE_SECURE_SETTINGS
```

Open Prism → **Apply live wallpaper** → **Set wallpaper** → **Lock screen**. Return to Prism and select **Use Prism clock**. Close the editor and sleep/wake the phone. Style, type, tint, size, position and photo-mask controls change the live wallpaper.

`WRITE_SECURE_SETTINGS` is a broad development permission. Prism's code writes only `lock_screen_custom_clock_face`. The manifest's one scoped `ProtectedPermissions` lint exception documents the intentional ADB grant; the grant succeeded on this Pixel. This is not a permission request that a normal app dialog can grant.

## Restore

Use **Restore Pixel clock** before removing Prism, clearing its data or force-stopping it. Wallpaper restoration is separate: select the previous image in Wallpaper & style; the lock-only setup leaves the home wallpaper intact.

If the app cannot run:

```sh
python3 tools/clock_recovery.py restore --serial DEVICE_SERIAL --file /PRIVATE/PATH/prism-clock.json
```

The tool verifies the build, setting name and expected transparent transformation before restoring, and refuses to overwrite an independently changed clock choice. Reopen Prism afterward to reconcile its local state. Do not delete the backup or revoke the permission until restoration is confirmed.

## Sources

Accessed 2026-12-07. Installed firmware is the authority for device-specific claims above.

- [WallpaperManager](https://developer.android.com/reference/android/app/WallpaperManager): system picker and separate lock/home wallpaper queries. The app declares the wallpaper-service visibility query.
- [WallpaperService.Engine](https://developer.android.com/reference/android/service/wallpaper/WallpaperService.Engine): visibility, surface and wallpaper-flag lifecycle.
- [JADX 1.5.7 release](https://github.com/skylot/jadx/releases/tag/v1.5.7): decompiler provenance.
- [PixelLockScreenEvolved](https://github.com/MrxSiN/PixelLockScreenEvolved): a research lead for newer SystemUI clock internals; its root-dependent implementation was not installed or copied.
