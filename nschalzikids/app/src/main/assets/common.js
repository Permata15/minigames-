/* Bersama: jembatan ke aplikasi + navigasi remote (D-pad) yang mulus. */
var api = window.NSK || { // pratinjau di browser biasa
  _p: false, _s: {}, channels: function () { return '[]'; }, isTv: function () { return false; },
  online: function () { return true; }, isParent: function () { return this._p; }, setParent: function (v) { this._p = v; },
  get: function (k, d) { return this._s[k] || d; }, set: function (k, v) { this._s[k] = v; },
  resolveAll: function () {}, feed: function () {}, speak: function () {}, playerMode: function () {}, toast: function () {},
  offlineList: function () { return '[{"f":"Contoh Video.mp4","s":52428800}]'; }, freeSpace: function () { return '8000000000'; },
  playOffline: function () {}, deleteOffline: function () {}, importVideo: function () {}, downloadCatalog: function () {}, markLocked: function () {}, allowWatch: function () {}, addHistory: function () {},
  history: function () { return '{"v":[]}'; }, search: function () { return '[]'; }, preloadFeeds: function () {}, downloadUrl: function () {},
  addChannel: function () {}, removeChannel: function () {}, resetChannels: function () {}
};
var __cbs = {}, __cbn = 1;
window.__nskcb = function (id, json) { var f = __cbs[id]; delete __cbs[id]; if (f) f(JSON.parse(json)); };
function cb(f) { __cbs[__cbn] = f; return __cbn++; }
function $(id) { return document.getElementById(id); }
function esc(s) { return String(s == null ? '' : s).replace(/[&<>"']/g, function (c) {
  return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]; }); }
function qs(k) { return new URLSearchParams(location.search).get(k); }

/* --- Navigasi spasial: panah remote memindahkan fokus ke elemen terdekat --- */
function focusables() {
  return Array.prototype.filter.call(document.querySelectorAll('[data-f]'), function (e) {
    return e.offsetParent !== null && !e.disabled;
  });
}
function moveFocus(dir) {
  var list = focusables(), cur = document.activeElement;
  if (list.indexOf(cur) < 0) { if (list[0]) focusEl(list[0]); return; }
  var a = cur.getBoundingClientRect(), ax = a.left + a.width / 2, ay = a.top + a.height / 2;
  var best = null, bs = 1e9, horiz = dir === 'l' || dir === 'r';
  list.forEach(function (el) {
    if (el === cur) return;
    var b = el.getBoundingClientRect(), bx = b.left + b.width / 2, by = b.top + b.height / 2;
    var dx = bx - ax, dy = by - ay;
    var ok = dir === 'r' ? dx > 4 : dir === 'l' ? dx < -4 : dir === 'd' ? dy > 4 : dy < -4;
    if (!ok) return;
    // Kiri/kanan hanya di baris yang sama (kotak harus bertumpuk secara vertikal).
    if (horiz && (b.bottom <= a.top + 4 || b.top >= a.bottom - 4)) return;
    var s = horiz ? Math.abs(dx) + Math.abs(dy) * 3 : Math.abs(dy) + Math.abs(dx) * 0.6;
    if (s < bs) { bs = s; best = el; }
  });
  if (best) focusEl(best);
}
function focusEl(el) {
  el.focus({ preventScroll: true });
  el.scrollIntoView({ block: 'center', inline: 'center', behavior: 'smooth' });
  try { sessionStorage.setItem('f:' + location.pathname + location.search, el.id || ''); } catch (e) {}
}
function restoreFocus(fallback) {
  var id = null;
  try { id = sessionStorage.getItem('f:' + location.pathname + location.search); } catch (e) {}
  var el = (id && document.getElementById(id)) || fallback || focusables()[0];
  if (el) focusEl(el);
}
document.addEventListener('keydown', function (e) {
  if (window.__keyHook && window.__keyHook(e)) return;
  var dir = { ArrowLeft: 'l', ArrowRight: 'r', ArrowUp: 'u', ArrowDown: 'd' }[e.key];
  if (!dir) return;
  var t = e.target;
  if (t && t.tagName === 'INPUT' && (dir === 'l' || dir === 'r')) return;
  e.preventDefault();
  moveFocus(dir);
});
