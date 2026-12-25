# Contributing

Thanks for helping out. A few ground rules:

- **Never share game files.** Don't attach, upload or link disc images, game packs, `.xex` or `.rpf` files, translated game code, or the
  file `game_hotcode.txt` from the logs. Issues and pull requests with such files will be removed.
- **Code here has to be original,** or come from a project whose licence allows it, with a row in [NOTICE.md](NOTICE.md). Patches may name game functions by address,
  but must not contain the game's code.
- The project as a whole is under the [GPL-3.0](LICENSE), and so is what you add.

## Reporting a problem

See [Reporting problems](README.md#reporting-problems). Problems with the PC version belong in
[Table-Tennis-Rockstar-PC](https://github.com/davidptrssvea/Table-Tennis-Rockstar-PC).

## Making changes

- **Engine:** a section in `stage2/native/patch_sdk_vulkan_fixes.py`, and a line in the list at its top. It is applied to a clean SDK at every build and stops if it doesn't fit.
- **App:** `stage2/app/`. **Frame counter, profiler, edits to the game's code:** the other files in `stage2/native/`. Those need a new game pack before they show.
- **Whatever could change the picture has to be switchable.**
- Finished tests come out again, with their switches and counters.
- Every build that is handed out raises `versionName` in `stage2/app/build.gradle`, starts its commit message with that number (`v122: ...`, which is what players read), and gets an entry in
  [docs/DEVLOG.md](docs/DEVLOG.md) and a row in the [README's table](README.md#what-each-build-changed).
- Run `python3 tools/check_repo.py` before you send anything. GitHub does, too.
- Numbers only with device, driver, settings and build, and only measured ones.
