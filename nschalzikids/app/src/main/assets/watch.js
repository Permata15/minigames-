/* Mode cadangan: memutar video di halaman YouTube versi HP, dibuat layar penuh & aman untuk anak. */
(function () {
  if (window.__nskw) return;
  window.__nskw = 1;
  var VID = new URLSearchParams(location.search).get("v") || "";
  function log(m) { try { console.log("NSK_EVT " + m); } catch (e) {} }

  // 1) Buang data iklan sebelum dipakai pemutar.
  var KEYS = ["adPlacements", "adSlots", "playerAds", "adBreakHeartbeatParams", "adBreakParams"];
  function prune(o) {
    try {
      if (!o || typeof o !== "object") return o;
      if (Array.isArray(o)) { o.forEach(prune); return o; }
      KEYS.forEach(function (k) { if (k in o) delete o[k]; });
      if (o.playerResponse) prune(o.playerResponse);
      if (o.response) prune(o.response);
    } catch (e) {}
    return o;
  }
  var jp = JSON.parse;
  JSON.parse = function () { return prune(jp.apply(this, arguments)); };
  if (window.Response) { var rj = Response.prototype.json; Response.prototype.json = function () { return rj.call(this).then(prune); }; }

  // 2) Hanya pemutar yang terlihat, layar penuh.
  var css = "ytm-mobile-topbar-renderer,.mobile-topbar-header,header,ytm-pivot-bar-renderer,ytm-single-column-watch-next-results-renderer," +
    "ytm-item-section-renderer,ytm-comment-section-renderer,ytm-slim-video-metadata-section-renderer,ytm-engagement-panel-section-list-renderer," +
    "ytm-related-chip-cloud-renderer,ytm-autonav-toggle-button-container,.ytp-ad-module,.video-ads,ad-slot-renderer,ytm-promoted-sparkles-web-renderer," +
    "ytm-companion-ad-renderer,ytm-mealbar-promo-renderer,.ytp-ce-element,.ytp-endscreen-content,.ytp-pause-overlay,ytm-app-promo-renderer," +
    "ytm-consent-bump-v2-renderer,.player-controls-top{display:none!important}" +
    "html,body,#app,ytm-app{background:#000!important}" +
    "#player-container-id,.player-container,#player,.html5-video-player{position:fixed!important;left:0!important;top:0!important;" +
    "width:100vw!important;height:100vh!important;max-height:none!important;padding:0!important;margin:0!important;z-index:2147483000!important}" +
    "video{width:100vw!important;height:100vh!important;left:0!important;top:0!important;object-fit:contain!important}";
  function addCss() {
    if (document.getElementById("nskw-css")) return;
    var root = document.head || document.documentElement;
    if (!root) return;
    var s = document.createElement("style"); s.id = "nskw-css"; s.textContent = css; root.appendChild(s);
  }
  addCss();

  var started = false, firstPlay = false, t0 = Date.now();
  setInterval(function () {
    addCss();
    var v = document.querySelector("video");
    var ad = document.querySelector(".ad-showing,.ad-interrupting");
    if (v && ad) {
      v.muted = true;
      if (isFinite(v.duration) && v.duration > 0) v.currentTime = v.duration;
    } else if (v) {
      if (v.muted && started) v.muted = false;
      if (!started && v.paused) { v.play().catch(function () {}); }
      if (!v.paused && v.currentTime > 0.3 && !firstPlay) { firstPlay = true; started = true; log("playing vid=" + VID + " host=2"); }
      if (v.ended) { log("ended vid=" + VID); history.back(); }
    }
    var b = document.querySelector(".ytp-ad-skip-button,.ytp-ad-skip-button-modern,.ytp-skip-ad-button,.ytm-skip-ad-button");
    if (b) b.click();
    if (!firstPlay && (document.querySelector("ytm-player-error-message-renderer,.ytp-error") || Date.now() - t0 > 30000)) {
      firstPlay = true;
      log("error code=web vid=" + VID + " host=2");
      try { NSK.markLocked(VID); NSK.toast("Video ini tidak bisa diputar di wilayah ini 😢"); } catch (e) {}
      setTimeout(function () { history.back(); }, 1500);
    }
  }, 500);

  // 3) Tombol remote: OK = putar/jeda, kiri/kanan = mundur/maju 10 detik.
  document.addEventListener("keydown", function (e) {
    var v = document.querySelector("video"); if (!v) return;
    var k = e.key;
    if (k === "Enter" || k === " " || k === "MediaPlayPause" || k === "MediaPlay" || k === "MediaPause") {
      v.paused ? v.play() : v.pause(); e.preventDefault(); e.stopPropagation();
    } else if (k === "ArrowLeft" || k === "MediaRewind") {
      v.currentTime = Math.max(0, v.currentTime - 10); e.preventDefault(); e.stopPropagation();
    } else if (k === "ArrowRight" || k === "MediaFastForward") {
      v.currentTime = Math.min(v.duration || 1e9, v.currentTime + 10); e.preventDefault(); e.stopPropagation();
    }
  }, true);
})();
