# Pixel 7 Pro research and development

## Purpose and scope

Research, prototype, and validate Pixel 7 Pro lock screen customizations with reproducible evidence and reviewable code. Prefer supported stock Android settings and public APIs when they satisfy the requested result. Investigate more invasive approaches only when the task requires them.

Follow the user's current instructions and applicable parent guidance. Read more specific `AGENTS.md` files before changing their directories. Proceed autonomously with authorized research, edits, and checks; ask only for missing decisions or actions outside the authorized scope.

This repository now contains Prism, a native Android Views/Canvas app, with Gradle build configuration and CI. Read `README.md`, `docs/testing.md`, and the current device research note before working on the app. Recheck repository/device state on each task; do not invent a remote, Android version, test result, or connected device.

The user chose **stock Android only: no root or bootloader changes**. Keep the secure keyguard intact. Distinguish visible clock replacement from replacement of the secure system lock screen. The tested build supports an ADB-enabled transparent native clock plus Prism live wallpaper; read `docs/research/2026-12-07-live-clock-replacement.md` before changing that integration. Restore the native clock before instrumentation, force-stop, clear-data, uninstall or wallpaper-disrupting tests; preserve the independent private recovery file. Never broaden the tested-build guard without device evidence.

Use JDK 17, the pinned Gradle 8.13 wrapper, SDK platform 36 and Build Tools 35.0.0. Standard checks are `./gradlew :app:assembleDebug :app:lintDebug :app:testDebugUnitTest`; use `:app:connectedDebugAndroidTest` on an authorized, unlocked device for UI/rendering changes. See `docs/testing.md` for device-test side effects and limitations.

## Start each task

1. Read existing documentation and inspect the relevant files before proposing changes. In a Git checkout, inspect the branch, working tree, staged changes, remotes, and recent commit conventions.
2. Preserve unrelated user changes, including staged changes. Never discard, reset, or overwrite them to simplify the task.
3. Define the requested outcome, acceptance criteria, and smallest useful experiment. For substantial work, keep a short plan and update it as evidence changes.
4. Identify the actual build/test tools from repository configuration and CI. Use existing wrappers and pinned versions. Do not introduce an application framework just to complete research or documentation work.

## Pixel research process

### Establish the device baseline

- Record the model, Android version/API level, build ID, security patch, stock/custom OS, relevant app versions, and known root/bootloader state. Mark unavailable fields as unknown.
- Confirm the requested customization: clock, wallpaper, shortcuts, notifications, media controls, widgets, always-on display, or another specific behavior.
- Distinguish the secure lock screen, always-on display, launcher/home screen, and an app displayed above the lock screen. Success in one does not establish support in another.
- If authorized device access is available, use targeted read-only inspection first. Select the intended device explicitly when multiple devices are attached. Do not collect credentials, device identifiers, or broad logs unnecessarily.

### Research before implementation

- Verify version-sensitive claims against current primary sources: Pixel Help, Android Developers, Android release notes, AOSP source/docs, and the relevant upstream project's documentation and code.
- Check model and build applicability. A feature documented for a newer Pixel or Android release is not evidence that it works on Pixel 7 Pro. Match AOSP investigations to the relevant release/tag where possible; AOSP behavior alone does not establish Pixel firmware behavior.
- Use community reports as leads to reproduce, not as proof. Record contradictions, missing evidence, and abandoned approaches that explain a decision.
- Compare viable approaches in order: built-in settings; supported app APIs; justified ADB or privileged-service approaches; root/framework modifications or custom firmware. Explain the capabilities, permissions, maintenance burden, and rollback of the selected approach.
- Do not assume a launcher, overlay, or Compose UI can replace or customize the secure system lock screen. Verify the platform boundary before building an implementation around it.

For substantial investigations, create `docs/research/YYYY-MM-DD-topic.md` containing:

- Question and acceptance criteria.
- Device/software baseline and prerequisites.
- Source links, access date, relevant versions, and the claim each source supports.
- Candidate approaches and why one was selected.
- Exact reproduction steps, commands, expected result, observed result, and sanitized evidence.
- Status of each conclusion: **documented**, **observed on device**, **inferred**, or **unverified**.
- Limitations, rollback steps and outcome, and the next useful experiment.

