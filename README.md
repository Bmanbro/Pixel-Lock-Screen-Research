# Prism — Pixel lock screen studio

A live glass/depth lock-screen clock for the tested stock Pixel 7 Pro, plus a photo and clock editor. No root or bootloader changes.

Prism is an experimental, vibe-coded project built with GPT-6 Astra. **It has known visual bugs**, especially during lock-screen transitions.

**Now verified live on Android 17 build `CP3A.261005.002.A1`:** Prism makes the default native clock transparent through an ADB-enabled setting, then draws its own changing clock in a lock-screen-only live wallpaper. Android keeps authentication, notifications, date/weather and shortcuts. This is a visible clock replacement; it does not install a new SystemUI clock provider. Other builds and AOD are not validated.

## Known visual issues

- The native Pixel clock can briefly flash during sleep or wake transitions.
- With **Match lock screen controls** enabled, native controls can briefly appear before the matching artwork. The transition may also temporarily cover status or notification information.
- The transition work reduces some visible artifacts but is not seamless on every wake or unlock. See the [device findings](docs/research/2026-12-07-native-control-skins.md#wake-investigation) and [clock transition investigation](docs/research/2026-12-07-live-clock-replacement.md#wake-transition-limitation).

## Examples

Two cropped examples show the clock layered with Prism's illustrated mountain scene and an imported mountain photo. Clock style, color, size and foreground masking can be customized.

| Illustrated mountain | Imported photo |
| :---: | :---: |
| <img src="docs/images/prism-mountain-art.jpg" alt="Translucent clock behind an illustrated mountain scene" width="300"> | <img src="docs/images/prism-photo-clock.jpg" alt="Translucent clock behind a snowy mountain photo" width="300"> |

## Use the live clock

1. Install Prism and complete the one-time USB grant and private recovery backup in [live-clock setup](docs/research/2026-12-07-live-clock-replacement.md#setup).
2. Open **Apply live wallpaper** → **Set wallpaper** → **Lock screen**. Your home wallpaper stays separate.
3. Return to Prism and tap **Use Prism clock**, then close the editor and sleep/wake the phone.
4. Choose Glass, Outline or Solid, open the twelve-font library or import a TTF/OTF font, and adjust width and height independently. Set any RGB color, gradient, spacing, opacity and position; save favorite styles. Import a photo and open **Paint subject** → **Auto subject** or refine with tap selection, zoom, paint and undo. The original mountain scene works immediately.

**Restore Pixel clock before uninstalling, clearing data or force-stopping Prism.** If you enabled **Match system accent**, also use **Restore system accent** before uninstalling or clearing data. The app saves your original clock configuration. An independent USB recovery tool is included for cases where the app cannot run. See [restoration and limitations](docs/research/2026-12-07-live-clock-replacement.md#restore).

**Open preview** is still available as a separate app preview with alarm/camera controls. Those preview buttons are not wallpaper controls; the live lock screen retains Android's native shortcuts.

## Included

- Current local time/date, 12/24-hour format, three finishes, twelve font choices, custom font import, full RGB colors and two-color gradients.
- Independent clock width/height, horizontal/vertical position, digit spacing, opacity, four style presets and named saved styles.
- Optional build-scoped **Match lock screen controls** artwork: matching date/weather text, recognized weather symbols and shortcuts, and fingerprint artwork while Android reports an available, locked fingerprint sensor. Requires Android Accessibility consent; unknown icons stay native. Native touch actions and authentication remain in Android. See [control styling and limits](docs/research/2026-12-07-native-control-skins.md).
- Optional matching Android system accent, with independent restoration. This tints native fingerprint/shortcut controls and other Android surfaces; it is not limited to the lock screen.
- A shared background → clock → foreground compositor for editor, preview and wallpaper.
- On-device automatic subject selection through ML Kit, connected-color tap selection, 1–8× pinch zoom/pan, paint/erase, adjustable brush/tolerance and undo/redo. Mask drafts survive rotation.
- Photo import bounded to a 1600-pixel longest edge, private storage, and explicit backup/transfer exclusions.
- Photos, masks and imported fonts stay in private app storage. The ML Kit dependencies add Internet/network-state permissions; first use can download a model through Google Play services. Image inference runs on device. No camera, broad storage or notification-listener permission. Optional control styling requests Accessibility access; its reader uses only allowlisted control positions, date/weather and control labels, without storing or transmitting screen content.
- Visibility-aware minute updates, with no wake lock or always-running foreground service.
- Reproducible Gradle wrapper, unit tests, device tests, and GitHub build/lint/unit-test checks.

## Build and verify

Use JDK 17, Android SDK platform 36 and Build Tools 35.0.0. Set `ANDROID_HOME` to your SDK location (or use an ignored `local.properties`).

```sh
./gradlew :app:assembleDebug :app:lintDebug :app:testDebugUnitTest
```

APK: `app/build/outputs/apk/debug/app-debug.apk`.

To install on the intended USB device, substitute its serial locally:

```sh
adb -s DEVICE_SERIAL install -r app/build/outputs/apk/debug/app-debug.apk
```

With an authorized, unlocked test device connected:

```sh
ANDROID_SERIAL=DEVICE_SERIAL ./gradlew :app:connectedDebugAndroidTest
```

The tests navigate the app and temporarily change and restore clock styling. Most photo tests use an isolated cache directory; the brush UI test temporarily replaces Prism's photo/mask with synthetic artwork and restores them in `finally`. Use a test installation without valuable app data: interruption or process death can prevent cleanup. Run them while the phone is available for testing. Full authentication, system wallpaper application, AOD, and battery life need separate manual tests. CI builds the device test APK but does not claim physical Pixel validation.

To remove Prism, first use **Restore Pixel clock**, choose a replacement lock wallpaper, then uninstall **Prism** in Android settings. This also deletes its imported photo and mask; your gallery originals are unaffected. If Prism is your active wallpaper, select a replacement first.

## Research and evidence

- [Native control artwork, transition investigation and rollback](docs/research/2026-12-07-native-control-skins.md)
- [Customization and subject tools](docs/research/2026-12-07-customization.md)
- [Native control color investigation](docs/research/2026-12-07-system-control-styling.md)
- [Live visible clock replacement, device evidence and recovery](docs/research/2026-12-07-live-clock-replacement.md)
- [Initial Pixel feasibility, baseline and API boundaries](docs/research/2026-12-07-stock-pixel-feasibility.md)
- [Testing strategy and results](docs/testing.md)
- [Installed skills and pinned sources](docs/skills.md)
- [Contributor and Codex instructions](AGENTS.md)

The illustrated mountain scene and icon paths are original code-drawn artwork. The examples above are cropped to remove personal status and owner information; private photos, device identifiers, screenshots with personal content, and raw traces stay out of Git.

Bundled font sources, pinned revision, hashes and OFL licenses are in [font licenses](docs/licenses/fonts/manifest.json). Custom imports support up to 20 font files, each at most 12 MB; Android must be able to load their digits.
