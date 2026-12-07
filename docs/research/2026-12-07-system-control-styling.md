# Coordinating native lock-screen controls with Prism

## Question and boundary

Can the real Pixel fingerprint affordance, bottom shortcuts, and date/weather use colors that coordinate with Prism while preserving Android authentication? Can this be limited to the lock screen, and can those controls use Prism's glass/font treatment?

Acceptance requires a visible difference on the actual locked Pixel, unchanged authentication and actions, and exact restoration of the original theme setting. Static code establishes a candidate; it does not establish a successful device result.

Baseline: Pixel 7 Pro, Android 17/API 37, build `CP3A.261005.002.A1`, security patch 2026-10-05, stock release firmware with locked verified boot. The existing transparent native clock integration is described in [live replacement](2026-12-07-live-clock-replacement.md). This investigation does not change its build guard or authentication boundary.

## Evidence collected

The installed `SystemUIGoogle.apk` has SHA-256 `5261ef842905046295c1f2eb259d5f04a71433a2219f054deacc84e3f05b2b62`. Direct JADX 1.5.7 inspection reused the previously verified artifact and extracted DEX. REA remained unavailable; these are not REA Evidence records. Raw code, APKs, tool logs, and device evidence stay outside Git. No device settings were changed during this static investigation.

| Finding | Status and evidence |
| --- | --- |
| System-wide seed color is a concrete candidate. | **Documented and statically observed.** Installed `ThemeOverlayController.reevaluateSystemTheme` reads `theme_customization_overlay_packages`, parses `android.theme.customization.system_palette` as a color, calls `createOverlays`, and refreshes its neutral, accent, and dynamic overlays. |
| The JSON can preserve other customization choices. | **Statically observed.** The controller's hardware preset initialization starts with the existing JSON and updates palette, accent, source, and style. Its overlay evaluation removes palette/accent/dynamic entries from a local lookup after generating colors; that does not require deleting unrelated persisted JSON. |
| Use `color_source=preset` for a selected color. | **Statically observed.** `handleWallpaperColors` skips its automatic seed replacement when this value is `preset`. Without it, a wallpaper color event can replace the custom seed. |
| Lock-only wallpaper colors do not reliably drive the system palette. | **Static inference.** This build updates the controller's current wallpaper color when `FLAG_SYSTEM` is present; initialization reads the home wallpaper's colors. `onComputeColors` remains useful for wallpaper contrast but is not a demonstrated substitute for a selected system palette. |
| Native date/weather does not use Prism's clock seed. | **Statically observed.** `LockscreenSmartspaceController.updateTextColorFromWallpaper` sends theme attribute `wallpaperTextColor` to its Smartspace views. SystemUI maps this to framework resource `0x01060345`, or `0x01060346` under `Theme.SystemUI.LightWallpaper`. The exact resulting tint must be observed; a coordinated theme need not produce saturated text. |
| Fingerprint color depends on its protection state. | **Statically observed.** The installed `DeviceEntryForegroundViewModel` color mapping uses `android.R.attr.textColorPrimary` with background protection, otherwise `wallpaperTextColorAccent`. That accent maps to `material_dynamic_primary90` normally and `material_dynamic_secondary40` on LightWallpaper. `DeviceEntryBackgroundViewModel` uses the private framework `colorSurfaceHeader` attribute. Expect theme-derived contrast colors, not necessarily the exact clock RGB. |
| Bottom shortcuts have different active/inactive color rules. | **Statically observed.** The installed `KeyguardQuickAffordanceViewBinder` binding coroutine tints inactive glyphs with framework `materialColorShadow` and activated glyphs with `materialColorPrimaryFixedDim`. Background tint is normally `material_grey_100` when inactive and `materialColorTextPrimaryInverseDisableOnly` when activated; another state clears background tint. The activated glyph is a stronger accent candidate than the inactive button. |
| Glass shapes and imported fonts on native controls are not established. | **Unverified.** The traced paths supply colors and drawable states, not an app-controlled text font or shader. Changing Prism's Canvas cannot change those separate SystemUI views. The earlier plugin/overlay denials remain specific to their tested probes, not a universal impossibility claim. |

## Reversible palette trial

The selected candidate is an explicit **system-wide** accent option. This affects other Android surfaces and apps that use dynamic color; it must not be silently enabled with a clock tint. A preference should say this plainly and offer an independent restore action.

Use the already authorized explicit target device. Before writing, privately record the exact original string and whether the setting was absent:

```sh
adb -s DEVICE_SERIAL shell settings --user 0 get secure theme_customization_overlay_packages
```

Parse that JSON, preserving unknown fields. For a purple trial, replace only these keys:

```json
{
  "android.theme.customization.system_palette": "9B65D9",
  "android.theme.customization.accent_color": "9B65D9",
  "android.theme.customization.color_source": "preset",
  "android.theme.customization.theme_style": "TONAL_SPOT"
}
```

This is a patch to the original object, not a replacement of the whole object. RGB is six hexadecimal digits, with opaque input. `VIBRANT` is a second experiment after verifying the first. `TONAL_SPOT` and `VIBRANT` are palette algorithms, so output colors are not exact copies of the seed. Do not change `lock_screen_custom_clock_face`, notification settings, biometric settings, or animation scales for this experiment.

