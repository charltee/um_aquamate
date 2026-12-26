# UM AquaMate

Native Android application written in Java, with XML layouts and Android Navigation.

## Run in Android Studio

1. Open this `um_aquamate` directory in Android Studio (the directory containing `settings.gradle.kts`).
2. Allow Gradle sync to finish. The project requests Java 25 for its Gradle daemon and can provision it automatically. In Android Studio's Gradle settings, choose a full JDK rather than a JRE; Android builds need the JDK's `jlink` tool.
3. If prompted, install Android SDK Platform 37 in SDK Manager.
4. Select the `app` run configuration and an emulator or connected Android device running Android 7.0 / API 24 or newer.
5. Click **Run**.

The Gradle wrapper is included; a separate Gradle installation is not needed. Android Studio normally creates `local.properties` with the local Android SDK path. That file is machine-specific and ignored by Git.

## Configure Google Maps

The Campus Map screen uses Google's Maps SDK for Android, centered on UM's Chancellery at `3.120694, 101.657833`, with pan/zoom controls, a campus marker, and a **Show UM campus** button. The coordinates come from [UM's Chancellery contact page](https://tec.um.edu.my/contact-us).

1. Create or select a project in [Google Cloud Console](https://console.cloud.google.com/).
2. Enable billing for the project and enable **Maps SDK for Android**. Follow [Google's setup instructions](https://developers.google.com/maps/documentation/android-sdk/get-api-key) and review its linked billing information.
3. Create an API key. Under **API restrictions**, allow **Maps SDK for Android**. Under **Application restrictions**, select **Android apps** and add:
   - Package name: `com.example.um_aquamate`
   - SHA-1: the SHA-1 fingerprint of your app's signing certificate. For the local debug certificate, run `.\gradlew.bat :app:signingReport --console=plain` and use the debug variant's SHA-1. Each teammate may have a different debug certificate; add each required package/SHA-1 pair. Release builds need their release signing certificate registered too.
4. Append the following to the root `local.properties` file, preserving the existing `sdk.dir` setting:

   ```properties
   MAPS_API_KEY=YOUR_API_KEY
   ```

   Replace `YOUR_API_KEY` with your actual key. Do not put it in the manifest or commit it to Git. `local.properties` is already ignored. CI can instead set the `MAPS_API_KEY` environment variable, which takes precedence over the local file.
5. Sync Gradle, rebuild, and run on a device or emulator with Google Play services and an internet connection. Key changes require rebuilding the app; restarting the installed app alone does not update its key.

Without a configured key, the app shows an explanation and an **Open in Google Maps** link instead of initializing the SDK. Other screens remain available. If a configured map shows no tiles, check billing, SDK enablement, package/SHA-1 restrictions, connectivity, and Logcat for Google Maps authorization errors. Newly configured keys may take a few minutes to work.

The key is embedded in the installed APK as required by the Android SDK; keeping it out of Git does not make it unextractable. Restrict it to the intended Android apps and SDK as described in [Google's key configuration guide](https://developers.google.com/maps/documentation/android-sdk/get-api-key).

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

These check the missing-key explanation, navigation to and from the sample dispenser screen, and activity recreation. They do not verify authenticated map tile downloads; verify those with your configured API key.

The debug APK is generated at `app\build\outputs\apk\debug\app-debug.apk`.

With an emulator running or a device connected:

```powershell
.\gradlew.bat :app:installDebug --max-workers=2 --console=plain
```

Then open **UM AquaMate** from the device's app launcher. The application ID is `com.example.um_aquamate`.

## Current functionality

The repository contains the Map, Dispenser List, Report Issue, Profile, and Dispenser Detail screens. The campus map loads real Google Maps tiles after an authorized API key is configured. The FSKTM dispenser detail is sample data, not a verified dispenser location. Search, water-temperature filters, and a live dispenser/report backend are not yet connected.
