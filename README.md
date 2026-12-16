# Σουίτα — SeemsFunny Android

Η εφαρμογή Android «Σουίτα» είναι ελαφρύ native περίβλημα για το επίσημο Applications hub:

- **Κεντρικό hub:** https://seemsfunny21.github.io/applications/
- **Android εφαρμογή:** εμφανίζεται ως «Σουίτα».
- **Περιεχόμενο:** φορτώνει τις υπάρχουσες web εφαρμογές χωρίς δεύτερη υλοποίηση ή αντιγραφή των δεδομένων τους.
- **Πλοήγηση:** οι εσωτερικές σελίδες του επίσημου GitHub Pages domain παραμένουν στο WebView· εξωτερικοί σύνδεσμοι ανοίγουν στον browser της συσκευής.
- **Android Back:** επιστρέφει στο προηγούμενο ιστορικό της web εφαρμογής.

## Διαχωρισμός εφαρμογών

- **Suite APK:** μόνο κεντρικό hub / launcher. Δεν ζητά Health Connect permissions, δεν διαβάζει βήματα και δεν εκτελεί συγχρονισμό υγείας.
- **Activity APK:** η ανεξάρτητη εφαρμογή που διαχειρίζεται Health Connect, άδειες, κρυπτογραφημένο τοπικό ιστορικό και συγχρονισμό βημάτων προς τις εφαρμογές που έχει συνδέσει ο χρήστης.
- **Zelda Traveler και Voltes:** παραμένουν στα δικά τους web repositories και διατηρούν τους δικούς τους λογαριασμούς και backend contracts.

Η Suite δεν ενσωματώνει δεύτερη έκδοση των native λειτουργιών Activity ή Voltes. Για συγχρονισμό χρησιμοποιείται η ξεχωριστή Activity APK.

## Build

Απαιτήσεις: JDK 17, Gradle 8.13 και Android SDK 36.

```sh
gradle --no-daemon :app:assembleDebug
gradle --no-daemon :app:connectedDebugAndroidTest
```

Το GitHub Actions εκτελεί build και Android emulator smoke test σε κάθε pull request και push στο `main`.

## Release

Οι signed εκδόσεις δημοσιεύονται ως **Σουίτα.apk** μαζί με το SHA-256 checksum **Σουίτα.apk.sha256**. Ο in-app updater επαληθεύει το checksum πριν ξεκινήσει εγκατάσταση.

Το package ID διατηρείται ως `gr.seemsfunny.applications.native` για συμβατότητα με την υπάρχουσα εγκατάσταση της Suite.