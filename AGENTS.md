# ModaFox (`AGENTS.md`) — Master Hard-Fork Plan, Local Setup & AI Rules

> **App Name:** `ModaFox`
> **Package / Namespace / Application ID:** `org.modafox.browser` *(debug: `org.modafox.browser.debug`)*
> **GitHub Repo:** `https://github.com/abidhasansojib/modafox-browser` *(default branch: `main`)*
> **Upstream Reference Branch:** `upstream` → untouched mirror of `https://github.com/jhaiian/ClintGecko` (`main`), base SHA `143d24c`
> **Design / UX Reference Repo:** `https://github.com/abidhasansojib/onyx-browser` *(visual/UX inspiration only)*
> **Developer Machine:** HP EliteBook 645 G9 — Ryzen 5 Pro, 16 GB RAM, 256 GB NVMe SSD, **CachyOS (Arch Linux)**, testing via **Wireless ADB**
> **Git Identity:** `abidhasansojib` (`abidhasansojib.xz@gmail.com`)
> **License:** **GPLv3** (keep `LICENSE` and `Attribution.md`, preserve upstream copyright headers; replace all Clint Gecko trademarks, logos, banners, screenshots, and donation links)
> **Strategy:** **Controlled Hard Fork on `main` + Untouched `upstream` Reference Branch**

---

## 1. Mandatory Rules for AI Agents (Antigravity / Gemini Argon)

Follow these strictly on every task:

### 1.1 Token Efficiency & Discipline (Zero Garbage Work)
- **Check progress first:** Read Section 2 & the checklist before acting so you never redo completed steps.
- **Plan before editing:** List exact files to create/edit/delete before touching code. No blind trial-and-error loops.
- **Targeted reads only:** Use `grep`/search first and read only the relevant 50–150 line range. Never dump 1,000+ line files unnecessarily.
- **No dead code / placeholder TODOs / speculative abstractions:** Write clean, complete, working code. Delete unused upstream code cleanly instead of commenting it out.
- **Fast iteration builds:** Always use single-ABI debug builds during development:
  - Compile check: `./gradlew compileGithubDebugKotlin`
  - Build & install to phone via Wireless ADB: `./gradlew installGithubDebug -PonlyAbi=arm64-v8a`
  - Only run full multi-ABI + R8 release builds (`assembleGithubRelease`) at release checkpoints.
- **Never commit or push to the `upstream` branch:** All ModaFox work goes on `main` or `feat/*` branches off `main`.
- **Update checkboxes in `AGENTS.md`** as phases finish so future sessions stay synchronized.

### 1.2 Modern Code Standards (Zero Legacy / Outdated Patterns)
Target stack: **Kotlin 2.4.x, AGP 9.5.x, Compose BOM 2026.09, JDK 17, compileSdk 37, minSdk 26 (`0` XML layouts exist in this repo)**:
- **100% Jetpack Compose + Material 3** for all UI:
  - **Strictly forbidden in new code:** XML layouts (`res/layout/*.xml`), `RecyclerView`/`Adapter`, `Fragment`, `ViewBinding`, `AsyncTask`, Material 2 (`androidx.compose.material.*` except `material-icons-extended`), deprecated `Divider` (use `HorizontalDivider`), deprecated `onBackPressed()` (use `BackHandler` / `OnBackPressedDispatcher`), deprecated `systemUiVisibility`.
  - Use Material 3 (`ModalBottomSheet`, `Surface`, `Card`, `NavigationBar`, `TextField`, `IconButton`), `WindowInsets` (`statusBars`, `navigationBars`, `ime`), `LazyColumn`/`LazyVerticalGrid` with stable `key = { ... }`, `remember`, `derivedStateOf`, and immutable state models.
  - Use **Kotlin Coroutines (`Dispatchers.IO` / `lifecycleScope`)** for disk/network/heavy work — never block the main thread.
