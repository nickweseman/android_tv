# AGENTS.md

Interactive Android TV screensaver ("TV Quest") for Nvidia Shield TV (Android 11) where kids (ages 7–10) solve a daily rotating riddle, trivia question, or D-pad Simon Says mini-game to unlock TV time for the day and build a daily streak.

## Status (as of 2026-12-31)

- **Phase 0 (Repo & Android Toolchain Setup):** Complete (`6f8ff3e`). Portable Temurin JDK 17 (`17.0.21.1`) and Android SDK (`platform-tools` / `adb` 37.0.3, `platforms;android-34`, `build-tools;34.0.0`) installed under `%LOCALAPPDATA%\Android\`; Shield TV ADB Wi-Fi connection verified (`SHIELD Android TV`, Android 11 / API 30).
- **Phase 1 (Core Game Engine & Content Bank):** Complete (`476902c`). Gradle 8.7 / AGP 8.5.2 / Kotlin 1.9.24 Android project scaffolded (`minSdk = 26`, `compileSdk = 34`, `targetSdk = 34`), pure-Kotlin engine & unit tests.
- **Phase 2 (Android TV UI & Interactive `DreamService`):** Complete (`56803b0`). 10-foot dark living-room UI, interactive `TvQuestDreamService`, `QuestPreviewActivity`, and Companion TV Launcher/Settings (`MainActivity` with `Build <sha>` footer).
- **Phase 3 (Shield TV Sideload & Real-Device Verification):** Complete — verified live on Nvidia Shield TV (Android 11 / API 30); fixed 540dp TV vertical clipping on long 3-line riddles (`r03`).
- **Phase 4 (Parent Admin Web App, 4-of-5 Quiz, 180-Question Bank, Remote Sync, Dual-Auth MCP & AI Generator Worker):** Complete (`5ef5857`, `34c214c`).
  - Expanded built-in bank to 180 curated age 7–10 items (90 riddles + 90 trivia), added persistent seen-question history (`QuestionHistoryTracker`), and upgraded Riddle/Trivia unlock to 4-of-5 correct (`QuizSessionEngine`, configurable).
  - Built and deployed Cloudflare Pages Parent Admin (`android-parent`, `web/`) on the custom domain with KV (`TV_QUEST_CONFIG`) and `Build <7-char sha>` footer.
  - Wired Shield TV async remote config sync (`RemoteConfigStore` -> `/api/tv-config` with bearer token, 3.5s timeout, `SharedPreferences` cache, honest offline fallback).
  - Added dual-auth `/mcp` endpoint (PBKDF2-SHA256 static bearer token + OAuth 2.1 with PKCE S256, DCR, least-privilege scopes `tvquest:read`/`tvquest:write`, `aud` binding, rotating refresh tokens) and 7 MCP tools (`get_config`, `list_questions`, `set_override`, `update_settings`, `toggle_question`, `add_custom_question`, `delete_custom_question`).
  - Deployed scheduled Cloudflare Workers AI generator (`tv-quest-question-generator`, weekly cron `0 9 * * 0`, `@cf/meta/llama-3.1-8b-instruct`) appending deduplicated age 7–10 questions into `TV_QUEST_CONFIG`.
- **Gonzo TV Quest (Special) Full 27-Gonzo Roster, AI Cartoon Generator & Simon Chime Fix (2026-12-21 — `8026666`..`31e94be`; two Gonzos were added later, see below):**
  - Expanded built-in Gonzo roster to all **27 official Gonzos** across all **8 rarity tiers in order** (**God → Angel → Mythic → Legendary → Epic → Rare → Common → Origonzo**):
    - **God (1):** God Gonzo (text-only for now; reserved for hand-drawn art).
    - **Angel (2):** Super Gonzo, Omega Gonzo.
    - **Mythic (3):** Crimson Gonzo, Minecraft Gonzo, Pensal Gonzo.
    - **Legendary (3):** Origami Gonzo, Gorilla Gonzo, N.O. Gonzo.
    - **Epic (7):** Gunzo, Balls Gonzo, Butt Gonzo, Lazy Gonzo, Gaming Gonzo, MrBeast Gonzo, 67 Gonzo.
    - **Rare (5):** Muscular Gonzo, Chef Gonzo, Snacking Gonzo, OG, OG Gonzo.
    - **Common (5):** Gonzo, Baby Gonzo, Rocky Gonzo, Evil Gonzo, Oznog.
    - **Origonzo (1 — bottom tier, even more common than Common):** Original Gonzo (OG) (`gonzo_origonzo.png`).
  - Added/updated cartoon illustrations (`res/drawable-nodpi/gonzo_*` and `web/public/gonzo/`): 15 AI-generated (`super`, `omega`, `crimson`, `minecraft`, `pensal`, `origami`, `gorilla`, `no`, `muscular`, `chef`, `og`, `og_gonzo`, `rocky`, `evil`, `oznog`) + custom 2D vector-rendered PNGs (`gonzo_pizza.png`, `gonzo_snacking.png`, `gonzo_baby.png`, `gonzo_origonzo.png`, plus redesigned goofy smiley-face `gonzo_butt.png` and `gonzo_balls.png`). Fixed **Pizza Gonzo** (`gonzo_pizza.png`) holds a cheesy pepperoni pizza on a wooden peel and is mapped to both `gonzo_pizza` and existing custom KV key `gen_mxxvxh2g0a76dc` on Android (`QuestController.kt`) and web (`index.html`, `_worker.js`) so it is never confused with Chef Gonzo.
  - Expanded `GonzoBank.kt` to **43 built-in questions** (26 official picture rounds + 17 lore/rarity/count questions including total count = 27 across 8 tiers, God Gonzo / Origonzo Gonzos / rarity-order questions, and tier identification like Crimson Gonzo → Mythic).
  - Added **"🌟 Gonzo TV Quest (Special)"** button to `MainActivity`, side-by-side cartoon picture card in `QuestController` (6-question special session, 4/6 to win, 540dp-safe layout), and `ChallengeType.GONZO` + `imageKey` support in `QuestConfig` / `DailyChallengeSelector`.
  - Updated Cloudflare Pages Parent Admin (`web/`) and MCP server (`web/public/mcp.js`) with a **`🌟 + New Gonzo Question`** creator, live Gonzo character picture picker grouped by rarity tier + **"✨ Generate for me"** via Cloudflare Workers AI (`@cf/black-forest-labs/flux-1-schnell` with `steps: 4`, saved to `TV_QUEST_CONFIG` KV as `gonzo_img:<key>`, with exact HTTP/JSON error reporting), `🌟 Gonzo Special` bank tab with thumbnails, and `GONZO` override/MCP tool support.
  - Attached the **Workers AI (`AI`)** binding to `android-parent` Cloudflare Pages (Production & Preview) and wired Shield TV `RemoteConfigStore` to prefetch & cache AI-generated `gen_*` Gonzo images via `GET /api/tv-config?image=<key>` (`cacheDir/gonzo_images/`, offline-safe after sync).
  - Fixed Simon Says chime consistency in `SoundEffects.kt`: pre-synthesized 48 kHz PCM buffers (native Android TV HDMI sample rate), instant track preemption on rapid D-pad presses (eliminating serial queue lag), and 4 distinct non-octave tones (`UP` E5, `RIGHT` C5, `DOWN` G4, `LEFT` D4).
  - Split seen/total question counters in `MainActivity.kt` (`📚 X/180 Questions Seen · 🌟 Y/43+ Gonzo Seen`) and Parent Admin `bankStats` so standard Riddles & Trivia and Gonzo Special questions are tracked separately.
  - Saved Shield TV LAN IP in gitignored `local.properties` (`shield.ip`) and sideloaded `Build 31e94be` debug APK onto Shield TV (`Success`).
- **Four games, free hints, wake-up quest & browser version (2026-12-23):**
  - **Simon Says is always 3 rounds** (`DailyChallengeSelector.normalizeSimonLengths`). Standalone replays a missed round. Inside a Riddle/Trivia session there is exactly one Simon game: it plays all 3 rounds once and needs 2 clears (`SIMON_ROUNDS_TO_PASS`) for its one point. Gonzo Special sessions stay pure 6-question quizzes.
  - **Harder Simon levels** in Parent Admin: Hard 5-6-7, Expert 6-7-8, Master 7-8-9, Legend 8-10-12 (2-12 steps allowed). TV builds before this one drop any round over 8 steps.
  - **Memory Match** is the fourth game and joins the daily rotation (`enabledTypes.memoryMatch`, `matchPairs` 4/6/9/12). Misses allowed are twice the pair count; running out deals a fresh board.
  - **Free hint button** on every riddle, trivia and Gonzo question. It never costs a point.
  - **Questions wait for OK:** after an answer, the explanation stays up until the player presses OK (the hint button becomes "OK, next question"). Never auto-advance here. TV and browser.
  - **All Gonzos gallery** (`GonzoGalleryActivity`, data in `GonzoRoster.kt`): every Gonzo by tier on one screen.
  - **Quest at TV wake-up** (`WakeQuestService`, `BootReceiver`): opens the quest on `ACTION_SCREEN_ON` or boot if today isn't solved. Needs "Display over other apps". Home still leaves the quest.
  - **Browser version** (`play/`): all four games plus Gonzo and the gallery. Reads parent settings, never writes them. Streaks live in that browser and are separate from the TV.
- **Two new Gonzos (2026-12-23):** Prismarine Gonzo (Epic, `gonzo_prismarine`) and Fake Gonzo (Rare, `gonzo_fake`), hand-coded vector art. Roster is now **29 official Gonzos** (8 Epic, 6 Rare) and `GonzoBank.kt` has **47 questions** (g44-g47 are new). Gallery tiles shrank from 78dp to 71dp so the 12-tile bottom row fits; 12 per row is the limit. Browser gallery tiles went from 96px to 88px for the same reason. Committed as `2bc94c2`, pushed and deployed; the built APK is `Build 2bc94c2`. The browser gallery was checked at 1280x720; the TV gallery has not been seen on a real screen.
- **Adding another Gonzo, everything to touch:** art in `drawable-nodpi/` and `web/public/gonzo/` (same file); `GonzoBank.kt` (image key in roster order, questions, and the g28 total and hint); `GonzoRoster.kt`; `GonzoArt.kt`; `web/public/_worker.js`; `web/public/mcp.js`; `web/public/index.html` (picker option and image URL); the Gonzo total in `play/build.mjs`; counts in `GonzoBankTest.kt` and `play/test/play.test.mjs`. Gonzo Hunt picks new ones up from the roster; its 8x4 board holds up to 32. Run `node web/build.mjs` to refresh `catalog.json`. Rare, Common and Origonzo share the full 12-tile gallery row, so one more there needs a new row layout.
- **Go back button (2026-12-24):** From the second challenge of a quiz session on, "Go back" shows earlier questions with the choices, the player's pick and the explanation. View only: no re-answering, and Simon Says shows its result and patterns instead of replaying. The "So close" screen has it too. Hidden while Simon Says is being played. Going back never changes the score, and returning restores the exact screen left. The remote's Back key also returns from there. TV (`startLookBack` in `QuestController.kt`) and browser (`startLookBack` in `app.js`). The browser one was checked live; the TV one only compiles and has not been seen on a screen.
- **Gonzo Hunt, the fifth game (2026-12-24):** Every Gonzo with art (29 pictures, Pizza included) is on the board; find 10 by name with 5 misses. A wrong pick says who it really was; running out deals a fresh hunt. In the daily rotation (`enabledTypes.gonzoHunt`, type `GONZO_HUNT`), on the TV menu, in the browser version, Parent Admin and MCP. Rules in `GonzoHuntEngine.kt` and `play/public/engine.js`. Checked live in the browser; the TV screen has not been seen on a real display. TV builds before this one don't know the game, so their rotation differs from the browser's.
- **5 Gonzo Mini-Games (all enabled by default, 2026-12-24):** Added 5 distinct Gonzo mini-games enabled by default (`true`) alongside Gonzo Match and Gonzo Hunt in `QuestConfig.kt`, `web/public/_worker.js`, and `play/public/engine.js` (and toggleable individually under **🌟 Gonzo World Games** in Parent Admin or MCP `update_settings` / `set_override`):
  1. **Gonzo Battle** (`GONZO_BATTLE` / `gonzoBattle`) — 2 Gonzos from different official rarity tiers face off; pick who is rarer (8 wins, 3 misses).
  2. **Gonzo Impostor** (`GONZO_IMPOSTOR` / `gonzoImpostor`) — 4 Gonzos where 3 share a rarity tier; spot the 1 odd one out (6 rounds, 3 misses).
  3. **Gonzo Lineup** (`GONZO_LINEUP` / `gonzoLineup`) — 4 Gonzos from 4 distinct tiers; pick them in order from rarest (#1) to most common (#4), auto-placing #4 after #3 (4 rounds, 4 misses).
  4. **Gonzo Flash** (`GONZO_FLASH` / `gonzoFlash`) — Study a squad of 4–6 Gonzos (6s countdown or "I'm Ready!"), then catch which Gonzo vanished from 4 choices (5 rounds, 3 misses).
  5. **Gonzo Scramble** (`GONZO_SCRAMBLE` / `gonzoScramble`) — Pick scrambled letter tiles in order to spell the pictured Gonzo's name, with a free Next Letter Hint (5 words, 6 misses).
  - Unchecked games stay hidden from daily rotation, TV Bonus Game, the TV menu (`MainActivity.kt`), and the browser home menu (`play/public/app.js`). TV screens (`GonzoMiniGamesUi.kt`) compile and pass unit tests but have not yet been verified on a real TV display.
- **Gonzo Match rename & Gonzo World section (2026-12-24):** Renamed "Memory Match" to **Gonzo Match** across TV, Parent Portal, and Browser UI (internal `MEMORY_MATCH` / `memoryMatch` / `matchPairs` keys unchanged for full backwards compatibility). Grouped all Gonzo games and content (**Gonzo Match**, **Gonzo Hunt**, **Gonzo Battle**, **Gonzo Impostor**, **Gonzo Lineup**, **Gonzo Flash**, **Gonzo Scramble**, **Gonzo Quest**, and **All the Gonzos**) into a dedicated **🌟 Gonzo World** section distinct from **Classic Quests** (Riddle Vault, Brainy Trivia, Simon Says) on the TV menu (`MainActivity.kt` → `GonzoGamesActivity`), Parent Portal (`web/public/index.html`, with no separate "Queued" sub-section), and Browser home page (`play/public/app.js`).
- **5 more Gonzo games (all enabled by default, 2026-12-25):** Skill and action games rather than more rarity quizzes. Rules in `GonzoArcadeEngines.kt` and `play/public/engine.js`; TV screens in `GonzoArcadeUi.kt`.
  1. **Gonzo Zoom** (`GONZO_ZOOM` / `gonzoZoom`): name the Gonzo from a close-up (6 pictures, 4 misses). Wrong picks and a free button zoom out.
  2. **Gonzo Bop** (`GONZO_BOP` / `gonzoBop`): press the arrow where a Gonzo pops up before he ducks (15 bops, 5 misses, speeds up). Evil Gonzo is a trap: leave him alone.
  3. **Gonzo Shuffle** (`GONZO_SHUFFLE` / `gonzoShuffle`): follow the box where a Gonzo hides through the swaps (5 rounds, 3-5 boxes, 3 misses).
  4. **Gonzo Puzzle** (`GONZO_PUZZLE` / `gonzoPuzzle`): swap pieces to fix 2 pictures (3x3). Pieces in the right place lock; free numbers button; no way to lose.
  5. **Gonzo Maze** (`GONZO_MAZE` / `gonzoMaze`): steer to the pizza through 3 growing mazes. Free "show the way"; no way to lose.
  - The daily rotation is now 15 types, so TV builds before this one pick a different daily game than the browser.
  - Bop and Maze own the arrow keys on TV through `GonzoMiniGameHost.onDirection` (set per game, cleared on a win).
  - The TV Gonzo Games menu switches to 4 smaller columns above 6 games so all 12 fit.
  - All five were played to a win in a real browser. The TV screens compile and the rules are unit tested, but none has been seen on a TV.
  - Committed as `63b2392` and pushed. The browser version was confirmed live on that build. Parent Admin deploys from the same push but sits behind Access, so its update was not confirmed. The APK was rebuilt from that commit and is not installed.
- **5 more Gonzo games (all disabled by default, 2026-12-30):** Fresh arcade, perception, deduction, path-memory, and timing games — all default to `false` across Android (`QuestConfig.kt`), Parent Admin (`web/public/_worker.js`, `index.html`, `mcp.js`), and Browser (`play/public/engine.js`) so they stay hidden from the daily rotation, TV menu, and browser home page until turned on individually in Parent Admin or MCP (or tested via `Force Challenge Type Today`). Rules in `GonzoPartyEngines.kt` and `play/public/engine.js`; TV screens in `GonzoPartyUi.kt`.
  1. **Gonzo Catch** (`GONZO_CATCH` / `gonzoCatch`): slide across 5 lanes to catch falling friendly Gonzos (12 catches, 5 misses); dodge Evil Gonzo.
  2. **Gonzo Twin** (`GONZO_TWIN` / `gonzoTwin`): Spot-It style — two side-by-side boards of 6–9 Gonzos share exactly 1 Gonzo; spot the twin (6 rounds, 3 misses).
  3. **Gonzo Code** (`GONZO_CODE` / `gonzoCode`): Mastermind deduction — crack a secret 3-Gonzo lineup from 5–6 suspects using 🟢/🟡/⚫ clues (2 codes, 6 guesses each, free 1-spot peek).
  4. **Gonzo Trail** (`GONZO_TRAIL` / `gonzoTrail`): watch a glowing stepping-stone path across a grid to the pizza, then walk it from memory (3 growing grids, 4 misses, free peek).
  5. **Gonzo Spin** (`GONZO_SPIN` / `gonzoSpin`): one-button arcade timing ring — press OK/STOP right when the spotlight lands on the target Gonzo (8 hits, 4 misses, speeds up gently).
  - Updated `GonzoGamesActivity.kt` to wrap the 4-column grid in a D-pad-scrollable `ScrollView` when more than 12 games are enabled so 13–17+ games never clip on 540dp TV screens.
  - Default rotation stays at 15 types until any of the 5 new games are enabled.
  - All 5 engines and disabled-by-default config behavior are unit tested on Android, Web/MCP, and Browser, and the debug APK builds cleanly. Committed as `1a32134` and pushed to `master` (auto-deploying `android-parent` and `tv-quest-play`). Live Edge browser UI check (Chrome DevTools unavailable on this PC) and real Shield TV check are pending.
- **Adding another mini-game, everything to touch:** engine and TV screen (Kotlin); `ChallengeModels.kt`, `DailyChallengeSelector.kt` and `QuestConfig.kt`; the `when` branches in `QuestController.kt` and `MainActivity.kt` (the compiler flags most misses); the card in `GonzoGamesActivity.kt` (scrolls automatically above 12); `play/public/engine.js`, `app.js` and `index.html`; `web/public/_worker.js`, `mcp.js` and `index.html` (dropdown, checkbox, load, save); rotation/default tests in Android, web and browser suites.
- **Browser footer link to Noah's Snowcones (2026-12-31):** Added a footer link pill in `play/public/index.html` to `https://snowcones.nickweseman.com/` (`Noah's Snowcones`) alongside the existing Chungie Games pill, wrapped in a responsive `.footer-links` flex row, plus a regression test in `play/test/play.test.mjs`.
- **Tests:** 58/58 Android JUnit tests + 9/9 web/MCP Node tests + 12/12 browser-version Node tests passing.

