# Prism validation

## Environment and commands

Initial investigation: 2026-12-07. JDK 17, Gradle 8.13, AGP 8.11.1, SDK platform 36, Build Tools 35.0.0. The authorized Pixel 7 Pro runs Android 17 / API 37; see the [sanitized baseline](research/2026-12-07-stock-pixel-feasibility.md).

```sh
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug :app:testDebugUnitTest
ANDROID_SERIAL=DEVICE_SERIAL ./gradlew :app:connectedDebugAndroidTest
```

Set `JAVA_HOME` and `ANDROID_HOME` for the local installation. Keep serial numbers and machine-specific paths out of Git. Unlock the test device and leave it available until instrumentation completes.

Device tests temporarily navigate Prism and change its state. Styling is restored in `finally`. Photo pipeline tests use a dedicated cache directory. The brush UI test backs up the app's photo/mask in memory, replaces them with a synthetic image, paints and saves, and restores the originals in `finally`. **Use an installation without valuable app data:** a killed test process can bypass cleanup. The Gradle test option preserves the installed APK after the run; uninstall explicitly when finished.

## Automated coverage

Final local run: **PASS** — debug build, lint, five JVM tests and eight Pixel instrumented tests (zero failures). Lint reports zero errors and one Gradle-version recommendation; the wrapper remains at the AGP-documented 8.13 baseline. The build also reports deprecated API/Gradle usage; no check was suppressed to obtain a pass.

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
- Automatic subject segmentation and mask edge refinement; current masking is manual.
- Full document-picker import and editor-to-mask navigation using a chosen real photo.

This is a research prototype, not a validated replacement for the secure system lock screen.
