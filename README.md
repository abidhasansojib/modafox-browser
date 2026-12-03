# ModaFox

Open-source Android web browser powered by Mozilla GeckoView and built with Jetpack Compose and Material 3.

- **Package ID:** `org.modafox.browser`
- **Minimum Android:** Android 8.0 (API 26)
- **License:** [GPLv3](LICENSE)

## Features

- **GeckoView Engine:** Mozilla GeckoView with engine telemetry, studies, and captive portal checks disabled.
- **Firefox Extensions:** Install add-ons from Mozilla Add-ons (AMO) or local `.xpi` files, with isolated extension processes, per-extension incognito control, and background updates.
- **Tabs & Organization:** Normal and incognito tabs, 2×2 preview tab groups, tab suspension for inactive tabs, and recently closed tabs.
- **Reader Mode & Translations:** Built-in Reader Mode with live typography controls, plus on-device page translation via GeckoView.
- **Download Manager:** Multi-part downloads with pause/resume, speed limits, scheduling, custom folders, MEGA links, and direct APK installs.
- **Media Capture & Playback:** Webpage video/audio/HLS/DASH stream detection, Media3 muxing, background playback with media notifications, and Picture-in-Picture player.
- **Privacy & Security:** Enhanced Tracking Protection, Total Cookie Protection, tracking parameter stripping, Global Privacy Control, DNS-over-HTTPS, biometric App Lock, screenshot blocking, and isolated profiles.
- **Web Platform Support:** Android 14+ WebAuthn passkeys and Autofill integration, native Web Notifications, and Web Share.

## Building

Requires **JDK 17** and Android SDK (`platforms;android-37`, `build-tools;37.0.0`).

```bash
# Fast single-ABI debug build
./gradlew assembleGithubDebug -PonlyAbi=arm64-v8a

# Install debug build over ADB
./gradlew installGithubDebug -PonlyAbi=arm64-v8a
```

See [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md) for full setup, Wireless ADB workflow, and release builds.

## Documentation

- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) — Engine, Compose UI, WebExtension bridge, and package structure.
- [docs/FEATURES.md](docs/FEATURES.md) — Feature specifications and removed upstream components.
- [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md) — Local setup, ADB workflow, CI/CD, and upstream porting.
- [docs/PROJECT_TRACKER.md](docs/PROJECT_TRACKER.md) — Milestones, roadmap, and release checklist.
- [Contributing.md](Contributing.md) — Reporting issues, pull requests, and translations.

## License & Attribution

ModaFox is licensed under the [GNU General Public License v3.0](LICENSE).

Forked from [Clint Gecko](https://github.com/jhaiian/ClintGecko) (`v1.0.6-r2`, commit `143d24c`). See [Attribution.md](Attribution.md) for upstream and third-party notices.
