<div align="center">
  <img src="docs/assets/logo.svg" width="112" height="112" alt="ModaFox Logo" />
  <h1>ModaFox</h1>
  <p>
    <strong>Privacy-focused Android browser powered by Mozilla GeckoView and Jetpack Compose.</strong>
  </p>
  <p>
    <a href="https://github.com/abidhasansojib/modafox-browser/releases"><img src="https://img.shields.io/badge/Releases-GitHub-F97316?style=flat-square&logo=github&logoColor=white" alt="GitHub Releases" /></a>
    <img src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android 8.0+" />
    <img src="https://img.shields.io/badge/Engine-GeckoView%20160-FF7139?style=flat-square&logo=firefox&logoColor=white" alt="GeckoView 160" />
    <img src="https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
    <a href="LICENSE"><img src="https://img.shields.io/badge/License-GPLv3-blue?style=flat-square" alt="GPLv3 License" /></a>
  </p>
  <p>
    <a href="https://github.com/abidhasansojib/modafox-browser/releases">Download APK</a> •
    <a href="#features">Features</a> •
    <a href="#building">Build</a> •
    <a href="#documentation">Docs</a> •
    <a href="https://github.com/abidhasansojib/modafox-browser/issues/new">Report Issue</a>
  </p>
</div>

---

**ModaFox** (`org.modafox.browser`) is a pure-Kotlin Android browser combining a hardened Mozilla GeckoView runtime with a 100% Jetpack Compose Material 3 interface, full Firefox extension support, and built-in media and download tools.

## Features

- **Hardened GeckoView Engine:** Mozilla GeckoView `160` with telemetry, studies, and captive portal checks disabled, paired with Enhanced Tracking Protection, Total Cookie Protection, tracking parameter stripping, Global Privacy Control, and DNS-over-HTTPS.
- **Privacy & Profiles:** Biometric App Lock, screenshot protection, incognito keyboard enforcement, granular browsing data cleaner, and isolated browsing profiles.
- **Firefox Extensions:** Install add-ons from Mozilla Add-ons (AMO) or local `.xpi` files in an isolated extension process with per-extension incognito control and automatic background updates.
- **Pure Compose Experience:** Zero XML layouts, dynamic Material You theming, top or bottom address bar placement, customizable homepage tiles, privacy-safe clipboard suggestion card, 2×2 preview tab groups, inactive tab suspension, Reader Mode, and on-device page translations.
- **Built-in Download Manager:** Multi-part parallel downloader with pause/resume, scheduling, speed and per-host limits, custom SAF folders, MEGA link downloads, and direct APK installation.
- **Media Capture & Playback:** Webpage video, audio, and HLS/DASH stream detection with Media3 muxing, floating & fullscreen player controls, background playback notifications, and Picture-in-Picture.
- **Web Platform:** Android 14+ Credential Manager WebAuthn passkeys and autofill, native web notifications, and Web Share integration.

## Building

Requires **JDK 17** and Android SDK (`compileSdk 37.2`, `minSdk 26`, pure Kotlin/Java — no NDK or C++ required).

```bash
# Single-ABI debug build
./gradlew assembleGithubDebug -PonlyAbi=arm64-v8a

# Install debug build over ADB
./gradlew installGithubDebug -PonlyAbi=arm64-v8a

# FOSS flavor build (no GitHub self-updater)
./gradlew assembleFossDebug -PonlyAbi=arm64-v8a
```

See [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md) for local toolchain setup, Wireless ADB workflow, and signed release builds.

## Documentation

| Document | Description |
| --- | --- |
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | Stack, build flavors, GeckoView & WebExtension bridge, package map, and R8 invariants. |
| [docs/FEATURES.md](docs/FEATURES.md) | Implemented features and intentionally removed upstream components. |
| [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md) | Local setup, ADB workflow, CI/CD pipelines, and upstream porting guide. |
| [docs/PROJECT_TRACKER.md](docs/PROJECT_TRACKER.md) | Completed milestones, roadmap, and release checklist. |
| [CHANGELOG.md](CHANGELOG.md) | Release history and notable changes. |
| [Contributing.md](Contributing.md) | Reporting issues, pull requests, and localization. |

## License & Attribution

ModaFox is free software licensed under the [GNU General Public License v3.0](LICENSE).  
Forked from [Clint Gecko](https://github.com/jhaiian/ClintGecko) (`v1.0.6-r2`, commit `143d24c`). See [Attribution.md](Attribution.md), [PRIVACY_POLICY.md](PRIVACY_POLICY.md), and [TERMS_OF_SERVICE.md](TERMS_OF_SERVICE.md) for third-party notices and policies.
