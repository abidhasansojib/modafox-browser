# Privacy Policy

*Last updated: December 3, 2026*

ModaFox is an open-source Android browser (`org.modafox.browser`). It does not collect, store, sell, or transmit your personal data to the developer. There are no analytics SDKs, advertising libraries, crash-reporting servers, or backend services.

## 1. Engine & Telemetry

ModaFox renders pages with Mozilla **GeckoView** (MPL 2.0). ModaFox is an independent project and is not affiliated with or endorsed by Mozilla.

- **Disabled by ModaFox:** Engine telemetry, health reports, usage pings, Mozilla crash auto-submission, Normandy/Shield studies, captive portal checks, and remote debugging.
- **Engine defaults:** Features managed internally by GeckoView (such as Enhanced Tracking Protection list updates or Safe Browsing if enabled by the engine) may contact Mozilla's servers directly. Your IP address is visible to Mozilla for those requests; ModaFox adds no account or tracking identifiers.
- **`about:config`:** Disabled by default. Enabling it in Settings lets you modify raw engine preferences, including privacy defaults.

## 2. Local Browsing Data

All browsing data stays on your device:

- **Stored locally:** History, bookmarks, cookies, site storage, cache, tabs, tab groups, pinned tabs, recently closed tabs (last 25), saved profiles, search history, Find-in-Page history, preferences, and local crash logs.
- **Incognito mode:** Uses GeckoView private sessions. Cookies, cache, history, recently closed tabs, and Find-in-Page entries from incognito tabs are not persisted to disk. Downloads started in incognito tabs still save files to device storage unless disabled in settings.
- **Deletion:** You can clear selected data by time range via **Delete Browsing Data**, enable **Clear data on exit**, or clear app storage in Android Settings.

## 3. Privacy & Device Protection

All built-in privacy features operate locally on your device:

- **Tracking & Cookies:** Enhanced Tracking Protection (Standard, Strict, or Off), per-site exceptions, Total Cookie Protection / third-party cookie blocking, tracking parameter stripping (`utm_*`, `fbclid`, etc.), fingerprinting protection, Global Privacy Control, Do Not Track, and WebRTC leak protection.
- **Device Protections:** Biometric/device-credential **App Lock** (verified exclusively by Android; ModaFox never sees biometrics or PINs), screenshot blocking, incognito keyboard hint, optional clipboard auto-clear, and strict certificate checking.
- **Autofill & Passkeys:** WebAuthn passkeys and autofill delegate directly to Android Credential Manager and your system autofill provider.
- **Clipboard:** ModaFox checks whether text exists on the clipboard to show Paste actions and reads clipboard content only when you explicitly tap Paste.

## 4. Network Requests to Third-Party Services

ModaFox only makes network requests required by features you use or enable:

- **Websites you visit:** Receive standard web requests, site permissions you grant (camera, microphone, location, notifications, local network, storage, etc.), and any data you submit.
- **Search & Suggestions:** Queries and suggestion text are sent to your active search engine (Brave Search by default, or any built-in/custom engine you select). Search suggestions can be toggled off in Settings.
- **Favicons:** Fallback favicons may be requested from DuckDuckGo or Google's public favicon services when a site does not provide one locally.
- **Secure DNS (DoH):** Disabled by default. When enabled, DNS queries go to your chosen provider (Cloudflare, Google, Quad9, or a custom DoH URL) instead of your ISP. App-level requests (such as update checks) may still use the system resolver.
- **On-Device Translations:** Language models are downloaded from Mozilla when needed. Page translation itself runs locally on your device.
- **Firefox Extensions:** Installing add-ons from Mozilla Add-ons (AMO), checking for add-on updates, or running installed extensions contacts AMO or third-party servers controlled by extension authors. Extensions are third-party software governed by their own privacy policies.
- **Downloads & Media:**
  - **MEGA downloads** connect directly to MEGA's servers.
  - **Third-party download managers** receive the download URL along with site cookies, User-Agent, and Referer when you choose to hand off a download.
  - **Media Capture** inspects webpage media streams locally; on YouTube pages it can optionally hand off the page URL to YTDLnis if installed.
- **Update Checks (`github` flavor only):** Periodically fetches `Update/Stable.json` or `Update/Beta.json` from GitHub to check for new ModaFox releases and downloads release APKs from GitHub Releases only when you choose to update.
- **Custom Tabs:** Apps that open links in ModaFox via Android Custom Tabs know the URL they passed to the browser.

## 5. Permissions

ModaFox requests Android permissions only for the features that require them: internet/network state (browsing and downloads), notifications (downloads, media playback, incognito close, and site notifications you allow), storage/SAF folder access (saving and opening downloads), camera/microphone/location (only when you approve a website request), biometric prompt (only if App Lock is enabled), and install-packages permission (only when installing downloaded APKs or app updates).

## 6. Children's Privacy

ModaFox has no accounts, sign-ins, or server-side data collection and does not knowingly collect personal information from anyone, including children under 13.

## 7. Changes & Contact

Updates to this policy are published in this repository ([abidhasansojib/modafox-browser](https://github.com/abidhasansojib/modafox-browser)).

- **Email:** `abidhasansojib.xz@gmail.com`
- **Issues:** https://github.com/abidhasansojib/modafox-browser/issues