Do not describe a customization as working on Pixel 7 Pro without a matching device observation. Emulator results and documentation-only findings must be labeled accordingly.

## Device changes and recovery

- Before a state-changing experiment, capture the original setting or configuration and define how to restore it. Change one variable at a time and verify both the intended behavior and restoration.
- Use an emulator for app logic and reproducible tests when suitable; validate Pixel-specific lock screen behavior on the intended hardware before claiming compatibility.
- Keep the secure authentication boundary intact. Test notification privacy, access while locked, and permission-denial behavior when relevant. Do not remove the screen lock or disable security protections as a shortcut to cosmetic customization.
- A general research request does not authorize bootloader unlocking/relocking, rooting, flashing, factory reset, data deletion, or modification of system partitions. Before such work, obtain explicit authorization covering the concrete action, explain data-loss/recovery implications, and verify device/build compatibility and a recovery path. Existing authorization need not be requested again.
- Bootloader transitions can wipe data; never use relocking as an assumed universal rollback for modified firmware. Consult the applicable device and firmware instructions first.
- For scripts, require an explicit target device, check prerequisites, fail on errors, and avoid silently applying broad settings changes. Provide dry-run behavior when useful and document rollback.
- Keep personal notifications, account data, serial numbers, screenshots containing private content, bug reports, and raw device dumps out of Git. Store only necessary sanitized evidence.

## Implementation and integrity checks

- Make focused changes that address the acceptance criteria. Follow existing architecture and style; avoid unrelated refactoring and dependency upgrades.
- For Android code, check API availability, lifecycle behavior, permission denial/revocation, background execution limits, and process recreation where the change depends on them.
- Use reproducible dependency versions and preserve lockfiles/version catalogs where present. Verify provenance and licensing for reused code and assets. Never run an unreviewed downloaded script merely because a tutorial or skill suggests it.
- Add meaningful regression tests for behavior changes and bugs. Test observable outcomes and failure paths; do not add tests that merely mirror implementation. Documentation-only changes need document checks, not an artificial application test suite.
- Never disable checks, weaken assertions, suppress new warnings broadly, or update screenshot baselines solely to make a failure disappear. Explain intentional baseline changes and inspect the resulting images.

Before committing, run the applicable checks for the final changed state:

| Change | Required validation |
| --- | --- |
| Documentation/research | Review accuracy, version qualifiers, links, reproduction steps, privacy, and formatting. |
| Android/Kotlin code | Configured formatting/static analysis, relevant unit tests, Android lint, and a build of the affected variant/module. |
| UI or platform integration | Relevant UI/instrumented tests and a device or emulator smoke test; inspect visual evidence when appearance changes. |
| Lock screen behavior | Check affected locked/unlocked behavior, privacy, sleep/wake, and rollback; include reboot, AOD, media, accessibility, and battery checks when relevant. |
| Build/dependencies/CI | Validate the affected build and test configuration, dependency changes, and the CI path that uses them. |
| Automation scripts | Syntax/static checks plus a safe dry run or isolated behavioral check where available. |

Discover Gradle tasks rather than assuming an `app` module or debug variant. For a conventional project, `./gradlew :app:lintDebug :app:testDebugUnitTest :app:assembleDebug` is an example, not an unconditional command. Use configured formatting and instrumentation tasks only when present. Record required JDK, SDK, and wrapper versions once a build exists.

Record commands and outcomes accurately. Distinguish passed, failed, skipped, and blocked checks. Missing hardware, SDKs, credentials, or network access is not a pass. Fix failures introduced by the change; report pre-existing failures separately. Rerun affected checks after subsequent edits, conflict resolution, or fixes.

## Git commits and GitHub workflow

