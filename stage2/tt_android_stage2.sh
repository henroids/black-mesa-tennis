#!/usr/bin/env bash
# Rockstar Table Tennis -> Android: Stage 2, build the app and the game pack.
# Run in the same WSL2 Ubuntu after Stage 1 succeeded:
#
#   bash ~/black-mesa-tennis/stage2/tt_android_stage2.sh
#
# Output, also copied to your Windows Downloads folder:
#   TableTennis.apk        the app, without anything of the game; it updates itself from GitHub
#   TableTennis-game.zip   the game pack, made from your own disc: for your own devices only
#
# --wifi also offers the app to your devices over your own Wi-Fi: the backup without GitHub.
# --app-only builds just the app (GitHub does: .github/workflows/release-app.yml).
set -uo pipefail

WORK="${TT_WORK:-$HOME/tt-android}"
KIT2="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
APP_ONLY=""; [ "${1:-}" = --app-only ] && APP_ONLY=1
WIFI=""; [ "${1:-}" = --wifi ] && WIFI=1
LOGS="$WORK/logs2"
# One job less than the PC has cores, and at most 4 with less than 12 GB of memory.
CORES=$(nproc); MEM_GB=$(free -g | awk '/Mem:/{print $2}')
[ "$MEM_GB" -ge 12 ] || CORES=$(( CORES > 5 ? 5 : CORES ))
JOBS="${JOBS:-$(( CORES > 2 ? CORES - 1 : 1 ))}"
NDK_VER=30.0.16248370
export ANDROID_HOME="$WORK/android-sdk"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
export ANDROID_NDK_HOME="$ANDROID_HOME/ndk/$NDK_VER"
export REXSDK_DIR="$WORK/rexglue-sdk"
P="$WORK/project"
OUT="$WORK/out/android-arm64-release"
APP="$WORK/app"

MCLA="$KIT2/../third_party/mcla"
VERSION=$(sed -n "s/.*versionName '\([^']*\)'.*/\1/p" "$KIT2/app/build.gradle")

mkdir -p "$LOGS"
exec > >(tee -a "$LOGS/00-console.log") 2>&1
echo "Building Rockstar Table Tennis version $VERSION"
step() { echo; echo "=== [$(date +%H:%M:%S)] $* ==="; }
package_logs() {
  rm -f "$WORK/tt-stage2-logs.zip"
  (cd "$WORK" && zip -qr tt-stage2-logs.zip logs2) 2>/dev/null
}
fail() {
  echo; echo "!!! FAILED: $*"
  echo "No new app was made. Any TableTennis.apk in Downloads is from an earlier build."
  package_logs
  echo "Send Claude: $WORK/tt-stage2-logs.zip"
  exit 1
}

# ---------------------------------------------------------------- 1
step "1/5 Checking Stage 1 results"
if [ -z "$APP_ONLY" ]; then
  [ -f "$P/generated/default/sources.cmake" ] || fail "Stage 1 hasn't been run (no generated game code). Run Stage 1 first."
  [ -f "$WORK/dist/assets/resource/flash/flash.rpf" ] || fail "Patched flash.rpf missing; re-run Stage 1."
fi
[ -f "$ANDROID_NDK_HOME/build/cmake/android.toolchain.cmake" ] || fail "Android NDK missing; re-run Stage 1."
echo "  Stage 1 output found"

# ---------------------------------------------------------------- 2
step "2/5 Building the native code (the first time is the long one: 30-90 min)"
cp "$KIT2/native/android_gpu_driver.cpp" "$P/src/android_gpu_driver.cpp"
cp "$KIT2/native/main.cpp" "$P/src/main.cpp"                   # sleep-based frame limiter on Android
cp "$KIT2/native/tabletennis_app.h" "$P/src/tabletennis_app.h" # no second limiter on the UI thread
cp "$KIT2/native/CMakeLists.txt" "$P/CMakeLists.txt"           # -Bsymbolic-functions for libmain
cp "$KIT2/native/tt_profiler.cpp" "$P/src/tt_profiler.cpp"     # built-in sampling profiler
if [ -z "$APP_ONLY" ]; then
python3 "$KIT2/native/patch_game_msaa.py" "$P/generated/default" > "$LOGS/02-game-edits.log" 2>&1 \
  || fail "game MSAA edit did not apply (logs2/02-game-edits.log)"
python3 "$KIT2/native/patch_game_gpu_wait.py" "$P/generated/default" >> "$LOGS/02-game-edits.log" 2>&1 \
  || fail "game GPU-wait edit failed (logs2/02-game-edits.log)"
