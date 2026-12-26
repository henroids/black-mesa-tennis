<p align="center">
  <img src="assets/icon_round.png" width="128" alt="Black Mesa Tennis logo: two dot-grid table-tennis paddles, grey and red">
</p>

<h1 align="center">black-mesa-tennis</h1>

<p align="center">
  An unofficial native <b>Android (ARM64)</b> port of <i>Rockstar Games presents Table Tennis</i> (Xbox 360),<br>
  built from the community static recompilation and tuned for Snapdragon handhelds such as the <b>AYN Thor</b>.
</p>

<h3 align="center">
  <a href="docs/INSTALL.md">Install</a> &nbsp;·&nbsp;
  <a href="https://github.com/henroids/black-mesa-tennis/releases/latest">Download</a> &nbsp;·&nbsp;
  <a href="https://github.com/henroids/black-mesa-tennis/issues/new?template=bug_report.md">Report a problem</a>
</h3>

> [!IMPORTANT]
> **This repository contains no game code, data or assets, and never will.**
> You need **your own legally obtained retail copy** of the game, as a disc image (ISO) made from
> your own disc. The build scripts read that ISO on your own computer and turn it into a **game
> pack** for **your own devices**. Please don't ask for, link to or share ISOs, and **don't share
> the game pack** (`TableTennis-game.zip`): it is made from your copy of the game. The app itself,
> here under Releases, has nothing of the game in it and does nothing without your own pack and
> ISO. This project doesn't support piracy in
> any form.

