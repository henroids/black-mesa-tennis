# Installing Black Mesa Tennis, step by step

From nothing to a running game. You don't need to be a programmer: on the PC you use a small installer or copy a few
lines into a window, and wait. Plan an evening for the first time. Most of it is the PC working by itself.

**Black Mesa Tennis comes without the game.** No game code, data or files are in this repository or in the app, and there
are no links to any. You bring your own copy, and your PC makes the rest from it, for your own device.

- [How it fits together](#how-it-fits-together)
- [1. What you need](#1-what-you-need)
- [2. Check your game files](#2-check-your-game-files)
- [3. Get the PC ready](#3-get-the-pc-ready)
- [4. Make the game pack](#4-make-the-game-pack)
- [5. Copy the files to your device](#5-copy-the-files-to-your-device)
- [6. Set up the app](#6-set-up-the-app)
- [7. The first game](#7-the-first-game)
- [Updating](#updating)
- [Settings to start with](#settings-to-start-with)
- [When something goes wrong](#when-something-goes-wrong)
- [Removing it](#removing-it)

## How it fits together

| Part | What it is | Where it comes from |
|---|---|---|
| **The app**, `TableTennis-<build>.apk` | Start screen, settings, engine. No game in it | [Releases](https://github.com/henroids/black-mesa-tennis/releases) |
| **The game pack**, `TableTennis-game.zip` | The game's program, translated for Android, and its menu | **Your PC makes it** from your disc image |
| **The disc image**, `.iso` | Pictures, sounds, players, venues | Your own disc |
| **The driver**, a `.zip` (only for some devices) | Makes the graphics chip work well with this game | The makers of the Turnip drivers |

The app alone doesn't start a game. It asks for the disc image and the game pack, one after the other.

> [!WARNING]
> Never share the game pack or the disc image. The pack contains code of your copy of the game.

## 1. What you need

### The game: exactly this version

| | Needed | Doesn't work |
|---|---|---|
| **Game** | *Rockstar Games presents Table Tennis* for **Xbox 360** | The Wii version |
| **Region** | **USA or Europe**, the retail disc (Title ID `545407DF`) | Other releases |
| **Kind of file** | One `.iso` image of your own disc | A folder of extracted files, an `.xex` alone |
| **Update** | None | |

**Why so strict:** the port changes the game's program at fixed places. In another version these places are somewhere else.
Your PC checks the disc image before it builds anything and stops if it is another one. The image is only read, never changed.

### The device

| | |
|---|---|
| **Android** | 10 or newer, 64-bit ARM, with Vulkan |
| **Graphics chip** | Adreno (Snapdragon). Tested on Adreno 740 and 722. Mali and others weren't tried |
| **Free space** | About **16 GB while installing** (the disc image is 7.8 GB, and the app makes its own copy), about **8 GB** afterwards |
| **Controls** | Built-in, or a controller. There are no on-screen controls |

It has been played on three devices: see [the test results](TESTS.md).

### The PC, only for the game pack

| | |
|---|---|
| **System** | Windows 11 with Ubuntu inside it (WSL2). Windows 10 and plain Ubuntu 24.04 should do, but weren't tried |
| **Processor** | 64-bit from Intel or AMD |
| **Memory** | With less than 12 GB for Ubuntu, the build uses fewer processor cores and takes longer |
| **Free space** | About **20 GB** on drive C:. The finished build folder is 6.7 GB; Ubuntu, its tools and temporary files come on top. So does the disc image |
| **Internet** | For the build tools, several GB the first time |

### The driver

| Device | Driver used in the tests |
|---|---|
| AYN Thor, Sony Xperia 1 V, others with Adreno 740 | **Turnip Gen8 V39**, the file [Turnip_Gen8_V39.zip](https://github.com/StevenMXZ/Adreno-Tools-Drivers/releases/tag/v39). The Windows installer gets it for you. Don't unpack it |
| Retroid Pocket Duo (Adreno 722) | **None: the system's own.** The Turnip drivers tried there crashed or were much slower |

Another chip: start with the system's own driver.

## 2. Check your game files

There is nothing to do: the build checks your disc image itself, near its beginning, and stops with
`ISO check/extract failed` if it is another version. That is after the tools are installed and before the long part.

## 3. Get the PC ready

**With the Windows installer there is nothing to do here:** go on to [step 4](#4-make-the-game-pack). It installs Ubuntu for you if it is missing.

Only for the manual way, you need Ubuntu inside Windows, once:

1. Click **Start**, type `powershell`, right-click **Windows PowerShell** and choose **Run as administrator**. Say **Yes**.
2. Copy this line, paste it with a right click, and press Enter:
   ```powershell
   wsl --install -d Ubuntu-24.04
   ```
3. Restart the PC when it asks for it.
4. Open **Ubuntu 24.04** from the Start menu. The first time it asks for a new **user name** (small letters, no spaces) and
   a **password**. While you type the password nothing shows. That is normal. Remember it.

It worked when you see a window with a line that ends in `$`.

## 4. Make the game pack

There are two ways. **Take the Windows installer:** it also gets the app and puts everything for your device into one folder. The manual way is for you if you like typing commands or use Ubuntu without Windows.

### The easy way: the Windows installer

![The installer, ready to build](installer.png)

1. **Download [Install-Table-Tennis.cmd](https://github.com/henroids/black-mesa-tennis/releases/latest/download/Install-Table-Tennis.cmd)**, one small file. It is also on the [Releases](https://github.com/henroids/black-mesa-tennis/releases/latest) page.
   If your browser warns about it, choose to keep it.
2. **Double-click it.** Does Windows say that it protected your PC? Click **More info**, then **Run anyway**: that comes up for files from the internet without a
   paid signature. A small text window opens, and then the installer. Leave both open.
3. **Follow the big green button.** It always shows the next step:

   | The button says | What to do |
   |---|---|
   | **Install Ubuntu** | Only if you don't have it. Press it and say **Yes**. Restart Windows if it asks. Ubuntu then wants a new **user name** (small letters, no spaces) and a **password**; nothing shows while you type the password, and that is normal. Then open the installer again |
   | **Choose disc** | Press it and pick your disc image. Its name appears under **Game disc**. To take another one later, press that box |
   | **Build** | Press it, answer [the question about your disc image](#your-disc-image-in-the-folder), and leave the window open and the PC awake. The first time takes 1 to 2 hours or more |
   | **Open folder** | Done: *Ready for your device*. **Everything is in the folder `Table Tennis` in your Downloads** |

While it builds, the bar and the lines below it show how far it is:

| Step | What happens |
|---|---|
| 1 of 5 | Installs the build tools in Ubuntu |
| 2 of 5 | Downloads this project |
| 3 of 5 | Checks your disc and translates the game. A few downloads come first |
| 4 of 5 | Builds the game pack. The long one, with a count such as *414 of 1180* |
| 5 of 5 | Puts the folder for your device together, and downloads the app and the driver for it |

You can stop with **Stop** and go on another day: finished steps are skipped.

**What is in the folder `Table Tennis`:**

| File | What it is |
|---|---|
| `TableTennis-<build>.apk` | The app, from [Releases](https://github.com/henroids/black-mesa-tennis/releases) |
| `TableTennis-game.zip` | Your game pack |
| your disc image | If you wanted it there, see below |
| `Turnip_Gen8_V39.zip` | The driver, [only for some devices](#the-driver), from [its maker's page](https://github.com/StevenMXZ/Adreno-Tools-Drivers/releases/tag/v39) |
| `Read me first.txt` | The next steps, in short |

#### Your disc image in the folder

After you press **Build**, the installer asks what should happen with your disc image at the end:

| Choice | What it does |
|---|---|
| **Add it to the folder** | The best choice for most. Your original stays where it is. On the same drive it takes no extra space, because Windows only gives the file a second name. From another drive it is a copy, 7.8 GB |
| **Move it into the folder** | The file itself goes there. From another drive, the original is only deleted after the copy was checked. **The folder then has your only disc image: don't delete it** before you have put the image somewhere safe |
| **Leave it out** | You copy your disc image to your device yourself |

Copy the folder to your device rather than moving it. Then everything is still on the PC if the cable comes loose.

Something missing, for example without internet? Then the installer says *Almost ready*, what it is, and where to get it.

### The manual way

1. **Get the project.** In the Ubuntu window:
   ```bash
   sudo apt update && sudo apt install -y git
   git clone https://github.com/henroids/black-mesa-tennis ~/black-mesa-tennis
   ```
2. **Stage 1, once,** with the path of your own disc image, in quotation marks:
   ```bash
   bash ~/black-mesa-tennis/stage1/tt_android_stage1.sh "/mnt/c/Games/TableTennis.iso"
   ```
   Ubuntu writes Windows paths another way: `C:\` becomes `/mnt/c/`, and every `\` becomes `/`.

   | In Windows | In Ubuntu |
   |---|---|
   | `C:\Games\TableTennis.iso` | `"/mnt/c/Games/TableTennis.iso"` |
   | `D:\Xbox\Table Tennis.iso` | `"/mnt/d/Xbox/Table Tennis.iso"` |
   | `C:\Users\Sam\Downloads\TT.iso` | `"/mnt/c/Users/Sam/Downloads/TT.iso"` |

   It asks for your Ubuntu password near the beginning. Then let it work. If it stops, start the same line again: finished steps are skipped.

   | Step | What happens |
   |---|---|
   | `1/8` to `3/8` | Checks the PC, installs the build tools and Google's Android tools (about 3 GB), and accepts [their licences](https://developer.android.com/studio/terms) for you |
   | `4/8` to `6/8` | Downloads and prepares the projects this port is built from |
   | `7/8 Validating your ISO` | Has to say `ISO OK, files extracted, menu patched` |
   | `8/8 Recompiling the game code` | Translates the game |
   | `Stage 1 complete` | Done |
3. **Stage 2:**
   ```bash
   cd ~/black-mesa-tennis && git pull && bash stage2/tt_android_stage2.sh
   ```
   The first time, its step `2/5` is the long one: 30 to 90 minutes. It is done when it says `Stage 2 complete`. **`TableTennis-game.zip` is then in your Windows Downloads folder.** Without Windows
   it is in `~/tt-android/`.

It says `FAILED`? See [When something goes wrong](#when-something-goes-wrong).

## 5. Copy the files to your device

**With the Windows installer:** copy the whole folder **`Table Tennis`** from your Downloads. It has everything, except for your disc image if you left it out.

**With the manual way:** put these into a folder first.

- [ ] `TableTennis-<build>.apk`, the newest from [Releases](https://github.com/henroids/black-mesa-tennis/releases). Not the `TableTennis.apk` your PC made: only the published app can update itself
- [ ] `TableTennis-game.zip`, from your Downloads folder
- [ ] your disc image, the `.iso`

- [ ] the driver's `.zip`, only if [your device needs one](#the-driver)

**With a cable:** connect the device, pull down its notifications, tap the one about USB and choose **File transfer**. In Windows it
shows up in Explorer. Copy the folder into its `Download` folder. **With a memory card:** it has to be formatted as **exFAT**, because
FAT32 can't hold a file as big as the disc image.

## 6. Set up the app

1. **Install it.** On the device, open the `.apk` with the file manager. Android asks whether this source may install apps: allow it, go
   back, and tap **Install**.
2. **Open the app**, *Rockstar Table Tennis*, and press **Choose disc**. Pick your disc image. The app copies it and counts up: *Copying 40%*. Keep the screen
   on. It says *Disc ready: TableTennis.iso.*
3. The same button now says **Choose pack**. Pick `TableTennis-game.zip`. It says *Game pack ready*, with the build it was made with.
4. **Only if your device needs a driver:** **Settings › GPU driver › Import driver**, and pick the `.zip`. It says *imported and selected*.
5. The button now says **Play**.

Now you can delete the folder from the device: the app has its own copy. Keep your disc image on the PC.

## 7. The first game

- **The first start stutters.** The graphics programs are made the first time each screen needs them. They are kept, so later
  starts don't repeat it. A pause of about a third of a second as a match starts stays: that is the game loading.
- **What is normal:** up to 60 pictures a second. The number in the corner shows it: mint from 55, amber from 30, red below.
- **Can't aim to one side, or serve?** The stick doesn't reach its full range. Calibrate the sticks in the device's own settings.
- **Quit:** Android's **Back**, or **Select + Start**, then **Return to start screen**. The current match is lost.
- **Screenshot:** press both sticks (**L3 + R3**). It is saved in `Pictures/TableTennis`.
- **The camera:** **Select**.

## Updating

**The app** looks for a newer build when you open it. Press **Update**, read what's new, and press **Update** again. The first time, Android asks
whether Table Tennis may install apps: allow it, come back, and press it once more. Your disc, saves and settings stay. To look by hand, press the
build number next to the title.

**The game pack** hardly ever. If an update needs a new one, the app says so before it updates. Then run the installer again, or in Ubuntu:

```bash
cd ~/black-mesa-tennis && git pull && bash stage2/tt_android_stage2.sh
```

Copy the new `TableTennis-game.zip` to the device and choose it under **Settings › Game › Game pack**. *Works. A newer one can be built on
your PC* means that you may, but don't have to.

**Back to an earlier version:** install its `.apk` from [Releases](https://github.com/henroids/black-mesa-tennis/releases) over the one you
have. The first one there is 117.

## Settings to start with

| Setting | AYN Thor | Retroid Pocket Duo | Sony Xperia 1 V |
|---|---|---|---|
| Driver | Turnip Gen8 V39 | **System** | Turnip Gen8 V39 |
| Resolution | 720p | 720p | 720p |
| Anti-aliasing | FXAA | **Off** | **Off** |
| Hidden passes | Skipped (faster) | Skipped (faster) | Skipped (faster) |
| Performance log | Off | Off | Off |
| Screen, in Android's settings | 60 Hz | **60 Hz, set by hand** | 60 Hz |

[Why, and what was measured](TESTS.md#best-settings-for-each-device). What every setting does is in the
[settings guide](../README.md#settings-guide).

## When something goes wrong

### On the PC

| It says | What to do |
|---|---|
| `ISO not found` | The path is wrong. Compare it with the table in [step 4](#the-manual-way), and keep the quotation marks |
| `ISO check/extract failed` | Not the USA or Europe retail disc of the Xbox 360 game, or a damaged image. Make a new one of your disc |
| `Need at least 20 GB free` | Free some space and start again |
| **Free space** is amber, in the installer | Less than 20 GB free on drive C:. The build may stop halfway |
| `apt install failed` | No internet in Ubuntu, usually. Run `wsl --shutdown` in PowerShell and open Ubuntu again. A VPN can be the reason, too |
| `CMake 3.25+ is required` | It isn't Ubuntu 24.04. Install that version |
| `Build had errors (3 lines)` in step 3, in the installer | A mistake in the project until December 26, 2026, on PCs that had built the game before. Press **Try again**: it gets the corrected version by itself |
| `Stage 1 hasn't been run` | Do stage 1 first, up to `Stage 1 complete` |
| `Killed`, or the window closes during the long step | Not enough memory. Go on more slowly: put `JOBS=2` and a space in front of the line that starts with `bash` |
| *Almost ready*, in the installer | The build worked, but a file is missing in the folder. It says which one and where to get it |
| *The build stopped*, in the installer | It names the step, and the last lines say why. Press **Try again**; finished steps are skipped |
| *The installer could not start*, in the text window | [Report it](../README.md#reporting-problems) with a picture of that window, or take [the manual way](#the-manual-way) |
| `wsl` or `bash` does nothing in PowerShell | Type the line into the **Ubuntu** window |
| `FAILED` with something else | Start the same line once more. If it stops at the same place, [report it](../README.md#reporting-problems) with the log zip it names |

### On the device

| What you see | What to do |
|---|---|
| Android doesn't install the `.apk` | A Table Tennis app you built yourself is installed; it has another signature. Uninstall it (its saves go with it) and install again. Or the download is incomplete |
| *That file is not an Xbox 360 (XGD2) game disc image* | You picked another file, or the image is damaged |
| *Not enough space: need ...* | The app needs room for its own copy of the disc image, 7.8 GB |
| *that isn't a game pack* | It has to be `TableTennis-game.zip` |
| *this pack ... doesn't fit this version of the app* | One of the two is older. Update the app, and build the pack again |
| *No Vulkan driver (.so) found in that archive* | Not a driver package, or an unpacked and zipped again one. Take the original `.zip` |
| *Last session with ... didn't close cleanly. Using system driver.* | The app went back to the system's driver to be safe. Choose yours again under **Settings › GPU driver** |
| It crashes or freezes at the first serve, or is very slow | The driver. Compare with [the table](#the-driver) |
| The screen stays black when the main menu should come | Seen now and then on the Retroid Pocket Duo. Close the app and start again |
| The picture flickers for a moment | After turning the device, pulling down the notifications or switching apps. It doesn't affect the game |
| Something is missing or has the wrong colour | **Settings › Graphics › Hidden passes: Drawn**, and compare. If that helps, please [report it](../README.md#reporting-problems) |
| Slower than in [the tests](TESTS.md) | **Performance log** off, 720p, the screen at 60 Hz in Android's settings, the right driver, and let the device cool down |

Still stuck? [Report it](../README.md#reporting-problems) with the zip from **Settings › Logs › Export logs**. Never attach the disc image, the
game pack or other game files.

## Removing it

Uninstall the app like any other. That removes its copy of the disc image, your saves and the settings; your screenshots in
`Pictures/TableTennis` stay. On the PC, delete the folders `~/black-mesa-tennis` and `~/tt-android` in Ubuntu, or all of Ubuntu with
`wsl --unregister Ubuntu-24.04`. **That removes everything in it.**
