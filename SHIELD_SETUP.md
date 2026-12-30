# Installing the new TV Quest on the Shield

Written 2026-12-23. Nothing from that day's update has run on the real TV yet. These commands were written away from home and have not been run against the Shield.

**Easiest way:** at home, open a new Claude session in this folder and say:

> Follow SHIELD_SETUP.md and install TV Quest on the Shield.

You still need to be at the TV for the "Allow debugging" prompt and the tests.

## Read this first: do not just install over the old version

The signing key that made the version now on the Shield is no longer on this PC. The new version has a different key, so Android is expected to refuse it as an update (`INSTALL_FAILED_UPDATE_INCOMPATIBLE`). The old version has to be uninstalled first, and **uninstalling erases the streak and the seen-question history**. Steps 2 and 5 save them and put them back.

This is a one-time problem as long as `%USERPROFILE%\.android\debug.keystore` on this PC is kept.

## Before you start

- The PC and the Shield are on the same home network, and the Shield is awake.
- On the Shield, Developer options has network debugging turned on.
- Until the new version is installed, keep Simon Says at **Expert (6-7-8) or easier** in the parent portal. The old version drops any round longer than 8 steps.

## Install

Run these in PowerShell from this folder, in the same window, one step at a time.

**1. Connect.** The TV may ask "Allow debugging?". Choose Always allow, then run this again. The list should show the Shield as `device`.

```powershell
$t = "$env:USERPROFILE\android-toolchain"; $adb = "$t\sdk\platform-tools\adb.exe"; $pkg = "com.tvquest.screensaver"
$ip = ((Select-String '^shield.ip=' local.properties).Line -split '=', 2)[1].Trim()
& $adb connect "${ip}:5555"
& $adb devices
```

If it can't connect, the Shield's address may have changed. Look it up under the Shield's network settings and update `shield.ip` in `local.properties`.

**2. Save the streak and history.**

```powershell
& $adb shell "run-as $pkg cat shared_prefs/tv_quest_prefs.xml > /sdcard/Download/tvq_prefs.xml"
& $adb pull /sdcard/Download/tvq_prefs.xml "$env:USERPROFILE\Downloads\tvq_prefs.xml"
Get-Content "$env:USERPROFILE\Downloads\tvq_prefs.xml" -TotalCount 15
```

**Stop here if that doesn't print lines of `<map>` text.** The next step erases the original.

**3. Remove the old version.**

```powershell
& $adb uninstall $pkg
```

**4. Install the new version.** Don't open it yet.

```powershell
& $adb install "$t\builds\tv_quest\app\outputs\apk\debug\app-debug.apk"
```

If that file is missing, rebuild it with the command in `AGENTS.md` under "Build / test / sideload commands".

**5. Put the streak and history back.**

```powershell
& $adb push "$env:USERPROFILE\Downloads\tvq_prefs.xml" /sdcard/Download/tvq_prefs.xml
& $adb shell "cat /sdcard/Download/tvq_prefs.xml | run-as $pkg sh -c 'mkdir -p shared_prefs; cat > shared_prefs/tv_quest_prefs.xml'"
```

**6. Turn on the wake-up quest, set the screensaver again, and open TV Quest.** Opening it once is what starts the wake-up feature.

```powershell
& $adb shell appops set $pkg SYSTEM_ALERT_WINDOW allow
& $adb shell settings put secure screensaver_components "$pkg/.TvQuestDreamService"
& $adb shell am start -n "$pkg/.MainActivity"
```

The menu should show the old streak and the latest `Build <sha>` at the bottom (from `1a32134` or later), and the last button should say **"⏰ Wake-up: ON"**.

## Turning on "Quest at TV Wake-up" with the remote

Only needed if step 6 didn't turn it on.

1. Open **TV Quest** from the Shield's apps row.
2. Choose the last button on the right, **"⏰ Turn On Quest at TV Wake-up"**.
3. On the settings screen that opens ("Display over other apps"), allow **TV Quest**.
4. Press **Back**. The button should now say **"⏰ Quest on TV Wake-up: ON"**.

If the settings screen doesn't open, look under Settings > Apps > Special app access > Display over other apps > TV Quest. Names vary a little by Shield version.

