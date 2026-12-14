# Galaxy TV - Handoff Board

Shared notes for Claude (planner/reviewer) and ChatGPT/Codex (hands-on runner).
Read this file first. When you finish something, update it before you stop.

## Project
Fire TV home-screen app "Galaxy Media" (package com.galaxymedia.tvsetup).
Repo: https://github.com/galaxystreamingservice-droid/galaxy-tv
Builds run on GitHub Actions on every push to `main`. See README.md for features.

## Who does what
- Claude: plan, design, write/review code and files, decide next steps.
- ChatGPT/Codex: run things on the PC - git commit/push, download files, adb installs and Firestick tests, report results.

## Rules
- Never put passwords, tokens, payment details or the private codes file in the repo.
- Push test work to a `test-x.y.z` branch, not `main`, unless the owner says release.
- After any Firestick test, write what happened (pass/fail, error text) under Log below.

## Standing tasks for the runner
1. Git: `git status`, then commit with a clear message and push to the branch named in the task.
2. Files from Claude: they arrive in this folder. Do not overwrite the owner's own edits; check `git diff` first.
3. Firestick test: `adb connect <FIRESTICK_IP>:5555`, `adb install -r <apk>`, launch `com.galaxymedia.tvsetup`, check `adb logcat` for crashes, report.

## Devices and procedure
Use what the project already has: README.md (stick setup, release APKs) and `tools/galaxy-maintain.ps1`
(ADB work, takes `-Ip <stick IP>`). The owner's ChatGPT project already knows the Firestick IP and setup,
so use that and do not invent a new procedure. If anything is missing, ask in the Log instead of guessing.

## Current tasks

### Task 1 (2026-12-13): full test of v0.14.22 on the owner's own Fire Stick [BLOCKED]
Background: v0.14.22 was built on GitHub (release v0.14.22, now marked Pre-release on purpose so family sticks
are NOT offered it until this test passes). Test ONLY on the owner's own stick. Do not touch family sticks.

Safety rules for this test:
- Do not change the owner's name, ZIP, setup code, teams, hidden apps or reminders. In those pop-ups press
  Cancel / Back, never Save.
- Only setting you may change: Settings > Background (and High contrast in step 14). Write down the starting
  value first and put it back at the end (step 19).
- Do not uninstall anything. Do not run "Install / update apps".
- Remote keys over adb: `adb shell input keyevent` 19=Up 20=Down 21=Left 22=Right 23=OK 4=Back 3=Home.
- Screenshots: `tools/galaxy-maintain.ps1 -Ip <IP> -Screenshot` (or `adb exec-out screencap -p > file.png`).
  Save every screenshot in `tools/reports/test-0.14.22/` named by step number (e.g. `05-phone-apps.png`).
- Crash check after every step: `adb logcat -d -b crash` and
  `adb logcat -d | findstr /i "FATAL AndroidRuntime galaxymedia"`. Clear first with `adb logcat -c`.
- For each step write PASS / FAIL / SKIPPED + one line of what you saw in the results table below.

Steps:
1. Prepare: `git pull` on main (repo now has v0.14.22). Download
   https://github.com/galaxystreamingservice-droid/galaxy-tv/releases/download/v0.14.22/galaxy-setup-v0.14.22.apk
   into `tools/reports/test-0.14.22/`.
2. Before installing, record on the stick: current Galaxy Media version
   (`adb shell dumpsys package com.galaxymedia.tvsetup | findstr versionName`), the background setting,
   and the time TiviMate takes to open: `adb shell am force-stop ar.tvplayer.tv` then
   `adb shell am start -W -n ar.tvplayer.tv/.ui.MainActivity` (note TotalTime; if the activity name is wrong,
   use `adb shell cmd package resolve-activity --brief ar.tvplayer.tv` to find it). Press Home after.
3. Install: `adb install -r galaxy-setup-v0.14.22.apk`. Confirm versionName = 0.14.22.
4. Launch Galaxy Media (`adb shell monkey -p com.galaxymedia.tvsetup 1`). Wait 10 s. Screenshot Home.
   PASS = Home shows clock, tiles and chips, no crash.
5. Leave Home alone 3 minutes, then screenshot again and run the crash check (animations, no freeze).
6. Gear menu: move focus to the gear (top right) and press OK. Screenshot. PASS = gold menu with
   "Phone & tablet apps" in it, items split evenly in two columns.
7. Open "Phone & tablet apps". Screenshot. PASS = two panels: Apple (only IPTV Smarters) and Android
   (only XC Player and Galaxy Theater); tiles say "Link coming soon" or show a QR. Press Back.
8. Open Help. Scroll down. PASS = a bar "Get the apps on your phone or tablet" (no QR codes at the bottom
   of Help anymore) and it opens the same screen as step 7. Screenshot both.
9. Open Pay / Renew. Screenshot. PASS = screen opens, no crash, no "Deal" banner (no deal is set).
10. Settings > Background: write down the current value. Pick "Sports stadium". Back to Home, screenshot.
11. Themed pop-ups on Sports stadium: open Settings > (Me) name row so the "What's your name?" card shows.
    Screenshot (PASS = gold card with small round bulb lights around its edge). Type nothing, press Back/Cancel.
    Then open Settings > Accent color: PASS = gold list card, current choice has a tick. Screenshot, press Back.
12. Settings > Background: pick the season / holiday background (Christmas scene). Open the name card again.
    Screenshot. PASS = snow along the top edge, holly in the two top corners, rose-colored label. Cancel.
