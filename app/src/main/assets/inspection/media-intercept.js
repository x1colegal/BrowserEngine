(() => {
  const customPlayerSelector =
    ".video-js, .plyr, .jwplayer, .dplayer, .art-video-player, .html5-video-player, .mejs__container, .fp-player";
  const sentUrls = new Set();

  function resolveMediaUrl(el) {
    const raw = el.currentSrc || el.src || el.querySelector("source[src]")?.src || "";
    if (!raw) return "";
    try {
      const resolved = new URL(raw, location.href).href;
      return /^https?:\/\//i.test(resolved) ? resolved : "";
    } catch (_) {
      return "";
    }
  }

  function isBrowserDefaultMedia(el, requireUrl = true) {
    if (!(el instanceof HTMLMediaElement)) return false;
    const isStandaloneMedia = /^(video|audio)\//i.test((document.contentType || "").trim());
    if (!isStandaloneMedia && !el.controls && !el.hasAttribute("controls")) return false;
    if (!isStandaloneMedia && el.closest(customPlayerSelector)) return false;
    return !requireUrl || Boolean(resolveMediaUrl(el));
  }

  function rectOf(el) {
    const vw = window.innerWidth || document.documentElement.clientWidth || 1;
    const vh = window.innerHeight || document.documentElement.clientHeight || 1;
    const b = el.getBoundingClientRect();
    const h = b.height > 4 ? b.height : Math.round(b.width * 9 / 16);
    return {
      leftRatio: b.left / vw,
      topRatio: b.top / vh,
      widthRatio: b.width / vw,
      heightRatio: h / vh,
      visible: b.width > 4 && h > 4 && b.top + h > 0 && b.top < vh
    };
  }

  function sendEmbedded(payload) {
    browser.runtime.sendNativeMessage("connection", {
      event: "embedded_media",
      ...payload
    }).catch(err => console.error("BrowserEngine media-intercept failed", err));
  }

  function hideVideo(el) {
    if (window !== window.top || !(el instanceof HTMLVideoElement)) return;
    if (!isBrowserDefaultMedia(el, false)) return;
    if (document.documentElement?.classList.contains("browserengine-pip")) return;
    if (el.dataset.beHidden) return;
    el.dataset.beHidden = "1";
    el.style.opacity = "0";
    el.style.pointerEvents = "none";
    if (!el.style.minHeight && el.getBoundingClientRect().height < 20) {
      el.style.aspectRatio = "16/9";
    }
    sendEmbedded({ action: "rect", rect: rectOf(el) });
    if (window.ResizeObserver) {
      new ResizeObserver(() => sendEmbedded({ action: "rect", rect: rectOf(el) })).observe(el);
    }
  }

  function handoffToExoPlayer(el, force) {
    if (!isBrowserDefaultMedia(el, true)) return;
    if (document.documentElement?.classList.contains("browserengine-pip")) return;
    hideVideo(el);
    if (!force && !el.autoplay && !el.hasAttribute("autoplay")) return;
    const src = resolveMediaUrl(el);
    if (!src || sentUrls.has(src)) return;
    sentUrls.add(src);
    setTimeout(() => sentUrls.delete(src), 1500);
    try { el.pause(); } catch (_) {}
    const sourceEl = el.querySelector("source[type]");
    const mime = (sourceEl?.getAttribute("type") || document.contentType || "").trim();
    const isTopVideo = window === window.top && el instanceof HTMLVideoElement &&
      !/^(video|audio)\//i.test((document.contentType || "").trim());
    if (isTopVideo) {
      sendEmbedded({
        action: "play",
        url: src,
        mime: /^(video|audio)\//i.test(mime) ? mime : "",
        referer: location.href,
        rect: rectOf(el)
      });
      return;
    }
    browser.runtime.sendNativeMessage("connection", {
      event: "open_media_document",
      url: src,
      mime: /^(video|audio)\//i.test(mime) ? mime : "",
      referer: location.href,
      fromElement: true
    }).catch(err => console.error("BrowserEngine media-intercept failed", err));
  }

  function scan() {
    for (const el of document.querySelectorAll("video, audio")) {
      hideVideo(el);
      handoffToExoPlayer(el, false);
    }
  }

  for (const ev of ["play", "playing"]) {
    document.addEventListener(ev, event => handoffToExoPlayer(event.target, true), true);
  }
  document.addEventListener("loadedmetadata", event => handoffToExoPlayer(event.target, false), true);
  document.addEventListener("DOMContentLoaded", scan, { once: true });
  if (window === window.top) {
    const syncRect = () => {
      const v = document.querySelector("video[data-be-hidden='1']");
      if (v) sendEmbedded({ action: "rect", rect: rectOf(v) });
    };
    window.addEventListener("resize", syncRect, { passive: true });
    window.addEventListener("scroll", syncRect, { passive: true });
    new MutationObserver(scan).observe(document.documentElement || document, {
      childList: true,
      subtree: true
    });
  }
})();
