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
      const statusCode = details?.statusCode || navigation?.responseStatus || 0;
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

  report();
  window.addEventListener("pageshow", () => {
    if (window !== window.top) return;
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

  const pinnedBottom = new WeakSet();
  let lastViewportHeight = Math.min(window.innerHeight || Infinity, window.visualViewport?.height || Infinity);

  function currentViewportHeight() {
    return Math.min(window.innerHeight || Infinity, window.visualViewport?.height || Infinity);
  }

  function scrollableContainers() {
    const out = [];
    for (const el of document.querySelectorAll("*")) {
      if (el.clientHeight <= 0 || el.scrollHeight <= el.clientHeight + 4) continue;
      const oy = getComputedStyle(el).overflowY;
      if (oy === "auto" || oy === "scroll") out.push(el);
    }
    return out;
  }

  function snapshotPinnedBottom() {
    for (const el of scrollableContainers()) {
      if (el.scrollHeight - el.clientHeight - el.scrollTop <= 48) {
        pinnedBottom.add(el);
      } else {
        pinnedBottom.delete(el);
      }
    }
  }

  function restorePinnedBottom() {
    for (const el of scrollableContainers()) {
      if (pinnedBottom.has(el)) {
        el.scrollTop = el.scrollHeight;
      }
    }
  }

  function keepFocusedVisible() {
    const el = activeEditable();
    if (!el) return;
    restorePinnedBottom();
    const vh = currentViewportHeight();
    if (!Number.isFinite(vh) || vh <= 0) return;
    const rect = el.getBoundingClientRect();
    if (rect.bottom > vh - 8 || rect.top < 0) {
      try { el.scrollIntoView({ block: "center", inline: "nearest" }); } catch (_) {}
    }
  }

  let focusScrollTimer = 0;
  function scheduleKeepFocusedVisible() {
    keepFocusedVisible();
    clearTimeout(focusScrollTimer);
    focusScrollTimer = setTimeout(keepFocusedVisible, 180);
  }

  function isKeyboardPortrait() {
    const portraitScreen = screen.orientation?.type
      ? screen.orientation.type.startsWith("portrait")
      : screen.height > screen.width;
    return portraitScreen && window.innerWidth > window.innerHeight && activeEditable() !== null;
  }

  let imePortraitStyle = null;
  function syncKeyboardPortraitState() {
    const active = isKeyboardPortrait();
    const root = document.documentElement;
    if (!root) return;
    if (active) {
      root.setAttribute("data-browserengine-ime-portrait", "1");
      if (!imePortraitStyle) {
        imePortraitStyle = document.createElement("style");
        imePortraitStyle.textContent =
          'html[data-browserengine-ime-portrait="1"] .rotate-overlay{display:none!important}' +
          'html[data-browserengine-ime-portrait="1"] #app-content{visibility:visible!important;content-visibility:visible!important}';
        (document.head || root).appendChild(imePortraitStyle);
      }
    } else {
      root.removeAttribute("data-browserengine-ime-portrait");
    }
  }

  if (typeof window.matchMedia === "function") {
    const nativeMatchMedia = window.matchMedia.bind(window);
    window.matchMedia = query => {
      const mql = nativeMatchMedia(query);
      if (typeof query !== "string") return mql;
      const normalized = query.replace(/\s+/g, "").toLowerCase();
      const isLandscapeQuery = normalized === "(orientation:landscape)";
      const isPortraitQuery = normalized === "(orientation:portrait)";
      if (!isLandscapeQuery && !isPortraitQuery) return mql;
      return new Proxy(mql, {
        get(target, prop) {
          if (prop === "matches") {
            if (isKeyboardPortrait()) return isPortraitQuery;
            return target.matches;
          }
          const val = Reflect.get(target, prop, target);
          return typeof val === "function" ? val.bind(target) : val;
        }
      });
    };
  }

  function onViewportResize() {
    syncKeyboardPortraitState();
    const vh = currentViewportHeight();
    if (Number.isFinite(vh) && vh < lastViewportHeight - 2) {
      restorePinnedBottom();
    }
    if (Number.isFinite(vh) && vh > 0) lastViewportHeight = vh;
    scheduleKeepFocusedVisible();
  }

  document.addEventListener("pointerdown", snapshotPinnedBottom, true);
  document.addEventListener("focusin", () => {
    snapshotPinnedBottom();
    syncKeyboardPortraitState();
    setTimeout(() => {
      syncKeyboardPortraitState();
      scheduleKeepFocusedVisible();
    }, 80);
    setTimeout(() => {
      syncKeyboardPortraitState();
      keepFocusedVisible();
    }, 350);
  }, true);
  document.addEventListener("focusout", () => setTimeout(syncKeyboardPortraitState, 120), true);
  window.addEventListener("resize", onViewportResize);
  window.visualViewport?.addEventListener("resize", onViewportResize);
})();