13. Settings > Background: pick a space background (Galaxy / stars / nebula). Open the name card again.
    Screenshot. PASS = stars on the sides and a faint violet glow, lavender label. Cancel.
14. High contrast ON (Settings), open the name card: PASS = plain system pop-up. Cancel, then High contrast OFF.
15. Typing with the remote: open Settings > Weather city. Focus the text box: PASS = gold box, bright gold
    border when focused, Amazon keyboard opens. Type nothing, press Back twice, then Cancel.
16. Lists: Settings > Hide apps from the shelf: PASS = gold tick list (✓ / ○), OK toggles a tick, Cancel
    closes WITHOUT saving. Settings > My teams > pick any league: PASS = gold league list, then gold team tick
    list; press Cancel (do not Save).
17. All apps: pick a built-in Amazon app and press OK -> PASS = gold card "This is a built-in app". Back.
    Pick any other app -> PASS = gold card "Remove ...?" with Remove / Cancel. Press Cancel ONLY.
18. App closing: open XC (Galaxy 2.0) from Home, wait 10 s, press Home, open Galaxy Theater, wait 10 s.
    Run `adb shell pidof com.nathnetwork.xciptv` (or XC's real package) - PASS = empty (XC was closed).
    Note: only applies if Settings "Clean up when I return home" is on/automatic for this stick.
19. Put Settings > Background back to the value from step 10. Go Home.
20. Speed and memory: repeat the TiviMate timing from step 2 and compare (PASS = not slower by more than
    about 20%). Then `adb shell dumpsys meminfo com.galaxymedia.tvsetup | findstr TOTAL` and write the number.
21. Final full crash check. Copy `adb logcat -d > tools/reports/test-0.14.22/logcat.txt`.
22. Fill in the results table, tick this task, add a Log line. Commit ONLY the HANDOFF.md change and the
    `tools/reports/test-0.14.22/` screenshots/logs to a new branch `test-0.14.22-results` and push.
    Do NOT push to main. Do NOT un-pause the release.

Results (runner fills in):
| Step | Result | What you saw |
|---|---|---|
| 1 | FAIL | Main sync and APK download failed: GitHub could not be resolved. The local v0.14.22 ZIP contained no APK. |
| 2 | SKIPPED | Owner confirmed the target. ADB could not start its daemon and the session denied the connection to port 5555. Baselines remain unknown. |
| 3 | SKIPPED | Installation and installed-version check were deferred. |
| 4 | SKIPPED | Home launch, first screenshot and crash check were deferred. |
| 5 | SKIPPED | Three-minute Home observation and screenshot were deferred. |
| 6 | SKIPPED | Gear menu layout was unverified. |
| 7 | SKIPPED | Apple and Android phone/tablet panels were unverified. |
| 8 | SKIPPED | Help footer and its phone/tablet link were unverified. |
| 9 | SKIPPED | Pay / Renew and Deal banner visibility were unverified. |
| 10 | SKIPPED | Sports stadium selection and Home screenshot were deferred. |
| 11 | SKIPPED | Sports stadium name card and Accent color list were unverified. |
| 12 | SKIPPED | Christmas name card was unverified. |
| 13 | SKIPPED | Space name card was unverified. |
| 14 | SKIPPED | High contrast dialog was unverified. |
| 15 | SKIPPED | Weather city and Amazon keyboard were unverified. |
| 16 | SKIPPED | Hidden-app and team lists were unverified. |
| 17 | SKIPPED | Built-in app and removal dialogs were unverified. |
| 18 | SKIPPED | XC and Galaxy Theater cleanup behavior was unverified. |
| 19 | SKIPPED | Background restoration was unnecessary because no settings were changed. |
| 20 | SKIPPED | TiviMate comparison and Galaxy Media memory measurement were deferred. |
| 21 | SKIPPED | Final crash check and logcat export were deferred. |

Not testable by the runner (owner later): Deals (needs `_deal` in the private codes file), Pay / Renew
"See prices" and "Pay now" codes (needs `_payment.prices` / `payPage`), real phone links, family sticks.

### Task 2 (2026-12-13): review the open questions with Claude [DONE]
Open `IDEAS-REVIEW.md` in this folder. For every row, fill in the "ChatGPT" column with AGREE or DISAGREE and
one or two lines why (or a better option). Add your own top 1-3 ideas or risks in row 14. Do not change
Claude's column. Save the file and commit it together with Task 1's results (same branch
`test-0.14.22-results`). Do this after Task 1, or first if the Fire Stick is not reachable.

## Decisions
- 2026-12-13: v0.14.22 reached main by mistake and published as the family release at 01:52 UTC; Claude
  marked it Pre-release (owner OK) so GitHub "latest" = v0.14.3 again. Release it (mark Latest) only after
  Task 1 passes and the owner says so.

## Log (newest first)
- 2026-12-13: Codex filled in all 14 IDEAS-REVIEW.md rows. Task 1 remains blocked before device testing. Git reported "Could not resolve host: github.com". The owner confirmed the target address, but ADB reported "cannot connect to daemon" and the network check for port 5555 returned "An attempt was made to access a socket in a way forbidden by its access permissions." No Fire Stick connection or setting change occurred.
- 2026-12-13: Claude added Task 1 (full test of v0.14.22) and Task 2 (review IDEAS-REVIEW.md).
- 2026-12-13: Claude -> ChatGPT link tested (new chat, read HANDOFF.md, replied correctly, no files changed).
- 2026-12-13: Handoff board created.
