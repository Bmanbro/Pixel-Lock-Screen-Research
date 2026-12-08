# Native control artwork and wake transitions

## Scope and device

Continue the stock, locked-bootloader Pixel 7 Pro investigation on Android 17 build CP3A.261005.002.A1. Preserve secure authentication, notifications, native shortcut actions and the home wallpaper. Match native date, temperature and shortcuts to Prism's clock font/color/material; investigate fingerprint appearance and the remaining native-clock transition flash. This is visual composition above SystemUI, not replacement of its security implementation.

The installed SystemUIGoogle.apk SHA256 remains `5261ef842905046295c1f2eb259d5f04a71433a2219f054deacc84e3f05b2b62`. Analysis used direct JADX 1.5.7 because the locally installed REA skill had no connected provider. These are direct APK/device findings, not REA Evidence objects. Private screenshots, videos, application metadata, photo copies and dumps remain outside Git.

## What the device established

- **Observed:** an isolated `TYPE_ACCESSIBILITY_OVERLAY` with `FLAG_NOT_TOUCHABLE | FLAG_NOT_FOCUSABLE` renders above the real native keyguard. A swipe reaches Android; one swipe starting inside the sensor produced Android's native “Press firmly” response. A separate swipe outside the sensor opened the actual PIN screen. No credentials were entered by automation.
- **Observed:** date and weather expose `date`, `weather_text_view`, and smartspace-parent IDs. Fingerprint uses `device_entry_icon_view`. Bottom shortcuts are Compose-backed, long-clickable ImageViews with no resource ID, in the two bottom corners.
- **Observed:** the active/focused keyguard window is `TYPE_SYSTEM`, rooted at `scene_window_root`. The PIN screen includes `element:BouncerContent`, `pinEntry` and `pin_pad_grid`; expanded shade exposes `quick_settings_panel` / `expanded_qs_scroll_view`.
- **Observed:** embedded Android views can report visible while their Compose `ViewFactoryHolder` reports invisible, even on the normal lock screen. Underlying date/sensor children also remain nominally visible behind PIN. Neither leaf visibility nor ancestor visibility alone proves the current scene. Explicit scene/bouncer/shade and active-window gates are required.
- **Observed:** the initial style installed on the user's device correctly changed date/temperature typography, both bottom shortcuts and the outer fingerprint ring. The first image exposed brighter wallpaper reconstruction patches. This was a real defect, not accepted final appearance.
- **Installed-code evidence + pixel measurement:** `LockscreenBehindScrimKt` draws black using `compositeAlpha((int)(aodWallpaperDim *255),51)/255f`. The awake base is exactly 20%; measured screenshot/photo ratios were approximately 0.796–0.799. `DozeScreenBrightness` clears the added ambient factor when doze finishes. The separate WallpaperManager dump reported dim0; that does not include this scene scrim. Artwork therefore attenuates reconstructed backgrounds and matching glyph colors by 0.8 on this guarded build.

## Implementation

`ControlSkinService` is optional and uses Android's ordinary accessibility consent screen. Its manifest does not request gestures, touch exploration, screenshots, key filtering, or motion-event sources. It never invokes native actions or performs authentication; it queries Android’s locked/authenticated state. The window cannot take focus or touch input.

The reader examines only SystemUI nodes after checking the active/focused system window. It reads text only from date/temperature and labels only from the weather condition, verified fingerprint foreground and narrowly located shortcut ImageViews. The notification subtree is not traversed. Unknown shortcut labels are left unchanged. It does not read notification text, PIN fields, passwords, other app text, or persist a screen tree. Controls are hidden when state is unknown, when PIN/shade markers appear, after screen-off/unlock/display changes, when the native transparent setting changes, or when Prism wallpaper is no longer applied. Routine content events atomically replace the visual snapshot without first blanking it; identical snapshots do not repaint. Screen-off/user-present events clear artwork; screen-on revalidates atomically. First paint requires two matching verified layouts, scheduled one frame apart. Window changes synchronously revalidate and atomically replace the snapshot; they no longer blank an unchanged, valid lock-screen layout. An earlier fixed 400/800 ms delay reduced exposure to animation scrims but made the native icons visibly switch to custom icons after wake; user feedback rejected that delay, so it was removed. An additional 50 ms authentication check runs only while artwork is visible and removes it when `isDeviceLocked()` becomes false; `isKeyguardLocked()` alone remains true during parts of unlock. Periodic checks while eligible bound stale-state lifetime; they stop when the screen is off or unlocked. Initial layout acquisition clears stale accessibility cache and retries every 32 ms for at most 1.5 seconds, then returns to the 750 ms steady-state interval. Immediate event-driven scans supersede an existing delayed scan. This addresses an avoidable wait when SystemUI publishes a usable tree after its first window event; it cannot make that tree available before Android publishes it.

