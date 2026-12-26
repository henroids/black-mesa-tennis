# Performance: where the time goes, and what was done about it

The results per device are in [TESTS.md](TESTS.md), what each fix does is in [HOW_IT_WORKS.md](HOW_IT_WORKS.md#changes-to-the-engine), and every test round is in the [development log](DEVLOG.md).

- [The problem](#the-problem)
- [Where the time goes on the AYN Thor](#where-the-time-goes-on-the-ayn-thor)
- [Where the time goes on the Retroid Pocket Duo](#where-the-time-goes-on-the-retroid-pocket-duo)
- [What did not help](#what-did-not-help)
- [What is left](#what-is-left)

## The problem

The game's own drawing is light for these chips. What costs is imitating the Xbox 360's graphics chip and its small, special video memory (EDRAM):

- **Finished pictures took a long way round.** The console copies each one out of its video memory (a *resolve*). The imitation did that in three full passes over the pixels, about 31 times a frame.
  Now all of them go straight into the texture (F16, F17, F18).
- **Drawing was cut into pieces.** A phone's graphics chip pays each time a drawing pass begins or ends. Every upload ended one, so there were about 256 a frame. Now there are 68 or fewer (F15).
- **The scene was drawn two or three times,** because of the game's 4× smoothing.

## Where the time goes on the AYN Thor

Build 102, rallies, 720p, FXAA, Turnip Gen8 V39, at the limit of 60 FPS: the graphics chip is 82% busy at 680 MHz.

| Part of the graphics chip's work | Share | Measured by |
|---|---|---|
| Pixels | 20 to 25% | Drawing only the middle of the screen (build 97) |
| Copying finished pictures | about 8% | Copying only one in eight (build 100) |
| A frame with no shapes and no pixels to speak of | about 63%, including those copies | Cutting every draw to three corners (build 98) |

So most of it is a fixed price for each of the 660 to 780 draws. A frame also has about 67 passes, 114 barriers, 170 changes of the graphics program, 1,000 sets of inputs, and 350,000 corners.
The processor isn't the limit: about 150% of one core, of eight.

## Where the time goes on the Retroid Pocket Duo

Here the thread that imitates the graphics chip (`GPU Commands`) seems to be the limit: 84 to 90% of a core in matches (builds 108 to 114). The Duo doesn't show its graphics chip's load, so that isn't certain.

- **19% of that thread's time goes into guarding memory** (`mprotect`). About 340 to 370 pieces a frame, 6.6 to 8.2 MB, are uploaded again though most didn't change. Keeping the shapes (build 121) saved only 8% of the uploads and made nothing faster.
- The profiler alone took 47% of a core. Since build 120 it is off unless switched on.

## What did not help

| Idea | Build | Result |
|---|---|---|
| Faster console picture clock (120, 240 Hz) | 35 | No change |
| Fewer screen repaints | 37 | 33.2, 33.9, 34.1 FPS |
| "Kicking" the graphics chip, asking it more often | 41 to 43 | No change |
| More pictures in line | 44 | 1 FPS more, but 194 hitches |
| Joining or leaving out barriers | 49, 50 | Nothing to join; no faster without |
| 540p | 46 | The same |
| Turnip's other drawing modes | 57, 62, 96 | The same, or much slower (tiled: 96% busy instead of 82%) |
| 8-bit light pictures, `nolrz` | 72 | No change |
| Hiding the shadows | 70 | Under 1 FPS, so they stay |
| Finer memory watch (4, 16 KB) | 84, 95 | Fewer bytes, but far more interruptions |
| Skipping unchanged uploads by checksum | 95 | Checking costs more than copying |
| Keeping shapes with the graphics chip between frames | 121 | Duo: 52.9 FPS with it, 55.0 without, in one match |
| Smaller drawing area | 84, 96 | No gain |
| Turnip's shader compiler switches | 99 | No change |

Several of these were tried while a wrong clock hid that the graphics chip was the limit ([the story](TESTS.md#problems-that-took-a-long-hunt)), and were tried again later.

## What is left

The project is finished. These are the ideas nobody has tried, for whoever goes on:

1. **Check only the textures in use again,** as Fisticuffs does. First the profile has to name the functions of the graphics library.
2. **Put the graphics thread on the fastest core.** On the Duo it is there in only about half of the samples.
3. **A renderer of its own** instead of the imitation. Another port on the same SDK reached 60 FPS that way ([research](RESEARCH.md)). It is weeks of work, begun and parked on the branch
   [`renderer`](https://github.com/henroids/black-mesa-tennis/tree/renderer).
