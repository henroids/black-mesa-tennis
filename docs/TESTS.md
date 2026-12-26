# Test results

What was measured on which device, and what the numbers say. How each change works is in [HOW_IT_WORKS.md](HOW_IT_WORKS.md), where the time
goes in [PERFORMANCE.md](PERFORMANCE.md), and what was tried when in the [development log](DEVLOG.md).

- [Best settings for each device](#best-settings-for-each-device)
- [The devices](#the-devices)
- [Side by side](#side-by-side)
- [How it got faster](#how-it-got-faster)
- [Drivers compared](#drivers-compared)
- [Settings compared](#settings-compared)
- [What measuring costs](#what-measuring-costs)
- [All sessions](#all-sessions)
- [Problems that took a long hunt](#problems-that-took-a-long-hunt)
- [What was looked at by eye and ear](#what-was-looked-at-by-eye-and-ear)
- [Not tested](#not-tested)
- [How it is measured](#how-it-is-measured)

## Best settings for each device

| Setting | AYN Thor | Retroid Pocket Duo | Sony Xperia 1 V | Why |
|---|---|---|---|---|
| Driver | Turnip Gen8 V39 | **System** | Turnip Gen8 V39 | [Drivers compared](#drivers-compared) |
| Resolution | 720p | 720p | 720p | The game's own. 1440p was never measured |
| Anti-aliasing | FXAA | **Off** | **Off** | What each was tested with. The Thor holds 60 with FXAA |
| Hidden passes | Skipped | Skipped | Skipped | [How it got faster](#how-it-got-faster) |
| Performance log | **Off** | **Off** | **Off** | [It costs processor time](#what-measuring-costs) |
| Screen, in Android's settings | 60 Hz | **60 Hz, set by hand** | 60 Hz | The game makes 60 pictures a second. The app asks for 60 Hz, but the Duo ignores that when 120 Hz is chosen. Not measured against 120 Hz |

## The devices

| | AYN Thor | Retroid Pocket Duo | Sony Xperia 1 V |
|---|---|---|---|
| Kind | Handheld | Handheld | Phone |
| Chip | Snapdragon 8 Gen 2 | Dragonwing Q-7790 | Snapdragon 8 Gen 2 |
| Graphics chip | Adreno 740 | Adreno 722 | Adreno 740 |
| Android | 13 | 16 | not noted |
| Builds tested | all test builds up to 108 | 89, 102 to 108, 110 to 114, 116, 120, 122 | one before 84, and 89 |

## Side by side

In matches, at 720p with Hidden passes skipped and a limit of 60 FPS.

| | AYN Thor | Retroid Pocket Duo | Sony Xperia 1 V |
|---|---|---|---|
| Build | 102 | 120 | 89 |
| Driver, anti-aliasing | Turnip Gen8 V39, FXAA | System, Off | Turnip Gen8 V39, Off |
| Length | 6 min | 5 min | 8 min |
| **Frame rate** | **60** (98% of the session) | **58.8** average, 59.3 middle; about 55 in two matches with build 122 | **59.3 to 59.9** in every minute |
| Slowest 5% | not noted | 55.0 or less | not noted |
| Graphics chip busy | 82% at 680 MHz | the device doesn't tell | the device doesn't tell |
| Processor, 100% is one of 8 cores | about 150% | about 236% with build 122; 264% with builds 110 to 114 and the Performance log on | 150%, up to 340% when the phone slowed its clock |
| Temperature | not noted | 78 to 82 °C at the end of 15 min (builds 110 to 114) | not noted; the phone went from 2.8 to 1.4 GHz |

## How it got faster

AYN Thor, rallies, 720p, FXAA, Performance log on:

| Build | Change | Before | After |
|---|---|---|---|
| about 20 | The game's own 4× smoothing (MSAA) off | about 20 FPS | about 29 |
| 30 | The graphics chip's progress is read from memory, not asked from the driver | 29 | 36 |
| (none) | Driver Turnip Gen8 V38 | 36 to 37 | 38.5 |
| 55 | Unchanged textures aren't converted again | 38.5 | 39.4 |
| 56 | Finished tests taken out | 39.4 | 41 |
| 61 | Two drawing passes nobody sees are skipped | 40.6 | 42.8 |
| 67 | A third one | 42.9 | 43.4 |
| 77 | Copies between passes are skipped | 42.9 | 44.3 |
| 85 | Uploads no longer interrupt the drawing | 46.5 | 52.3 |
| 88 | Two empty depth images aren't copied any more | 51.9 | 55.5 |
| 90 | Finished pictures go straight into textures | 54.8 | **60** |
| 92 | The blur pictures, too | 60, chip 96% busy | 60, chip 86% busy |
| 94 | The depth pictures, too | 60, chip 83.5% busy | 60, chip 81% busy |

Before and after are from the same test round. Between rounds the scenes differ, so the numbers don't always join up.

**Retroid Pocket Duo,** system driver, anti-aliasing off:

| Build | Change | Result |
|---|---|---|
| 105, 106 | Prepared graphics programs are kept between starts | Slow preparations per start: 92 → 12 → 1 to 4. Pauses of up to 4.6 s are gone |
| 120 | Performance log off by default; sound and graphics threads always go first | Middle of the frame rate, minutes 1 to 5: 49.8 to 51.2 → **59.2** |

Be careful with the last row: a day later, build 122 with the same settings made about 55 FPS in two other matches. The two sessions were different matches, and the screen was set to 60 Hz for the second one, while its setting before that
is unknown. Two short sessions with build 108 in December had also reached 58 to 60 ([all sessions](#all-sessions)).

## Drivers compared

**AYN Thor:**

| Driver | Frame rate in rallies | Round |
|---|---|---|
| **Turnip Gen8 V38** | **38.5** | builds 44 to 45 |
| Turnip Gen8 V37 | 38.3 | the same |
| Turnip Gen8 V38 Patched, Balemuni Apex v2 | 38 | the same |
| Mr. Purple T30 | 36.3 | the same |
| Qualcomm v863.1 | about 25, with picture errors | builds 50 to 51 |

Turnip Gen8 V39 replaced V38 with build 84. It was as fast.

**Retroid Pocket Duo:**

| Driver | Result | Build |
|---|---|---|
| **System (Qualcomm)** | **45 to 52 FPS** in matches | 102 |
| Turnip Duo v5.1, Turnip Gen8 V38 | Crash at the first serve (the graphics chip stopped answering) | 102 |
| Turnip Duo v5.1 | 24 FPS; it crashed in one session after 1:21 | 89 |
| Mr. Purple T30 | 24.5 FPS, no crash in 1:37 | 89 |

## Settings compared

AYN Thor, before the game reached 60:

| Compared | Result |
|---|---|
| Anti-aliasing: FXAA and Off (build 62) | 42.8 and 44.1 FPS |
| Resolution: 720p and 540p (build 46) | The same speed. 540p was taken out |
| Shortcuts that *Hidden passes* skips | Worth about 16 FPS in steps (builds 61 to 90, table above). Never measured as one on and off |
| Turnip's drawing modes: automatic, sysmem, no binning | The same speed, three times |

On the Duo, the old setting *Frame rate: 40* gave 40 FPS in menus but only about 22 in matches. It was taken out with build 108.

**Less copying** (Duo, build 122, system driver, anti-aliasing off, Performance log off, 60 Hz), one after the other in one match:

| | Off, 97 seconds | On, 140 seconds |
|---|---|---|
| Frame rate, average | **55.0** | 52.9 |
| Slowest 5% | 50.9 | 47.8 |
| App's processor load | 231 to 238% | 232 to 239% |
| Uploads per picture | about 405 | about 374 |

It wasn't switched off again for a third part, so a small share of the difference may come from the match. It clearly didn't help, and is taken out.

## What measuring costs

The **Performance log** looks into the running threads all the time. In matches on the Duo its own thread took 47% of a core out of the whole
app's 272%. It was on by default up to build 119. **All numbers up to then were taken with it on,** so on weak devices they are too low.

## All sessions

Every session of a minute or more that is still in the Duo's logs, without its first minute. It includes menus, loading and replays, so it isn't
the same as the frame rate in rallies. Made with [tools/log_summary.py](../tools/log_summary.py).

**Retroid Pocket Duo,** 720p, Hidden passes skipped, system driver and anti-aliasing off unless noted:

| Started | Minutes | Build | Average | Middle | Slowest 5% | At 58 or more | |
|---|---|---|---|---|---|---|---|
| 2026-11-12 10:30 | 1.6 | 89 | 24.3 | 23.1 | 0.3 | 0% | Turnip Duo v5.1, FXAA; the graphics chip stopped answering after 1:21 |
| 2026-11-12 10:34 | 1.6 | 89 | 24.5 | 24.5 | 24.0 | 0% | Mr. Purple T30, FXAA |
| 2026-11-12 17:07 | 4.5 | 102 | 30.7 | 31.8 | 20.9 | 0% | FXAA, limit 40 |
| 2026-11-12 17:12 | 4.2 | 102 | 48.4 | 47.8 | 43.1 | 5% | FXAA |
| 2026-11-12 17:17 | 1.9 | 102 | 49.1 | 49.5 | 45.0 | 0% | |
| 2026-11-12 22:36 | 7.2 | 104 | 49.3 | 48.7 | 42.7 | 2% | |
| 2026-11-12 22:53 | 4.6 | 104 | 46.6 | 47.0 | 39.9 | 0% | |
| 2026-11-12 22:59 | 1.8 | 104 | 44.4 | 45.5 | 35.4 | 0% | |
| 2026-11-12 23:08 | 2.3 | 105 | 37.2 | 39.8 | 19.3 | 0% | First start with an empty store of graphics programs |
| 2026-11-12 23:11 | 1.9 | 105 | 46.0 | 46.1 | 42.1 | 0% | |
| 2026-11-12 23:22 | 4.8 | 106 | 46.7 | 46.8 | 41.0 | 0% | |
| 2026-11-12 23:27 | 2.9 | 106 | 48.5 | 46.9 | 43.4 | 10% | |
| 2026-11-12 23:31 | 1.9 | 106 | 47.4 | 46.4 | 44.1 | 3% | |
| 2026-11-12 23:40 | 2.2 | 107 | 46.8 | 45.9 | 43.7 | 0% | |
| 2026-11-13 00:12 | 12.3 | 108 | 39.0 | 46.4 | 2.0 | 20% | With long pauses in between |
| 2026-11-13 08:53 | 1.4 | 108 | 47.5 | 47.4 | 44.4 | 0% | |
| 2026-11-13 08:55 | 18.7 | 108 | 44.0 | 45.4 | 5.3 | 16% | With long pauses in between |
| 2026-11-13 12:53 | 18.0 | 108 | 53.5 | 52.9 | 47.9 | 19% | |
| 2026-11-13 13:11 | 7.6 | 108 | 41.2 | 46.0 | 3.5 | 0% | |
| 2026-12-07 22:47 | 2.2 | 108 | 53.3 | 53.3 | 48.8 | 2% | |
| 2026-12-07 22:53 | 9.1 | 108 | 52.7 | 53.2 | 46.0 | 19% | |
| 2026-12-17 23:03 | 2.7 | 108 | 59.3 | 60.0 | 56.2 | 84% | |
| 2026-12-18 00:39 | 6.0 | 108 | 55.5 | 58.5 | 18.2 | 59% | |
| 2026-12-21 04:17 | 5.8 | 108 | 54.7 | 54.8 | 51.2 | 8% | |
| 2026-12-23 03:17 | 1.8 | 110 to 114 | 54.0 | 54.2 | 51.4 | 0% | |
| 2026-12-23 03:49 | 1.2 | 110 to 114 | 59.9 | 60.0 | 59.4 | 100% | A few seconds past the first minute |
| 2026-12-23 03:53 | 3.6 | 110 to 114 | 51.2 | 51.2 | 48.2 | 0% | |
| 2026-12-23 04:18 | 1.1 | 110 to 114 | 54.0 | 54.8 | 52.5 | 0% | A few seconds past the first minute |
| 2026-12-23 04:31 | 15.5 | 110 to 114 | 52.8 | 52.1 | 46.5 | 15% | |
| 2026-12-25 15:47 | 1.4 | 120 | 51.9 | 57.3 | 29.5 | 23% | Performance log off |
| **2026-12-25 15:49** | **5.1** | **120** | **58.8** | **59.3** | **55.0** | **82%** | Performance log off, screen at 60 Hz |
| 2026-12-26 00:18 | 6.3 | 122 | 55.7 | 55.2 | 50.6 | 34% | Performance log off, 60 Hz |
| 2026-12-26 00:25 | 5.2 | 122 | 53.8 | 53.8 | 47.8 | 9% | The same; the second half with *less copying* on |

The app only writes its build number into the logs since build 116. Before that, the builds are taken from the dates and the notes of each round.

**AYN Thor and Sony Xperia 1 V:** their logs of October and November weren't kept, only the numbers from them. Those are in the tables
above and, round by round, in the [development log](DEVLOG.md).

## Problems that took a long hunt

**Half of the pictures were never shown** (Thor, builds 78 to 81). The game made about 44 pictures a second, but the screen changed only about 22 times,
in every mode. The part that draws to the screen waited in line behind the game. Now every picture is shown.

**Why was the graphics chip waiting?** (Thor, builds 29 to 51.) The logs said it finished early and then nothing happened. Suspects that weren't it: the console's
picture clock, the number of screen repaints, the number of pictures in line, empty orders to the driver, and barriers. The real answer: the chip was 99% busy all the time, and its own clock had
been wrong.

**The stutter at the first serve** (Duo, builds 104 to 107). Qualcomm's driver throws away its prepared graphics programs when the app closes, so 92 were made again at every start.
Now the app keeps them. A pause of about 0.3 seconds as a match starts is left: that is the game loading, and the Thor has it, too.

**The serve could hardly be aimed** (Duo, builds 111 to 114). The left stick only reached 75 to 79% of the way to the left, and up to 95% to the right.
Calibrating the sticks on the device fixed it. A correction inside the app (build 113) was taken out again.

## What was looked at by eye and ear

| Build | Device | What the owner saw or heard |
|---|---|---|
| 60 | Thor | Shadows of table and players are still there without the two skipped passes (screenshots) |
| 76 | Thor | No difference without the copies between passes, in the red-carpet hall and the Yasaka venue |
| 79 | Thor | Stereo sound: "way better", maybe too much echo on the ball |
| 81 | Thor | *Much less echo* picked |
| 89 | Thor | Colours, glow, blur and shadows right in 7 screenshots |
| 92, 94 | Thor | Picture fine; shadows and light right in 5 screenshots |
| 104 to 107 | Duo | A stutter at the first serve, and a black screen between menus now and then |
| 114 | Duo | The serve works after calibrating the sticks |

## Not tested

- **Build 109 and later on the AYN Thor,** and builds 123 and 124 on any device. They are build 120 with better logs and less leftover code.
- **Whether the higher priority of the graphics thread is in force on the Duo** (since build 120). The logs couldn't show it before build 123.
- **Most of the game.** The picture was checked in a few venues, with a few players, and in exhibition matches. Tournaments weren't looked at.
- **1440p:** how fast it is, on any device.
- **The screen at 120 Hz** against 60 Hz.
- **Long sessions:** nothing over 19 minutes, and no numbers for the battery.
- **Turnip on the Duo** since build 102, apart from 50 seconds with Gen8 V39 on December 7.
- **Other graphics chips** than Adreno 740 and 722. A Xiaomi Mi Mix 3 (Adreno 630) can install the app, but nobody has played on it.
- **The backup over Wi-Fi,** on Windows or with a device.
- **A whole first build with the new Windows installer** (December 26). It was only run against a pretend Ubuntu.

## How it is measured

- The app writes a line into its log every two seconds: the average frame rate and the longest frame. That is on in every session.
- The load of the threads, the clocks and the temperatures come from the Performance log, every five seconds. Since build 121 a short version (`load.txt`)
  is written every 30 seconds without it.
- The graphics chip's load is read from Android's graphics driver. Only the Thor lets an app see it.
- Up to build 77, "FPS" is mostly the average of the last ten seconds of a rally. Differences under about 0.5 FPS are noise.
- Different matches aren't the same work. Only numbers from one round, played one after the other, can be compared closely.
