# Building Carz

## Play on a PC
Open the `game` folder in Godot 4.7.2 and press play (arrows/WASD, Shift for nitro, C camera, H horn).

## Android APK
Needs Godot 4.7.2 with its export templates, the Android SDK (build-tools), JDK 17 and apktool
(`APKTOOL=/path/to/apktool.jar`, used to put the launcher icons from `android-res/` into the APK):

    GODOT=/path/to/godot ANDROID_HOME=... JAVA_HOME=... APKTOOL=... tools/build_apk.sh debug carz.apk

A release is signed with your own key, given only through the environment:
`CARZ_KEYSTORE_FILE`, `CARZ_KEYSTORE_PASSWORD`, `CARZ_KEY_ALIAS`, `CARZ_KEY_PASSWORD`.
Never commit a keystore or its passwords.

## GitHub Actions
Pushing to `main` with a new `version` in `metadata.json` builds a signed APK and publishes it as a release,
using the repository secrets `CARZ_KEYSTORE_BASE64`, `CARZ_KEYSTORE_PASSWORD`, `CARZ_KEY_ALIAS` and
`CARZ_KEY_PASSWORD`. The build fails if they are missing. Other pushes build a debug APK.

## Ads
The Android build goes through Gradle with AdMob rewarded ads. See `docs/ADMOB_SETUP.md`.

## Generated assets
`python3 tools/gen_textures.py game/assets/tex` and `python3 tools/gen_audio.py game/assets/audio`
(numpy, Pillow, ffmpeg).
