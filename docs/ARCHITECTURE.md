# PENNY Architecture

PENNY follows **Clean Architecture + MVVM** with unidirectional state flow (`StateFlow` / Kotlin `Flow`):

- `domain/` — Pure Kotlin business engines with zero Android framework dependencies:
  - `AccountingEngine`: Double-entry ledger generator guaranteeing `sum(DEBIT) == sum(CREDIT)` in integer paise (`Long`).
  - `AdaptiveBudgetEngine`: Adaptive daily target, month boundary rollover, planned bills, overrides, and budget health thresholds.
  - `TransactionParser` & `DeduplicationEngine`: In-memory Indian bank/UPI parser, OTP/promo filter, and UTR + time-bucket SHA-256 deduplicator.
  - `MoneyUtils`: Exact `BigDecimal -> Long` paise parsing (`HALF_UP`) and Indian numbering formatter (`₹1,23,456.78`).
- `data/` — Room/SQLite persistence (`PennyDatabase`, version 2, 10 tables, explicit `MIGRATION_1_2`, `exportSchema = true`), `PennyRepository` (`@Transaction` atomic ledger writes), `BackupCryptoManager` (Android Keystore + PBKDF2/AES-256-GCM), `AppLockManager`.
- `service/` — `FloatingBubbleService` (`LifecycleService` + `WindowManager` + `ComposeView`), `PennyNotificationListenerService`, `BootReceiver`, `DailySnapshotWorker`.
- `ui/` — Jetpack Compose Material 3 dark/light theme and feature screens (`Dashboard`, `TransactionEntry`, `Analytics`, `Budget`, `Accounts`, `DetectionReview`, `Settings`, `OverlayBubbleComposeView`).