- **Using `abidhasansojib/onyx-browser` as a reference:**
  - Use it **strictly for visual design, color palettes, Lucide icon aesthetics, spacing, and UX/feature ideas**.
  - **NEVER copy-paste** its legacy WebView or `RecyclerView`/XML adapter code, and **NEVER copy Onyx branding/logos** (this app is **ModaFox**).
  - Translate any inspired UI into clean **Jetpack Compose + Material 3** connected to GeckoView (`ClintWebView`, `MainUiState`, `MainActivity`).
  - If inspecting locally, clone shallowly outside the repo (`git clone --depth 1 https://github.com/abidhasansojib/onyx-browser.git /tmp/onyx-ref`) — never inside the project directory.
  - High-value reference paths in `onyx-browser`: `ui/theme/Color.kt`, `ui/theme/Theme.kt`, `res/drawable/` (Lucide vectors), `ui/menu/MenuBottomSheet.kt`, `ui/tabs/TabSwitcherBottomSheet.kt`, `ui/components/`.

### 1.3 Security & Disk Discipline
- **Never commit** keystores (`*.jks`), `local.properties`, API tokens, or credentials.
- **256 GB SSD rule:** Never install Android Emulator / AVD system images (they waste 10–20 GB each). Always build & test directly on the user's phone via **Wireless ADB**.

---

## 2. Workstation Setup (CachyOS Laptop + Wireless ADB)

When starting on the new CachyOS laptop, **check what is already installed first** (`java -version`, `adb version`, `echo $ANDROID_HOME`, `gh auth status`) before installing anything.

### 2.1 System Packages (CachyOS / Arch)
```bash
sudo pacman -S --needed jdk17-openjdk ccache android-tools github-cli git unzip curl
sudo archlinux-java set java-17-openjdk
```
- `ccache` is auto-detected by `app/build.gradle.kts` to speed up C++ website-blocker rebuilds.
- Default `-Xmx6g` in `gradle.properties` is ideal for 16 GB RAM on CachyOS.

### 2.2 Headless Android SDK Setup (No Emulators — Keeps 256 GB SSD Lean)
Skip if `$ANDROID_HOME` or `~/Android/Sdk` already exists with SDK 37 + NDK `27.2.12479018` + CMake `3.22.1`.
```bash
mkdir -p "$HOME/Android/Sdk/cmdline-tools"
cd /tmp
# Download latest Linux Android command-line tools from developer.android.com/studio#command-line-tools-only
# Unzip into $HOME/Android/Sdk/cmdline-tools/latest

# Add to ~/.bashrc or ~/.zshrc:
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk
export ANDROID_HOME="$HOME/Android/Sdk"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"

# Install ONLY required SDK components (no emulator images)
yes | sdkmanager --licenses
sdkmanager \
  "platform-tools" \
  "platforms;android-37" \
  "build-tools;37.0.0" \
  "ndk;27.2.12479018" \
  "cmake;3.22.1"
```
Create `local.properties` in the repo root (gitignored):
```properties
sdk.dir=/home/<your-linux-user>/Android/Sdk
```

### 2.3 Git & Remotes Setup on Fresh Laptop Clone
```bash
git config --global user.name "abidhasansojib"
git config --global user.email "abidhasansojib.xz@gmail.com"
git config --global rerere.enabled true
gh auth login -h github.com -p https -w -s workflow && gh auth setup-git

# Inside your cloned modafox-browser repo:
git remote add upstream https://github.com/jhaiian/ClintGecko.git
git fetch origin upstream
git checkout -b upstream origin/upstream
git checkout main
```

### 2.4 Wireless ADB Setup & Test Loop
On the Android phone: **Developer Options → Wireless debugging → Pair device with pairing code**.
```bash
# 1. Pair once (use IP:PAIR_PORT and 6-digit code shown on phone)
adb pair <PHONE_IP>:<PAIR_PORT>

# 2. Connect (use IP:CONNECT_PORT shown on Wireless debugging main screen)
adb connect <PHONE_IP>:<CONNECT_PORT>
adb devices

# 3. Fast build, install & launch ModaFox debug on phone (10–30s incremental)
./gradlew installGithubDebug -PonlyAbi=arm64-v8a
adb shell monkey -p org.modafox.browser.debug -c android.intent.category.LAUNCHER 1

# 4. Watch live crashes / logs from ModaFox
adb logcat --pid=$(adb shell pidof -s org.modafox.browser.debug)
```
*(If `app/build/` grows large on the 256 GB SSD, run `./gradlew clean` to reclaim 2–4 GB.)*

