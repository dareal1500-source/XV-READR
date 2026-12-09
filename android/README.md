# XV Cinematiq (Android)

Powered by the XV DYNO Master Engine. Owner: XV Industries LLC. Boots in **Private Stealth Mode**.

## Build
```
export ANDROID_HOME=/path/to/android-sdk   # platform 35, build-tools 35
./gradlew assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest    # rules, network and screenshot tests
```

## Layout
- `domain/` business rules (tiers, splits, pricing, registration, campaigns, studio, memory heartbeat, key vault, portal)
- `data/` Room database, DataStore settings
- `net/` webhook sender (stages everything while private)
- `ui/` Compose screens: Engine, Gameplan & Merch, Forge, Checkout, Treasury
- `assets/xv_portal_annex.html` external web portal annex

## Connect to the live pipeline
In the app: Forge → paste your Make.com webhook URL → Save. Nothing is sent until you tap GO PUBLIC.