## Where work picks up next

1. **Install on the Shield and verify live (nothing from 2026-12-23 onward has run on the real TV yet):**
   - **Follow `SHIELD_SETUP.md`.** Do not run a plain `install -r`: the original signing key is gone, so the installed build must be uninstalled first, which erases the streak unless `tv_quest_prefs.xml` is saved and restored. Its commands are untested on the device.
   - Ask the user before uninstalling, and only after the saved file is confirmed to have content.
   - Let the TV sleep, wake it with the remote, and confirm the quest beats the home screen. Repeat after a reboot, and confirm it stays away once today is solved.
   - Check the menu (including scrolling when >12 Gonzo games are enabled), gallery (tiles are smaller now; the bottom row holds 12), hint button, Go back button, 3-round Simon Says, Gonzo Match, Gonzo Hunt, the 10 default-on Gonzo games, and the 5 default-off games (Catch, Twin, Code, Trail, Spin) once enabled or forced. For Bop and Catch, check speed feels fair with the remote; for Shuffle, check the swaps are smooth.
   - Verify the 5 new games in Microsoft Edge on the live browser app once enabled (or forced) in Parent Admin, and confirm all 5 stay unchecked/hidden by default before enabling.
   - Still unconfirmed from 2026-12-21: Simon chime consistency, and MCP over OAuth in Gemini.
