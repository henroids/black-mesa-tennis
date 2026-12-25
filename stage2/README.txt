Stage 2 - build the app and the game pack (see ../README.md and ../docs/BUILDING.md)
=================================================================================
In the Ubuntu (WSL) window, after stage 1:

    cd ~/black-mesa-tennis && git pull && bash stage2/tt_android_stage2.sh

TableTennis.apk (the app) and TableTennis-game.zip (your game pack) are copied to your Windows
Downloads folder, or stay in ~/tt-android/. Don't share the game pack: it contains data from
your copy of the game.
If it fails, attach ~/tt-android/tt-stage2-logs.zip to an issue.
