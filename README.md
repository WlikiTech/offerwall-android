# Rewardrail Offerwall — Android SDK

Opens the Rewardrail offerwall in your app. Min Android 6.0 (API 23). About 65 KB, no extra libraries besides
Google Play Integrity.

## 1. Add it

The SDK is served from Rewardrail's own Maven repository. In `settings.gradle.kts`:

```kotlin
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven {
            url = uri("https://offer.trackopia.in/maven")
            content { includeGroup("com.rewardrail") }   // asked only for Rewardrail's artifacts
        }
    }
}
```

and in your app module's `build.gradle.kts`:

```kotlin
dependencies {
    implementation("com.rewardrail:offerwall:0.2.0")
}
```

## 2. Start it once

```kotlin
class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Rewardrail.init(
            OfferwallConfig.Builder(this, "pk_…")          // Apps & pages › your app › Keys
                .fullscreen(false)
                .loaderBackgroundColor(Color.parseColor("#101828"))
                .loaderLogo(R.drawable.logo)
                .build()
        )
    }
}
```

## 3. Open the offerwall

Your server signs the user (the app secret must never be inside the app):

```
signature = HMAC-SHA256( placementKey + "|" + userId + "|" + timestamp , appSecret )   // lowercase hex
```

A signature is good for 15 minutes, so ask your server for a fresh one when the user taps "Earn coins":

```kotlin
val link = myApi.rewardrailLink()                   // { userId, timestamp, signature } from your server
Rewardrail.setUser(UserLink(link.userId, link.timestamp, link.signature))
Rewardrail.showOfferwall(this, object : OfferwallListener {
    override fun onOfferwallShowed() {}
    override fun onOfferStarted(offerId: String) {}
    override fun onOfferwallClosed() { refreshCoinsFromServer() }
    override fun onFailed(error: RewardrailError) { Log.w("Rewardrail", error.toString()) }
})
```

### A placement's own wall, a language, your own values

Each placement can have a wall of its own (Apps & pages › your app › Wall builder). Say which one to open, and
optionally the language and up to five values of your own that come back in the reward callback as `{sub1}`…`{sub5}`:

```kotlin
Rewardrail.showOfferwall(this, OfferwallOptions.Builder()
    .placement("games")            // letters, numbers, - and _; a placement without its own wall shows your default wall
    .language("hi")                // en, hi, mr, bn, ta, te, es, pt_BR, fr, de, id, tr; else your app's setting, else the phone's
    .sub(1, "home_banner")         // sub1…sub5, up to 100 characters each
    .build(), listener)
```

`OfferwallOptions.Builder` throws `IllegalArgumentException` for a value the server would refuse, so a typo shows up
while you build the app, not on a user's phone.

## 4. Rewards

Rewards go **to your server**, by the reward callback you set in the panel (Apps & pages › your app › Callback).
Add coins there, never in the app. Refresh the user's balance in `onOfferwallClosed`.

## Advertising ID (optional)

The SDK never adds the `AD_ID` permission. To send the Advertising ID (better fraud checks, higher payouts on some
offers): add `com.google.android.gms:play-services-ads-identifier` to your app, and after the user agrees on your
consent screen call `.advertisingIdConsent(true)` (or `Rewardrail.setAdvertisingIdConsent(true)` later).

## What the SDK sends

Model, manufacturer, Android version, language, time zone, screen size, and yes/no checks (emulator, rooted,
debuggable, USB debugging, developer options, VPN on, cloned app, auto-clicker accessibility service), SIM and network
country, the store that installed your app, and a Play Integrity verdict.
**Never:** IMEI, serial number, MAC address, phone number, Android ID, accounts, location, or the list of installed
apps. Rewardrail's server keeps only a hash of the Advertising ID. Checks never block a user: they only mark clicks
for review.

For your Play Store Data safety form: "Device or other IDs" (only if you turned on the Advertising ID), "App
activity › App interactions", "App info and performance › Diagnostics"; collected for fraud prevention, not shared,
encrypted in transit.

## Working on the SDK

```
cd sdk/android
./gradlew :offerwall:testDebugUnitTest      # unit tests
./gradlew :offerwall:assembleRelease        # the .aar
./gradlew :offerwall:publishReleasePublicationToLocalRepository   # Maven files in offerwall/build/repo
./gradlew :sample:installDebug              # the sample app on a phone or emulator
```

The sample reads `rewardrail.sample.endpoint`, `.placementKey` and `.secret` from `local.properties` (never
committed) and signs in the app **only because it is a demo**. For a local server set `TRACKING_LOCAL_COUNTRY=IN` in
the Laravel `.env` (local only), otherwise India-only offers are hidden: there is no CDN country header on a laptop.

Before a release: set `rewardrail.endpoint` (production https) and `rewardrail.integrityCloudProject` in
`gradle.properties`, and bump `rewardrail.sdkVersion`. To publish: tag the release, run
`publishReleasePublicationToLocalRepository` from a clean checkout of the tag, and copy `offerwall/build/repo/com` into
the Rewardrail server's `public/maven/` (served at `https://offer.trackopia.in/maven`). Never replace a published
version's files: publish a new version instead.
