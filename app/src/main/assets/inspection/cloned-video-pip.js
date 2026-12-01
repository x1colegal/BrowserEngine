var clonedVideoPip = class extends ExtensionAPI {
  getAPI(context) {
    const script = this.extension.rootURI.resolve("cloned-video-pip-process.js");
    let started = false;
    context.callOnClose({
      close() {
        if (!started) return;
        Services.ppmm.removeDelayedProcessScript(script);
        Services.ppmm.broadcastAsyncMessage("BrowserEngine:RemovePipSelector");
      }
    });
    return {
      clonedVideoPip: {
        start() {
          if (started) return;
          Services.ppmm.loadProcessScript(script, true);
          started = true;
        }
      }
    };
  }
};
