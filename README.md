# BrowserEngine

BrowserEngine is an Android browser with a bundled GeckoView engine and a Jetpack Compose Material Design interface, built with Codex and Antigravity.

- **`modern` flavor (Android 8.0+ / API 26+)**: uses the latest **GeckoView Nightly** (`org.mozilla.geckoview:geckoview-nightly:+`) resolved at build time.
- **`legacy` flavor (Android 5.0–7.1 / API 21–25)**: uses **GeckoView Stable 143** (`org.mozilla.geckoview:geckoview:143.0.20251003115653`), the final GeckoView line supporting Android 5–7.

## Browsing

- Open and manage multiple tabs, save **Desktop site** preferences per host and port, use **Find in page** with match highlighting and navigation, and choose an OLED black or white theme.
- Browse the native home screen with Google search, reorderable shortcuts, a full-screen weather view (10-day forecast, sunrise/sunset, U.S. AQI, humidity and pressure), and dynamic news/Wikipedia/Games/Today in History sections.
- View browsing and search history with site favicons, address-bar suggestions, single/multiple file uploads, Android **Open with** (`ACTION_VIEW`) for links/local HTML/media, and a **Default browser** setting.
- Open supported external app and store links (`intent://`, `market://`, `browser_fallback_url`, and specialized app links) with a **"Continue to &lt;App&gt;"** snackbar, or skip the prompt with **Open links in external apps directly** in Settings.
- Use **Incognito Mode** (private GeckoView sessions with no history or persistent browsing data saved).
- Download files to the device’s public `Downloads` folder (with runtime storage permission on Android 5–9, automatic duplicate-name numbering on Android 10+), cancel active downloads, and track speed/ETA, rename, or delete downloaded files.
- Manage first-party and third-party cookies independently, clear cookies, disable the HTTP cache (`Disable website cache`), and enable **Disable Service Workers only on Main Document** so top-level pages load from the network for live connection details.
- Keep bottom-pinned scrollable web chats scrolled to the latest message when the soft keyboard opens.

## Networking and security

- Browse over HTTP/1.1 or HTTP/2. HTTP/3 over QUIC is available as an opt-in setting and is off by default.
- Automatically invalidate GeckoView network state when the active network, DNS/LinkProperties, or VPN changes.
- Inspect the HTTP and TLS versions, cipher suite, key exchange group and remote IP when GeckoView reports them, including across redirects and SPA navigations.
- Use TLS 1.3 with hybrid X25519MLKEM768 key exchange on compatible servers, including over QUIC. The cipher selection in Settings applies to TLS over TCP and automatically caps to TLS 1.2 if all TLS 1.3 suites are disabled.
- View certificate subject, issuer, validity and alternative names. BrowserEngine can show details for certificates rejected by GeckoView and supports temporary certificate exceptions where the engine permits them.

## Media

- Play direct media, HLS and DASH (including local playlists referencing remote segments) with ExoPlayer through Gecko’s network stack. Select audio, video and subtitle tracks with resolution, FPS, codec, sample rate, channels, and bitrate details (auto-selecting the highest quality).
- Configure **Video decoder** and **Audio decoder** (`Auto`, `Force HW`, `Force SW`) with automatic HW-to-SW fallback; these hardware/software decoder options apply only to ExoPlayer playback (not GeckoView web media).
- Use fullscreen video and Picture-in-Picture (`PipActivity`) for both ExoPlayer and cloned web videos (including Shadow DOM videos on `modern`), keeping the browser tab usable simultaneously.

## Build

Use JDK 17 and Android SDK Platform 37. Set `ANDROID_HOME` or configure the SDK path in a local `local.properties` file.

```sh
./gradlew :app:assembleLegacyDebug :app:assembleModernDebug
```

The APKs are generated at `app/build/outputs/apk/legacy/debug/app-legacy-debug.apk` and `app/build/outputs/apk/modern/debug/app-modern-debug.apk`. See the [changelog](CHANGELOG.md) for the release history.

## License

BrowserEngine's original code uses the [MIT License](LICENSE). Third-party components retain their respective licenses.

- GeckoView (`org.mozilla.geckoview:geckoview`) is distributed under the [Mozilla Public License 2.0](https://www.mozilla.org/MPL/2.0/).
- ExoPlayer 2.19.1, including the player control layout adapted from upstream with additional controls, uses the [Apache License 2.0](licenses/Apache-2.0.txt). [ExoPlayer source](https://github.com/google/ExoPlayer/tree/r2.19.1)
- Jetpack Compose and AndroidX also use the [Apache License 2.0](licenses/Apache-2.0.txt). [AndroidX source](https://android.googlesource.com/platform/frameworks/support/)
