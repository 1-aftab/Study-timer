# Study Timer

A minimal native Android timer, built with Kotlin and Jetpack Compose. Settings and timer state are stored locally with DataStore; no account or network service is used.

## Build

Open the project in Android Studio with JDK 17 and Android SDK 35 installed, or run `./gradlew assembleDebug`. The debug APK is at `app/build/outputs/apk/debug/app-debug.apk`. Android 8.0 (API 26) or newer is required. For a release build run `./gradlew lint test assembleRelease`.

The release build currently uses the Android debug signing configuration to produce an installable APK. The automatically generated debug key on CI is **not** a production signing key and may change between runs, preventing upgrades. Configure a persistent, securely stored release signing key before distributing production builds.

## Releases

Push a version tag to build and publish the APK directly to GitHub Releases, without Actions artifacts:

```sh
git tag v1.0.0
git push origin v1.0.0
```

The workflow creates the release or replaces the APK on an existing release. The repository's Actions settings must allow the workflow's `GITHUB_TOKEN` to write contents. The APK is named `StudyTimer-v1.0.0.apk`.

## Timer behavior and limitations

Countdowns use elapsed realtime and an absolute deadline, an ongoing foreground-service notification, and an elapsed-realtime alarm. Grant notifications on Android 13+ and exact alarm access when offered. If exact alarms are unavailable, an inexact allow-while-idle alarm is used and can be delayed. Android notification channels, device sound/vibration settings, Do Not Disturb, and battery restrictions can suppress or delay alerts; force-stopping the app prevents its alarms until the app is opened again. On reboot, an active countdown is safely terminated rather than resumed. Stopwatch timing is monotonic while the device remains booted.

This is an initial implementation, not a fully verified production release: it has not been compiled or tested on an Android device in the current environment. Custom sound selection and configurable alert duration are not implemented; completion alerts use system notification-channel behavior. Timer reset, a keep-awake option, and automated tests are also not yet implemented. Please validate background execution, notification actions, reboot, Doze, and permission behavior on target devices before relying on it for important alerts.

## Screen rotation

Settings → Allow screen rotation lets the app follow the device's rotation setting in portrait and landscape. Turn it off to request portrait. Some Android versions, large-screen devices, or device manufacturers may override an app's orientation request. If the screen does not rotate, check the device's own auto-rotate setting.

## Installation

Download the `.apk` release asset (not the source archive), open it in your device's file manager, and allow installation from that source if Android asks. This app requires Android 8 or newer. If an older Study Timer build was signed with a different debug key, Android cannot upgrade it: uninstalling the old app first removes its local history and settings. Avoid uninstalling unless you accept that data loss. Other installation errors can have different causes; note the exact message and Android version.
