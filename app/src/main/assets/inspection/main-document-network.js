var mainDocumentNetwork = class extends ExtensionAPI {
  getAPI(context) {
    let observing = false;
    const topic = "http-on-opening-request";
    const observe = subject => {
      const channel = subject.QueryInterface(Ci.nsIHttpChannel);
      if (channel.loadInfo.externalContentPolicyType === Ci.nsIContentPolicy.TYPE_DOCUMENT) {
        // A document served entirely from HTTP cache has no live peer IP.
        channel.loadFlags |= Ci.nsIChannel.LOAD_BYPASS_SERVICE_WORKER |
          Ci.nsIRequest.LOAD_BYPASS_CACHE;
      }
    };

    context.callOnClose({
      close() {
        if (observing) Services.obs.removeObserver(observe, topic);
      }
    });

    return {
      mainDocumentNetwork: {
        start() {
          if (observing || !Services.prefs.getBoolPref("browserengine.bypass_service_worker_on_document", false)) {
            return;
          }
          Services.obs.addObserver(observe, topic);
          observing = true;
        }
      }
    };
  }
};