---

## 3. Pre-Audited Codebase Facts (Already Verified — Do Not Re-Audit)

- **GitHub Fork Status:** `abidhasansojib/modafox-browser` is already forked with `main` (default) and `upstream` (at `143d24c`).
- **XML Layouts:** `0` (`100%` Jetpack Compose).
- **Hardcoded `com.jhaiian.clint.gecko` in `app/src/`:** `0` occurrences.
- **`FileProvider`:** Already dynamic (`${applicationId}.fileprovider` in Manifest and `$packageName.fileprovider` in Kotlin). Works automatically with `org.modafox.browser`.
- **Localized strings:** `12` `strings.xml` files under `app/src/main/res/values*/`.

---

## Phase 1: Full Hard-Fork Package & Namespace Refactor (`com.jhaiian.clint` → `org.modafox.browser`)

Execute as **one clean atomic commit/PR** on `main` and verify compilation + Wireless ADB launch immediately after.

### 1.1 Source & Package Rename
- [x] Move `app/src/main/java/com/jhaiian/clint/` → `app/src/main/java/org/modafox/browser/` (delete empty `com/jhaiian/`).
- [x] Replace all `package com.jhaiian.clint...` and `import com.jhaiian.clint...` across all `.kt` files with `org.modafox.browser...`.
- [x] Update `settings.gradle.kts`: `rootProject.name = "ModaFox"`.
- [x] Update `app/build.gradle.kts`:
  - `namespace = "org.modafox.browser"`
  - `applicationId = "org.modafox.browser"`
  - Reset `versionCode = 1`, `versionName = "1.0.0"`.

### 1.2 Critical Runtime & Release Landmines (MUST UPDATE ALL 5 — Pre-Audited)
- [x] **1. C++ JNI Symbols (`native/websiteblocker-cpp/src/jni_bridge.cpp`)** — Rename all 8 functions from `Java_com_jhaiian_clint_blocker_engine_WebsiteBlockerNative_*` to `Java_org_modafox_browser_blocker_engine_WebsiteBlockerNative_*`:
  - `nativeCreateBuilder` (L29), `nativeAddText` (L34), `nativeFinalizeBuilder` (L50), `nativeDestroyBuilder` (L70), `nativeLoadDatabase` (L76), `nativeIsBlocked` (L84), `nativeDomainCount` (L93), `nativeUnloadDatabase` (L100).
- [x] **2. ProGuard / R8 Rules (`app/proguard-rules.pro` L1)**:
  - `-keep class com.jhaiian.clint.** { *; }` → `-keep class org.modafox.browser.** { *; }`.
- [x] **3. AndroidManifest Broadcast Actions (`app/src/main/AndroidManifest.xml` L308–309)**:
  - `com.jhaiian.clint.DOWNLOAD_PAUSE` / `DOWNLOAD_RESUME` → `org.modafox.browser.DOWNLOAD_PAUSE` / `DOWNLOAD_RESUME`.
- [x] **4. Hardcoded Intent Action / Tag Constants in Kotlin (5 exact files)**:
  - `browser/video/VideoPlayerSupport.kt` (L41–44: `VIDEO_PLAY`, `VIDEO_PAUSE`, `VIDEO_REWIND`, `VIDEO_FORWARD`)
  - `privacy/IncognitoNotification.kt` (L18: `ACTION_CLOSE_INCOGNITO`)
  - `downloads/DownloadActionReceiver.kt` (L10–12: `ACTION_PAUSE`, `ACTION_RESUME`, `ACTION_CANCEL`)
  - `downloads/DownloadNotificationHelper.kt` (L26–27: `DOWNLOAD_GROUP_KEY`, `COMPLETE_TAG`)
  - `media/MediaPlaybackService.kt` (L294–300: `EXTRA_TAB_ID`, `EXTRA_FOREGROUND`, `ACTION_*`)
