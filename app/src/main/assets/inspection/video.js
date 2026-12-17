(() => {
  let port;
  let supported = false;
  let pipCapabilityKnown = false;
  let clonedPipSupported = false;
  let inPip = false;
  let clonedPip = false;
  let scheduled = false;
  let controlsVideo = null;

  const send = message => {
    try { port?.postMessage(message); } catch (_) {}
  };

  let pipVideo = null;
  let pipAncestors = [];
  let pipUserPaused = false;
  let origMediaPause = null;
  let bootPip = false;
  let bootSeekSec = 0;
  let bootAutoPlay = false;
  let bootApplied = false;
  let lastTimeSentMs = 0;
  let bigBtnClicked = false;

  const isAdPlaying = () => Boolean(document.querySelector(".ad-showing, .ad-interrupting"));

  const pipTargetAttribute = "data-browserengine-pip-target";
  let pagePipVideo = null;
  let pagePipWindow = null;
  let pendingPagePip = null;
  let lastVideoState = "";
  let shadowVideos = [];
  const watchedVideoRoots = new WeakSet();
  const watchedVideos = new WeakSet();

  function findShadowVideos() {
    const videos = [];
    function visit(root) {
      for (const host of root.querySelectorAll("*")) {
        const shadow = host.shadowRoot;
        if (!shadow) continue;
        if (!watchedVideoRoots.has(shadow)) {
          watchedVideoRoots.add(shadow);
          new MutationObserver(queueRefresh).observe(shadow, {childList: true, subtree: true});
        }
        for (const video of shadow.querySelectorAll("video")) {
          videos.push(video);
          if (!watchedVideos.has(video)) {
            watchedVideos.add(video);
            for (const event of ["playing", "pause", "ended", "loadedmetadata", "emptied"]) {
              video.addEventListener(event, reportVideoState);
            }
          }
        }
        visit(shadow);
      }
    }
    visit(document);
    shadowVideos = videos;
  }

  function currentVideo() {
    const full = document.fullscreenElement;
    const fullscreenVideo = full instanceof HTMLVideoElement ? full : full?.querySelector("video");
    if (fullscreenVideo?.videoWidth) return fullscreenVideo;
    const videos = [...document.querySelectorAll("video"), ...shadowVideos]
      .filter(video => video.isConnected && video.videoWidth > 0);
    return videos.find(video => !video.paused && !video.ended) || videos[0];
  }

  function reportVideoState() {
    const video = pagePipVideo || currentVideo();
    const state = {
      action: "video_state",
      width: video?.videoWidth || 0,
      height: video?.videoHeight || 0,
      playing: Boolean(video && !video.paused && !video.ended && !video.disablePictureInPicture)
    };
    const key = JSON.stringify(state);
    if (port && key !== lastVideoState) {
      lastVideoState = key;
      send(state);
    }
  }

  function notifyPagePip(active) {
    const request = pendingPagePip;
    if (active && request?.kind === "enter") {
      clearTimeout(request.timeout);
      pendingPagePip = null;
      pagePipVideo = request.video;
      pagePipVideo.removeAttribute(pipTargetAttribute);
      const page = window.wrappedJSObject;
      pagePipWindow = new page.EventTarget();
      Object.defineProperties(pagePipWindow, {
        width: {get: exportFunction(() => pagePipVideo?.clientWidth || 0, page)},
        height: {get: exportFunction(() => pagePipVideo?.clientHeight || 0, page)}
      });
      const event = new page.Event("enterpictureinpicture");
      Object.defineProperty(event, "pictureInPictureWindow", {value: pagePipWindow});
      pagePipVideo.dispatchEvent(event);
      request.resolve(pagePipWindow);
    } else if (!active && pagePipVideo) {
      const video = pagePipVideo;
      pagePipVideo = null;
      pagePipWindow = null;
      video.dispatchEvent(new Event("leavepictureinpicture"));
      if (request?.kind === "exit") {
        clearTimeout(request.timeout);
        pendingPagePip = null;
        request.resolve();
      }
    }
  }

  let pagePipApiInstalled = false;

  function installPagePipApi() {
    const page = window.wrappedJSObject;
    const videoPrototype = page?.HTMLVideoElement?.prototype;
    const documentPrototype = page?.Document?.prototype;
    if (!videoPrototype || !documentPrototype || typeof exportFunction !== "function" ||
        pagePipApiInstalled) return;
    pagePipApiInstalled = true;

    function queuePageRequest(kind, video, resolve, reject) {
      if (!port || !supported || pendingPagePip) {
        reject(new page.DOMException("Picture-in-picture is unavailable", "NotSupportedError"));
        return;
      }
      if (video) video.setAttribute(pipTargetAttribute, "");
      const timeout = setTimeout(() => {
        pendingPagePip = null;
        video?.removeAttribute(pipTargetAttribute);
        reject(new page.DOMException("Picture-in-picture did not change", "AbortError"));
      }, 5000);
      pendingPagePip = {kind, video, resolve, reject, timeout};
      if (video) {
        send({action: "video_state", width: video.videoWidth, height: video.videoHeight,
          playing: !video.paused && !video.ended});
      }
      send({action: kind === "enter" ? "page_pip" : "page_pip_exit"});
    }

    Object.defineProperties(documentPrototype, {
      pictureInPictureEnabled: {configurable: true, get: exportFunction(() => !pipCapabilityKnown || clonedPipSupported, page)},
      pictureInPictureElement: {configurable: true, get: exportFunction(() => pagePipVideo?.wrappedJSObject || pagePipVideo, page)},
      exitPictureInPicture: {configurable: true, value: exportFunction(function() {
        return new page.Promise(exportFunction((resolve, reject) => {
          if (!pagePipVideo) return reject(new page.DOMException("No video is in picture-in-picture", "InvalidStateError"));
          queuePageRequest("exit", null, resolve, reject);
        }, page));
      }, page)}
    });
    Object.defineProperty(videoPrototype, "requestPictureInPicture", {
      configurable: true,
      value: exportFunction(function() {
        const video = this;
        return new page.Promise(exportFunction((resolve, reject) => {
          if (!video.isConnected || !video.videoWidth || video.disablePictureInPicture ||
              video.hasAttribute("disablepictureinpicture")) {
            return reject(new page.DOMException("Video is not eligible", "InvalidStateError"));
          }
          if (navigator.userActivation && !navigator.userActivation.isActive) {
            return reject(new page.DOMException("A user gesture is required", "NotAllowedError"));
          }
          queuePageRequest("enter", video, resolve, reject);
        }, page));
      }, page)
    });
  }

  let pagePipApiFailed = false;
  try { installPagePipApi(); } catch (_) { pagePipApiFailed = true; }


  function tryAutoPlay(v) {
    if (!v || !v.paused || v.ended) return;
    const rawV = v.wrappedJSObject || v;
    if (!bigBtnClicked) {
      const bigBtn = document.querySelector(".vjs-big-play-button, .ytp-large-play-button, button[aria-label='Play']");
      if (bigBtn) {
        bigBtnClicked = true;
        try { bigBtn.click(); } catch (_) {}
      }
    }
    try {
      const p = rawV.play ? rawV.play() : v.play?.();
      if (p && typeof p.catch === "function") {
        p.catch(() => {
          try {
            const wasMuted = rawV.muted;
            rawV.muted = true;
            const p2 = rawV.play ? rawV.play() : v.play?.();
            if (p2 && typeof p2.then === "function") {
              p2.then(() => {
                setTimeout(() => { try { rawV.muted = wasMuted; } catch (_) {} }, 150);
              }).catch(() => {});
            }
          } catch (_) {}
        });
      }
    } catch (_) {}
  }

  function applyBootToVideo(v) {
    if (!bootPip || !v) return;
    if (!inPip || pipVideo !== v) presentPip(true);
    if (v.ended) return;
    if (isAdPlaying()) {
      if (bootAutoPlay && v.paused && !pipUserPaused && v.currentTime < 0.5) tryAutoPlay(v);
      return;
    }
    if (!bootApplied && v.readyState >= 1) {
      bootApplied = true;
      try {
        if (bootSeekSec > 0 && (!v.duration || bootSeekSec < v.duration) && Math.abs(v.currentTime - bootSeekSec) > 1.5) {
          v.currentTime = bootSeekSec;
        }
        if (bootAutoPlay && !pipUserPaused) tryAutoPlay(v);
      } catch (_) {}
    } else if (bootAutoPlay && v.paused && !pipUserPaused && v.currentTime < 0.5) {
      tryAutoPlay(v);
    }
  }

  function setPipPlaceholder(active, seekSec, resume) {
    const existing = document.getElementById("browserengine-pip-placeholder");
    const v = pipVideo || document.querySelector("video");
    if (active) {
      if (v) {
        if (typeof v.currentTime === "number" && !Number.isNaN(v.currentTime)) {
          send({action: "pip_time", currentTime: v.currentTime});
        }
        const rawV = v.wrappedJSObject || v;
        try { origMediaPause ? origMediaPause.call(rawV) : rawV.pause?.(); } catch (_) {}
        const host = v.parentElement || document.body;
        if (host && !existing) {
          if (getComputedStyle(host).position === "static") {
            host.style.position = "relative";
          }
          const el = document.createElement("div");
          el.id = "browserengine-pip-placeholder";
          el.className = "browserengine-pip-placeholder";
          el.textContent = "Already Playing on PiP";
          host.appendChild(el);
        }
      }
    } else {
      existing?.remove();
      if (v) {
        try {
          const rawV = v.wrappedJSObject || v;
          const player = window.wrappedJSObject?.document?.getElementById?.("movie_player");
          const hasSeek = typeof seekSec === "number" && seekSec > 0;
          if (hasSeek) {
            if (player && typeof player.seekTo === "function") {
              try { player.seekTo(seekSec, true); } catch (_) {}
            }
            if (Math.abs(v.currentTime - seekSec) > 1.5) {
              v.currentTime = seekSec;
            }
            const resync = () => {
              if (Math.abs(v.currentTime - seekSec) > 2.0) {
                try {
                  if (player && typeof player.seekTo === "function") player.seekTo(seekSec, true);
                  v.currentTime = seekSec;
                } catch (_) {}
              }
            };
            v.addEventListener("playing", resync, {once: true});
            setTimeout(resync, 250);
          }
          if (resume) {
            if (player && typeof player.playVideo === "function") {
              try { player.playVideo(); } catch (_) {}
            }
            (rawV.play ? rawV.play() : v.play?.())?.catch?.(() => {});
          }
        } catch (_) {}
      }
    }
  }
  function presentPip(enabled) {
    inPip = enabled;
    document.documentElement?.classList.toggle("browserengine-pip", enabled);
    if (enabled) {
      pipUserPaused = false;
      const fullscreen = document.fullscreenElement;
      const video = (fullscreen instanceof HTMLVideoElement ? fullscreen : fullscreen?.querySelector("video"))
        || document.querySelector("video");
      if (video) {
        pipVideo = video;
        video.classList.add("browserengine-pip-video");
        let parent = video.parentElement;
        while (parent && parent !== document.documentElement) {
          parent.classList.add("browserengine-pip-ancestor");
          pipAncestors.push(parent);
          parent = parent.parentElement;
        }
        if (video.controls) {
          controlsVideo = video;
          video.controls = false;
        }
      }
    } else {
      pipUserPaused = false;
      for (const ancestor of pipAncestors) ancestor.classList.remove("browserengine-pip-ancestor");
      pipAncestors = [];
      if (pipVideo) {
        const v = pipVideo;
        const rawV = v.wrappedJSObject || v;
        const wasPlaying = !v.paused;
        v.classList.remove("browserengine-pip-video");
        pipVideo = null;
        if (wasPlaying) {
          try {
            if (origMediaPause) {
              origMediaPause.call(rawV);
              setTimeout(() => { (rawV.play ? rawV.play() : v.play?.())?.catch?.(() => {}); }, 120);
            } else {
              const pageWin = window.wrappedJSObject;
              const Evt = pageWin?.Event || Event;
              rawV.dispatchEvent(new Evt("play"));
              rawV.dispatchEvent(new Evt("playing"));
            }
          } catch (_) {}
        }
      }
      if (controlsVideo) {
        controlsVideo.controls = true;
        controlsVideo = null;
      }
    }
  }

  function connect() {
    try {
      const connection = browser.runtime.connectNative("video");
      port = connection;
      connection.onMessage.addListener(message => {
        if (message?.action === "page_pip_rejected") {
          const request = pendingPagePip;
          pendingPagePip = null;
          if (request) {
            request.video?.removeAttribute(pipTargetAttribute);
            clearTimeout(request.timeout);
            request.reject(new window.wrappedJSObject.DOMException("Android rejected picture-in-picture", "AbortError"));
          }
          return;
        }
        if (message?.action === "pip_boot") {
          bootPip = true;
          bootSeekSec = Number(message.seekSec) || 0;
          bootAutoPlay = Boolean(message.autoPlay);
          bootApplied = false;
          presentPip(true);
          applyBootToVideo(pipVideo || document.querySelector("video"));
          return;
        }
        if (message?.action === "pip_placeholder") {
          setPipPlaceholder(Boolean(message.active), Number(message.seekSec) || 0, Boolean(message.resume));
          return;
        }
        if (message?.action === "play") {
          pipUserPaused = false;
          (pipVideo || document.querySelector("video"))?.play?.();
          return;
        }
        if (message?.action === "pause") {
          pipUserPaused = true;
          const v = pipVideo || document.querySelector("video");
          const rawV = v?.wrappedJSObject || v;
          if (rawV) (origMediaPause ? origMediaPause.call(rawV) : rawV.pause?.());
          return;
        }
        if (message?.action === "fill_login") {
          const passField = document.querySelector("input[type='password']");
          if (passField) {
            const form = passField.form || passField.closest("form") || document;
            const userField = Array.from(form.querySelectorAll("input"))
              .find(i => i !== passField && !i.disabled && ["text", "email", "tel", ""].includes((i.type || "").toLowerCase()));
            const setVal = (el, val) => {
              const proto = Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, "value");
              proto?.set?.call(el, val);
              el.dispatchEvent(new Event("input", {bubbles: true}));
              el.dispatchEvent(new Event("change", {bubbles: true}));
            };
            if (userField && message.username) setVal(userField, message.username);
            if (message.password) setVal(passField, message.password);
          }
          return;
        }
        if (!pipCapabilityKnown && pagePipApiFailed) {
          send({action: "page_pip_diagnostic", stage: "page_api_install_failed"});
        }
        pipCapabilityKnown = true;
        supported = message.supported;
        clonedPipSupported = Boolean(message.clonedPipSupported);
        const wasClonedPip = clonedPip;
        clonedPip = Boolean(message.clonedPip);
        document.documentElement?.classList.toggle("browserengine-cloned-pip", clonedPip);
        if (!wasClonedPip && clonedPip && !pipUserPaused) {
          const v = pipVideo || document.querySelector("video");
          if (v && !v.ended) {
            const ensurePlay = () => {
              if (!clonedPip || pipUserPaused || v.ended || !v.paused) return;
              const rawV = v.wrappedJSObject || v;
              try { (rawV.play ? rawV.play() : v.play?.())?.catch?.(() => {}); } catch (_) {}
            };
            setTimeout(ensurePlay, 100);
            setTimeout(ensurePlay, 300);
          }
        }
        if (wasClonedPip && !clonedPip && !pipUserPaused) {
          const v = pipVideo || document.querySelector("video");
          if (v && !v.ended && v.paused) {
            const rawV = v.wrappedJSObject || v;
            try { (rawV.play ? rawV.play() : v.play?.())?.catch?.(() => {}); } catch (_) {}
          }
        }
        if (inPip !== message.inPip) presentPip(message.inPip);
        notifyPagePip(Boolean(message.pipActive));
        reportVideoState();
        queueRefresh();
      });
      connection.onDisconnect.addListener(() => {
        if (port !== connection) return;
        port = null;
        supported = false;
        lastVideoState = "";
        if (pendingPagePip) {
          const request = pendingPagePip;
          pendingPagePip = null;
          clearTimeout(request.timeout);
          request.video?.removeAttribute(pipTargetAttribute);
          request.reject(new window.wrappedJSObject.DOMException("PiP was disconnected", "AbortError"));
        }
        notifyPagePip(false);
        presentPip(false);
        queueRefresh();
      });
    } catch (_) {}
  }

  function makePipButton(player) {
    const button = document.createElement("button");
    button.className = "vjs-control vjs-button browserengine-vjs-pip";
    button.type = "button";
    button.title = "Picture-in-picture";
    button.setAttribute("aria-label", button.title);
    const svg = document.createElementNS("http://www.w3.org/2000/svg", "svg");
    svg.setAttribute("viewBox", "0 0 24 24");
    svg.setAttribute("aria-hidden", "true");
    const path = document.createElementNS(svg.namespaceURI, "path");
    path.setAttribute("d", "M3 4h18a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H3a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2zm0 2v12h18V6zm9 5h7v5h-7z");
    path.setAttribute("fill-rule", "evenodd");
    svg.append(path);
    button.append(svg);
    button.addEventListener("click", event => {
      event.stopPropagation();
      send("pip");
    });
    return button;
  }

  function refresh() {
    scheduled = false;
    if (clonedPipSupported) {
      findShadowVideos();
      reportVideoState();
    }
    for (const bar of document.querySelectorAll(".video-js .vjs-control-bar")) {
      const player = bar.closest(".video-js");
      if (!player?.querySelector("video")) continue;
      let button = bar.querySelector(".browserengine-vjs-pip");
      const playerButton = bar.querySelector(
        ".vjs-picture-in-picture-control:not(.vjs-hidden):not(.vjs-disabled):not([disabled]):not([aria-disabled='true']):not([hidden])"
      );
      const useFallback = supported && (!playerButton || getComputedStyle(playerButton).display === "none");
      bar.classList.toggle("browserengine-vjs-pip-fallback", useFallback);
      if (!useFallback) {
        button?.remove();
        continue;
      }
      if (!button) {
        button = makePipButton(player);
        bar.insertBefore(button, bar.querySelector(".vjs-fullscreen-control"));
      }
      if (button) {
        button.setAttribute("aria-pressed", String(clonedPip));
        button.title = clonedPip ? "Exit picture-in-picture" : "Picture-in-picture";
        button.setAttribute("aria-label", button.title);
        button.style.color = clonedPip ? "#8ab4f8" : "";
      }
    }
  }

  let refreshTimer = 0;
  function queueRefresh() {
    if (scheduled || refreshTimer) return;
    scheduled = true;
    refreshTimer = setTimeout(() => {
      refreshTimer = 0;
      requestAnimationFrame(refresh);
    }, 250);
  }

  const isPip = () => Boolean(
    document.documentElement?.classList.contains("browserengine-pip") ||
    document.documentElement?.classList.contains("browserengine-cloned-pip")
  );

  try {
    const pageWin = window.wrappedJSObject;
    if (pageWin && typeof exportFunction === "function") {
      const docProto = pageWin.Document?.prototype;
      if (docProto) {
        const origHidden = Object.getOwnPropertyDescriptor(docProto, "hidden")?.get;
        const hiddenGetter = exportFunction(function() {
          return isPip() ? false : Boolean(origHidden ? origHidden.call(this) : false);
        }, pageWin);
        Object.defineProperty(docProto, "hidden", {
          configurable: true,
          enumerable: true,
          get: hiddenGetter
        });
        Object.defineProperty(docProto, "webkitHidden", {
          configurable: true,
          enumerable: true,
          get: hiddenGetter
        });
        const origVis = Object.getOwnPropertyDescriptor(docProto, "visibilityState")?.get;
        const visGetter = exportFunction(function() {
          return isPip() ? "visible" : (origVis ? origVis.call(this) : "visible");
        }, pageWin);
        Object.defineProperty(docProto, "visibilityState", {
          configurable: true,
          enumerable: true,
          get: visGetter
        });
        Object.defineProperty(docProto, "webkitVisibilityState", {
          configurable: true,
          enumerable: true,
          get: visGetter
        });
        const origHasFocus = docProto.hasFocus;
        Object.defineProperty(docProto, "hasFocus", {
          configurable: true,
          value: exportFunction(function() {
            return isPip() ? true : Boolean(origHasFocus ? origHasFocus.call(this) : true);
          }, pageWin)
        });
      }
      const etProto = pageWin.EventTarget?.prototype;
      if (etProto) {
        const origAdd = etProto.addEventListener;
        const blockedEvents = new Set(["visibilitychange", "webkitvisibilitychange", "mozvisibilitychange", "blur", "pagehide", "freeze"]);
        Object.defineProperty(etProto, "addEventListener", {
          configurable: true,
          writable: true,
          value: exportFunction(function(type, fn, opts) {
            if (blockedEvents.has(type) && typeof fn === "function") {
              const wrapped = exportFunction(function(e) {
                if (!isPip()) return fn.call(this, e);
              }, pageWin);
              return origAdd.call(this, type, wrapped, opts);
            }
            return origAdd.call(this, type, fn, opts);
          }, pageWin)
        });
      }
      const mediaProto = pageWin.HTMLMediaElement?.prototype;
      if (mediaProto && typeof mediaProto.pause === "function") {
        origMediaPause = mediaProto.pause;
        Object.defineProperty(mediaProto, "pause", {
          configurable: true,
          writable: true,
          value: exportFunction(function() {
            if (isPip() && !pipUserPaused) return;
            return origMediaPause.call(this);
          }, pageWin)
        });
      }
    }
  } catch (_) {}

  for (const evt of ["visibilitychange", "webkitvisibilitychange", "blur", "pagehide"]) {
    window.addEventListener(evt, event => {
      if (isPip()) event.stopImmediatePropagation();
    }, true);
    document.addEventListener(evt, event => {
      if (isPip()) event.stopImmediatePropagation();
    }, true);
  }

  let draftLogin = null;
  let activePassField = null;
  let lastSentKey = "";
  const userStoreKey = "be_last_user:" + location.origin;

  function isUsernameInput(el) {
    if (!(el instanceof HTMLInputElement) || el.disabled || el.readOnly) return false;
    const t = (el.type || "").toLowerCase();
    if (!["text", "email", "tel", ""].includes(t)) return false;
    if (t === "email") return true;
    const hint = ((el.autocomplete || "") + " " + (el.name || "") + " " + (el.id || "") + " " + (el.placeholder || "")).toLowerCase();
    return /user|email|login|account|identifier|phone|cpf|nick/.test(hint);
  }

  function findUsernameFor(passField, scope) {
    const form = passField?.form || passField?.closest?.("form");
    const root = form || passField?.parentElement?.parentElement?.parentElement || scope || document;
    const inputs = Array.from(root.querySelectorAll("input"));
    const passIdx = inputs.indexOf(passField);
    const beforePass = passIdx > 0 ? inputs.slice(0, passIdx).reverse() : inputs;
    const candidates = beforePass.filter(i =>
      i !== passField && !i.disabled && !i.readOnly &&
      ["text", "email", "tel", ""].includes((i.type || "").toLowerCase())
    );
    const exact = candidates.find(i => isUsernameInput(i) && i.value);
    if (exact?.value) return exact.value;
    if (form) {
      const fallback = candidates.find(i => i.value && !/lang|search|query|captcha|code/i.test((i.name || "") + " " + (i.id || "") + " " + (i.placeholder || "")));
      if (fallback?.value) return fallback.value;
    }
    try { return sessionStorage.getItem(userStoreKey) || ""; } catch (_) { return ""; }
  }

  function captureDraft(scope) {
    const root = scope || document;
    const passField = (activePassField && root.contains?.(activePassField) && activePassField.value)
      ? activePassField
      : root.querySelector?.("input[type='password']");
    if (passField && passField.value) {
      activePassField = passField;
      draftLogin = {
        origin: location.origin,
        username: findUsernameFor(passField, root),
        password: passField.value
      };
    }
  }

  function commitDraft(scope) {
    captureDraft(scope);
    if (!draftLogin || !draftLogin.password) return;
    const key = draftLogin.origin + "\n" + draftLogin.username + "\n" + draftLogin.password;
    if (key === lastSentKey) return;
    lastSentKey = key;
    send({action: "login_submit", ...draftLogin});
    draftLogin = null;
    activePassField = null;
  }

  function isLoginFocusTarget(target) {
    if (!(target instanceof HTMLInputElement) || target.disabled || target.readOnly) return false;
    const t = (target.type || "").toLowerCase();
    return t === "password" || isUsernameInput(target) ||
      (["text", "email", "tel", ""].includes(t) && Boolean(document.querySelector("input[type='password']")));
  }

  document.addEventListener("focusin", event => {
    if (isLoginFocusTarget(event.target)) {
      send({action: "login_focus", domain: location.origin || location.host});
    } else {
      send({action: "login_blur"});
    }
  }, true);

  document.addEventListener("focusout", () => {
    setTimeout(() => {
      if (!isLoginFocusTarget(document.activeElement)) {
        send({action: "login_blur"});
      }
    }, 120);
  }, true);

  document.addEventListener("input", event => {
    const target = event.target;
    if (!(target instanceof HTMLInputElement)) return;
    const t = (target.type || "").toLowerCase();
    if (t === "password") {
      if (target.value) {
        activePassField = target;
        draftLogin = {
          origin: location.origin,
          username: findUsernameFor(target),
          password: target.value
        };
      }
    } else if (isUsernameInput(target) && target.value) {
      try { sessionStorage.setItem(userStoreKey, target.value); } catch (_) {}
      if (activePassField?.value) {
        draftLogin = { origin: location.origin, username: target.value, password: activePassField.value };
      }
    }
  }, true);

  document.addEventListener("change", event => {
    const target = event.target;
    if (target instanceof HTMLInputElement && (target.type || "").toLowerCase() === "password") {
      captureDraft(target.form || document);
    }
  }, true);

  document.addEventListener("submit", event => {
    commitDraft(event.target);
  }, true);

  document.addEventListener("keydown", event => {
    if (event.key === "Enter" && (draftLogin?.password || document.querySelector("input[type='password']")?.value)) {
      commitDraft(event.target?.form || document);
    }
  }, true);

  document.addEventListener("click", event => {
    const btn = event.target?.closest?.("button, input[type='submit'], input[type='button'], [role='button'], a");
    if (!btn) return;
    if (activePassField && (btn === activePassField || btn.contains(activePassField))) return;
    const hint = ((btn.getAttribute("aria-label") || "") + " " + (btn.title || "") + " " + (btn.className || "")).toLowerCase();
    if (/show|hide|eye|toggle|reveal|mask|clear|forgot|reset|register|signup|create|cancel|back|close|lang/.test(hint)) return;
    const text = ((btn.innerText || btn.value || btn.getAttribute("aria-label") || "")).toLowerCase();
    const form = btn.form || btn.closest?.("form");
    const isSubmitLike = btn.type === "submit" || Boolean(form && btn.tagName === "BUTTON") ||
      /log\s*in|sign\s*in|entrar|submit|ok|next|continue|auth|acessar|enviar|conectar|login/.test(text);
    if (!isSubmitLike) return;
    if (draftLogin?.password || (form || document).querySelector("input[type='password']")?.value) {
      commitDraft(form || document);
    }
  }, true);

  window.addEventListener("hashchange", () => { if (draftLogin?.password) commitDraft(document); });
  window.addEventListener("beforeunload", () => { if (draftLogin?.password) commitDraft(document); });

  connect();
  document.addEventListener("DOMContentLoaded", queueRefresh, {once: true});
  window.addEventListener("pageshow", () => { if (!port) connect(); });
  window.addEventListener("pagehide", () => {
    if (draftLogin?.password) commitDraft(document);
    const previous = port;
    port = null;
    previous?.disconnect();
    const request = pendingPagePip;
    pendingPagePip = null;
    if (request) {
      clearTimeout(request.timeout);
      request.video?.removeAttribute(pipTargetAttribute);
      request.reject(new window.wrappedJSObject.DOMException("The page was hidden", "AbortError"));
    }
    notifyPagePip(false);
    lastVideoState = "";
    presentPip(false);
  });
  document.addEventListener("timeupdate", event => {
    const v = event.target;
    if (!(v instanceof HTMLVideoElement)) return;
    if (bootPip && !bootApplied && !isAdPlaying()) applyBootToVideo(v);
    if (isAdPlaying()) return;
    const now = Date.now();
    const intervalMs = isPip() ? 300 : 2000;
    if (now - lastTimeSentMs >= intervalMs) {
      lastTimeSentMs = now;
      send({action: "pip_time", currentTime: v.currentTime || 0});
    }
  }, true);

  document.addEventListener("loadedmetadata", event => {
    if (bootPip && event.target instanceof HTMLVideoElement) applyBootToVideo(event.target);
  }, true);

  document.addEventListener("canplay", event => {
    const v = event.target;
    if (!(v instanceof HTMLVideoElement) || !v.paused || v.ended || pipUserPaused) return;
    if (bootPip && bootAutoPlay) {
      tryAutoPlay(v);
    } else if (clonedPip) {
      const rawV = v.wrappedJSObject || v;
      try { (rawV.play ? rawV.play() : v.play?.())?.catch?.(() => {}); } catch (_) {}
    }
  }, true);

  for (const event of ["playing", "pause", "ended", "loadedmetadata", "emptied", "fullscreenchange"]) {
    document.addEventListener(event, reportVideoState, true);
  }
  document.addEventListener("fullscreenchange", queueRefresh);
  new MutationObserver(mutations => {
    if (mutations.every(mutation => mutation.type === "attributes" &&
        !mutation.target.matches?.(".vjs-picture-in-picture-control"))) return;
    queueRefresh();
    if (bootPip) applyBootToVideo(pipVideo || document.querySelector("video"));
    if (draftLogin?.password && activePassField && !document.contains(activePassField)) {
      commitDraft(document);
    }
  }).observe(document, {
    childList: true,
    subtree: true,
    attributes: true,
    attributeFilter: ["class", "disabled", "aria-disabled", "hidden", "style"]
  });
})();
