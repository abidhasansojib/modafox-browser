<div align="center">
  <img src="docs/assets/logo.svg" width="96" height="96" alt="ModaFox Logo" />
  <h1>ModaFox</h1>
  <p>Privacy-focused Firefox-based Android browser with extension support, media capture, and a built-in download manager.</p>
  <p>
    <a href="https://github.com/abidhasansojib/modafox-browser/releases/latest"><img src="https://img.shields.io/github/v/release/abidhasansojib/modafox-browser?style=flat-square&logo=github&color=F97316&label=Release" alt="Latest Release" /></a>
    <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square" alt="Android 8.0+" />
    <img src="https://img.shields.io/badge/GeckoView-161-FF7139?style=flat-square" alt="GeckoView 161" />
    <a href="LICENSE"><img src="https://img.shields.io/badge/License-GPLv3-blue?style=flat-square" alt="GPLv3" /></a>
  </p>
</div>

ModaFox is an open-source Android web browser built on Mozilla's Gecko engine (GeckoView) with telemetry removed, full Firefox add-on support, multi-part downloads, and webpage media capture.

## Download

Grab the latest signed APK from [GitHub Releases](https://github.com/abidhasansojib/modafox-browser/releases/latest) or add ModaFox to [Obtainium](https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/abidhasansojib/modafox-browser) for automatic updates (Android 8.0+ · `arm64-v8a`, `armeabi-v7a`, `x86_64`, `universal`). Releases include SHA-256 checksums and built-in update checks.

<p>
  <a href="https://github.com/abidhasansojib/modafox-browser/releases/latest"><img src="https://raw.githubusercontent.com/Kunzisoft/Github-badge/main/get-it-on-github.png" alt="Get it on GitHub" height="72" /></a>
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/abidhasansojib/modafox-browser"><img src="https://raw.githubusercontent.com/ImranR98/Obtainium/main/assets/graphics/badge_obtainium.png" alt="Get it on Obtainium" height="72" /></a>
</p>

## Features

- **Privacy & Isolation** — No engine telemetry, studies, or analytics; Enhanced Tracking Protection, Total Cookie Protection, tracking parameter stripping, fingerprinting & WebRTC leak protection, Global Privacy Control, DNS-over-HTTPS, isolated profiles, incognito keyboard, screenshot blocking, and biometric App Lock.
- **Firefox Add-ons** — Install extensions directly from Mozilla Add-ons (AMO) or local `.xpi` files in an isolated extension process with background auto-updates and per-extension incognito control.
- **Fast, Customizable Browsing** — Top or bottom address bar with horizontal tab-swipe, Brave Search default with custom search engines, tab groups, automatic tab suspension, Reader Mode with live typography controls, WebAuthn passkeys, and on-device page translations.
- **Built-in Download Manager** — Multi-part parallel downloader with pause/resume, speed & per-host limiters, scheduling, custom folders, direct APK install, and MEGA link downloads.
- **Media Capture & Playback** — Detects webpage video, audio, subtitle, HLS, and DASH streams for preview or download, plus Picture-in-Picture and background playback with media controls.

## Build from Source

Requires **JDK 17** and Android SDK (`compileSdk 37.2`, `minSdk 26`).

```bash
./gradlew installGithubDebug -PonlyAbi=arm64-v8a
```

Docs: [Architecture](docs/ARCHITECTURE.md) · [Features](docs/FEATURES.md) · [Development](docs/DEVELOPMENT.md) · [Changelog](CHANGELOG.md)

## License & Attribution

Licensed under [GPLv3](LICENSE). Forked from [Clint Gecko](https://github.com/jhaiian/ClintGecko) (`v1.0.6-r2`, commit `143d24c`). See [Attribution.md](Attribution.md).
