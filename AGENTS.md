# AGENTS.md

Interactive Android TV screensaver ("TV Quest") for Nvidia Shield TV (Android 11) where kids (ages 7–10) solve a daily rotating riddle, trivia question, or D-pad Simon Says mini-game to unlock TV time for the day and build a daily streak.

## Status (as of 2026-12-21)

- **Phase 0 (Repo & Android Toolchain Setup):** Complete (commit `6f8ff3e`). Portable Temurin JDK 17 (`17.0.21.1`) and Android SDK (`platform-tools` / `adb` 37.0.3, `platforms;android-34`, `build-tools;34.0.0`) installed under `%LOCALAPPDATA%\Android\`; Shield TV ADB Wi-Fi connection verified (`SHIELD Android TV`, Android 11 / API 30).
- **Phase 1 (Core Game Engine & Content Bank):** Complete (commit `476902c`). Gradle 8.7 / AGP 8.5.2 / Kotlin 1.9.24 Android project scaffolded (`minSdk = 26`, `compileSdk = 34`, `targetSdk = 34`), 70 curated age 7–10 riddles (35) & trivia (35), deterministic daily challenge selector, 3-round D-pad Simon Says state machine, and daily unlock/streak tracker with relock support.
- **Phase 2 (Android TV UI & Interactive `DreamService`):** Complete — 10-foot dark living-room UI (`StarfieldConfettiView`, `QuestController`, `SoundEffects`, `SharedPrefsUnlockStorage`), interactive `TvQuestDreamService`, `QuestPreviewActivity`, and Companion TV Launcher/Settings (`MainActivity` with `Build <sha>` footer). Debug APK (`3.76 MB`) builds cleanly.
- **Phase 3 (Shield TV Sideload & Real-Device Verification):** In progress — sideloading APK over ADB and verifying live on Shield TV.
- **Tests:** 17/17 passing (`./gradlew.bat testDebugUnitTest assembleDebug`).

## Where work picks up next

Complete **Phase 3** real-device verification on the Shield TV with user feedback, then audit/plan and implement **Phase 4 — Parent Admin Web App & Remote Config Sync** (Cloudflare-hosted parent admin UI on the custom domain + Shield TV sync).

## Layout

- `SPEC.md` — Product specification, phases, exit criteria, and approved decisions.
- `AGENTS.md` — Project state, environment notes, and phase handoff.
- `CLAUDE.md` — Points to `@AGENTS.md`.
- `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `gradlew` / `gradlew.bat` — Gradle 8.7 wrapper & root build config.
- `app/build.gradle.kts` — Android application module (`com.tvquest.screensaver`, `BuildConfig.BUILD_SHA` from git HEAD).
- `app/src/main/java/com/tvquest/screensaver/`:
  - `MainActivity.kt` — Companion TV Launcher & Settings dashboard (`Build <sha>` footer, status, preview, bonus cycle, relock, sound toggle, Dream settings shortcut).
  - `TvQuestDreamService.kt` — Interactive `DreamService` (`isInteractive = true`, `isFullscreen = true`, `isScreenBright = true`).
  - `QuestPreviewActivity.kt` — Fullscreen preview/bonus host sharing `QuestController`.
  - `data/SharedPrefsUnlockStorage.kt` — `SharedPreferences`-backed `UnlockStorage` + sound preference.
  - `audio/SoundEffects.kt` — Synthesized `AudioTrack` chimes (direction tones, wrong boop, round clear, victory arpeggio).
  - `ui/StarfieldConfettiView.kt` — Dark midnight twinkling starfield + confetti burst canvas.
  - `ui/UiHelpers.kt` — TV focusable drawables, scale animations, and shake animation.
  - `ui/QuestController.kt` — Shared interactive UI for Riddle Vault, Brainy Trivia, D-pad Simon Says, Celebration overlay, and burn-in-safe Chill Mode.
- `app/src/main/java/com/tvquest/screensaver/engine/`:
  - `ChallengeModels.kt` — `ChallengeType`, `DpadDirection`, `MultipleChoiceQuestion`, `DailyChallenge`.
  - `ContentBank.kt` — 70 curated age 7–10 items (35 riddles with hints, 35 trivia questions with fun facts).
  - `DailyChallengeSelector.kt` — Deterministic local-date rotation (`RIDDLE -> TRIVIA -> SIMON_SAYS`) without bank repeats + bonus challenge generator.
  - `SimonSaysEngine.kt` — Pure-Kotlin 3-round D-pad Simon Says state machine (lengths 3, 4, 5; current-round retry on mistake).
  - `UnlockStreakTracker.kt` — Pure-Kotlin daily unlock & streak tracker with `UnlockStorage` abstraction and streak-preserving `relockToday`.
- `app/src/test/java/com/tvquest/screensaver/engine/` — JUnit test suite (`ContentBankTest`, `DailyChallengeSelectorTest`, `SimonSaysEngineTest`, `UnlockStreakTrackerTest`).

## Rules (do not regress)

- Public repo safety: never include personal names, family info, private IPs, or secrets in code, fixtures, docs, or commit messages.
- Default branch is `master` (never `main`).
- 100% offline — no network calls, no analytics, no accounts.
- Full D-pad + OK remote navigability on every screen (no touch or keyboard input required).
- Keep the `Build <7-char sha>` footer visible in the companion launcher/settings screen.

## Working rules

- Work in phases per `SPEC.md`; stop at each phase end for sign-off.
- Update `AGENTS.md` in the same commit as the work it describes.
- Emulation is never device verification; real Shield TV testing happens in Phase 3 with user confirmation.

## Environment

- **Host OS:** Windows 11, PowerShell 5.1.
- **System Java:** Zulu JDK 25 (`C:\Program Files\Zulu\zulu-25\`) — do not alter system `JAVA_HOME`.
- **Project Android Toolchain:** Portable Temurin JDK 17 (`%LOCALAPPDATA%\Android\jdk-17`) + Android SDK (`%LOCALAPPDATA%\Android\Sdk`, with `platform-tools` / `adb`, `platforms;android-34`, `build-tools;34.0.0`). Configured locally via gitignored `local.properties`.
- **OneDrive Gradle Build Quirk:** Because the workspace lives under OneDrive, set `$env:TV_QUEST_BUILD_DIR = "$env:LOCALAPPDATA\Android\builds\tv_quest"` when running Gradle so OneDrive file sync never locks `build/` artifacts.
- **Target Device:** Nvidia Shield TV (Android 11 / API 30) on local LAN, connected via ADB over Wi-Fi (`adb connect <ip>:5555`).

## Decided: do not raise again

- Custom launcher replacement / kiosk lock — declined 2026-12-21 — playful interactive `DreamService` with Home as OS escape hatch is preferred.

## History

- **2026-12-21:** Project initialized and plan approved.
