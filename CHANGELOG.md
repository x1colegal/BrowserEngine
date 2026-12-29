# Changelog

## 7.1

- Allow going to the home screen (`onUserLeaveHint` / `onPictureInPictureRequested`) to automatically enter PiP whenever a video (embedded ExoPlayer or web video) is playing, not only when the video is in fullscreen.
- Always use GeckoView 163's cloned `PipActivity` (keeping the app in Recents) when `SYSTEM_ALERT_WINDOW` ("Display over other apps") is enabled. Require overlay permission for PiP on API 29+: whenever disabled, do not open PiP and show an `AlertDialog` explaining it with a step-by-step tutorial and **Cancel** / **Go to Settings** buttons.
- Launch cloned `PipActivity` directly from `PlatformPip`'s `onEnter` callback instead of waiting for Compose `LaunchedEffect`.
- Inject `video.js` / `video.css` in all frames (`all_frames: true`, extension `1.35`), track the active video iframe across frames via `inspect.js` (`iframe_video_state` / `broadcast_pip`), forward the iframe video's real aspect ratio, remove the `origMediaPause` call on PiP exit, and strengthen PiP CSS rules so nested players hide outer page elements and overlays.

## 7.0

- Fix native HTTP error screen falsely replacing HTTP error pages that have content: wait until `document.readyState === "complete"` and only treat the response as empty when `document.body` has no child elements and no text (`textContent` / `innerText`).
- Prevent `lastOriginReports` fallback in `inspect.js` from leaking a stale `statusCode` from an earlier request on the same origin.

## 6.12

- Fix `onExternalResponse` `Content-Disposition` check to match only the disposition type (before `;`) instead of searching the entire header string, preventing filenames containing the word `attachment` from being forced into download instead of opening in ExoPlayer.

## 6.11

- Fix switching videos in the same tab so `VideoPlayer` only reuses an active PiP `ExoPlayer` when the media URI matches; otherwise stops the old PiP session and loads the new video (also keys standalone `VideoPlayer` by `media`).
- Treat `onExternalResponse` media responses with `Content-Disposition: attachment` (case-insensitive) or `application/octet-stream` / `application/force-download` as downloads instead of hijacking them into ExoPlayer.
- Handle `TARGET_WINDOW_NEW` dynamically: allow user-gestured redirects to open in a new tab, fall back to same-tab navigation for async popups within a user-initiated flow, and only intercept `.m3u8`/`.mpd` playlists in `onLoadRequest` so `onExternalResponse` can inspect `Content-Disposition` for downloadable video files.

## 6.10

- Reuse saved HTTP Authentication credentials from the page/host (`http_auth` prefs) as a `Basic` `Authorization` header in `GeckoMediaDataSource`, allowing ExoPlayer to play videos opened from HTTP-Auth-protected pages.
- Prompt for HTTP Authentication credentials via the existing `pendingHttpAuth` dialog when opening a direct media file that returns HTTP `401`, then automatically retry playback once signed in.
- Key `onAuthPrompt` saved credentials by `prompt.authOptions.uri`'s host when available so auth prompts for embedded/media origins match properly.
- Add native Compose dialogs for website `alert()`, `confirm()`, and `prompt()` (`onAlertPrompt`, `onButtonPrompt`, `onTextPrompt`) alongside existing single/multi-select list dialogs (`onChoicePrompt`).

## 6.9

- Keep the shared `ExoPlayer` alive in `PipActivity` when opening or switching tabs instead of calling `player.release()` in `VideoPlayer`'s `onDispose`, and reattach the existing PiP player when returning to the tab (`PipSessionHost.exoDetachedFromMain`). Only release it in `PipActivity.onDestroy()` if detached from the main tab.

## 6.8

- Do not pause the shared `ExoPlayer` in `MainActivity.onStop()` when `PipActivity` is actively playing it in PiP.
- Remove leftover `PipSessionHost.closePip?.invoke()` calls in `pipPlayerListener` so pressing Play in the app or PiP controls keeps playing inside PiP instead of closing it.

## 6.7

- Auto-recover from ExoPlayer errors (including `ERROR_CODE_BEHIND_LIVE_WINDOW` and transient network/HTTP errors) with backoff instead of immediately showing an error screen, disable `Range` headers for `.m3u8`/`.ts` requests, and retry HTTP `400` media requests without `Range` in `GeckoMediaDataSource`.
- Reuse the active `ExoPlayer` instance directly in `PipActivity` instead of creating a second player, preserving exact frame, tracks, and live/DVR position across PiP enter/exit with zero re-buffering.
- Keep `PlayerControlView` controls and the tracks dialog accessible on the main player view while ExoPlayer is playing in PiP (without stealing the PiP video surface).
- Prevent stretching the last frame during player reset/recovery (`keep_content_on_player_reset="false"`, `shutter_background_color="#000000"`, `resize_mode="fit"`).
- Reword `"No Encryption HTTP Connection"` to `"Unencrypted HTTP connection"`.

## 6.6

- Reset `pullRefreshing` and `webPullState` (`snapTo(0f)`) when switching tabs, navigating to another URL, or returning home while a page reload is still in progress.

## 6.5

