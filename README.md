# UM AquaMate

Native Android application written in Java, with XML layouts and Android Navigation.

## Run in Android Studio

1. Open this `um_aquamate` directory in Android Studio (the directory containing `settings.gradle.kts`).
2. Allow Gradle sync to finish. The project requests Java 25 for its Gradle daemon and can provision it automatically. Choose a full JDK in Android Studio's Gradle settings; Android builds need the JDK's `jlink` tool.
3. If prompted, install Android SDK Platform 37 in SDK Manager.
4. Select the `app` run configuration and an emulator or connected Android device running Android 7.0 / API 24 or newer.
5. Click **Run**.

The Gradle wrapper is included; a separate Gradle installation is not needed. Android Studio normally creates `local.properties` with the local Android SDK path. That file is machine-specific and ignored by Git.

## Campus map: no API key or billing account

The Campus Map screen displays OpenStreetMap's official interactive embed in an Android WebView. It opens the UM campus area and marks the Chancellery at `3.120694, 101.657833`, using coordinates from [UM's contact page](https://tec.um.edu.my/contact-us).

- Pan and zoom inside the map. **Show UM campus** reloads the original campus bounds.
- OpenStreetMap's embedded attribution stays visible; its attribution and larger-map links open in a browser.
- An internet connection and a working Android System WebView are needed. Google Play services, a Google Maps API key, and Google Cloud billing are not required.
- If the map page cannot load, the app shows **Try again** and **Open in OpenStreetMap** actions. Map tiles also depend on connectivity to OpenStreetMap's tile service.
- Returning from another screen or recreating the activity opens the campus bounds again.

There is no Google Maps SDK dependency or API-key configuration. A previously added `MAPS_API_KEY` in your ignored `local.properties` is no longer used and can be removed.

This student demo uses [OpenStreetMap's official embed](https://wiki.openstreetmap.org/wiki/Export#Embeddable_HTML). WebView keeps normal HTTP caching enabled and identifies the app in its User-Agent. There is no offline tile download or prefetch feature. OpenStreetMap's public servers have limited capacity and best-effort availability; follow the [tile usage policy](https://operations.osmfoundation.org/policies/tiles/) and arrange appropriate tile hosting before a high-traffic deployment.

## Build from PowerShell

From this directory:

```powershell
.\gradlew.bat :app:assembleDebug --max-workers=2 --console=plain
.\gradlew.bat :app:testDebugUnitTest --max-workers=2 --console=plain
```

With an emulator or device connected, run the UI smoke tests:

```powershell
.\gradlew.bat :app:connectedDebugAndroidTest --max-workers=2 --console=plain
```

These check navigation to and from sample dispenser details, recenter actions, activity recreation, and the error/retry flow. Live map rendering is also checked manually with an internet connection; the smoke tests do not depend on tile-server availability.

The debug APK is generated at `app\build\outputs\apk\debug\app-debug.apk`.

With an emulator running or a device connected:

```powershell
.\gradlew.bat :app:installDebug --max-workers=2 --console=plain
```

Then open **UM AquaMate** from the device's app launcher. The application ID is `com.example.um_aquamate`.

## Current functionality

The repository contains the Map, Dispenser List, Report Issue, Profile, and Dispenser Detail screens. The FSKTM dispenser detail is sample data, not a verified dispenser location. Search, water-temperature filters, and a live dispenser/report backend are not yet connected.