Write the merged JSON as one safely quoted argument to `settings --user 0 put secure theme_customization_overlay_packages`. Verify the readback. Allow theme configuration changes to settle, inspect the awake locked screen, and compare the actual fingerprint/background, inactive and active shortcuts, and date/weather. Verify authentication separately through normal user unlocking. Record elements that stay white or neutral instead of calling the whole lock screen recolored.

Always restore in `finally`: write the exact original raw string, or delete only this setting if it was originally absent. Check exact readback and visual recovery. For an app implementation, save the original durably before the first write; repeated color changes must not replace the backup. Restore only while the current setting is still owned by Prism, preserving a later independent Android theme selection. Keep a private recovery file separate from app data. If another actor changes the theme during testing, stop and reconcile rather than overwriting it.

### Actual Pixel trial

**Observed on device:** the purple TONAL_SPOT patch changed native fingerprint/background and bottom shortcut tints toward purple. The native clock also changed color while temporarily restored for testing. Date/weather remained white/neutral; no font or glass treatment changed. Shortcuts were inspected inactive; activated states and all light-wallpaper cases remain unverified.

Resource lookup with `cmd overlay lookup --user 0 com.android.systemui android:color/RESOURCE` confirmed:

| Resource | Original | Purple | Restored |
| --- | --- | --- | --- |
| system_accent1_100 | #DBE4E6 | #EFDBFF | #DBE4E6 |
| system_accent1_600 | #576062 | #69577C | #576062 |
| system_neutral1_100 | #E4E2E2 | #E7E0E7 | #E4E2E2 |

Exact original setting readback passed, and a later awake screenshot confirmed the original colors returned. An immediate restore screenshot was black during display sleep; that screenshot alone was not counted as visual recovery. An initial probe of an unavailable framework resource stopped before changing the theme; the corrected trial uses the three available resources above.

Prism now offers **Match system accent**, with a system-wide confirmation, and **Restore system accent**. It uses the current clock's primary RGB as a palette seed, not an exact color override. A durable independent backup precedes writes; repeated colors preserve the first baseline, failed writes remain recoverable, and restoration does not overwrite a newer Android theme choice. The actual app Apply/Restore controls were exercised: its exported backup exactly matched the pre-test theme and restoration readback passed. Nothing automatically enables this option when changing clock color. The build guard and USB permission remain required. Restore before uninstalling or clearing data; exported private recovery data should be retained outside app storage.


Decompiler coverage was focused on the installed theme controller, Smartspace controller, fingerprint foreground/background color maps, and shortcut binding coroutine. Coroutine class naming required resolving their containing generated classes. JADX emitted unknown-hierarchy warnings for external/missing DEX dependencies. A broad inner-class enumeration was stopped after it began decompiling unrelated classes; it supplies no conclusion here. No claim relies on that incomplete output.

## Wake flash

The previously observed wake flash still has a plausible separate source: native `ThemeConfig.getAodColor` creates an opaque palette shade, and `DigitalClockTextView.animateDoze` animates from its AOD color to the transparent awake color. A system accent changes that palette's hue, not its alpha. It should not be advertised as a flash fix. The previous `doze_enabled=0` trial did not fix the flash and was rolled back. No new wake-transition setting was changed here.

## Primary sources

Accessed 2026-12-07. Installed firmware supplies the device-specific static observations; upstream documentation supplies the API/design background.

- [AOSP dynamic color](https://source.android.com/docs/core/display/dynamic-color): palette setting and styles, including the system-wide nature of generated colors.
- [WallpaperService.Engine](https://developer.android.com/reference/android/service/wallpaper/WallpaperService.Engine): wallpaper color reporting and lifecycle APIs; not permission to style native authentication controls.
- [AOSP DeviceEntryIconViewBinder](https://android.googlesource.com/platform/frameworks/base/+/e82d9b2cb1ff7937bfd218823d99ca3a64e1572e/packages/SystemUI/src/com/android/systemui/keyguard/ui/binder/DeviceEntryIconViewBinder.kt): upstream foreground/background tint separation, a research lead rather than proof for this Pixel build.

## Independent USB accent recovery

The app keeps its own original string, but clearing/uninstalling it removes that copy. After opting into an accent, export the pending backup from the debug installation to a private path outside the repository:

```sh
python3 tools/accent_recovery.py export --serial DEVICE_SERIAL --file PRIVATE_ACCENT_JSON
python3 tools/accent_recovery.py restore --serial DEVICE_SERIAL --file PRIVATE_ACCENT_JSON
```

Export requires the current setting to match the app's recorded applied value. Restore checks the build and setting key, restores the exact string (or original absence), verifies readback, and refuses an independent newer theme. A later accent change needs a fresh export under a new filename because its applied value changes; export deliberately refuses to overwrite an existing recovery file. The file contains device/build configuration and must stay private. This tool is separate from `clock_recovery.py`; restoring one does not restore the other.
