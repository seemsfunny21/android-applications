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

The Android `applicationId` is currently `gr.seemsfunny.applications.native`, distinct from the legacy `gr.seemsfunny.applications` package. This permits side-by-side installation; it will not update the legacy APK in place. A package-identity change should only be made deliberately, with a matching signing key and migration plan.

## Project status

All 14 home-screen entries now route to native feature screens: Admin, Cycling, Activity, Dromologia, Reminders, Parking, Weather, TV Guide, Predictions, Apothiki, Adeies, Staff, Zelda Traveler (embedded from its full web game so story, quests, images and Supabase progress remain shared), and the retained Sudoku/Reversi games. Dromologia, Predictions, Admin, Apothiki, Staff, and Adeies have been ported with their existing Android screens and repository logic; shared authentication, session storage, backend access, work-directory data, and push-card UI are centralized in core/shared. Reminders include local persistence, create/edit/delete, one-time and recurring schedules (daily, weekdays, weekly, monthly), categories, Android notification permission handling, alarm restoration after reboot, and JSON backup import/export. Parking includes GPS capture, map display, reverse-geocoded addresses, navigation links, and a five-position local history. TV Guide includes bundled schedule data, refreshed programme data, and movie metadata. Weather includes saved locations, current conditions, forecast data, and cycling-weather windows. The native feature ports are not yet certified as full browser parity: end-to-end account, role, push, cloud-sync, device-permission, and real-device tests remain. No Firebase configuration file is present in the repository, so Firebase push delivery still requires configuration before it can be validated. The browser/PWA projects remain the production versions during migration.


## Latest release

- Android suite: **2.0.11**
- Zelda Activity sync uses the isolated `zelda-account` endpoint; Voltes sync remains on `activity-sync`.

- Build validation: fixed sync diagnostics variable scope.

- Activity sync diagnostics now retain the individual service error text.

- Corrected the sync diagnostic scope after the first compile check.
