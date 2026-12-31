# AdMob setup

Carz shows one kind of ad: a **rewarded ad** the player asks for.

| Where | Button | Reward |
|---|---|---|
| Main menu, Garage | Watch Ad +5 Coins | 5 coins, only on the SDK's earned-reward callback |
| After a crash | Watch an ad to continue (or Retry, free) | Carry on from the crash; no coins |

There is no daily limit. A crash is a hit above walking pace; multiplayer races do not stop for one.

## 1. Account and IDs
1. Create an account at <https://admob.google.com>.
2. Apps → Add app → Android. Choose "not listed" for now.
3. Copy the **App ID** (`ca-app-pub-…~…`, with `~`).
4. Ad units → Add → Rewarded. Copy the **ad unit ID** (`ca-app-pub-…/…`, with `/`).

The two are different things. Neither is a password (both can be read from the APK), but they stay out of the repository.

## 2. GitHub secrets
Repository → Settings → Secrets and variables → Actions:
- `ADMOB_APP_ID`
- `ADMOB_REWARDED_PRODUCTION_ID`

## 3. Debug and release
`tools/setup_android.py` picks the IDs at build time.
- **Debug**: always Google's test IDs (`ca-app-pub-3940256099942544~3347511713`, `…/5224354917`).
  Installs as **Carz Debug** (`com.mux.carz.debug`), beside the real game, with its own save.
- **Release**: your secrets. The build fails if one is missing, malformed or a Google test ID.

## 4. Europe consent message
The app asks Google's User Messaging Platform before requesting ads, and shows "Ad privacy options" in Settings where
required. The message itself is made in AdMob: Privacy & messaging → European regulations → Create message → choose
Carz → Publish. Without a published message there is nothing to show to players in the EEA, UK or Switzerland.
AdMob also asks for a privacy policy link there.

## 5. Your own phone (test ads in the release build)
1. On the phone, find the **Advertising ID**: Settings → Google → All services → Ads (the path varies by phone).
2. AdMob → Settings → Test devices → Add test device → Android → paste the ID.
3. Wait (it can take from minutes to a day), then open the release build and watch an ad.
4. Check that it is marked **Test Ad** before tapping anything in it. If it is not, close it and do not tap.
5. If you reset or delete the advertising ID, register the new one.

Nothing about your phone is in the code or the APK, so other phones are not test devices. To check, look at the list
in AdMob: only your own devices should be there. App-level test settings in AdMob apply to every install of the
versions chosen, so do not use one for a public release version.

Never tap your own live ads, and never ask others to tap them.

## 6. The ad flow
Consent → SDK start → load → player taps → show → earned reward → dismissed → next ad is loaded.
If there is no ad (offline, no fill) a message appears and the game goes on.

## 7. Build
CI does it: a push to `main` with a new version publishes a release; other builds are debug artifacts.
Locally: `tools/build_apk.sh debug carz.apk` (needs the Android SDK and access to Google's Maven repository).

Pieces: `android-plugin/CarzAds.java` (native), `game/scripts/ads.gd` (rewards), SDK `play-services-ads` 25.4.0
(newer 25.x needs a newer Kotlin than Godot 4.7.2's template has).

## Troubleshooting
| Seen | Likely cause |
|---|---|
| "Advertisement unavailable" | offline, no fill, limited ad serving, or consent not given. `adb logcat -s CarzAds Ads` |
| Release build fails at setup_android | a secret is missing or in the wrong form |
| App closes at start | wrong App ID |