- Wrap GeckoView 164+'s `mPictureInPictureHandler` in a `BundleEventListener` proxy that supplies an empty `videoDetails` bundle when missing on `GeckoView:PictureInPicture:Launch`/`Resize`, fixing the `PictureInPictureController$VideoDetails` crash while keeping `PlatformPip` / `PipActivity` working on sites like `famelack.com`.
- Always install `video.js`'s `requestPictureInPicture` hook even when GeckoView exposes a native `HTMLVideoElement.prototype.requestPictureInPicture`.
- Fix ExoPlayer PiP close via **X** or **Expand** (`PipActivity.kt` / `PipSessionHost`) so it restores position and playback state instead of returning paused, and clear `embeddedMedia` on page reload (`onPageStart`).
- Keep `media-intercept.js` scoped to standalone media documents (`open_media_document` with `hls.js` `blob:` -> `.m3u8`/`.mpd` resolution) without overlaying inline page `<video>` players.

## 6.4

- Preserve the current page URL, title, thumbnail, and navigation history when a link triggers an external download (such as a GitHub `.zip`), preventing refresh from re-downloading the file.
- Support `data:` and `blob:` URL downloads in `onExternalResponse` and `BrowserDownloads` (fixing Owncast `/admin` viewers chart PNG download).

## 6.3

- Enable edge-to-edge (`WindowCompat.setDecorFitsSystemWindows(window, false)`) on Android 14 and older so `WindowInsets.ime` and `WindowInsets.imeAnimationTarget` are dispatched to Compose, fixing IME settle animations and auto-closing address bar history when the keyboard is dismissed.

## 6.2

- Point `API_BASE` in `BrowserHomeApi.kt` to `https://api.browserengine.x1co.com.br`.

## 6.1

- Disable `security.tls.client_hello.send_p384_keyshare` in `geckoview.yaml` so GeckoView 164+ keeps `X25519MLKEM768` first and falls back to `X25519` instead of `P-384` on servers without post-quantum key exchange.

## 6.0

- Unpin oversized `position: sticky` headers while a focused input inside them would otherwise remain below the soft keyboard (e.g. `hdrtorrent.com` mobile search), restoring `sticky` positioning on blur/close.

## 5.12

- Keep fixed bottom controls and focused inputs above the soft keyboard using settled IME viewport padding (`tween(240)`), throttled `scrollIntoView` re-sync on resize/return, and a portrait-keyboard `@media (orientation: landscape)` guard so sites like `famelack.com` do not falsely trigger rotate-device overlays.
- Add the `connection_info_start` server experiment (dependent on `pull_to_refresh`) to place the connection info icon at the start of the address bar with vertically centered URL text metrics, and reduce the address bar pill height to `40.dp`.
- Run `page.js` across `all_frames` and forward `pull_state` from subframes (`<iframe>`s such as Chatango) and Shadow DOM scroll containers so swiping down inside embedded chats scrolls instead of triggering pull-to-refresh.

## 5.11

- Make incognito mode per-tab: toggling incognito switches the current tab in-place (reloading the current page in private/normal mode without closing or creating tabs), while new tabs and popups inherit the active tab's incognito state.

## 5.10

- Prevent the basic/legacy start screen (`Old Home`) from flashing when opening popup/`target="_blank"` links before `onPageStart` fires.

## 5.9

- Read `BrowserEngine/<version>` in `User-Agent` from `AndroidManifest.xml` (`manifestVersionName`) instead of `BuildConfig.VERSION_NAME`, and report the real `Build.VERSION.RELEASE` Android version in the `User-Agent` instead of spoofing Android 17.

## 5.8

- Keep ExoPlayer PiP strictly in `PipActivity` (do not enter PiP on `MainActivity` in `onUserLeaveHint`), gate the `"Playing on PiP"` overlay on `PipSessionHost.exoActive && PipSessionHost.inPipMode`, and only auto-enter PiP on leave/request when a video is playing in fullscreen (or standalone `media` playing).
- Add pull-to-refresh support to standalone ExoPlayer (`VideoPlayer`) when `pull_to_refresh` is enabled and not in fullscreen/PiP.
- Disable Picture-in-Picture (`supportsPip`) on the `legacy` flavor.
- Crash immediately with `UnknownServerExperimentException` when `/server/experiments/get` returns any unrecognized `ServerExperiment` key instead of silently ignoring it, and read the `experiment_flags` response key for 5.8+.

## 5.7

