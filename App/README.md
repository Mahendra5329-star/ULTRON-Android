# ULTRON Android — Foundation Build 0.1.0

This is the first native Android foundation for the ULTRON specification.

## Implemented in this build
- Native Kotlin + Jetpack Compose application.
- Monochrome home screen and animated 700-point Fibonacci-sphere orb.
- Standby / missing-key status.
- Settings screen with API-key entry, voice selection, wake-word toggle, theme toggle, phone-control status, and clap-wakeup toggle.
- API key encrypted using AES-GCM with a key held in Android Keystore.
- INTERNET permission only.

## Not implemented yet
Gemini Live connection/audio streaming, real voice previews, microphone capture, offline Vosk wake-word engine, clap detection, accessibility service, phone automation, notification/foreground service, and Windows app. The UI labels do not claim these features are active.

## Requirements
- Android Studio with JDK 17.
- Android SDK Platform 35.
- Gradle 8.9 (Android Gradle Plugin 8.7.3).

## Build
Open this folder in Android Studio and allow Gradle sync, then run:
```bash
gradle :app:assembleDebug
```
APK output:
`app/build/outputs/apk/debug/app-debug.apk`

## Install
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Phone-only build route
Push this project to a GitHub repository. The included workflow builds the debug APK on GitHub Actions. Download the artifact named `ultron-debug-apk` from the completed workflow run.

## Security note
The key is encrypted at rest with Android Keystore. A personal-use app that calls a provider directly from a client still exposes the key to a sufficiently determined device owner or a compromised device. Do not reuse a key that has broad access or billing privileges. A production/public release should use short-lived credentials or a trusted backend.
