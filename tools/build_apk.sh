#!/usr/bin/env bash
# Builds the Android APK with Godot.
#   tools/build_apk.sh debug|release OUTPUT.apk
# Needs: GODOT (editor binary), ANDROID_HOME, JAVA_HOME, and Godot's export templates installed.
# release also needs CARZ_KEYSTORE_FILE, CARZ_KEYSTORE_PASSWORD, CARZ_KEY_ALIAS, CARZ_KEY_PASSWORD.
set -euo pipefail
cd "$(dirname "$0")/.."
kind="$1"; out="$(realpath -m "$2")"
version="$(jq -r .version metadata.json)"
IFS=. read -r major minor patch <<< "$version"
code=$((10#$major * 10000 + 10#$minor * 100 + 10#$patch))

# metadata.json is the only place the version is written by hand
sed -i "s|^config/version=.*|config/version=\"$version\"|" game/project.godot
sed -i "s|^version/code=.*|version/code=$code|; s|^version/name=.*|version/name=\"$version\"|" game/export_presets.cfg

work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
keytool -genkeypair -keystore "$work/debug.keystore" -storepass android -keypass android \
  -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug" >/dev/null 2>&1

version_dir="$("$GODOT" --version | cut -d. -f1,2)"
mkdir -p "$HOME/.config/godot"
cat > "$HOME/.config/godot/editor_settings-$version_dir.tres" <<SETTINGS
[gd_resource type="EditorSettings" format=3]

[resource]
export/android/android_sdk_path = "$ANDROID_HOME"
export/android/java_sdk_path = "$JAVA_HOME"
export/android/debug_keystore = "$work/debug.keystore"
export/android/debug_keystore_user = "androiddebugkey"
export/android/debug_keystore_pass = "android"
SETTINGS

"$GODOT" --headless --path game --import
mkdir -p "$(dirname "$out")"
# Godot signs with the throwaway key; a release is then signed again with the real one below.
GODOT_ANDROID_KEYSTORE_RELEASE_PATH="$work/debug.keystore" \
GODOT_ANDROID_KEYSTORE_RELEASE_USER=androiddebugkey \
GODOT_ANDROID_KEYSTORE_RELEASE_PASSWORD=android \
  "$GODOT" --headless --path game "--export-$kind" Android "$out"
test -s "$out"

apksigner="$(ls -d "$ANDROID_HOME"/build-tools/*/ | sort -V | tail -1)apksigner"
if [ "$kind" = release ] && [ -n "${CARZ_KEYSTORE_FILE:-}" ]; then
  "$apksigner" sign --ks "$CARZ_KEYSTORE_FILE" --ks-key-alias "$CARZ_KEY_ALIAS" \
    --ks-pass env:CARZ_KEYSTORE_PASSWORD --key-pass env:CARZ_KEY_PASSWORD "$out"
  rm -f "$out.idsig"
fi
"$apksigner" verify --print-certs "$out" | grep -i "SHA-256"
