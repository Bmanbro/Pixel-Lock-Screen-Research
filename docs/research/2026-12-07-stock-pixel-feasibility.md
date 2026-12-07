# Stock Pixel 7 Pro: layered lock screen investigation

> Historical first milestone. The later [live-clock investigation](2026-12-07-live-clock-replacement.md) supersedes the initial feasibility conclusions: a transparent native clock plus live wallpaper now works on the tested build. The baseline below remains useful; statements about unchanged settings and uninspected loader code describe the earlier stage only.

## Request and acceptance criteria

Explore iPhone-inspired translucent clock lettering, a subject in front of the clock, and glass icon buttons, using the supplied reference as design inspiration. Keep stock Android: no root, bootloader changes, firmware flashing, or disabled authentication.

First milestone: build and install an honest, reversible prototype, demonstrate compositing on the Pixel, test supported app flows, and document the boundary between an app preview and the real secure lock screen. A successful app screenshot is not evidence of system clock replacement.

## Observed device baseline

Read over the user-authorized USB connection on 2026-12-07. Serial omitted.

| Field | Observed value |
| --- | --- |
| Model / product | Pixel 7 Pro / `cheetah` |
| Android / API | 17 / 37 |
| Build | `CP3A.261005.002.A1` |
| Security patch | 2026-10-05 |
| Build type / debuggable | `user` / `0` |
| Bootloader locked / verified boot | `1` / `green` |
| Display | 1440 × 3120; physical density 560, override density 476 |
| SystemUI / Pixel Wallpaper app | Both report version 17 |
| Double-line clock setting | `lockscreen_use_double_line_clock=1` |
| Always-on display setting | `doze_always_on=0` |
| SystemUI plugin permission | `com.android.systemui.permission.PLUGIN: prot=signature` |

Locked/green boot and a non-debuggable user build are consistent with a stock configuration. No separate root probe was needed or performed. No secure settings have been changed by the investigation.

## Findings and decision

| Approach | Evidence / status | Decision |
| --- | --- | --- |
| Built-in clock and shortcut picker | **Documented:** Google exposes preset clock styles, color, size and predefined shortcuts. Specific selectable presets on this build still need UI inspection. | Useful for the actual daily lock screen, but not evidence of arbitrary clock-font or subject-depth support. |
| Third-party SystemUI clock plugin | **Documented:** AOSP describes a clock provider interface and platform restrictions. **Observed:** this Pixel defines the plugin permission as signature-protected and is non-debuggable. Exact proprietary Android 17 loading logic was not inspected. | No supported third-party plugin installation path established. Do not spoof permissions or write unsupported clock IDs. |
| Live wallpaper | **Documented:** Android supplies a wallpaper surface and a system confirmation UI. **Inferred:** own background/clock/foreground compositing is possible, but cannot reorder the system clock inside that surface. | Implement a selectable experiment, defaulting to artwork only. Clearly label potential duplicate clocks; retain system-owned shortcuts/authentication. |
| Activity shown while locked | **Documented:** `setShowWhenLocked` can show an app above keyguard; `requestDismissKeyguard` delegates authentication to Android. | Implement explicit preview mode with gated alarm and camera actions. It is not a replacement keyguard and does not auto-launch on every wake. |
| Accessibility overlay / full-screen notification tricks | **Documented:** background activity launches are restricted. Neither API grants a general replacement-lock-screen contract. | Do not add broad accessibility or notification access for this cosmetic prototype. |
| Root / modified SystemUI / custom ROM | Outside the user's chosen scope. | Excluded. |

## Prototype design

Prism uses one Canvas compositor for the editor, preview activity and wallpaper service:

1. Center-cropped photo or original layered mountain artwork.
2. Current local time and date. Glass mode clips a shifted photo texture into glyphs, adds translucent color and edge highlights; outline and solid modes offer more legible alternatives.
3. The same photo crop with an alpha mask, or the sample mountain foreground, above the clock.
4. Native preview buttons above the rendered scene. These are real app controls, not interactive wallpaper icons.

Clock controls include three finishes, three type treatments, four colors, size, vertical position, and 12/24-hour time. This is a glass-inspired approximation, not Apple's rendering implementation. The subject mask is manually painted; automatic segmentation is a future investigation.

Imports use the system document picker. Images are decoded off the UI thread, oriented by ImageDecoder, bounded to a 1600-pixel longest edge, and copied to private app storage. There is no Internet, storage, accessibility, notification-listener or camera permission. Backups are disabled. Alarm and camera shortcuts invoke their apps only after a successful unlock request when keyguard is active.

The wallpaper clock is off by default. When enabled, it is drawn in wallpaper preview and while keyguard is showing. The renderer updates at minute boundaries and stops scheduling when hidden. This design has no second hand, wake lock, always-running foreground service or automatic wake receiver. Battery improvement is an intent, not a measured result.

## Reproduction and rollback

- Build/test instructions: [testing.md](../testing.md).
- Install the debug APK, open **Prism**, then **Open preview**.
- Compare Glass, Outline and Solid, the type styles, size/position, and the depth switch.
- Import a chosen photo, use **Paint subject**, mark the foreground, and save. Reopen preview to inspect the occlusion.
- For lock testing, open preview explicitly, turn the display off and on, then inspect whether Android still reports keyguard locked/occluded. Cancel an unlock request to verify that a protected shortcut does not launch.
- **Close preview** returns to the editor if unlocked. If locked, it removes the preview task so Android can show its normal lock screen. The system Back callback uses the same route.
- **Preview live wallpaper** opens Android's confirmation UI. Do not press Apply during baseline testing. To undo a user-applied wallpaper later, use Wallpaper & style and select the user's previous wallpaper; do not assume the old wallpaper image can be extracted by this app.
- Uninstalling `dev.prism.lockstudio` removes the prototype and its imported photo/mask. If active as wallpaper, select a replacement wallpaper before uninstalling.

Never commit private photos, captured notifications, raw system logs, device serials or traces. Test results and limitations are recorded separately from hypotheses in [testing.md](../testing.md).

## Primary sources

Accessed 2026-12-07; recheck for the target OS build before expanding the implementation.

- [Google: customize the Pixel lock screen](https://support.google.com/pixelphone/answer/16520562?hl=en) — preset clocks, shortcuts and model-specific AOD limits.
- [Android: WallpaperService.Engine](https://developer.android.com/reference/android/service/wallpaper/WallpaperService.Engine) — rendering surface and visibility lifecycle.
- [Android: WallpaperManager](https://developer.android.com/reference/android/app/WallpaperManager) — live wallpaper preview and lock/system wallpaper flags.
- [Android: KeyguardManager](https://developer.android.com/reference/android/app/KeyguardManager) — secure unlock callbacks and show-when-locked behavior.
- [Android: activity launch restrictions](https://developer.android.com/guide/components/activities/secure-bal) — background launch boundaries.
- [AOSP: clock plugins](https://android.googlesource.com/platform/frameworks/base/+/master/packages/SystemUI/docs/clock-plugins.md) — partner clock integration; this moving branch is not proof of Pixel 17 implementation.
- [AOSP Android 16 QPR2: plugin restrictions](https://android.googlesource.com/platform/frameworks/base/+/android16-qpr2-release/packages/SystemUI/docs/plugins.md) — platform signature/debuggable requirements; corroborated partially by this device's permission metadata, not treated as an exact Android 17 source match.
- [AGP 8.11 compatibility](https://developer.android.com/build/releases/agp-8-11-0-release-notes) — JDK 17, Gradle 8.13 and compile API 36. Running an API-36-targeted app on API 37 is an explicit test case here.
