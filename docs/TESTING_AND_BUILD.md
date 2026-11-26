# Testing & Build Guide

## Automated Test Suites

1. **JVM Unit Tests** (`app/src/test/java/com/penny/app/`):
   - `AccountingEngineTest`: Purchases (Cash/Bank/CC), income, transfers, ATM withdrawals, CC repayments, refunds, loan principal/interest split, and double-entry balance checks.
   - `AdaptiveBudgetEngineTest`: Adaptive daily targets, planned bills, overrides, month boundaries, zero/negative budget clamping, and `<75% / 75–100% / >100%` health thresholds.
   - `TransactionParserTest`: Indian bank/UPI alerts, refund detection, OTP/promo filtering.
   - `DeduplicationEngineTest`: Cross-channel Notification + SMS deduplication and non-duplicate separation.
   - `MoneyUtilsTest`: Paise `HALF_UP` rounding and Indian numbering format.
2. **Android Instrumentation & UI Tests** (`app/src/androidTest/java/com/penny/app/`):
   - `PennyRepositoryIntegrationTest`: End-to-end atomic Room transactions, CC purchase + repayment, and Notification + SMS deduplication.
   - `PennyDatabaseMigrationTest`: Room schema migration `1 -> 2` verification.
   - `DashboardScreenUiTest`: Compose UI verification of expanded 3-bubble overlay (`YEST` / `TODAY` / `TMRW`).

## Commands

```bash
gradle testPlayDebugUnitTest
gradle assemblePlayDebug
gradle connectedPlayDebugAndroidTest  # requires connected Android device or emulator
```
