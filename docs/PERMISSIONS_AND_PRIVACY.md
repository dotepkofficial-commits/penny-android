# Permissions, Privacy & Google Play Policy

| Permission | Flavor | Required? | Purpose & Graceful Fallback |
| :--- | :--- | :--- | :--- |
| `INTERNET` | None | **Not requested** | Strictly offline-first; no backend, no telemetry. |
| `SYSTEM_ALERT_WINDOW` | `play`, `sideload` | Optional | Floating daily spending bubble. Disabled by default; app works fully via Dashboard if denied or revoked. |
| `BIND_NOTIFICATION_LISTENER_SERVICE` | `play`, `sideload` | Optional | Reads notifications from user-selected bank/UPI apps in memory; discards raw text immediately. Fallback: manual entry or paste alert. |
| `POST_NOTIFICATIONS` / `FOREGROUND_SERVICE_SPECIAL_USE` | `play`, `sideload` | Optional | Required on Android 13+/14+ to keep user-enabled floating bubble service visible. |
| `RECEIVE_BOOT_COMPLETED` | `play`, `sideload` | Optional | Re-attaches floating bubble after reboot only if previously enabled by the user. |
| `USE_BIOMETRIC` | `play`, `sideload` | Optional | App lock authentication. |
| `RECEIVE_SMS` | `sideload` **only** | Optional | Never declared in the `play` flavor to stay strictly compliant with Google Play's SMS/Call Log policy. |
