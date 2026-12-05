# Project Tracker

Milestones, active priorities, and release verification checklist.

## Completed Milestones

- [x] **Hard Fork & Package Migration:** Migrated package, namespace, `applicationId`, ProGuard rules, intent/broadcast actions, and built-in WebExtension (`modafox@modafox.org`) to `org.modafox.browser`.
- [x] **Rebranding & Legal Setup:** Updated all 12 localized `strings.xml` files, adaptive launcher icons, centralized `BrandConfig.kt`, removed upstream donations/promos, and aligned license/attribution docs.
- [x] **CI/CD Pipelines:** Configured `pr-check.yml`, `release.yml` (tag push or `workflow_dispatch`, SemVer-derived `versionCode`, `app/build.gradle.kts` sync, auto/manual `CHANGELOG.md`, and SHA-256 checksums), and `sync-upstream.yml` on GitHub-hosted runners.
- [x] **UI Redesign & Bloat Removal:** Redesigned onboarding, home shortcuts, browser menu, tab switcher, 2×2 tab group folders, and unified Downloads screen (including direct APK install); removed C++ Website Blocker/NDK, Backup & Restore, Parental Controls, Split bar, Popup menu, LongShot, Data Saver, Performance Boost, and legacy view dependencies.
- [x] **Core Engine & Feature Upgrades:** Added Tab Suspension, isolated WebExtension process + auto-updates, upgraded on-device Translations, Reader Mode live controls, WebAuthn passkeys (Credential Manager) + Autofill, native Gecko Web Notifications, Web Share/folder uploads/runtime permissions, Brave default search + matched suggestions, Baseline ProfileInstaller, and SHA-256 update verification.

## Active Priorities

- [ ] **First Public Release (`v1.0.0`):** Push `main`, complete the release checklist below on a physical device, and tag `v1.0.0`.
- [ ] **UI/UX Refinement:** Iterative Compose/Material 3 polish across browsing, tabs, and settings.
- [ ] **Upstream Monitoring:** Periodically review `jhaiian/ClintGecko` via [UPSTREAM_SYNC.md](UPSTREAM_SYNC.md) for GeckoView updates and bug fixes.

## Release Verification Checklist

Run before every `v*` tag:

- [ ] `./gradlew assembleGithubDebug -PonlyAbi=arm64-v8a` and `./gradlew assembleGithubRelease` (R8 enabled) succeed cleanly.
- [ ] Release APK installs as `org.modafox.browser` via ADB and coexists with `org.modafox.browser.debug`.
- [ ] Branding check: ModaFox name, icons, and About links are accurate; no Clint Gecko links or donation UI remain.
- [ ] **Release (R8) smoke tests on physical device:**
  - [ ] Normal/Incognito browsing, tab switching, 2×2 Tab Groups, and Tab Suspension/resume.
  - [ ] `@JavascriptInterface` bridges work under R8 (scroll hiding, reader mode, media capture, blob downloads, image hit-testing).
  - [ ] Built-in WebExtension (`modafox@modafox.org`) loads; AMO / `.xpi` extensions install, open popups, and recover after process crash.
  - [ ] Reader Mode extraction and live appearance controls work.
  - [ ] On-device Translations bar, language swap, and model download work.
  - [ ] WebAuthn passkeys/Autofill and native Web Notifications work.
  - [ ] Downloads (unified list), pause/resume/cancel notifications, direct APK install, and `FileProvider` open/share work.
  - [ ] Update Checker fetches `Update/Stable.json` and validates HTTP status and SHA-256.
