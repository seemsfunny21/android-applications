# SeemsFunny Android Applications

This repository builds two independent Android APKs from shared native feature modules.

## 1. SeemsFunny Applications

The main SeemsFunny launcher APK contains the full app suite:

1. Admin
2. Cycling (Voltes)
3. Activity
4. Routes / Timetables (Dromologia)
5. Reminders
6. Parking
7. Weather
8. TV Guide
9. Predictions
10. Warehouse (Apothiki)
11. Leave management (Adeies)
12. Staff
13. Games
14. Zelda Traveler

Zelda Traveler is embedded as a WebView that loads the canonical web app, preserving its existing media, Supabase accounts, and quest logic.

## 2. Activity (standalone)

The separate **Activity** APK installs and runs the Activity feature without requiring SeemsFunny Applications, Voltes, or Zelda to be installed.

- Reads user-authorized health records through Android Health Connect.
- Keeps its local health history encrypted on the device.
- Can independently pair with a Voltes member account and/or a Zelda player account.
- Sends only daily step aggregates to the connected services.
- Schedules its own background synchronization through WorkManager.
- Handles Voltes and Zelda pairing links directly.
- Uses its own Android application ID and private app storage.

The Activity screen is shared with the Applications edition, but each installed APK has its own encrypted storage and pairing tokens. Users who install both editions pair each installation separately.

## Technology

- Kotlin
- Android SDK 36
- Jetpack Compose
- Gradle Kotlin DSL
- Minimum Android version: Android 8.0 (API 26)
- Shared Activity feature module used by both APKs

## Backend and privacy principles

- Reuse the existing Supabase projects and data.
- Preserve existing accounts, authorization rules, records, balances, and backend contracts.
- Never embed Supabase service-role keys or other privileged secrets in the Android client.
- Health metrics remain in encrypted local storage. Only daily step totals are sent to Voltes or Zelda when the user explicitly pairs an account.
