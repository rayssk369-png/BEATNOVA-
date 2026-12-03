# BEATNOVA — Offline Music Player

An Android Studio project for an offline music player.

## Features
- Reads music stored locally on the device (MediaStore).
- Search, favourites, play/pause, previous/next.
- Shuffle and repeat-all controls.
- Background playback through Android Media3 MediaSessionService.
- Dark interface with purple and electric-blue accents.
- Footer: © Keneth Ndyomugabe • +256 785882537.
- No network permission is requested; playback does not need internet.

## Build an installable APK
1. Install Android Studio on a computer.
2. Open this project folder (`BEATNOVA_Android_Project`) in Android Studio.
3. Allow Gradle to sync and install the Android SDK Platform 35 if prompted.
4. Select **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
5. Find the APK at `app/build/outputs/apk/debug/app-debug.apk`.
6. Transfer the APK to your Android phone and install it. Android may ask you to allow installs from that file manager.

## Notes
- The first launch asks for permission to read audio files. Grant it to display your local songs.
- Put audio files on your phone, then tap RESCAN.
- This is a source project, not a precompiled APK. It must be built with Android Studio.
- App version: 1.0


## Build the APK automatically online (no Android Studio required)
1. Create a GitHub account and a new empty repository named `BEATNOVA`.
2. Upload the contents of this project ZIP to the repository (keep the `.github` folder).
3. Open the repository's **Actions** tab.
4. Select **Build BEATNOVA APK** and tap **Run workflow** (or wait for the push build).
5. When the workflow finishes successfully, open that run and download the **BEATNOVA-debug-apk** artifact.
6. Extract the downloaded artifact ZIP on your phone and tap `app-debug.apk` to install it.

The generated debug APK is installable but is not a Play Store release-signed build.
