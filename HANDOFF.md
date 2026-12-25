# Hand-off: Table Tennis Android port (black-mesa-tennis)

This is a briefing for an AI assistant (or developer) picking up this project. It covers
the goal, how the build works, every reference project, what has been tried, what each
test showed, and where things stand now. Last updated 2026-12-25 (build **v114**; v116 and v117 on test in branch `updates`).

---

## 1. Goal and constraints

- **Goal:** a native Android ARM64 APK of *Rockstar Games presents Table Tennis* (Xbox 360)
  that runs at a **steady 60 FPS during gameplay** on an **AYN Thor**
  (Snapdragon 8 Gen 2, **Adreno 740**, Android 13, KGSL kernel driver).
- **Current result (v108):** **steady 60 FPS in rallies** on the Thor (720p, FXAA, 60 FPS cap,
  Turnip Gen8 V39, Hidden passes Skipped), graphics chip ~82% busy at 680 MHz, app CPU ~150% of
  a core. Also ~60 FPS on a Sony Xperia 1 V; ~50–53 FPS on a Retroid Pocket Duo (Adreno 722,
  system driver). See section 6.
- **Legal/data rules (important):**
  - The repo must never contain game code or data: no ISO, XEX, RPF, generated recompiled
    sources, APKs or `.so` files. `.gitignore` blocks these. The owner builds locally from his
    own disc image.
  - Don't ask the owner to upload the APK or generated code. He shares **logs only**
    (an in-app "Export logs" zip).
- **Owner preferences:** the in-game FPS counter's design was approved by the owner from
  mock-ups (v110); don't restyle it without showing him first. The owner isn't a programmer: give him one command to run and a short,
  concrete test plan (which settings, how long to play, what to report).

## 2. Repositories and references

| What | Link | How it's used |
|---|---|---|
| **This project** (public) | https://github.com/henroids/black-mesa-tennis | Build scripts, SDK patches, Android app. GPL-3.0. |
| PC static recomp (base) | https://github.com/davidptrssvea/Table-Tennis-Rockstar-PC | The recompiled-game project this port is built from (MIT). `stage1/overlay/project/*`, `native/main.cpp`, `tabletennis_app.h`, `CMakeLists.txt` adapted from it. |
| ReXGlue SDK v0.10.0 | https://github.com/rexglue/rexglue-sdk (release zip `rexglue-sdk-0.10.0-linux-amd64.zip`) | Static recompiler + runtime (Xenia-derived: Xenos GPU emulation on Vulkan, kernel HLE). Patched at build time by `stage2/native/patch_sdk_vulkan_fixes.py`. Upstream issues referenced: **#441, #456, #507**. |
| MCLA Android port (template) | https://github.com/gabrielbskk/mcla-recomp-android-g | Android build layout, SDL activity, custom GPU driver loader (`android_gpu_driver.cpp`). GPL-3.0, hence this repo's license. |
| libadrenotools | https://github.com/bylaws/libadrenotools | Loads custom Vulkan drivers (Turnip) on Adreno. |
| Turnip drivers tested | https://github.com/StevenMXZ/Adreno-Tools-Drivers/releases | Gen8 V37 / V38 / V39 builds (Mesa 26.3/27.0). V39 used from v84 on. On the Retroid Pocket Duo (Adreno 722) the owner also tried Turnip-Duo v5.1 and mrpurple T30. |
| Xenia Canary (consulted) | — | Has only one Table Tennis patch (title 545407DF, disables light shafts as a crash fix); not needed here. |
| Naruto: Rise of a Ninja / The Broken Bond recomps (consulted) | https://github.com/jorjbarbosa/naruto-rise-recomp, https://github.com/jorjbarbosa/broken-bond-recomp | Same SDK. Took one setting from their SDK patches: `execute_unclipped_draw_vs_on_cpu=true` (v74 test). Their **native renderer** (hooks the game's D3D calls, draws with Vulkan directly, shaders pre-translated by XenosRecomp, no Xenos emulation) is the realistic route to 60 FPS, but it's ~50k lines, game-specific (hundreds of hooked addresses) and PC-only; porting it to Table Tennis (RAGE engine) and Android would be a multi-month project. Not started. |
| MCLA Android port, newer version (consulted 2026-11-05) | https://github.com/gabrielbskk/mcla-recomp-android-g (`config/render_perf.toml`, `src/render_perf.cpp`) | Has the same GPU-wait spin fix as our v76 test (`mcla_fence_spin`, from LARecomp: skips the 32 `mr r31,r31` no-ops in the fence poll and uses the CPU `yield` hint). Theirs is tuned for speed (core stays busy); ours sleeps 100 µs, tuned for lower load. Also single-tile rendering (we already do this via the MSAA override) and RAGE developer switches (no shadows / blur: changes the look, not used). |
| Table-Tennis-Rockstar-PC v1.0.6–v1.1.2 (2026-11-02) | CHANGELOG.md | Frame-pacing rework: one limiter at the start of the guest Swap with absolute deadlines, late-frame recovery. Smoothness, not load or FPS. Candidate to port later. |
| rac-rs (consulted) | https://github.com/AsobiCodes/rac-rs | PS2 Ratchet & Clank port in Rust; nothing applicable (its PGO targets CPU time; this port is GPU-bound). |
| **NFS Carbon recomp for Android** (consulted, v84) | https://github.com/Sampreeth004/nfs-carbon-recomp | Same SDK (v0.10.0), Adreno/Turnip. Went from 20–40 to ~60 FPS (GPU 34–49 ms → ~8 ms per frame) by replacing the SDK's Xenos emulation with **its own renderer plugin** (`renderer/`, ~9,000 lines, loaded through the SDK's `gpu_plugin` seam): reads the PM4 ring itself, translates Xenos microcode → GLSL → SPIR-V at run time (disk cache), real Vulkan images per render target instead of EDRAM emulation, resolves as image copies, persistent vertex arena, pass render area cropped to what is used. No game-side hooks. `CHANGELOG.md` and `docs/frame-census.md` are the write-up. **No licence file: ideas only, no code copied.** Its `patches/rexglue-android.patch` also carries the 'uploads before the pass' and 'cropped pass area' ideas for the Xenos backend (tests T1/T3 here are written independently). |
| **NFS Most Wanted for Switch / Android** (consulted, v84) | https://github.com/codepdbh/nfsmw-android | GPL-3.0 (same licence as this repo). Same SDK. 1–3 FPS with the emulated GPU → 30+ on a Switch 1 with a native renderer that reads the PM4 ring (27k lines, shaders pre-translated with XenosRecomp, needs ~21 game hooks). `docs/performance-history.md`, `docs/native-renderer.md`, `docs/porting-another-game.md` explain what paid off. |

## 3. Build and delivery workflow

- The owner builds on **Windows 11 → WSL2 Ubuntu 24.04**, with Android NDK r30 and SDL3.
- **Stage 1** (once, 1–2 h): `stage1/tt_android_stage1.sh "<path to ISO>"` installs the
  SDK/NDK, fetches ReXGlue and the PC port, recompiles the game and builds native libraries.
  It writes into `~/tt-android/`.
- **Stage 2** (every update):
  `cd ~/black-mesa-tennis && git pull && bash stage2/tt_android_stage2.sh`
  This applies the SDK patches, the game MSAA patch and the profiler, builds the APK and
  copies `TableTennis.apk` to the Windows Downloads folder.
