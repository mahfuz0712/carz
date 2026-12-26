# Building Carz

The version is the `version` field in [`metadata.json`](metadata.json).

## Stack
Kotlin only. Canvas rendering, Jetpack Compose menus, Gradle Kotlin DSL with a version catalog. minSdk 26, compileSdk/targetSdk 36.

## Structure
```
metadata.json          name and version (single source of truth)
buildSrc/              metadata parser used by Gradle, with tests
app/src/main/java/com/mux/carz/
  core/                fixed-step clock, touch layout
  game/                cars, levels, progress, physics, collision, AI, race, scoring (no Android imports)
  rendering/           road, car, HUD painters and the game view
  audio/               synthesiser and mixer thread
  data/                settings, progress and records
  ui/                  theme, HUD components, screens
app/src/test/          unit tests
```
There is no `assets/` folder: cars, roads and sounds are all generated in code.

## Setup and local build
Needs JDK 17 and Android SDK 36. Open the folder in Android Studio, or:
```
./gradlew -p buildSrc test
./gradlew testDebugUnitTest assembleDebug
./gradlew assembleRelease
```

## GitHub Actions
Actions → **Android Build** → **Run workflow**, then pick `debug`, `release` or `both`. Pushes and pull requests build debug.

### Automatic release
Raise `version` in `metadata.json` and push to `main`. If no tag with that version exists, the workflow builds a signed release, creates the tag (without a `v`) and publishes a GitHub Release with `carz-arm64-v8a-<version>.apk` attached. The APK has no native code, so it also installs on other processor types. Other pushes only build debug. A missing signing secret fails the run; unsigned APKs are never published.

| Variant | Artifact / APK name (`<v>` = metadata version) |
|---|---|
| debug | `carz-<v>-debug.apk` |
| signed release | `carz-<v>-release.apk` |
| unsigned release (`allow_unsigned`) | `carz-<v>-release-unsigned.apk` |

Each CI run creates its own debug key, so uninstall the old debug build before installing a new one. A release signed with your keystore updates in place.

## Version management
Edit only `version` in `metadata.json` (`MAJOR.MINOR.PATCH`, minor and patch 0-99). `versionName`, `versionCode` (`MAJOR*10000 + MINOR*100 + PATCH`), APK names, artifact names and the in-app version follow.

## Release signing
Create a keystore once and keep it out of git:
```
keytool -genkeypair -v -keystore release.jks -alias carz -keyalg RSA -keysize 4096 -validity 10000
base64 -w0 release.jks
```
Add repository secrets `CARZ_KEYSTORE_BASE64`, `CARZ_KEYSTORE_PASSWORD`, `CARZ_KEY_ALIAS`, `CARZ_KEY_PASSWORD`.
For a local signed build set `CARZ_KEYSTORE_FILE`, `CARZ_KEYSTORE_PASSWORD`, `CARZ_KEY_ALIAS`, `CARZ_KEY_PASSWORD`.

## Credits
Open-source racing games were studied for ideas; no code or assets were copied from them.
