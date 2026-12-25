# Building black-mesa-tennis

This guide turns **your own** retail Xbox 360 ISO of *Rockstar Games presents Table Tennis*
into a **game pack** for **your own** Android devices, and builds the app that uses it. Nothing in
this repository contains game code or data; everything game-related is produced on your computer
from your ISO, and the game pack (`TableTennis-game.zip`) must not be shared.

> **On Windows, the easiest route is `Install-Table-Tennis.cmd`** in the repository root: it does
> everything below for you (see the README). This page is the manual route and the reference.

## 1. Prepare the build computer

### Windows 10/11 (WSL2)
1. Open **PowerShell as Administrator** and run `wsl --install -d Ubuntu-24.04`.
2. Reboot. Ubuntu opens and asks for a user name and password (you'll need the password once
   during stage 1).
3. Run every command below in the **Ubuntu** window, not in PowerShell. (In PowerShell, type
   `wsl` first to switch to Ubuntu.)

Windows drives appear under `/mnt/`: `C:\Games\TableTennis.iso` becomes
`/mnt/c/Games/TableTennis.iso`.

### Ubuntu 24.04 (native)
Works the same; the files just aren't copied to a Windows Downloads folder automatically. They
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

Everything it creates lives in `~/tt-android/`. Your ISO is only read.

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

Copy both files to the device and install the APK, then follow
[Installing and first launch](../README.md#installing-and-first-launch).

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

## Troubleshooting

| Problem | What to do |
|---|---|
| `wsl` / `bash` commands do nothing in PowerShell | Open the **Ubuntu** app (or type `wsl` first). |
| Stage 1 stops at the ISO check | The ISO isn't the supported USA/Europe retail release, or the file is damaged. Make a fresh image of your disc. |
| `ISO not found` | Check the path: forward slashes, `/mnt/c/...`, and keep the quotes if it has spaces. |
| A stage fails | It prints `FAILED:` and the log file. Open an issue and attach `~/tt-android/tt-stage1-logs.zip` or `tt-stage2-logs.zip` (logs only, no game files). |
| The game starts with the system driver after a crash | The launcher falls back to the system driver if the last session with a custom driver didn't close cleanly. Select your driver again. |
| The game crashes or freezes at the first serve, or runs very slowly | Check **Settings → GPU driver** on the start screen. On Snapdragon 8 Gen 2 devices use a Turnip Gen8 build (V38/V39); on other chips (e.g. the Retroid Pocket Duo) use **System**. |
| You can't adjust your serve to one side, or aiming is weak one way | The stick isn't reaching its full range. Calibrate the sticks in the device's own settings (e.g. Handheld Settings on Retroid devices) |
| Something looks wrong in game | Start screen → **Settings → Graphics → Hidden passes: Drawn** and compare; then report it with a screenshot (L3 + R3) and the exported logs. |
