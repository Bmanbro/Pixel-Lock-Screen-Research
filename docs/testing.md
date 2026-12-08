# Prism validation

## Native control styling — current acceptance

- App/debug instrumentation APKs, Android lint and 11 JVM tests passed; the separate `skinprobe` APK build/lint passed.
- Latest physical Pixel suite: **35 passed, 1 skipped** (36 reported by JUnit; the optional actual photo-model test had no private fixture). Six host recovery tests passed. New tests cover safe reader allowlists, PIN/shade rejection, sensor-state labels, conservative weather mapping, dimmed patch equality, visual snapshot equality, rendering and photo-cache invalidation.
- Native date/temperature, the observed partly-cloudy weather symbol, fingerprint artwork and both Now Playing/Wallet icons visibly rendered on the user's live stock keyguard. Original photo/mask/style retained; Android still reports separate ImageWallpaper home and Prism lock components.
- Initial device feedback exposed repeated blank/redraw flicker and bright rectangular patches. Routine content updates now preserve identical frames; the renderer matches the installed keyguard's 20% black wallpaper scrim. A subsequent private recording showed stable awake controls. Later user feedback still identified wake/unlock artifacts, so authenticated-state removal was added. A fixed wake settling delay then exposed native icons for roughly a second; user feedback prompted its replacement with two matching verified layouts one frame apart. Every-frame review then exposed bright control-sized photo patches above Android’s black wallpaper reveal. A 900 ms matching full-scene handoff removed those rectangular islands in a later three-cycle recording, but native icons still appeared before the first verified layout (the user also confirmed remaining delay). Acquisition now retries at 32 ms for at most 1.5 seconds, instead of waiting for the 750 ms steady-state interval. The final three-cycle recording (259 decoded frames) still showed about 0.61 s of native controls on the first wake after setup; the next two wakes showed no native-icon interval in the recorded frames. A separate three-wake recording (254 frames) reproduced about 0.52 s on one wake; the remaining delay is intermittent, not limited to setup. This limited comparison does not prove repeatable zero-frame synchronization. The full scene temporarily covers status/notification information; it is disclosed in the app. This remains mitigation, not proof of perfect synchronization with every SystemUI animation.
- The isolated opaque fingerprint-disc trial unlocked successfully according to the user. The probe was removed and exact accessibility settings restored. The user subsequently confirmed normal unlocking with the themed fingerprint icon. That feedback also exposed the fixed wake-delay issue described above.
- Native-clock flash remains reproduced during sleep transition. Both normal and zero global animator-scale trials showed native digits; the original absent animation-scale setting was restored. Wallpaper bitmap caching reduces repeated decoding but does not remove SystemUI's doze glyphs.
- Final PIN-entry attempts yielded black screenshots with no Prism artwork visible; the reason for the black capture was not established, so this is not proof of visible PIN UI or successful PIN authentication. Reader regression tests reject the actual observed bouncer markers. No credentials were entered by automation.
- A 22-second Perfetto run had no data loss or low-memory kills, but did not reproduce the half-second delay. It found a 127.61 ms screen-on handler and five App Deadline Missed frames among 13 matched frame-timeline records (24 Prism frames total). This is a performance lead, not a verified root cause or clean-jank result.
- AOD, reboot, prolonged battery use, all locales/conditions and every biometric failure/lockout transition are not validated. No root, bootloader, authentication or home-wallpaper change was made.

See [implementation, source evidence, limitations and recovery](research/2026-12-07-native-control-skins.md). Android may mark the accessibility service “Not working” after instrumentation; reconnect its toggle through Android Accessibility settings before claiming live overlay validation. A recording made while the service was disconnected was excluded as styling evidence.

## Customization update — current acceptance

- Version 0.2.0 debug/app-test APK builds and Android lint passed (zero errors, two recommendations: pinned Gradle version and platform Switch styling).
- **27 physical Pixel instrumentation tests passed**, including the opt-in actual subject-model test using a private cache copy of the existing Prism photo. **11 JVM tests** and **6 host recovery-tool tests** passed. Without a private fixture, the real-model test is skipped; CI does not claim this physical-device coverage.
- Inspected an on-device twelve-font review sheet, including “6:89”; overlapping internal strokes are removed. Custom font success/rejection, color validation and rotation persistence passed.
- The complete editor → mask navigation, automatic selection, confirmation and Cancel/discard flow worked manually. The automatic mask followed the photo's plate; the original saved mask was preserved. Synthetic tests cover save, undo/redo, rotation and model failures.
- Reversible purple system-palette trial visibly tinted fingerprint/shortcut surfaces, with exact original JSON and palette resources restored. The app's Apply/Restore actions also passed, and the independent USB export matched the original theme.
- Reapplied Prism to **Lock screen only** after testing, enabled its clock, exited the editor and slept/woke. Android reported `showing=true`, `inputRestricted=true`, `occluded=false`; Prism remained the lock wallpaper and the home wallpaper remained ImageWallpaper. The user's photo and styling were retained. System accent matching was restored/off at delivery.
- The first device pass found an intermittent preview-close failure during system-bar transitions. Stable reserved bar insets fixed button movement; the final complete suite passed.