2. **Check the weekly generator** after its first run with the settings fix (Sunday 2026-12-27): `matchPairs` and `enabledTypes.memoryMatch` should be unchanged in `TV_QUEST_CONFIG`.
3. **Future Gonzo art:** **God Gonzo** is intentionally text-only for now so the user's son can draw him; once a drawing is ready, add it as `gonzo_god` using the "Adding another Gonzo" list above (he is already in the roster and the total, so those counts stay the same).

## Layout

- `SPEC.md` — Product specification, phases, exit criteria, and approved decisions.
- `AGENTS.md` — Project state, environment notes, and phase handoff.
- `SHIELD_SETUP.md` — Step-by-step Shield install, wake-up setting and test checklist.
- `CLAUDE.md` — Points to `@AGENTS.md`.
- `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `gradlew` / `gradlew.bat` — Gradle 8.7 wrapper & root build config.
- `app/build.gradle.kts` — Android application module (`com.tvquest.screensaver`, `BuildConfig.BUILD_SHA` from git HEAD).
- `app/src/main/java/com/tvquest/screensaver/`:
  - `MainActivity.kt` — Companion TV Launcher & Settings dashboard (`Build <sha>` footer, status, preview, bonus cycle, relock, sound toggle, Dream settings shortcut).
  - `TvQuestDreamService.kt` — Interactive `DreamService` (`isInteractive = true`, `isFullscreen = true`, `isScreenBright = true`).
  - `WakeQuestService.kt` / `BootReceiver.kt` — Foreground service that opens an unsolved quest when the TV wakes or boots.
  - `GonzoGalleryActivity.kt` — All Gonzos by tier on one screen.
  - `GonzoGamesActivity.kt` — TV picker showing only parent-enabled Gonzo mini-games.
  - `QuestPreviewActivity.kt` — Fullscreen preview/bonus host sharing `QuestController`.
  - `data/SharedPrefsUnlockStorage.kt` — `SharedPreferences`-backed `UnlockStorage`, `QuestionHistoryStorage`, and sound preference.
  - `data/RemoteConfigStore.kt` — Async `HttpURLConnection` sync with Parent Admin `/api/tv-config` (3.5s timeout, `SharedPreferences` JSON cache, deduplicated daily override application, AI-generated Gonzo image prefetch/cache in `cacheDir/gonzo_images/`, honest offline fallback).
  - `audio/SoundEffects.kt` — Pre-synthesized 48 kHz `AudioTrack` chimes with instant preemption (distinct non-octave direction tones, wrong boop, round clear, victory arpeggio).
  - `ui/StarfieldConfettiView.kt` — Dark midnight twinkling starfield + confetti burst canvas.
  - `ui/UiHelpers.kt` — TV focusable drawables, scale animations, and shake animation.
  - `ui/QuestController.kt` — Shared interactive UI for 4-of-5 Riddle Vault & Brainy Trivia sessions, D-pad Simon Says, Celebration/Retry overlays, and burn-in-safe Chill Mode.
  - `ui/GonzoArcadeUi.kt` — TV UIs for Gonzo Zoom, Bop, Shuffle, Puzzle and Maze.
  - `ui/GonzoPartyUi.kt` — TV UIs for Gonzo Catch, Twin, Code, Trail and Spin.
  - `ui/GonzoMiniGamesUi.kt` — TV UIs for the 5 queueable Gonzo games (Battle, Impostor, Lineup, Flash, Scramble).
- `app/src/main/java/com/tvquest/screensaver/engine/`:
  - `ChallengeModels.kt` — `ChallengeType`, `DpadDirection`, `MultipleChoiceQuestion`, `DailyChallenge`.
  - `ContentBank.kt` & `ContentBankExtra.kt` — 180 curated age 7–10 items (90 riddles with hints, 90 trivia questions with fun facts).
  - `GonzoBank.kt` — 47 built-in Gonzo Special questions (28 official picture rounds across Angel/Mythic/Legendary/Epic/Rare/Common/Origonzo + 19 lore/rarity/count questions covering all 29 official Gonzos including God Gonzo and Original Gonzo (OG)) paired with `res/drawable-nodpi/gonzo_*` (plus fixed `gonzo_pizza.png`).
  - `QuestConfig.kt` — Parent remote config & daily override models + JSON parser.
  - `QuestionHistoryTracker.kt` — Persistent seen-question history tracker ensuring zero repeats until a pool is exhausted.
  - `QuizSessionEngine.kt` — Configurable multi-question unlock session engine (default 4 of 5 correct to unlock).
  - `DailyChallengeSelector.kt` — Deterministic local-date rotation + remote config/override filtering & custom question support.
  - `MemoryMatchEngine.kt` — Pure-Kotlin Memory Match rules and dealing.
  - `GonzoHuntEngine.kt` — Pure-Kotlin Gonzo Hunt rules and dealing.
  - `GonzoMiniGameEngines.kt` — Pure-Kotlin rules and dealing for Gonzo Battle, Impostor, Lineup, Flash, and Scramble.
  - `GonzoArcadeEngines.kt` — Pure-Kotlin rules for Gonzo Zoom, Bop, Shuffle, Puzzle and Maze.
  - `GonzoPartyEngines.kt` — Pure-Kotlin rules for Gonzo Catch, Twin, Code, Trail and Spin.
  - `GonzoRoster.kt` — Every Gonzo by tier, for the gallery and rarity games.
  - `SimonSaysEngine.kt` — Pure-Kotlin 3-round D-pad Simon Says state machine (configurable round lengths; current-round retry on mistake).
  - `UnlockStreakTracker.kt` — Pure-Kotlin daily unlock & streak tracker with `UnlockStorage` abstraction and streak-preserving `relockToday`.
- `app/src/test/java/com/tvquest/screensaver/engine/` — JUnit test suite (`ContentBankTest`, `DailyChallengeSelectorTest`, `GonzoArcadeEnginesTest`, `GonzoBankTest`, `GonzoHuntEngineTest`, `GonzoMiniGameEnginesTest`, `GonzoPartyEnginesTest`, `MemoryMatchEngineTest`, `QuestConfigTest`, `QuizSessionAndHistoryTest`, `SimonSaysEngineTest`, `UnlockStreakTrackerTest`).
- `play/` — Browser version (`build.mjs` reads the Kotlin question bank; `public/engine.js` rules, `public/app.js` UI, `public/_worker.js` read-only API, `test/play.test.mjs`).
- `web/` — Cloudflare Pages Parent Admin web app + dual-auth MCP server (`web/build.mjs`, `web/mint-mcp-token.mjs`, `web/public/index.html`, `web/public/_worker.js`, `web/public/mcp.js`, `web/public/catalog.json`, `web/public/gonzo/`, `web/test/mcp.test.mjs`).
- `workers/question-generator/` — Scheduled Cloudflare Worker (`tv-quest-question-generator`, weekly cron `0 9 * * 0`) using Workers AI (`@cf/meta/llama-3.1-8b-instruct`) to append deduplicated age 7–10 riddles & trivia into `TV_QUEST_CONFIG` KV.

## Deployment, Cloudflare & MCP Operations

- **Cloudflare Pages (`android-parent`):** Auto-deploys from `master` (build command: `node web/build.mjs`, output dir: `web/dist`, KV binding: `TV_QUEST_CONFIG`, Workers AI binding: `AI`, custom domain attached).
  - Required Pages secrets: `TV_SYNC_TOKEN_HASH` (SHA-256 hex of Shield TV `tv.sync.token`), `MCP_BEARER_HASH` (PBKDF2-SHA256 hash), `MCP_JWT_SECRET` (HMAC signing key for OAuth 2.1 tokens).
  - Endpoints: `/api/config` (GET/PUT), `/api/generate-gonzo` (POST, Workers AI `flux-1-schnell` → KV `gonzo_img:<key>`), `/api/gonzo-image/<key>` (GET, behind Access PIN), `/api/tv-config` (GET config JSON or `?image=<key>` JPEG, bearer-authenticated), `/mcp` + OAuth 2.1 endpoints.
- **Cloudflare Pages (`tv-quest-play`):** Browser version. Auto-deploys from `master` (build command: `node play/build.mjs`, output dir: `play/dist`, KV binding: `TV_QUEST_CONFIG`, own custom domain). Publicly accessible (no Cloudflare Access gate as of 2026-12-24; read-only worker — cannot write config).
- **Cloudflare Access layout for Parent Admin:**
  1. Whole host (blank path) on the custom domain, plus the project's `pages.dev` address and its preview subdomains (added 2026-12-23; they were open before): owner-only One-time PIN policy (covers `/`, `/api/config`, `/oauth/authorize`).
  2. `/api/tv-config` and `/mcp`: AI bypass policy (gated by server-side bearer/OAuth auth).
  3. OAuth machine endpoints (`/.well-known/oauth-*`, `/oauth/token`, `/oauth/register`): AI bypass policy.
- **A push to `master` is the whole Cloudflare deploy** (both Pages projects and the scheduled Worker). Never list a deploy command as a step for the owner. The Shield TV app is separate: it is still sideloaded.
- **Scheduled Worker (`tv-quest-question-generator`):** Auto-deploys from `master` through Cloudflare Workers Builds (`npx wrangler deploy --config workers/question-generator/wrangler.jsonc`; build settings live in Cloudflare). It needs no secrets. Its cron must use `SUN`, not `0`, and `workers_dev` stays off so a deploy does not open a public address. Configured in `workers/question-generator/wrangler.jsonc` (`0 9 * * SUN`, Workers AI binding `AI`, KV binding `TV_QUEST_CONFIG`).
- **Mint/rotate static MCP bearer token:** Run `node web/mint-mcp-token.mjs` (copies raw token to Windows clipboard without printing it and outputs `MCP_BEARER_HASH=pbkdf2$...` for Cloudflare Pages secrets).
- **Instant OAuth revocation (without affecting static bearer token):** Rotate `MCP_JWT_SECRET` in Cloudflare Pages secrets for `android-parent` and/or delete `oauth:*` keys from KV namespace `TV_QUEST_CONFIG`. All OAuth access and refresh tokens are invalidated immediately while the static bearer token continues working unchanged.
- **Build / test / sideload commands (PowerShell 5.1):**
  - Android tests & debug APK:
    `$t = "$env:USERPROFILE\android-toolchain"; $env:JAVA_HOME = "$t\jdk-17"; $env:GRADLE_USER_HOME = "$t\gradle-home"; $env:TV_QUEST_BUILD_DIR = "$t\builds\tv_quest"; & "$t\gradle-8.7\bin\gradle.bat" testDebugUnitTest assembleDebug`
  - Sideload APK to Shield TV (first install after 2026-12-23: use `SHIELD_SETUP.md` instead):
    `$t = "$env:USERPROFILE\android-toolchain"; & "$t\sdk\platform-tools\adb.exe" connect <shield-ip>:5555; & "$t\sdk\platform-tools\adb.exe" install -r "$t\builds\tv_quest\app\outputs\apk\debug\app-debug.apk"`
  - Web build & MCP tests:
    `node web/build.mjs; node --test web/test/mcp.test.mjs`
  - Browser version build & tests:
    `node play/build.mjs; node --test play/test/play.test.mjs`
- **Gitignored `local.properties` keys:** `sdk.dir` (Android SDK path), `tv.sync.url` (custom domain `/api/tv-config` URL), `tv.sync.token` (matching `TV_API_TOKEN`), and `shield.ip` (local LAN IP of the Shield TV for ADB sideloading). Without the `tv.sync.*` keys, the APK builds and runs in offline-only mode.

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
- **Project Android Toolchain (moved 2026-12-23):** Lives in `%USERPROFILE%\android-toolchain` (`jdk-17`, `sdk`, `gradle-8.7`, `gradle-home`, `builds`). The old copy under `%LOCALAPPDATA%\Android` disappeared; folders the Claude desktop app makes under AppData can be private to it, so keep the toolchain out of AppData.
- **Signing key:** `%USERPROFILE%\.android\debug.keystore` was regenerated 2026-12-23. Keep it; losing it forces another uninstall. Never commit it.
- **Git author:** Set in the global git config on this PC since 2026-12-23. It was missing before, which made commits fail with "Author identity unknown".
- **OneDrive git quirk:** If git fails writing a reflog, run that command as `git -c windows.appendAtomically=false ...`.
- **OneDrive Gradle Build Quirk:** The workspace lives under OneDrive, so point `TV_QUEST_BUILD_DIR` outside it or file sync locks `build/` artifacts.
- **Target Device:** Nvidia Shield TV (Android 11 / API 30) on local LAN, connected via ADB over Wi-Fi (`adb connect <ip>:5555`).

## Decided: do not raise again

- Custom launcher replacement / kiosk lock — declined 2026-12-21 — playful interactive `DreamService` with Home as OS escape hatch is preferred.

## History

- **2026-12-21:** Project initialized and plan approved (`6f8ff3e`). Completed Phases 1–4 (`476902c`, `56803b0`, `5ef5857`) plus dual-auth MCP/OAuth 2.1 endpoint and scheduled Workers AI question generator (`34c214c`). Verified Phase 3 live on Shield TV (fixed 540dp vertical clipping on long 3-line riddles).
- **2026-12-23:** Four games, free hints, Gonzo gallery, wake-up quest and browser version (`ff3444b`) built, pushed and deployed to Cloudflare. Weekly generator updated so it keeps unknown settings. Parent Admin `pages.dev` address put behind Access. Questions now wait for OK (`6ef40b4`, deployed). Added Prismarine Gonzo and Fake Gonzo (`2bc94c2`, deployed; the built APK is from this commit). Shield install pending (`SHIELD_SETUP.md`).
- **2026-12-25:** Added Gonzo Zoom, Bop, Shuffle, Puzzle and Maze (`63b2392`, pushed; browser version confirmed live). Shield install still pending.
- **2026-12-30:** Added Gonzo Catch, Twin, Code, Trail and Spin (`1a32134`, pushed; all disabled by default) across Android TV, browser app, Parent Admin, and MCP, plus D-pad scrolling in `GonzoGamesActivity` above 12 games and updated `SHIELD_SETUP.md`. Shield install and Edge browser pass pending.
- **2026-12-31:** Added a footer link to Noah's Snowcones (`https://snowcones.nickweseman.com/`) alongside Chungie Games in the TV Quest browser version (`play/public/index.html`) with a unit test in `play/test/play.test.mjs`.
