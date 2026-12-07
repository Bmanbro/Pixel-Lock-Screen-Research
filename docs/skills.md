# Installed Android skills

Installed on 2026-12-07 into `~/.codex/skills/` using Codex's skill installer.
They become available to automatic skill discovery on the next turn.
Installed skill code is outside this repository and is not bundled with the APK.

| Skill | Upstream path | Pinned revision |
| --- | --- | --- |
| Android tooling | [android/skills: devtools/android-cli](https://github.com/android/skills/tree/34c494c3338b336e14c8b7af7f64da7c119a7884/devtools/android-cli) | `34c494c3338b336e14c8b7af7f64da7c119a7884` |
| Android testing | [android/skills: testing/testing-setup](https://github.com/android/skills/tree/34c494c3338b336e14c8b7af7f64da7c119a7884/testing/testing-setup) | Same as above |
| Android profiling | [android/skills: profilers/android-profiler](https://github.com/android/skills/tree/34c494c3338b336e14c8b7af7f64da7c119a7884/profilers/android-profiler) | Same as above |
| Compose UI tests | [chrisbanes/skills: skills/compose-ui-testing-patterns](https://github.com/chrisbanes/skills/tree/6ad5df4e34f5db8ee9602693d2617dfa628103ba/skills/compose-ui-testing-patterns) | `6ad5df4e34f5db8ee9602693d2617dfa628103ba` |
| Compose focus companion | [chrisbanes/skills: skills/compose-focus-navigation](https://github.com/chrisbanes/skills/tree/6ad5df4e34f5db8ee9602693d2617dfa628103ba/skills/compose-focus-navigation) | Same as above |
| GitHub CI troubleshooting | [openai/skills: skills/.curated/gh-fix-ci](https://github.com/openai/skills/tree/49f948faa9258a0c61caceaf225e179651397431/skills/.curated/gh-fix-ci) | `49f948faa9258a0c61caceaf225e179651397431` |

The first two repositories use Apache-2.0 licensing; the OpenAI skill follows its upstream licensing. Preserve upstream license files if redistributing. The Compose companion resolves the testing skill's explicit cross-reference. No whole catalog was installed.

The Android CLI installer was downloaded and inspected. Its binary was installed in the temporary tools directory rather than modifying shell startup files. CLI version: `1.1.17123800`. Subsequent CLI calls disable metrics with `--no-metrics`. The official platform tools report version `37.0.3` in the SDK package name. SDK and Gradle downloads are development dependencies, not app runtime dependencies.

The prototype uses native Android Views and Canvas to share the same compositor with `WallpaperService`. Compose skills remain available for later Compose work; installing them does not require rewriting the renderer in Compose. Testing recommendations are scoped to the current small app: JUnit, Espresso and device rendering assertions, with manual system integration checks. No DI framework, database, network layer, or unrelated screenshot plugin is introduced merely to satisfy a generic skill default.
