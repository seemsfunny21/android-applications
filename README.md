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

## Project status

Initial native project foundation and home-screen scaffold. Feature functionality, backend integration, automated build verification, and device testing are still pending.
