# What other projects do

Read between October and December 2026, to find out what could help here. None of them was run by us, and their numbers are theirs, on their games and devices.
The projects this port is *built from* are in [NOTICE.md](../NOTICE.md).

| Project | What it is | What we took, or could take | Licence |
|---|---|---|---|
| [Fisticuffs](https://github.com/henroids/fisticuffs) | Fight Night Champion for Android, by the same owner, on the same SDK | The updater, the split into app and game pack, and thread priorities without the profiler. Shapes kept between frames brought nothing here (build 121). Not tried: checking only the textures in use | Apache-2.0 |
| [Table-Tennis-Rockstar-PC](https://github.com/davidptrssvea/Table-Tennis-Rockstar-PC) 1.0.6 to 1.1.2 | The PC port this one is built from | Its steadier rhythm of pictures (build 78) | MIT |
| [NFS Carbon for Android](https://github.com/Sampreeth004/nfs-carbon-recomp) | Same SDK, same kind of chip | From 20 to 40 up to about 60 FPS with a renderer of its own, about 9,000 lines. The idea to place uploads before the pass (F15) was written here independently | None given: ideas only, no code |
| [NFS Most Wanted](https://github.com/codepdbh/nfsmw-android) for Switch and Android | Same SDK | A renderer of its own took it from 1 to 3 up to over 30 FPS on a Switch. Its history page measured the same price of cut passes | GPL-3.0 |
| MCLA Android port (repository no longer available) | Midnight Club on the same SDK | The Android build, the driver loader; and the same idea for the wait loop, tuned for speed where ours is tuned for less load | GPL-3.0 |
| [Naruto: Rise of a Ninja](https://github.com/jorjbarbosa/naruto-rise-recomp), [The Broken Bond](https://github.com/jorjbarbosa/broken-bond-recomp) | PC ports with a renderer that hooks the game's own graphics calls | One setting, tried in build 74: no gain. The renderer itself would take months to carry over | See there |
| [rac-rs](https://github.com/AsobiCodes/rac-rs) | A PlayStation 2 game in Rust | Nothing that fits | See there |
| Switch 2 games on the same chips | They run the game's own ARM code and translate its graphics calls one to one | Explains why those run well: nothing there imitates a graphics chip | |

**Fixes from the SDK's own tracker:** #441, #456 and #507 are in (F1 to F3). Upstream's `cf75b896` (vertex data at an unchanged address is never asked for again) isn't in version 0.10.0 and could be worth a look.
