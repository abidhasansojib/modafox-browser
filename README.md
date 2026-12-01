<div align="center">

# ModaFox

**Fast, Private, Gecko-Powered Android Browser**

Open-source Firefox/GeckoView-based Android browser with a built-in Advanced Download Manager (ADM), Media Capture, Firefox extension support, and Material 3 customization.

[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-orange.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/Platform-Android%208.0%2B-orange.svg)](https://developer.android.com)
[![Releases](https://img.shields.io/github/v/release/abidhasansojib/modafox-browser?color=orange)](https://github.com/abidhasansojib/modafox-browser/releases)
[![Open Source](https://img.shields.io/badge/Open%20Source-Yes-orange.svg)](https://github.com/abidhasansojib/modafox-browser)

</div>

---

## About ModaFox

ModaFox (`org.modafox.browser`) is a privacy-focused, open-source Android web browser powered by Mozilla's **GeckoView** engine and built 100% with **Jetpack Compose** and **Material 3**.

- **Zero telemetry & zero backend:** GeckoView/Mozilla telemetry, studies, and captive portal probes are opted out. ModaFox has no analytics, crash servers, or tracking SDKs.
- **Independent hard fork:** Forked from [Clint Gecko](https://github.com/jhaiian/ClintGecko) (`v1.0.6-r2`, commit `143d24c`) under GPLv3, with independent ModaFox branding, package ID (`org.modafox.browser`), and roadmap.

## Key Features

- **Gecko Engine:** Powered by Mozilla GeckoView with telemetry opted out.
- **Firefox Extensions:** Install add-ons from Mozilla Add-ons (AMO) or local `.xpi` files, with per-extension incognito control and popup/options support.
- **Advanced Download Manager (ADM):** Multi-threaded/multi-part downloads, pause/resume, scheduler, speed limiter, custom download folders, and MEGA link downloads.
- **Media Capture & Background Playback:** Detect video, audio, subtitle, HLS/M3U8, and DASH streams on webpages; keep audio/video playing in the background with media notification controls and built-in PiP video player.
- **Privacy & Security:** Enhanced Tracking Protection, query parameter stripping, fingerprinting protection, Global Privacy Control, WebRTC protection, DNS-over-HTTPS, biometric/screen App Lock, screenshot blocking, incognito keyboard, and isolated Incognito sessions.
- **Native C++ Website Blocker:** Fast domain-level category filter lists plus custom domain blocking.
- **Profiles & Encrypted Backups:** Multiple isolated profiles and Argon2id + AES-256-GCM encrypted local backups.
- **Material 3 & Deep Customization:** Dynamic Material You theming, 50+ accent colors, 5 surface intensities, custom theme editor, and customizable toolbars.

## Building from Source

Requirements: **JDK 17**, Android SDK (`compileSdk 37.2`, `build-tools 37.0.0`, `ndk 27.2.12479018`, `cmake 3.22.1`), and optionally `ccache`.

```bash
# Fast single-ABI debug build
./gradlew assembleGithubDebug -PonlyAbi=arm64-v8a

# Install debug build over ADB
./gradlew installGithubDebug -PonlyAbi=arm64-v8a
```

## License & Attribution

ModaFox is licensed under the **GNU General Public License v3.0 (GPLv3)** — see [LICENSE](LICENSE).

ModaFox is forked from [Clint Gecko](https://github.com/jhaiian/ClintGecko) by [@jhaiian](https://github.com/jhaiian) (GPLv3). See [Attribution.md](Attribution.md) for full upstream and third-party library credits.
