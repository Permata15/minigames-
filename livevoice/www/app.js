/* Herrlhyvoice v3 — teman ngobrol suara, penerjemah dua arah & penulis ulang percakapan.
 * Tanpa framework/CDN supaya ringan, cepat, dan bisa jalan offline (kecuali panggilan AI/terjemahan).
 * Di APK (Capacitor) memakai pengenal suara & TTS native Android; di browser memakai Web Speech API.
 */
'use strict';

/* ============================== Utilitas ============================== */
const $ = (s) => document.querySelector(s);
const $$ = (s) => [...document.querySelectorAll(s)];
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
const abortableSleep = (ms, signal) => new Promise((res, rej) => {
  const t = setTimeout(res, ms);
  if (signal) signal.addEventListener('abort', () => { clearTimeout(t); const e = new Error('aborted'); e.name = 'AbortError'; rej(e); }, { once: true });
});
const esc = (s) => String(s).replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));

function toast(msg, ms = 2200) {
  const t = $('#toast');
  t.textContent = msg;
  t.classList.add('show');
  clearTimeout(toast._t);
  toast._t = setTimeout(() => t.classList.remove('show'), ms);
}

function store(key, val) {
  try {
    if (val === undefined) return JSON.parse(localStorage.getItem('lv2.' + key));
    localStorage.setItem('lv2.' + key, JSON.stringify(val));
  } catch { return null; }
}

async function copyText(text) {
  try { await navigator.clipboard.writeText(text); }
  catch {
    const ta = document.createElement('textarea');
    ta.value = text; document.body.appendChild(ta); ta.select();
    document.execCommand('copy'); ta.remove();
  }
  toast('Disalin ke clipboard');
}

/* ============================== Setelan ============================== */
const DEFAULTS = {
  v: 4, provider: 'free', apiKey: '', model: 'gemini-2.5-flash', engine: 'device', handsfree: true, search: false,
  silenceMs: 1000, name: 'Nara', style: 'friend', rate: 1.05, pitch: 1.0, ttsOn: true, talkLang: 'auto',
  trA: 'id', trB: 'en', rwLang: 'auto',
};
const SAVED = store('settings') || {};
const S = Object.assign({}, DEFAULTS, SAVED);
if ((SAVED.v || 0) < 4) {
  // v4: default tanpa API key (AI gratis + pengenal suara HP); pengguna yang sudah punya key tetap bisa memilih Gemini
  S.provider = 'free'; S.engine = 'device';
}
if ((SAVED.v || 0) < 3) {
  // migrasi: model & Google Search lama sering kena kuota 0 di akun gratis
  if (!S.model || /latest/.test(S.model)) S.model = DEFAULTS.model;
  S.search = false;
}
S.v = DEFAULTS.v;
try { localStorage.setItem('lv2.settings', JSON.stringify(S)); } catch {}
const saveSettings = () => store('settings', S);

/* ============================== Bahasa ============================== */
// code: kode BCP-47 untuk STT/TTS, tr: kode Google Translate
const LANGS = [
  { code: 'id-ID', tr: 'id', name: 'Indonesia', flag: '🇮🇩' },
  { code: 'en-US', tr: 'en', name: 'English', flag: '🇺🇸' },
  { code: 'jv-ID', tr: 'jw', name: 'Jawa', flag: '🇮🇩', ttsFallback: 'id-ID' },
  { code: 'su-ID', tr: 'su', name: 'Sunda', flag: '🇮🇩', ttsFallback: 'id-ID' },
  { code: 'ms-MY', tr: 'ms', name: 'Melayu', flag: '🇲🇾' },
  { code: 'ja-JP', tr: 'ja', name: '日本語 Jepang', flag: '🇯🇵', cjk: true },
  { code: 'ko-KR', tr: 'ko', name: '한국어 Korea', flag: '🇰🇷' },
  { code: 'zh-CN', tr: 'zh-CN', name: '中文 Mandarin', flag: '🇨🇳', cjk: true },
  { code: 'ar-SA', tr: 'ar', name: 'العربية Arab', flag: '🇸🇦', rtl: true },
  { code: 'hi-IN', tr: 'hi', name: 'हिन्दी Hindi', flag: '🇮🇳' },
  { code: 'th-TH', tr: 'th', name: 'ไทย Thai', flag: '🇹🇭', cjk: true },
  { code: 'vi-VN', tr: 'vi', name: 'Tiếng Việt', flag: '🇻🇳' },
  { code: 'tl-PH', tr: 'tl', name: 'Filipino', flag: '🇵🇭' },
  { code: 'es-ES', tr: 'es', name: 'Español', flag: '🇪🇸' },
  { code: 'fr-FR', tr: 'fr', name: 'Français', flag: '🇫🇷' },
  { code: 'de-DE', tr: 'de', name: 'Deutsch', flag: '🇩🇪' },
  { code: 'it-IT', tr: 'it', name: 'Italiano', flag: '🇮🇹' },
  { code: 'pt-BR', tr: 'pt', name: 'Português', flag: '🇧🇷' },
  { code: 'nl-NL', tr: 'nl', name: 'Nederlands', flag: '🇳🇱' },
  { code: 'ru-RU', tr: 'ru', name: 'Русский', flag: '🇷🇺' },
  { code: 'tr-TR', tr: 'tr', name: 'Türkçe', flag: '🇹🇷' },
];
const langByTr = (tr) => LANGS.find((l) => l.tr === tr) || LANGS[0];
function langByAny(code) {
  if (!code) return null;
  const c = code.replace('_', '-').toLowerCase();
  return LANGS.find((l) => l.code.toLowerCase() === c) ||
    LANGS.find((l) => l.tr.toLowerCase() === c) ||
    LANGS.find((l) => l.code.toLowerCase().split('-')[0] === c.split('-')[0]) || null;
}
function normLang(code) {
  // Menjadikan "en" / "en_US" / "EN-us" → "en-US"
  if (!code) return 'id-ID';
  const l = langByAny(code);
  if (l) return l.code;
  const [a, b] = code.replace('_', '-').split('-');
  return b ? `${a.toLowerCase()}-${b.toUpperCase()}` : a.toLowerCase();
}
const deviceLang = normLang(navigator.language || 'id-ID');

/** Tebak bahasa dari huruf yang dipakai (cepat, offline). null bila huruf Latin. */
function guessLang(t) {
  t = String(t || '');
  if (/[\u3040-\u30ff]/.test(t)) return 'ja-JP';
  if (/[\uac00-\ud7af]/.test(t)) return 'ko-KR';
  if (/[\u4e00-\u9fff]/.test(t)) return 'zh-CN';
  if (/[\u0600-\u06ff]/.test(t)) return 'ar-SA';
  if (/[\u0e00-\u0e7f]/.test(t)) return 'th-TH';
  if (/[\u0900-\u097f]/.test(t)) return 'hi-IN';
  if (/[\u0400-\u04ff]/.test(t)) return 'ru-RU';
  return null;
}

/* ============================== Platform ============================== */
const Cap = window.Capacitor;
const isNative = !!(Cap && Cap.isNativePlatform && Cap.isNativePlatform());
const registerPlugin = (Cap && Cap.registerPlugin) || (window.capacitorExports && window.capacitorExports.registerPlugin);
const NativeSR = isNative && registerPlugin ? registerPlugin('SpeechRecognition') : null;
const NativeTTS = isNative && registerPlugin ? registerPlugin('TextToSpeech') : null;
const WebSR = window.SpeechRecognition || window.webkitSpeechRecognition;

/* ============================== TTS (suara keluar) ============================== */
const TTS = {
  gen: 0, pending: 0, waiters: [], nativeLangs: null, voices: [],

  async init() {
    if (NativeTTS) {
      try { this.nativeLangs = (await NativeTTS.getSupportedLanguages()).languages.map((x) => x.replace('_', '-')); }
      catch { this.nativeLangs = null; }
    } else if (window.speechSynthesis) {
      const load = () => { this.voices = speechSynthesis.getVoices(); };
      load();
      speechSynthesis.onvoiceschanged = load;
    }
  },

  resolveLang(code) {
    const l = langByAny(code);
    let want = normLang(code);
    const list = NativeTTS ? (this.nativeLangs || []) : this.voices.map((v) => v.lang.replace('_', '-'));
    if (!list.length) return l && l.ttsFallback ? l.ttsFallback : want;
    const lower = list.map((x) => x.toLowerCase());
    if (lower.includes(want.toLowerCase())) return want;
    const base = want.split('-')[0];
    const i = lower.findIndex((x) => x.split('-')[0] === base);
    if (i >= 0) return list[i];
    if (l && l.ttsFallback) return l.ttsFallback;
    return want;
  },

  pickVoice(lang) {
    const vs = this.voices.filter((v) => v.lang.replace('_', '-').toLowerCase() === lang.toLowerCase());
    const pool = vs.length ? vs : this.voices.filter((v) => v.lang.toLowerCase().startsWith(lang.split('-')[0]));
    // utamakan suara "natural/online/google" yang lebih manusiawi
    return pool.find((v) => /natural|neural|online|google/i.test(v.name)) || pool[0] || null;
  },

  /** Masukkan kalimat ke antrian bicara. Kembali saat kalimat selesai dibacakan. */
  speak(text, lang) {
    text = cleanForSpeech(text);
    if (!text) return Promise.resolve();
    const gen = this.gen;
    const code = this.resolveLang(lang);
    this.pending++;
    const done = () => { if (gen === this.gen) { this.pending = Math.max(0, this.pending - 1); this._check(); } };
    if (NativeTTS) {
      return NativeTTS.speak({ text, lang: code, rate: S.rate, pitch: S.pitch, volume: 1, category: 'playback', queueStrategy: 1 })
        .catch((e) => console.warn('TTS', e)).finally(done);
    }
    if (!window.speechSynthesis) { done(); return Promise.resolve(); }
    return new Promise((res) => {
      const u = new SpeechSynthesisUtterance(text);
      u.lang = code; u.rate = S.rate; u.pitch = S.pitch;
      const v = this.pickVoice(code); if (v) u.voice = v;
      let fired = false;
      const fin = () => { if (fired) return; fired = true; done(); res(); };
      u.onend = fin; u.onerror = fin;
      speechSynthesis.speak(u);
      // pengaman bila browser tidak memanggil onend
      setTimeout(fin, 4000 + text.length * 160);
    });
  },

  get busy() { return this.pending > 0; },

  /** Menunggu sampai semua antrian bicara selesai atau dihentikan. */
  idle() {
    if (!this.pending) return Promise.resolve();
    return new Promise((r) => this.waiters.push(r));
  },

  _check() {
    if (this.pending === 0) { const w = this.waiters; this.waiters = []; w.forEach((r) => r()); }
  },

  stop() {
    this.gen++; this.pending = 0; this._check();
    if (NativeTTS) NativeTTS.stop().catch(() => {});
    else if (window.speechSynthesis) speechSynthesis.cancel();
  },
};