- Download in-app APK updates using `GeckoWebExecutor` (`BrowserNetwork.fetchBlocking`) instead of Android's `HttpURLConnection`, so updates use Gecko's HTTP/TLS stack.
- Add `Player Options` submenu in Settings with preferred video codec (`AVC`, `HEVC`, `AV1`, `VP9`, `VP8`, `MPEG-4`, `Theora`, `H.263`), preferred audio codec (`MP4A / AAC`, `Opus`, `Vorbis`, `MP3`, `FLAC`, `AC-3`, `E-AC-3`, `PCM`), default video quality (`Auto`, `2160p`–`360p`), and `Prioritize video quality over preferred codec` toggle (matching MaterialYT), and move Video/Audio HW/SW decoder selectors into `Player Options`.
- Forward ExoPlayer `trackSelectionParameters` (selected video/audio codecs & tracks, subtitles, disabled track types) into `PipActivity` so PiP mirrors the main player's track configuration.
- Intercept standalone Gecko `video/*` and `audio/*` media documents in `inspect.js` (`webRequest.onHeadersReceived`) and embed the full `VideoPlayer` in place of browser-default `<video controls>` elements (via `media-intercept.js` and `openLocalHtml` `PromptDelegate` handoff) without interfering with custom web players.
- Keep embedded `VideoPlayer` alive across Connection Info / Certificate screens, clear `embeddedMedia` on `showHome` / `close`, purge/ignore `browserengine.exo` in `BrowserHistory`, reorder `Settings` so non-toggle items appear above switches, and enter PiP directly on `MainActivity` during `onUserLeaveHint` to avoid Android 16 `BAL_BLOCK` and Recents PiP artifacts.
- Include `fixed`/`sticky` composer bar bounds and delayed `focusin` layout updates in `page.js` `reportFocusedRect` so bottom chat inputs (such as Google AI Mode) pan cleanly above the keyboard.
- Preserve original byte encoding in `openLocalHtml` and pass the declared HTML `charset` (e.g. `windows-1252` / `cp1252`, `iso-8859-1`, BOM) to `GeckoSession.Loader().data(...)` instead of decoding/re-encoding as UTF-8.

## 5.6

- Fix pull-to-refresh indicator staying stuck on screen after refresh completes by calling `webPullState.animateToHidden()` when `pullRefreshing` clears and waiting on `browser.progress >= 100 || browser.failure != null` via `snapshotFlow`, and keep `NativeHomeScreen`'s pull-to-refresh indicator mounted using `Modifier.pullToRefresh(..., enabled = ...)` so it animates out normally when backoff occurs.
- Prevent background page loading from dropping FPS on `CertificateDetails` and other screens: isolate `PageProgressBar` into its own composable so `browser.progress` ticks do not recompose `BrowserContent`, hide the progress bar outside `Screen.Browser`, move `CertificateDetails` X.509 parsing onto `Dispatchers.Default` with restored item spacing, and serialize `BrowserHistory.save()` JSON on `Dispatchers.Default`.
- Fix `NullPointerException: host must not be null` in `BrowserSession.getCertificate()` when opening Certificate Details from an Untrusted Certificate page, restore `CertificateDetails` item spacing without a blank first frame, cache pinned shortcuts in memory to prevent home flicker, and show clear unavailable messages in `ConnectionScreen` / `CertificateDetails` when on an untrusted certificate or error screen (e.g. `NXDOMAIN`).
- Remove `WindowCompat.setDecorFitsSystemWindows(window, false)` to fix the bottom navigation bar gray flash when leaving screens while preserving `GeckoView`'s live `translationY` IME panning.
- Support in-app APK updates from GitHub using `legacy_link` / `modern_link` from the server version response: show a progress bar with download speed and estimated time remaining, request `ACTION_MANAGE_UNKNOWN_APP_SOURCES` permission if needed, and automatically reopen the APK installer on `onResume()`.
- Restore the main thread's process `comm` name to `packageName.takeLast(15)` (`l.browserengine`) after `GeckoRuntime.create()` renames it to `"AndroidUI"`, matching Android's default package `comm` naming in `ss -utip`.

## 5.5

- Fix UI-thread jank and keyboard animation stutters: enable `WindowCompat.setDecorFitsSystemWindows(window, false)`, remove per-frame `WindowInsets.ime` / `.imePadding()` layout resizing on `BrowserContent`, `NativeHomeScreen`, and the address-bar dropdown (keeping `WindowInsets.ime` on the dropdown so there is no gap above the keyboard), move `LoginSuggestionBar` IME offset to `Modifier.graphicsLayer`, read `WindowInsets.ime` via `derivedStateOf` for `imeVisible` and compute `panY` inside `Modifier.graphicsLayer`, drive pull-to-refresh directly on `PullToRefreshState` without recomposing `BrowserContent`, defer `AndroidView(BrowserGeckoView)` attachment while on `nativeHome`, move `BrowserHistory`/`BrowserDownloads`/`loadPinnedSites` JSON init, `SiteFavicon` border pixel inspection, `captureThumbnail()` bitmap scaling, `BrowserHistory.iconFor()` disk checks, and `AppPrefs.Editor.apply()` XML persistence off the main thread, replace `HistoryList` `ListItem` with a lightweight row, cache `TabList` thumbnail `ImageBitmap`s, bump `compose-bom` to `2025.05.00`, and skip redundant `geckoview.yaml` writes on startup.
- Show all history entries in the address-bar dropdown when nothing is typed (backed by `LazyColumn`), and animate opening and closing the dropdown with `AnimatedVisibility`.

## 5.4

