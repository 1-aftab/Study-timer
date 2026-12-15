<div align="center">
  <img src="docs/logo.svg" width="120" alt="Study Timer open book logo" />
  <h1>Study Timer</h1>
  <p><strong>A quiet space to focus, one session at a time.</strong></p>
  <p>A minimal, native Android timer for studying without the clutter.</p>
  <p>
    <a href="https://github.com/1-aftab/Study-timer/releases/latest"><img src="https://img.shields.io/badge/Download-Android%20APK-3DDC84?style=for-the-badge&amp;logo=android&amp;logoColor=white" alt="Download Android APK" /></a>
    <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=for-the-badge&amp;logo=android&amp;logoColor=white" alt="Android 8.0 and newer" />
    <img src="https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?style=for-the-badge&amp;logo=kotlin&amp;logoColor=white" alt="Kotlin 2.0.21" />
    <img src="https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?style=for-the-badge&amp;logo=jetpackcompose&amp;logoColor=white" alt="Jetpack Compose" />
  </p>
  <p><a href="#download">Download</a> · <a href="#features">Features</a> · <a href="#technology">Technology</a> · <a href="#building-from-source">Build</a> · <a href="#releases">Releases</a></p>
</div>

---

## Download

1. Open the [latest GitHub Release](https://github.com/1-aftab/Study-timer/releases/latest).
2. Under **Assets**, download the `StudyTimer-<version>.apk` file (not a source-code archive).
3. Open the downloaded file on your Android phone or tablet. Allow installation from that source if Android asks.

> [!IMPORTANT]
> The APK requires **Android 8.0 (API 26) or newer**. Releases currently use a CI-generated debug signing key, which can change between builds. If Android refuses an update because the signatures differ, uninstalling the old app first will **delete its local history and settings**. Do not uninstall unless you accept that data loss.

## Features

| Focus | What you can do |
| :--- | :--- |
| **Countdown** | Start a custom timer or a quick preset; pause, resume or cancel. |
| **Stopwatch** | Track elapsed time, pause and record laps. |
| **Study sessions** | Add an optional subject and track completed or ended sessions. |
| **History** | See local session history, study time and simple statistics. |
| **Appearance** | Choose pure black or white, and allow portrait and landscape rotation. |
| **Alerts** | Use completion notifications with sound and vibration preferences. |

No account, cloud sync or ads. Settings and session data stay on the device.

> [!NOTE]
> Custom alert sound selection, configurable alert duration, timer reset, a keep-awake option and automated tests are not implemented yet. This is an early release and has not been verified on physical devices.

## Technology

| Layer | Built with |
| :--- | :--- |
| Language | Kotlin 2.0.21 |
| Interface | Jetpack Compose & Material 3 |
| Platform | Native Android · min API 26 · target/compile API 35 |
| Storage | DataStore Preferences (local settings, state and session history) |
| Timing & alerts | `SystemClock.elapsedRealtime`, AlarmManager, foreground service and Android notifications |
| Build | Gradle Kotlin DSL · Android Gradle Plugin 8.7.3 · JDK 17 |

## Building from source

Install **Android Studio**, **JDK 17** and **Android SDK Platform 35**, then open the project in Android Studio. To build from a terminal:

```bash
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. For the release checks and APK:

```bash
./gradlew lint test assembleRelease
```

## Timing, permissions & reliability

Countdowns use an elapsed-realtime deadline, a foreground-service notification and an alarm rather than a UI-only counter. Android may delay an inexact alarm when exact alarm access is unavailable. On reboot, an active countdown is safely terminated; force-stopping the app prevents alarms from firing until the app is opened again.

| Permission | Why it is used |
| :--- | :--- |
| Notifications (Android 13+) | Display timer and completion notifications. |
| Exact alarms | Reduce completion delays while the device is idle, where access is granted. |
| Foreground service | Keep a user-started timer visible and active in the background. |
| Vibration | Vibrate for a completion alert when enabled. |
| Boot completed | Safely clear a running countdown after a restart. |

> [!WARNING]
> Notification permissions, notification channels, Do Not Disturb, device vibration and battery restrictions can suppress or delay alerts. Test on your device before relying on the timer for important alerts.

## Releases

The [Android release workflow](.github/workflows/android-release.yml) runs checks, builds an APK and uploads it **directly to GitHub Releases**, not Actions artifacts. To trigger a release, push a version tag:

```bash
git tag v1.0.0
git push origin v1.0.0
```

Use a new version tag for each release. The workflow creates a release or replaces the APK on an existing release. Repository Actions settings must allow the `GITHUB_TOKEN` to write contents. Configure a persistent, securely stored production signing key before distributing builds intended for dependable updates.

## Project layout

```text
app/src/main/java/com/studytimer/
├── data/        Local preferences, timer state and session history
├── timer/       Timer engine, service and alarm receivers
├── ui/          Compose screens and reusable components
└── MainActivity.kt
.github/workflows/  Android checks and release publishing
```
