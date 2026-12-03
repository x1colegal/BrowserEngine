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

  let lastSentActive = null;
  let lastSentRatio = -1;
  let focusOutTimer = 0;

  function keepFocusedVisible() {
    const el = activeEditable();
    if (!el) return;
    const vh = window.innerHeight || document.documentElement?.clientHeight || 0;
    if (vh <= 0) return;
    const rect = el.getBoundingClientRect();
    if (rect.bottom > vh - 8 || rect.top < 0) {
      try { el.scrollIntoView({ block: "nearest", inline: "nearest" }); } catch (_) {}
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
    const rect = el.getBoundingClientRect();
    const bottomRatio = Math.max(0, Math.min(1, rect.bottom / vh));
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
    keepFocusedVisible();
    reportFocusedRect();
    setTimeout(() => {
      keepFocusedVisible();
      reportFocusedRect();
    }, 80);
  }, true);
  document.addEventListener("input", () => {
    reportFocusedRect();
  }, true);
  document.addEventListener("focusout", () => {
    clearTimeout(focusOutTimer);
    focusOutTimer = setTimeout(() => {
      if (!activeEditable()) reportFocusedRect();
    }, 150);
  }, true);

  let lastPullAtTop = null;
  function sendPullState(atTop) {
    if (window !== window.top || lastPullAtTop === atTop) return;
    lastPullAtTop = atTop;
    browser.runtime.sendNativeMessage("connection", {
      event: "pull_state",
      atTop
    }).catch(() => {});
  }

  function isTargetAtTop(target) {
    const winY = window.scrollY || window.pageYOffset ||
      document.documentElement?.scrollTop || document.body?.scrollTop || 0;
    if (winY > 1) return false;
    let el = target && target.nodeType === 1 ? target : target?.parentElement;
    while (el) {
      if (el.isContentEditable || /^(INPUT|TEXTAREA|SELECT)$/.test(el.tagName)) return false;
      if ((el.scrollTop || 0) > 1) return false;
      el = el.parentElement;
    }
    return true;
  }

  document.addEventListener("touchstart", e => {
    const atTop = isTargetAtTop(e.target);
    lastPullAtTop = atTop;
    if (window === window.top) {
      browser.runtime.sendNativeMessage("connection", {
        event: "pull_state",
        atTop
      }).catch(() => {});
    }
  }, { capture: true, passive: true });
  document.addEventListener("scroll", e => {
    const target = e.target === document ? document.scrollingElement : e.target;
    if (target && (target.scrollTop || 0) > 1) {
      sendPullState(false);
    } else if ((window.scrollY || window.pageYOffset || 0) <= 1) {
      sendPullState(true);
    }
  }, { capture: true, passive: true });
})();
