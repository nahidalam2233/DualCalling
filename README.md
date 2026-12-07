<div align="center">

# 📞 DualCalling

**A clean, modern, open-source dual SIP & SIM dialer for Android.**

[![Latest release](https://img.shields.io/github/v/release/nahidalam2233/DualCalling?style=flat-square&logo=github&label=latest)](https://github.com/nahidalam2233/DualCalling/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/nahidalam2233/DualCalling/total?style=flat-square&logo=github&label=downloads)](https://github.com/nahidalam2233/DualCalling/releases)
[![Issues](https://img.shields.io/github/issues/nahidalam2233/DualCalling?style=flat-square&logo=github&label=issues)](https://github.com/nahidalam2233/DualCalling/issues)
[![License](https://img.shields.io/badge/license-GPLv3-blue?style=flat-square)](LICENSE)

![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.x-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)
![PJSIP](https://img.shields.io/badge/PJSIP-2.5-1E6B3C?style=flat-square)
![Min SDK](https://img.shields.io/badge/minSdk-26-3DDC84?style=flat-square)

[**⬇️ Download the latest APK**](https://github.com/nahidalam2233/DualCalling/releases/latest) · [Report a bug](https://github.com/nahidalam2233/DualCalling/issues/new)

</div>

---

DualCalling is a clean, modern SIP (Session Initiation Protocol) and SIM dialer for Android. It brings your VoIP accounts and your SIM cards together in one app, with a focus on privacy, simplicity and ease of use.

## 📥 Download

- **Latest version:** [GitHub Releases](https://github.com/nahidalam2233/DualCalling/releases/latest)
- **All versions:** [GitHub Releases](https://github.com/nahidalam2233/DualCalling/releases)
- **Requirements:** Android 8.0+ (API 26) on a 64-bit ARM (`arm64-v8a`) device

> Enable **Install unknown apps** for your browser or file manager when prompted to sideload the APK.

## 🚀 Key Features

- **SIP + SIM in one place**: Make and receive calls through your SIP/VoIP accounts and your SIM cards, with unified call history.
- **Multiple accounts**: Add and switch between several SIP/VoIP providers.
- **High-quality audio**: HD audio codecs with echo cancellation and noise suppression.
- **Complete call control**: Mute, speaker, hold, call recording and an in-call dialpad.
- **Balance tab**: SIP account balances plus Banglalink, Grameenphone, Robi, Airtel/Cirkle and Teletalk SIM balances in one reorderable grid.
- **Call scheduler**: Schedule calls and get reminded when they are due.
- **History & statistics**: Missed/incoming/outgoing filters and call statistics charts, overall and per contact.
- **Contacts integration**: Works with your phone's contacts, with a dedicated contact details screen.
- **Backup**: Export and import data, with scheduled local-folder backups.
- **Themes**: Light and dark glass themes, selectable dialer and call styles, and alternate app icons.
- **In-app updates**: Update notifications and APK installation from GitHub Releases.

## 🧱 Tech Stack

| Area | Technology |
| --- | --- |
| Language | Kotlin |
| UI | Jetpack Compose + Material 3 |
| SIP / media | PJSIP 2.5 (`pjsua2`) |
| Persistence | Room + DataStore |
| Calls on Android | Telecom `ConnectionService` |
| CI / releases | GitHub Actions (signed APK) |

## 🛠️ Build from Source

1. Install the latest **Android Studio** and **JDK 17** or newer.
2. Clone the repository and open it in Android Studio, then let Gradle sync.
3. Build a debug APK: `./gradlew assembleDebug`
4. For a signed release APK, see [RELEASING.md](RELEASING.md).

The package name is `com.nahidalam.dualcalling`. The bundled native library (`libpjsua2.so`) is built for `arm64-v8a` only.

## 📞 Contact

- **Developer:** Nahid Alam
- **Telegram:** [@i_am_NahidAlam](https://t.me/i_am_NahidAlam)
- **WhatsApp:** [01516547683](https://wa.me/8801516547683)
- **GitHub:** [nahidalam2233](https://github.com/nahidalam2233)

---

## 🌐 NAT Traversal / TURN Setup

Calls between two ordinary broadband/Wi-Fi connections connect directly (host +
STUN candidates) and never touch a TURN relay. But on **symmetric NAT,
carrier-grade NAT (CGNAT), or UDP-blocking networks** (common on mobile data and
some corporate/campus networks) a direct connection is impossible, and a TURN
relay is required to carry the media — without one, calls fail with one-way or
no audio.

**Default relay: Open Relay Project (metered.ca) — Free plan, 20 GB/month.**

- Sign up at [metered.ca](https://www.metered.ca/) and copy the TURN
  **username** and **password** from the dashboard.
- In DualCalling → **Settings** → **Network** → **NAT Traversal / TURN**:
  - **TURN server** can be set to `staticauth.openrelay.metered.ca:80` (or your own coturn host).
  - Paste your **TURN username** and **TURN password** from the dashboard.
  - Leave username/password blank to skip ICE + TURN entirely (the default for
    accounts that already work fine).
- When a TURN server and username are configured, DualCalling automatically enables
  ICE + TURN across all accounts; only calls that **need** the relay consume
  quota — direct calls connect peer-to-peer. If the 20 GB/month is exhausted,
  only the harder-NAT subset of calls degrades until the monthly reset; direct
  calls are unaffected.

**TURN transport (Advanced):** UDP is the fastest default. On networks that
block UDP outright, switch **TURN Transport** to **TCP** (port 80)
or **TLS** (port 443) to force the relay over a TCP connection that passes more
restrictive firewalls.

**Self-hosting later:** if usage outgrows the free tier, a self-hosted
[coturn](https://github.com/coturn/coturn) server is a drop-in replacement — just
point the same **TURN server / username / password** fields at your own host.

> Note: credentials are stored encrypted at rest using the Android Keystore, the
> same way SIP account passwords are handled.

---

## 📄 License & Credits

DualCalling is free software, distributed under the **GNU General Public License v3.0**. See [LICENSE](LICENSE) for details.

DualCalling is based on the open-source **IPDial / DialDuo** project by Nazim U. Naeem ([nazimunaeem/IPDial](https://github.com/nazimunaeem/IPDial)). The original copyright notices are retained, and this version contains modifications. Because it is GPLv3 software, any distributed copy must also provide its source code under the same license.

This project also uses [PJSIP](https://www.pjsip.org/), whose license terms apply to the bundled native library.