function cleanForSpeech(t) {
  return String(t || '')
    .replace(/\[([^\]]+)\]\([^)]+\)/g, '$1')
    .replace(/https?:\/\/\S+/g, '')
    .replace(/[*_#`>~|]/g, '')
    .replace(/^\s*[-•]\s+/gm, '')
    .replace(/\p{Extended_Pictographic}/gu, '')
    .replace(/\s+/g, ' ')
    .trim();
}

/** Memecah teks streaming menjadi kalimat agar suara bisa mulai sebelum jawaban selesai. */
class SentenceStream {
  constructor(onSentence) { this.buf = ''; this.onSentence = onSentence; this.count = 0; }
  push(text) {
    this.buf += text;
    const re = /[\s\S]*?(?:[.!?…]+["'”’)\]]*(?=\s)|[。！？؟\n])/y;
    let m;
    re.lastIndex = 0;
    let consumed = 0;
    while ((m = re.exec(this.buf)) && m[0].length) {
      const s = m[0].trim();
      if (s.length > 1) { this.onSentence(s); this.count++; }
      consumed = re.lastIndex;
    }
    this.buf = this.buf.slice(consumed);
    // kalimat pertama yang panjang: potong di koma supaya suara cepat mulai
    if (this.count === 0 && this.buf.length > 90) {
      const i = this.buf.search(/[,，、;:]\s/);
      if (i > 25) { this.onSentence(this.buf.slice(0, i + 1).trim()); this.count++; this.buf = this.buf.slice(i + 1); }
    }
  }
  flush() { const s = this.buf.trim(); this.buf = ''; if (s) this.onSentence(s); }
}

/* ============================== STT perangkat (teks real-time) ============================== */
const DeviceSTT = {
  available: !!(NativeSR || WebSR),
  permOk: false,

  async ensurePermission() {
    if (!NativeSR || this.permOk) return true;
    try {
      let p = await NativeSR.checkPermissions();
      if (p.speechRecognition !== 'granted') p = await NativeSR.requestPermissions();
      this.permOk = p.speechRecognition === 'granted';
    } catch { this.permOk = false; }
    if (!this.permOk) toast('Izin mikrofon ditolak');
    return this.permOk;
  },

  /**
   * Mendengar satu ucapan. Mengembalikan objek { promise, stop() }.
   * promise → teks akhir ('' jika tidak ada ucapan).
   */
  listen({ lang, onPartial, silenceMs = 1000 }) {
    if (NativeSR) return this._native(lang, onPartial, silenceMs);
    if (WebSR) return this._web(lang, onPartial);
    return { promise: Promise.resolve(''), stop() {} };
  },

  _native(lang, onPartial, silenceMs) {
    let last = '', finished = false, stoppedAt = 0, resolveFn;
    const handles = [];
    let tNoSpeech, tIdle, tAfter;
    const promise = new Promise((r) => (resolveFn = r));
    const finish = () => {
      if (finished) return; finished = true;
      [tNoSpeech, tIdle, tAfter].forEach(clearTimeout);
      handles.forEach((h) => h.then((x) => x.remove()).catch(() => {}));
      NativeSR.stop().catch(() => {});
      resolveFn(last.trim());
    };
    handles.push(NativeSR.addListener('partialResults', (d) => {
      const t = (d.matches && d.matches[0]) || '';
      if (t) { last = t; onPartial && onPartial(t); }
      clearTimeout(tNoSpeech); clearTimeout(tIdle);
      if (stoppedAt) { finish(); return; } // hasil final setelah akhir ucapan
      tIdle = setTimeout(finish, silenceMs + 1800);
    }));
    handles.push(NativeSR.addListener('listeningState', (d) => {
      if (d.status === 'started') clearTimeout(tNoSpeech);
      if (d.status === 'stopped') { stoppedAt = Date.now(); tAfter = setTimeout(finish, 900); }
    }));
    tNoSpeech = setTimeout(finish, 9000);
    this.ensurePermission().then((ok) => {
      if (!ok || finished) return finish();
      NativeSR.start({ language: lang, maxResults: 1, partialResults: true, popup: false }).catch(() => finish());
    });
    return { promise, stop: finish };
  },

  _web(lang, onPartial) {
    const rec = new WebSR();
    rec.lang = lang; rec.interimResults = true; rec.continuous = false; rec.maxAlternatives = 1;
    let finalText = '', interim = '', resolveFn;
    const promise = new Promise((r) => (resolveFn = r));
    rec.onresult = (e) => {
      interim = '';
      for (let i = e.resultIndex; i < e.results.length; i++) {
        const r = e.results[i];
        if (r.isFinal) finalText += r[0].transcript; else interim += r[0].transcript;
      }
      onPartial && onPartial((finalText + ' ' + interim).trim());
    };
    rec.onerror = (e) => { if (e.error === 'not-allowed') toast('Izin mikrofon ditolak'); };
    rec.onend = () => resolveFn((finalText || interim).trim());
    try { rec.start(); } catch { resolveFn(''); }
    return { promise, stop: () => { try { rec.stop(); } catch {} } };
  },
};

/* ============================== Mic + VAD (mode Universal AI) ============================== */
const Mic = {
  ctx: null,

  /**
   * Merekam satu ucapan dengan deteksi suara otomatis (VAD).
   * Kembali { promise → {base64, ms} | null, stop(), hasSpeech() }.
   */
  listen({ onLevel, silenceMs = 1000, maxMs = 30000, noSpeechMs = 12000 }) {
    let resolveFn, stream, proc, src, done = false, speech = false;
    const promise = new Promise((r) => (resolveFn = r));
    const chunks = [], pre = [];
    let voicedRun = 0, silentMs = 0, totalMs = 0, floor = null, rate = 48000;

    const finish = (keep = true) => {
      if (done) return; done = true;
      try { proc && proc.disconnect(); src && src.disconnect(); } catch {}
      stream && stream.getTracks().forEach((t) => t.stop());
      onLevel && onLevel(0);
      if (!keep || !speech || !chunks.length) return resolveFn(null);
      const pcm = mergeFloat(chunks);
      const ms = (pcm.length / rate) * 1000;
      if (ms < 350) return resolveFn(null);
      resolveFn({ base64: encodeWavBase64(pcm, rate, 16000), ms });
    };

    (async () => {
      try {
        stream = await navigator.mediaDevices.getUserMedia({
          audio: { echoCancellation: true, noiseSuppression: true, autoGainControl: true, channelCount: 1 },
        });
      } catch (e) {
        toast('Tidak bisa mengakses mikrofon');
        return finish(false);
      }
      if (done) { stream.getTracks().forEach((t) => t.stop()); return; }
      this.ctx = this.ctx || new (window.AudioContext || window.webkitAudioContext)();
      if (this.ctx.state === 'suspended') await this.ctx.resume();
      rate = this.ctx.sampleRate;
      src = this.ctx.createMediaStreamSource(stream);
      proc = this.ctx.createScriptProcessor(2048, 1, 1);
      const frameMs = (2048 / rate) * 1000;
      proc.onaudioprocess = (e) => {
        if (done) return;
        const d = new Float32Array(e.inputBuffer.getChannelData(0));
        let sum = 0; for (let i = 0; i < d.length; i++) sum += d[i] * d[i];
        const rms = Math.sqrt(sum / d.length);
        totalMs += frameMs;
        floor = floor === null ? rms : Math.min(rms, floor * 0.995 + rms * 0.005 + 1e-6, floor * 1.02);
        const thr = Math.max(0.012, floor * 3);
        const voiced = rms > thr;
        onLevel && onLevel(Math.min(1, rms * 10));
        if (!speech) {
          pre.push(d); if (pre.length > 6) pre.shift();
          voicedRun = voiced ? voicedRun + 1 : 0;
          if (voicedRun >= 2) { speech = true; chunks.push(...pre); }
          else if (totalMs > noSpeechMs) finish(false);
          return;
        }
        chunks.push(d);
        silentMs = voiced ? 0 : silentMs + frameMs;
        if (silentMs >= silenceMs || totalMs > maxMs) finish(true);
      };
      src.connect(proc); proc.connect(this.ctx.destination);
    })();

    return { promise, stop: (keep = true) => finish(keep), hasSpeech: () => speech };
  },
};

function mergeFloat(chunks) {
  const len = chunks.reduce((a, c) => a + c.length, 0);
  const out = new Float32Array(len); let o = 0;
  for (const c of chunks) { out.set(c, o); o += c.length; }
  return out;
}

function encodeWavBase64(pcm, inRate, outRate) {
  // turunkan sample-rate (rata-rata) → 16 kHz mono 16-bit, ukuran kecil & cepat diunggah
  const ratio = inRate / outRate;
  const n = Math.floor(pcm.length / ratio);
  const buf = new ArrayBuffer(44 + n * 2);
  const v = new DataView(buf);
  const w = (o, s) => { for (let i = 0; i < s.length; i++) v.setUint8(o + i, s.charCodeAt(i)); };
  w(0, 'RIFF'); v.setUint32(4, 36 + n * 2, true); w(8, 'WAVE'); w(12, 'fmt ');
  v.setUint32(16, 16, true); v.setUint16(20, 1, true); v.setUint16(22, 1, true);
  v.setUint32(24, outRate, true); v.setUint32(28, outRate * 2, true); v.setUint16(32, 2, true); v.setUint16(34, 16, true);
  w(36, 'data'); v.setUint32(40, n * 2, true);
  let peak = 0.0001; for (let i = 0; i < pcm.length; i++) peak = Math.max(peak, Math.abs(pcm[i]));
  const gain = Math.min(4, 0.9 / peak); // normalisasi volume agar AI mendengar jelas
  for (let i = 0; i < n; i++) {
    const s0 = Math.floor(i * ratio), s1 = Math.min(pcm.length, Math.floor((i + 1) * ratio));
    let s = 0; for (let j = s0; j < s1; j++) s += pcm[j];
    const x = Math.max(-1, Math.min(1, (s / Math.max(1, s1 - s0)) * gain));
    v.setInt16(44 + i * 2, x < 0 ? x * 0x8000 : x * 0x7fff, true);
  }
  const bytes = new Uint8Array(buf);
  let bin = '';
  for (let i = 0; i < bytes.length; i += 0x8000) bin += String.fromCharCode.apply(null, bytes.subarray(i, i + 0x8000));
  return btoa(bin);
}

/* ============================== Gemini (otak AI) ============================== */
const Gemini = {
  noThinking: false, noTools: false,

  hasKey() { return !!S.apiKey.trim(); },

  /**
   * Streaming jawaban. onText(delta) dipanggil tiap potongan teks.
   * Kembali { text, sources[] }.
   */
  // model cadangan bila kuota model pilihan habis (urut dari yang kuota gratisnya besar)
  FALLBACKS: ['gemini-2.5-flash', 'gemini-2.5-flash-lite', 'gemini-2.0-flash', 'gemini-2.0-flash-lite', 'gemini-flash-lite-latest'],
  working: store('workingModel') || null,
  exhausted: {}, // model → waktu kuota boleh dicoba lagi

  models() {
    const list = [this.working, (S.model || DEFAULTS.model).trim(), ...this.FALLBACKS].filter(Boolean);
    const now = Date.now();
    return [...new Set(list)].filter((m) => !(this.exhausted[m] > now));
  },

  async stream(opts) {
    if (!this.hasKey()) throw new Error('NO_KEY');
    const models = this.models();
    if (!models.length) { this.exhausted = {}; models.push((S.model || DEFAULTS.model).trim()); }
    let lastErr = null;
    for (const model of models) {
      try {
        const r = await this._stream(model, opts);
        if (this.working !== model) {
          this.working = model; store('workingModel', model);
          if (model !== S.model) toast(`Memakai model ${model}`, 2500);
        }
        return r;
      } catch (e) {
        if (e.name === 'AbortError' || e.started) throw e;
        lastErr = e;
        if (e.status === 429) {
          // kena kuota: tunggu sebentar bila hanya batas per menit, kalau tidak coba model lain
          const wait = e.retryMs || 0;
          if (!e.zero && wait && wait <= 8000) {
            toast(`Batas per menit tercapai, mencoba lagi dalam ${Math.ceil(wait / 1000)} detik…`, wait);
            await sleep(wait);
            try { return await this._stream(model, opts); } catch (e2) { if (e2.name === 'AbortError' || e2.started) throw e2; lastErr = e2; }
          }
          this.exhausted[model] = Date.now() + (e.zero ? 6 * 3600e3 : Math.max(wait, 60e3));
          if (this.working === model) { this.working = null; store('workingModel', null); }
          continue;
        }
        if (e.status === 404 || (e.status === 400 && /model/i.test(e.message) && !/api key/i.test(e.message))) {
          this.exhausted[model] = Date.now() + 24 * 3600e3;
          continue;
        }
        throw this._friendly(e);
      }
    }
    throw this._friendly(lastErr);
  },

  _friendly(e) {
    if (!e) return new Error('Gagal menghubungi AI');
    if (e.status === 429) {
      const err = new Error('Kuota gratis API key ini sedang habis untuk semua model. ' +
        (e.zero ? 'Akun/negara ini mungkin belum dapat kuota gratis — cek aistudio.google.com (Usage & Billing), atau buat API key baru di project baru. '
          : 'Tunggu ±1 menit (batas per menit) atau besok (batas harian). ') +
        `Detail Google: ${e.message.slice(0, 160)}`);
      return err;
    }
    if (e.status === 400 && /api key/i.test(e.message)) return new Error('API key tidak valid. Salin ulang dari aistudio.google.com/apikey.');
    if (e.status === 403) return new Error('API key ditolak (403). Pastikan "Generative Language API" aktif untuk key ini. Detail: ' + e.message.slice(0, 120));
    return e;
  },

  async _stream(model, { contents, system, onText, signal, useSearch = S.search, temperature = 0.8, maxTokens = 1024 }) {
    const body = { contents, generationConfig: { temperature, maxOutputTokens: maxTokens } };
    if (system) body.systemInstruction = { parts: [{ text: system }] };
    if (useSearch && !this.noTools) body.tools = [{ google_search: {} }];
    if (!this.noThinking && /2\.5/.test(model) && !/pro/i.test(model)) body.generationConfig.thinkingConfig = { thinkingBudget: 0 };

    const url = `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(model)}:streamGenerateContent?alt=sse`;
    const res = await fetch(url, {
      method: 'POST', signal, body: JSON.stringify(body),
      headers: { 'Content-Type': 'application/json', 'x-goog-api-key': S.apiKey.trim() },
    });
    if (!res.ok) {
      let msg = `HTTP ${res.status}`, retryMs = 0, j = null;
      try { j = await res.json(); msg = (j.error && j.error.message) || msg; } catch {}
      const details = (j && j.error && j.error.details) || [];
      const ri = details.find((d) => d.retryDelay);
      if (ri) retryMs = parseFloat(ri.retryDelay) * 1000;
      // fallback otomatis untuk opsi yang tidak didukung model
      if (res.status === 400 && body.generationConfig.thinkingConfig && /think/i.test(msg)) {
        this.noThinking = true; return this._stream(model, arguments[1]);
      }
      if (body.tools && (res.status === 429 || (res.status === 400 && /tool|search|ground/i.test(msg)))) {
        // Google Search punya kuota sendiri → coba lagi tanpa pencarian
        this.noTools = true; return this._stream(model, arguments[1]);
      }
      const err = new Error(msg);
      err.status = res.status; err.retryMs = retryMs;
      err.zero = /limit:\s*0\b/.test(msg);
      throw err;
    }
    const reader = res.body.getReader();
    const dec = new TextDecoder();
    let buf = '', full = '', started = false;
    const sources = new Map();
    try {
    for (;;) {
      const { value, done } = await reader.read();
      if (done) break;
      buf += dec.decode(value, { stream: true });
      let i;
      while ((i = buf.indexOf('\n')) >= 0) {
        const line = buf.slice(0, i).trim(); buf = buf.slice(i + 1);
        if (!line.startsWith('data:')) continue;
        let j; try { j = JSON.parse(line.slice(5)); } catch { continue; }
        const c = j.candidates && j.candidates[0];
        if (!c) { if (j.promptFeedback && j.promptFeedback.blockReason) throw new Error('Pesan diblokir oleh filter keamanan.'); continue; }
        const parts = (c.content && c.content.parts) || [];
        for (const p of parts) if (p.text && !p.thought) { full += p.text; started = true; onText && onText(p.text); }
        const g = c.groundingMetadata;
        if (g && g.groundingChunks) g.groundingChunks.forEach((ch) => ch.web && sources.set(ch.web.uri, ch.web.title || ch.web.uri));
      }
    }
    } catch (e) { e.started = started; throw e; }
    return { text: full, sources: [...sources].map(([uri, title]) => ({ uri, title })) };
  },

  async once(opts) {
    const r = await this.stream(Object.assign({ useSearch: false, temperature: 0.2 }, opts));
    return r.text.trim();
  },
};

/* ============================== AI gratis tanpa API key ============================== */
const FreeAI = {
  // Beberapa server AI gratis tanpa API key (OpenAI-compatible). Bila satu minta antre / sibuk,
  // langsung pindah ke server berikutnya → tidak ada jeda menunggu.
  PROVIDERS: [
    { id: 'pollinations', url: 'https://text.pollinations.ai/openai', model: 'openai', extra: { private: true, referrer: 'herrlhyvoice' } },
    { id: 'llm7', url: 'https://api.llm7.io/v1/chat/completions', model: 'default', extra: {} },
  ],
  working: store('freeProvider') || null,
  blocked: {}, // id → waktu boleh dicoba lagi

  order() {
    const now = Date.now();
    const list = [...this.PROVIDERS].sort((a, b) => (b.id === this.working) - (a.id === this.working));
    return list.filter((p) => !(this.blocked[p.id] > now));
  },

  async stream({ system, history = [], userText, onText, signal }) {
    const messages = [];
    if (system) messages.push({ role: 'system', content: system });
    for (const h of history) messages.push({ role: h.role === 'model' ? 'assistant' : 'user', content: h.text });
    messages.push({ role: 'user', content: userText });

    let lastErr;
    for (let round = 0; round < 3; round++) {
      let list = this.order();
      if (!list.length) {
        // semua server sedang membatasi → tunggu yang paling cepat bebas (hitung mundur ditampilkan)
        const soonest = Math.min(...Object.values(this.blocked));
        const wait = Math.max(500, Math.min(45000, soonest - Date.now()));
        const until = Date.now() + wait;
        const tick = () => { const left = Math.ceil((until - Date.now()) / 1000); if (left > 0) setStatus('thinking', `Server gratis penuh, lanjut ${left} dtk…`); };
        tick(); const iv = setInterval(tick, 1000);
        try { await abortableSleep(wait, signal); } finally { clearInterval(iv); }
        this.blocked = {};
        list = this.order();
      }
      for (const p of list) {
        try {
          const r = await this._once(p, messages, onText, signal);
          if (this.working !== p.id) { this.working = p.id; store('freeProvider', p.id); }
          return r;
        } catch (e) {
          if (e.name === 'AbortError' || e.started) throw e;
          lastErr = e;
          const ra = e.retryAfter ? e.retryAfter * 1000 : 0;
          if (e.status === 402 || e.status === 429) this.blocked[p.id] = Date.now() + Math.min(ra || 30000, 3600e3);
          else this.blocked[p.id] = Date.now() + 8000; // error lain / jaringan: istirahatkan sebentar
          if (this.working === p.id) { this.working = null; store('freeProvider', null); }
        }
      }
    }
    throw new Error(!navigator.onLine ? 'Tidak ada koneksi internet.'
      : 'Server AI gratis sedang sibuk. Coba lagi sebentar ya.' + (lastErr && lastErr.message ? ` (${String(lastErr.message).slice(0, 80)})` : ''));
  },

  async _once(p, messages, onText, signal) {
    // batas waktu per server supaya tidak menggantung: pindah server bila > 25 dtk
    const ctl = new AbortController();
    const onAbort = () => ctl.abort();
    if (signal) signal.addEventListener('abort', onAbort, { once: true });
    const timer = setTimeout(() => ctl.abort(), 25000);
    let res;
    try {
      res = await fetch(p.url, {
        method: 'POST', signal: ctl.signal,
        headers: { 'Content-Type': 'application/json' },
        // seed acak: cegah jawaban cache untuk pertanyaan yang sama
        body: JSON.stringify(Object.assign({ model: p.model, messages, stream: false, seed: Math.floor(Math.random() * 1e9) }, p.extra)),
      });
    } catch (e) {
      clearTimeout(timer);
      if (signal && signal.aborted) { const a = new Error('aborted'); a.name = 'AbortError'; throw a; }
      const err = new Error(e.name === 'AbortError' ? 'timeout' : (e.message || 'network')); err.status = 0; throw err;
    }
    try {
      if (!res.ok) {
        const ra = parseFloat(res.headers.get('retry-after') || '');
        let msg = `HTTP ${res.status}`;
        try { const t = await res.text(); try { const j = JSON.parse(t); msg = (j.error && (j.error.message || j.error)) || msg; } catch { msg = t.slice(0, 120) || msg; } } catch {}
        const e = new Error(typeof msg === 'string' ? msg : JSON.stringify(msg)); e.status = res.status; e.retryAfter = ra > 0 ? ra : 0; throw e;
      }
      const t = await res.text();
      let text = t;
      try { const j = JSON.parse(t); const m = j.choices[0].message; text = m.content || ''; } catch {}
      text = String(text || '').trim();
      if (!text) { const e = new Error('Jawaban kosong'); e.status = 0; throw e; }
      onText && onText(text);
      return { text, sources: [] };
    } catch (e) {
      if (e.status !== undefined) throw e;
      if (signal && signal.aborted) { const a = new Error('aborted'); a.name = 'AbortError'; throw a; }
      const err = new Error('timeout'); err.status = 0; throw err;
    } finally {
      clearTimeout(timer);
      if (signal) signal.removeEventListener('abort', onAbort);
    }
  },
};

/** Pilih otak AI: Gemini bila dipilih & ada key, selain itu AI gratis tanpa key. */
const AI = {
  useGemini() { return S.provider === 'gemini' && Gemini.hasKey(); },
  label() { return this.useGemini() ? 'Gemini' : 'AI gratis'; },
};

/* ============================== Terjemahan ============================== */
async function translate(text, tl, sl = 'auto') {
  text = text.trim();
  if (!text) return { text: '', detected: sl };
  try {
    const url = `https://translate.googleapis.com/translate_a/single?client=gtx&sl=${sl}&tl=${tl}&dt=t&q=${encodeURIComponent(text)}`;
    const r = await fetch(url);
    if (!r.ok) throw new Error(r.status);
    const j = await r.json();
    return { text: j[0].map((x) => x[0]).join(''), detected: j[2] || sl };
  } catch (e) {
    const system = `Translate the user's text into language code "${tl}". Output only the translation, no notes.`;
    const out = AI.useGemini()
      ? await Gemini.once({ contents: [{ role: 'user', parts: [{ text }] }], system })
      : (await FreeAI.stream({ system, history: [], userText: text })).text.trim();
    return { text: out, detected: sl };
  }
}

/* ============================== Status UI ============================== */
const STATUS_TEXT = { idle: 'Siap', listening: 'Mendengarkan…', thinking: 'Berpikir…', speaking: 'Berbicara…' };
function setStatus(state, text) {
  $('#status-dot').className = 'dot ' + (state === 'idle' ? '' : state);
  $('#status-text').textContent = text || STATUS_TEXT[state] || state;
}

function bubble(container, cls, html) {
  const el = document.createElement('div');
  el.className = 'bubble ' + cls;
  el.innerHTML = html;
  container.appendChild(el);
  return el;
}

function scrollDown(el) { requestAnimationFrame(() => { el.scrollTop = el.scrollHeight; }); }

/* ============================== NGOBROL (Voice AI) ============================== */
const Talk = {
  active: false, state: 'idle', history: store('talkHistory') || [], lastLang: store('lastLang') || null,
  abort: null, capture: null, misses: 0, runId: 0,

  get msgs() { return $('#talk-msgs'); },

  systemPrompt() {
    const styles = {
      friend: 'a warm, cheerful, casual best friend. React naturally (e.g. "wah", "oh iya?", laughs), show empathy, and sometimes ask a short follow-up question to keep the chat flowing',
      tutor: 'a patient, encouraging language tutor. Gently correct mistakes, give a better phrasing, and keep the user practicing with short questions',
      pro: 'a professional, concise and precise assistant. Get straight to the point',
    };
    const hint = S.talkLang !== 'auto' ? `The user said they will speak ${langByAny(S.talkLang).name} (${S.talkLang}), but still follow the language they actually use.` : '';
    return [
      `You are "${S.name || 'Nara'}", a voice-based AI companion inside the LiveVoice app. Personality: ${styles[S.style] || styles.friend}.`,
      'LANGUAGE: Automatically detect the language the user speaks or writes (any language, including regional ones like Javanese, Sundanese, Balinese, or mixed slang) and ALWAYS reply in that same language, naturally, like a native speaker. If they ask you to switch language or practice another language, do it. ' + hint,
      'OUTPUT FORMAT (mandatory, every reply): the very first line must be [[LANG|TRANSCRIPT]] where LANG is the BCP-47 code of the language of YOUR reply (e.g. id-ID, en-US, ja-JP, jv-ID, su-ID, ar-SA) and TRANSCRIPT is an exact transcript of what the user just said, in its original script. Then a newline, then your reply.',
      'SPOKEN STYLE: your reply is read aloud by text-to-speech, so write plain conversational sentences: no markdown, no bullet lists, no emoji, no URLs, no headings. Keep it short (usually 1-3 sentences, under 60 words) unless the user explicitly asks for detail or a story.',
      AI.useGemini() ? '' : 'KNOWLEDGE LIMIT: you cannot browse the internet and your knowledge may be out of date. For current officeholders, news, prices, scores, or anything that may have changed recently, give your best knowledge but clearly say it might be outdated and suggest checking a current source.',
      'ACCURACY: be factually correct. For current events, prices, schedules, sports, weather, or anything time-sensitive, use Google Search. If you are not sure, say so honestly instead of guessing. Never invent facts.',
      'If the audio is unclear, silent, or just noise, use an empty TRANSCRIPT and briefly ask the user to repeat, in the language you last used.',
      `Current date/time: ${new Date().toLocaleString('id-ID', { dateStyle: 'full', timeStyle: 'short' })}. Device language: ${deviceLang}.`,
    ].join('\n');
  },

  setState(st, hint) {
    this.state = st;
    $('#orb').className = 'orb ' + (st === 'idle' ? '' : st);
    $('#orb-icon').innerHTML = `<use href="#${st === 'speaking' || st === 'thinking' ? 'i-stop' : 'i-mic'}"/>`;
    const hints = {
      idle: 'Ketuk untuk mulai ngobrol',
      listening: 'Bicara sekarang… (ketuk untuk kirim)',
      thinking: 'Sedang berpikir… (ketuk untuk potong)',
      speaking: 'Ketuk untuk memotong & bicara',
    };
    $('#orb-hint').textContent = hint || hints[st];
    if (currentView === 'talk') setStatus(st);
  },

  level(v) { document.documentElement.style.setProperty('--orb-level', v.toFixed(3)); },

  needKey() {
    if (S.provider !== 'gemini' || Gemini.hasKey()) return false;
    toast('Isi API key Gemini di Setelan, atau pilih "AI gratis tanpa API key"', 3500);
    showView('settings');
    $('#set-key').focus();
    return true;
  },

  async onOrb() {
    unlockAudio();
    if (this.needKey()) return;
    if (this.state === 'idle') return this.start();
    if (this.state === 'listening') {
      // kirim sekarang bila sudah ada ucapan, kalau belum → berhenti
      if (this.capture && this.capture.hasSpeech && this.capture.hasSpeech()) this.capture.stop(true);
      else if (this.capture && !this.capture.hasSpeech) this.capture.stop(); // STT HP: selesaikan sekarang
      else this.end();
      return;
    }
    // thinking / speaking → potong (barge-in) lalu langsung dengarkan
    this.interrupt();
    this.active = true;
    this.loop();
  },

  start() { this.active = true; this.misses = 0; this.loop(); },

  interrupt() {
    this.runId++;
    if (this.abort) this.abort.abort();
    TTS.stop();
  },

  end() {
    this.active = false;
    this.interrupt();
    if (this.capture) this.capture.stop(false);
    this.capture = null;
    this.level(0);
    $('#talk-live').textContent = '';
    this.setState('idle');
  },

  useDeviceEngine() {
    if (!AI.useGemini()) return DeviceSTT.available; // mode tanpa key: suara dikenali oleh HP
    if (S.engine === 'device' && DeviceSTT.available) return true;
    return !navigator.mediaDevices || !navigator.mediaDevices.getUserMedia; // fallback
  },

  async loop() {
    const run = ++this.runId;
    while (this.active && run === this.runId) {
      this.setState('listening');
      const input = await this.captureTurn();
      if (!this.active || run !== this.runId) return;
      if (!input) {
        if (++this.misses >= 3) { this.end(); toast('Aku berhenti mendengar. Ketuk bola untuk lanjut ngobrol.'); return; }
        continue;
      }
      this.misses = 0;
      await this.respond(input, run);
      if (run !== this.runId) return;
      if (!S.handsfree) { this.active = false; this.setState('idle'); return; }
    }
  },

  async captureTurn() {
    const live = $('#talk-live');
    live.textContent = '';
    if (this.useDeviceEngine()) {
      const lang = S.talkLang !== 'auto' ? S.talkLang : (this.lastLang || deviceLang);
      $('#talk-engine-label').textContent = 'HP · ' + (langByAny(lang) || { name: lang }).name;
      this.capture = DeviceSTT.listen({ lang, silenceMs: S.silenceMs, onPartial: (t) => { live.textContent = t; } });
      const text = await this.capture.promise;
      this.capture = null;
      return text ? { text, lang } : null;
    }
    if (!AI.useGemini()) { toast('Pengenal suara tidak tersedia di perangkat ini. Ketik pesan saja ya.'); this.end(); return null; }
    $('#talk-engine-label').textContent = 'Universal AI · deteksi otomatis';
    this.capture = Mic.listen({ silenceMs: S.silenceMs, onLevel: (v) => this.level(v) });
    const audio = await this.capture.promise;
    this.capture = null;
    return audio ? { audio } : null;
  },

  async send(text) {
    unlockAudio();
    if (this.needKey() || !text.trim()) return;
    this.interrupt();
    if (this.capture) this.capture.stop(false);
    const run = ++this.runId;
    await this.respond({ text: text.trim() }, run);
    if (this.active && run === this.runId && S.handsfree) this.loop();
    else if (run === this.runId) this.setState('idle');
  },

  async respond(input, run) {
    $('#talk-empty').classList.add('hidden');
    const scroller = $('#talk-scroll');
    const me = bubble(this.msgs, 'me', `<div class="meta">Kamu</div><div class="t">${input.text ? esc(input.text) : '🎤 <i>pesan suara…</i>'}</div>`);
    const ai = bubble(this.msgs, 'ai', `<div class="meta">${esc(S.name || 'Nara')}</div><div class="t"><span class="typing"><i></i><i></i><i></i></span></div>`);
    scrollDown(scroller);
    this.setState('thinking');
    $('#talk-live').textContent = '';

    const userParts = input.audio
      ? [{ inlineData: { mimeType: 'audio/wav', data: input.audio.base64 } }, { text: '(Voice message from the user. Listen carefully, then follow the output format.)' }]
      : [{ text: input.text }];
    const contents = this.history.slice(-20).map((h) => ({ role: h.role, parts: [{ text: h.text }] }));
    contents.push({ role: 'user', parts: userParts });

    let raw = '', header = null, reply = '', transcript = input.text || '';
    let lang = input.lang || guessLang(input.text) || this.lastLang || deviceLang;
    let spoke = false;
    const tEl = ai.querySelector('.t');
    const speaker = new SentenceStream((s) => {
      if (!S.ttsOn || run !== this.runId) return;
      if (!spoke) { spoke = true; this.setState('speaking'); }
      TTS.speak(s, lang);
    });
    const feed = (delta) => {
      if (header === null) {
        raw += delta;
        const t = raw.replace(/^\s+/, '');
        if (t.startsWith('[[')) {
          const end = t.indexOf(']]');
          if (end < 0) { if (t.length < 600) return; header = ''; delta = t; }
          else {
            header = t.slice(2, end);
            const bar = header.indexOf('|');
            const code = (bar >= 0 ? header.slice(0, bar) : header).trim();
            if (/^[a-z]{2,3}(-[A-Za-z]{2,4})?$/i.test(code)) lang = normLang(code);
            if (bar >= 0 && !input.text) transcript = header.slice(bar + 1).trim();
            delta = t.slice(end + 2).replace(/^\s*\n?/, '');
            if (!input.text) me.querySelector('.t').innerHTML = transcript ? esc(transcript) : '🎤 <i>(tidak terdengar jelas)</i>';
          }
        } else if (t.length >= 2) { header = ''; delta = t; lang = guessLang(t) || lang; }
        else return;
      }
      if (!delta) return;
      reply += delta;
      tEl.textContent = reply;
      speaker.push(delta);
      scrollDown(scroller);
    };

    this.abort = new AbortController();
    try {
      const res = AI.useGemini()
        ? await Gemini.stream({ contents, system: this.systemPrompt(), onText: feed, signal: this.abort.signal })
        : await FreeAI.stream({ system: this.systemPrompt(), history: this.history.slice(-16), userText: input.text, onText: feed, signal: this.abort.signal });
      if (run !== this.runId) return;
      if (header === null && raw) { // jawaban sangat pendek / header terpotong
        header = ''; reply = raw.replace(/^\s*\[\[[^\]]*\]?\]?\s*/, '').trim(); tEl.textContent = reply; speaker.push(reply);
      }
      speaker.flush();
      reply = reply.trim();
      if (!reply) tEl.textContent = '…';
      this.lastLang = lang; store('lastLang', lang);
      this.addTools(ai, reply, lang, res.sources);
      if (transcript) this.history.push({ role: 'user', text: transcript });
      else this.history.push({ role: 'user', text: '(unclear voice message)' });
      this.history.push({ role: 'model', text: reply });
      this.history = this.history.slice(-40);
      store('talkHistory', this.history);
      if (S.ttsOn && reply) {
        if (!spoke) this.setState('speaking');
        await TTS.idle();
      }
    } catch (e) {
      if (e.name === 'AbortError' || run !== this.runId) { ai.remove(); return; }
      ai.remove();
      bubble(this.msgs, 'err', esc(e.message === 'NO_KEY' ? 'API key belum diisi.' : e.message || 'Terjadi kesalahan'));
      if (!navigator.onLine) toast('Tidak ada internet');
      this.active = false; this.setState('idle');
    } finally {
      this.abort = null;
      scrollDown(scroller);
    }
  },

  addTools(el, text, lang, sources) {
    if (sources && sources.length) {
      const s = document.createElement('div'); s.className = 'sources';
      s.innerHTML = sources.slice(0, 4).map((x) => `<a href="${esc(x.uri)}" target="_blank" rel="noopener">${esc(x.title)}</a>`).join('');
      el.appendChild(s);
    }
    const tools = document.createElement('div'); tools.className = 'tools';
    tools.innerHTML = '<button data-a="speak">🔊 Ulang</button><button data-a="copy">Salin</button><button data-a="tr">Terjemahkan</button>';
    tools.onclick = async (e) => {
      const a = e.target.dataset.a;
      if (a === 'speak') { TTS.stop(); new SentenceStream((s) => TTS.speak(s, lang)).push(text + '\n'); }
      if (a === 'copy') copyText(text);
      if (a === 'tr') {
        const target = (lang || '').startsWith('id') ? 'en' : 'id';
        try { const r = await translate(text, target); const d = document.createElement('div'); d.className = 'tr'; d.textContent = r.text; el.insertBefore(d, tools); e.target.remove(); }
        catch (err) { toast(err.message); }
      }
    };
    el.appendChild(tools);
  },

  renderHistory() {
    this.msgs.innerHTML = '';
    if (!this.history.length) { $('#talk-empty').classList.remove('hidden'); return; }
    $('#talk-empty').classList.add('hidden');
    for (const h of this.history) {
      if (h.role === 'user') bubble(this.msgs, 'me', `<div class="meta">Kamu</div><div class="t">${esc(h.text)}</div>`);
      else { const b = bubble(this.msgs, 'ai', `<div class="meta">${esc(S.name || 'Nara')}</div><div class="t">${esc(h.text)}</div>`); this.addTools(b, h.text, this.lastLang); }
    }
    scrollDown($('#talk-scroll'));
  },

  transcript() { return this.history.map((h) => `${h.role === 'user' ? 'Kamu' : S.name}: ${h.text}`).join('\n\n'); },
  clear() { this.end(); this.history = []; store('talkHistory', []); this.renderHistory(); },
};

/* ============================== TERJEMAH (juru bahasa dua arah) ============================== */
const Tr = {
  busy: false, capture: null, log: [],

  fill() {
    const opts = LANGS.map((l) => `<option value="${l.tr}">${l.flag} ${l.name}</option>`).join('');
    $('#tr-lang-a').innerHTML = opts; $('#tr-lang-b').innerHTML = opts;
    $('#tr-lang-a').value = S.trA; $('#tr-lang-b').value = S.trB;
    this.labels();
  },
  labels() {
    $('#tr-mic-a-label').textContent = langByTr(S.trA).name;
    $('#tr-mic-b-label').textContent = langByTr(S.trB).name;
  },

  async mic(side) {
    unlockAudio();
    const btn = $('#tr-mic-' + side);
    if (this.capture) { const was = this.capture.side; this.capture.stop(); if (was === side) return; await sleep(150); }
    TTS.stop();
    const from = langByTr(side === 'a' ? S.trA : S.trB);
    const to = langByTr(side === 'a' ? S.trB : S.trA);
    $('#tr-empty').classList.add('hidden');
    const box = $('#tr-interim'); box.classList.remove('hidden');
    $('#tr-interim-text').textContent = '…';
    btn.classList.add('active'); setStatus('listening', `Mendengarkan ${from.name}…`);

    let text = '';
    if (DeviceSTT.available) {
      const c = DeviceSTT.listen({ lang: from.code, silenceMs: S.silenceMs, onPartial: (t) => { $('#tr-interim-text').textContent = t; scrollDown($('#tr-scroll')); } });
      this.capture = { side, stop: c.stop };
      text = await c.promise;
    } else if (AI.useGemini()) {
      const c = Mic.listen({ silenceMs: S.silenceMs, onLevel: () => {} });
      this.capture = { side, stop: () => c.stop(true) };
      const audio = await c.promise;
      if (audio) {
        setStatus('thinking', 'Mentranskrip…');
        text = await Gemini.once({ contents: [{ role: 'user', parts: [{ inlineData: { mimeType: 'audio/wav', data: audio.base64 } }, { text: `Transcribe this ${from.name} speech exactly. Output only the transcript.` }] }] }).catch(() => '');
      }
    } else toast('Pengenal suara tidak tersedia di browser ini. Pakai Chrome atau ketik teksnya.');
    this.capture = null;
    btn.classList.remove('active'); box.classList.add('hidden');
    if (text) await this.translateAndShow(text, from, to);
    setStatus('idle');
  },

  async translateAndShow(text, from, to, pre) {
    const el = bubble($('#tr-msgs'), from.tr === S.trB ? 'ai' : 'me', `<div class="meta">${from.flag} ${esc(from.name)} → ${to.flag} ${esc(to.name)}</div><div>${esc(text)}</div><div class="tr">…</div>`);
    scrollDown($('#tr-scroll'));
    setStatus('thinking', 'Menerjemahkan…');
    try {
      const out = pre || (await translate(text, to.tr, from.tr)).text;
      el.querySelector('.tr').textContent = out;
      this.log.push(`[${from.name}] ${text}\n[${to.name}] ${out}`);
      scrollDown($('#tr-scroll'));
      if (S.ttsOn) { setStatus('speaking'); new SentenceStream((s) => TTS.speak(s, to.code)).push(out + '\n'); await TTS.idle(); }
    } catch (e) { el.querySelector('.tr').textContent = '⚠ ' + e.message; }
    setStatus('idle');
  },

  /** Teks ketikan: bahasa dideteksi otomatis. Bahasa B → ke A, bahasa lain apa pun → ke B. */
  async typed(text) {
    text = text.trim();
    if (!text) return;
    unlockAudio();
    $('#tr-empty').classList.add('hidden');
    const base = (c) => String(c || '').toLowerCase().split('-')[0];
    try {
      const probe = await translate(text, S.trB);
      const det = probe.detected || 'auto';
      const from = langByAny(det) || { code: det, tr: det, name: det.toUpperCase(), flag: '🌐' };
      if (base(det) === base(S.trB)) return this.translateAndShow(text, langByTr(S.trB), langByTr(S.trA));
      return this.translateAndShow(text, from, langByTr(S.trB), probe.text);
    } catch (e) { toast(e.message); }
  },

  transcript() { return this.log.join('\n\n'); },
  clear() { this.log = []; $('#tr-msgs').innerHTML = ''; $('#tr-empty').classList.remove('hidden'); },
};

/* ============================== TULIS ULANG (rewrite, simpulkan, terjemah, tanya jawab) ============================== */
/** Satu pintu untuk meminta jawaban AI (Gemini bila dipilih & ada key, selain itu AI gratis). */
async function askAI({ system, history = [], userText, onText, signal }) {
  if (AI.useGemini()) {
    const contents = history.map((h) => ({ role: h.role === 'model' ? 'model' : 'user', parts: [{ text: h.text }] }));
    contents.push({ role: 'user', parts: [{ text: userText }] });
    return Gemini.stream({ contents, system, onText, signal, useSearch: false, temperature: 0.5, maxTokens: 2048 });
  }
  return FreeAI.stream({ system, history, userText, onText, signal });
}

const Rw = {
  log: store('rwLog') || [], // [{role:'user'|'model', text, kind}]
  busy: false, dictating: false, dcap: null, abort: null,

  get src() { return $('#rw-src').value.trim(); },
  setSrc(t) { $('#rw-src').value = t; this.count(); store('rwSrc', t); },
  count() { const n = (this.src.match(/\S+/g) || []).length; $('#rw-count').textContent = n + ' kata'; },

  outLang() {
    const v = S.rwLang || 'auto';
    if (v === 'auto') return 'the SAME language as the source text (detect it automatically; if mixed, use the dominant one)';
    const l = langByTr(v); return `${l.name.replace(/^\S+\s/, '')} (${l.code})`;
  },

  system(task) {
    const tasks = {
      rewrite: 'Rewrite the text or conversation into clear, natural, well-structured writing. Fix grammar and spelling, remove filler words, repetitions and false starts, keep every important meaning. If it is a dialogue, keep it as a dialogue with clear speaker labels.',
      summary: 'Summarize the text or conversation: start with a one-sentence gist, then 3-6 short key points (each line starting with "- "), then a one-line conclusion starting with "Kesimpulan:" translated into the output language.',
      notes: 'Extract the important points from the conversation: key facts, decisions made, and action items (who does what, by when if mentioned). Use short lines starting with "- ", grouped under short headings.',
      qa: 'Help the user with the source text: answer their question, or if they are answering one of your earlier questions or asking for a change, produce the improved version. Use the source text as context; if the answer is not in the text, use general knowledge and say so. You cannot browse the internet; for recent facts say your info might be outdated.',
    };
    return [
      `You are the writing assistant inside the Herrlhyvoice app: an expert multilingual editor, summarizer and translator.`,
      `TASK: ${tasks[task]}`,
      task === 'qa'
        ? 'LANGUAGE: reply in the language the user writes their question in (detect automatically).'
        : `LANGUAGE: write the result in ${this.outLang()}.`,
      'FORMAT: plain text only (no markdown symbols like ** or #). Simple lines starting with "- " are fine.',
      'FOLLOW-UP (mandatory): after the result, add ONE final line that starts with [[Q]] followed by 2-3 short, friendly questions you ask the user to make the result better or to continue smoothly (e.g. preferred tone, missing details, what to do next), separated by " | ", in the same language as your reply.',
    ].join('\n');
  },

  bind() {
    const sel = $('#rw-lang');
    sel.innerHTML = '<option value="auto">✨ Otomatis (ikut bahasa teks)</option>' + LANGS.map((l) => `<option value="${l.tr}">${l.flag} ${l.name}</option>`).join('');
    sel.value = S.rwLang || 'auto';
    sel.onchange = () => { S.rwLang = sel.value; saveSettings(); };
    $('#rw-src').value = store('rwSrc') || '';
    $('#rw-src').oninput = () => { this.count(); store('rwSrc', $('#rw-src').value); };
    this.count();
    $('#rw-from-talk').onclick = () => {
      if (!Talk.history.length) return toast('Belum ada obrolan di tab Ngobrol');
      this.setSrc(Talk.history.map((h) => `${h.role === 'user' ? 'Aku' : (S.name || 'Nara')}: ${h.text}`).join('\n'));
      toast('Obrolan dimasukkan');
    };
    $('#rw-from-tr').onclick = () => { const t = Tr.transcript(); if (!t) return toast('Belum ada terjemahan'); this.setSrc(t); toast('Terjemahan dimasukkan'); };
    $('#rw-paste').onclick = async () => {
      try { const t = await navigator.clipboard.readText(); if (t) this.setSrc((this.src ? this.src + '\n' : '') + t); else toast('Clipboard kosong'); }
      catch { toast('Tekan lama kolom teks lalu pilih Tempel'); $('#rw-src').focus(); }
    };
    $('#rw-dictate').onclick = () => (this.dictating ? this.stopDictate() : this.dictate());
    $$('#view-rewrite .act').forEach((b) => (b.onclick = () => this.run(b.dataset.act)));
    $('#rw-form').onsubmit = (e) => { e.preventDefault(); const i = $('#rw-input'); const v = i.value.trim(); if (!v) return; i.value = ''; this.ask(v); };
    $('#rw-ask-mic').onclick = () => this.askByVoice();
    this.render();
  },

  sttLang() {
    const v = S.rwLang && S.rwLang !== 'auto' ? langByTr(S.rwLang).code : null;
    return v || (S.talkLang !== 'auto' ? S.talkLang : (Talk.lastLang || deviceLang));
  },

  async dictate() {
    unlockAudio();
    if (!DeviceSTT.available) return toast('Pengenal suara tidak tersedia di perangkat ini');
    TTS.stop();
    this.dictating = true;
    $('#rw-dictate').classList.add('rec'); $('#rw-dictate-label').textContent = 'Stop dikte';
    setStatus('listening', 'Mendikte…');
    const ta = $('#rw-src');
    while (this.dictating) {
      const base = ta.value.replace(/\s+$/, '');
      this.dcap = DeviceSTT.listen({ lang: this.sttLang(), silenceMs: 2000, onPartial: (t) => { ta.value = (base ? base + ' ' : '') + t; this.count(); ta.scrollTop = ta.scrollHeight; } });
      const t = await this.dcap.promise;
      ta.value = (base ? base + ' ' : '') + (t || '');
      ta.value = ta.value.replace(/\s+$/, '');
      this.count(); store('rwSrc', ta.value);
      await sleep(50);
    }
  },

  stopDictate() {
    this.dictating = false;
    if (this.dcap) this.dcap.stop();
    $('#rw-dictate').classList.remove('rec'); $('#rw-dictate-label').textContent = 'Dikte';
    setStatus('idle');
  },

  async askByVoice() {
    unlockAudio();
    if (!DeviceSTT.available) return toast('Pengenal suara tidak tersedia di perangkat ini');
    const btn = $('#rw-ask-mic');
    if (this.qcap) { this.qcap.stop(); return; }
    TTS.stop();
    btn.classList.add('rec'); setStatus('listening', 'Bicara pertanyaanmu…');
    const input = $('#rw-input');
    this.qcap = DeviceSTT.listen({ lang: this.sttLang(), silenceMs: S.silenceMs, onPartial: (t) => { input.value = t; } });
    const t = await this.qcap.promise;
    this.qcap = null; btn.classList.remove('rec'); setStatus('idle');
    input.value = '';
    if (t) this.ask(t, true);
  },

  setBusy(b) {
    this.busy = b;
    $$('#view-rewrite .act').forEach((x) => (x.disabled = b));
  },

  /** Pisahkan hasil dan baris pertanyaan lanjutan [[Q]]. */
  split(text) {
    const i = text.lastIndexOf('[[Q]]');
    if (i < 0) return { body: text.trim(), qs: [] };
    const qs = text.slice(i + 5).split('|').map((q) => q.replace(/^[\s\-•]+|\s+$/g, '')).filter((q) => q.length > 2).slice(0, 3);
    return { body: text.slice(0, i).trim(), qs };
  },

  bubbleFor(entry) {
    const box = $('#rw-msgs');
    if (entry.role === 'user') {
      return bubble(box, 'me', `<div class="meta">${esc(entry.label || 'Kamu')}</div><div class="out">${esc(entry.text)}</div>`);
    }
    const { body, qs } = this.split(entry.text);
    const el = bubble(box, 'ai', `<div class="meta">${esc(entry.label || 'Hasil')}</div><div class="out"></div>`);
    el.querySelector('.out').textContent = body;
    this.decorate(el, body, qs);
    return el;
  },

  decorate(el, body, qs) {
    if (qs && qs.length) {
      const q = document.createElement('div'); q.className = 'qchips';
      q.innerHTML = '<span class="qlabel">Biar makin pas, aku mau tanya:</span>' + qs.map((x) => `<button type="button">${esc(x)}</button>`).join('');
      q.onclick = (e) => {
        const b = e.target.closest('button'); if (!b) return;
        const input = $('#rw-input'); input.value = ''; input.placeholder = b.textContent; input.focus();
        input.dataset.q = b.textContent;
      };
      el.appendChild(q);
    }
    const tools = document.createElement('div'); tools.className = 'tools';
    tools.innerHTML = '<button data-a="copy">Salin</button><button data-a="speak">🔊 Dengarkan</button><button data-a="use">Jadikan sumber</button>';
    tools.onclick = (e) => {
      const a = e.target.dataset.a;
      if (a === 'copy') copyText(body);
      if (a === 'speak') { unlockAudio(); TTS.stop(); const lang = guessLang(body) || (S.rwLang && S.rwLang !== 'auto' ? langByTr(S.rwLang).code : this.sttLang()); new SentenceStream((x) => TTS.speak(x, lang)).push(body + '\n'); }
      if (a === 'use') { this.setSrc(body); $('#rw-scroll').scrollTop = 0; toast('Dijadikan teks sumber'); }
    };
    el.appendChild(tools);
  },

  push(entry) { this.log.push(entry); this.log = this.log.slice(-30); store('rwLog', this.log); },

  render() {
    $('#rw-msgs').innerHTML = '';
    this.log.forEach((e) => this.bubbleFor(e));
  },

  async run(act) {
    unlockAudio();
    if (this.dictating) this.stopDictate();
    const src = this.src;
    if (!src) { toast('Isi dulu teks sumbernya'); $('#rw-src').focus(); return; }
    if (this.busy) return;
    const labels = { rewrite: '✍️ Tulis ulang', summary: '📝 Kesimpulan', translate: '🌐 Terjemahan', notes: '📋 Poin penting' };
    if (act === 'translate') return this.translate(src);
    await this.generate({ kind: act, label: labels[act], userText: `SOURCE TEXT:\n"""\n${src}\n"""` });
  },

  async translate(src) {
    // terjemahan memakai mesin terjemah langsung → instan, tanpa antre AI
    this.setBusy(true);
    const el = bubble($('#rw-msgs'), 'ai', '<div class="meta">🌐 Terjemahan</div><div class="out"><span class="typing"><i></i><i></i><i></i></span></div>');
    scrollDown($('#rw-scroll'));
    try {
      let tl = S.rwLang && S.rwLang !== 'auto' ? S.rwLang : null;
      if (!tl) {
        // otomatis: ke bahasa HP, atau ke Inggris bila teks sudah berbahasa HP
        const dev = deviceLang.split('-')[0] === 'jv' || deviceLang.split('-')[0] === 'su' ? 'id' : langByAny(deviceLang)?.tr || 'id';
        const probe = await translate(src, dev);
        tl = (probe.detected || '').split('-')[0] === dev.split('-')[0] ? (dev === 'en' ? 'id' : 'en') : dev;
        if (tl === dev) { this.finishTranslate(el, probe.text, langByTr(tl)); return; }
      }
      const r = await translate(src, tl);
      this.finishTranslate(el, r.text, langByTr(tl));
    } catch (e) { el.querySelector('.out').textContent = '⚠ ' + e.message; }
    finally { this.setBusy(false); }
  },

  finishTranslate(el, text, lang) {
    el.querySelector('.meta').textContent = `🌐 Terjemahan → ${lang.name}`;
    el.querySelector('.out').textContent = text;
    this.decorate(el, text, []);
    this.push({ role: 'model', text, label: `🌐 Terjemahan → ${lang.name}`, kind: 'translate' });
    scrollDown($('#rw-scroll'));
  },

  async ask(question, spoken = false) {
    unlockAudio();
    const input = $('#rw-input');
    const answeringQ = input.dataset.q; delete input.dataset.q; input.placeholder = 'Tanya apa saja / jawab pertanyaanku…';
    const q = answeringQ ? `(Menjawab pertanyaanmu "${answeringQ}") ${question}` : question;
    this.push({ role: 'user', text: question, label: answeringQ ? `Kamu → ${answeringQ}` : 'Kamu' });
    this.bubbleFor(this.log[this.log.length - 1]);
    const src = this.src;
    const ctx = src ? `SOURCE TEXT:\n"""\n${src.slice(0, 12000)}\n"""\n\n` : '';
    await this.generate({ kind: 'qa', label: '💬 Jawaban', userText: `${ctx}USER: ${q}`, speak: spoken, history: true });
  },

  async generate({ kind, label, userText, speak = false, history = false }) {
    if (this.busy) { this.abort && this.abort.abort(); }
    this.setBusy(true);
    const el = bubble($('#rw-msgs'), 'ai', `<div class="meta">${esc(label)}</div><div class="out"><span class="typing"><i></i><i></i><i></i></span></div>`);
    const out = el.querySelector('.out');
    scrollDown($('#rw-scroll'));
    setStatus('thinking', 'Menulis…');
    let full = '';
    const spk = speak && S.ttsOn ? new SentenceStream((x) => TTS.speak(x, guessLang(x) || this.sttLang())) : null;
    this.abort = new AbortController();
    try {
      // riwayat tanya-jawab singkat supaya AI ingat pertanyaan & hasil sebelumnya
      const hist = history ? this.log.slice(-7, -1).map((e) => ({ role: e.role, text: e.text.slice(0, 2500) })) : [];
      await askAI({
        system: this.system(kind), history: hist, userText, signal: this.abort.signal,
        onText: (d) => {
          full += d;
          const vis = full.split('[[Q]]')[0];
          out.textContent = vis.replace(/^\s+/, '');
          if (spk) spk.push(d.split('[[Q]]')[0]);
          scrollDown($('#rw-scroll'));
        },
      });
      if (spk) spk.flush();
      const { body, qs } = this.split(full);
      out.textContent = body || '…';
      this.decorate(el, body, qs);
      this.push({ role: 'model', text: full.trim(), label, kind });
      if (speak && S.ttsOn) { setStatus('speaking'); await TTS.idle(); }
    } catch (e) {
      if (e.name === 'AbortError') { el.remove(); return; }
      out.textContent = '⚠ ' + (e.message === 'NO_KEY' ? 'API key Gemini kosong. Pilih AI gratis di Setelan.' : e.message);
    } finally {
      this.setBusy(false); this.abort = null; setStatus('idle');
      scrollDown($('#rw-scroll'));
    }
  },

  transcript() {
    return [this.src && `SUMBER:\n${this.src}`, ...this.log.map((e) => `${e.label || (e.role === 'user' ? 'Kamu' : 'Hasil')}:\n${this.split(e.text).body}`)].filter(Boolean).join('\n\n');
  },

  clear() { this.log = []; store('rwLog', []); this.render(); this.setSrc(''); },
};

/* ============================== Navigasi & UI ============================== */
let currentView = 'talk';
function showView(v) {
  currentView = v;
  $$('.view').forEach((el) => el.classList.toggle('active', el.id === 'view-' + v));
  $$('.nav-btn').forEach((b) => b.classList.toggle('active', b.dataset.view === v));
  const titles = { talk: 'Herrlhyvoice', translate: 'Penerjemah', rewrite: 'Tulis Ulang', settings: 'Setelan' };
  $('#title').textContent = titles[v];
  if (v !== 'rewrite' && Rw.dictating) Rw.stopDictate();
  if (v === 'talk') Talk.setState(Talk.state);
  else setStatus('idle');
}

let audioUnlocked = false;
function unlockAudio() {
  // browser butuh gestur pengguna sebelum boleh bersuara
  if (audioUnlocked || NativeTTS || !window.speechSynthesis) return;
  audioUnlocked = true;
  try { const u = new SpeechSynthesisUtterance(' '); u.volume = 0; speechSynthesis.speak(u); } catch {}
}

function renderTtsBtn() {
  const b = $('#btn-tts');
  b.classList.toggle('on', S.ttsOn);
  b.innerHTML = `<svg><use href="#${S.ttsOn ? 'i-vol' : 'i-volx'}"/></svg>`;
}

function talkLangLabel() {
  $('#talk-lang-label').textContent = S.talkLang === 'auto' ? 'Bahasa: Otomatis' : `${langByAny(S.talkLang).flag} ${langByAny(S.talkLang).name}`;
  $('#talk-engine-label').textContent = AI.useGemini() && S.engine === 'ai' ? 'Gemini · deteksi otomatis' : `${AI.label()} · suara HP`;
}

function openLangSheet() {
  const grid = $('#lang-grid');
  const items = [{ code: 'auto', name: 'Otomatis', flag: '✨' }, ...LANGS];
  grid.innerHTML = items.map((l) => `<button data-c="${l.code}" class="${S.talkLang === l.code ? 'sel' : ''}">${l.flag} ${esc(l.name)}</button>`).join('');
  $('#lang-sheet').classList.remove('hidden');
}

function bindSettings() {
  const key = $('#set-key'), model = $('#set-model');
  key.value = S.apiKey; model.value = S.model;
  key.onchange = () => { S.apiKey = key.value.trim(); saveSettings(); };
  model.onchange = () => { S.model = model.value.trim() || DEFAULTS.model; Gemini.noThinking = Gemini.noTools = false; Gemini.working = null; Gemini.exhausted = {}; store('workingModel', null); saveSettings(); };
  $('#set-key-show').onclick = () => { key.type = key.type === 'password' ? 'text' : 'password'; };
  $('#set-test').onclick = async () => {
    S.apiKey = key.value.trim(); S.model = model.value.trim() || DEFAULTS.model; Gemini.noTools = false; saveSettings();
    const out = $('#set-test-result'); out.textContent = 'Menguji…';
    const t0 = performance.now();
    try {
      if (AI.useGemini()) {
        Gemini.exhausted = {}; Gemini.working = null; store('workingModel', null);
        const r = await Gemini.once({ contents: [{ role: 'user', parts: [{ text: 'Say "OK" only.' }] }] });
        out.textContent = `✅ Gemini terhubung lewat model ${Gemini.working} (${Math.round(performance.now() - t0)} ms): ${r.slice(0, 40)}`;
      } else {
        if (S.provider === 'gemini') throw new Error('API key kosong');
        const r = await FreeAI.stream({ history: [], userText: 'Reply with exactly: OK' });
        out.textContent = `✅ AI gratis terhubung (${Math.round(performance.now() - t0)} ms): ${r.text.slice(0, 40)}`;
      }
    } catch (e) { out.textContent = '❌ ' + (e.message === 'NO_KEY' ? 'API key kosong' : e.message); }
  };
  const syncProvider = () => { $('#gemini-fields').classList.toggle('hidden', S.provider !== 'gemini'); talkLangLabel(); };
  $$('input[name=provider]').forEach((r) => { r.checked = r.value === S.provider; r.onchange = () => { S.provider = r.value; saveSettings(); syncProvider(); }; });
  syncProvider();
  $$('input[name=engine]').forEach((r) => { r.checked = r.value === S.engine; r.onchange = () => { S.engine = r.value; saveSettings(); talkLangLabel(); }; });
  const bindCheck = (id, k) => { const el = $(id); el.checked = S[k]; el.onchange = () => { S[k] = el.checked; saveSettings(); }; };
  bindCheck('#set-handsfree', 'handsfree'); bindCheck('#set-search', 'search');
  const bindRange = (id, k, fmt) => {
    const el = $(id), lab = $(id + '-val');
    el.value = S[k]; lab.textContent = fmt(S[k]);
    el.oninput = () => { S[k] = parseFloat(el.value); lab.textContent = fmt(S[k]); saveSettings(); };
  };
  bindRange('#set-silence', 'silenceMs', (v) => `${(v / 1000).toFixed(1)} detik`);
  bindRange('#set-rate', 'rate', (v) => `${v.toFixed(2)}×`);
  bindRange('#set-pitch', 'pitch', (v) => v.toFixed(2));
  const name = $('#set-name'); name.value = S.name; name.onchange = () => { S.name = name.value.trim() || 'Nara'; saveSettings(); };
  const style = $('#set-style'); style.value = S.style; style.onchange = () => { S.style = style.value; saveSettings(); };
  $('#set-voice-test').onclick = () => {
    unlockAudio(); TTS.stop();
    const l = Talk.lastLang || deviceLang;
    const samples = { id: `Halo! Aku ${S.name}. Seneng banget bisa ngobrol sama kamu.`, en: `Hi! I'm ${S.name}. So happy to chat with you.`, ja: `こんにちは、${S.name}です。よろしくね。` };
    TTS.speak(samples[l.split('-')[0]] || samples.en, samples[l.split('-')[0]] ? l : 'en-US');
  };
  $('#platform-info').textContent = isNative ? 'Mode aplikasi Android (suara native).' : 'Mode web.';
}

function bindUI() {
  $$('.nav-btn').forEach((b) => (b.onclick = () => showView(b.dataset.view)));

  // header
  $('#btn-tts').onclick = () => { S.ttsOn = !S.ttsOn; saveSettings(); renderTtsBtn(); if (!S.ttsOn) TTS.stop(); toast(S.ttsOn ? 'Suara jawaban aktif' : 'Suara jawaban mati'); };
  $('#btn-copy').onclick = () => {
    const t = currentView === 'translate' ? Tr.transcript() : currentView === 'rewrite' ? Rw.transcript() : Talk.transcript();
    if (t) copyText(t); else toast('Belum ada yang bisa disalin');
  };
  $('#btn-clear').onclick = () => {
    if (!confirm('Hapus riwayat di tab ini?')) return;
    if (currentView === 'translate') Tr.clear(); else if (currentView === 'rewrite') Rw.clear(); else Talk.clear();
  };

  // talk
  $('#orb').onclick = () => Talk.onOrb();
  $('#talk-stop').onclick = () => Talk.end();
  $('#talk-keyboard').onclick = () => { const f = $('#talk-form'); f.classList.toggle('hidden'); if (!f.classList.contains('hidden')) $('#talk-input').focus(); };
  $('#talk-form').onsubmit = (e) => { e.preventDefault(); const i = $('#talk-input'); const v = i.value; i.value = ''; Talk.send(v); };
  $$('.suggest button').forEach((b) => (b.onclick = () => Talk.send(b.dataset.q)));
  $('#talk-lang-chip').onclick = openLangSheet;
  $('#lang-sheet').onclick = (e) => {
    const c = e.target.closest('button[data-c]');
    if (c) { S.talkLang = c.dataset.c; saveSettings(); talkLangLabel(); }
    if (c || e.target.id === 'lang-sheet') $('#lang-sheet').classList.add('hidden');
  };

  // translate
  Tr.fill();
  $('#tr-lang-a').onchange = (e) => { S.trA = e.target.value; saveSettings(); Tr.labels(); };
  $('#tr-lang-b').onchange = (e) => { S.trB = e.target.value; saveSettings(); Tr.labels(); };
  $('#tr-swap').onclick = () => { [S.trA, S.trB] = [S.trB, S.trA]; saveSettings(); Tr.fill(); };
  $('#tr-mic-a').onclick = () => Tr.mic('a');
  $('#tr-mic-b').onclick = () => Tr.mic('b');
  $('#tr-form').onsubmit = (e) => { e.preventDefault(); const i = $('#tr-input'); const v = i.value; i.value = ''; Tr.typed(v); };

  // tulis ulang
  Rw.bind();

  bindSettings();
  renderTtsBtn();
  talkLangLabel();
}

/* ============================== Start ============================== */
(async function init() {
  bindUI();
  Talk.renderHistory();
  Talk.setState('idle');
  await TTS.init();
  if (!isNative && 'serviceWorker' in navigator && location.protocol.startsWith('http')) {
    navigator.serviceWorker.register('sw.js').catch(() => {});
  }
  if (!store('welcomed')) { store('welcomed', 1); setTimeout(() => toast('Selamat datang di Herrlhyvoice! Ketuk bola dan mulai ngobrol.', 3500), 800); }
})();
