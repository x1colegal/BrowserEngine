(() => {
  const customPlayerSelector = [
    ".video-js", ".plyr", ".jwplayer", ".dplayer", ".art-video-player",
    ".html5-video-player", ".mejs__container", ".fp-player", ".flowplayer",
    ".shaka-video-container", ".clappr-player", ".xgplayer",
    ".bmpui-ui-uicontainer", ".bitmovinplayer-container", ".fluid_video_wrapper",
    "[data-vjs-player]", "media-controller", "mux-player"
  ].join(", ");
  const sentUrls = new Set();

  function resolveMediaUrl(el) {
    const raw = el.currentSrc || el.src || el.querySelector("source[src]")?.src || "";
    if (!raw) return "";
    if (/^blob:/i.test(raw)) return "";
    try {
      const resolved = new URL(raw, location.href).href;
      return /^https?:\/\//i.test(resolved) ? resolved : "";
    } catch (_) {
      return "";
    }
  }

  async function resolveMediaUrlAsync(el) {
    const direct = resolveMediaUrl(el);
    if (direct) return direct;
    const raw = el.currentSrc || el.src || "";
    if (/^blob:/i.test(raw)) {
      try {
        const res = await browser.runtime.sendMessage({ type: "get_stream_url" });
        if (res?.url && /^https?:\/\//i.test(res.url)) return res.url;
      } catch (_) {}
    }
    return "";
  }

  function isBrowserDefaultMedia(el, requireUrl = true) {
    if (!(el instanceof HTMLMediaElement)) return false;
    const isStandaloneMedia = /^(video|audio)\//i.test((document.contentType || "").trim());
    if (!isStandaloneMedia && !el.controls && !el.hasAttribute("controls")) return false;
    if (!isStandaloneMedia && el.closest(customPlayerSelector)) return false;
    return !requireUrl || Boolean(resolveMediaUrl(el));
  }

  function cornerRadiiPx(el) {
    let tl = 0, tr = 0, br = 0, bl = 0;
    const read = node => {
      try {
        const cs = getComputedStyle(node);
        tl = Math.max(tl, parseFloat(cs.borderTopLeftRadius) || 0);
        tr = Math.max(tr, parseFloat(cs.borderTopRightRadius) || 0);
        br = Math.max(br, parseFloat(cs.borderBottomRightRadius) || 0);
        bl = Math.max(bl, parseFloat(cs.borderBottomLeftRadius) || 0);
      } catch (_) {}
    };
    read(el);
    let p = el.parentElement;
    for (let i = 0; i < 3 && p && p !== document.body && p !== document.documentElement; i++) {
      try {
        const ov = getComputedStyle(p).overflow;
        if (ov === "hidden" || ov === "clip") read(p);
      } catch (_) {}
      p = p.parentElement;
    }
    return { tl, tr, br, bl };
  }

  function bgAlpha(cs) {
    const bg = cs.backgroundColor || "";
    if (!bg || bg === "transparent") return 0;
    const m = bg.match(/rgba?\([^,]+,[^,]+,[^,]+(?:,\s*([\d.]+))?\)/i);
    if (!m) return 1;
    return m[1] === undefined ? 1 : parseFloat(m[1]);
  }

  function isVisibleOverlay(node, videoEl, requireOpaque) {
    if (!node || node === videoEl || node === document.documentElement || node === document.body) return false;
    if (node.contains(videoEl)) return false;
    try {
      const cs = getComputedStyle(node);
      if (cs.visibility === "hidden" || parseFloat(cs.opacity) <= 0.02) return false;
      const alpha = bgAlpha(cs);
      const hasBg = alpha > (requireOpaque ? 0.8 : 0.02);
      const hasBgImg = cs.backgroundImage && cs.backgroundImage !== "none";
      const hasBackdrop = cs.backdropFilter && cs.backdropFilter !== "none";
      const tag = node.tagName;
      if (tag === "IFRAME") return true;
      if (hasBg || hasBgImg || (!requireOpaque && hasBackdrop)) return true;
      if (!requireOpaque && (tag === "HEADER" || tag === "NAV" || tag === "DIALOG") && cs.position !== "static") return true;
      return false;
    } catch (_) {
      return false;
    }
  }

  function topOverlayAt(x, y, videoEl, requireOpaque = false) {
    if (x < 0 || y < 0 || x > (window.innerWidth || 0) || y > (window.innerHeight || 0)) return null;
    const stack = document.elementsFromPoint ? document.elementsFromPoint(x, y) : [];
    for (const node of stack) {
      if (node === videoEl) break;
      if (isVisibleOverlay(node, videoEl, requireOpaque)) return node;
    }
    return null;
  }

  function rectOf(el) {
    const vv = window.visualViewport;
    const vw = vv?.width || window.innerWidth || document.documentElement.clientWidth || 1;
    const vh = vv?.height || window.innerHeight || document.documentElement.clientHeight || 1;
    const offX = vv?.offsetLeft || 0;
    const offY = vv?.offsetTop || 0;
    const b = el.getBoundingClientRect();
    const h = b.height > 4 ? b.height : Math.round(b.width * 9 / 16);
    let topEdge = b.top;
    let bottomEdge = b.top + h;
    let leftEdge = b.left;
    let rightEdge = b.left + b.width;
    const cx = leftEdge + b.width / 2;
    const cy = topEdge + h / 2;
    let occluded = false;
    const centerOv = topOverlayAt(cx, cy, el, true);
    if (centerOv) {
      const ob = centerOv.getBoundingClientRect();
      if (centerOv.tagName === "IFRAME" || (ob.width >= b.width * 0.6 && ob.height >= h * 0.6)) {
        occluded = true;
      }
    }
    if (el.dataset.beHidden === "1") {
      el.style.opacity = occluded ? "" : "0";
    }
    if (!occluded && b.width > 24 && h > 24) {
      const topProbes = topEdge < 48
        ? [Math.max(4, topEdge + 2), 12, 24, 40]
        : [Math.max(4, topEdge + 2)];
      for (const py of topProbes) {
        if (py >= bottomEdge) break;
        const topOv = topOverlayAt(cx, py, el);
        if (!topOv) continue;
        const ob = topOv.getBoundingClientRect();
        if (ob.bottom > topEdge && ob.top <= Math.max(32, topEdge + 16)) {
          topEdge = Math.max(topEdge, ob.bottom);
        }
      }
      const botProbes = bottomEdge > vh - 48
        ? [Math.min(vh - 4, bottomEdge - 2), vh - 12, vh - 24]
        : [Math.min(vh - 4, bottomEdge - 2)];
      for (const py of botProbes) {
        if (py <= topEdge) break;
        const botOv = topOverlayAt(cx, py, el);
        if (!botOv) continue;
        const ob = botOv.getBoundingClientRect();
        if (ob.top < bottomEdge && ob.bottom >= Math.min(vh - 32, bottomEdge - 16)) {
          bottomEdge = Math.min(bottomEdge, ob.top);
        }
      }
    }
    const unclippedTop = b.top - offY;
    const visTop = Math.max(0, topEdge - offY);
    const visBottom = Math.min(vh, bottomEdge - offY);
    const visH = Math.max(0, visBottom - visTop);
    const left = leftEdge - offX;
    const radii = cornerRadiiPx(el);
    return {
      leftRatio: left / vw,
      topRatio: unclippedTop / vh,
      widthRatio: b.width / vw,
      heightRatio: h / vh,
      clipTopRatio: visTop / vh,
      clipHeightRatio: visH / vh,
      visible: !occluded && b.width > 4 && h > 4 && visH > 4,
      topLeftRadiusRatio: radii.tl / vw,
      topRightRadiusRatio: radii.tr / vw,
      bottomRightRadiusRatio: radii.br / vw,
      bottomLeftRadiusRatio: radii.bl / vw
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
    if (!el.style.minHeight && el.getBoundingClientRect().height < 20) {
      el.style.aspectRatio = "16/9";
    }
    sendEmbedded({ action: "rect", rect: rectOf(el) });
    if (window.ResizeObserver) {
      new ResizeObserver(() => sendEmbedded({ action: "rect", rect: rectOf(el) })).observe(el);
    }
  }

  async function handoffToExoPlayer(el, force) {
    if (!/^(video|audio)\//i.test((document.contentType || "").trim())) return;
    if (!isBrowserDefaultMedia(el, false)) return;
    if (document.documentElement?.classList.contains("browserengine-pip")) return;
    if (!force && !el.autoplay && !el.hasAttribute("autoplay")) return;
    const src = await resolveMediaUrlAsync(el);
    if (!src || sentUrls.has(src)) return;
    sentUrls.add(src);
    setTimeout(() => sentUrls.delete(src), 1500);
    try { el.pause(); } catch (_) {}
    const sourceEl = el.querySelector("source[type]");
    const mime = (sourceEl?.getAttribute("type") || document.contentType || "").trim();
    browser.runtime.sendNativeMessage("connection", {
      event: "open_media_document",
      url: src,
      mime: /^(video|audio)\//i.test(mime) ? mime : "",
      referer: location.href,
      fromElement: true
    }).catch(err => console.error("BrowserEngine media-intercept failed", err));
  }

  function scan() {
    const isStandaloneMedia = /^(video|audio)\//i.test((document.contentType || "").trim());
    for (const el of document.querySelectorAll("video, audio")) {
      if (isStandaloneMedia) hideVideo(el);
      handoffToExoPlayer(el, false);
    }
  }

  for (const ev of ["play", "playing"]) {
    document.addEventListener(ev, event => handoffToExoPlayer(event.target, true), true);
  }
  document.addEventListener("loadedmetadata", event => handoffToExoPlayer(event.target, false), true);
  document.addEventListener("DOMContentLoaded", scan, { once: true });
  if (window === window.top) {
    let lastRectJson = "";
    const syncRect = () => {
      const v = document.querySelector("video[data-be-hidden='1']");
      if (!v) return;
      const r = rectOf(v);
      const j = JSON.stringify(r);
      if (j === lastRectJson) return;
      lastRectJson = j;
      sendEmbedded({ action: "rect", rect: r });
    };
    let syncRaf = 0;
    const scheduleSyncRect = () => {
      if (syncRaf) return;
      syncRaf = requestAnimationFrame(() => {
        syncRaf = 0;
        syncRect();
      });
    };
    window.addEventListener("resize", syncRect, { passive: true });
    document.addEventListener("scroll", syncRect, { passive: true, capture: true });
    document.addEventListener("touchmove", scheduleSyncRect, { passive: true, capture: true });
    window.visualViewport?.addEventListener("resize", syncRect, { passive: true });
    window.visualViewport?.addEventListener("scroll", syncRect, { passive: true });
    setInterval(syncRect, 250);
    new MutationObserver(() => {
      scan();
      scheduleSyncRect();
    }).observe(document.documentElement || document, {
      childList: true,
      subtree: true
    });
  }
})();