See [customization implementation and actual-model limits](research/2026-12-07-customization.md) and [native control colors/recovery](research/2026-12-07-system-control-styling.md). Private screenshots, photos, test logs and model results are excluded from Git.

## Live clock validation update

The later [device investigation](research/2026-12-07-live-clock-replacement.md) establishes a live visible clock replacement on the tested build. Earlier prototype-only observations below are historical, not the current acceptance result.

- Current app build, Android lint and five JVM tests: passed. Thirteen Pixel instrumentation tests: passed (the original eight plus five clock transaction/recovery tests). Recovery tests use fake settings and never change the real native clock.
- The real app enable/restore controls were tested: original native-clock JSON returned exactly, then replacement was enabled again.
- Applied Prism to lock screen only; home retained Android's image wallpaper. Closed the editor, slept/woke, and inspected the glass clock with mountain occlusion on native keyguard (`showing=true`, `inputRestricted=true`, `occluded=false`).
- Observed the live digits advance from 6:11 to 6:12 while keyguard remained unoccluded; device time independently advanced from 18:11 to 18:12.
- User confirmed normal fingerprint/PIN unlocking, unchanged home wallpaper and return to Prism after locking. The user also observed a brief native-clock flash during wake; a subsequent transition recording reproduced it. A temporary `doze_enabled=0` trial did not eliminate it; the original absent setting was restored.
- Killed only Prism’s process once with its own UID: Android restarted it with a new PID, retained the lock-only wallpaper, and the custom clock rendered again at the current time. This is not a force-stop or reboot test.
- Four host recovery-tool tests passed: exact restore, absent-setting deletion, protecting a newer clock/build, and refusing a transparent baseline.
- Compact native clock layout: native digits remained hidden; date/weather retained Android's compact layout. Original double-line setting restored afterward.
- Lint has zero errors and one existing Gradle-version recommendation. The scoped manifest `ProtectedPermissions` exception is intentional for the ADB-granted `WRITE_SECURE_SETTINGS`; its grant succeeded on this device. No other lint rule was disabled.

Restore the native clock before instrumentation or reinstalling an active wallpaper app. During this session, testing/reinstallation made Android fall back to the original image wallpaper before replacement was enabled; Prism was reapplied after the tests. Force-stop/uninstall recovery is not guaranteed by app callbacks. Use the independent USB recovery file if necessary.

## Environment and commands

Initial investigation: 2026-12-07. JDK 17, Gradle 8.13, AGP 8.11.1, SDK platform 36, Build Tools 35.0.0. The authorized Pixel 7 Pro runs Android 17 / API 37; see the [sanitized baseline](research/2026-12-07-stock-pixel-feasibility.md).

```sh
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug :app:testDebugUnitTest
ANDROID_SERIAL=DEVICE_SERIAL ./gradlew :app:connectedDebugAndroidTest
```

Set `JAVA_HOME` and `ANDROID_HOME` for the local installation. Keep serial numbers and machine-specific paths out of Git. Unlock the test device and leave it available until instrumentation completes.

Device tests temporarily navigate Prism and change its state. Styling is restored in `finally`. Photo pipeline tests use a dedicated cache directory. The brush UI test backs up the app's photo/mask in memory, replaces them with a synthetic image, paints and saves, and restores the originals in `finally`. **Use an installation without valuable app data:** a killed test process can bypass cleanup. The Gradle test option preserves the installed APK after the run; uninstall explicitly when finished.

## Automated coverage

Initial prototype run: **PASS** — debug build, lint, five JVM tests and eight Pixel instrumented tests (zero failures). Lint reports zero errors and one Gradle-version recommendation; the wrapper remains at the AGP-documented 8.13 baseline. The build also reports deprecated API/Gradle usage; no check was suppressed to obtain a pass.

