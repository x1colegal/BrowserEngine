(() => {
  let details;
  let generation = 0;

  async function report() {
    if (window !== window.top) return;
    const current = ++generation;
    for (const delay of [0, 100, 500, 1500]) {
      if (delay) await new Promise(resolve => setTimeout(resolve, delay));
      if (current !== generation) return;
      const latest = await browser.runtime.sendMessage("connection").catch(() => null);
      if (current !== generation) return;
      if (latest) details = latest;
      const navigation = performance.getEntriesByType("navigation")[0];
      const navProtocol = navigation?.nextHopProtocol || "";
      const redirects = Math.max(details?.redirects || 0, navigation?.redirectCount || 0);
      const navStatus = navigation?.responseStatus || 0;
      const statusCode = navStatus || details?.statusCode || 0;
      checkEmptyHttpError(statusCode);
      const payload = details ? {...details, navProtocol, redirects, statusCode}
        : (navProtocol || redirects || statusCode ? {url: location.href, navProtocol, redirects, statusCode} : null);
      if (payload) {
        const received = await browser.runtime.sendNativeMessage("connection", payload).catch(() => false);
        const complete = location.protocol === "https:"
          ? (payload.http || payload.navProtocol) && payload.tls && payload.cipher && payload.ip
          : (payload.http || payload.navProtocol) && payload.ip;
        if (received && complete) return;
      }
    }
    if (current === generation) {
      browser.runtime.sendNativeMessage("connection", {
        event: "inspection-incomplete",
        url: location.origin + location.pathname,
        redirects: Math.max(details?.redirects || 0, performance.getEntriesByType("navigation")[0]?.redirectCount || 0),
        statusCode: details?.statusCode || performance.getEntriesByType("navigation")[0]?.responseStatus || 0,
        hasReport: Boolean(details),
        stages: details?.stages || []
      }).catch(() => {});
    }
  }

  let emptyErrorReported = false;
  function checkEmptyHttpError(statusCode) {
    if (emptyErrorReported || window !== window.top || statusCode < 400) return;
    if (document.readyState !== "complete") return;
    const b = document.body;
    const isEmpty = !b || (
      b.children.length === 0 &&
      (b.textContent || "").trim() === "" &&
      (b.innerText || "").trim() === ""
    );
    if (!isEmpty) return;
    emptyErrorReported = true;
    browser.runtime.sendNativeMessage("connection", {
      event: "empty_http_error",
      statusCode
    }).catch(() => {});
  }

  let mediaRedirected = false;
  function checkStandaloneMediaDocument() {
    if (mediaRedirected || window !== window.top) return;
    const ct = (document.contentType || "").trim();
    if (!/^(video|audio)\//i.test(ct)) return;
    mediaRedirected = true;
    for (const el of document.querySelectorAll("video, audio")) {
      try {
        el.pause();
        el.removeAttribute("src");
        el.load();
      } catch (_) {}
    }
    browser.runtime.sendNativeMessage("connection", {
      event: "open_media_document",
      url: location.href,
      mime: ct,
      referer: document.referrer || ""
    }).catch(() => {});
  }
  checkStandaloneMediaDocument();
  document.addEventListener("DOMContentLoaded", checkStandaloneMediaDocument, { once: true });

  report();
  window.addEventListener("pageshow", () => {
    if (window !== window.top) return;
    const navStatus = performance.getEntriesByType("navigation")[0]?.responseStatus || 0;
    checkEmptyHttpError(navStatus || details?.statusCode || 0);
    report();
    browser.runtime.sendNativeMessage("connection", {
      event: "pageshow",
      host: location.hostname,
      path: location.pathname,
      userAgent: navigator.userAgent,
      width: window.innerWidth,
      screenWidth: screen.width,
      viewport: document.querySelector('meta[name="viewport"]')?.content?.slice(0, 200) || "",
      nextHopProtocol: performance.getEntriesByType("navigation")[0]?.nextHopProtocol || "",
      serviceWorker: Boolean(navigator.serviceWorker?.controller),
      workerStart: performance.getEntriesByType("navigation")[0]?.workerStart || 0
    }).catch(() => {});
  });
  window.addEventListener("pagehide", () => generation++);

  function activeEditable() {
    let el = document.activeElement;
    while (el && el.shadowRoot && el.shadowRoot.activeElement) {
      el = el.shadowRoot.activeElement;
    }
    if (!el || el === document.body || el === document.documentElement) return null;
    const editable = el.isContentEditable ||
      /^(INPUT|TEXTAREA|SELECT)$/.test(el.tagName) ||
      el.getAttribute?.("role") === "textbox";
    return editable ? el : null;
  }

  let lastSentActive = null;
  let lastSentRatio = -1;
  let focusOutTimer = 0;
  let focusInTimers = [];

  function clearFocusInTimers() {
    for (const id of focusInTimers) clearTimeout(id);
    focusInTimers = [];
  }

  function effectiveFocusedBottom(el) {
    const rect = el.getBoundingClientRect();
    let bottom = rect.bottom;
    let cur = el.parentElement;
    while (cur && cur !== document.body && cur !== document.documentElement) {
      const style = getComputedStyle(cur);
      if (style.position === "fixed" || style.position === "sticky") {
        const cr = cur.getBoundingClientRect();
        if (cr.height > 0 && cr.height <= 220 && cr.bottom > bottom && cr.bottom - bottom <= 96) {
          bottom = cr.bottom;
        }
        break;
      }
      cur = cur.parentElement;
    }
    return bottom;
  }

  const unpinnedStickyHeaders = new Map();
  function restoreStickyHeaders() {
    for (const [node, prev] of unpinnedStickyHeaders.entries()) {
      try {
        if (prev.value) node.style.setProperty("position", prev.value, prev.priority);
        else node.style.removeProperty("position");
      } catch (_) {}
    }
    unpinnedStickyHeaders.clear();
  }

  function keepFocusedVisible() {
    const el = activeEditable();
    if (!el) {
      restoreStickyHeaders();
      return;
    }
    const vh = window.visualViewport?.height || window.innerHeight || document.documentElement?.clientHeight || 0;
    if (vh <= 0) return;
    const rect = el.getBoundingClientRect();
    const bottom = effectiveFocusedBottom(el);
    if (bottom > vh - 16 || rect.top < 0) {
      try { el.scrollIntoView({ block: "center", inline: "nearest" }); } catch (_) {}
      const afterBottom = effectiveFocusedBottom(el);
      const afterRect = el.getBoundingClientRect();
      if (afterBottom > vh - 16 || afterRect.top < 0) {
        let cur = el.parentElement;
        while (cur && cur !== document.body && cur !== document.documentElement) {
          const pos = getComputedStyle(cur).position;
          if (pos === "sticky") {
            if (!unpinnedStickyHeaders.has(cur)) {
              unpinnedStickyHeaders.set(cur, {
                value: cur.style.getPropertyValue("position"),
                priority: cur.style.getPropertyPriority("position")
              });
            }
            cur.style.setProperty("position", "relative", "important");
          }
          cur = cur.parentElement;
        }
        try { el.scrollIntoView({ block: "center", inline: "nearest" }); } catch (_) {}
      }
    }
  }

  let resizeSyncTimers = [];
  function scheduleKeepFocusedVisible(immediate = false) {
    for (const id of resizeSyncTimers) clearTimeout(id);
    resizeSyncTimers = [];
    if (immediate) {
      keepFocusedVisible();
      reportFocusedRect();
    }
    for (const delay of [120, 280]) {
      resizeSyncTimers.push(setTimeout(() => {
        keepFocusedVisible();
        reportFocusedRect();
      }, delay));
    }
  }

  function reportFocusedRect() {
    if (window !== window.top) return;
    const el = activeEditable();
    if (!el) {
      if (lastSentActive !== false) {
        lastSentActive = false;
        lastSentRatio = -1;
        browser.runtime.sendNativeMessage("connection", { event: "focused_rect", active: false }).catch(() => {});
      }
      return;
    }
    const vh = window.innerHeight || document.documentElement?.clientHeight || 0;
    if (vh <= 0) return;
    const bottomPx = effectiveFocusedBottom(el);
    const bottomRatio = Math.max(0, Math.min(1, bottomPx / vh));
    if (lastSentActive === true && Math.abs(bottomRatio - lastSentRatio) < 0.005) return;
    lastSentActive = true;
    lastSentRatio = bottomRatio;
    browser.runtime.sendNativeMessage("connection", {
      event: "focused_rect",
      active: true,
      bottomRatio
    }).catch(() => {});
  }

  document.addEventListener("mousedown", e => {
    const editable = activeEditable();
    if (!editable) return;
    const target = e.target && e.target.nodeType === 1 ? e.target : e.target?.parentElement;
    const btn = target?.closest?.('button, [role="button"], input[type="submit"], input[type="button"]');
    if (btn && !editable.contains(btn)) {
      e.preventDefault();
    }
  }, true);

  document.addEventListener("focusin", () => {
    clearTimeout(focusOutTimer);
    clearFocusInTimers();
    keepFocusedVisible();
    reportFocusedRect();
    for (const delay of [80, 220, 450]) {
      focusInTimers.push(setTimeout(() => {
        keepFocusedVisible();
        reportFocusedRect();
      }, delay));
    }
  }, true);
  document.addEventListener("input", () => {
    reportFocusedRect();
  }, true);
  const overriddenLandscapeMedia = new WeakMap();
  function syncPortraitKeyboardOrientation() {
    const isPhysicalPortrait =
      (window.screen?.orientation?.type || "").startsWith("portrait") ||
      (window.screen && window.screen.height > window.screen.width);
    const shouldSuppressLandscape =
      isPhysicalPortrait && window.innerWidth > window.innerHeight && !!activeEditable();
    for (const sheet of Array.from(document.styleSheets || [])) {
      let rules;
      try {
        rules = sheet.cssRules;
      } catch (_) {
        continue;
      }
      if (!rules) continue;
      for (const rule of Array.from(rules)) {
        if (typeof CSSMediaRule === "undefined" || !(rule instanceof CSSMediaRule)) continue;
        if (shouldSuppressLandscape) {
          const text = rule.media?.mediaText || "";
          if (/orientation\s*:\s*landscape/i.test(text) && !overriddenLandscapeMedia.has(rule)) {
            overriddenLandscapeMedia.set(rule, text);
            try { rule.media.mediaText = "not all"; } catch (_) {}
          }
        } else if (overriddenLandscapeMedia.has(rule)) {
          const orig = overriddenLandscapeMedia.get(rule);
          overriddenLandscapeMedia.delete(rule);
          try { rule.media.mediaText = orig; } catch (_) {}
        }
      }
    }
  }

  let lastResizeSyncAt = 0;
  function onViewportResize() {
    syncPortraitKeyboardOrientation();
    if (!activeEditable()) return;
    const now = performance.now();
    if (now - lastResizeSyncAt >= 90) {
      lastResizeSyncAt = now;
      keepFocusedVisible();
      reportFocusedRect();
    }
    scheduleKeepFocusedVisible(false);
  }
  document.addEventListener("pointerup", e => {
    const el = activeEditable();
    if (el && (e.target === el || el.contains(e.target))) {
      scheduleKeepFocusedVisible(true);
    }
  }, true);
  window.addEventListener("resize", onViewportResize, { passive: true });
  window.visualViewport?.addEventListener("resize", onViewportResize, { passive: true });
  window.addEventListener("orientationchange", syncPortraitKeyboardOrientation, { passive: true });
  document.addEventListener("visibilitychange", () => {
    syncPortraitKeyboardOrientation();
    if (!document.hidden && activeEditable()) scheduleKeepFocusedVisible();
  });
  window.addEventListener("focus", onViewportResize, { passive: true });
  document.addEventListener("focusout", () => {
    clearFocusInTimers();
    clearTimeout(focusOutTimer);
    focusOutTimer = setTimeout(() => {
      syncPortraitKeyboardOrientation();
      if (!activeEditable()) {
        restoreStickyHeaders();
        reportFocusedRect();
      }
    }, 150);
  }, true);

  let lastPullAtTop = null;
  function sendPullState(atTop) {
    if (window !== window.top) {
      try { window.top.postMessage({ __bePullState: Boolean(atTop) }, "*"); } catch (_) {}
      return;
    }
    if (lastPullAtTop === atTop) return;
    lastPullAtTop = atTop;
    browser.runtime.sendNativeMessage("connection", {
      event: "pull_state",
      atTop
    }).catch(() => {});
  }

  if (window === window.top) {
    window.addEventListener("message", e => {
      if (e.data && typeof e.data.__bePullState === "boolean") {
        sendPullState(e.data.__bePullState);
      }
    }, { passive: true });
  }

  function isTargetAtTop(target) {
    const root = document.documentElement;
    const body = document.body;
    const winY = window.scrollY || window.pageYOffset ||
      root?.scrollTop || body?.scrollTop || 0;
    if (winY > 1) return false;
    for (const edge of [root, body]) {
      if (!edge) continue;
      const s = getComputedStyle(edge);
      if (s.overscrollBehaviorY === "contain" || s.overscrollBehaviorY === "none") return false;
      if (s.overflowY === "hidden" && edge.scrollHeight <= window.innerHeight + 1) return false;
    }
    if (body) {
      const bs = getComputedStyle(body);
      if (bs.position === "fixed" && bs.overflowY === "hidden") return false;
    }
    let el = target && target.nodeType === 1 ? target : target?.parentElement;
    while (el) {
      if (el.isContentEditable || /^(INPUT|TEXTAREA|SELECT)$/.test(el.tagName)) return false;
      if ((el.scrollTop || 0) > 1) return false;
      const s = getComputedStyle(el);
      if (s.overscrollBehaviorY === "contain" || s.overscrollBehaviorY === "none") return false;
      const ta = s.touchAction;
      if (ta === "none" || ta === "pan-x" || ta === "pan-left" || ta === "pan-right") return false;
      el = el.parentElement || (el.getRootNode && el.getRootNode().host) || null;
    }
    return true;
  }

  document.addEventListener("touchstart", e => {
    const atTop = !e.defaultPrevented && isTargetAtTop(e.target);
    if (window === window.top) {
      lastPullAtTop = atTop;
      browser.runtime.sendNativeMessage("connection", {
        event: "pull_state",
        atTop
      }).catch(() => {});
    } else {
      sendPullState(atTop);
    }
  }, { capture: false, passive: true });
  document.addEventListener("touchmove", e => {
    if (e.defaultPrevented) sendPullState(false);
  }, { capture: false, passive: true });
  document.addEventListener("scroll", e => {
    const target = e.target === document ? document.scrollingElement : e.target;
    if (target && (target.scrollTop || 0) > 1) {
      sendPullState(false);
    }
  }, { capture: true, passive: true });
})();