- **SDK sources are fresh every build (since v56).** Stage 2 keeps a clean copy of the SDK
  (`~/tt-android/rexglue-sdk-base`: tag v0.10.0 + Stage 1's Android patches, made once),
  copies its `src/` and `include/` to a staging folder, runs `patch_sdk_vulkan_fixes.py` on
  it, then `rsync -rc` copies only changed files into `~/tt-android/rexglue-sdk`. So patches
  apply exactly once to unmodified sources (no idempotency guards or repair steps), removing
  a patch really removes it, and unchanged files keep their timestamps (incremental rebuild).
- Commits are made by the assistant and pushed; the owner only pulls and builds.
- **Going back to an earlier build:** `bash tools/use_version.sh 61` checks out the commit
  for that version (found by its commit message `v61: ...`); `git checkout main && git pull`
  returns to the newest (older builds don't contain the script). Then build as usual. Builds from **v56** on rebuild cleanly (fresh SDK
  sources); ≤ v55 expected an SDK patched in place, so re-run stage 1 first for those.
  (Git tags can't be pushed from the assistant's environment, hence the script.)

### Branches
- **`main`** is the only branch. The earlier `copilot` branch was merged and removed.

### Repo layout
```
stage1/                 one-time setup script + overlay for the PC project
stage2/
  tt_android_stage2.sh  build script (copies native files, runs patches, packages APK)
  native/
    patch_sdk_vulkan_fixes.py  SDK changes: fixes F1–F19 + diagnostics D1–D5 (header lists them)
    patch_game_msaa.py         patches generated sub_82150500 (RAGE tiled-rendering setup)
    main.cpp                   VdSwap hook: FPS counter, frame-time histogram, MSAA override
    tabletennis_app.h          app setup, FPS counter (`TtDrawFpsCounter`, owner-approved), UI repaint cap
    tt_profiler.cpp            sampling profiler + per-frame stats report (profile.txt)
    android_gpu_driver.cpp     custom driver loading (adrenotools)
  app/java/org/tabletennis/recomp/
    LauncherActivity.java      start screen (settings rows, driver import, export logs)
    Settings.java              settings → env vars / cvars; describe() for logs
    GameActivity.java          sets TT_* env vars, writes sessions.txt, archives runs
    LogExporter.java, LogUpload.java, ThreadMonitor.java, DriverManager.java, GameFiles.java
tools/use_version.sh    switch to an earlier build by number
Install-Table-Tennis.cmd + tools/installer/install.ps1   Windows installer (WSL check, ISO picker,
                        root apt install, clone/pull, stage 1 + 2, opens Downloads)
assets/                 README images (original artwork only, never game assets)
docs/BUILDING.md        user-facing build guide + troubleshooting
.github/ISSUE_TEMPLATE/ problem-report template (asks for logs, forbids game files)
```

## 4. Diagnostics built in (how to read the logs)

The owner exports a zip from the launcher. Key files:

- `game_sessions.txt`: one line per launch with **every setting**, including the driver.
- `game_tabletennis.log`: runtime log. `GAME FPS: x (avg, worst) [session m:ss]` every ~2 s,
  "FPS drop" and "frame spike" lines, `tt: env TT_*` lines.
- `game_profile.txt` (rewritten every 10 s; previous runs kept in `runs/`):
  - session settings; frame pacing (guest vblanks/s, game frames/s, CP wait-for-memory);
    GPU work per frame (draws, resolves, texture loads/KB, uploads/KB); texture loads per
    frame (asked / skipped because unchanged / GPU-written / MB hashed); whole-session
    frame-time histogram
  - busy threads, and per-thread SELF / GUEST / INCLUSIVE samples (`sub_XXXXXXXX`)
- `game_hotcode.txt`: guest machine code of the hottest functions (once, at 60 s).
- `game_cpu_threads.txt`: per-thread CPU %, CPU clocks, temperatures, **GPU busy % and clock**
  (kgsl; Thor at v104: ~82% @ 680 MHz in rallies; not readable on the Xperia 1 V or the Retroid
  Pocket Duo), and whole-app CPU % per sample. Archived per run in `runs/` since v86, so tests
  can be compared for load, not just FPS. With the game capped at 60, compare **busy % × clock**.
- `game_profile.txt` also has, since v84–v94: render passes per frame, uploads moved by F15,
  F16 resolves skipped, F17 colour resolves copied (of all colour resolves), F18 depth resolves.
- `game_tabletennis.log`, since v104: `tt-slow: <step> took N ms` for any pipeline creation,
  shader translation or controller rumble call of 15 ms or more (D5).
- `syms/`: symbol lists for host offsets.

Env switches the native side still reads: `TT_PROFILE=<dir>` (launcher, Performance log),
`TT_SETTINGS` (launcher, for the logs), `TT_DRAW_ALL_PASSES` (launcher, Hidden passes → Drawn:
turns off F10–F12 and F15–F18), `TT_UI_FONT` (loading screen font). There's no Test row and no
`TT_TEST` (v108); the history table below says what each experiment found.

## 5. History: what was done and what it did

| Build(s) | Change | Result |
|---|---|---|
| early | Write-watch fault path skips `/proc/self/maps` re-parse (#441) | ~+30% |
| early | Texture exp_adjust read from fetch word 3 (#456) | Skin/textures correct |
| early | Presenter swapchain format fix (#507) | Correct output |
| early | Audio WaitMultiple polled in µs, no busy-spin | Freed a CPU core |
| ~v20–22 | **Game MSAA off**: `sub_82150500` r6 (sample count; game asks for 4) forced to 1 → single EDRAM tile instead of 2–3 predicated passes | **20 → ~29 FPS** |
| v29–30 | KGSL: `vkGetFenceStatus` / zero-timeout waits on unsignaled fences cost ~13 ms. Replaced with a **GPU progress marker** (vkCmdFillBuffer of the submission id into host-visible memory, CPU reads it) | **→ ~36 FPS** |
| v31 | Presenter's submission tracker skips status queries on young fences (<100 ms) | Tracker cost ~0 |
| v32 | `host_present_from_non_ui_thread=false` (present from the UI thread) | Removed vsync waits from the GPU thread |
| v34 | Present without semaphores (paint awaited on CPU; acquire with a CPU fence) | Queue-lock wait → 0 |
| v35 | Guest vblank at 240 Hz (`TT_VBLANK_HZ`) | No change → game not vblank-paced |
| v36 | Sampler-overflow counter | 0 overflows |
| v37–39 | UI repaint at 60/30/20 Hz; settings, session time and frame histogram in logs | No change (33.2 / 33.9 / 34.1) → screen repaint ruled out |
| v40 | **Frame timeline** | Command processor (CP) waits ~17 ms per frame for a submission whose GPU timestamps say it finished ~50–70 ms earlier |
| v41–42 | Also query the fence during the marker wait (v41 had the stats overflow bug, fixed in v42) | Fence query itself blocks ~17 ms; no gain (~36–37) |
| v43 | "GPU kick": tiny extra submission when a wait starts | No change |
| (no build) | Turnip sysmem, sysmem+nobin, AA off | All ~36–37 → not binning- or pixel-bound |
| v44 | Launcher "Frames queued" 3/4/6 | 4: no change; 6: ~38.5 but 194 hitches ≥80 ms (game then spins on its own fences, CP WAIT_REG_MEM) → reverted to 3 |
| (no build) | Drivers: Mr. Purple T30 ~36.3; **Turnip Gen8 V38 ~38.5**; V37 ~38.3; V38 Patched ~38; Balemuni Apex v2 ~38 | V38 adopted |
| v45 | Keep each run's profile/timeline (`logs/runs`, newest 8) | Tooling |
| v46 | Time the submission tail (marker barrier + fill) and count barriers | Tail ≈ 0.01 ms; **~1000 pipeline barriers per frame**; 540p same FPS as 720p |
| v47 | Presenter refresh/paint/present + sparse binds on the timeline | Gap isn't caused by paint/present; no sparse binds |
| v48 | Presenter's empty fence-only `vkQueueSubmit`s replaced by a 1-barrier command buffer | No change (~38) |
| v49 | Merge back-to-back pipeline barriers in the deferred command buffer replay (`TT_MERGE_BARRIERS=off`) | **0 merged**: barriers are never adjacent; ~38 FPS |
| v50 | Classify barriers (buffer-only / memory-only / image) + launcher **Sync test** = skip buffer/memory-only barriers (`TT_SKIP_BUFFER_BARRIERS=1`) | Gameplay frame: ~900 buffer-only, 0 memory-only, ~186 image barriers. Skipping buffer barriers glitched the picture but gameplay stayed **~39 FPS** (menus 57 either way) → **barrier cost ruled out** |
| (no build) | Qualcomm proprietary driver v863.1 | ~25 FPS + graphical errors; the per-frame GPU gap is there too (~21 ms) → not Turnip-specific |
| v51 | Timeline records the real `vkQueueSubmit` (event 15) | Batches reach the driver ~50 ms before the GPU starts them (queue 4 deep), and **kgsl reports the GPU 99% busy at its top clock (680 MHz)** in rallies → the game **is GPU-bound**; Vulkan timestamps undercount (~13 of ~26 ms/frame). Earlier "4% @ 615 MHz" readings were stale |
| v52 | "Skip texture reloads (test)": each texture loaded only once | Screen blank, menus invisible → unplayable, no measurement |
| v53 | "Fewer texture reloads (test)": first load normal, then only every 4th reload | Rallies **~38 → ~43 FPS** (choppy, textures popping); compute dispatches halved → texture re-conversion is a real share of the GPU load |
| v54 | Launcher cleanup: removed Turnip mode, Fast memory watch (always on), Frames queued, Sync test (buffer skip), 540p, 30/20 Hz screen tests, retired experiments/pacing/occlusion. The only test row is **Performance test** (Off / Fewer texture reloads). Return-to-start pop-up restyled like the start screen | — |
| v55 | **Texture hash skip**: on a reload caused only by CPU writes, hash the guest bytes (XXH3) and skip the GPU re-conversion if unchanged since the last load; GPU-written (resolved) textures always reload (`TT_TEX_HASH=off`). Profile line `texture loads per frame: asked / skipped / GPU-written / MB hashed`. Launcher: Performance test row removed; Play's green focus box removed | Rallies ~38.5 → **~39.4 FPS**; ~27 of ~59 loads/frame skipped, ~31 are GPU-written (resolves) and must reload |
| v56 | **Cleanup**: fresh SDK sources each build; patch script rewritten as fixes F1–F11 + counters D1–D3; removed every finished experiment (kick, fence check, empty-submit, barrier merge/classes/skip, texture skip test, frames-in-flight, vblank/UI-rate overrides, GPU timestamps, timeline, mmio/audio/tiling/fence/tracker stats, TT_* switches) | Rallies **~41 FPS** (from ~39.4): the removed diagnostics/experiments had a real cost |
| v57 | Re-test round (Test row) | Same scene, FXAA on: Off ~40.8; **"No shadows" ~43.3 (+2.5)** but visible shadows remained: it skipped depth-only passes with pitches 1440, 640, 1120 (not the main shadows), no visible change noticed. Sysmem (AA off) ~41.2 ≈ no gain. Later runs (no-bin, 30 Hz, Off) were a much heavier scene (~1350 draws vs ~820, 39 vs 31 resolves) at ~30 FPS, so not comparable |
| v58/v59 | Test row: skip depth-only pass by pitch; Screen 30 Hz | Same scene, FXAA on, rally averages: Off 40.9; skip 1440 41.0 (that pass isn't used in rallies); **skip 640 41.8 (+0.9, ~37 draws/frame)**; **skip 1120 41.7 (+0.8, ~57 draws/frame)**; Screen 30 Hz 40.7 (no gain, removed). No visible change noticed in any |
| v59 | Game MSAA launcher row removed: always 1 sample (the v57 round's last four runs had it flipped On by accident, ~30 FPS); `TT_GAME_MSAA` switch removed | — |
| v60 | Test: skip depth passes 640 + 1120 together | Off 40.6 → **42.8 FPS (+2.2)**; screenshots matched (table and player shadows still drawn) |
| **v61** | **F10**: those two depth-only passes skipped permanently; Test row and depth-pitch counters removed | **Not tested yet** (expect ~42–43) |
| v62 | Render-pass census; Turnip sysmem; AA off | Rally averages: FXAA 42.8; **AA Off 44.1 (+1.3)**; sysmem+FXAA 43.2; sysmem+AA off 42.7 → sysmem is noise (dropped). AA stays a launcher choice (owner). Census per frame: ~404 draws 1280 colour+depth (main scene), **~96 at 1280 with no colour and no depth write (stencil-only: likely shadow volumes)**, ~73 half-size colour (640), ~46 full-size colour, ~33 quarter-size colour+depth (320), ~9 + ~4 smaller colour (bloom-like chain), plus F10's skipped 640/1120 depth-only |
| v63 | Skip one pass type at a time | Off ~42.9. **A** (1280, no colour, no depth write, ~96 draws): 43.4 (+0.5), no visible change. **B** (640 colour, ~73): 44.4 but background replaced by garbage and table shadow gone → B draws the background (likely the blurred backdrop) **and the real shadows**; keep. **C** (320, ~33): 43.7 but colours washed out → lighting/glow; keep |
| v64 | In game: **hold Back 0.6 s = screenshot** (PixelCopy of the SDL surface → Pictures/TableTennis/tt_<date>_<time>.png, toast confirms); tap Back still opens the return-to-start pop-up | — |
| v65 | Screenshot moved to **Select** (press and release on its own; Select+Start still opens the pop-up; the press still reaches the game). Back is tap-only again (owner's Back-hold closes apps system-wide) | — |
| v66 | Screenshot moved to **L3 + R3** (both stick buttons): Select changes the camera in game, and Android never delivers the Home key to apps. Select is untouched again | — |
| v67 | **F11**: pass A skipped permanently; test row and pass census removed. `tools/use_version.sh <n>` switches to any earlier build | **Not tested yet** (expect ~43.5) |
| v68 | Launcher **Hidden passes: Skipped (faster) / Drawn (original)** turns F10 + F11 off (`TT_DRAW_ALL_PASSES=1`) for quick comparison in other venues/characters/modes | — |
| **v69** | Test: pass B split into segments by draw order (new segment when the pixel shader changes within a frame); Test row skips segment 1–5 | Background never broke. Part 2 (~2 draws) gave oversized rectangular shadows (ball too). Parts 4 and 5 made shadows pop in and out: draw order changes between frames, so a 'segment' isn't the same thing every frame. ~44 FPS in rallies in all runs. Approach replaced in v70 |
| **v70** | Test: pass B split by pixel shader into 6 groups (hash % 6) | Bug: the hash had its low bit forced on, so only groups 2, 4, 6 had shaders (1/3/5 = same as Off). Pass B uses just 8 pixel shaders. G6 (5 shaders, ~50–65 draws, mostly `a452`) = background + shadows: skipping it broke the background and removed shadows. G2 (`f895` ~6 draws, `8cc4` 1) = the real shadows (none under the table or the ball). The 'choppy ball trail' note came from group 1, which skipped nothing, so it was most likely not the test. G4 (`635f`, 1 draw): nothing visible. Last-10 s rally FPS: Off 44.0, all of pass B skipped 44.7, so pass B is worth < 1 FPS |
| **v71** | Test: skip one pass-B shader at a time | Never run: owner chose to keep shadows (cheap, look good) and pinned the question |
| **v72** | Main scene pass round: census; gamma targets 8-bit; main pass clipped to left half; `TU_DEBUG=nolrz`; `TU_DEBUG=noubwc` | Last-10 s rally FPS: Off 44.2. Gamma 8-bit 44.3: no main-pass draw uses a gamma target, so it does nothing (dropped). **Left half 47.6**: halving main-pass pixels saves only ~1.6 ms, so pixel work there is ~3 ms of ~22.6 ms; the main pass isn't pixel-bound. No LRZ 44.9 (no effect: LRZ isn't helping). **No UBWC 39.0** (compression is worth ~5 FPS; already on). Main pass ≈ 390 draws/frame |
| **v73** | Where does the frame time go? Diagnostics (picture breaks): main pass with no pixels (vertex work only), main pass skipped, render-target copies (EDRAM transfers) skipped; counters for transfer draws and pixels | Not run; folded into v74 |
| **v74** | v73's diagnostics + `execute_unclipped_draw_vs_on_cpu=true` | Last-10 s FPS, Off 42.9. Main pass no pixels / skipped: **screen went black and the game stopped drawing the match** (15 / 304 draws per frame instead of ~775), so those numbers (55–56) aren't comparable; inconclusive. **RT copies skipped: 44.3 (+1.4)** and the rally looked normal (26 copy draws, ~4.7 screens of pixels per frame). Unclipped draws on CPU: 43.3 (noise), copies unchanged at 26/frame, CPU load unchanged (GPU thread 60% vs 59%); dropped |
| **v75** | Only test left: skip render-target copies, played longer (menus, replays, other venues/modes) to see if anything needs them. If nothing breaks, it joins the Hidden passes switch | Folded into v76 |
| **v76** | Two tests: skip render-target copies (played longer), and **calmer GPU wait**: the game's wait-for-GPU loop `sub_82359DC0` (D3D fence wait: checks the GPU's read pointer, calls `sub_823643E0`, then counts a stack variable down from 100 with the PPC low-priority hint, repeat) kept one big core ~80% busy all match. `stage2/native/patch_game_gpu_wait.py` inserts `TtGpuWaitPause(r11)` at `loc_82359E30`; with `TT_TEST=calmwait` it sleeps 100 µs on each countdown's first pass. Goal: less CPU load / heat at the same FPS Also: Shader threads row removed (owner), fixed at 4 (`--vulkan_pipeline_creation_threads=4`; only affects first-visit shader preparation) | Last-10 s FPS: Off 42.3, **Calmer GPU wait 43.0** with the spinning thread at **~21% of a core instead of ~86%** (top-6 threads ~146% vs ~228% CPU), no visible change. **Skip RT copies 43.7 (+1.4, same as v74)**, normal in the red-carpet hall and the Yasaka venue |
| **v77** | Both made permanent: GPU wait sleeps (always on, not a visual change); render-target copies skipped as **F12** under the Hidden passes switch. Test row, screenshot stamp and test counters removed | — |
| **v78** | Load-reduction round (no intended visual change), Test row: **Repaint on new frames** (`TT_TEST=newframes`: presenter waits before taking the guest image until the game has refreshed it, ≤~120 Hz, ≥10 Hz; overlay's own 60 Hz sleep skipped; counters `tt_present_stats`), **Less texture hashing** (`lesshash`: F9 doesn't hash GPU-written textures, and a CPU-written texture that changed on its last 8 loads is reloaded without hashing, re-checked every 16th load), **Both**, and **Stereo sound mix** (`TT_TEST=stereo`: Android reports a 6-channel output, so the game's 5.1 mix was folded to the Thor's speakers by Android; this uses the SDK's own stereo fold instead; owner hears ball hits as muffled/hollow/distant). Also: the "Loading main menu" screen (ImGui, `tabletennis_app.h`) now uses the start-screen look: GamePocket (copied from the APK to files/ and passed as `TT_UI_FONT`), 40/20 px = 2×/1× its pixel grid, white title, grey line, black Also: **frame pacing** ported from Table-Tennis-Rockstar-PC v1.0.6–v1.1.2 (limiter moved before `__imp__VdSwap`, absolute deadlines, late frames rebased; was a relative sleep after the swap), and a **40 FPS** frame-rate choice (pref `fps_v2`, old `fps` index migrated) that asks Android for the screen's 120 Hz mode (`preferredDisplayModeId`; 30/60 ask for 60 Hz; supported modes logged to logcat) | Last-10 s, all ~43.7 FPS. **Less hashing: 42 → 3.4 MB hashed per frame, GPU thread 64% → 47% of a core** (kept, permanent in F9). Repaint on new frames: no gain (SDLThread 25% → 21%). **Finding: the screen was repainted only ~22 times/s in every mode while the game made ~44 frames/s**: F8 makes the UI thread wait on the CPU for its paint, which sits in the GPU queue behind the game's queued frames, so about half the game's frames were never shown. Stereo / 40 FPS / loading screen not in this run (built before they were pushed) |
| **v79** | Tests: **Paint without waiting** (`TT_TEST=nowait`: the paint signals the present semaphore and the present waits GPU-side; acquire still on a CPU fence), **No wait + new frames only** (`nowaitnew`: plus the v78 repaint-on-new-frames wait), **Stereo sound mix**. 40 FPS option, frame pacing, loading screen also in this build | Stereo sound mix: "way better" (owner), maybe too much echo on the ball → permanent as **F13**. Last-10 s, 60 FPS cap: Off 43.6 game frames / **21.8 repaints/s**; Paint without waiting 43.5 / 60.2 (every frame shown, plus repeats); **No wait + new frames 43.7 / 43.6** (one paint per frame, GPU thread 31%). **40 FPS**: the Thor has 1080x1920 @60 and @120 (default 120); 40 FPS mode ran 39.7 game frames, GPU thread 25%, main thread 10% (much lower load). Owner: everything looked and played fine |
| **v80** | F13 stereo mix permanent; Test row: Paint without waiting, No wait + new frames only, **Less echo** (`TT_TEST=echo50`: rear channels 0.5 in the stereo fold instead of 0.707), **Much less echo** (`echo25`: 0.25) | Built v79 instead; echo tests carried to v81 |
| **v81** | Made permanent: **F8** UI thread no longer waits for its paint (present waits GPU-side), **F14** repaint once per new game frame (presenter; overlay's 60 Hz cap removed), D4 counters. Test row: Less echo / Much less echo only | Owner picked **Much less echo** (rear 0.25) |
| **v82** | Wrap-up: F13 rear channels fixed at 0.25; Test row and all test switches removed (no TT_TEST left). Final state: rallies ~43–45 FPS at 60, every frame shown; steady 40 at 120 Hz with much lower load | — |
| **v83** | Start screen: self-playing vertical Pong in the empty strip left of the menu (`PongView.java`, ported from the owner's canvas Pong in github.com/henroids/not_portfolio `js/script.js`; both paddles computer-controlled, pixel grid, start-screen colours; runs only while the start screen is in front) | — |
| **v84** | New optimisation round (goal: 60 FPS, less load). Source review found what earlier rounds missed: **the emulator ends and restarts the render pass for every upload** (`VulkanSharedMemory::UploadRanges` → `SubmitBarriers(true)`), ~310 times per frame, plus every texture load and resolve; render targets are 1280×2048 / 640×4096 and every pass covers all of it; a CPU write throws away up to 256 KB of GPU-buffer contents around it, so ~7 MB is re-uploaded per frame. Test row (`TT_TEST`): **Uploads before pass** (`hoist`, T1: an upload inside an open pass is recorded in front of the pass when no draw of that pass read those pages), **Memory watch 16 KB / 4 KB** (`watch16` / `watch4`, T2), **Crop pass area** (`area`, T3: pass area = union of its draws' scissors and clears), **No copies at all** (`nocopy`, T4: F12 without the empty pass and depth-store), **All four** (`all`), **All four + tiled GPU** (`allgmem`, also `TU_DEBUG=gmem`). New profile line: render passes per frame, uploads moved / could move / that cut the pass, memory-watch faults | Thor, Turnip V39, rallies: Off 46.5 (256 passes/frame); **Uploads before pass 52.3 (68 passes; 296 of 297 in-pass uploads moved)**; watch 16 KB 45.7 and 4 KB 45.4 (uploads 6.8 → 5.0 → 3.8 MB/frame and no texture hashing at 4 KB, but faults 37 → 172 → 340/frame, same upload count, no FPS); Crop area 45.3; No copies 45.3; All four 52.8; All + `TU_DEBUG=gmem` 47.8–52 (no better). |
| **v85** | **F15** uploads before the pass made permanent (off with Hidden passes → Drawn, like F10–F12). T2–T4 code, Test row and `TT_TEST` removed. Profile keeps the render-pass line. | — |
| **v86** | Measuring what the ~31 resolves per frame cost before building a direct copy. Test row: **Slow resolved textures** (`TT_TEST=freeze`: a GPU-written texture is converted only every 8th time) and **Slow resolves** (`noresolve`: the copy part of a resolve only every 8th time). Both break the picture on purpose. Every distinct resolve and resolved texture is written to `resolves.txt` in the logs. Load tracking: `cpu_threads.txt` now has whole-app CPU per sample and is archived per run in `runs/` (GPU busy % and clock were already in it). | Thor, V39, rallies: Off 52.7 FPS (GPU 99 %); Slow resolved textures 59.1 (GPU still ~99 %); **Slow resolves 59.8, capped, GPU ~80 % @ 615–680 MHz**. So the resolve chain is ~6 ms of the ~19 ms frame, the texture-conversion third alone ~2 ms. Shapes seen (`resolves.txt`): colour k_8_8_8_8 1x → texture format 6 (endian 8in32, swap R/B, tiled) at 1280×720, 640×360, 320×184, 160×96, 80×48, some via a 4x-MSAA view used as a 2×2 downsample; depth D24S8 → texture format 22 (k_24_8) at 1280×720, 1440×1280, 1120×704 (×2), 640×480 (×3). |
| **v87** | v86 tests and `resolves.txt` removed. Test row: **Skip unused resolves** (`TT_TEST=skipres`): depth resolves from the 640- and 1120-wide buffers whose draws F10 already skips (1120×704 ×2, 640×480 ×3 ≈ 10 of ~44 MB resolved per frame) are done only the first 4 times per destination. Profile counts them. | Thor, V39: Off 51.9 → **55.5 FPS**; 2.7 resolves skipped per frame, resolved bytes 43.5 → 36.2 MB/frame; GPU still 98 % @ 680 MHz, app CPU ~135 %; shadows unchanged in screenshots. |
| **v88** | **F16** made permanent (under Hidden passes); Test row removed. | — |
| **v89** | Test row: **Direct colour resolves** (`TT_TEST=direct`): a plain colour resolve (8888, 1x, no offsets, one render target owning the area, exactly one existing 8888 texture at the destination page) becomes one `vkCmdCopyImage` render target → host texture; guest memory is not written and the texture is not invalidated. The raw copy doesn't do the resolve's red/blue swap, so such a texture is sampled through a view with R and B swapped (`tt_rb_swapped_`, bindings reset when it flips). Render-target images gain TRANSFER_SRC usage. MSAA-sourced and depth resolves still take the old path. Counter in the render-pass profile line. | Thor, V39: Off 54.8 FPS, GPU 97–99 % @ 680 MHz, app CPU ~135 %. **Direct: 60 FPS (97 % of a 6-minute session at ~60), GPU ~90 % @ 680 MHz in rallies, app CPU ~148 %**; 12.8 resolves/frame copied directly, texture loads 41.7 → 9.6 MB/frame, uploads 7.2 → 3.0 MB/frame, render passes 67 → 48. Colours, bloom, blur, shadows correct in 7 screenshots. |
| **v90** | **F17** made permanent (under Hidden passes); Test row removed; README: rallies at 60. | — |
| **v91** | Lower GPU load, step 1. Test row: **Direct downsample resolves** (`TT_TEST=msaa`): colour resolves from a 4x-MSAA render target with all four samples averaged (the game's 2×2 downsample for its blur buffers, 640×360 and 320×184) go through `vkCmdResolveImage` on the F17 path. Profile now shows colour resolves and how many went direct (the rest of the resolves are depth). | Thor, V39, both runs capped at 60: Off 18.1 of 26.1 colour resolves direct, GPU ~96 % @ 680 MHz; **test 26.1 of 26.1 direct, GPU ~86 % @ 680 MHz**, GPU-written texture loads 10.4 → 2.1 per frame; app CPU ~150 % both. Owner sent logs without a comment on the picture. Left: ~2 depth resolves per frame on the old path. |
| **v92** | 4x path made part of F17; Test row removed. | Owner: picture looked fine. |
| **v93** | Test row: **Direct depth resolves** (`TT_TEST=depth`): a plain depth resolve (D24S8, 1x, no offsets, one depth render target owning the area, exactly one k_24_8 texture at the destination, host format R32F) is written by a small compute shader (SPIR-V embedded in the patch; GLSL: `imageStore(dest, p, texelFetch(depth, p, 0).r)`) straight into the texture. R32F single-level 2D textures are created with STORAGE usage for this. Pipeline, pool and per-texture view/set are created lazily and never freed. Profile counts them. | Thor, V39, both runs capped at 60: Off GPU ~83.5 % @ 680 MHz; **test ~81 %**, 2.2 depth resolves per frame written directly, GPU-written texture loads 0.2 → 0.0 per frame (nothing resolved goes through guest memory any more); app CPU ~152 → ~155 %. No crash. Owner sent logs without a comment on the picture. |
| **v94** | **F18** made permanent (under Hidden passes); Test row removed. | Owner's 5 screenshots: shadows and lighting correct. |
| v89 on Xperia 1 V | Owner's phone, v89 build with Direct colour resolves on: 59.3–59.9 FPS per minute for 8 minutes (whole session 95 % at ~60), while the big cores throttled 2.8 → 1.4 GHz and app CPU rose 150 → 340 % of a core (same work at lower clocks). Was ~45 → 35 FPS on Nov 7 (v80s). GPU load isn't readable on this phone. | README tested-devices row updated. |
| **v95** | Lower load, uploads (~7 MB/frame re-copied to the GPU buffer). Test row: **Skip unchanged uploads** (`TT_TEST=skipsame`: per-page XXH3 of what was last uploaded, kept in `SharedMemory::tt_page_hash_`, cleared for pages the GPU writes; a page that hashes the same is made valid without copying), **Memory watch 4 KB / 16 KB** (`watch4` / `watch16`, the v84 T2 again now that load is logged per run). Profile line: KB left out as unchanged, memory-watch faults. | Thor, V39, all at 60 FPS. Off: GPU 79.4 %, app CPU 151 %, 7.3 MB uploaded, 46 faults/frame. **Skip unchanged: 5.3 of 6.7 MB/frame was unchanged**, yet GPU 81.6 %, CPU 162 %. Watch 4 KB: 4.1 MB uploaded, texture checks gone (0.1/frame), but 410 faults/frame, GPU 83.3 %, CPU 181 %. Watch 16 KB: 5.4 MB, 189 faults, GPU 82.4 %, CPU 167 %. **None lowers load (hashing and write faults cost more than the copies they save); all removed.** Uploads are no longer worth chasing now that they don't cut passes. |
| **v96** | Test row: **Crop pass area** (`TT_TEST=area`, the v84 T3 again: passes are now few and long, so the driver may render them in tiles, where the 1280×2048 area is loaded and stored per pass), **Crop + tiled GPU** (`areagmem`, also `TU_DEBUG=gmem`), **Untiled GPU** (`TU_DEBUG=sysmem`). | Thor, V39, all at 60 FPS: Off GPU 82.5 %; Crop 83.8 %; Crop + gmem **96.1 %** (tiling is much worse); sysmem 82.2 % (= default, so the driver already renders straight to memory). App CPU 155–158 % in all. **No gain; all removed.** |
| **v97** | Measuring round, picture broken on purpose. Test row: **Centre only: main scene** (`TT_TEST=pix1280`: draws into 1280-wide targets clipped to the centre quarter) and **Centre only: everything** (`pixall`: every draw's scissor shrunk to its centre quarter). The GPU load left over is vertex and per-draw work. Profile: vertices per frame. | Thor, V39, all at 60 FPS. GPU work as busy % × clock: Off 83 % @ 680 MHz (564); main scene at a quarter 79 % @ 615 (486, −14 %); everything at a quarter 75.5 % @ 615 (464, −18 %). So **all pixel work is only ~20–25 % of the GPU frame**; ~350,000 vertices per frame over ~750 draws. The rest is vertex work and per-draw cost. |
| **v98** | Measuring. Test row: **Empty draws** (`TT_TEST=tri`: on 3 of every 4 frames each draw is cut to 3 vertices), to separate the cost of issuing ~750 draws from vertex shading. | Thor, V39. Off: 83 % @ 680 MHz (564), 339,000 vertices/frame. Test: 66 % @ 615 MHz (406), 89,000 vertices/frame. Solving for a frame with every draw at 3 vertices: ~353, i.e. **~63 % of the GPU frame is there even with no geometry and no pixels**: per-draw setup (~750 draws, ~11 µs each), not vertex shading (together with pixels ~37 %). |
| **v99** | Test row sets Turnip shader-compiler switches: **Driver: constants from buffers** (`IR3_SHADER_DEBUG=nouboopt`: no copying of uniform-buffer ranges into constant registers per draw) and **Driver: no shader preamble** (`nopreamble`). Profile: pipeline binds and descriptor-set binds per frame. | Thor, V39, all at 60 FPS: Off 82–84 % @ 680 MHz; nouboopt 83–87 %; nopreamble 80–84 %. **No effect; removed.** Counters: ~165–185 pipeline binds and ~940–1090 descriptor-set binds per frame for ~670–765 draws, so program switches are too few to explain the per-draw cost. |
| **v100** | Measuring. Test row: **Slow image copies** (`TT_TEST=slowcopy`: each destination's F17/F18 direct copy is issued only every 8th time), because v98's 'empty' frame still contained the ~31 resolve copies. | Thor, V39, both at 60 FPS: Off 83 % @ 680 MHz (564); test ~84 % @ 615 MHz (517): **the copies are ~8 % of the GPU frame**. Removed. |
| **v101** | Census: pipeline barriers and buffer copies per frame in the profile (on Adreno a barrier can make the GPU wait until idle). | Thor, V39, 60 FPS (98 % of a 6-minute session), GPU ~82 % @ 680 MHz, app CPU ~150 %: **114 pipeline barriers and 7 un-moved buffer copies per frame** for ~656 draws and ~67 passes. Not excessive; nothing obvious left to cut on the Xenos backend. |
| **v102** | Census removed. **End of the 60 FPS / lower-load round** (owner happy). State: rallies 60 FPS on the Thor and the Xperia 1 V; Thor GPU ~82 % @ 680 MHz (was 99 % at ~45 FPS); app CPU ~150 % of a core. Measured split of the remaining GPU frame (v97–v100): pixels ~20–25 %, resolve copies ~8 %, the rest fixed per-draw/per-pass cost of the Xenos emulation. Further big gains need the own-renderer route (section 7). Next: Retroid Pocket Duo (Adreno 722) once logs arrive. | — |
| **v103** | **Retroid Pocket Duo** (Dragonwing Q-7790, Adreno 722, Android 16; owner's Turnip builds: Turnip-Duo-v5.1, Gen8 V38/V39, mrpurple T30). v102: menus steady at 40 FPS (40 setting), then `GPU faulted or hung (VK_ERROR_DEVICE_LOST)` at the first serve with Turnip-Duo-v5.1 and V38. Morning v89 build (F17 off): matches ran (~20–25 FPS at the 60 setting, mrpurple 1:37 without a crash; one Turnip-Duo session lost the device after 1:21). Suspect F17/F18 on A722. Test row: **No direct copies** (`nodirect`, F17+F18 off), **No direct downsample** (`no4x`), **No direct depth** (`nodepth`). GPU busy/clock not readable on this device (SELinux). | Not run: the owner switched to the **system (Qualcomm) driver**, where v102 does not crash. Test row removed in v104. If Turnip on Adreno 722 matters again, re-add it. |
| **v104** | Duo on the system driver (Qualcomm 0x80320049, Vulkan 1.3.284), v102, all shortcuts active (26/26 colour and 2 depth resolves direct): **matches at ~45–52 FPS with the 60 setting** (menus 60); CPU ~283 % of a core, big core 2.8 GHz, ~72 °C. **40 FPS setting is broken there: menus 40 but matches ~22 FPS**, SDLThread 99 % of a core and '0.0 repaints/s' in the profile (presenter/F8/F14 on this driver at 120 Hz; not investigated yet). Owner reports: one strong stutter at the first serve hit of a game (log: 263 ms + 140 ms spikes at 1:00), and a black screen now and then between menus. Added **D5**: logs any pipeline creation, shader translation or rumble call of 15 ms or more ('tt-slow: … took N ms') to line up with 'tt: frame spike'. v103 Test row removed. Docs (README, DEVLOG, HANDOFF, BUILDING) brought up to date. | Duo, v104, system driver, AA Off, 60: no `tt-slow` lines at all, because REXGPU_* lines never reach the exported log (only the core category does), so the pipeline/shader timings were lost; no rumble call ≥ 15 ms. With **Shaders: Wait**, stalls of 0.3–0.7 s at every launch and 0.5–**4 s** in the first minute of a match, again on the next launch; with Async, spikes ≤ 0.2 s. The SDK creates every pipeline **without a VkPipelineCache**: Turnip has its own disk cache, Qualcomm's driver apparently doesn't, so it recompiles on every launch. |
| **v105** | **F19**: persistent VkPipelineCache (`shaders/tt_vk_pipeline_cache.bin` next to the SDK's shader storage; loaded at shader-storage init, written every 16 new pipelines or 15 s and at shutdown; 'tt: pipeline cache ready (N KB loaded)' in the log). D5 now logs to the core category. | Duo, system driver, AA Off, 60, Shaders Wait. Launch 1 (empty cache): **92 slow pipeline creations** (up to ~490 ms each), stalls up to 4.6 s at 0:18 and 2.1 s at 0:46. Launch 2 (2,763 KB loaded): **12 slow creations** (max 272 ms), largest stall 0.8 s at 0:57 (first serve area); rallies 60 in menus, ~44–50 FPS in the match. The remaining ones are probably pipelines made in the last seconds of launch 1 that were never written (save only every 16 pipelines / 15 s, and Android kills the app without a shutdown). |
| **v106** | F19 also saves from a background thread within 3 s of any new pipeline. | Duo, same settings, three launches: cache 3,017 → 3,031 → 3,043 KB; slow pipeline creations **1, 1, 4** (92 on an empty cache); worst stall 0.3 s / 0.3 s / 1.6 s (the last one 3 new pipelines, ~1.3 s). Remaining at every launch, with no pipeline or shader work logged: ~0.68 s at 0:00, ~0.55 s at 0:10–0:15 (loading), and **~0.3 s right as the match starts (60 → ~40 FPS)**: the first-serve stutter. |
| **v107** | D5 also times texture requests, memory uploads and whole draws (≥ 15 ms), to see whether the ~0.3 s match-start stall is in the emulator's draw path at all. | Duo, same settings: cache 3,218 KB, **no slow pipeline creation at all**. Match start (0:37): one texture request of 49 ms inside a 387 ms stall, so ~85 % of it is outside the emulator's draw path: the game loading the match (the Thor shows 0.3–2 s spikes at match start too). Not pursued. Black screen (owner's screenshot: overlay 'FPS: 0.0' in red, i.e. the game stopped presenting) in a second session: game frames stopped ~0:07, right after 'Startup Flash state 3' (main menu), while the game thread kept running; logs were exported ~3 s later, too short for the 10-s profile. Same startup sequence in every good session. Open: needs a capture that waits ~15 s on the black screen. |
| **v108** | Launcher: **Frame rate** (60/40/30/Uncapped) and **Shaders** (Async/Wait) rows removed (owner): always `--framerate=60` (60 Hz screen mode where available) and `--async_shader_compilation=false`. Hidden passes kept under its name (owner: a 'shortcuts' label would invite turning it off). | — |
| v108 on the Duo | 18-minute session, system driver, 720p, AA Off: 53.7 FPS average incl. menus, ~52 in matches (the earlier 46.6 was one 1.5-minute match); 51% of the time ~60, 44% ~45, 5% ~30; 10 stalls ≥ 80 ms; pipeline cache 3,294 KB, 0 slow creations; GPU-command thread 86% of a core (near its limit there); CPU 61–65 °C, app CPU ~200%. | README Duo row: ~50–53 FPS. |
| **v109** | Start screen rebuilt after Sunflower Seeds (owner). **Send logs to GitHub** (`LogUpload.java`, Settings › Logs, off without a key): each finished session goes to `henroids/sunflower-seeds-logs` (private) as `table-tennis/<model>-<time>.zip`, without `hotcode.txt` (game code). `versionCode` stays 1 so going back to older builds keeps working. | Not tested on a device yet |
| **v110** | FPS counter in the start screen's look (owner's choice from mock-ups): purple FPS tab, whole number in dot-matrix digits, mint ≥ 55, amber 30–54, red below, no ms. Made the main version 2026-12-22 at the owner's request (v108 = `a610103`). Drawn as rectangles from bitmaps in `tabletennis_app.h`, sized as 1/1080ths of the screen height because ImGui units are ~2.25 px on the Thor. Loading title 40.96 → 30.72, as v109's Silkscreen ran ~50% wider than the old font. | Drawing code compiled and rendered on its own; start screen seen working on the Duo 2026-12-23 (matches ~52–56 FPS) |
| **v111** | "Settings" under the gear was cut off (a vertical LinearLayout's default child width is MATCH_PARENT, so it got the icon's width): fixed. Owner: **on the Duo he can hardly move the serve left/right** with the stick. Checked: SDK SDL driver, SDL's Android axis code and the intro-skip input filter (lets go after the main menu) all look right, and nothing logged stick values. Added **D6** `tt-pad` lines (what the game reads: buttons, stick travel in %) and `logs/controller.txt` (`StickMonitor.java`: Android's stated range vs. real travel). | Waiting for a Duo log with a few serves. Travel well under 100% in controller.txt = the device's stick/calibration; full there but not in `tt-pad` = our input path; full in both = the game. Remove D6 and `StickMonitor.java` (and its two hooks in `GameActivity`) once this is settled |
| **v112** | Logs sent from the app go to their own private repository, `henroids/black-mesa-tennis-logs`, folder `logs/` (owner: this is a different project from Sunflower Seeds). The owner creates that repository and the key. | Works: first Duo logs arrived 2026-12-23 |
| **v113** | **F20**: v112's Duo log (owner: moving the player is fine, but on the serve no adjusting left at all, right only with a lag and only once) shows Android's own values for the left stick stop at −0.75…−0.79 to the left but 0.92…0.95 to the right, and the game gets exactly that; no stalls or missed reads at the serves (~50–53 FPS). Guess: the serve needs nearly full travel. F20 counts 72% of the travel as full on Retroid's built-in controller only (vendor 2022, product 3001), direction kept. | Maths checked on its own; waiting for the owner's serve test. If it isn't fixed, look at the game's serve code (threshold / step logic) and compare with the Thor |
| **v114** | **The Duo serve problem was the device's stick calibration, not the port.** Owner recalibrated the sticks on the Duo; the next log shows the left stick at −1.00…1.00 (was −0.79…0.95) and he says it works. F20, D6 and `StickMonitor.java` removed (owner doesn't want extra sensitivity in rallies); the input code is back to what it was in v110. An old `controller.txt` may stay in the Duo's logs folder; ignore it. | If someone reports weak or one-sided aiming or serving: calibrate the sticks first |
| **v115** (branch `speed`) | **F21**, from Fisticuffs build 50: the SDK forgot after every frame which guest memory the GPU buffer already holds (`clear_memory_page_state`, on by default), so nearly everything drawn was uploaded again (Duo, 2026-12-23: 369 uploads / 6.6 MB per frame; v95 had found 5.3 of 6.7 MB unchanged). Now it forgets only after physical memory was allocated, freed or reprotected, and compares 32 pages per frame as a safeguard: one missed write logs `tt-watch: a write to ... was missed` and brings the old way back for the session. `--clear_memory_page_state=true` = old behaviour. | **Withdrawn before any result:** in Fisticuffs the same change (build 50) gave an orange head and crackling commentary on the Duo. See v117 |
| **v116** (branch `updates`) | Auto update and the split into app and game pack (see "Decided"). MCLA's repository has disappeared, so the parts used are in `third_party/mcla` now; before that a fresh install could no longer work. | GitHub builds it (6 min, 35 MB, pack abi `db7b524423e61c49`). Runs on the Duo (owner, 2026-12-24) |
| **v117** (branch `updates`) | The build number on the home screen, next to the title; a press checks for updates (owner). F21 again, now a **test that is off by default** (Settings › Graphics › "Test: less copying", `--clear_memory_page_state=false`). Also new: it goes on refreshing every frame until 300 frames after physical memory was last allocated, freed or reprotected. | Waiting for the owner: on the Duo one match with it off and one with it on, then the Thor; a second venue and other players once. Default only if picture and sound are right in several matches on both and the frame rate gains |
| **v118** (never published) | Updates and logs over the home Wi-Fi, from Fisticuffs build 54. Asked the PC first, as GitHub was suspended. | Server, search, download and log sending tested against each other on Linux (Mono) |
| **v119** (never published) | GitHub first again; the Wi-Fi way only as a backup. | Compiles; Wi-Fi part not tried on Windows or a device with this app |
| **v120** (branch `updates`) | Chosen by the owner from `Ideas from Fisticuffs` (2026-12-25): logs are sent only when he presses **Send logs**; Performance log off by default (new pref key, so it is off once for everyone); `ThreadPriority.java` raises thread priorities in every session (was in `ThreadMonitor`, so only with the log on); F21 removed. **The unnamed profiler thread shows as `SDLThread`** (the busier one of the two): 47% of a core of 272% on the Duo. Name it (`pthread_setname_np` in `tt_profiler.cpp`) the next time a new game pack is needed anyway. | Before (Duo, profiler on): median 50.7 FPS, app CPU 272% of a core, ~82 °C after 15 min. **Duo, 2026-12-25 (system driver, 720p, 5 min): median 59.2 FPS in minutes 1–5** (lowest 52.2, typical longest frame 21 ms), against 49.8–51.2 (43.2–45.7, 29–30 ms) for the same minutes on 2026-12-23. Different matches; the screen was at 60 Hz this time, before that unknown (owner). Write the real refresh rate into `sessions.txt` with the next app change. **Numbers taken with the Performance log on are too low on weak devices** |
| **v121** (branch `updates`) | **F22, a test that is off by default**: Fisticuffs' `refresh-when-needed.patch`, adapted: vertices and indices stay in the GPU buffer from frame to frame until the game changes them; never textures. Switch: Back button in the game › "Test: less copying", takes effect at once and is remembered (pref `test_f22`). It waits until 300 frames after physical memory was last taken, freed or reprotected ("On, waiting"), and compares 32 pages a frame with what was uploaded; one missed write ends it for the session ("Stopped itself", `tt-watch: a write to ... was missed`). The switch is a pair of atomics in `android_gpu_driver.cpp`, so no new game pack. `tt-watch: less copying on/off: shapes kept in N of M frames, X uploads per frame` every 600 frames and at each switch. Also new: `load.txt` (every 30 s and at each switch: app and graphics-thread load, temperature, real refresh rate, the switch), written without the Performance log. Checked off the device: `shared_memory.cpp` run against a simulated game (writes, GPU writes, switching, a missed write). | Waiting for the owner: Duo, one match off / on / off, a second venue; then the Thor. Default only if picture and sound are right on both and the frame rate or load gains; otherwise remove it |
| *Next* | If needed: textures-in-use (needs plug-in function names in the profile), core affinity. Idea 6 doesn't apply, except Turnip `noearlypreamble` as its own test | — |

### Ruled out (no measurable effect)
Occlusion queries (the game makes none), frames in flight (beyond 3 hurts pacing), guest
vblank pacing, resolution (540p = 720p), AA/FXAA, Turnip sysmem/nobin/gmem, UI repaint rate,
sampler pool, EU vs US disc, the presenter's empty submits, "kicking" the GPU, the driver
version (all Turnip builds 36–38.5). From v84–v101: smaller memory watch (4/16 KB), skipping
unchanged uploads, cropped pass area, dropping copies entirely, Turnip `IR3_SHADER_DEBUG`
nouboopt/nopreamble.

## Visual-risk changes (owner's rule: keep them easy to undo)

Changes that remove or skip rendering work, verified only in a couple of venues, a few
opponents and exhibition matches. Each must stay switchable or individually
removable, so a problem in another venue/character/mode can be checked and traced quickly.

| Change | Build | What it skips | How to turn it off |
|---|---|---|---|
| F10 | v61 | depth-only passes into 640- and 1120-wide depth buffers (~37 + ~57 draws) | launcher Hidden passes → Drawn |
| F11 | v67 | full-size pass writing neither colour nor depth (~96 draws) | launcher Hidden passes → Drawn |
| F12 | v77 | render-target copies between passes (~26 draws, ~5 screens of pixels per frame); seen fine in 2 venues | launcher Hidden passes → Drawn |
| F15 | v85 | uploads recorded in front of the open render pass when no draw of that pass read those pages (page-level check); no visual change expected or reported | launcher Hidden passes → Drawn |
| F16 | v88 | resolves of the 640- and 1120-wide depth buffers (the ones F10 no longer draws into) skipped after the first 4 per destination; shadows unchanged in one venue | launcher Hidden passes → Drawn |
| F17 | v90 | plain colour resolves copied render target → host texture directly; guest memory at the destination is not written (anything else reading those bytes would see stale data; the path is only taken when exactly one 8888 texture sits at that page) | launcher Hidden passes → Drawn |
| F18 | v94 | plain depth resolves written straight into the host texture by a compute shader; guest memory not written (same caveat as F17) | launcher Hidden passes → Drawn |
| F9 (lower risk) | v55 | GPU re-conversion of textures whose guest bytes are unchanged | remove section F9 |
| Game MSAA 1 sample | ~v20 | the game's 4-sample tiled rendering | `TtGameMsaaOverride` in main.cpp |

When something looks wrong somewhere: switch Hidden passes to Drawn and compare. If it fixes
it, split the toggle per pass to find which one, then decide (keep drawn there / find a
narrower condition). For anything else, `bash tools/use_version.sh <n>` builds an older build.

## 6. Current understanding of the bottleneck

State at v108, AYN Thor (Adreno 740, Turnip Gen8 V39), rallies at 720p, FXAA, 60 FPS cap:

- **60 FPS with headroom**: kgsl reports the GPU ~82% busy at 680 MHz (it was 99% at ~45 FPS
  before v84). App CPU ~150% of a core.
- **Where the remaining GPU time goes** (v97–v100, as busy % × clock): pixels ~20–25%, resolve
  image copies ~8%, the rest a fixed cost per draw/pass (~660–780 draws, ~67 render passes,
  ~114 barriers, ~170 pipeline binds, ~1,000 descriptor-set binds per frame). Vertices are few
  (~350,000 per frame).
- **No resolve goes through guest memory any more** (F17/F18): 26 colour and 2 depth resolves per
  frame are direct copies; GPU-written texture loads are 0 per frame.
- Uploads: ~6–7 MB per frame, ~80% of it unchanged bytes, but every way of avoiding the copy
  (hashing, finer memory watch) cost more than it saved (v95).
- CPU: not a concern on the Thor. The game's GPU-fence spin is a sleep, texture hashing ~3 MB per
  frame, the emulator's GPU thread ~35% of a core.
- Presentation: since F8/F14 the screen shows every game frame.

**Other devices:** Xperia 1 V (same chip): ~60 FPS, keeps it while throttling. Retroid Pocket
Duo (Adreno 722, system driver, AA Off): ~50–53 FPS in matches (18-minute session on v108: 53.7
average incl. menus, 51% of the time ~60, 44% ~45, 5% ~30; 10 stalls ≥ 80 ms; 0 slow pipeline
creations; GPU-command thread 86% of a core, CPU ~61–65 °C), app CPU ~200–280% of a
core (its 40 FPS mode ran matches at ~22 FPS; the option was removed in v108); first-serve stutter fixed by F19 apart from the game's own match loading; occasional black
screen between menus (open).

### What the v84 review added

- **Render-pass restarts.** A phone GPU pays for every pass begin/end (state reload, flushes,
  waits). The Xenos backend restarts the pass for every shared-memory upload (~310 per frame
  for ~660 draws), every texture load and every resolve. v50 only skipped the barrier command,
  not the restart, so it didn't measure this. The NFS Most Wanted port measured the same thing
  on the same SDK: its 'uploads brought forward' switch, when turned off, cost ~15 ms of frame
  time.
- **Oversized passes.** Host render targets are as tall as the EDRAM allows (1280×2048,
  640×4096) and every pass's area is the whole target with load+store, 2.8–5.7× the pixels the
  game uses. Only matters when the driver renders a pass in tiles (GMEM).
- **Over-invalidation.** `SharedMemory::MemoryInvalidationCallback` widens every CPU write to
  256 KB. Everything in that block is uploaded again (and re-watched: mprotect on both the GPU
  thread and the game thread). The ~30 'CPU-written but unchanged' textures per frame (F9) are
  the same effect.
- **Resolves** (~31 per frame) each cost three full passes over the pixels: render target →
  EDRAM buffer, EDRAM → guest-format bytes in shared memory, then the texture load converts
  those bytes back into a host texture. v53 put the texture-load third alone at ~3 ms/frame.
  A direct render-target → texture copy is the next candidate after v84 (not built yet).
- **Why Switch 2 games run well on the same hardware**: those ports (e.g. BananaNative, 'NVN on
  Vulkan, no system emulation') run the game's ARM64 code directly and translate its graphics
  API calls to Vulkan one-to-one. Nothing imitates the console's GPU hardware. This port's cost
  is the Xenos/EDRAM imitation, not the game.

## 7. Suggested next steps

The owner considers the Thor work finished (60 FPS reached). Open items, in order:

1. **Retroid Pocket Duo:** the occasional black screen as the main menu appears (game stops
   presenting; needs a capture that waits ~15 s); whether its limit is the GPU or the emulator's
   GPU-command thread (83% of a core there vs ~35% on the Thor). The first-serve stutter was
   pipeline creation (fixed by F19) plus the game's own match loading (also on the Thor). If Turnip on Adreno 722 matters, re-add
   v103's test (F17 / F17-4x / F18 switches) to find which one faults.
2. **Flicker when the game is interrupted** (rotation, notification shade, other apps): owner says
   it doesn't affect play. Probably swapchain recreation; capture logs right after it happens.
3. **Lower load further on the Xenos backend:** little left (section 6). Candidates: ADPF
   performance hints (lets Android lower clocks when frames are easy; the NFS Carbon port uses
   it); upstream fix `cf75b896` (vertex buffers at an unchanged address are never re-requested
   in v0.10.0).
4. **Started on branch `renderer`** (see `RENDERER.md` there; separate test app, main untouched).
   **An own PM4-level renderer** (the NFS Carbon route) is the proven way to large further gains
   on this SDK: no game hooks, ~9–10k lines, replaces `rexgpu-xenos` through the `gpu_plugin`
   seam, Xenos backend kept as a fallback. Several weeks of test builds, since nothing can be run
   without the owner's devices. A high-level renderer like the Naruto recomps' (hooking the
   game's D3D calls) would be multi-month.
5. Re-check the visual-risk table whenever a new venue, character or mode looks wrong:
   Hidden passes → Drawn.

### Pinned / decided
- **GitHub (owner, 2026-12-24):** the account was flagged automatically and suspended for a few
  hours, then cleared; branches, tag and release were unchanged. **Since then: group changes into
  few pushes, only finished builds, and don't poll while a build runs** (it takes about 6 minutes:
  look once afterwards, or when he says so).
- **Wi-Fi backup:** `tools/home-share.ps1` + `PcShare.java` + stage 2 `--wifi`. Used for updates and
  logs only when GitHub fails. UDP broadcast and TCP on port 28654, `Downloads\App updates` on his
  PC. Port, messages and `home-share.ps1` are shared with Fisticuffs and Sunflower Seeds: never
  change them here alone. The game pack is not offered this way.
- **Auto update (owner, 2026-12-24; he had declined it on the 22nd):** modelled on Fisticuffs.
  *App* = Java, `librexruntime.so`, `librexgpu-xenos.so`, driver hooks: built by GitHub
  (`release-app.yml`, runs `stage1 --app-only` and `stage2 --app-only`) when `stage2/app/build.gradle`
  changes, published as release `v<N>`, offered by `Updater.java`. Nothing of the game may be in
  it (stage 2 checks). *Game pack* = `libmain.so` + `flash.rpf`: only built on the owner's PC,
  imported by `GamePack.java`, never published. So SDK `.cpp`, `include/rex/graphics` and Java
  changes reach him by an app update alone. Any other SDK header change alters the `abi` id and he
  must run stage 2 again: batch those and tell him. Changes in `stage2/native` (main.cpp,
  tabletennis_app.h with the FPS counter, profiler, game edits) need a new pack to show, but the
  old one keeps working. The commit message `v<N>: ...` is the "what's new" text he reads.
- **Shadows / pass B**: keep the shadows (owner). Real shadows are shaders `f895` + `8cc4`
  (~7 draws); the background is mostly `a452`. All of pass B is only ~+0.7 FPS.
- **Turnip sysmem**: within noise in three measurements; not added.
- **AA Off** = +1.3 FPS before 60 was reached (now no visible difference at 60); stays a launcher choice (owner).
- **Frame rate and Shaders rows removed (v108, owner):** the game is always capped at 60 (60 Hz
  screen mode where available) and always uses Shaders: Wait. 40 FPS was only useful while the
  Thor ran in the high 30s; 30 is unplayable; Async is pointless with the F19 pipeline cache.
- **Frame pacing** from the PC version: done (v78).

## 8. Communication notes for the owner

- **Public-facing docs:** README.md is written for other people building the port for their own
  device: no game files, own legally obtained ISO only, never share the APK. Keep its
  settings guide and FPS numbers current when results change.

- **Small wins count (owner, 2026-11-01).** Big jumps are unlikely now; several +0.5–1 FPS
  changes add up. Re-testing earlier ideas is welcome, since results change as other
  bottlenecks are removed (the game is now GPU-bound). Run re-tests through one temporary
  launcher "Test" row and remove it once the round is done.
- **UI look (owner, 2026-12-22):** the app's start screen, in-game pop-up, title card and loading
  screen use the "Scoreboard" look and layout of his Sunflower Seeds Native app (`Board.java`):
  Home (game card, status boxes) + Settings (sections left, rows right). The Windows installer
  still has the older black GamePocket look.
- **Clean up as you go (owner's standing rule).** When an experiment is finished, remove its code,
  env switches, launcher rows and counters in the same build that reports the result. Keep only
  fixes that measurably help and the diagnostics we actually read. Don't let dead code pile up.

- Give one command per build (`git pull && bash stage2/tt_android_stage2.sh`) and a short,
  concrete test: which launcher settings, ~2 minutes of rallies, export logs, report the FPS.
- Baseline settings for comparisons: **GPU driver Turnip Gen8 V39 (Thor) / System (Retroid
  Pocket Duo), 720p, FXAA, Hidden passes Skipped, Performance log On** (60 FPS cap and Shaders
  Wait are fixed since v108).
  At a capped 60 FPS compare GPU busy % × clock and app CPU %, not FPS. (Game MSAA is always off since v59.) Retired
  options are still env toggles natively (TU_DEBUG, TT_FRAMES_IN_FLIGHT, TT_UI_HZ, ...) but
  no longer in the launcher. Keep the launcher lean: remove test rows once a test is done.
- Menu stutter on page changes is shader compilation. The cache persists across builds
  (`SHADER_CACHE_VERSION` in `LauncherActivity.java` clears it only when changed).
  Since F19 (v105) compiled pipelines are also saved, so only a device's first launch stutters.