The renderer shares clock material rendering, imported typefaces, gradients and opacity. Known weather descriptions receive matching original vector artwork; unsupported/ambiguous conditions retain their native icon. The observed “Clear with periodic clouds, 58°F” maps to partly-cloudy, without inferring sun/moon from time or temperature.

An isolated opaque sensor-disc experiment still allowed the user's normal fingerprint unlock, but the user reported severe flickering/highlight patches in that first combined build. The probe was removed immediately and exact prior accessibility settings restored. Initial artwork blanking on every SystemUI content event caused repeated native/custom switching; missing native 20% dim compensation caused the highlighted patches. Both defects were reproduced and corrected. The subsequent steady-screen recording looked stable, but the user still saw rectangles during opening/unlocking/wake, motivating the authentication checks and wake-layout validation above.

Installed `DeviceEntryIconView` and its binder put state descriptions on child `device_entry_icon_fg`, not parent `device_entry_icon_view`: “Fingerprint sensor”, “Device locked”, or “Unlocked”. The `NONE` drawable retains its prior description and can occur when authenticated, so description alone is insufficient. Full fingerprint artwork requires visible verified foreground metadata AND the service's `isDeviceLocked()` gate. Unknown/locked states preserve the native center with only a matching external ring; “Unlocked” rejects all artwork. This is visual styling, not a new fingerprint/authentication implementation.

## Wake investigation

The native clock's `animateDoze` path interpolates from an opaque AOD palette to the transparent awake seed. It uses normal ValueAnimator timing. `animator_duration_scale=0` was therefore tested as a reversible hypothesis; no system-wide animation preference is retained by Prism.

The first recordings were invalid because native replacement was disabled at baseline. They were discarded as evidence for mitigation. Repeated transparent-clock recordings and later power-button trials are retained privately. Inspecting every decoded power-trial frame showed the native opaque two-line clock during the transition toward sleep with both normal and zero animator scale. Neither recording establishes a fix for all wake paths. The global animator setting was restored exactly to its prior absent value. Do not infer removal of every one-frame flash from a settled screenshot or low-rate contact sheet.

The faster handoff exposed another defect in every-frame inspection: control-sized photo patches appeared above SystemUI’s still-black radial wallpaper reveal. The wake handoff now draws the matching full photo/clock scene behind those controls for 900 ms after the first verified layout, then removes only that backdrop. This avoids depending on a Display OFF/ON callback, which was missed during the first short sleep in one three-cycle recording. Native status/charging/owner information, notifications and unsupported controls can be visually covered during that interval; their Android input behavior is unchanged. The backdrop is subject to the same scene and authentication gates as the controls. This is an intentional visual tradeoff, disclosed before enabling the feature, not synchronization with a private SystemUI animation API.

Separately, Prism's wallpaper now keeps decoded photo/mask data across visibility changes, reloading when file timestamps/lengths change. This removes repeated decode work at wake; it does not by itself suppress native SystemUI glyphs above the wallpaper.

## Wake profiling follow-up

A separate 22-second Perfetto capture used the official `record_android_trace` helper with `sched gfx view wm am binder_driver`, scoped app tracing to Prism and SystemUI, and the installed skill’s pinned Perfetto v59.1 processor. No root or tracing daemon was sideloaded. Private traces and video remain outside Git. Trace health reported zero data-loss/error counts and zero low-memory kills.

The associated video did **not** reproduce the half-second native-control gap, so this trace cannot establish its cause. One Prism `SCREEN_ON` broadcast handler took 127.61 ms, starting 3694.98 ms after trace start; this handler synchronously scans accessibility state. The longest recorded Binder transaction from Prism was 6.77 ms. View drawing peaked at 16.58 ms, SurfaceFlinger composition at 18.09 ms, drawLayers at 2.27 ms, and observed GPU completion at 5.13 ms. Of 24 Prism frames, only 13 had matched actual-frame timeline data; five of those were tagged with App Deadline Missed. These are not a clean-jank or battery result. Moving/batching metadata acquisition off the rendering thread is a research lead, but requires preserving immediate PIN/shade/unlock exclusion and must be tested against a trace that reproduces the delay.

Representative executed queries (load the trace once in a private trace-processor session):

```sql
INCLUDE PERFETTO MODULE android.memory.lmk;
INCLUDE PERFETTO MODULE slices.with_context;
INCLUDE PERFETTO MODULE android.binder;
INCLUDE PERFETTO MODULE android.frames.timeline;
SELECT
  (SELECT COALESCE(SUM(st.value), 0) FROM stats AS st
   WHERE st.severity IN ('data_loss', 'error')) AS data_loss,
  (SELECT COUNT(*) FROM android_lmk_events) AS lmk_kills;
SELECT s.name, s.dur / 1e6 AS ms,
       (s.ts - trace_start()) / 1e6 AS start_ms
FROM thread_slice AS s
WHERE s.process_name = 'dev.prism.lockstudio'
  AND s.is_main_thread = 1 AND s.dur > 2e7
ORDER BY s.dur DESC LIMIT 20;
SELECT a.jank_type, COUNT(*) AS frames
FROM android_frames AS f
JOIN actual_frame_timeline_slice AS a ON a.id = f.actual_frame_timeline_id
WHERE f.process_name = 'dev.prism.lockstudio'
GROUP BY a.jank_type;
```