The first GitHub run failed before building because its Ubuntu 26.04 runner did not expose `sdkmanager`. CI now explicitly provisions the SDK using [setup-android](https://github.com/android-actions/setup-android) pinned to `be39fa834029ff78f1a44aa3bb0819b8fc2bd8fd`, with command-line tools `12266719` and the required SDK packages. Check the branch's latest GitHub run for the current remote result.

- Five JVM tests: midnight/noon and 12/24-hour formatting, minute-boundary scheduling, crop transforms, invalid dimensions, and clamping.
- Device tests: preview navigation; style preservation through activity recreation; foreground occlusion; distinct finish rendering; bounded photo import and obsolete-mask removal; selective photo-mask compositing; rejected corrupt input preserving the previous photo; brush gesture and saved mask pixels.
- Lint and debug APK builds. CI also builds the instrumentation APK; it does not execute physical Pixel tests.

Espresso 3.6.1 initially failed on this Android 17 build because its input injection used `InputManager.getInstance`. Updating the pinned AndroidX test dependencies to Espresso 3.7.0 / runner 1.7.0 resolved that failure. The [official test release notes](https://developer.android.com/jetpack/androidx/releases/test) document the input-manager access change. An attempted editor-to-mask navigation test was unreliable after scrolling: the tap did not launch the activity, including after waiting for stable scroll coordinates. The brush test therefore launches the mask activity directly with its synthetic fixture and retains its brush/save pixel assertions. Full picker → editor → mask navigation remains a manual acceptance item; this is not reported as a passing navigation test.

## Manual device evidence

| Check | Observed result |
| --- | --- |
| Installation and editor launch | Debug APK installed and editor opened on the Pixel. |
| Visual preview | Editor and full-screen preview inspected on device: glass-inspired tall lettering, mountain foreground overlapping clock, and alarm/camera controls render. |
| Sleep/wake with preview open | Preview remains above keyguard; Android reported `showing=true`, `inputRestricted=true`, `occluded=true`. No security setting changed. |
| Exit preview while locked | After Back and the exit transition, UI package was SystemUI and Android reported `showing=true`, `inputRestricted=true`, `occluded=false`. The display subsequently dozed. |
| Authentication cancellation | Not conclusively verified. One shortcut attempt was followed by an unlocked state, so it cannot establish cancellation behavior or its cause. |
| Live wallpaper preview | Android's own picker displayed Prism artwork with the custom clock off by default. Exited without applying. |
| Wallpaper preservation | System wallpaper component remained `ImageWallpaper` before and after the picker experiment. |

Screenshots, raw logs and traces remain in private local scratch storage and are not committed. No photo from the user's gallery was imported during automated validation.

## Short idle performance sample

Used the installed Android profiler skill's recording workflow followed by trace analysis with its bundled Perfetto v59.1 processor. Opened the sample-art preview, then recorded `gfx view sched` for five seconds with an 8 MB buffer, scoped app tracing to `dev.prism.lockstudio`. No root or sideloaded tracing daemon was used. Equivalent command (official Perfetto helper):

```sh
python3 record_android_trace --serial DEVICE_SERIAL -u -n -t 5s -b 8mb gfx view sched -a dev.prism.lockstudio -o PRIVATE_TRACE_PATH
```

The trace spans **4.9428 s**. Error/data-loss stats had no positive entries. Prism accumulated **19.834 ms** of scheduled CPU time across its threads; main thread **5.934 ms**, RenderThread **8.113 ms**. There was **one** `Choreographer#doFrame` and one corresponding `DrawFrames` slice. This short idle sample does not show a continuous app render loop. It is not a battery benchmark, startup benchmark, or proof of behavior with imported photos, AOD, or an applied live wallpaper.

Validated queries (schemas inspected before querying):

```sql
INCLUDE PERFETTO MODULE sched.with_context;
INCLUDE PERFETTO MODULE slices.with_context;
SELECT (trace_end() - trace_start()) / 1e9 AS seconds;
SELECT s.name, s.value FROM stats AS s
WHERE s.value > 0 AND s.severity IN ('error', 'data_loss');
SELECT s.thread_name,
       SUM(IIF(s.dur = -1, trace_end() - s.ts, s.dur)) / 1e6 AS cpu_ms
FROM sched_with_thread_process AS s
WHERE s.process_name = 'dev.prism.lockstudio'
GROUP BY s.thread_name;
SELECT s.name, COUNT(*) AS frames FROM thread_slice AS s
WHERE s.process_name = 'dev.prism.lockstudio'
  AND (s.name GLOB 'Choreographer#doFrame*' OR s.name GLOB 'DrawFrame*')
GROUP BY s.name;
```

## Remaining acceptance tests

- Deliberate PIN/biometric success and cancellation with the user controlling authentication; confirm camera/alarm never opens on cancellation.
- Applied wallpaper lifecycle, separate home/lock destinations, reboot, notifications and media interactions. Applying wallpaper requires choosing a replacement image for rollback; preview-only evidence does not establish these behaviors.
- AOD (disabled on this device), prolonged screen-off operation and battery measurement.
- TalkBack, large text, landscape, low-memory/process death, rotation during import/mask save, and additional Android releases. Current tests cover recreation of clock styling, not all editor state.
- Additional automatic-segmentation quality cases (hair, transparency, low contrast) and process-death draft recovery. Automatic selection and refinement are now implemented; see the current acceptance above.
- Full document-picker import and editor-to-mask navigation using a chosen real photo.

Visible clock replacement is now validated as described above. Replacement of Android’s secure lock screen remains outside scope.
