# Call Reminder (Android)

**Call Reminder** is a native Kotlin / Jetpack Compose (Material 3) Android app that lets you schedule reminders to call people by picking a contact, date, and time, then fires a reliable, alarm-style full-screen alert when it's time to call.

## Download / Installable APK

- **Direct Download (Latest v1.1.0):** [CallReminder-v1.1.0.apk](https://github.com/smitbakori24/CallReminder/raw/main/releases/CallReminder-v1.1.0.apk)
- **GitHub Release:** https://github.com/smitbakori24/CallReminder/releases/tag/v1.1.0
- **Package ID:** `com.callreminder.app`
- **Version:** `1.1.0` (`versionCode = 2`)
- **Compatibility:** Android 8.0 (`minSdk 26`) through Android 15 (`targetSdk 35`)
- **File Size:** ~16 MB (APK Signature Scheme v2 verified)
- **SHA-256:** `06d7852849e11c2a7321328a7b0e3fc23a7eb9fc9bfa4c74640bf10d8b3b8565`

### How to install on an Android device

1. Copy `releases/CallReminder-v1.0.0.apk` to your Android phone (or install via ADB):
   ```bash
   adb install -r releases/CallReminder-v1.0.0.apk
   ```
2. If installing directly on the device, tap the `.apk` file in your **Files** app and allow **Install unknown apps** when prompted.
3. On first launch:
   - Grant **Notifications** permission (Android 13+).
   - Tap the **Shield** icon in the top bar to confirm **Exact Alarms**, **Full-Screen Alerts**, and **Unrestricted Battery** are enabled.
   - Tap **Send Test Alarm (in 5 sec)** to preview the sound, vibration, heads-up notification, and lock-screen alarm screen immediately.

> **Note:** `releases/CallReminder-v1.0.0.apk` is signed with the Android debug key for immediate sideloading. For publishing on Google Play, sign a release build with your own upload keystore and review Play Store policy for `USE_EXACT_ALARM` (keeping only `SCHEDULE_EXACT_ALARM` if submitting as a general reminder app).

## Key Features

- **Easy Scheduling:** Pick a contact directly via the system contact picker (zero `READ_CONTACTS` permission required) or enter a name and number manually. Add an optional note and use quick presets (`+15 min`, `+30 min`, `+1 hour`, `7:00 PM`, `Tomorrow 9 AM`).
- **Date, Time & Repeat:** Material 3 date and time pickers with future-time validation and repeating options (`Once`, `Daily`, `Weekly`).
- **Alarm-Style Alerting:**
  - Uses `AlarmManager.setAlarmClock()` to reliably wake devices out of Doze mode and trigger on the exact minute.
  - High-priority alarm notification with full-screen intent launching `AlarmActivity` even over the lock screen.
  - Continuous looping alarm sound (`USAGE_ALARM`) and vibration handled by `AlarmRingService` (with configurable safety timeout of `30s`, `60s`, or `120s`).
  - One-tap **Call Now** (opens the phone dialer safely via `ACTION_DIAL`), **Message** (SMS), **Snooze** (`+5m / +10m / +30m`), and **Dismiss** from both the full-screen alarm and notification action buttons.
- **Survives Reboots & Clock Changes:** `BootReceiver` automatically reschedules active reminders after device restart, app update, clock change, or timezone change, and surfaces missed reminders cleanly.
- **Clean Organization:** Segmented **Upcoming**, **Missed**, and **Done** tabs with live countdowns, search, pause/resume toggle, undoable delete, light & dark themes, and edge-to-edge layout.

## Project Structure

```
CallReminder/
├── app/
│   ├── src/main/
│   │   ├── AndroidManifest.xml
│   │   ├── java/com/callreminder/app/
│   │   │   ├── CallReminderApp.kt
│   │   │   ├── alarm/
│   │   │   │   ├── AlarmActionReceiver.kt
│   │   │   │   ├── AlarmNotificationHelper.kt
│   │   │   │   ├── AlarmReceiver.kt
│   │   │   │   ├── AlarmRingService.kt
│   │   │   │   ├── AlarmScheduler.kt
│   │   │   │   ├── BootReceiver.kt
│   │   │   │   └── ReliabilityChecker.kt
│   │   │   ├── data/
│   │   │   │   ├── CallReminder.kt
│   │   │   │   ├── PreferencesManager.kt
│   │   │   │   └── ReminderDatabase.kt
│   │   │   ├── ui/
│   │   │   │   ├── AlarmActivity.kt
│   │   │   │   ├── MainActivity.kt
│   │   │   │   ├── components/
│   │   │   │   │   ├── ContactAvatar.kt
│   │   │   │   │   ├── ReliabilitySettingsSheet.kt
│   │   │   │   │   └── ReminderEditorSheet.kt
│   │   │   │   └── theme/Theme.kt
│   │   │   └── util/TimeFormatter.kt
│   │   └── res/
│   └── src/test/java/com/callreminder/app/CallReminderLogicTest.kt
└── releases/
    └── CallReminder-v1.0.0.apk
```

## Build & Test Locally

Requires JDK 17+, Gradle 8.8+, and Android SDK with Platform 35.

```bash
gradle testDebugUnitTest assembleDebug
```

Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`.