sed 's/^/  /' "$LOGS/02-game-edits.log"
fi
# SDK changes are applied to FRESH sources every build: a clean copy of the SDK (with only
# Stage 1's Android patches) is staged, today's patch_sdk_vulkan_fixes.py is applied to it,
# and only files whose content differs are copied into the SDK we build. Removing a change
# from the script really removes it, and unchanged files keep their timestamps so the
# rebuild stays incremental.
BASE="$WORK/rexglue-sdk-base"
STAGED="$WORK/rexglue-sdk-staged"
if [ ! -f "$BASE/.tt-base-ready" ]; then
  echo "  making a clean copy of the SDK sources (first time only, 1-2 min)"
  rm -rf "$BASE"
  git clone -q --branch v0.10.0 --depth 1 https://github.com/rexglue/rexglue-sdk "$BASE" \
    > "$LOGS/02-sdk-base.log" 2>&1 || fail "could not download clean SDK sources (logs2/02-sdk-base.log)"
  ( cd "$BASE" && git apply --include='src/*' --include='include/*' \
      "$MCLA/patches/rexglue-v0.10.0-android-arm64.patch" ) >> "$LOGS/02-sdk-base.log" 2>&1 \
    || fail "Android SDK patch did not apply to the clean copy (logs2/02-sdk-base.log)"
  python3 "$MCLA/scripts/patch_android_rexglue.py" --sdk "$BASE" >> "$LOGS/02-sdk-base.log" 2>&1 \
    || fail "patch_android_rexglue.py failed on the clean copy (logs2/02-sdk-base.log)"
  sed -i 's/WindowedApp::GetCreator("mcla")/WindowedApp::GetCreator("tabletennis")/' "$BASE/src/ui/windowed_app_main_sdl.cpp"
  sed -i 's#"mcla.log"#"tabletennis.log"#g; s#"mcla-guest-memory"#"tt-guest-memory"#g' \
    "$BASE/src/ui/rex_app.cpp" "$BASE/src/core/memory_posix.cpp"
  touch "$BASE/.tt-base-ready"
fi
rm -rf "$STAGED" && mkdir -p "$STAGED" && cp -a "$BASE/src" "$BASE/include" "$STAGED/"
python3 "$KIT2/native/patch_sdk_vulkan_fixes.py" "$STAGED" > "$LOGS/02-sdk-fixes.log" 2>&1 \
  || fail "SDK changes did not apply (logs2/02-sdk-fixes.log)"
sed 's/^/  /' "$LOGS/02-sdk-fixes.log"
rsync -rc "$STAGED/src/" "$REXSDK_DIR/src/" && rsync -rc "$STAGED/include/" "$REXSDK_DIR/include/" \
  || fail "could not update the SDK sources"
# What ties the app to a game pack. abi: the SDK's headers, which both are compiled against; the
# app refuses a pack with another one (rex/graphics is left out, the game's code never sees it).
# source: what the pack is made from; if it differs, a newer pack could be built. Raise the
# first number for a change that breaks old packs without touching a header.
# The stage 1 script counts with its sum from v124, because its later changes didn't alter the
# pack. Put its current sum here after a change that does.
STAGE1_SUM="544ee4d1dd4865996b07d5a19ee5bb7ae734f533f09291c86cc13489e5f51617  stage1/tt_android_stage1.sh"
sums() { find "$1" -type f ! -name patch_sdk_vulkan_fixes.py ! -name android_gpu_driver.cpp -print0 \
  | LC_ALL=C sort -z | xargs -0 sha256sum; }
ids() { LC_ALL=C sort -z | xargs -0 sha256sum | sha256sum | cut -c1-16; }
PACK_ABI=$({ echo "1 $(basename "$ANDROID_NDK_HOME")"
  cd "$STAGED" && find include -path include/rex/graphics -prune -o -type f -print0 | ids; } | sha256sum | cut -c1-16)
PACK_SOURCE=$({ echo "$PACK_ABI"
  cd "$KIT2/.." && { sums stage1/overlay; echo "$STAGE1_SUM"; sums stage2/native; } | sha256sum | cut -c1-16; } | sha256sum | cut -c1-16)
( cd "$P" && cmake --preset android-arm64-release -DTT_APP_ONLY="${APP_ONLY:-0}" ) > "$LOGS/02-configure.log" 2>&1 \
  || fail "CMake configure failed (logs2/02-configure.log)"
( cd "$P" && cmake --build --preset android-arm64-release --parallel "$JOBS" ${APP_ONLY:+--target tt_app} ) > "$LOGS/02-build.log" 2>&1 \
  || { grep -nE "error:|undefined|FAILED:" "$LOGS/02-build.log" | head -200 > "$LOGS/02-build-errors.txt"
       grep -E "error:|undefined" "$LOGS/02-build-errors.txt" | head -4 | cut -c1-200; fail "native build failed (logs2/02-build-errors.txt)"; }
echo "  native libraries up to date"

