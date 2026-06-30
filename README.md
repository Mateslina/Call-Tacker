# CallTracker

CallTracker is an Android app for tracking phone calls and turning them into time entries. It reads recent calls, monitors call state in the background, and connects to Timesmith so tracked calls can be reviewed and exported.

## Features

- Shows recent calls from the device call log
- Monitors phone calls in the background
- Matches calls to contacts and saved mappings
- Creates and edits time-tracking entries
- Connects to Timesmith for authentication, syncing, and export

## Tech Stack

- Kotlin
- Jetpack Compose
- Hilt
- Room
- Retrofit + OkHttp
- Android foreground services

## Requirements

- Android Studio
- Android SDK 36
- JDK 11
- Android device or emulator with telephony support

## Running the App

```bash
./gradlew assembleDebug
```

Open the project in Android Studio and run the `app` configuration on a device or emulator.

## Permissions

The app requests access to:

- Call log
- Contacts
- Phone state
- Notifications
- Network access

Background tracking also relies on a foreground service and may work better with battery optimization disabled for the app.

## Project Structure

- `app/src/main/java/cz/jagu/calltracker` - application source code
- `app/src/main/res` - UI resources
- `privacy-policy/` - static privacy policy site

## Version

Current app version in the project config: `1.0.2`