> [!NOTE]
> **Upfront: I didn't write this. Claude, Anthropic's AI, did.** Nearly all of the code here was
> written by AI. See [How this was made](#how-this-was-made) for exactly who did what.

> [!TIP]
> **New here? Start with [the step-by-step install guide](docs/INSTALL.md).** It goes from an empty PC to the first match.

## Contents
- [What it adds](#what-it-adds)
- [Status](#status): [tested devices](#tested-devices), [best settings](#best-settings-for-each-device), [how it got faster](#how-it-got-faster), [every build](#what-each-build-changed)
- [What you need](#what-you-need)
- [Installing](#installing)
- [Settings guide](#settings-guide)
- [Controls](#controls)
- [Known issues](#known-issues)
- [Reporting problems](#reporting-problems)
- [How this was made](#how-this-was-made)
- [Repository layout](#repository-layout)
- [Credits and license](#credits-and-license)

## What it adds

To the [PC port](https://github.com/davidptrssvea/Table-Tennis-Rockstar-PC) it is built from:

- It runs on Android, with controls, sound and screen set up for handhelds.
- From about 20 to 60 FPS on the AYN Thor ([how](#how-it-got-faster)).
- An app with a start screen: disc image, settings, your own graphics drivers, logs.
- Updates from inside the app. The game stays separate, in a pack that only your PC makes.
- Clearer stereo sound for a device's speakers, and screenshots with a button.
- A Windows installer that builds the game pack and puts everything for the device into one folder.

## Status

**Finished (December 26, 2026), playable, and at a steady 60 FPS on the AYN Thor.** Build 124 is the last one planned. [Problem reports](#reporting-problems) are still welcome.

The numbers are from matches at 720p with *Hidden passes* skipped. The game is
limited to 60 FPS.

### Tested devices

| Device | Chip (graphics) | Driver | Build, anti-aliasing | Result |
|---|---|---|---|---|
| **AYN Thor** | Snapdragon 8 Gen 2 (Adreno 740) | Turnip Gen8 V39 | 102, FXAA | **60 FPS** in 98% of 6 minutes. Graphics chip 82% busy |
| **Sony Xperia 1 V** | Snapdragon 8 Gen 2 (Adreno 740) | Turnip Gen8 V39 | 89, Off | **59 to 60 FPS** over 8 minutes, even after the phone lowered its clock. Needs a controller |
| **Retroid Pocket Duo** | Dragonwing Q-7790 (Adreno 722) | **System** | 120 and 122, Off | **55 to 59 FPS** in matches, depending on the match. With older builds and the Performance log on, mostly 50 to 53 |
| Xiaomi Mi Mix 3 | Snapdragon 845 (Adreno 630) | | | Installs. Not played; expect it to be too slow |

Every session, all comparisons, and what was never tested: **[test results](docs/TESTS.md)**. Other devices with a newer Adreno chip may work;
[reports](#reporting-problems) are welcome.

### Best settings for each device

| Setting | AYN Thor | Retroid Pocket Duo | Sony Xperia 1 V | Others |
|---|---|---|---|---|
| Driver | Turnip Gen8 V39 | **System** | Turnip Gen8 V39 | Adreno 740: Turnip Gen8 V39. Else start with System |
| Anti-aliasing | FXAA | **Off** | **Off** | Off, then try FXAA |
| Screen, in Android's settings | 60 Hz | **60 Hz, set by hand** | 60 Hz | 60 Hz |

For all: 720p, *Hidden passes* skipped, *Performance log* off. Turnip drivers are at
[StevenMXZ/Adreno-Tools-Drivers](https://github.com/StevenMXZ/Adreno-Tools-Drivers/releases). [Why these](docs/TESTS.md#best-settings-for-each-device).

### How it got faster

Rallies on the AYN Thor. The whole list is in the [test results](docs/TESTS.md#how-it-got-faster), the reasons in [Performance](docs/PERFORMANCE.md).

| Build | Change | FPS |
|---|---|---|
| about 20 | The game's own 4× smoothing off, so each picture is drawn once | 20 → 29 |
| 30 | No more slow questions to the driver | 29 → 36 |
| 85 | Uploads no longer cut the drawing into pieces | 46 → 52 |
| 88 | Two empty depth pictures aren't copied | 52 → 55 |
| 90 | Finished pictures go straight into textures | 55 → **60** |
| 92, 94 | The same for blur and depth | 60, and the graphics chip 81% busy instead of 96% |

### What each build changed

Newest first. Up to 108 these were test builds, made on the owner's PC. The [development log](docs/DEVLOG.md) has the whole story of each.

<details>
<summary><b>Show the table</b></summary>

| Build | What changed | What came of it |
|---|---|---|
| 124 | A forgotten timer from an old test is gone | The game itself is unchanged |
| 123 | The less copying switch is gone; the graphics thread's load in the log is right | The game itself is as in 120 |
| 122 | Exported logs leave out `hotcode.txt`; credits under Settings › App › About | The game itself is unchanged |
| 121 | A test switch: less copying. Load, temperature and refresh rate in the log | Duo: 55 FPS without, 53 with it. Taken out with 123 |
| 120 | Performance log off by default, sound and graphics threads go first, logs only sent by button | Duo: from about 50 to 55–59 FPS (different matches) |
| 118 to 119 | Never published: updates and logs over Wi-Fi as a backup | Not tried on a device |
| 117 | Build number on the start screen. First release | Works |
| 116 | The app updates itself; the game is in a pack of its own | Works on the Duo |
| 115 | Never published: memory uploaded only after a change | Withdrawn: it damaged a texture in another game |
| 114 | The stick correction out again | The Duo's sticks needed calibrating |
| 113 | A stick correction for the Duo | Wasn't needed |
| 112 | Logs go to the project's own repository | Works |
| 111 | "Settings" no longer cut off | Fixed |
| 110 | A new frame counter | Kept |
| 109 | A new start screen | Kept |
| 108 | *Frame rate* and *Shaders* options out: always 60, always complete | Duo: 53 FPS over 18 minutes |
| 105 to 107 | Prepared graphics programs are kept between starts | Duo: long pauses gone |
| 103 to 104 | Tests for the Duo's crash with Turnip | The system's driver works there |
| 95 to 102 | Search for what else costs time | Nothing more to gain cheaply |
| 91 to 94 | Blur and depth pictures go straight into textures | Thor: chip 96% → 81% busy |
| 89 to 90 | Finished pictures go straight into textures | Thor: 55 → 60 FPS |
| 86 to 88 | Empty depth pictures aren't copied | 52 → 55 FPS |
| 84 to 85 | Uploads before the drawing pass | 46 → 52 FPS |
| 83 | Pong on the start screen | Kept |
| 78 to 82 | Every picture is shown; stereo sound; steadier rhythm | Smoother, less load, clearer ball |
| 75 to 77 | Copies between passes out; the game waits without spinning | +1.4 FPS, a thread from 86% to 21% of a core |
| 72 to 74 | Where does the time go? | The main scene isn't limited by pixels |
| 69 to 71 | Search for the shadows' cost | Under 1 FPS, so they stay |
| 64 to 68 | Screenshots with L3 + R3; the *Hidden passes* switch | Kept |
| 57 to 63 | Three passes nobody sees are skipped | 40.6 → 43.4 FPS |
| 55 to 56 | Unchanged textures aren't converted again; clean-up | 38.5 → 41 FPS |
| 51 to 54 | The graphics chip is the limit after all | The turning point |
| 40 to 50 | Search for a gap that was a wrong clock | No gain |
| 31 to 39 | Fewer waits in the presenter; better logs | No gain by themselves |
| 29 to 30 | Progress is read from memory | 29 → 36 FPS |
| 1 to 28 | Getting it running, and the game's 4× smoothing off | 20 → 29 FPS |

</details>

## What you need

| | |
|---|---|
| **The game** | Your own retail **Xbox 360** disc of *Rockstar Games presents Table Tennis*, **USA or Europe** (Title ID `545407DF`), as an `.iso` image. The build checks it and stops if it is another version. It is only read |
| **A PC**, for the game pack | Windows with WSL2, or Ubuntu 24.04, 64-bit. About **20 GB** free. 1 to 2 hours or more the first time |
| **A device** | Android 10 or newer, 64-bit ARM, Vulkan, a controller, and about 16 GB free while installing |

## Installing

**[The step-by-step guide](docs/INSTALL.md)** has every click. In short:

1. **On the PC, once:** open the Windows installer, **[Install-Table-Tennis.cmd](https://github.com/henroids/black-mesa-tennis/blob/main/Install-Table-Tennis.cmd)**, click its download button (*Download raw file*) and double-click the file. It
   installs Ubuntu if you need it, asks for your disc image, makes your game pack, and puts everything for your device into one folder, `Table Tennis` in Downloads. ([By hand, or on Ubuntu](docs/BUILDING.md).)
2. **On the device:** copy that folder to it, install the app from it, and choose your disc image and the game pack in the app.
3. **Snapdragon 8 Gen 2:** import a Turnip driver under **Settings → GPU driver**.
4. **Play.**

After that the app updates itself. Only if it asks for a new game pack do you need the PC again.

## Settings guide

What each option does. Frame rates are from the AYN Thor in rallies.

| Setting | Options | Effect on playability and frame rate |
|---|---|---|
| **Resolution** | 720p · 1440p (2×) | 1440p renders at twice the width and height: sharper, but much heavier. **Never measured.** |
| **Anti-aliasing** | Off · FXAA · FXAA (extreme) | Edge smoothing applied to the final image. Before the game reached 60 on the Thor, *Off* was worth about +1.3 FPS (not re-measured since). *Extreme* is meant to be smoother and heavier; **never measured.** |
| **Show FPS** | Off · On | Small FPS counter in the corner. No real cost. |
| **GPU driver** | System · imported drivers | On the Thor, Turnip Gen8 V38/V39 are the fastest; Qualcomm's own driver measured much slower there in early builds (~25 FPS) with graphical errors. On the Retroid Pocket Duo it's the other way round: the system driver is the one that works (the Turnip builds tried crash at the first serve). |
| **Hidden passes** | Skipped · Drawn | *Skipped* leaves out rendering work that had no visible effect in testing and copies finished images straight into textures. Over several builds these shortcuts took Thor rallies from around 40 FPS to 60 (not measured as one on/off comparison); *Drawn* turns them all off. It was checked in a few venues and modes only, so if anything looks wrong, set **Drawn** and compare, and please report it. |
| **Performance log** | Off · On | For tests: records where the time goes. Leave it off, also for problem reports: on the Retroid Pocket Duo it takes about half a processor core. |
| **Send logs** | Button | For the project's owner: sends the newest session's logs, and any not sent yet, to his private log repository. Only when pressed, and only with a **GitHub key** for that repository. |
| **Backup: logs to your PC** | Off · On | For the owner, over the home Wi-Fi when GitHub can't be reached. **Not tried on a device.** |

Always on: the limit of 60 FPS, graphics programs prepared before they are used (nothing is missing on the screen, at the price of a stutter the first time), one sample per pixel
instead of the game's 4× smoothing, and the changes listed in [How it works](docs/HOW_IT_WORKS.md#changes-to-the-engine).

## Controls

The game uses a controller, mapped like an Xbox 360 pad. Extra shortcuts while playing:

| Buttons | Action |
|---|---|
| **Back** (tap), or **Select + Start** | Keep playing, or return to the start screen (D-pad to choose, A to confirm, B to keep playing) |
| **L3 + R3** (press both sticks) | Screenshot, saved to `Pictures/TableTennis` with the date and time in the name |
| **Select** | The game's own camera button |

## Known issues

- **60 FPS needs *Hidden passes* skipped** (the default) and a fast chip.
- **Stutters the first time each screen loads** on a new device. The prepared graphics programs are kept, so it goes away. A short pause as a match starts stays.
- **Retroid Pocket Duo:** use the system's driver; the Turnip drivers tried crashed at the first serve. Now and then the screen stays black when the main menu should come: close the app
  and start again. If you can't aim to one side, calibrate the sticks in the device's settings.
- **Flicker when something interrupts the game:** rotating the device, pulling down the
  notification shade or switching apps can make the picture flicker for a moment. Menus can also
  flicker now and then. Normal play isn't affected.
- *Hidden passes: Skipped* has only been checked in a few venues and modes. If something looks
  off, try *Drawn*.

## Reporting problems

**[Report a problem](https://github.com/henroids/black-mesa-tennis/issues/new?template=bug_report.md)** opens a form (you need a free GitHub account). First see whether it is among the [known issues](#known-issues), or in the guide under
[When something goes wrong](docs/INSTALL.md#when-something-goes-wrong). What helps:

1. what happened and where (venue, characters, mode), plus a screenshot (L3 + R3);
2. the device, the driver and the build number from the start screen;
3. the log zip: leave **Settings → Logs → Performance log** off, make it happen again, then **Export logs** there.

Never attach disc images, game packs or other game files. **Up to build 121, a zip made with the Performance log on also has `hotcode.txt`, which is code of the
game: delete it from the zip first.**

## How this was made

This project was built with AI, and I want to be completely clear about that.

**I'm not a programmer.** Nearly all of the code in this repository was written by
[Claude](https://www.anthropic.com/claude), an AI model made by Anthropic. It began in late October 2026
from an empty repository. The commits are authored by Claude, so the history shows exactly what it
wrote and when.

### What Claude did
- **Wrote the code:** the stage 1 and stage 2 build scripts, the Windows installer, the patches
  that make the ReXGlue SDK run on Android's Vulkan drivers, the game-specific patches (such as
  turning off the game's MSAA and calming its GPU-wait loop), and the whole Android app, including
  the launcher, settings, driver import, log export and thread monitor.
- **Did the performance work:** added the profiler and frame-time logging, read the logs I sent
  back, worked out where the bottlenecks were, and took rallies on my AYN Thor from about 20 FPS
  to a steady 60.
- **Did the research:** read the upstream projects (the PC recompilation, ReXGlue, the MCLA
  Android port and other recompilation ports) to work out how to combine them and what they did
  better, and tracked down known upstream issues.
- **Wrote the docs.** Every testing round is written up in the [development log](docs/DEVLOG.md): what we
  tried, what the logs showed, what changed, and also what didn't help.

### What I did
- **Had the idea and set the direction:** porting the PC recompilation to Android so it runs
  natively on my AYN Thor, plus what the app should do and what was worth chasing.
- **Ran every build and tested every one on real hardware.** Claude can't run the Android
  toolchain or touch a device, so I played the builds on my own devices, with the game compiled on
  my PC from my own disc image. (Since build 116, GitHub builds the app without the game.)
- **Reported back:** after each build I sent the logs, screenshots and FPS numbers, and described
  what looked or felt wrong.
- **Made the calls:** the look of the app and its logo, which settings to keep or drop, and the
  trade-offs. For example, I chose to keep the original visuals and shadows instead of trading
  them for frame rate.
- **Decide what ships.** I own the repository and choose what goes in it.

### What that means for you
- The code wasn't written or reviewed by an experienced developer, so expect rough edges and
  read it with that in mind. Issues and fixes are welcome; I'll keep feeding them back to Claude.
- The real heavy lifting was done by the people credited [below](#credits-and-license). This
  port stands on their recompilation, SDK and Android work.

## Repository layout

| Path | What it is |
|---|---|
| `stage1/` | One-time setup: toolchain, ISO check, game recompilation |
| `third_party/mcla/` | The parts of the MCLA Android port that the build needs |
| `stage2/` | Builds the app and the game pack: emulator fixes (`native/`), the Android app and launcher (`app/`) |
| `Install-Table-Tennis.cmd` | The Windows installer, all in one file: your disc image in, a folder with everything for your device out |
| `tools/use_version.sh` | Switch to an earlier build (`bash tools/use_version.sh 61`) |
| `assets/` | Images for this README (original artwork, no game assets) |
| `docs/INSTALL.md` | Step-by-step guide, from an empty PC to the first match |
| `docs/TESTS.md` | All results for all devices, and what was never tested |
| `docs/HOW_IT_WORKS.md` | How the port works, every change, and what the logs say |
| `docs/PERFORMANCE.md` | Where the time goes, and what did not help |
| `docs/RESEARCH.md` | What other projects do |
| `docs/BUILDING.md` | Building by hand, earlier builds, releases |
| `docs/DEVLOG.md` | Every testing round |
| `tools/log_summary.py`, `tools/check_repo.py` | Results table from log zips; the check that runs on every push |
| `CONTRIBUTING.md` | Ground rules for changes |
| `HANDOFF.md` | Notes for whoever goes on with the work, with every build's technical detail |
| `NOTICE.md`, `LICENSE`, `licenses/` | Credits, license, and third-party license texts |

## Credits and license

Built on the work of:
- **[Table-Tennis-Rockstar-PC](https://github.com/davidptrssvea/Table-Tennis-Rockstar-PC)** by davidptrssvea: the PC static recompilation this port is based on (MIT).
- **[ReXGlue SDK](https://github.com/rexglue/rexglue-sdk)**: the recompiler and runtime (derived from the Xenia project).
- **MCLA Android port** by gabrielbskk (its repository is no longer available; the parts used are in [third_party/mcla](third_party/mcla)): Android build layout and custom driver loading (GPL-3.0).
- **[libadrenotools](https://github.com/bylaws/libadrenotools)**, **SDL3**, and the fonts **Silkscreen**, **VT323** and **Space Grotesk** (SIL OFL).

This repository is distributed under the **GPL-3.0** ([LICENSE](LICENSE)); details in [NOTICE.md](NOTICE.md).

*Rockstar Games presents Table Tennis* is a trademark of its respective owners. This is an
unofficial fan project for personal use, not affiliated with or endorsed by Rockstar Games,
Take-Two Interactive or Microsoft.