# ---------------------------------------------------------------- 3
step "3/5 Assembling the Android app project"
rm -rf "$APP"; mkdir -p "$APP/app/src/main/java/org" "$APP/app/jniLibs/arm64-v8a" "$APP/app/assets"
M="$MCLA/android"
cp -r "$M/gradle" "$M/gradlew" "$M/build.gradle" "$APP/"
chmod +x "$APP/gradlew"
printf 'org.gradle.jvmargs=-Xmx2048m\nandroid.useAndroidX=false\n' > "$APP/gradle.properties"
echo "sdk.dir=$ANDROID_HOME" > "$APP/local.properties"
cp "$KIT2/app/settings.gradle" "$APP/settings.gradle"
cp "$KIT2/app/build.gradle" "$APP/app/build.gradle"
cp "$KIT2/app/AndroidManifest.xml" "$APP/app/src/main/AndroidManifest.xml"
cp -r "$M/app/src/main/java/org/libsdl" "$APP/app/src/main/java/org/"
cp -r "$KIT2/app/java/org/tabletennis" "$APP/app/src/main/java/org/"
mkdir -p "$APP/app/src/main/res"
cp -r "$M/app/src/main/res/values" "$APP/app/src/main/res/"
cp -r "$KIT2/app/res/." "$APP/app/src/main/res/"

# native libraries
J="$APP/app/jniLibs/arm64-v8a"
SDKOUT="$REXSDK_DIR/out/android-arm64"
cp "$SDKOUT/librexruntime.so" "$SDKOUT/librexgpu-xenos.so" "$J/" || fail "native libraries missing"
for h in main_hook hook_impl file_redirect_hook gsl_alloc_hook; do
  cp "$OUT/third_party/libadrenotools/src/hook/lib$h.so" "$J/" || fail "adrenotools hook lib$h.so missing"
done
LIBCXX=$(find "$ANDROID_NDK_HOME/toolchains/llvm/prebuilt" -path '*aarch64-linux-android/libc++_shared.so' | head -1)
[ -n "$LIBCXX" ] || fail "libc++_shared.so not found in the NDK"
cp "$LIBCXX" "$J/"
cp -r "$KIT2/app/assets/." "$APP/app/assets/"   # fonts (SIL OFL)
# symbol lists for the runtime libraries (SDK code only), so profiler offsets can be named
mkdir -p "$APP/app/assets/syms"
NM=$(find "$ANDROID_NDK_HOME/toolchains/llvm/prebuilt" -name llvm-nm | head -1)
for lib in librexgpu-xenos.so librexruntime.so; do
  "$NM" -C --defined-only "$SDKOUT/$lib" 2>/dev/null | grep -iE " [tTwW] " > "$APP/app/assets/syms/${lib%.so}.syms.txt" || true
done

