# AGENTS.md

Interactive Android TV screensaver ("TV Quest") for Nvidia Shield TV (Android 11) where kids (ages 7–10) solve a daily rotating riddle, trivia question, or D-pad Simon Says mini-game to unlock TV time for the day and build a daily streak.

## Status (as of 2026-12-21)

- **Phase 0 (Repo & Android Toolchain Setup):** Complete (commit `6f8ff3e`). Portable Temurin JDK 17 (`17.0.21.1`) and Android SDK (`platform-tools` / `adb` 37.0.3, `platforms;android-34`, `build-tools;34.0.0`) installed under `%LOCALAPPDATA%\Android\`; Shield TV ADB Wi-Fi connection verified (`SHIELD Android TV`, Android 11 / API 30).
- **Phase 1 (Core Game Engine & Content Bank):** Complete (commit `476902c`). Gradle 8.7 / AGP 8.5.2 / Kotlin 1.9.24 Android project scaffolded (`minSdk = 26`, `compileSdk = 34`, `targetSdk = 34`), initial engine & unit test suite.
- **Phase 2 (Android TV UI & Interactive `DreamService`):** Complete (commit `56803b0`). 10-foot dark living-room UI, interactive `TvQuestDreamService`, `QuestPreviewActivity`, and Companion TV Launcher/Settings (`MainActivity` with `Build <sha>` footer).
- **Phase 3 (Shield TV Sideload & Real-Device Verification):** Complete — verified live on Nvidia Shield TV (Android 11 / API 30); fixed 540dp TV vertical clipping on long 3-line riddles (`r03`).
- **Phase 4 (Parent Admin Web App, 4-of-5 Quiz, 180-Question Bank, Remote Sync, Dual-Auth MCP & AI Generator Worker):** Complete — expanded built-in bank to 180 curated age 7–10 items (90 riddles + 90 trivia), added persistent seen-question history (`QuestionHistoryTracker`), upgraded Riddle/Trivia unlock to 4-of-5 correct (`QuizSessionEngine`, configurable), built and deployed Cloudflare Pages Parent Admin (`web/`) on the custom domain with KV (`TV_QUEST_CONFIG`), Cloudflare Access (`Nick only` PIN on `/` + `/oauth/authorize`, `AI bypass` on `/api/tv-config`, `/mcp`, and OAuth machine endpoints), dual-auth `/mcp` (PBKDF2-SHA256 static bearer token + OAuth 2.1 with PKCE S256, DCR, least-privilege scopes `tvquest:read`/`tvquest:write`, `aud` binding, and rotating refresh tokens), Shield TV async remote config sync (`RemoteConfigStore`), and scheduled Cloudflare Workers AI generator (`tv-quest-question-generator`, weekly cron `0 9 * * 0`) so fresh age 7–10 questions never run out.
- **Tests:** 24/24 Android JUnit tests passing (`./gradlew.bat testDebugUnitTest assembleDebug`) + 4/4 MCP/OAuth 2.1 Node tests passing (`node --test web/test/mcp.test.mjs`).

## Where work picks up next

All 4 planned phases plus the dual-auth MCP endpoint and scheduled Workers AI question generator are complete and deployed. Ready for live verification in Edge/iPad and Gemini/Claude MCP clients (untested in Gemini until confirmed).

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
  - `data/SharedPrefsUnlockStorage.kt` — `SharedPreferences`-backed `UnlockStorage`, `QuestionHistoryStorage`, and sound preference.
  - `data/RemoteConfigStore.kt` — Async `HttpURLConnection` sync with Parent Admin `/api/tv-config` (3.5s timeout, `SharedPreferences` JSON cache, deduplicated daily override application, honest offline fallback).
  - `audio/SoundEffects.kt` — Synthesized `AudioTrack` chimes (direction tones, wrong boop, round clear, victory arpeggio).
  - `ui/StarfieldConfettiView.kt` — Dark midnight twinkling starfield + confetti burst canvas.
  - `ui/UiHelpers.kt` — TV focusable drawables, scale animations, and shake animation.
  - `ui/QuestController.kt` — Shared interactive UI for 4-of-5 Riddle Vault & Brainy Trivia sessions, D-pad Simon Says, Celebration/Retry overlays, and burn-in-safe Chill Mode.
- `app/src/main/java/com/tvquest/screensaver/engine/`:
  - `ChallengeModels.kt` — `ChallengeType`, `DpadDirection`, `MultipleChoiceQuestion`, `DailyChallenge`.
  - `ContentBank.kt` & `ContentBankExtra.kt` — 180 curated age 7–10 items (90 riddles with hints, 90 trivia questions with fun facts).
  - `QuestConfig.kt` — Parent remote config & daily override models + JSON parser.
  - `QuestionHistoryTracker.kt` — Persistent seen-question history tracker ensuring zero repeats until a pool is exhausted.
  - `QuizSessionEngine.kt` — Configurable multi-question unlock session engine (default 4 of 5 correct to unlock).
  - `DailyChallengeSelector.kt` — Deterministic local-date rotation + remote config/override filtering & custom question support.
  - `SimonSaysEngine.kt` — Pure-Kotlin 3-round D-pad Simon Says state machine (configurable round lengths; current-round retry on mistake).
  - `UnlockStreakTracker.kt` — Pure-Kotlin daily unlock & streak tracker with `UnlockStorage` abstraction and streak-preserving `relockToday`.
- `app/src/test/java/com/tvquest/screensaver/engine/` — JUnit test suite (`ContentBankTest`, `DailyChallengeSelectorTest`, `QuestConfigTest`, `QuizSessionAndHistoryTest`, `SimonSaysEngineTest`, `UnlockStreakTrackerTest`).
- `web/` — Cloudflare Pages Parent Admin web app + dual-auth MCP server (`web/build.mjs`, `web/mint-mcp-token.mjs`, `web/public/index.html`, `web/public/_worker.js`, `web/public/mcp.js`, `web/public/catalog.json`, `web/test/mcp.test.mjs`).
- `workers/question-generator/` — Scheduled Cloudflare Worker (`tv-quest-question-generator`, weekly cron `0 9 * * 0`) using Workers AI (`@cf/meta/llama-3.1-8b-instruct`) to append deduplicated age 7–10 riddles & trivia into `TV_QUEST_CONFIG` KV.

## MCP Auth & Instant OAuth Revocation

- **Mint/rotate static bearer token:** Run `node web/mint-mcp-token.mjs` (copies raw token to Windows clipboard without printing it and outputs `MCP_BEARER_HASH=pbkdf2$...` for Cloudflare Pages secrets).
- **Instant OAuth revocation (without affecting static bearer token):** Rotate `MCP_JWT_SECRET` in Cloudflare Pages secrets for `android-parent` and/or delete `oauth:*` keys from KV namespace `TV_QUEST_CONFIG`. All OAuth access and refresh tokens are invalidated immediately while the static bearer token continues working unchanged.

## Rules (do not regress)

- Public repo safety: never include personal names, family info, private IPs, or secrets in code, fixtures, docs, or commit messages.
- Default branch is `master` (never `main`).
- Core screensaver works offline with cached settings; remote sync degrades honestly when unreachable. No analytics, no personal data.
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
