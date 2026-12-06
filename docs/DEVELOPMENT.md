# Development Guide

Local environment setup, Wireless ADB testing, CI/CD, and upstream porting.

## 1. Local Setup (Linux / Arch / CachyOS)

Verify existing tools first: `java -version`, `adb version`, `echo $ANDROID_HOME`, `gh auth status`.

### System Packages
```bash
sudo pacman -S --needed jdk17-openjdk android-tools github-cli git unzip curl
sudo archlinux-java set java-17-openjdk
```

### Lean Android SDK (No Emulators or NDK)
ModaFox has no native C++ build and is tested on physical devices over ADB. Only platform tools, SDK 37, and build-tools are needed:

```bash
# Extract Android command-line tools into $HOME/Android/Sdk/cmdline-tools/latest
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk
export ANDROID_HOME="$HOME/Android/Sdk"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"

yes | sdkmanager --licenses
sdkmanager "platform-tools" "platforms;android-37" "build-tools;37.0.0"
```

Create `local.properties` in the repo root (gitignored):
```properties
sdk.dir=/home/<user>/Android/Sdk
```

For local signed release builds, optionally add:
```properties
signingConfig.storeFile=app/release_keystore.jks
signingConfig.storePassword=<password>
signingConfig.keyAlias=<alias>
signingConfig.keyPassword=<password>
```

### Git Remotes
```bash
git remote add upstream https://github.com/jhaiian/ClintGecko.git
git fetch origin upstream
git checkout -b upstream origin/upstream
git checkout main
```

## 2. Build & Wireless ADB Loop

Enable **Developer Options → Wireless debugging** on the phone:

```bash
# Pair once, then connect
adb pair <PHONE_IP>:<PAIR_PORT>
adb connect <PHONE_IP>:<CONNECT_PORT>

# Fast Kotlin compile check
./gradlew compileGithubDebugKotlin

# Build, install, and launch single-ABI debug APK
./gradlew installGithubDebug -PonlyAbi=arm64-v8a
adb shell monkey -p org.modafox.browser.debug -c android.intent.category.LAUNCHER 1

# Stream live logs
adb logcat --pid=$(adb shell pidof -s org.modafox.browser.debug)
```

Run `./gradlew clean` if `app/build/` grows large on disk.

## 3. CI/CD Workflows

All workflows run on GitHub-hosted `ubuntu-latest` with JDK 17:

| Workflow | Trigger | Purpose |
| --- | --- | --- |
| `.github/workflows/pr-check.yml` | PRs & pushes to `main` (ignores `**.md`, `Update/**`) | Builds `arm64-v8a` debug APK. |
| `.github/workflows/release.yml` | Push of `v*` tags or manual `workflow_dispatch` (`patch`/`minor`/`major`/`beta` or explicit version) | Derives SemVer `versionCode`, builds signed release APKs, syncs `app/build.gradle.kts`, updates `Update/Stable.json` or `Beta.json`, uses manual `CHANGELOG.md` sections or auto-generates them from Conventional Commits, and publishes a GitHub Release. |
| `.github/workflows/sync-upstream.yml` | Manual / weekly | Fast-forwards `origin/upstream` from `jhaiian/ClintGecko:main`. |

Required repository secrets for releases: `BASE_64_SIGNING_KEY`, `LOCAL_PROPERTIES`, `GIT_USERNAME`, `GIT_EMAIL`, `PERSONAL_GITHUB_TOKEN`.

Release `versionCode` is derived deterministically from SemVer: `MAJOR * 1_000_000 + MINOR * 10_000 + PATCH * 100 + offset` (`offset = 99` for stable, `1..98` for `-betaN`). If `CHANGELOG.md` already contains a `# vX.Y.Z` section, `release.yml` uses it verbatim; otherwise it groups `feat:`, `fix:`, and `perf:` commits since the previous tag and commits the new section back to `main`.

## 4. Upstream Selective Porting

`main` is independent; `upstream` mirrors `jhaiian/ClintGecko:main` untouched.

```bash
# 1. Update upstream mirror (never fetch or push upstream v* tags)
git fetch upstream main
git checkout upstream
git merge --ff-only upstream/main
git push origin upstream

# 2. Review commits since last_reviewed_commit in docs/UPSTREAM_SYNC.md
git log <last_reviewed_sha>..upstream --oneline
git show <commit-sha>
```

1. Create a branch off `main`: `git checkout main && git checkout -b upstream-port/<topic>`.
2. Port only desired fixes or engine updates into `org.modafox.browser` (skip removed features listed in [FEATURES.md](FEATURES.md#intentionally-removed-upstream-features)).
3. Record the decision and updated SHA in [UPSTREAM_SYNC.md](UPSTREAM_SYNC.md).
4. Verify via ADB and merge into `main`.

## 5. GeckoView Updates

- Always pin the **stable** channel artifact (`org.mozilla.geckoview:geckoview` from `https://maven.mozilla.org/maven2/`), never `geckoview-beta` or `geckoview-nightly`.
- Before bumping GeckoView, review the official [GeckoView API Changelog](https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/doc-files/CHANGELOG) for the target version's breaking changes, deprecations, and API updates, and update ModaFox callers/delegates accordingly.
