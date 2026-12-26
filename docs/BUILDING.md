# Building black-mesa-tennis

This guide turns **your own** retail Xbox 360 ISO of *Rockstar Games presents Table Tennis*
into a **game pack** for **your own** Android devices, and builds the app that uses it. Nothing in
this repository contains game code or data; everything game-related is produced on your computer
from your ISO, and the game pack (`TableTennis-game.zip`) must not be shared.

> **New to this? Take [the step-by-step guide](INSTALL.md).** It has the Windows installer, every step with what you should see, and what to do when
> something goes wrong. This page is the reference for building by hand.

## 1. Prepare the build computer

### Windows (WSL2)
See [Get the PC ready](INSTALL.md#3-get-the-pc-ready). Windows drives appear under `/mnt/`: `C:\Games\TableTennis.iso` is `/mnt/c/Games/TableTennis.iso`.

### Ubuntu 24.04 (native)
Should work the same, but wasn't tried. The files just aren't copied to a Windows Downloads folder automatically. They
stay in `~/tt-android/`.

## 2. Get the repository

```bash
sudo apt update && sudo apt install -y git
git clone https://github.com/henroids/black-mesa-tennis ~/black-mesa-tennis
```

## 3. Stage 1 (once)

```bash
bash ~/black-mesa-tennis/stage1/tt_android_stage1.sh "/mnt/c/Games/TableTennis.iso"
```

What it does, in order: installs build tools (asks for your password once), downloads the
Android SDK/NDK and the pinned open-source projects, **checks your ISO** (USA/Europe retail,
Title ID `545407DF`; it stops early if the ISO isn't supported), extracts the files the
recompiler needs from it, recompiles the game code and builds the native libraries.
It takes 1–2 hours. Re-running it is safe; finished steps are skipped.

It needs about 20 GB free (on Ubuntu without Windows the script insists on 40). Everything it creates lives in `~/tt-android/`. Your ISO is only read. `JOBS=2` in front of the command makes it use less memory.

## 4. Stage 2 (each update)

```bash
cd ~/black-mesa-tennis && git pull && bash stage2/tt_android_stage2.sh
```

It applies this project's emulator changes to a fresh copy of the ReXGlue SDK sources
(so removed changes are really gone), rebuilds what changed, packages the Android app and the
game pack, and copies `TableTennis.apk` and `TableTennis-game.zip` to your Windows **Downloads**
folder. After the first time you only need it when the app asks for a new game pack: the app
updates itself. The first stage 2 run downloads
a clean copy of the SDK sources once.

## 5. Install

Follow [the guide from step 5 on](INSTALL.md#5-copy-the-files-to-your-device). Prefer the app from
[Releases](https://github.com/henroids/black-mesa-tennis/releases): your own `TableTennis.apk` works, but has your PC's signature, so Android won't
install the published updates over it.

## Going back to an earlier build

```bash
cd ~/black-mesa-tennis && bash tools/use_version.sh 61   # any build number from v56 on
bash stage2/tt_android_stage2.sh
git checkout main && git pull                            # back to the newest build later
```

### Backup: updates over your own Wi-Fi

For when GitHub can't be reached. `bash ~/black-mesa-tennis/stage2/tt_android_stage2.sh --wifi`
also puts the app in `Downloads\App updates` and opens a window there. While it is open, the app on
a device in the same Wi-Fi finds your PC, offers the update, and sends its logs there (**Send logs**) if **Settings →
Logs → Backup: logs to your PC** is on. Windows asks once for permission to open port 28654 to your
own network. Close the window on Wi-Fi that isn't yours.

## Releases (for the repository's owner)

GitHub builds the app without the game (`.github/workflows/release-app.yml`) whenever
`versionName` changes, and publishes it as release `v<build>`; the text is the message of the
commit `v<build>: ...`. It needs the secret `TT_SIGNING_KEY_B64`, once: `tools/copy_signing_key.sh`
puts it on the clipboard. Android only installs updates signed with that same key, so keep
`~/table-tennis-signing-key.keystore` safe and private.

Publishing takes about 6 to 15 minutes. If the step *Get the tools and sources* takes much longer than 2 minutes, a download hangs: cancel the run and start it again.

## Checking the repository

```bash
python3 tools/check_repo.py                    # links, unused files, builds that aren't written up; also runs on every push
python3 tools/log_summary.py <folder with log zips>   # the table of sessions in TESTS.md
```

## Troubleshooting

See [When something goes wrong](INSTALL.md#when-something-goes-wrong). A stage that fails prints `FAILED:` and leaves `~/tt-android/tt-stage1-logs.zip` or `tt-stage2-logs.zip`:
build logs only, no game files.
