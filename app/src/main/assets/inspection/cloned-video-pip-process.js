(() => {
  let source;
  let references;
  try {
    source = ChromeUtils.importESModule(
      "resource:///actors/GeckoViewPictureInPictureSourceChild.sys.mjs"
    ).GeckoViewPictureInPictureSourceChild.prototype;
    references = ChromeUtils.importESModule(
      "resource://gre/modules/ContentDOMReference.sys.mjs"
    ).ContentDOMReference;
  } catch (_) {
    return; // The legacy GeckoView has no cloned PiP actor.
  }

  const marker = "data-browserengine-pip-target";
  const findOriginal = source.findVideo;
  function* videos(root) {
    yield* root.querySelectorAll("video");
    for (const element of root.querySelectorAll("*")) {
      if (element.shadowRoot) yield* videos(element.shadowRoot);
    }
  }

  function findVideo() {
    const doc = this.document;
    if (!doc) return null;
    let selected = null;
    let playing = null;
    let paused = null;
    for (const video of videos(doc)) {
      if (!video.videoWidth || !video.videoHeight || video.disablePictureInPicture ||
          video.hasAttribute("disablepictureinpicture")) continue;
      if (video.hasAttribute(marker)) {
        selected = video;
        break;
      }
      if (video.getRootNode() === doc) continue;
      if (!video.paused && !playing) playing = video;
      if (video.played.length && !paused) paused = video;
    }
    if (selected) return {videoRef: references.get(selected), paused: selected.paused};
    const original = findOriginal.call(this);
    if (original && !original.paused) return original;
    if (playing) return {videoRef: references.get(playing), paused: false};
    return original ?? (paused ? {videoRef: references.get(paused), paused: true} : null);
  }

  source.findVideo = findVideo;
  function uninstall() {
    if (source.findVideo === findVideo) source.findVideo = findOriginal;
    removeMessageListener("BrowserEngine:RemovePipSelector", uninstall);
  }
  addMessageListener("BrowserEngine:RemovePipSelector", uninstall);
})();