# every library a packaged .so needs must be packaged too, or be a system library
READELF=$(find "$ANDROID_NDK_HOME/toolchains/llvm/prebuilt" -name llvm-readelf | head -1)
SYSTEM_LIBS="libc.so libm.so libdl.so liblog.so libandroid.so libvulkan.so libEGL.so libGLESv2.so libGLESv1_CM.so libOpenSLES.so libaaudio.so libmediandk.so libnativewindow.so libz.so libjnigraphics.so libsync.so libGLESv3.so libbinder_ndk.so libicu.so libOpenMAXAL.so libcamera2ndk.so"
missing=""
for so in "$J"/*.so; do
  for need in $("$READELF" -d "$so" | sed -n 's/.*(NEEDED).*\[\(.*\)\]/\1/p'); do
    [ -f "$J/$need" ] && continue
    case " $SYSTEM_LIBS " in *" $need "*) continue;; esac
    missing="$missing $(basename "$so")->$need"
  done
done
ls -la "$J" > "$LOGS/03-jnilibs.txt"
[ -z "$missing" ] || echo "  WARNING: libraries not packaged (may be system libs):$missing"
echo "  app project ready ($(ls "$J" | wc -l) native libraries)"

# ---------------------------------------------------------------- 4
step "4/5 Building the app with Gradle (first time downloads Gradle, ~5-10 min)"
export TT_PACK_ABI="$PACK_ABI" TT_PACK_SOURCE="$PACK_SOURCE"
( cd "$APP" && ./gradlew --no-daemon :app:assembleDebug ) > "$LOGS/04-gradle.log" 2>&1 \
  || { grep -nE "error:|FAILURE|What went wrong" -A4 "$LOGS/04-gradle.log" | head -120 > "$LOGS/04-gradle-errors.txt"; fail "Gradle build failed (logs2/04-gradle-errors.txt)"; }
APK="$APP/app/build/outputs/apk/debug/app-debug.apk"
[ -f "$APK" ] || fail "APK not produced"
cp "$APK" "$WORK/TableTennis.apk"
# The app is published, so nothing of the game may be in it.
if unzip -l "$WORK/TableTennis.apk" | grep -E 'libmain\.so|flash\.rpf|\.xex|\.iso'; then
  rm -f "$WORK/TableTennis.apk"; fail "game files in the APK; it was deleted"
fi
echo "  built $(du -h "$WORK/TableTennis.apk" | cut -f1) app (without the game)"
if [ -n "$APP_ONLY" ]; then echo; echo "App complete: version $VERSION, pack abi $PACK_ABI"; exit 0; fi

# The game pack: the game's code and the offline menu, both made from your own disc. Only for
# your own devices.
PACK="$WORK/pack"; rm -rf "$PACK" "$WORK/TableTennis-game.zip"; mkdir -p "$PACK"
"$(dirname "$NM")/llvm-strip" --strip-debug -o "$PACK/libmain.so" "$OUT/libmain.so" || fail "could not prepare libmain.so"
cp "$WORK/dist/assets/resource/flash/flash.rpf" "$PACK/"
printf 'build=%s\nabi=%s\nsource=%s\n' "$VERSION" "$PACK_ABI" "$PACK_SOURCE" > "$PACK/pack.txt"
( cd "$PACK" && zip -q -X "$WORK/TableTennis-game.zip" pack.txt libmain.so flash.rpf ) || fail "could not make the game pack"
echo "  made the game pack ($(du -h "$WORK/TableTennis-game.zip" | cut -f1))"

# ---------------------------------------------------------------- 5
# Puts the app (never the game pack) where tools/home-share.ps1 offers it to the owner's devices
# over the Wi-Fi at home, and opens that window. $1: the Windows Downloads folder.
share_app() {
  local share="$1/App updates" repo="$KIT2/.."
  local folder="$share/black-mesa-tennis"
  mkdir -p "$folder" && cp "$repo/tools/home-share.ps1" "$share/" || return 1
  printf '@echo off\r\ntitle App updates\r\npowershell -NoProfile -ExecutionPolicy Bypass -File "%%~dp0home-share.ps1"\r\npause\r\n' \
    > "$share/App updates.cmd"
  cp "$WORK/TableTennis.apk" "$folder/app.apk.new" && mv -f "$folder/app.apk.new" "$folder/app.apk" || return 1
  # "What's new": the message of the commit "v<build>: ...". Short, to fit one packet.
  git -C "$repo" log -1 --format='%s%n%n%b' --grep="^v$VERSION:" | python3 -c 'import hashlib, json, re, sys
app = open(sys.argv[1], "rb").read()
notes = re.sub(r"^v\d+: *", "", sys.stdin.read())
notes = re.sub(r"(?m)^(Co-Authored-By|Claude-Session):.*$", "", notes).strip()[:700]
print(json.dumps({"build": int(sys.argv[2]), "abi": sys.argv[3], "size": len(app),
    "sha256": hashlib.sha256(app).hexdigest(), "notes": notes}))' \
    "$folder/app.apk" "$VERSION" "$PACK_ABI" > "$WORK/update.json" && cp "$WORK/update.json" "$folder/" || return 1
  # Explorer opens it like a double click. It reports failure even when it worked.
  (cd "$share" && explorer.exe "$(wslpath -w "$share/App updates.cmd")") || true
}

step "5/5 Copying the app and the game pack to Windows"
WINPROFILE=$(cmd.exe /c "echo %USERPROFILE%" 2>/dev/null | tr -d '\r')
DEST=""
if [ -n "$WINPROFILE" ] && command -v wslpath >/dev/null; then
  DEST="$(wslpath "$WINPROFILE")/Downloads"
fi
package_logs
if [ -n "$DEST" ] && [ -d "$DEST" ] && cp "$WORK/TableTennis.apk" "$WORK/TableTennis-game.zip" "$DEST/"; then
  echo "  copied to your Windows Downloads folder: TableTennis.apk and TableTennis-game.zip"
  if [ -z "$WIFI" ]; then :
  elif share_app "$DEST"; then echo "  your devices can get the update while the App updates window is open"
  else echo "  WARNING: could not set up Downloads/App updates; install TableTennis.apk by hand"; fi
else
  echo "  could not find your Downloads folder automatically; run:"
  echo "  cp ~/tt-android/TableTennis.apk ~/tt-android/TableTennis-game.zip /mnt/c/Users/YOURNAME/Downloads/"
fi
echo
echo "Stage 2 complete: version $VERSION. Install TableTennis.apk, then choose TableTennis-game.zip in it."
echo "The game pack is made from your own disc: don't share it."
echo "(Logs, if needed: $WORK/tt-stage2-logs.zip)"
