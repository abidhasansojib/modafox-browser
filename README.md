<div align="center">
  <img src="docs/assets/logo.svg" width="96" height="96" alt="ModaFox Logo" />
  <h1>ModaFox</h1>
  <p>Privacy-focused Android browser powered by Mozilla GeckoView and Jetpack Compose.</p>
  <p>
    <a href="https://github.com/abidhasansojib/modafox-browser/releases"><img src="https://img.shields.io/badge/Releases-GitHub-F97316?style=flat-square&logo=github&logoColor=white" alt="GitHub Releases" /></a>
    <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square" alt="Android 8.0+" />
    <img src="https://img.shields.io/badge/GeckoView-160-FF7139?style=flat-square" alt="GeckoView 160" />
    <a href="LICENSE"><img src="https://img.shields.io/badge/License-GPLv3-blue?style=flat-square" alt="GPLv3" /></a>
  </p>
</div>

## Features

- **Privacy & Isolation** — No engine telemetry or studies, Enhanced Tracking Protection, Total Cookie Protection, tracking parameter stripping, DNS-over-HTTPS, isolated profiles, and biometric App Lock.
- **Firefox Add-ons** — Install extensions from AMO or `.xpi` files in an isolated extension process with per-extension incognito control.
- **Pure Compose UI** — 100% Jetpack Compose & Material 3, top or bottom address bar, tab groups, tab suspension, Reader Mode, and on-device translations.
- **Downloads & Media** — Multi-part download manager with scheduling and MEGA support, plus video/HLS/DASH capture with PiP and background playback.

## Build

Requires **JDK 17** and Android SDK (`compileSdk 37.2`, `minSdk 26`).

```bash
./gradlew installGithubDebug -PonlyAbi=arm64-v8a
```

Docs: [Architecture](docs/ARCHITECTURE.md) · [Features](docs/FEATURES.md) · [Development](docs/DEVELOPMENT.md) · [Changelog](CHANGELOG.md)

## License & Attribution

Licensed under [GPLv3](LICENSE). Forked from [Clint Gecko](https://github.com/jhaiian/ClintGecko) (`v1.0.6-r2`, commit `143d24c`). See [Attribution.md](Attribution.md).