- [x] **5. Built-in WebExtension ID (keep all 3 strictly identical!)**:
  - `app/src/main/assets/clint-ext/manifest.json` (L8: `"id": "modafox@modafox.org"`, `"name": "ModaFox Engine Bridge"`)
  - `browser/webview/ClintGecko.kt` (L35: `EXT_ID = "modafox@modafox.org"`)
  - `extensions/ClintExtensions.kt` (L43: `BUILT_IN_ID = "modafox@modafox.org"`)

### 1.3 Phase 1 Verification Gate
- [x] `grep -rn "jhaiian" app/ native/` returns zero code/manifest/JNI references.
- [ ] `./gradlew installGithubDebug -PonlyAbi=arm64-v8a` builds Kotlin + C++ (`libwebsiteblocker.so`), installs via Wireless ADB, and launches cleanly. *(Build & native JNI symbols verified cleanly; Wireless ADB install pending phone connection.)*

---

## Phase 2: Full ModaFox Rebranding & Cleanup

- [x] **Strings (`app/src/main/res/values*/strings.xml` — 12 files):** Set `app_name` → `ModaFox`, `clint_downloader_label` → `ModaFox Downloader`, replace user-facing `"Clint Gecko"` / `"Clint"` strings with `"ModaFox"`.
- [x] **Icons & Assets:** Replace `app/src/main/res/mipmap-*/ic_launcher*` (adaptive foreground/background) with ModaFox icons; remove Clint branding files in `docs/` (`banner.png`, `icon.png`, `icon.jpg`, `screenshots/`).
- [x] **Remove Donation Screen:** Delete `settings/supportclint/` (`SupportClintActivity.kt`, `SupportClintScreen.kt`), remove its `<activity>` in `AndroidManifest.xml`, and remove `SupportClintCard` + wiring from `settings/main/MainSettingsScreen.kt` & `SettingsPanes.kt`.
- [x] **Create `BrandConfig.kt` (`org/modafox/browser/BrandConfig.kt`)** centralizing all ModaFox URLs (`abidhasansojib/modafox-browser`) and wire these 5 files to it:
  1. `update/UpdateChecker.kt` (`STABLE_URL`, `BETA_URL`, GitHub releases URL)
  2. `ui/DocumentViewer.kt` (`PRIVACY_POLICY.md`, `TERMS_OF_SERVICE.md`, `CHANGELOG.md`, `Attribution.md`)
  3. `setup/SetupActivity.kt` (Privacy Policy & ToS URLs)
  4. `settings/about/AboutScreen.kt` (GitHub repo, Contributors; remove upstream Discord/Reddit/Kate/Lucky/ClintBrowser promo links; keep GPLv3 + `jhaiian/ClintGecko` attribution)
  5. `settings/SettingsPanes.kt` (issue report link → `https://github.com/abidhasansojib/modafox-browser/issues/new`)
- [x] **Repo Docs & Sync Log:** Update `README.md`, `CHANGELOG.md`, `PRIVACY_POLICY.md`, `TERMS_OF_SERVICE.md`, `Update/Stable.json`, `Update/Beta.json`, preserve `LICENSE` (GPLv3) + upstream credit in `Attribution.md`, and create `UPSTREAM_SYNC.md` starting at `143d24c (v1.0.6-r2)`.

---

## Phase 3: GitHub Actions CI/CD (GitHub-Hosted `ubuntu-latest`)

