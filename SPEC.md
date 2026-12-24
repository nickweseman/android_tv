# TV Quest — Android TV Daily Challenge Screensaver

## Overview & Goal

**TV Quest** is a playful, interactive Android TV screensaver (`DreamService`) designed for elementary-age kids (ages 7–10) on an Nvidia Shield TV (Android 11). When the TV wakes or enters screensaver mode each day, kids solve a quick, remote-friendly daily challenge — rotating across riddles, kid-friendly trivia, and a D-pad Simon Says mini-game — to unlock TV time for the day and build a daily streak.

## Target Platform & Constraints

- **Target device:** Nvidia Shield TV running Android TV (Android 11 / API 30).
- **SDK targets:** `minSdk = 26`, `compileSdk = 34`, `targetSdk = 34`.
- **Input:** Standard Android TV remote (D-pad Up/Down/Left/Right, Center/OK, Back). Zero on-screen typing required.
- **Lock model:** Playful interactive `DreamService` (`isInteractive = true`). Solving today's challenge unlocks the screensaver for the remainder of the local calendar day (`YYYY-MM-DD`). Pressing the remote's Home button remains an OS-level escape hatch (standard Android TV behavior).
- **Offline & private:** Core screensaver works 100% offline with built-in content bank; optional Phase 4 remote parent-admin config syncs settings/overrides when online and degrades honestly to local cache when offline. No personal data in repo or public endpoints.

## Core Features

1. **Daily Rotating Challenge (deterministic by local date)**
   - **Riddle Vault:** Curated age 7–10 riddles with 4 large D-pad answer tiles (2x2 grid). Wrong answers shake gently, disable the guessed option, and reveal a hint so kids never get stuck.
   - **Brainy Trivia:** Curated kid-friendly trivia (animals, space, dinosaurs, science, geography) in the same 2x2 D-pad layout, showing a short "Did you know?" fact on win.
   - **D-Pad Simon Says:** 4-direction color/sound sequence mapped directly to the remote's D-pad (Up, Right, Down, Left) across 3 escalating rounds (3, 4, and 5 steps).
2. **Daily Unlock & Streak Tracking**
   - Solving today's quest plays a celebratory animation (confetti/starburst), updates the daily streak (consecutive calendar days solved), saves today's unlocked date in `SharedPreferences`, and dismisses the screensaver after a short celebration (or OK press).
3. **Chill Mode (Already Unlocked Today)**
   - If the screensaver activates again later on the same day, it displays a dark, burn-in-safe drifting clock with a "TV Unlocked Today" + streak badge. Any D-pad/OK press dismisses immediately, with an optional "Bonus Quest" button for extra play.
4. **Companion TV Launcher / Settings Activity**
   - Appears in the Android TV Apps row.
   - One-click shortcut to Android TV's Screensaver settings (`Settings.ACTION_DREAM_SETTINGS`).
   - "Preview Today's Quest" button to launch/test the interactive screen immediately.
   - "Re-lock for Today" button to reset today's unlock state (for testing or extra practice).
   - Sound effects toggle (on by default; synthesized tones via Android audio APIs, no external audio files).
   - Non-printing `Build <7-char sha>` footer.

## Phases & Exit Criteria

### Phase 0 — Repo & Android Toolchain Setup
- Initialize git repo (`master` branch) and day-one files (`.gitattributes`, `.gitignore`, `SPEC.md`, `AGENTS.md`, `CLAUDE.md`).
- Install/configure portable JDK 17 + Android SDK command-line tools (`platform-tools` / `adb`, `platforms;android-34`, `build-tools;34.0.0`) locally without modifying system-wide Java.
- Create public GitHub repo `android_tv` and push Phase 0.
- **Exit criteria:** `adb` and Android SDK tools work locally; Phase 0 committed and pushed to `master`.

### Phase 1 — Core Game Engine & Content Bank
- Scaffold Gradle/Kotlin Android project (`app/`).
- Implement pure-Kotlin game engine:
  - Daily challenge selector (deterministic rotation by local `YYYY-MM-DD`, cycling Riddle → Trivia → Simon Says).
  - Curated content bank (60+ age 7–10 riddles with hints and trivia questions with fun facts).
  - Simon Says state machine (3 rounds: lengths 3, 4, 5; deterministic or seeded step generation, input validation, mistake retry).
  - Daily unlock & streak tracker (date comparison, consecutive day increment, gap reset).
