# PENNY — Every rupee counts.

PENNY is an offline-first, privacy-first, INR-first personal spending tracker for Android built with Kotlin, Jetpack Compose, Hilt, Room, Flow, WorkManager, Android WindowManager, NotificationListenerService, and Android Keystore.

## Core Capabilities

- **Zero-Network Privacy**: Declares **no `INTERNET` permission** in `AndroidManifest.xml`. All financial data stays on-device in Room/SQLite.
- **Integer-Paise Double-Entry Ledger**: Every INR value is stored as `Long` paise (never `Float`/`Double`). Enforces balanced double-entry postings for purchases, income, transfers, credit card repayments, refunds, ATM cash withdrawals, and principal/interest loan splits.
- **Signature Floating Overlay Bubble**: Draggable, collapsible/expandable WindowManager bubble displaying today's spend across apps; tap to reveal **Yesterday actual**, **Today actual**, and **Tomorrow calculated target**. Color-coded green (`<75%`), amber (`75%–100%`), and red with an irregular Canvas border (`>100%`).
- **Adaptive Daily Target**: Computes `(eligibleMonthlyBudget - spentBeforeToday) / remainingDays` while preserving immutable historical targets in `daily_snapshots`.
- **Automatic Capture & Deduplication**: Captures bank/UPI notifications via `NotificationListenerService`, discards raw text in memory, scores confidence, queues for review, and deduplicates cross-channel Notification + SMS alerts via UTR/SHA-256 fingerprints.
- **Google Play Compliant SMS Architecture**: Ships two flavors — `play` (zero SMS permissions, uses Notification Access + manual alert paste) and `sideload` (optional runtime opt-in `RECEIVE_SMS`).
- **Security**: Salted SHA-256 PIN lock, Android Keystore AES-256-GCM local encryption, and PBKDF2 + AES-256-GCM portable encrypted backups.

## Quick Build & Install

Requirements: **JDK 17**, **Android SDK (API 35)**, **Gradle 8.9** (or Android Studio Ladybug+).

```bash
# 1. Run all JVM unit tests
gradle testPlayDebugUnitTest testSideloadDebugUnitTest

# 2. Build installable Play-compliant Debug APK
gradle assemblePlayDebug
# Output: app/build/outputs/apk/play/debug/app-play-debug.apk

# 3. Install onto a connected Android device (Android 8.0+ / API 26+)
adb install -r app/build/outputs/apk/play/debug/app-play-debug.apk
```

Pushing this repository to GitHub automatically triggers `.github/workflows/android-ci.yml`, which runs all unit tests and attaches `penny-play-debug-apk` and `penny-sideload-debug-apk` as downloadable workflow artifacts.

## Documentation

- [Architecture & Database Schema](docs/ARCHITECTURE.md)
- [Permissions, Privacy & Google Play Policy](docs/PERMISSIONS_AND_PRIVACY.md)
- [Testing & Build Guide](docs/TESTING_AND_BUILD.md)
- [Known Limitations & Real-Device Verification](docs/KNOWN_LIMITATIONS.md)