- Match Chrome Android's pull-to-refresh rules and sensitivity (`64.dp` trigger threshold, `0.5f` drag rate, `1.5x touchSlop`), suppressing pull-to-refresh when `touchstart`/`touchmove` calls `preventDefault()`, when CSS `touch-action` (`none`/`pan-x`) or `overscroll-behavior-y` (`contain`/`none`) forbids vertical overscroll, or when the root page has `overflow: hidden` / `position: fixed`.
- Always show the Untrusted Certificate heading instead of alternating with Self-Signed for self-signed certificates, display specific `WebRequestError` reasons (e.g. "Domain doesn't exist.", "Server returned an empty response.", "Connection was refused.") on load failure, and show Chrome-style `HTTP ERROR <code>` messages when an HTTP `>= 400` response has an empty body.
- Differentiate saved form logins by port (sending `location.origin || location.host` on `login_focus`, matching host + port in `PasswordManager.listForDomain`, and keeping GeckoView's portless `onLoginFetch` from overwriting `activeSuggestions`), and show a delete `X` button on each saved password chip in `LoginSuggestionBar`.

## 5.3

- Fix `reload()` unexpectedly reverting Desktop Mode back to Mobile when a site redirected to another host by removing `syncDesktopMode()` from `reload()`.
- Prevent `ScrollDelegate.onScrollChanged` and JS `scroll` listeners from resetting `atTop = true` while nested containers are scrolled, and tighten `BrowserGeckoView` pull-to-refresh activation (`4x touchSlop`, `2.5x` vertical ratio, `112.dp` threshold).

## 5.2

- Fix `PipActivity` staying stopped in the background without cleaning up when exiting PiP via Recents, and sync/clear stale PiP state in `MainActivity.onResume()` when no PiP window is active.
- Prevent unexpected Activity recreation/reloads during PiP and Recents transitions by adding `uiMode|density|fontScale|keyboard|keyboardHidden` to `configChanges` (while still allowing pull-to-refresh when the site tab is open in the foreground, closing any active PiP on reload).

## 5.1

- Harden web pull-to-refresh against accidental reloads while scrolling or interacting with pages (wait for JS `touchstart` `pull_state` before activating, require a stricter vertical pull threshold, and lock out horizontal/upward gestures).

## 5.0

- Replace JSON strings stored in `AppPrefs` `.xml` files with native structured XML elements (`<array>`, `<object>`, and typed child tags), and automatically migrate any existing JSON-in-string entries on load.
- Open completed downloads via Android's native `ACTION_VIEW` resolver (with "Just once / Always" and `*/*` fallback when no app matches the inferred MIME type), and declare `REQUEST_INSTALL_PACKAGES` + prompt `ACTION_MANAGE_UNKNOWN_APP_SOURCES` when opening an APK without install permission.
- Fix the address bar Go button flashing for a frame when navigating without typing (e.g. from history, pinned sites, or links) by comparing `address.text` against `syncedUrl` instead of `displayedUrl` before `LaunchedEffect` syncs the field.

## 4.12

- Add Material 3 `PullToRefreshBox` to `NativeHomeScreen` when the `pull_to_refresh` server experiment is enabled so pulling down on Home reloads the feed via `tabs.reload(browser)`, dismiss the Home pull spinner as soon as the feed arrives or enters backoff, and block further Home reloads while loading or in backoff.
- Use Material 3 `PullToRefreshDefaults.Indicator` on web pages so the pull-to-refresh spinner matches the Home screen indicator.

## 4.11

- Fix the floating text selection toolbar disappearing on zoomed/overflowing pages when `BasicSelectionActionDelegate.onGetContentRect` maps `screenRect` offscreen (e.g. negative `outRect`), by falling back to window-clamped `screenRect` coordinates and deduplicating rapid `onShowActionRequest` invalidations.
- Dismiss stuck `GeckoSession` magnifiers and re-show the floating selection toolbar `120ms` after `ACTION_UP`/`ACTION_CANCEL` when a selection remains active.

## 4.10

- Fix pull-to-refresh triggering while scrolled down inside inner scrollable containers (such as SPAs and chats) by checking `window.scrollY` and ancestor `scrollTop` on `touchstart`/`scroll` in `page.js`, and fix `BrowserGeckoView` pull tracking (`pullStartTime`, `380ms` hold window, horizontal tolerance).
- Prevent pull-to-refresh from hijacking text selection or handle drags (`hasTextSelection`), tune `ui.click_hold_context_menus.delay` to `450ms`, and ignore spurious `HIDE_REASON_INVISIBLE_SELECTION` in `BasicSelectionActionDelegate.onHideAction` so the floating selection toolbar stays visible.

## 4.9

- Keep `GeckoView` mounted (hidden with `View.INVISIBLE`) while viewing Settings and other in-app screens so returning to a web page never shows a blank white compositor surface until scrolling.
- Preserve ExoPlayer playback position when entering and exiting PiP (`setMediaItem(..., positionMs)` + `STATE_READY` seek fallback and `BrowserSession` position persistence), and restore `file://`/`content://` media tabs via `openMedia` instead of falling back to Simple Home.
- Fix image/link long-press context menu not opening (align `ui.click_hold_context_menus.delay` to `500ms` with `420ms` minimum hold check in `consumeContextPress`).
- Add Chrome-style pull-to-refresh on web pages (enabled by the `pull_to_refresh` server experiment) and move the Connection details info button into the Reload button's slot in the address bar.

## 4.8

- Restore `WindowInsets.ime` padding on the address bar history suggestions overlay so it stays scrollable above the soft keyboard without resizing the underlying web page.

## 4.7

- Keep the soft keyboard open when submitting chat messages (such as in Owncast) by preventing non-editable buttons from stealing focus on `mousedown` and debouncing transient blur-triggered `hideSoftInput` calls in `TextInputDelegate`.
- Stop resizing the web page layout viewport when the soft keyboard opens on web pages, and pan the `GeckoView` container 1:1 with `WindowInsets.ime` so the focused input stays visible above the keyboard without squishing page layouts or triggering false landscape states.

## 4.6

- Speed up and stabilize the text-selection floating toolbar (`Copy`, `Select All`, and external text actions) by configuring `BasicSelectionActionDelegate` with `invalidate()` on `onShowActionRequest` and tuning `ui.click_hold_context_menus.delay`.

## 4.5

- Prevent false `orientation: landscape` rotate overlays (such as on Famelack) when the soft keyboard shrinks the viewport while the device is physically in portrait, without breaking keyboard chat resizing.

## 4.4

- Persist active API backoff deadlines across app closes and force-stops so reopening BrowserEngine resumes the remaining countdown instead of triggering `471` 1-second retries.

## 4.3

- Add animated horizontal swipe-to-dismiss for all snackbars via `SwipeToDismissBox` and remove the `X` dismiss button.

## 4.2

- Display the **"Continue to &lt;App&gt;"** snackbar through the top `SnackbarHost` so it matches Password Manager and Downloads snackbar placement and styling.

## 4.1

- Fix Google Search pages being replaced in tab Back/Forward history by only treating actual HTTP redirects (`isRedirect`) as automatic redirects.
- Add Chrome-style external app and Play Store handling (`intent://`, `market://`, `browser_fallback_url`, and specialized app links) with a **"Continue to &lt;App&gt;"** snackbar and a Settings toggle to open external apps directly.

## 4.0

- Remove the black page-frame cover overlay and replace the previous `GeckoSession` when returning to Home or starting a fresh navigation so stale frames never flash or cover loaded pages.
- Keep bottom-pinned scrollable chat containers scrolled to the latest message when the soft keyboard resizes the viewport.

## 3.12

- Fix the navigation page-frame cover getting stuck over loaded pages while preventing stale frames from flashing by adding guaranteed cover reveal timeouts, gating `onFirstComposite` reveals until loading finishes, and simplifying post-paint dismissal.

## 3.11

- Wait for `mainDocumentNetwork.start()` and `webRequest` listeners in the built-in Connection Inspector before dispatching initial tab loads so Service Workers do not intercept the first tab and hide TLS/HTTP/IP details.

## 3.10

- Dim and uncheck the Desktop site checkbox when the action is unavailable.

## 3.9

- Add **Find in page** to the browser menu, with highlighted matches, a result count, and previous and next controls.
- Save Desktop site preferences by host and port. Already loaded tabs retain their current mode until Reload or a new navigation.
- Keep the Home screen and its requests in mobile mode.

## 3.8

- Declare Windows-1252 in the bundled page-load and certificate error pages.

## 3.7

- Reorder Home shortcuts by holding and dragging. Neighboring shortcuts make space as you move, and the shortcut animates into place when dropped. Keep Add shortcut outside the reorder area.
- Load declared favicons for Home shortcuts and tab cards, fall back to the standard favicon path, and cache icons separately by scheme, host, and port. Preserve logo proportions and round opaque corners.
- Support site-provided Picture-in-Picture buttons for videos in open Shadow DOM on Modern. Keep the browser usable in a separate window and avoid duplicate controls in Video.js.
- Route HTTP and HTTPS media requests, including remote segments referenced by local playlists, through Gecko in the tab player and in Picture-in-Picture.
- Skip intermediate automatic redirects in tab history and release the temporary navigation cover when Gecko omits a paint event after reporting the destination.
- Open web image and link options only after a stationary long press on the page.
- Recommend BrowserEngine Modern when Legacy is opened on Android 8 or later.

## 3.6

- Track Home, web pages, local content, and ExoPlayer entries in each tab's in-memory navigation history.
- Open the native Home directly to prevent an internal placeholder from interrupting the first page load.
- Preserve previously visited pages when opening a new site from the initial Home after going Back. Keep Home in the sequence in both directions.
- Keep failed pages and certificate warnings in their original history entries.
- Avoid showing the previous page while navigating and recover when Gecko does not confirm a history restoration.
- Share concurrent forecast requests for the same location on the server while retaining the five-minute cache and upstream error codes.

## 3.5

- Refresh the weather screen with animated skies, a rolling temperature transition, and redesigned metric cards.
- Add a sunrise and sunset chart, a U.S. AQI scale for current conditions, and humidity and pressure indicators.
- Load forecasts exclusively from the weather endpoint. Add a retry icon next to weather errors and retry the original location.
- Apply new Server Experiments only after restarting the app, including the dynamic Home tabs experiment.

## 3.4

- Load up to six Home thumbnails concurrently, share in-progress requests, and remove off-screen cards from the download queue.
- Retry failed Home image requests once and keep site addresses and paths out of BrowserEngine diagnostic logs.
- Add Games and Today in History to the dynamic Home feed. Improve thumbnail handling across feeds on the server.

## 3.3

- Keep the HTTP cache enabled by default and configure it independently of service workers.
- Add **Disable Service Workers only on Main Document**. It bypasses service worker interception and the HTTP cache for top-level documents so Connection Details can report the live remote IP, TLS and HTTP version.
- Queue site loads until the Home placeholder finishes or is cancelled, and make Reload use the requested address while the placeholder is still active.
- Keep failed loads in session history and fix Back and Forward around Home, including when returning from ExoPlayer. Prevent Back from repeatedly adding a Home entry and hide the site surface when returning to Home.

## 3.2

- Improve connection inspection diagnostics with the page path, redirect count, HTTP response status, and request events.
- Disable GeckoView service workers when **Disable website cache** is enabled so intercepted page loads do not hide connection details on affected sites. Re-enabling the cache can bring back missing TLS, IP, and HTTP version details.

## 3.1

- Add a full-screen weather view with condition-based backgrounds, a 10-day forecast, and selectable daily details.
- Load the Home feed and weather independently, show their own backoff countdowns, and refresh both from Home without queuing a second reload.
- Fix IPv6 host and port parsing on Android 5–7, including certificate matching and history labels.
- Restore ExoPlayer media with Forward after leaving it with Back.
- Use the tab’s BrowserEngine User-Agent and Gecko network stack for ExoPlayer picture-in-picture.

## 3.0

- Add single and multiple file uploads through the Android file picker.
- Add Forward navigation through Server Experiments. The Home screen participates in tab history, and Back returns to the source tab when the current tab has no earlier page.
- Stop outgoing web playback and clear stale loading indicators when moving through history.

## 2.12

- Close web picture-in-picture when reloading its source page to prevent a frozen video window.
- Reload ExoPlayer media in its tab, including media opened from Home. Reloading closes ExoPlayer picture-in-picture and returns playback to the tab.
- Close ExoPlayer picture-in-picture when closing its tab or leaving playback with Android Back.

## 2.11

- Added YouTube-style bitrate (measuring compressed video/audio sample bytes per second in `MediaCodecVideoRenderer`/`MediaCodecAudioRenderer` when track metadata omits bitrate), FPS, codec, sample rate, channel count, and resolution details to `VideoTracksDialog` across HLS, video, and audio tracks; removed the "Automatic" option to default to the highest quality track, prevented local `file://` items from being recorded in history, and fixed the top-bar gear menu toggle with animated close.
- Added MaterialYT-style **Video decoder** and **Audio decoder** (`Auto` / `Force HW` / `Force SW`) settings backed by `DefaultRenderersFactory` `MediaCodecSelector` and decoder fallback.
- Fixed `PipActivity` missing black letterbox background when entering Picture-in-Picture.

## 2.10

- Fixed downloads failing on Android 10+ (`MediaStore.Downloads`) when a file with the same name already exists in `Download/`, automatically appending ` (1)`, ` (2)`, etc.
- Enabled `DefaultRenderersFactory.setEnableDecoderFallback(true)` in ExoPlayer (main player and `PipActivity`) so playback automatically falls back from hardware to software decoding if the device hardware codec fails.
- Patched GeckoView's `Codec.setupAdaptivePlayback` via build-time bytecode instrumentation to use the video's actual `MediaFormat` `width`/`height` for `KEY_MAX_WIDTH`/`KEY_MAX_HEIGHT` instead of hardcoding `1920x1080`, and increased `GeckoProcessManager.getSurfaceAllocator` timeout from `100ms` to `5000ms` to prevent `TimeoutException` / `NS_ERROR_DOM_MEDIA_FATAL_ERR (0x806e0005)` when acquiring `GeckoSurface` on slower devices.
- Fixed `GeckoResult.dispatchLocked` `AssertionError: Shouldn't have listeners with null dispatcher` (`SIGSEGV` in `libxul.so` when scrolling Home) by routing `GeckoWebExecutor.fetch` creation through the Main Looper in `BrowserNetwork.fetchBlocking`.
- Fixed `ReferenceError: isPip is not defined` in `video.js` visibility/blur/pagehide listeners and throttled `video.js` `pip_time` / `MutationObserver` refreshes to reduce main-thread IPC overhead during video playback.

## 2.9

- Fixed keyboard `Scaffold` `contentWindowInsets` (`WindowInsets.statusBars`) paired with `WindowInsets.ime.union(WindowInsets.navigationBars)` so opening the IME no longer leaves a black navigation bar gap or partially covers page content.
- Added automatic `scrollIntoView` (`keepFocusedVisible`) on `focusin`, `resize`, and `visualViewport.resize` in the page script so focused inputs/textareas/textboxes scroll cleanly above the keyboard without manual swiping.

## 2.8

- Updated `modern` flavor to GeckoView 163 Nightly (`geckoview-nightly:+`) and implemented cloned-video Picture-in-Picture using `pictureInPictureToken()`, `setPictureInPictureDelegate()`, `onEnterPictureInPicture()`, `onExitPictureInPicture()`, `getSessionPictureInPicture().request()`, `exit()`, `setKeepActive(true)`, `setActive(true)`, and `setFocused()` inside `PipActivity`, keeping the original session visible and interactive while browsing simultaneously and preserving playback when leaving or returning to the app (including dismissing with X or expanding).
- Migrated ExoPlayer PiP into `PipActivity` with `"Already Playing on PiP"` overlay and state/position sync so `MainActivity` remains in Recents, and paused background web playback when opening ExoPlayer.
- Added Android `ACTION_VIEW` ("Open with") support for HTTP/HTTPS links, local HTML files, and local/web video & audio files (recording real `file://` paths in history and converting to `content://` via `MediaStore` when needed for ExoPlayer), plus a **Default browser** option in Settings (`RoleManager.ROLE_BROWSER`).
- Fixed Connection Details showing "Reload to check" when cached connection info already has a remote IP, and preserved per-origin connection info across cached reloads/navigations.
- Fixed the URL bar history dropdown not appearing over ExoPlayer, made it scrollable when constrained by the keyboard, added `WindowInsets.ime.union(WindowInsets.navigationBars)` resizing for web chats/inputs, restored `"Times New Roman", Times, serif` as the default zero-specificity font on plain HTML pages, and stripped `.0` from GeckoView version strings in Settings and the User-Agent.

## 2.7

- Added automatic GeckoView network state invalidation (`network:link-status-changed`, connection pruning, and network cache clear) whenever the active network, DNS/LinkProperties, or VPN (e.g. DNS64/NAT64) changes, preventing stale IPv4 connections after connecting to a VPN.

## 2.6

- Updated API `Accept` header to `application/json; charset=windows-1252` across JSON requests.

## 2.5

- Removed the `ClientVersion` HTTP header from all API requests and switched `/api/create/session` and `/server/experiments/gen/token` to `POST` with formatted JSON bodies carrying `clientVersion`.

## 2.4

- Switched `/api/generate/token` from `GET` with `X-Home-Session` header to `POST` with a formatted JSON body (`{"id": ...}`).

## 2.3

- Formatted outgoing API `POST` JSON request bodies with 2-space indentation (`toString(2)`).

## 2.2

- Changed native home pinned site shortcuts to scroll horizontally instead of wrapping into multiple vertical rows.
- Unified API backoff (`backoff` / `471`) handling across all BrowserEngine API endpoints (including token generation) and removed legacy HTTP `429` retry handling.
- Fixed ExoPlayer media tabs opened from Home showing the Home icon/label on the tab switcher screen instead of the media host and play icon.
- Fixed playable media URLs (such as HLS `.m3u8` streams) not being recorded in browsing history while keeping actual downloads excluded.
- Fixed Connection Details (TLS version, cipher suite, key exchange, HTTP version, remote IP, and Certificate Details) showing Unavailable during ExoPlayer playback by inspecting `GeckoWebExecutor` (`tabId: -1`) requests and capturing `WebResponse.certificate`.

## 2.1

- Added Chrome-style pinned site shortcuts on the native home screen (add, edit, and remove shortcuts).
- Added `imePadding()` keyboard inset handling on the native home screen so the UI adjusts cleanly when the keyboard opens.
- Added saved login / password management (`PasswordManager`), keyboard-aligned login suggestion bar with delete confirmation, top-aligned Save/Update password banner, and HTTP Basic/Digest authentication prompt with credential caching.
- Added HTML `<select>` dropdown dialog (`PromptDelegate.onChoicePrompt`) supporting single-select, multi-select, optgroups, and separators.
- Improved Picture-in-Picture (PiP) playback and controls for web videos (HLS/Owncast and YouTube), including Play/Pause `MediaSession` & `RemoteAction` controls, auto-pause when PiP is closed, and orientation/system bar restoration when entering PiP from fullscreen.
- Fixed Certificate Details visibility for self-signed HTTPS certificates and IPv6 hosts in Connection details.

## 2.0

- Aggregate world news from multiple news sources without an 8-story cap, and add Science and Business sections to the native home feed.
- Remove source link buttons from native home section headers.

## 1.12

- Fix home reload state when toggling between Incognito and normal mode while the home feed is loading.

## 1.11

- Update feature flag API paths.

## 1.10

- Fix native home feed failing with an error when reopened or switched while a previous wait timer was still active.

## 1.9

- Fix tapping an address-bar history suggestion after closing the keyboard being ignored instead of opening the page.

## 1.8

- Fix the reload button becoming unavailable when switching back from Incognito mode to normal mode.
- Append `-modern` or `-legacy` to `versionName` for each build flavor.

## 1.7

- Proxy and cache native home news images through the BrowserEngine server.
- Close tabs opened from links/popups on Back and return to the previous tab instead of opening Home.
- Add experimental long-press image and link context menu actions (`context_menu_actions`), including open, open in new tab, download, and copy image/link.
- Fix the User-Agent token from `EngineBrowser` to `BrowserEngine`.
- Show a bottom `"Download Finished."` banner with a **See Downloads** action when a download completes.

## 1.6

- Show a bottom `"Download Started."` banner with a **See Downloads** action whenever a download begins.
- Allow reloading the native home screen from the reload button once it has finished its initial load.
- Prevent browsing history from saving download link URLs.

## 1.5

- Add update-available prompts when a version is deprecated or no longer supported, with an **Update** button linking to GitHub Releases.
- Immediately check for updated feature flags after an app update.
- Move app preferences storage from Android `shared_prefs` to `files/prefs/*.xml` (`windows-1252`).
- Add experimental weather loading placeholder (`weather_loading_placeholder`) and Chromium-inspired tab grid thumbnails (`tab_thumbnails`).
- Only open a new tab from web requests when explicitly triggered by a user gesture for a new window.
- Add a countdown loading indicator on the native home screen when the server requests a short wait before loading.
- Downgrade the `legacy` flavor (Android 5.0–7.1, `minSdk 21`) to GeckoView `143.0.20251003115653` to restore native 32-bit `x86` support.

## 1.4

- Split builds into `modern` (Android 8+, auto-tracking the latest GeckoView release) and `legacy` (Android 5.0–7.1, `minSdk 21` with GeckoView `144.0.20251027123126`) from a shared codebase.
- Add browsing and search history with cached site favicons, individual removal, clear history, and address-bar suggestions while typing.
- Add experimental **Incognito Mode** (`incognito_mode`) using private GeckoView sessions with an Incognito indicator on the home screen and no saved history.
- Fix downloads to request `WRITE_EXTERNAL_STORAGE` on Android 5–9 and save files to the public `Downloads` directory (`MediaStore.Downloads` on Android 10+). Add an `X` button to cancel and delete active downloads, plus experimental speed/ETA, rename, and delete actions (`enhanced_downloads`).
- Add weather on the native home screen (`POST /api/weather` and `POST /api/weather/search`) with condition-styled cards, detailed metrics, city search results, refresh button, and 5-minute server cache.
- Add thumbnails to world news and featured Wikipedia cards on the native home screen, and switch home feed auth to JSON `POST /api/home` (removing the theme POST).
- Add experimental `Info` icon replacement for connection details (`connection_info_icon`), keep media/web playback alive when opening non-Settings screens (`Connection Info`, `Downloads`, `History`), and disable web-player PiP while keeping ExoPlayer PiP.
- Fix TLS 1.2 fallback when all TLS 1.3 cipher suites are disabled, fix TLS/HTTP inspection across redirects and SPA navigations, prevent auto-focusing the address bar on Android 7 startup, and smooth home scrolling.

## 1.3 — Big Update

- Add a native Kotlin home feed with Google search, world and tech news, and Wikipedia sections. Retire the earlier HTML home.
- Add file downloads and a Downloads screen.
- Add Server Experiments with periodic and manual checks for feature rollouts.
- Add first-party and third-party cookie controls, a clear-cookies action, and a setting to disable the website cache. Cookies are allowed and the website cache is disabled by default.
- Add optional HTTP/3 over QUIC, off by default, and enable X25519MLKEM768 negotiation for compatible HTTP/3 servers. The cipher allowlist applies to TLS over TCP.
- Use Gecko-based mobile and desktop user agents with a BrowserEngine version suffix. Restore the mobile URL after a desktop redirect and retry connection inspection after a mode change when necessary.
- Add an experimental certificate viewer for trusted and rejected certificates, including subject alternative names. Add an experimental red certificate warning with a temporary exception action when GeckoView permits it.
- Remove the floating web PiP overlay and keep PiP actions in the ExoPlayer and compatible Video.js controls.

## 1.2

- Fix status bar icon contrast in light and dark themes at startup and when switching themes.

## 1.1

First public release. The internal builds below all contributed to 1.1.

### Internal build 7

- Use bounded HTTP byte-range requests for large media files and limit the ExoPlayer buffer to avoid the heap exhaustion observed during movie playback.
- Set a playback buffer target of up to three minutes with a 32 MiB size limit.
- Add audio, video and subtitle track selection. Subtitles start off.
- Add direct Matroska media detection.
- Integrate the PiP button into compatible Video.js controls, including Owncast. Hide page controls while in Android picture-in-picture.

### Internal build 6

- Add Android PiP actions for play, pause, rewind and fast-forward where supported.
- Set ExoPlayer seek steps to ten seconds.
- Switch to landscape for fullscreen video and restore the prior Android orientation policy on exit.

### Internal build 5

- Redesign the tab counter and animate tab opening, closing and rearrangement.
- Show an empty tab overview after the last tab closes.
- Improve remote IP reporting for live connections and cached pages. Add a reload action that bypasses cache.
- Add Android PiP for fullscreen web video and ExoPlayer.
- Integrate ExoPlayer into the browser screen with the media URL in the address bar and PiP and fullscreen buttons in the player controls.

### Internal build 4

- Add independent browser tabs with an overview, title, counter and close button.
- Adjust navigation bar height and keep connection details separate for each tab.
- Add settings for the TLS 1.2 and TLS 1.3 cipher suites offered by Gecko.

### Internal build 3

- Compact the address bar and keep long addresses on one horizontally scrollable line.
- Honor explicitly entered HTTP URLs while leaving server redirects and HSTS in effect.
- Show the remote IP address and whether the connection used IPv4 or IPv6.
- Normalize protocol and key exchange labels, including HTTP/2 and X25519MLKEM768.
- Add an HTTP/2 toggle in Settings. Disabling it limits browsing to HTTP/1.1.

### Internal build 2

- Introduce the GeckoView browser for Android 6 and later, with JavaScript, a home screen and a custom user agent.
- Add a Material Design interface, OLED black and white themes and desktop site mode.
- Use HTTP/1.1 and HTTP/2 over TCP with QUIC disabled. Enable hybrid X25519MLKEM768 key exchange for TLS 1.3.
- Show connection protocol, TLS version, cipher suite and key exchange. Identify cleartext HTTP and show certificate warnings with temporary exceptions where Gecko permits them.
- Play direct media, HLS and DASH with ExoPlayer through the Gecko network stack.
