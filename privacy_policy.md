# DualCalling Privacy Policy

**Last updated: December 2026**

DualCalling is a privacy-first SIP and SIM phone dialer for Android. The app is designed to run locally on your device without user accounts, cloud tracking, analytics SDKs, or third-party advertisements.

## 1. Information We Do Not Collect

DualCalling does **not** operate developer-hosted servers to collect, store, or sell your personal data. We do not collect analytics, crash telemetry, advertising identifiers, or call content.

## 2. Data Stored Locally on Your Device

All app data stays in app-private storage on your device:

- **SIP & TURN Account Credentials:** Server addresses, usernames, and passwords you configure are stored locally. Sensitive passwords (SIP and TURN passwords) are encrypted at rest using AES-256-GCM keys managed by the Android Keystore.
- **Call History & Statistics:** Unified SIP and device call logs and the statistics/charts computed from them are processed and stored locally on your device. You can export or import call history as a JSON file at your discretion.
- **Call Recordings:** When you record a call or enable auto-recording, audio files are saved only in app-private storage on your device until you share or delete them.
- **Scheduled Calls:** Calls you schedule in the Call Scheduler are stored locally and used only to remind you.
- **Backups:** If you export a backup or enable scheduled backups, files are written only to the folder you choose on your device.
- **Preferences & Diagnostics:** App themes, dialpad styles, codec preferences, and local activity logs are stored on-device.

## 3. Permissions We Use

DualCalling requests Android permissions strictly for core calling features:

- **Microphone (`RECORD_AUDIO`):** Required to transmit your voice during VoIP calls and capture audio if you record a call.
- **Contacts (`READ_CONTACTS`):** Used to display your phonebook and match caller names and photos.
- **Phone State, Calling & Call Log (`READ_PHONE_STATE`, `READ_PHONE_NUMBERS`, `CALL_PHONE`, `ANSWER_PHONE_CALLS`, `MANAGE_OWN_CALLS`, `READ_CALL_LOG`, `WRITE_CALL_LOG`):** Used to manage SIM and SIP calls through Android Telecom, display unified call history, and act as your Default Phone App when selected.
- **Notifications & Full-Screen Alerts (`POST_NOTIFICATIONS`, `USE_FULL_SCREEN_INTENT`):** Used to show incoming call screens, ongoing call controls, and persistent SIP registration status.
- **Exact Alarms (`SCHEDULE_EXACT_ALARM`):** Used to alert you at the time of a call you scheduled.
- **Run at Startup & Background Services (`RECEIVE_BOOT_COMPLETED`, foreground service permissions, `WAKE_LOCK`):** Restart background SIP registration after your device reboots and keep calls active so you can continue receiving calls.
- **Internet & Network State (`INTERNET`, `ACCESS_NETWORK_STATE`, `CHANGE_NETWORK_STATE`):** Used for SIP registration, calls, balance checks, and update checks.
- **Install Updates (`REQUEST_INSTALL_PACKAGES`):** Used only when you choose to download and install a signed update APK from GitHub Releases.

## 4. Network Connections & Third-Party Services

DualCalling only initiates network connections directly required by features you use:

- **Your SIP, STUN, and TURN Providers:** Voice media, SIP registration, and optional account balance queries are sent directly to the providers you configure, under their respective privacy policies.
- **Mobile Operator Balance Services (Banglalink, Grameenphone, Robi, Airtel/Cirkle, Teletalk):** If you sign in to an operator in the Balance tab, your phone number, one-time codes, and balance requests are sent directly from your device to that operator's own service, under that operator's privacy policy. DualCalling has no server of its own in between.
- **GitHub Releases (`github.com` / `api.github.com`):** Used only to check for newer public DualCalling releases and download signed APK updates when initiated.
- **Other Calling & Messaging Apps:** Contact Details may detect compatible apps installed on your device (such as SMS, WhatsApp, Telegram, Signal, Google Meet, Viber, or Messenger) and open them only when you tap an action.

## 5. Your Choices & Control

- You can revoke any permission at any time in Android **Settings → Apps → DualCalling → Permissions**.
- You can remove SIP accounts, clear call history, delete call recordings, or reset app preferences directly inside DualCalling.
- Uninstalling DualCalling removes all locally stored app-private data.

## 6. Changes to This Policy

We may update this Privacy Policy as DualCalling evolves. The **Last updated** date at the top indicates the latest revision.

## 7. Contact

For questions about this policy, contact the developer, Nahid Alam:

- Telegram: [@i_am_NahidAlam](https://t.me/i_am_NahidAlam)
- WhatsApp: [01516547683](https://wa.me/8801516547683)
- GitHub: [nahidalam2233/DualCalling](https://github.com/nahidalam2233/DualCalling)
