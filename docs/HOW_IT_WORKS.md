# How it works

- [From the disc to the app](#from-the-disc-to-the-app)
- [The app and the game pack](#the-app-and-the-game-pack)
- [Changes to the engine](#changes-to-the-engine)
- [Changes to the game's code](#changes-to-the-games-code)
- [Changes that could affect the picture](#changes-that-could-affect-the-picture)
- [What the logs say](#what-the-logs-say)

## From the disc to the app

The game is a program for the Xbox 360's PowerPC processor. **Static recompilation** translates that program once, on your PC, into C++ and then
into code for the ARM processors in phones and handhelds. So nothing is interpreted while you play. The translation comes from the PC port
[Table-Tennis-Rockstar-PC](https://github.com/davidptrssvea/Table-Tennis-Rockstar-PC) and the [ReXGlue SDK](https://github.com/rexglue/rexglue-sdk) 0.10.0.

What isn't translated is the console around the game: its system, sound and, above all, its graphics chip (Xenos). The SDK imitates these, with code that
descends from the Xenia emulator. The game writes graphics orders for the Xenos, a thread reads them (`GPU Commands`, also called **CP**, the command processor), and turns
them into Vulkan orders for the device's own chip. Nearly all the work in this project went into making that imitation cheaper.

| Step | Where | What |
|---|---|---|
| Stage 1 | [`stage1/tt_android_stage1.sh`](../stage1/tt_android_stage1.sh) | Tools, disc check, translation. Once |
| Stage 2 | [`stage2/tt_android_stage2.sh`](../stage2/tt_android_stage2.sh) | Applies the changes below to a clean copy of the SDK and builds the app and the pack |

## The app and the game pack

| | Contains | Built by |
|---|---|---|
| **App** | Java (start screen, settings, updater), `librexruntime.so`, `librexgpu-xenos.so`, the driver loader. Nothing of the game; stage 2 checks that | GitHub, for every release |
| **Game pack** | `libmain.so` (the translated game with our small edits, frame counter and profiler) and `flash.rpf` (the menu) | Your PC. Never published |

Both have to be compiled against the same SDK headers. `abi` in the pack is a checksum of those headers (without `rex/graphics`, which the game's code never sees) and the
compiler version; the app refuses a pack with another one. `source` is a checksum of what the pack is made from: if only that differs, the pack works, and a newer one can be built.

## Changes to the engine

All in [`stage2/native/patch_sdk_vulkan_fixes.py`](../stage2/native/patch_sdk_vulkan_fixes.py), applied to a fresh copy of the SDK at every build. Taking one out of the script really removes it.

| | What | Why |
|---|---|---|
| F1 | Reads a texture's brightness exponent from the right place (upstream #456) | Skin and textures were wrong |
| F2 | The presenter remembers its picture format (#507) | It built its paint program anew for every frame |
| F3 | A noticed memory write doesn't read the list of all memory areas again (#441) | About 30% faster |
| F4 | The sound thread sleeps while it waits | It kept a processor core busy |
| F5, F6 | The graphics chip writes its progress into memory, and the CP reads it there | Asking Qualcomm's kernel driver took about 13 ms each time: 29 to 36 FPS |
| F7 | The presenter doesn't ask about orders younger than 100 ms | The same slow question |
| F8, F14 | The screen thread doesn't wait for its own paint, and paints once per new game picture | Half the pictures were never shown |
| F9 | A texture whose bytes are unchanged isn't converted again | The game rewrites about half of them with the same content |
| F10, F11 | Three drawing passes without a visible result are left out | About 2.5 FPS |
| F12 | Copies between passes inside the console's video memory are left out | About 1.4 FPS |
| F13 | Stereo is mixed by the SDK, with the rear channels at a quarter | Android's own mix made ball hits muffled |
| F15 | Uploads are placed before a drawing pass instead of cutting it in two | 256 passes a frame became 68: 46 to 52 FPS |
| F16 | Two depth pictures that F10 leaves empty aren't copied | 52 to 55 FPS |
| F17 | A finished colour picture is copied straight into the texture | 55 to 60 FPS |
| F18 | The same for depth pictures, with a small compute program | A little less load |
| F19 | Prepared graphics programs are kept between starts | Qualcomm's driver forgets them, which made every start stutter |
| F22 | **Test, off:** shapes stay with the graphics chip until the game changes them | Less work for the CP. From [Fisticuffs](https://github.com/henroids/fisticuffs) |

F20 and F21 were tried and taken out again ([development log](DEVLOG.md#phase-11-a-new-start-screen-updates-and-the-duo-v109v122)).

## Changes to the game's code

Made in the translated code on your PC, before it is compiled:

- [`patch_game_msaa.py`](../stage2/native/patch_game_msaa.py): the game asks for 4× smoothing. The console's video memory is too small for that, so it draws each picture in two or three strips.
  With one sample per pixel everything fits, and is drawn once. The biggest single gain: about 20 to 29 FPS.
- [`patch_game_gpu_wait.py`](../stage2/native/patch_game_gpu_wait.py): while the game waits for the graphics chip it asks again and again without a pause. Now it sleeps a ten-thousandth of a second
  in between. That thread went from about 86% to 21% of a core.
- [`main.cpp`](../stage2/native/main.cpp) keeps the rhythm of 60 pictures a second, with fixed times for each picture.

## Changes that could affect the picture

These leave work out, or keep data where the game doesn't expect it. They were checked in a few venues, with a few players, in exhibition matches.

| Change | What could go wrong | How to turn it off |
|---|---|---|
| F10, F11, F12, F16 | Something drawn is missing | **Settings › Graphics › Hidden passes: Drawn** |
| F15 | An upload comes too early (checked page by page, so not expected) | The same |
| F17, F18 | The game itself reads a picture from memory and finds an old one | The same |
| F9 | A changed texture isn't noticed (a checksum decides, so very unlikely) | Only by building without it |
| No MSAA | None known; edges are smoothed by FXAA instead | Only by building without it |
| F22 (test) | An old shape stays on the screen. The app compares samples and stops it by itself | Off unless switched on, in the game's **Back** menu |

## What the logs say

**Settings › Logs › Export logs** writes a zip. The files in it that matter:

| File | What is in it |
|---|---|
| `report.txt` | Device, Android, drivers, settings, arguments |
| `game_sessions.txt` | One line per start: every setting, and since build 116 the build of the app and the pack |
| `game_tabletennis.log` | The running log, see below. Older parts have a number in the name |
| `load.txt` (since build 121) | Every 30 seconds: load of the app and of the CP, temperature, the screen's refresh rate |
| `game_profile.txt` | With the Performance log: work per frame, a histogram of frame times, and where each thread spends its time |
| `game_cpu_threads.txt` | With the Performance log, every 5 seconds: load per thread, clocks, temperatures; on the Thor also the graphics chip's load and clock |
| `runs/` | The last eight runs of the files that are written anew each time |
| `game_hotcode.txt` | With the Performance log: **machine code of the game.** Never attach it to a report. Up to build 121 the exported zip has it when the Performance log is on; later builds leave it out |

| Line in `game_tabletennis.log` | Meaning |
|---|---|
| `GAME FPS: 59.3 (avg 16.9 ms, worst 20.9 ms) [session 13:27]` | Every 2 seconds: the average, the longest frame, and the time since the start |
| `tt: frame spike 263 ms at 1:00` | One frame took 80 ms or more |
| `tt: FPS drop 58 -> 44 at 2:10` | The frame rate fell suddenly |
| `tt: pipeline cache ready (3218 KB loaded)` | F19: the prepared graphics programs were found |
| `tt-slow: ... took N ms` | One step of 15 ms or more: a graphics program, a texture, an upload or a whole draw |
| `tt-watch: less copying on: shapes kept in N of 600 frames, X uploads per frame` | F22 at work |
| `tt-watch: a write to ... was missed` | F22 has switched itself off for this session |
| `Caught call to NULL` | Comes all the time: the game calls an empty address, and the engine carries on. No effect was noticed |