- Comprehensive JUnit unit test suite covering all engine logic and content integrity (no duplicate prompts, valid answer indices, non-empty hints/facts).
- **Exit criteria:** `./gradlew testDebugUnitTest` passes with 100% green tests.

### Phase 2 — Android TV UI & Interactive DreamService
- Build 10-foot living-room UI (dark midnight theme, animated starfield, chunky D-pad focus rings, confetti celebration, synthesized chimes).
- Implement interactive `DreamService` (`isInteractive = true`) hosting Locked Quest mode and Chill Unlocked mode.
- Implement Companion TV Launcher / Settings activity with `Build <sha>` footer.
- **Exit criteria:** `./gradlew testDebugUnitTest assembleDebug` succeeds cleanly with zero errors.

### Phase 3 — Shield TV Sideload & Real-Device Verification
- Connect PC to Nvidia Shield TV over LAN via `adb connect <ip>:5555`.
- Install debug/release APK and configure TV Quest as the Shield TV screensaver.
- Verify on real TV hardware with the Shield remote: readability from couch, D-pad focus/navigation across all 3 challenge types, unlock-for-today persistence, chill mode on re-trigger, and Home escape hatch.
- **Exit criteria:** Confirmed working smoothly on the Shield TV; any polish tweaks committed and documented.

### Phase 4 — Parent Admin Web App & Remote Config Sync
- Build a Cloudflare-hosted Parent Admin web app deployed to the custom domain (protected by Cloudflare Access for admin edits) with `Build <7-char sha>` footer.
- Features:
  - Configure game/riddle settings (enabled challenge types, Simon Says difficulty/round lengths, sound defaults, daily rotation mode).
  - Manage/select which riddles & trivia are active (enable/disable built-in items and add custom parent riddles/trivia).
  - Remote screensaver override (unlock TV for today, re-lock TV for today, or force a specific challenge for today).
- Wire the Shield TV app to sync parent config + overrides cleanly on wake/screensaver start (with honest offline fallback to cached settings).
- Provision Cloudflare hosting, storage, DNS/custom domain, and Access via Cloudflare MCP/API.
- **Exit criteria:** Parent admin page live on the custom domain, Access-protected, and end-to-end override + settings sync verified on the Shield TV.

## Approved Decisions

- **2026-12-21:** Interactive `DreamService` (`isInteractive = true`) with Home button remaining an OS escape hatch (no custom launcher replacement).
- **2026-12-21:** Daily rotating mix of Riddle Vault, Brainy Trivia, and D-Pad Simon Says, targeted at elementary ages 7–10.
- **2026-12-21:** Target hardware is Nvidia Shield TV (Android 11 / API 30) on the local LAN.
- **2026-12-21:** Added Phase 4 — Cloudflare-hosted Parent Admin page on the custom domain to configure games/riddles, toggle/curate active items, and remotely override the screensaver.
- **2026-12-21:** Expanded built-in bank to 180 questions (90 riddles + 90 trivia), added persistent seen-question history tracking so questions never repeat until the full pool is exhausted, and upgraded Riddle/Trivia unlock rule to 4 out of 5 correct (configurable in Parent Admin).
- **2026-12-21:** Added dual-auth `/mcp` endpoint (static bearer token + OAuth 2.1 with PKCE S256 & DCR) on the Parent Admin Pages app, plus a weekly scheduled Cloudflare Workers AI generator (`tv-quest-question-generator`) to keep adding fresh age 7–10 questions into KV.
- **2026-12-21:** Next session enhancement — Simon Says should not be excluded from the 5-question unlock session; instead, 1 or 2 of the 5 challenges in a session should be Simon Says, appearing at random positions (when Simon Says is enabled). Superseded 2026-12-23.
- **2026-12-23:** Simon Says always plays 3 rounds everywhere; a Riddle/Trivia session holds exactly one 3-round Simon game. Added harder Simon levels, Memory Match as the fourth game, a free hint button, an all-Gonzos gallery, the quest opening when the TV wakes, and a browser version on its own Access-protected domain.
- **2026-12-24:** Added Gonzo Hunt as the fifth game (requested because Memory Match's use of the whole Gonzo cast was a hit) and a view-only Go back button in quizzes.
