# AGENTS.md

Interactive Android TV screensaver ("TV Quest") for Nvidia Shield TV (Android 11) where kids (ages 7–10) solve a daily rotating riddle, trivia question, or D-pad Simon Says mini-game to unlock TV time for the day and build a daily streak.

## Status (as of 2026-12-21)

- **Phase 0 (Repo & Android Toolchain Setup):** Complete — repository initialized on `master`, day-one files created, portable Temurin JDK 17 (`17.0.21.1`) and Android SDK (`platform-tools` / `adb` 37.0.3, `platforms;android-34`, `build-tools;34.0.0`) installed under `%LOCALAPPDATA%\Android\`, and public GitHub repo `android_tv` created.
- **Tests:** Not yet created (Phase 1).

## Where work picks up next

Begin **Phase 1 — Core Game Engine & Content Bank** (scaffold Gradle/Kotlin project, build daily rotating challenge engine + 60+ curated age 7–10 riddles/trivia + D-pad Simon Says state machine + daily unlock/streak tracker, and pass full JUnit test suite) after user sign-off.

## Layout

- `SPEC.md` — Product specification, phases, exit criteria, and approved decisions.
- `AGENTS.md` — Project state, environment notes, and phase handoff.
- `CLAUDE.md` — Points to `@AGENTS.md`.
- `.gitattributes` — Enforces LF line endings (`* text=auto eol=lf`).
- `.gitignore` — Excludes Gradle/Android build outputs, keystores, local properties, and local agent configs.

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
- **Target Device:** Nvidia Shield TV (Android 11 / API 30) on local LAN, connected via ADB over Wi-Fi (`adb connect <ip>:5555`).

## Decided: do not raise again

- Custom launcher replacement / kiosk lock — declined 2026-12-21 — playful interactive `DreamService` with Home as OS escape hatch is preferred.

## History

- **2026-12-21:** Project initialized and plan approved.
