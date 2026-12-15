# SHIFT — physical TV validation record (M12)

The project testing policy and the product spec §11/§13 require a real TV with its standard remote before release. This file
records what has and has not been checked. **Do not tick an item unless someone actually did it on a TV.**

Status as of 2026-12-15: **partial**. Three real TVs have run the app; there is no complete, item-by-item
remote/focus pass recorded, and several items below are untested.

## Devices

| # | Device | Android | Connection | Used for |
|---|---|---|---|---|
| 1 | Sony BRAVIA 4K UR3 | 10 | adb over Wi-Fi | M3 board/focus (user-confirmed), M5 process-kill restore and corrupt-save dialog, M6 results (instrumented tests + screenshot) |
| 2 | "Smart TV Pro" (G09_4K_GB, TCL-based Google TV), 3840×2160 panel, 1080p UI | 12 | adb over Wi-Fi | Screenshot pass of every screen except campaign-complete; slow-device ANR and dialog-Back bugs found and fixed (73175ba); sound effects and music confirmed by the user |
| 3 | Xiaomi MiTV-MOOQ0, 1920×1080 at 320 dpi | 10 | adb over Wi-Fi | 720p rendering check (screenshots), Reduced-motion toggle |

An emulator (Medium_Phone_API_37.0) was used during M7–M10. It is not evidence of TV compatibility.

## Checklist

Legend: **Seen** = screenshot or log captured as a screenshot or log on a TV · **User** = reported by the user after trying it
on a TV · **—** = not tested.

### Screens (appearance vs design/shift-prototype.html)

| Item | Result | Device |
|---|---|---|
| Welcome, How to play, Home | Seen, matches | 2 |
| Levels path (locked / next / stars) | Seen, matches | 2 |
| Progress, Settings, Reset dialog | Seen | 2 |
| Gameplay board, Pause, Restart/Leave dialogs, Welcome-back sheet | Seen | 2 |
| Daily screen, Start-Daily guard dialog | Seen; right panel empty by decision (calendar/streak cut) | 2 |
| Results (1 and 3 stars), chapter card | Seen | 2 |
| Campaign complete | — (deferred by user) | — |
| 720p rendering (Welcome, How to play, Home, Game, Pause, Leave dialog, Settings; display set to 1280×720 via `wm size`, then reset) | Seen, no clipping, focus rings intact | 3 |
| Reduced-motion toggle flips On/Off in Settings | Seen; slide animation under reduced motion not judged | 3 |

### Remote and focus

| Item | Result | Device |
|---|---|---|
| D-pad moves focus only, never slides a tile | User (M3); scripted D-pad/OK solves of levels 1–5 behaved correctly | 1, 2 |
| OK slides a legal tile; illegal OK gives feedback, no state change | User (M3) | 1 |
| BACK pauses in game; BACK closes dialogs without leaving the app | Seen after fix (Reset dialog) | 2 |
| BACK on Home leaves the app (exit guard) | Seen to leave the app | 2 |
| Focus visible on cards, nodes, dialogs, settings, board | Seen in screenshots | 2 |
| Rapid repeated OK / input during animation | — | — |
| Long-press / key repeat on D-pad | — | — |

### Lifecycle and persistence

| Item | Result | Device |
|---|---|---|
| Process kill mid-game restores board, moves, time | Verified (M5) | 1 |
| Corrupt save shows notice, no crash | Verified (M5) | 1 |
| Progress survives app restart | Seen (relaunch kept 2 solved levels) | 2 |
| TV sleep / wake, HDMI input switch, return to app | — | — |
| Daily date rollover at 00:00 UTC | — (unit tests only) | — |

### Audio

| Item | Result | Device |
|---|---|---|
| Sound effects and music play | User | 2 |
| Focus tick and menu-select cues (7501d56) | — not yet heard | — |
| Menu track (40% volume) and game track (50% volume, 28% under the pause sheet) with a crossfade on entering/leaving the board | Both players created and the crossfade state seen on the device (`dumpsys media.player`: game 0.50, menu 0, paused); never heard or judged by ear | 3 |
| No-audio-output notice on Settings | built; not shown on TV 3 (which has audio output), so no false positive there; the actual "no output" state never seen on a TV | 3 |

### Performance

| Item | Result | Device |
|---|---|---|
| Level catalog freeze on first game | Fixed: was ~18 s (ANR), now ~1 s | 2 |
| Frame pacing during tile slide and confetti | — | — |

### Build

| Item | Result |
|---|---|
| `./gradlew testDebugUnitTest` | passes (2026-12-15) |
| `./gradlew lintDebug` | 0 errors, 1 warning (unused `tagline` string) |
| `./gradlew assembleRelease` | builds an unsigned APK; not installed or run on a TV |
| `./gradlew connectedDebugAndroidTest` | last run during M10 on the emulator; not run since, and not run on a TV with the latest changes |

## Known small issues

- The "Leave this game?" dialog says the board, moves and time are saved even at 0 moves, when nothing has been saved yet (seen on TV 3).

## Before release

- [ ] Run one complete remote-only pass on a real TV (every row above marked **—**), record the result here.
- [ ] Install and play the release build on a real TV.
- [ ] Campaign-complete screen on a TV.
- [ ] Decide on the Daily right panel (empty today).
- [ ] Sign the release build (no keystore exists in this repo).
- [ ] the product spec §13 "Physical TV device testing has been completed" stays unchecked until the above is done.
