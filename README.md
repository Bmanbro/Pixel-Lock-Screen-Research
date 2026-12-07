# Prism — Pixel lock screen studio

A stock-Android research prototype for glass-inspired clock lettering, photo depth, and simple glass shortcut buttons. Built for experiments on a Pixel 7 Pro; the first inspected device runs Android 17 / API 37.

**Prism does not replace Pixel's secure lock screen.** It offers an editor, an explicitly opened preview that can appear above keyguard, and an optional live wallpaper. A live wallpaper cannot remove the system clock or provide the preview's shortcut controls. Root and firmware modifications are out of scope.

## Try it

1. Install the debug APK and open **Prism**.
2. Choose Glass, Outline or Solid; Tall, Round or Editorial; and a color, size and vertical position.
3. Use the built-in mountain scene, or **Import photo** and **Paint subject** to mark what should appear in front of the clock. **Save depth**, then return to the editor.
4. Tap **Open preview** for a full-screen view. With this preview open, turn the screen off and on to experiment with show-when-locked behavior. The alarm and camera buttons request Android unlock before opening those apps.
5. **Close preview** or Back exits the preview. It does not launch itself at each wake.

**Preview live wallpaper** opens Android's own confirmation screen. The wallpaper clock is off by default because Pixel's clock remains visible. If you enable Prism's wallpaper clock, expect possible overlapping or duplicate clocks. Only apply the wallpaper if that tradeoff works for you. Restore your prior image through Wallpaper & style when finished.

## Included

- Current local time/date, 12/24-hour format, three finishes, three type treatments and four tints.
- A shared background → clock → foreground compositor for editor, preview and wallpaper.
- Manual photo masking with paint, erase and brush-size controls; no automatic segmentation yet.
- Photo import bounded to a 1600-pixel longest edge, private storage, and explicit backup/transfer exclusions.
- No network, camera, storage, accessibility or notification-listener permissions.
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

To remove the prototype, uninstall **Prism** in Android settings. This also deletes its imported photo and mask; your gallery originals are unaffected. If Prism is your active wallpaper, select a replacement first.

## Research and evidence

- [Stock Pixel feasibility, baseline and API boundaries](docs/research/2026-12-07-stock-pixel-feasibility.md)
- [Testing strategy and results](docs/testing.md)
- [Installed skills and pinned sources](docs/skills.md)
- [Contributor and Codex instructions](AGENTS.md)

The example screenshot supplied in the conversation is a visual reference, not a bundled asset. The mountain scene and icon paths are original code-drawn artwork. Photos, device identifiers, screenshots with personal content, and raw traces stay out of Git.
