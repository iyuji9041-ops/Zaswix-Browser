(function () {
  const INITIAL_RETRY_DELAY_MS = 2000;
  const MAX_RETRY_DELAY_MS = 30000;
  const MIN_DIRECT_BYTES = 150 * 1024;

  let port = null;
  let retryDelayMs = INITIAL_RETRY_DELAY_MS;
  let retryTimerId = null;
  let adBlockerEnabled = true;

  const AD_HOSTS = new Set([
    "doubleclick.net",
    "googlesyndication.com",
    "googleadservices.com",
    "adservice.google.com",
    "pagead2.googlesyndication.com",
    "tpc.googlesyndication.com",
    "amazon-adsystem.com",
    "adnxs.com",
    "appnexus.com",
    "criteo.com",
    "criteo.net",
    "pubmatic.com",
    "rubiconproject.com",
    "openx.net",
    "casalemedia.com",
    "taboola.com",
    "outbrain.com",
    "mgid.com",
    "adskeeper.com",
    "revcontent.com",
    "popads.net",
    "popcash.net",
    "propellerads.com",
    "propellerclick.com",
    "propu.sh",
    "adsterra.com",
    "adsterratools.com",
    "profitabledisplaynetwork.com",
    "topcreativeformat.com",
    "highperformanceformat.com",
    "exoclick.com",
    "exosrv.com",
    "realsrv.com",
    "trafficjunky.net",
    "juicyads.com",
    "clickadu.com",
    "hilltopads.net",
    "adcash.com",
    "acscdn.com",
    "onclkds.com",
    "onclickalgo.com",
    "bidgear.com",
    "adf.ly",
    "bc.vc",
    "ouo.io",
    "sh.st",
    "linkvertise.com",
    "shorte.st",
    "moatads.com",
    "scorecardresearch.com",
    "quantserve.com",
    "chartbeat.com",
    "adsafeprotected.com",
    "2mdn.net",
    "yieldmo.com",
    "teads.tv",
    "sharethrough.com",
    "smartadserver.com",
    "adform.net",
    "advertising.com",
    "media.net",
    "bidswitch.net",
    "lijit.com",
    "contextweb.com",
    "spotxchange.com",
    "springserve.com",
    "monetag.com",
    "alwingulla.com",
    "pushwhy.com",
    "notifpush.com",
    "galaksion.com",
    "richads.com",
    "push.house",
    "evadav.com",
    "admaven.com",
    "a-ads.com",
    "coinzilla.com",
    "hotjar.com",
    "mouseflow.com",
    "fullstory.com",
    "branch.io",
    "appsflyer.com",
    "adjust.com",
    "googlesyndication.cn"
  ]);

  const AD_URL_REGEX = /(\/pagead\/|\/popunder|\/popupad|\/vast\.xml|\/vmap\.xml|\/prebid|\/afu\.php|\/adsense|\/adserver|\/gpt\/pubads|show_ads\.js|popunder\.js|popads\.js)/i;
  const SEGMENT_EXT_REGEX = /\.(ts|m4s|aac|vtt|srt|key)(\?.*|#.*)?$/i;
  const MEDIA_EXT_REGEX = /\.(mp4|m4v|webm|mkv|mov|m3u8|mpd|mp3|m4a|ogg|opus|flac|wav)(\?.*|#.*)?$/i;

  const sentMediaCache = new Map();

  function scheduleReconnect() {
    if (retryTimerId !== null) return;
    const delay = retryDelayMs;
    retryDelayMs = Math.min(retryDelayMs * 2, MAX_RETRY_DELAY_MS);
    retryTimerId = setTimeout(() => {
      retryTimerId = null;
      connectBridge();
    }, delay);
  }

  function connectBridge() {
    if (retryTimerId !== null) {
      clearTimeout(retryTimerId);
      retryTimerId = null;
    }
    if (port !== null) return;
    try {
      const nextPort = browser.runtime.connectNative("zaswix_media_bg");
      port = nextPort;
      retryDelayMs = INITIAL_RETRY_DELAY_MS;
      nextPort.onMessage.addListener((msg) => {
        if (!msg || typeof msg !== "object") return;
        if (msg.type === "SET_ADBLOCK" && typeof msg.enabled === "boolean") {
          adBlockerEnabled = msg.enabled;
        }
      });
      nextPort.onDisconnect.addListener(() => {
        if (port === nextPort) port = null;
        scheduleReconnect();
      });
    } catch (_) {
      port = null;
      scheduleReconnect();
    }
  }

  connectBridge();

  function getHost(rawUrl) {
    try {
      return (new URL(rawUrl).hostname || "").toLowerCase().replace(/^www\./, "");
    } catch (_) {
      return "";
    }
  }

  function matchesAdHost(host) {
    if (!host) return false;
    if (AD_HOSTS.has(host)) return true;
    const parts = host.split(".");
    for (let i = 1; i < parts.length - 1; i++) {
      const suffix = parts.slice(i).join(".");
      if (AD_HOSTS.has(suffix)) return true;
    }
    return false;
  }

  const MULTI_PART_SUFFIXES = new Set([
    "co.uk", "org.uk", "gov.uk", "ac.uk", "co.in", "net.in", "org.in", "gov.in",
    "com.au", "net.au", "org.au", "co.jp", "ne.jp", "or.jp", "com.br", "co.nz",
    "github.io", "gitlab.io", "pages.dev", "vercel.app", "netlify.app", "appspot.com",
    "cloudfront.net", "azurewebsites.net", "herokuapp.com", "blogspot.com", "wordpress.com"
  ]);

  function registrableRoot(host) {
    const parts = host.split(".").filter(Boolean);
    if (parts.length <= 2) return parts.join(".");
    const lastTwo = parts.slice(-2).join(".");
    return (MULTI_PART_SUFFIXES.has(lastTwo) && parts.length >= 3)
      ? parts.slice(-3).join(".")
      : lastTwo;
  }

  function sameRootSite(hostA, hostB) {
    if (!hostA || !hostB) return false;
    if (hostA === hostB) return true;
    const rootA = registrableRoot(hostA);
    const rootB = registrableRoot(hostB);
    return Boolean(rootA && rootA === rootB);
  }

  if (browser.tabs && browser.tabs.onRemoved) {
    browser.tabs.onRemoved.addListener((tabId) => {
      const prefix = `${tabId}|`;
      for (const key of sentMediaCache.keys()) {
        if (key.startsWith(prefix)) sentMediaCache.delete(key);
      }
    });
  }

  if (browser.webRequest && browser.webRequest.onBeforeRequest) {
    browser.webRequest.onBeforeRequest.addListener(
      (details) => {
        if (!adBlockerEnabled || !details || !details.url) return {};
        const url = details.url;
        if (!url.startsWith("http://") && !url.startsWith("https://")) return {};

        const targetHost = getHost(url);
        if (!targetHost) return {};

        if (matchesAdHost(targetHost)) {
          return { cancel: true };
        }

        if (details.type !== "main_frame") {
          const originHost = getHost(details.documentUrl || details.originUrl || "");
          if (originHost && !sameRootSite(targetHost, originHost) && AD_URL_REGEX.test(url)) {
            return { cancel: true };
          }
        }
        return {};
      },
      {
        urls: ["<all_urls>"],
        types: ["main_frame", "sub_frame", "script", "xmlhttprequest", "ping", "beacon", "object", "media", "other"]
      },
      ["blocking"]
    );
  }

  function inferKind(contentType, url) {
    const ct = (contentType || "").split(";")[0].trim().toLowerCase();
    const lowerUrl = (url || "").toLowerCase();
    if (ct.includes("mpegurl") || /\.m3u8(\?|#|$)/i.test(lowerUrl)) return "hls";
    if (ct.includes("dash+xml") || /\.mpd(\?|#|$)/i.test(lowerUrl)) return "dash";
    if (ct === "audio/mpeg" || /\.mp3(\?|#|$)/i.test(lowerUrl)) return "audio";
    if (ct.startsWith("audio/")) return "audio";
    return "video";
  }

  function isSniffableMediaResponse(details) {
    const url = details.url || "";
    if (!url.startsWith("http://") && !url.startsWith("https://")) return null;
    if (SEGMENT_EXT_REGEX.test(url)) return null;

    const headers = details.responseHeaders || [];
    let contentType = "";
    let contentLength = -1;
    for (const h of headers) {
      if (!h || !h.name) continue;
      const name = h.name.toLowerCase();
      if (name === "content-type") {
        contentType = (h.value || "").split(";")[0].trim().toLowerCase();
      } else if (name === "content-length") {
        const parsed = parseInt(h.value || "-1", 10);
        if (Number.isFinite(parsed) && parsed > 0) contentLength = parsed;
      }
    }

    const isHls = contentType === "application/vnd.apple.mpegurl" ||
      contentType === "application/x-mpegurl" ||
      contentType === "audio/mpegurl" ||
      /\.m3u8(\?|#|$)/i.test(url);
    const isDash = contentType === "application/dash+xml" || /\.mpd(\?|#|$)/i.test(url);
    const isDirectVideo = (contentType.startsWith("video/") && contentType !== "video/mp2t") ||
      ((contentType === "application/octet-stream" || contentType === "binary/octet-stream") &&
        /\.(mp4|m4v|webm|mkv|mov)(\?|#|$)/i.test(url));
    const isDirectAudio = contentType.startsWith("audio/") && !/\.aac(\?|#|$)/i.test(url);

    if (!isHls && !isDash && !isDirectVideo && !isDirectAudio) {
      return null;
    }
    if (!isHls && !isDash && contentLength > 0 && contentLength < MIN_DIRECT_BYTES) {
      return null;
    }

    // Avoid hijacking YouTube/MSE chunked range endpoints directly; yt-dlp handles those by page URL.
    const host = getHost(url);
    if (host.endsWith("googlevideo.com")) {
      return null;
    }
    if (matchesAdHost(host)) {
      return null;
    }

    return {
      url,
      kind: inferKind(contentType, url),
      contentType,
      contentLength,
    };
  }

  function postNetworkMedia(payload) {
    if (!port) return;
    const key = `${payload.tabNumericId}|${payload.url}`;
    const prevTime = sentMediaCache.get(key) || 0;
    const now = Date.now();
    if (now - prevTime < 5000) return;
    sentMediaCache.set(key, now);
    if (sentMediaCache.size > 200) {
      const oldestKey = sentMediaCache.keys().next().value;
      if (oldestKey) sentMediaCache.delete(oldestKey);
    }
    try {
      port.postMessage(payload);
    } catch (_) {
      port = null;
      scheduleReconnect();
    }
  }

  if (browser.webRequest && browser.webRequest.onHeadersReceived) {
    browser.webRequest.onHeadersReceived.addListener(
      async (details) => {
        if (!details || details.statusCode < 200 || details.statusCode >= 300) return;
        const matched = isSniffableMediaResponse(details);
        if (!matched) return;

        // Fail closed: drop events whose tab identity/incognito status cannot be verified.
        if (typeof details.tabId !== "number" || details.tabId < 0 || !browser.tabs || !browser.tabs.get) {
          return;
        }
        let tab;
        try {
          tab = await browser.tabs.get(details.tabId);
        } catch (_) {
          return;
        }
        if (!tab) return;

        let tabUrl = details.documentUrl || details.originUrl || "";
        if (tab.url && (tab.url.startsWith("http://") || tab.url.startsWith("https://"))) {
          tabUrl = tab.url;
        }
        const tabTitle = tab.title || "";
        const isPrivate = Boolean(tab.incognito);

        const frameUrl = details.documentUrl || details.originUrl || tabUrl;
        postNetworkMedia({
          type: "network_media",
          tabNumericId: details.tabId,
          url: matched.url,
          kind: matched.kind,
          title: tabTitle,
          pageUrl: tabUrl || frameUrl,
          frameUrl,
          contentType: matched.contentType,
          contentLength: matched.contentLength,
          isPrivate,
        });
      },
      {
        urls: ["<all_urls>"],
        types: ["xmlhttprequest", "media", "other", "object", "sub_frame"]
      },
      ["responseHeaders"]
    );
  }
})();
