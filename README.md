# SeemsFunny Applications — Native Android

A single native Android application containing the SeemsFunny app suite.

## Technology

- Kotlin
- Android SDK
- Jetpack Compose
- Gradle Kotlin DSL
- Minimum Android version: Android 8.0 (API 26)

This repository is native Android only. It does not use HTML, CSS, JavaScript, React, a browser shell, or WebView.

## Included application areas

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

Each area has its own Gradle feature module. The Activity entry remains available from the home screen and will share the cycling/activity data layer where appropriate.

## Backend and migration principles

- Reuse the existing Supabase projects and data.
- Preserve existing accounts, authorization rules, records, balances, and backend contracts.
- Never embed Supabase service-role keys or other privileged secrets in the Android client.
- Keep existing browser/PWA repositories operational.
- Prefer backward-compatible, additive backend changes only when required.

## Build verification

GitHub Actions builds the debug APK on every push to `main` and on pull requests. The artifact is named `seemsfunny-applications-debug` and is retained for 14 days. The project uses JDK 17, Gradle 8.13, and Android SDK 36.

The Android `applicationId` remains `gr.seemsfunny.applications` to preserve the package identity of the previous Applications APK. The current native rewrite uses a new version code; installing over an existing copy still requires a compatible signing certificate.

## Project status

The native shell, CI build pipeline, Activity, Cycling, Reminders, Parking, Weather, and TV Guide screens are being migrated. Reminders include local persistence, create/edit/delete, one-time and recurring schedules (daily, weekdays, weekly, monthly), categories, Android notification permission handling, alarm restoration after reboot, and JSON backup import/export. Parking includes GPS capture, map display, reverse-geocoded addresses, navigation links, and a five-position local history. TV Guide includes bundled schedule data, refreshed programme data, and movie metadata. Weather includes saved locations, current conditions, forecast data, and cycling-weather windows. Cloud synchronization for reminders and broader browser parity remain outstanding. The other feature modules still require their actual screens, business logic, authentication, and backend integrations. The browser/PWA projects remain the production versions during migration.
