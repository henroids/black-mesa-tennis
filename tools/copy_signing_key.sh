#!/usr/bin/env bash
# Once: puts the key your apps are signed with on the Windows clipboard, for GitHub (Settings >
# Secrets and variables > Actions, as the secret TT_SIGNING_KEY_B64). It is the key your PC has
# signed every build with, so updates install over the app you have. Keep the file, never share it.
set -euo pipefail
KEY="$HOME/.android/debug.keystore"
[ -f "$KEY" ] || { echo "No key yet: build the app once with stage 2, then run this again."; exit 1; }
[ -f "$HOME/table-tennis-signing-key.keystore" ] || { cp "$KEY" "$HOME/table-tennis-signing-key.keystore"; chmod 600 "$HOME/table-tennis-signing-key.keystore"; }
if command -v clip.exe > /dev/null; then
  base64 -w0 "$KEY" | clip.exe
  echo "The key is on the Windows clipboard. Paste it into GitHub as the secret TT_SIGNING_KEY_B64."
else
  echo "Copy what this prints into the GitHub secret TT_SIGNING_KEY_B64:  base64 -w0 $KEY"
fi
