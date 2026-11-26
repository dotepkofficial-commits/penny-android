# Known Limitations & Real-Device Testing Checklist

- **Android OEM Background Restrictions**: Aggressive OEM battery managers (MIUI/HyperOS, ColorOS, FunTouch, OneUI) may kill `FloatingBubbleService` or delay `NotificationListenerService`. PENNY never claims guaranteed uninterrupted background execution; users should exempt PENNY from battery optimization if they want persistent overlay bubbles.
- **Force-Stop Behavior**: If the user force-stops PENNY in Android Settings, Android halts all services, `BootReceiver`, and `NotificationListenerService` until the user manually re-opens the app.
- **Notification Format Drift**: Indian bank/UPI notification wording changes periodically; unparsed or low-confidence alerts can always be logged manually or via the offline alert paste parser.
- **Real-Device Testing Required**:
  - `WindowManager` overlay dragging, tap-to-expand, and permission revocation recovery across Android 10–15.
  - Live `NotificationListenerService` capture from GPay, PhonePe, Paytm, HDFC, ICICI, SBI.
  - `BootReceiver` overlay restoration after device reboot.
  - `BiometricPrompt` + Android Keystore hardware-backed AES-GCM operations.
  - `sideload` flavor runtime `RECEIVE_SMS` permission prompt + live SMS/Notification deduplication.