Adapt `.github/workflows/` for ModaFox (no external runner needed):
- [x] **`.github/workflows/pr-check.yml`** *(on PRs & pushes to `main`)*: Fast `./gradlew assembleGithubDebug -PonlyAbi=arm64-v8a` reusing `.github/actions/native-cache`.
- [x] **`.github/workflows/build.yml`, `buildarm64.yml`, `build_foss.yml`** *(manual `workflow_dispatch`)*: Rename workflows & artifacts to `ModaFox-*`.
- [x] **`.github/workflows/release.yml`** *(triggers on `v*` tags)*: Builds `assembleGithubRelease`, renames APKs to `ModaFox-<version>-<arch>.apk`, writes SHA-256 checksums, updates `Update/Stable.json` / `Beta.json`, publishes GitHub Release.
  - **Rule:** Never push upstream's `v*` tags to `origin` (always `git fetch upstream main` without `--tags`).
- [x] **`.github/workflows/sync-upstream.yml`** *(manual / weekly)*: Fast-forwards `origin/upstream` from `jhaiian/ClintGecko:main` without touching `main`.
- [ ] **GitHub Secrets configured by user:** `BASE_64_SIGNING_KEY`, `LOCAL_PROPERTIES`, `GIT_USERNAME`, `GIT_EMAIL`, `PERSONAL_GITHUB_TOKEN`.

---

## Phase 4: Upstream Review & Selective Porting Playbook

Whenever `jhaiian/ClintGecko` updates:
```bash
# 1. Update untouched upstream mirror (never push upstream v* tags!)
git fetch upstream main
git checkout upstream
git merge --ff-only upstream/main
git push origin upstream

# 2. List new upstream commits since last review (check UPSTREAM_SYNC.md)
git log <last_reviewed_sha>..upstream --oneline

# 3. Inspect a specific commit and port only what you want into main
git show <commit-sha>
```
1. Branch off `main` (`git checkout main && git checkout -b upstream-port/<topic>`).
2. Port only approved changes into `org.modafox.browser` files (skip unwanted UI/branding changes).
3. Update `last_reviewed_commit` in `UPSTREAM_SYNC.md`.
4. Verify via Wireless ADB (`./gradlew installGithubDebug -PonlyAbi=arm64-v8a`) and merge via PR.

---

## Release Verification Checklist (Before Every `v*` Release)

- [ ] `assembleGithubDebug -PonlyAbi=arm64-v8a` and `assembleGithubRelease` (with R8) succeed cleanly
- [ ] Installs cleanly as `org.modafox.browser` via Wireless ADB (coexists with `com.onyx.browser`)
- [ ] App name is `ModaFox`, icons & About screen are ModaFox branded, zero Clint Gecko links/donations remain
- [ ] Release (R8) APK smoke tests on phone:
  - [ ] Normal + Incognito browsing & tab switching
  - [ ] `@JavascriptInterface` bridges work under R8 (scroll hiding, dark mode, media capture, blob download)
  - [ ] Built-in WebExtension (`modafox@modafox.org`) loads; Firefox `.xpi`/AMO extensions install & open popups
  - [ ] C++ Website Blocker loads `libwebsiteblocker.so` cleanly (`UnsatisfiedLinkError`-free) and blocks a test domain
  - [ ] ADM downloads + `FileProvider` open/share + pause/resume notification actions work
  - [ ] Update Checker fetches `abidhasansojib/modafox-browser` `Update/Stable.json`

---

## Execution Order

1. **Workstation Setup (Section 2):** Verify JDK 17, Android SDK 37 + NDK 27 + CMake 3.22.1, `ccache`, `adb`, Wireless ADB connection.
2. **Phase 1:** Full package/namespace/JNI/ProGuard/Manifest/WebExtension rename (`com.jhaiian.clint` → `org.modafox.browser`) + Wireless ADB debug test.
3. **Phase 2:** Rebrand strings, icons, `BrandConfig.kt`, remove `SupportClint`, update docs/manifests, add `UPSTREAM_SYNC.md`.
4. **Phase 3:** Update `.github/workflows/` (`pr-check.yml`, `release.yml`, `sync-upstream.yml`) + verify CI build on `ubuntu-latest`.
5. **Manual Phase (User-Driven):** Custom ModaFox UI & feature work (100% Compose + Material 3, using `onyx-browser` strictly for visual/UX inspiration).
