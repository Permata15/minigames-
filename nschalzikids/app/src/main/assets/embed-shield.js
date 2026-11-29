/* Dijalankan di awal halaman pemutar YouTube: buang data iklan + lewati iklan yang lolos. */
(function () {
  var KEYS = ['adPlacements', 'adSlots', 'playerAds', 'adBreakHeartbeatParams', 'adBreakParams'];
  function prune(o) {
    try {
      if (!o || typeof o !== 'object') return o;
      if (Array.isArray(o)) { o.forEach(prune); return o; }
      KEYS.forEach(function (k) { if (k in o) delete o[k]; });
      if (o.playerResponse) prune(o.playerResponse);
      if (o.embedded_player_response && typeof o.embedded_player_response === 'object') prune(o.embedded_player_response);
    } catch (e) {}
    return o;
  }
  var jp = JSON.parse;
  JSON.parse = function () { return prune(jp.apply(this, arguments)); };
  if (window.Response) {
    var rj = Response.prototype.json;
    Response.prototype.json = function () { return rj.call(this).then(prune); };
  }
  var cur;
  try {
    Object.defineProperty(window, 'ytInitialPlayerResponse', {
      configurable: true, get: function () { return cur; }, set: function (v) { cur = prune(v); }
    });
  } catch (e) {}
  var css = '.ytp-ad-module,.ytp-ad-overlay-container,.ytp-ad-image-overlay,.video-ads,.ytp-ad-player-overlay,' +
    '.ytp-pause-overlay,.ytp-ce-element,.ytp-endscreen-content,.ytp-youtube-button,.ytp-title-channel,' +
    '.ytp-share-button,.ytp-watch-later-button,.ytp-overflow-button,.ytp-impression-link{display:none!important}';
  document.addEventListener('DOMContentLoaded', function () {
    var s = document.createElement('style'); s.textContent = css; document.head.appendChild(s);
  });
  setInterval(function () {
    var v = document.querySelector('video');
    if (v && document.querySelector('.ad-showing,.ad-interrupting')) {
      v.muted = true;
      if (isFinite(v.duration) && v.duration > 0) v.currentTime = v.duration;
      v.__nskAd = 1;
    } else if (v && v.__nskAd) { v.__nskAd = 0; v.muted = false; }
    var b = document.querySelector('.ytp-ad-skip-button,.ytp-ad-skip-button-modern,.ytp-skip-ad-button');
    if (b) b.click();
  }, 400);
})();