## Test it

Today's quest must be unsolved. "Re-lock TV for Today" in the TV Quest menu resets it.

- [ ] Put the TV to sleep, wait a few seconds, and press a button on the remote. The quest should come up. The home screen may flash first.
- [ ] Restart the Shield. The quest should come up again.
- [ ] Solve it, then sleep and wake the TV. The quest should stay away.
- [ ] Leave the TV idle. The TV Quest screensaver should still start.
- [ ] Open **All Gonzos**. Every Gonzo should be on one screen, grouped by tier.
- [ ] Press **Hint (free)** on a question. It should be reachable with the arrows and cost nothing.
- [ ] Answer a question. The explanation should stay up, with **OK, next question** highlighted, until you press OK.
- [ ] On the second question or later, press **Go back**. You should see the earlier question and your answer, be unable to change it, and return to where you were.
- [ ] Play Simon Says. It should run 3 rounds.
- [ ] Play Memory Match.
- [ ] Play **Gonzo Hunt** from the TV Quest menu. All 29 pictures should fit on the screen, and the arrows should reach every one.
- [ ] Open **Gonzo Games**. By default all 12 enabled games should fit on the screen (Catch, Twin, Code, Trail and Spin should stay hidden until enabled in Parent Admin). Once more than 12 games are enabled, verify the grid scrolls smoothly with the D-pad.
- [ ] Play **Gonzo Zoom**. The close-up should stay inside its frame, and "Zoom Out" should be free.
- [ ] Play **Gonzo Bop**. The speed should feel fair with the remote, and leaving Evil Gonzo alone should cost nothing.
- [ ] Play **Gonzo Shuffle**. The box swaps should look smooth enough to follow.
- [ ] Play **Gonzo Puzzle**. The picked piece and the locked green pieces should be easy to tell apart.
- [ ] Play **Gonzo Maze**. The arrows should steer, and OK should show the way.
- [ ] Try Gonzo Battle, Impostor, Lineup, Flash and Scramble too. They haven't been seen on a TV either.
- [ ] Enable (or force) **Gonzo Catch**, **Gonzo Twin**, **Gonzo Code**, **Gonzo Trail**, and **Gonzo Spin** in Parent Admin and try each on the TV:
  - **Gonzo Catch**: Left/Right slides smoothly across all 5 lanes; falling speed feels fair; dodging Evil Gonzo costs nothing.
  - **Gonzo Twin**: Board A and Board B fit cleanly side-by-side; picking the shared Gonzo on Board B highlights both copies.
  - **Gonzo Code**: Picking 3 suspects, Check Code, Undo, and free Peek Spot #1 all navigate cleanly with D-pad + OK; clues appear on the right.
  - **Gonzo Trail**: Glowing path previews clearly, "I'm Ready!" / OK works, arrows walk the path, and OK peeks the path for free.
  - **Gonzo Spin**: 3×3 ring + center Target fit cleanly; pressing OK on STOP! registers hits and misses accurately.
- [ ] Listen to the Simon Says tones. All four directions should sound right every time.

The Home button still leaves the quest. That is by design.

If the quest doesn't come up on wake, tell Claude what you saw: nothing at all, a flash of the quest, or the quest appearing late.

## What changed on 2026-12-23

- **TV app:** All Gonzos screen, Simon Says always 3 rounds, free hints, explanations that stay up until you press OK, Memory Match as the fourth game, and the quest at wake-up.
- **Parent portal (live):** harder Simon levels (Hard 5-6-7, Expert 6-7-8, Master 7-8-9, Legend 8-10-12), plus Memory Match on/off and difficulty.
- **Browser version (live):** its own address, behind the owner-only login. Its streak is separate from the TV's. It has the same OK button after each answer.
- **Portal security:** the portal's `pages.dev` address used to open with no login. It now needs the same login as the custom domain. TV sync was checked afterwards and still works.
- **Weekly question generator (live):** no longer resets newer settings such as the Memory Match difficulty. Its first run since the fix is Sunday 2026-12-27.
- **This PC:** the Android build tools were missing, so they were downloaded again to `%USERPROFILE%\android-toolchain`.
