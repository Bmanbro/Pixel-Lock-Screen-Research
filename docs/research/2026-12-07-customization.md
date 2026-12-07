# Clock customization and easier subject selection

## Scope and implementation

The user requested a larger font/color library, independent vertical clock stretching, easier subject masks, and fixes for overlapping glyph outlines. The target remains the stock Pixel 7 Pro on Android 17/API 37 build `CP3A.261005.002.A1`, without root or bootloader changes.

- Twelve built-in font choices, including six bundled OFL families: Bebas Neue, Anton, Orbitron, Space Grotesk, DM Serif Display and Bungee. Sources are pinned to google/fonts revision `1179807583d55291a13604e30b6affd988d08bb4`; individual URLs and SHA-256 hashes are in the license manifest.
- TTF/OTF imports use the document picker, validate the file signature and Android typeface/digit support, copy into private storage and use hash-based filenames. Limits: 20 imports, 12 MB each. Invalid imports do not replace the selected font. Missing fonts fall back safely. Typeface fallback means font-specific visual quality still varies.
- Clock width 20–100% and height 6–60% of the canvas are independent. Horizontal/vertical position, spacing, opacity, full RGB/HSV color selection and two-color gradients work in the shared editor/preview/live-wallpaper compositor.
- Four supplied styles and named saved styles. They store styling, not a duplicate photo or mask.
- Fixed-width digit cells prevent variable digit advances changing the clock scale each minute. Boolean union of glyph contours removes internal overlap edges before glass/outline strokes. All twelve faces were rendered on the Pixel into a private review sheet and visually inspected; the tall “6” no longer has an internal seam.
- Editor preview stays visible above the scrollable controls. Stable system-bar insets prevent hidden/shown preview bars from shifting button positions during transitions.

## Subject editor

ML Kit `play-services-mlkit-subject-segmentation:16.0.0-beta1` performs foreground segmentation on device. The first request explicitly explains the Play services model download and possible mobile data. Module installation availability, progress, failure and a 90-second download timeout are handled separately from inference. A download may finish after timeout; retry checks availability again. Empty/invalid/failing results preserve the existing draft.

The photo fits in the editor rather than being irreversibly cropped to its viewport. Pinch zoom ranges from 1–8×, with two-finger panning. Paint and erase have adjustable diameter; tap selection adds a four-connected region whose colors are within the selected seed tolerance. Undo/redo preserves soft alpha with a 16 MB/16-entry history bound. Drafts, history and ongoing work survive Activity recreation. Process-death draft recovery is not implemented. Save is atomic; Cancel retains the prior saved mask.

The SDK adds Internet and network-state permissions. Prism does not upload photos; inference stays on the device. Google Play services handles model distribution and may collect SDK operational metadata under its own terms. The downloaded model is separate from Prism's bundled fonts, which are available offline.

### Actual-model evidence

Two opt-in runs on the Pixel exercised the real download/inference path, not a fake model:

1. The conversation's complete iPhone screenshot produced the outline of the entire phone as its foreground. This proves execution, but is **not** a successful person cutout; use an original photo rather than a screenshot of a phone.
2. A private cache copy of the photo already imported into Prism produced a foreground mask following the plate, excluding the surrounding floor. The run completed in about two seconds after the model was available. Its output was inspected visually. The saved photo and manually painted mask were not overwritten.

One image is not a general segmentation quality benchmark. Hair, transparent objects, multiple subjects and low-contrast edges may need brush refinement. No user photo, mask or screenshot is committed.

## Reproduction and testing

Use the normal build/lint/unit-test commands in `docs/testing.md`. Restore the native clock before reinstall/instrumentation. The new device tests cover all font outlines, valid/invalid custom font imports, color dialog validation and persistence, independent style dimensions, soft-alpha undo, rotation/cancel, empty/failed model results, and accent transaction recovery. They temporarily modify app state and restore it in `finally`; interruptions can bypass cleanup.

`RealSubjectModelTest` is intentionally opt-in: place a privately chosen image in the app's `cache/subject-fixture.png` first, then run that test class. It runs the production `SubjectMaskSession`, requires both foreground and background, and writes `cache/subject-result.png` for visual inspection. A numerical pass alone does not establish semantic quality. Delete the fixture/result after review. Without a fixture the test is skipped, not reported as actual inference coverage.

The subject dependency initially introduced mixed Kotlin standard-library versions. The pinned Kotlin BOM 1.8.10 aligns transitive artifacts and removes duplicate classes; no checks were disabled. Lint still reports the pinned Gradle upgrade recommendation and a platform Switch style recommendation introduced by the transitive lint checks. The app retains native Views rather than introducing Compose or a new UI framework.

## Native controls and remaining limits

See [native control styling](2026-12-07-system-control-styling.md) for the measured system-wide palette option and exact rollback. Fingerprint and shortcut tinting works through Android's palette; it does not apply glass fonts to separate SystemUI views. Date/weather remains contrast-controlled. The prior native-clock flash during wake remains. Always-on display, reboot coverage and long-duration battery measurement remain unvalidated.

## Primary references

Accessed 2026-12-07:

- [ML Kit subject segmentation for Android](https://developers.google.com/ml-kit/vision/subject-segmentation/android): API, beta dependency, foreground confidence output and on-device processing.
- [Google Play services module installation](https://developers.google.com/android/guides/module-install-apis): explicit model availability/download flow.
- [Path boolean operations](https://developer.android.com/reference/android/graphics/Path): non-overlapping contours from path operations.
- [Typeface.Builder](https://developer.android.com/reference/android/graphics/Typeface.Builder): Android font loading.
- [Kotlin dependency alignment](https://kotlinlang.org/docs/gradle-configure-project.html#other-ways-to-align-versions): BOM alignment for the mixed transitive standard libraries.
- [Pinned font sources and licenses](../licenses/fonts/manifest.json).
