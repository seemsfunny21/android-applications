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

The Android `applicationId` is `gr.seemsfunny.applications.native`. The current native rewrite uses a new version code; installing over an existing copy still requires a compatible signing certificate.

## Project status

The native shell and CI build pipeline are in place. The Voltes module is being migrated against the existing PWA and Supabase contracts. Current native scope includes public ride cards, ride history, participation signup/cancellation, public member directory, member registration/login, encrypted member and Admin sessions, profile photos, password change/recovery, bicycle records, component and tyre-pressure details, service history, scheduled maintenance, Activity pairing, Admin ride/member/route management, statistics, JSON backup file export/import, and trash restore. Admin ride completion and historical ride entry support on-device Strava screenshot metrics OCR; the image is processed locally and is not uploaded. The activity-game module includes activity submissions, group activity invitations, Health Connect step totals, wallet/catalog purchases, gifts, profile cosmetics, scheduled group plans, awards, rankings, group/private chat, Admin approvals and economy/season management. A native settings screen and Admin Keep Alive check are present. Native Firebase Cloud Messaging client support, encrypted per-install device registration, Android notification permission handling, test controls and Admin Keep Alive preference UI are implemented. Firebase project BikeHub is configured for Android package `gr.seemsfunny.applications.native`. The dedicated FCM sender service account is stored as the Supabase Edge Function secret `FIREBASE_SERVICE_ACCOUNT`; the backend migration and both FCM Edge Functions are deployed to production. Real-device token registration and end-to-end notification delivery remain outstanding. Complete on-device end-to-end verification remains outstanding.

The Activity module has a native Health Connect integration and encrypted local history. The Weather module now has a native Open-Meteo current-conditions, hourly and five-day forecast screen for Ioannina. The Reminders module now has native local reminder creation/editing, pause/resume/delete, repeat schedules, AlarmManager notifications, exact-alarm settings handoff and reboot rescheduling. Reminder data is currently stored locally on the device; cross-device cloud sync and backup/import/export are not yet implemented. The Dromologia module now connects to the existing Supabase Edge Function for live route/driver state, weekday route availability, start/arrival recording and a recent-history view. Admin corrections/deletions, full history filters, statistics and CSV export remain to be ported. The remaining suite entries currently show preparation placeholders; they are not yet native implementations and require their own feature-by-feature migrations and verification. A successful Gradle build alone is not considered feature parity. The browser/PWA projects remain the production versions until each native module has passed functional testing.