1. Confirm the repository, current branch, destination remote, and requested scope. If Git or a remote is absent, complete local work and report the missing setup; do not invent a GitHub destination.
2. Use a focused topic branch for normal development. Follow repository branch conventions and protection rules. Avoid mixing unrelated research, features, and cleanup in one commit.
3. Review the complete diff and untracked files. Run applicable checks above and `git diff --check`. Check for accidental secrets, signing keys/keystores, tokens, local SDK paths, build outputs, APKs, and private device evidence.
4. Stage explicit paths or hunks belonging to this task. Inspect `git diff --cached` and run `git diff --cached --check`. Preserve unrelated staged work and ensure the commit includes only intended changes. Do not use blanket staging without inspecting everything it would include.
5. Follow existing commit conventions. Otherwise use an imperative subject such as `docs: record Pixel lock screen constraints`, `feat: add wallpaper preview`, or `fix: restore original notification setting`. Explain non-obvious decisions and validation in the body. Keep each commit coherent and independently reviewable.
6. Commit/push when requested or already authorized by the task. Do not treat a request to edit files as blanket permission to publish them. Do not bypass hooks, fabricate author identity, amend someone else's commit, force-push, rewrite shared history, or merge/release without authorization for that action.
7. Before an authorized push, verify the remote and branch, fetch as needed, and resolve divergence without discarding work. After integration changes, rerun affected checks. Push the intended branch explicitly and confirm the remote points to the expected commit.
8. When a PR is in scope, describe the problem, resulting behavior, validation, device/build coverage, limitations, and rollback. Check GitHub CI for the pushed commit; a local pass or an older green run is not proof that the current PR passes. Resolve introduced failures and report pending or unavailable checks honestly. Do not bypass branch protections.

If required checks are blocked, leave the work reviewable and explain the blocker. Publish an incomplete checkpoint or draft only when the user's scope permits it, clearly marking what remains unverified.

Finish with a concise report: changed files and behavior, checks and results, remaining limitations, and commit SHA/branch/PR link if created. Never claim a commit, push, CI result, installation, or device test that did not occur.

## Useful skills

Recommendations reviewed on 2026-12-07. These links do not imply installation. Inspect the current `SKILL.md`, bundled scripts, dependencies, and license before installing; record the upstream revision when adopting a skill. Apply only skills relevant to the current task and retain the user's requested scope.

| Skill | When it helps | Source |
| --- | --- | --- |
| `android-cli` (Google) | Official documentation lookup, SDK/emulator tooling, device inspection, and app execution. Inspect installer scripts before running them. | [SKILL.md](https://github.com/android/skills/blob/main/devtools/android-cli/SKILL.md) |
| `testing-setup` (Google) | Establishing Android unit, UI, screenshot, and end-to-end testing. Its defaults introduce frameworks; adapt to the project instead of automatically expanding dependencies. | [SKILL.md](https://github.com/android/skills/blob/main/testing/testing-setup/SKILL.md) |
| `android-profiler` (Google) | Investigating UI jank, startup, memory, wake locks, and power evidence with Perfetto workflows. | [SKILL.md](https://github.com/android/skills/blob/main/profilers/android-profiler/SKILL.md) |
| `compose-ui-testing-patterns` (community, Chris Banes) | Focused Compose behavior, semantics, and screenshot tests when this project contains Compose UI. Include referenced companion skills if installing selectively. | [SKILL.md](https://github.com/chrisbanes/skills/blob/main/skills/compose-ui-testing-patterns/SKILL.md) |
| `gh-fix-ci` (OpenAI catalog) | Diagnosing failed GitHub Actions checks and implementing a scoped repair. Read its approval workflow together with existing user authorization. | [SKILL.md](https://github.com/openai/skills/blob/main/skills/.curated/gh-fix-ci/SKILL.md) |

The locally available `reverse-engineer-anything` skill may help when a task specifically calls for examining shipped APKs or other artifacts. It is unnecessary for normal source review. The local `skill-installer` can install selected GitHub skill directories when requested. Do not install an entire catalog by default.

These skills support development and investigation; none of the reviewed skills establishes Pixel 7 Pro lock screen compatibility. Use the device-specific evidence process above.

## Primary references

- [Codex AGENTS.md discovery](https://learn.chatgpt.com/docs/agent-configuration/agents-md)
- [Pixel lock screen customization](https://support.google.com/pixelphone/answer/16520562?hl=en)
- [Android bootloader locking and unlocking](https://source.android.com/docs/core/architecture/bootloader/locking_unlocking)
- [Official Android skills overview](https://developer.android.com/tools/agents/android-skills)

Recheck these sources when making version-sensitive decisions; this document is a workflow, not a frozen compatibility matrix.