## Reproduction and rollback

Build the probe and run its explicit dry run first:

```sh
./gradlew :skinprobe:assembleDebug :skinprobe:lintDebug
python3 probes/run_skin_probe.py --serial DEVICE_SERIAL --evidence-dir /PRIVATE/NEW_DIRECTORY
python3 probes/run_skin_probe.py --serial DEVICE_SERIAL --evidence-dir /PRIVATE/NEW_DIRECTORY --install-and-test
```

The probe requires the tested model/build, refuses an existing package, saves the exact accessibility settings before enabling itself, and restores them and uninstalls in `finally`. It records metadata only. Interrupted USB/process execution can prevent cleanup; use its private recovery file, and remove only `dev.prism.skinprobe`. Successful registration alone is not proof of rendering or authentication compatibility.

For the feature: apply Prism lock-only wallpaper, enable its clock, choose **Match lock screen controls**, read the disclosure, then enable **Prism control styling** in Android Accessibility settings. **Show original controls** immediately disables drawing; Android Accessibility settings revokes the service permission. No RRO, root, bootloader or authentication setting is changed. Restore the Pixel clock before reinstalling, instrumentation, force-stop, clear-data or removal, as in the existing recovery instructions.

## Boundaries and further validation

AOD rendering, arbitrary Android builds, additional wallpaper dimming sources, all locales/shortcut labels, notifications/media transitions, prolonged battery impact and every biometric failure/lockout transition require separate validation. The authentication poll has not had a long-duration battery test. Do not broaden the build guard from documentation alone. A button's original Android action remains authoritative; unknown labels must never be replaced with a misleading icon.

## Validation status

Build/lint, 11 JVM tests, 35 passing physical-device tests (one optional model test skipped), six host tests and probe syntax/dry run passed. The live screenshot shows matching date/weather, fingerprint and both shortcut icons on the user's unchanged photo. Awake recordings no longer show the initial constant content-event flicker. Final wake/unlock appearance and fingerprint confirmation are recorded in [testing](../testing.md); transition mitigation must not be described as a complete native-clock-flash fix. The user confirmed the themed fingerprint still unlocked successfully; the earlier fixed-delay build exposed native icons for about a second before custom icons appeared, prompting the final layout-driven handoff. A three-cycle recording of the first faster build also exposed a second 36–53 ms native-icon gap after the wake animation; atomic window revalidation addresses that unnecessary clear/redraw path. In the final faster-retry build, a 259-frame, three-cycle recording showed no bright control-sized photo islands. The first wake after setup still exposed native controls for approximately 609 ms (601 ms before the retry change); the two following wakes had no native-icon interval identified in the decoded frames. A separate repeat-wake recording (254 decoded frames) reproduced about 515 ms of native controls on one wake, so this is not exclusively a first-after-setup defect. This small comparison does not prove causality or a universal zero-frame handoff. Native doze clock digits remained visible toward sleep. The installed APK hash matched the tested artifact, the temporary probe was absent, the original animation-scale setting was restored, and the home wallpaper component remained unchanged.

## Primary sources

Accessed 2026-12-07; installed code/device observations above determine applicability.

- [WindowManager.LayoutParams](https://developer.android.com/reference/android/view/WindowManager.LayoutParams): non-touchable trusted accessibility overlay pass-through and focus flags.
- [AccessibilityService](https://developer.android.com/reference/android/accessibilityservice/AccessibilityService): windows, cache invalidation and service events. `onMotionEvent` sources can intercept input; Prism does not register them.
- [ValueAnimator duration scale](https://developer.android.com/reference/android/animation/ValueAnimator#getDurationScale()): scale 0 ends animations immediately, but does not establish first-frame ordering.
- [Runtime resource overlay policies](https://source.android.com/docs/core/runtime/rros): target/overlayable constraints. The installed SystemUI APK exposes no named overlayable targets in aapt2 output.
- [OverlayManagerService](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/services/core/java/com/android/server/om/OverlayManagerService.java): upstream service-side rejection of fabricated overlays from shell UID. Shizuku's shell identity does not supply evidence of a bypass; this upstream claim is separate from installed Pixel verification.
- [WallpaperManager source](https://android.googlesource.com/platform/frameworks/base/+/HEAD/core/java/android/app/WallpaperManager.java): wallpaper dim getter is hidden/SystemApi, not a public SDK integration for Prism.

- [KeyguardManager](https://developer.android.com/reference/android/app/KeyguardManager#isDeviceLocked()): distinguishes authentication-required device state from the keyguard still showing during dismissal.
