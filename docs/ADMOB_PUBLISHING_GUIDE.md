# Publishing Carz later, and AdMob

Carz is released only on GitHub for now. AdMob cannot review an app that is not in a supported store, and limits
ad serving for it: expect few or no real ads until this is done. Publishing does not guarantee full serving either.

## Supported stores
Google Play, Amazon Appstore, OPPO App Market, Samsung Galaxy Store, VIVO App Store, Xiaomi GetApps.
(HONOR's store is not on the list. Check AdMob Help for the current list.)

## Steps
1. In AdMob you already have the app as unpublished. Do not create a second one.
2. Publish Carz publicly on a supported store (private or testing-only listings cannot be linked).
3. AdMob → Apps → Carz → App settings → add the store, and pick the listing with package `com.mux.carz`.
4. Submit for the **app readiness review**; follow its status on the same page. Fix what it reports and resubmit.
5. More stores: once linked, add each further store in the same App settings page. One AdMob app, one App ID.
6. Set up `app-ads.txt` on the developer website named in the store listing, if AdMob asks for it.

## Limited ad serving
New and unreviewed apps get fewer ads. An account can also be limited for invalid traffic: never tap your own ads,
register test devices, and never reward taps. See AdMob's Policy Center.

## Policy points for Carz
- Rewarded ads must be the player's choice, and say what is given before they start.
- The player can always refuse (Retry is free).
- Disclose advertising data in the privacy policy and in the store's data-safety forms.
- Answer the store's questions about target age honestly; ads for children have extra rules.

## Keeping updates working
- Keep the package name `com.mux.carz`.
- Keep the same signing key, and back it up. Stores that re-sign apps (Google Play App Signing) need you to give them
  this key if GitHub and store installs are to update each other.
- Raise the version every release. The App ID and ad unit ID stay the same between versions.
- The in-game "download update" prompt points at GitHub; some stores forbid that, so turn it off in a store build.
