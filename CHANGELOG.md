# Changelog

All notable changes to ModaFox are documented here.

---

# v1.0.0

Initial release of **ModaFox** (`org.modafox.browser`), an independent hard fork of [Clint Gecko](https://github.com/jhaiian/ClintGecko) (`v1.0.6-r2`, base commit `143d24c`).

---

## Highlights

- Hard-forked package, namespace, application ID, C++ JNI symbols (`libwebsiteblocker.so`), ProGuard rules, broadcast/intent actions, and built-in WebExtension ID (`modafox@modafox.org`) to `org.modafox.browser`.
- Full ModaFox branding, adaptive vector launcher icon, notification icon, and localized strings across all 12 supported languages.
- Centralized repository, update checker, and legal document URLs in `BrandConfig.kt` pointing to `abidhasansojib/modafox-browser`.
- Removed upstream donation prompts and third-party app promotions while preserving GPLv3 licensing and upstream attribution to Clint Gecko.
- Updated GitHub Actions CI/CD pipelines for ModaFox debug checks, releases, and upstream mirror sync.
