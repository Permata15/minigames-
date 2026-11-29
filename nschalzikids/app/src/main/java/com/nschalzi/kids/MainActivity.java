package com.nschalzi.kids;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.UiModeManager;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.KeyEvent;
import android.widget.FrameLayout;
import android.widget.MediaController;
import android.widget.TextView;
import android.widget.VideoView;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.graphics.Color;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.text.Html;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Enscha-Elzi Vidkids.
 * Semua halaman adalah aset lokal (cepat & ringan, cocok untuk remote TV).
 * Video hanya dari channel pilihan (daftar RSS resmi YouTube) dan diputar
 * lewat pemutar sematan youtube-nocookie dengan iklan diblokir.
 */
public class MainActivity extends Activity {

    static final String APP = "https://appassets.androidplatform.net/";
    private static final String PREFS = "vidkids";
    private static final String KEY_CH = "channels_v3";
    private static final String UA_DESKTOP =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36";

    /** Channel bawaan: kategori, emoji, nama, handle, channelId, bahasa. */
    private static final String[][] PRESET = {
            {"Islami", "🧕", "Nussa & Rara", "nussaofficialseries", "", "id"},
            {"Islami", "👦", "Riko The Series", "rikotheseries", "", "id"},
            {"Islami", "🌙", "Omar & Hana Indonesia", "laguanakanakislamiomarhana", "", "id"},
            {"Islami", "⭐", "Omar & Hana", "omarhanalagukanakkanakislam", "", "ms"},
            {"Islami", "📖", "KABI - Kisah Teladan Nabi", "", "UCG1ziXB8Sk-soy8wcx1kAGA", "id"},
            {"Indonesia", "👧", "Diva The Series", "divatheseries", "UCG9eNeLwgczW2cI1X51y1fw", "id"},
            {"Indonesia", "🎵", "Little Angel Indonesia", "littleangelindonesia", "UCdrHrQf0o0TO8YDntXJ4VIQ", "id"},
            {"Indonesia", "✏️", "YuBimba", "yubimba", "", "id"},
            {"Malaysia", "👬", "Upin & Ipin", "upinipinofficialfans", "UCKsKYuXdUhHEEFORmO15DcA", "ms"},
            {"Malaysia", "🐦", "Didi & Friends", "didiandfriendsmalaysia", "UCr9QW8w8CvVAe3MSWZCAn-Q", "ms"},
            {"Malaysia", "🕵️", "Ejen Ali", "ejenali", "UC42ZduLx6o3Nqg04kMuMCEw", "ms"},
            {"Malaysia", "⚡", "BoBoiBoy (Monsta)", "monsta", "UCfqDvjXc2jbAzaeqlIggkkg", "ms"},
            {"English", "🔢", "Numberblocks", "numberblocks", "UCPlwvN0w4qFSP1FllALB92w", "en"},
            {"English", "🔤", "Alphablocks", "officialalphablocks", "UC_qs3c0ehDvZkbiEbOj6Drg", "en"},
            {"English", "🎶", "Super Simple Songs", "supersimplesongs", "", "en"},
            {"English", "🧸", "Sesame Street", "sesamestreet", "", "en"},
            {"English", "🔬", "SciShow Kids", "scishowkids", "", "en"},
            {"English", "🦒", "PBS KIDS", "pbskids", "", "en"},
            {"Deutsch", "🐭", "Die Maus", "diemaus", "", "de"},
            {"Bahasa Arab", "🕌", "Learn with Zakaria", "", "UCtlcIZVBdFPSAtCoNZsTusg", "en"},
            {"Kartun Seru", "🐶", "Bluey", "blueyofficialchannel", "UCVzLLZkDuFGAE2BGdBuBNBg", "en"},
            {"Kartun Seru", "👮", "Sheriff Labrador", "sherifflabrador", "UCXIvAXVdbUDzIFhVwB9RR-g", "en"},
            {"Kartun Seru", "🚌", "BabyBus Indonesia (Polisi Labrador)", "", "UC5v3gjCQLFeg8eBXO7ShdpQ", "id"},
            {"Prakarya", "✂️", "Kreasi Rupa Rupi", "", "UCxt9VUrBMIlKnOtHnp8cqLg", "id"},
            {"Prakarya", "🖍️", "MelliArt Indonesia", "", "UC-YDtjPIU4Fd7LSnETbCtlw", "id"},
            {"Prakarya", "🎨", "Art for Kids Hub", "artforkidshub", "UC5XMF3Inoi8R9nSI8ChOsdQ", "en"},
            {"Deutsch", "🐶", "Bluey Deutsch", "", "UCcOc3TjyW-utzRMOB7CXDEA", "de"},
            {"日本語", "🐯", "しまじろうチャンネル", "", "UCQOkMREmJU1KbbbnHWhkzxg", "ja"},
            {"日本語", "🐯", "Shimajiro (English)", "", "UC5flffL48dcmWolzXrPJA_A", "en"},
    };

    /** Domain/URL iklan & pelacak yang diblokir (berlaku juga di dalam pemutar). */
    private static final String[] BLOCKED = {
            "doubleclick.net", "googleadservices.com", "googlesyndication.com",
            "google-analytics.com", "googletagmanager.com", "googletagservices.com",
            "adservice.google.", "imasdk.googleapis.com", "pagead2.", "ads.youtube.com",
            "/pagead/", "/api/stats/ads", "/api/stats/atr", "/ptracking", "/get_midroll_",
            "/youtubei/v1/log_event", "/csi_204", "/api/stats/qoe", "/pcs/activeview",
            "/ad_status", "adformat=", "&ctier=l", "/generate_204"
    };

    private WebView web;
    private FrameLayout playerBox;
    private VideoView video;
    private TextView osd;
    private final android.os.Handler ui = new android.os.Handler(android.os.Looper.getMainLooper());
    private static final int PICK_VIDEO = 41;
    private SharedPreferences prefs;
    private final ExecutorService pool = Executors.newFixedThreadPool(3);
    private TextToSpeech tts;
    private boolean ttsReady = false;
    private String embedShield = "";
    private String watchJs = "";
    /** Video yang boleh dibuka di halaman YouTube (mode cadangan), diisi oleh pemutar. */
    private final java.util.Set<String> allowedWatch = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private volatile boolean parentMode = false;
    private boolean isTv = false;

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        embedShield = readAsset("embed-shield.js");
        watchJs = readAsset("watch.js");
        UiModeManager ui = (UiModeManager) getSystemService(Context.UI_MODE_SERVICE);
        isTv = ui != null && ui.getCurrentModeType() == Configuration.UI_MODE_TYPE_TELEVISION;

        web = new WebView(this);
        web.setBackgroundColor(Color.parseColor("#FFF1DA"));
        web.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        web.setFocusable(true);
        web.setFocusableInTouchMode(true);

        FrameLayout root = new FrameLayout(this);
        root.addView(web, new FrameLayout.LayoutParams(-1, -1));
        playerBox = new FrameLayout(this);
        playerBox.setBackgroundColor(Color.BLACK);
        playerBox.setVisibility(View.GONE);
        video = new VideoView(this);
        playerBox.addView(video, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        osd = new TextView(this);
        osd.setTextColor(Color.WHITE);
        osd.setTextSize(20);
        osd.setShadowLayer(6, 0, 2, Color.BLACK);
        osd.setPadding(dp(24), dp(18), dp(24), dp(18));
        playerBox.addView(osd, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));
        root.addView(playerBox, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        MediaController mc = new MediaController(this);
        mc.setAnchorView(video);
        video.setMediaController(mc);
        video.setOnCompletionListener(mp -> closeVideo());
        video.setOnErrorListener((mp, what, extra) -> {
            Toast.makeText(this, "Video tidak bisa diputar 😢", Toast.LENGTH_LONG).show();
            closeVideo();
            return true;
        });

        WebSettings ws = web.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setMediaPlaybackRequiresUserGesture(false);
        ws.setSupportMultipleWindows(false);
        ws.setJavaScriptCanOpenWindowsAutomatically(false);
        ws.setAllowFileAccess(false);
        ws.setAllowContentAccess(false);
        ws.setGeolocationEnabled(false);
        ws.setCacheMode(WebSettings.LOAD_DEFAULT);
        ws.setTextZoom(100);

        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, false);

        web.addJavascriptInterface(new Bridge(), "NSK");
        web.setWebViewClient(new Client());
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onConsoleMessage(android.webkit.ConsoleMessage m) {
                if (m.message() != null && m.message().startsWith("NSK_EVT")) android.util.Log.i("NSK", m.message());
                return true;
            }
        });
        web.loadUrl(APP + startPage(getIntent()));
        web.requestFocus();

        tts = new TextToSpeech(this, status -> ttsReady = status == TextToSpeech.SUCCESS);
    }

    /** Halaman awal; "open" dipakai uji otomatis (hanya halaman aplikasi sendiri). */
    private static String startPage(Intent i) {
        String o = i == null ? null : i.getStringExtra("open");
        if (o == null || !o.matches("[a-z]+\\.html(\\?[\\w=&%.-]*)?")) return "index.html";
        return o;
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (intent != null && intent.getStringExtra("open") != null) web.loadUrl(APP + startPage(intent));
    }

    // ------------------------------------------------------------------ data

    /** Naikkan angka ini setiap kali channel bawaan ditambah. */
    private static final int PRESET_VER = 3;

    private static JSONObject presetObj(String[] p) throws Exception {
        return new JSONObject().put("c", p[0]).put("e", p[1]).put("n", p[2])
                .put("h", p[3]).put("i", p[4]).put("l", p[5]).put("a", "");
    }

    private JSONArray channels() {
        String s = prefs.getString(KEY_CH, null);
        try {
            if (s == null) {
                JSONArray a = new JSONArray();
                for (String[] p : PRESET) a.put(presetObj(p));
                saveChannels(a);
                prefs.edit().putInt("preset_ver", PRESET_VER).apply();
                return a;
            }
            JSONArray a = new JSONArray(s);
            if (prefs.getInt("preset_ver", 1) < PRESET_VER) {
                // Tambahkan channel bawaan baru ke daftar yang sudah ada.
                for (String[] p : PRESET) {
                    boolean has = false;
                    for (int k = 0; k < a.length() && !has; k++) {
                        JSONObject o = a.optJSONObject(k);
                        has = (!p[3].isEmpty() && p[3].equals(o.optString("h")))
                                || (!p[4].isEmpty() && p[4].equals(o.optString("i")));
                    }
                    if (!has) a.put(presetObj(p));
                }
                saveChannels(a);
                prefs.edit().putInt("preset_ver", PRESET_VER).apply();
            }
            return a;
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    private synchronized void saveChannels(JSONArray a) {
        prefs.edit().putString(KEY_CH, a.toString()).apply();
    }

    private static String httpGet(String url, int timeoutMs) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(timeoutMs);
        c.setReadTimeout(timeoutMs);
        c.setRequestProperty("User-Agent", UA_DESKTOP);
        c.setRequestProperty("Accept-Language", "en-US,en;q=0.8");
        c.setRequestProperty("Cookie", "CONSENT=YES+1; SOCS=CAI");
        try (InputStream in = c.getInputStream()) {
            return new String(readAll(in), StandardCharsets.UTF_8);
        } finally {
            c.disconnect();
        }
    }

    private static byte[] readAll(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        return out.toByteArray();
    }

    private static String find(String text, String regex) {
        Matcher m = Pattern.compile(regex).matcher(text);
        return m.find() ? m.group(1) : "";
    }

    private static String unescape(String s) {
        return Html.fromHtml(s, Html.FROM_HTML_MODE_LEGACY).toString();
    }

    /** Cari ID, nama asli & foto channel dari halaman channel YouTube. */
    private void resolve(JSONObject ch) {
        try {
            String id = ch.optString("i");
            String h = ch.optString("h");
            String url = !id.isEmpty() ? "https://www.youtube.com/channel/" + id
                    : "https://www.youtube.com/@" + Uri.encode(h);
            String html = httpGet(url, 12000);
            String found = find(html, "<link rel=\"canonical\" href=\"https://www\\.youtube\\.com/channel/(UC[\\w-]{22})\"");
            if (found.isEmpty()) found = find(html, "\"externalId\":\"(UC[\\w-]{22})\"");
            if (found.isEmpty()) found = find(html, "\"channelId\":\"(UC[\\w-]{22})\"");
            if (found.isEmpty()) { ch.put("x", 1); return; }
            ch.put("i", found);
            ch.remove("x");
            String title = find(html, "<meta property=\"og:title\" content=\"([^\"]*)\"");
            String img = find(html, "<meta property=\"og:image\" content=\"([^\"]*)\"");
            if (!title.isEmpty()) ch.put("rn", unescape(title));
            if (!img.isEmpty()) ch.put("a", unescape(img));
        } catch (java.io.FileNotFoundException e) {
            try { ch.put("x", 1); } catch (Exception ignored) { }
        } catch (Exception ignored) {
            // tidak ada internet: coba lagi nanti
        }
    }

    /** Daftar video terbaru channel dari RSS resmi YouTube (tanpa Shorts). */
    private String feed(String id, boolean force) {
        String key = "feed4_" + id;
        String cached = prefs.getString(key, null);
        try {
            if (cached != null && !force) {
                JSONObject c = new JSONObject(cached);
                if (System.currentTimeMillis() - c.optLong("t") < 3 * 3600_000L) return withoutLocked(cached);
            }
            // 1) Video panjang saja (playlist otomatis UULF...), 2) cadangan: semua unggahan termasuk Shorts.
            JSONArray list = parseFeed(tryGet("https://www.youtube.com/feeds/videos.xml?playlist_id=UULF" + id.substring(2)), true);
            if (list.length() == 0) {
                String xml = httpGet("https://www.youtube.com/feeds/videos.xml?channel_id=" + id, 12000);
                list = parseFeed(xml, true);
                if (list.length() == 0) list = parseFeed(xml, false);
            }
            list = onlyPlayable(list, id);
            setChannelLocked(id, list.length() == 0);
            String out = new JSONObject().put("t", System.currentTimeMillis()).put("v", list).toString();
            prefs.edit().putString(key, out).apply();
            return out;
        } catch (Exception e) {
            if (cached != null) return withoutLocked(cached); // offline: pakai daftar tersimpan
            return "{\"err\":1,\"v\":[]}";
        }
    }

    /** Cek izin putar di aplikasi lain (oEmbed): 200 = boleh, 401/403/404 = terkunci. Hasil disimpan. */
    private boolean embeddable(String vid) {
        String k = "e_" + vid;
        String c = prefs.getString(k, null);
        if (c != null) return c.equals("1");
        try {
            HttpURLConnection con = (HttpURLConnection) new URL(
                    "https://www.youtube.com/oembed?format=json&url=https://www.youtube.com/watch?v=" + vid).openConnection();
            con.setConnectTimeout(8000);
            con.setReadTimeout(8000);
            con.setRequestProperty("User-Agent", UA_DESKTOP);
            int code = con.getResponseCode();
            con.disconnect();
            if (code == 200) { prefs.edit().putString(k, "1").apply(); return true; }
            if (code == 401 || code == 403 || code == 404) { prefs.edit().putString(k, "0").apply(); return false; }
        } catch (Exception ignored) { }
        return true; // tidak pasti (mis. jaringan): biarkan, pemutar akan melewati bila gagal
    }

    /** Status putar sebuah video dari jaringan perangkat ini (mendeteksi blokir wilayah & larangan sisipan). */
    private static String playStatus(String vid, String client, String version) {
        try {
            HttpURLConnection c = (HttpURLConnection) new URL("https://www.youtube.com/youtubei/v1/player?prettyPrint=false").openConnection();
            c.setConnectTimeout(8000);
            c.setReadTimeout(8000);
            c.setDoOutput(true);
            c.setRequestMethod("POST");
            c.setRequestProperty("Content-Type", "application/json");
            c.setRequestProperty("User-Agent", UA_DESKTOP);
            String body = "{\"videoId\":\"" + vid + "\",\"context\":{\"client\":{\"clientName\":\"" + client
                    + "\",\"clientVersion\":\"" + version + "\",\"hl\":\"id\"},\"thirdParty\":{\"embedUrl\":\"" + APP + "\"}}}";
            try (OutputStream o = c.getOutputStream()) { o.write(body.getBytes(StandardCharsets.UTF_8)); }
            String res;
            try (InputStream in = c.getInputStream()) { res = new String(readAll(in), StandardCharsets.UTF_8); }
            return find(res, "\"playabilityStatus\":\\{\"status\":\"([A-Z_]+)\"");
        } catch (Exception e) {
            return "";
        }
    }

    /**
     * Bisa diputar di sini? Sisipan (embed) atau halaman YouTube HP harus "OK".
     * Hanya UNPLAYABLE/ERROR (mis. diblokir di wilayah ini) yang disembunyikan; hasil tak pasti tetap ditampilkan.
     */
    private boolean playableHere(String vid) {
        String k = "p_" + vid;
        String c = prefs.getString(k, null);
        if (c != null) return c.equals("1");
        String emb = playStatus(vid, "WEB_EMBEDDED_PLAYER", "1.20250101.00.00");
        if (emb.equals("OK")) { prefs.edit().putString(k, "1").apply(); return true; }
        String web = playStatus(vid, "MWEB", "2.20250101.00.00");
        if (web.equals("OK")) { prefs.edit().putString(k, "1").apply(); return true; }
        boolean blocked = (emb.equals("UNPLAYABLE") || emb.equals("ERROR")) && (web.equals("UNPLAYABLE") || web.equals("ERROR"));
        if (blocked) { prefs.edit().putString(k, "0").apply(); return false; }
        return embeddable(vid); // tidak pasti: pakai pemeriksaan lama
    }

    private JSONArray onlyPlayable(JSONArray list, String channelId) {
        java.util.concurrent.ExecutorService ex = Executors.newFixedThreadPool(6);
        try {
            java.util.List<java.util.concurrent.Future<Boolean>> fs = new java.util.ArrayList<>();
            for (int k = 0; k < list.length(); k++) {
                final String vid = list.optJSONObject(k).optString("v");
                fs.add(ex.submit(() -> !isLocked(vid) && playableHere(vid)));
            }
            JSONArray out = new JSONArray();
            for (int k = 0; k < list.length(); k++) {
                boolean ok;
                try { ok = fs.get(k).get(); } catch (Exception e) { ok = true; }
                if (ok) out.put(list.optJSONObject(k).put("c", channelId));
            }
            return out;
        } catch (Exception e) {
            return list;
        } finally {
            ex.shutdown();
        }
    }

    private boolean isLocked(String vid) {
        return prefs.getStringSet("locked", java.util.Collections.emptySet()).contains(vid);
    }

    private String withoutLocked(String json) {
        try {
            JSONObject o = new JSONObject(json);
            JSONArray in = o.optJSONArray("v"), out = new JSONArray();
            if (in == null) return json;
            for (int k = 0; k < in.length(); k++) {
                if (!isLocked(in.optJSONObject(k).optString("v"))) out.put(in.optJSONObject(k));
            }
            return o.put("v", out).toString();
        } catch (Exception e) {
            return json;
        }
    }

    private void setChannelLocked(String id, boolean locked) {
        JSONArray a = channels();
        boolean changed = false;
        for (int k = 0; k < a.length(); k++) {
            JSONObject o = a.optJSONObject(k);
            if (id.equals(o.optString("i")) && (o.optInt("lk") == 1) != locked) {
                try { if (locked) o.put("lk", 1); else o.remove("lk"); changed = true; } catch (Exception ignored) { }
            }
        }
        if (changed) saveChannels(a);
    }

    private static String tryGet(String url) {
        try { return httpGet(url, 12000); } catch (Exception e) { return ""; }
    }

    private static JSONArray parseFeed(String xml, boolean skipShorts) {
        JSONArray list = new JSONArray();
        for (String entry : xml.split("<entry>")) {
            String vid = find(entry, "<yt:videoId>([^<]+)</yt:videoId>");
            if (vid.isEmpty()) continue;
            String link = find(entry, "<link rel=\"alternate\" href=\"([^\"]+)\"");
            if (skipShorts && link.contains("/shorts/")) continue;
            try {
                list.put(new JSONObject().put("v", vid).put("t", unescape(find(entry, "<title>([^<]*)</title>"))));
            } catch (Exception ignored) { }
        }
        return list;
    }

    private boolean online() {
        ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return false;
        NetworkCapabilities nc = cm.getNetworkCapabilities(cm.getActiveNetwork());
        return nc != null && nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

    private void callback(int cb, String json) {
        web.post(() -> web.evaluateJavascript(
                "window.__nskcb&&__nskcb(" + cb + "," + JSONObject.quote(json) + ")", null));
    }

    // ------------------------------------------------------------------ JS bridge

    private class Bridge {
        @JavascriptInterface public String channels() { return MainActivity.this.channels().toString(); }
        @JavascriptInterface public boolean isTv() { return isTv; }
        @JavascriptInterface public boolean online() { return MainActivity.this.online(); }
        @JavascriptInterface public boolean isParent() { return parentMode; }
        @JavascriptInterface public void setParent(boolean on) { parentMode = on; }
        @JavascriptInterface public String get(String k, String def) { return prefs.getString("s_" + k, def); }
        @JavascriptInterface public void set(String k, String v) { prefs.edit().putString("s_" + k, v).apply(); }

        /** Lengkapi ID/foto channel yang belum diketahui, lalu panggil cb. */
        @JavascriptInterface
        public void resolveAll(int cb) {
            pool.execute(() -> {
                JSONArray a = MainActivity.this.channels();
                boolean changed = false;
                for (int k = 0; k < a.length(); k++) {
                    JSONObject o = a.optJSONObject(k);
                    if (o.optString("i").isEmpty() || o.optString("a").isEmpty()) {
                        if (o.optInt("x") == 1 && o.optString("i").isEmpty()) continue;
                        resolve(o);
                        changed = true;
                    }
                }
                if (changed) saveChannels(a);
                callback(cb, a.toString());
            });
        }

        @JavascriptInterface
        public void feed(String id, boolean force, int cb) {
            pool.execute(() -> callback(cb, MainActivity.this.feed(id, force)));
        }

        @JavascriptInterface
        public void speak(String text, String lang) {
            if (!ttsReady) return;
            runOnUiThread(() -> {
                tts.setLanguage(Locale.forLanguageTag(lang));
                tts.setSpeechRate(0.9f);
                tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "nsk");
            });
        }

        @JavascriptInterface
        public void playerMode(boolean on) {
            runOnUiThread(() -> {
                setFullscreenBars(on);
                if (!isTv) setRequestedOrientation(on ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        : ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
            });
        }

        @JavascriptInterface
        public void toast(String msg) {
            runOnUiThread(() -> Toast.makeText(MainActivity.this, msg, Toast.LENGTH_SHORT).show());
        }

        /** Mode orang tua: tambah channel dari @handle, link, atau ID channel. */
        @JavascriptInterface
        public void addChannel(String input, String cat, String lang, int cb) {
            if (!parentMode) return;
            pool.execute(() -> {
                try {
                    String s = input.trim();
                    String id = find(s, "(UC[\\w-]{22})");
                    String h = id.isEmpty() ? find(s, "@([\\w.\\-]+)") : "";
                    if (id.isEmpty() && h.isEmpty()) h = s.replaceAll("[^\\w.\\-]", "");
                    if (id.isEmpty() && h.isEmpty()) throw new Exception();
                    JSONObject o = new JSONObject().put("c", cat).put("e", "⭐").put("n", h.isEmpty() ? id : h)
                            .put("h", h.toLowerCase(Locale.ROOT)).put("i", id).put("l", lang).put("a", "");
                    resolve(o);
                    if (o.optString("i").isEmpty()) throw new Exception();
                    if (o.has("rn")) o.put("n", o.optString("rn"));
                    JSONArray a = MainActivity.this.channels();
                    for (int k = 0; k < a.length(); k++) {
                        if (o.optString("i").equals(a.optJSONObject(k).optString("i"))) {
                            callback(cb, "{\"ok\":0,\"msg\":\"Channel sudah ada\"}");
                            return;
                        }
                    }
                    a.put(o);
                    saveChannels(a);
                    callback(cb, "{\"ok\":1,\"msg\":" + JSONObject.quote(o.optString("n")) + "}");
                } catch (Exception e) {
                    callback(cb, "{\"ok\":0,\"msg\":\"Channel tidak ditemukan / tidak ada internet\"}");
                }
            });
        }

        // ---------------- video offline ----------------
        @JavascriptInterface
        public String offlineList() {
            JSONArray a = new JSONArray();
            File[] fs = videoDir().listFiles();
            if (fs != null) {
                java.util.Arrays.sort(fs, (x, y) -> x.getName().compareToIgnoreCase(y.getName()));
                for (File f : fs) {
                    if (f.isFile() && !f.getName().endsWith(".part")) {
                        try { a.put(new JSONObject().put("f", f.getName()).put("s", f.length())); } catch (Exception ignored) { }
                    }
                }
            }
            return a.toString();
        }

        @JavascriptInterface
        public void playOffline(String name) {
            File f = new File(videoDir(), new File(name).getName());
            if (f.exists()) runOnUiThread(() -> openVideo(f));
        }

        @JavascriptInterface
        public void deleteOffline(String name) {
            if (!parentMode) return;
            File f = new File(videoDir(), new File(name).getName());
            if (f.exists()) f.delete();
        }

        @JavascriptInterface
        public String freeSpace() {
            return String.valueOf(videoDir().getUsableSpace());
        }

        @JavascriptInterface
        public void importVideo() {
            if (!parentMode) return;
            runOnUiThread(() -> {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("video/*");
                i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                try {
                    startActivityForResult(i, PICK_VIDEO);
                } catch (ActivityNotFoundException e) {
                    try {
                        Intent g = new Intent(Intent.ACTION_GET_CONTENT);
                        g.addCategory(Intent.CATEGORY_OPENABLE);
                        g.setType("video/*");
                        startActivityForResult(g, PICK_VIDEO);
                    } catch (ActivityNotFoundException e2) {
                        Toast.makeText(MainActivity.this, "Perangkat ini tidak punya pemilih file. Gunakan Unduh dari link.", Toast.LENGTH_LONG).show();
                    }
                }
            });
        }

        /** Unduh file video dari link langsung (.mp4 dll). Link YouTube ditolak. */
        @JavascriptInterface
        public void downloadUrl(String url, String name, int cb) {
            if (!parentMode) return;
            pool.execute(() -> callback(cb, download(url, name)));
        }

        /** Unduh video dari daftar pilihan (catalog.json, video berlisensi bebas). */
        @JavascriptInterface
        public void downloadCatalog(int index, int cb) {
            pool.execute(() -> {
                try {
                    JSONObject it = new JSONArray(readAsset("catalog.json")).getJSONObject(index);
                    callback(cb, download(it.getString("url"), it.getString("file")));
                } catch (Exception e) {
                    callback(cb, "{\"ok\":0,\"msg\":\"Video tidak ditemukan\"}");
                }
            });
        }

        /** Video gagal diputar (terkunci/dibatasi): sembunyikan untuk seterusnya. */
        @JavascriptInterface
        public void markLocked(String vid) {
            java.util.Set<String> s = new java.util.HashSet<>(prefs.getStringSet("locked", java.util.Collections.emptySet()));
            s.add(vid);
            prefs.edit().putStringSet("locked", s).putString("e_" + vid, "0").apply();
            try {
                JSONArray h = new JSONArray(prefs.getString("history", "[]")), out = new JSONArray();
                for (int k = 0; k < h.length(); k++) if (!vid.equals(h.optJSONObject(k).optString("v"))) out.put(h.optJSONObject(k));
                prefs.edit().putString("history", out.toString()).apply();
            } catch (Exception ignored) { }
        }

        @JavascriptInterface
        public void addHistory(String v, String t, String c) {
            try {
                JSONArray h = new JSONArray(prefs.getString("history", "[]")), out = new JSONArray();
                out.put(new JSONObject().put("v", v).put("t", t).put("c", c));
                for (int k = 0; k < h.length() && out.length() < 20; k++) {
                    if (!v.equals(h.optJSONObject(k).optString("v"))) out.put(h.optJSONObject(k));
                }
                prefs.edit().putString("history", out.toString()).apply();
            } catch (Exception ignored) { }
        }

        @JavascriptInterface
        public String history() {
            return withoutLocked("{\"v\":" + prefs.getString("history", "[]") + "}");
        }

        /** Cari judul video di daftar channel yang diizinkan (yang sudah pernah dimuat). */
        @JavascriptInterface
        public String search(String q) {
            JSONArray res = new JSONArray();
            String[] words = q.toLowerCase(Locale.ROOT).trim().split("\\s+");
            JSONArray chs = MainActivity.this.channels();
            for (int k = 0; k < chs.length() && res.length() < 60; k++) {
                JSONObject ch = chs.optJSONObject(k);
                if (ch.optString("i").isEmpty() || ch.optInt("lk") == 1) continue;
                String cached = prefs.getString("feed4_" + ch.optString("i"), null);
                if (cached == null) continue;
                try {
                    JSONArray v = new JSONObject(withoutLocked(cached)).optJSONArray("v");
                    String cname = ch.optString("n").toLowerCase(Locale.ROOT);
                    for (int j = 0; v != null && j < v.length(); j++) {
                        JSONObject it = v.optJSONObject(j);
                        String hay = it.optString("t").toLowerCase(Locale.ROOT) + " " + cname;
                        boolean all = true;
                        for (String w : words) if (!w.isEmpty() && !hay.contains(w)) { all = false; break; }
                        if (all) res.put(new JSONObject().put("v", it.optString("v")).put("t", it.optString("t")).put("n", ch.optString("n")));
                    }
                } catch (Exception ignored) { }
            }
            return res.toString();
        }

        /** Muat daftar video semua channel di latar belakang (agar pencarian lengkap). */
        @JavascriptInterface
        public void preloadFeeds(int cb) {
            pool.execute(() -> {
                JSONArray chs = MainActivity.this.channels();
                for (int k = 0; k < chs.length(); k++) {
                    String i = chs.optJSONObject(k).optString("i");
                    if (!i.isEmpty()) MainActivity.this.feed(i, false);
                }
                callback(cb, "{}");
            });
        }

        @JavascriptInterface
        public void allowWatch(String vid) {
            if (vid != null && vid.matches("[\\w-]{11}")) allowedWatch.add(vid);
        }

        @JavascriptInterface
        public void removeChannel(int index) {
            if (!parentMode) return;
            JSONArray a = MainActivity.this.channels();
            if (index >= 0 && index < a.length()) {
                a.remove(index);
                saveChannels(a);
            }
        }

        @JavascriptInterface
        public void resetChannels() {
            if (!parentMode) return;
            prefs.edit().remove(KEY_CH).apply();
        }
    }

    // ------------------------------------------------------------------ offline videos

    private File videoDir() {
        File d = getExternalFilesDir("videos");
        if (d == null) d = new File(getFilesDir(), "videos");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    private static String safeName(String n) {
        n = n == null ? "" : n.replaceAll("[\\\\/:*?\"<>|\\n\\r]", "_").trim();
        if (n.isEmpty()) n = "video-" + System.currentTimeMillis();
        if (!n.matches("(?i).*\\.(mp4|m4v|webm|mkv|3gp|mov)$")) n += ".mp4";
        return n.length() > 90 ? n.substring(n.length() - 90) : n;
    }

    private void progress(String text) {
        web.post(() -> web.evaluateJavascript("window.__nskProgress&&__nskProgress(" + JSONObject.quote(text) + ")", null));
    }

    private String download(String url, String name) {
        try {
            Uri u = Uri.parse(url.trim());
            String host = u.getHost() == null ? "" : u.getHost().toLowerCase(Locale.ROOT);
            if (host.contains("youtube.com") || host.equals("youtu.be") || host.contains("googlevideo.com")) {
                return "{\"ok\":0,\"msg\":\"Video YouTube tidak bisa diunduh. Gunakan link file video (.mp4) yang boleh diunduh.\"}";
            }
            if (!"https".equals(u.getScheme()) && !"http".equals(u.getScheme())) throw new Exception("link");
            HttpURLConnection c = (HttpURLConnection) new URL(u.toString()).openConnection();
            c.setInstanceFollowRedirects(true);
            c.setConnectTimeout(15000);
            c.setReadTimeout(30000);
            c.setRequestProperty("User-Agent", UA_DESKTOP);
            String type = c.getContentType() == null ? "" : c.getContentType();
            if (c.getResponseCode() != 200 || !(type.startsWith("video/") || type.startsWith("application/octet-stream"))) {
                return "{\"ok\":0,\"msg\":\"Link ini bukan file video yang bisa diunduh.\"}";
            }
            long total = c.getContentLengthLong();
            if (total > 0 && total > videoDir().getUsableSpace() - 50_000_000L) {
                return "{\"ok\":0,\"msg\":\"Memori tidak cukup.\"}";
            }
            String fn = safeName(name == null || name.trim().isEmpty() ? u.getLastPathSegment() : name);
            File part = new File(videoDir(), fn + ".part");
            long done = 0, last = 0;
            try (InputStream in = c.getInputStream(); OutputStream out = new FileOutputStream(part)) {
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                    done += n;
                    if (done - last > 2_000_000) {
                        last = done;
                        progress("⏳ " + (done >> 20) + " MB" + (total > 0 ? " / " + (total >> 20) + " MB" : ""));
                    }
                }
            }
            File dest = new File(videoDir(), fn);
            if (!part.renameTo(dest)) throw new Exception("rename");
            return "{\"ok\":1,\"msg\":" + JSONObject.quote(fn) + "}";
        } catch (Exception e) {
            return "{\"ok\":0,\"msg\":\"Gagal mengunduh. Periksa link & internet.\"}";
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != PICK_VIDEO || res != RESULT_OK || data == null) return;
        java.util.List<Uri> uris = new java.util.ArrayList<>();
        if (data.getClipData() != null) {
            for (int k = 0; k < data.getClipData().getItemCount(); k++) uris.add(data.getClipData().getItemAt(k).getUri());
        } else if (data.getData() != null) {
            uris.add(data.getData());
        }
        pool.execute(() -> {
            int ok = 0;
            for (Uri uri : uris) {
                String name = "video.mp4";
                try (Cursor cur = getContentResolver().query(uri, null, null, null, null)) {
                    if (cur != null && cur.moveToFirst()) {
                        int col = cur.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                        if (col >= 0) name = cur.getString(col);
                    }
                } catch (Exception ignored) { }
                File dest = new File(videoDir(), safeName(name));
                progress("⏳ Menyalin " + dest.getName() + "...");
                try (InputStream in = getContentResolver().openInputStream(uri); OutputStream out = new FileOutputStream(dest)) {
                    byte[] buf = new byte[65536];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                    ok++;
                } catch (Exception e) {
                    dest.delete();
                }
            }
            progress("✅ " + ok + " video ditambahkan");
            web.post(() -> web.evaluateJavascript("window.__nskOffline&&__nskOffline()", null));
        });
    }

    private void openVideo(File f) {
        playerBox.setVisibility(View.VISIBLE);
        web.setVisibility(View.INVISIBLE);
        setFullscreenBars(true);
        if (!isTv) setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        video.setVideoURI(Uri.fromFile(f));
        video.requestFocus();
        video.start();
        showOsd(f.getName().replaceAll("\\.[^.]+$", ""));
    }

    private void closeVideo() {
        if (playerBox.getVisibility() != View.VISIBLE) return;
        video.stopPlayback();
        playerBox.setVisibility(View.GONE);
        web.setVisibility(View.VISIBLE);
        setFullscreenBars(false);
        if (!isTv) setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
        web.requestFocus();
    }

    private void showOsd(String text) {
        osd.setText(text);
        osd.setVisibility(View.VISIBLE);
        ui.removeCallbacksAndMessages("osd");
        ui.postAtTime(() -> osd.setVisibility(View.GONE), "osd", android.os.SystemClock.uptimeMillis() + 3000);
    }

    private static String fmt(int ms) {
        int s = ms / 1000;
        return (s / 60) + ":" + String.format(Locale.ROOT, "%02d", s % 60);
    }

    /** Tombol remote saat memutar video offline. */
    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        if (playerBox != null && playerBox.getVisibility() == View.VISIBLE && e.getAction() == KeyEvent.ACTION_DOWN) {
            switch (e.getKeyCode()) {
                case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_SPACE:
                case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE: case KeyEvent.KEYCODE_MEDIA_PLAY: case KeyEvent.KEYCODE_MEDIA_PAUSE:
                    if (video.isPlaying()) video.pause(); else video.start();
                    showOsd((video.isPlaying() ? "▶ " : "⏸ ") + fmt(video.getCurrentPosition()) + " / " + fmt(video.getDuration()));
                    return true;
                case KeyEvent.KEYCODE_DPAD_LEFT: case KeyEvent.KEYCODE_MEDIA_REWIND:
                    video.seekTo(Math.max(0, video.getCurrentPosition() - 10000));
                    showOsd("⏪ " + fmt(video.getCurrentPosition()) + " / " + fmt(video.getDuration()));
                    return true;
                case KeyEvent.KEYCODE_DPAD_RIGHT: case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD:
                    video.seekTo(Math.min(video.getDuration(), video.getCurrentPosition() + 10000));
                    showOsd("⏩ " + fmt(video.getCurrentPosition()) + " / " + fmt(video.getDuration()));
                    return true;
                case KeyEvent.KEYCODE_DPAD_UP: case KeyEvent.KEYCODE_DPAD_DOWN:
                    showOsd(fmt(video.getCurrentPosition()) + " / " + fmt(video.getDuration()));
                    return true;
                case KeyEvent.KEYCODE_BACK:
                    closeVideo();
                    return true;
                default:
            }
        }
        return super.dispatchKeyEvent(e);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    // ------------------------------------------------------------------ web client

    private class Client extends WebViewClient {
        @Override
        public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest req) {
            Uri u = req.getUrl();
            String url = u.toString();
            String host = u.getHost() == null ? "" : u.getHost();

            // 1. Halaman aplikasi dari aset lokal.
            if (url.startsWith(APP)) return asset(u.getPath());

            // 2. Blokir iklan & pelacak.
            String low = url.toLowerCase(Locale.ROOT);
            for (String b : BLOCKED) {
                if (low.contains(b)) return empty();
            }

            // 3. Halaman pemutar sematan: sisipkan penghapus iklan di awal halaman.
            if (host.equals("www.youtube-nocookie.com") && u.getPath() != null && u.getPath().startsWith("/embed/")
                    && "GET".equals(req.getMethod())) {
                WebResourceResponse r = injectEmbed(url, req.getRequestHeaders());
                if (r != null) return r;
            }
            return null;
        }

        @Override
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req) {
            if (!req.isForMainFrame()) return false;
            String u = req.getUrl().toString();
            if (u.startsWith(APP)) return false;
            if (isAllowedWatch(req.getUrl())) return false;
            Toast.makeText(MainActivity.this, "Link ini diblokir 🔒", Toast.LENGTH_SHORT).show();
            return true;
        }

        @Override
        public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
            if (url == null) return;
            if (url.startsWith("https://m.youtube.com/")) {
                setFullscreenBars(true);
                if (!isTv) setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
                view.evaluateJavascript(watchJs, null);
            } else if (url.startsWith(APP) && !url.contains("player.html")) {
                setFullscreenBars(false);
                if (!isTv) setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
            }
        }

        @Override
        public void onPageFinished(WebView view, String url) {
            if (url != null && url.startsWith("https://m.youtube.com/")) view.evaluateJavascript(watchJs, null);
        }

        @Override
        public void doUpdateVisitedHistory(WebView view, String url, boolean isReload) {
            if (url == null || !url.startsWith("https://m.youtube.com/")) return;
            // YouTube bisa pindah video sendiri (autoplay): hanya video yang diizinkan yang boleh tampil.
            if (!isAllowedWatch(Uri.parse(url))) {
                view.post(() -> { if (view.canGoBack()) view.goBack(); else view.loadUrl(APP + "index.html"); });
                return;
            }
            view.evaluateJavascript(watchJs, null);
        }
    }

    private boolean isAllowedWatch(Uri u) {
        String host = u.getHost() == null ? "" : u.getHost();
        return host.equals("m.youtube.com") && "/watch".equals(u.getPath())
                && allowedWatch.contains(u.getQueryParameter("v") == null ? "" : u.getQueryParameter("v"));
    }

    private WebResourceResponse empty() {
        return new WebResourceResponse("text/plain", "utf-8", new ByteArrayInputStream(new byte[0]));
    }

    private WebResourceResponse asset(String path) {
        if (path == null || path.equals("/") || path.isEmpty()) path = "/index.html";
        String name = path.substring(1);
        String mime = name.endsWith(".html") ? "text/html" : name.endsWith(".js") ? "application/javascript"
                : name.endsWith(".css") ? "text/css" : name.endsWith(".svg") ? "image/svg+xml"
                : name.endsWith(".png") ? "image/png" : "application/octet-stream";
        try {
            return new WebResourceResponse(mime, "utf-8", getAssets().open(name));
        } catch (Exception e) {
            return new WebResourceResponse("text/plain", "utf-8", 404, "Not Found",
                    new HashMap<>(), new ByteArrayInputStream(new byte[0]));
        }
    }

    private WebResourceResponse injectEmbed(String url, Map<String, String> reqHeaders) {
        try {
            HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(10000);
            c.setReadTimeout(10000);
            for (Map.Entry<String, String> e : reqHeaders.entrySet()) {
                String k = e.getKey();
                if (k.equalsIgnoreCase("Accept-Encoding") || k.equalsIgnoreCase("Referer")) continue;
                c.setRequestProperty(k, e.getValue());
            }
            c.setRequestProperty("Referer", APP);
            if (c.getResponseCode() != 200) return null;
            String html;
            try (InputStream in = c.getInputStream()) {
                html = new String(readAll(in), StandardCharsets.UTF_8);
            }
            String script = "<script>" + embedShield + "</script>";
            int head = html.indexOf("<head>");
            html = head >= 0 ? html.substring(0, head + 6) + script + html.substring(head + 6) : script + html;
            Map<String, String> headers = new HashMap<>();
            headers.put("Cache-Control", "no-cache");
            return new WebResourceResponse("text/html", "utf-8", 200, "OK", headers,
                    new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            return null;
        }
    }

    private String readAsset(String name) {
        try (InputStream in = getAssets().open(name)) {
            return new String(readAll(in), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }

    // ------------------------------------------------------------------ system UI

    @SuppressWarnings("deprecation")
    private void setFullscreenBars(boolean on) {
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController c = getWindow().getInsetsController();
            if (c == null) return;
            if (on) {
                c.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            } else {
                c.show(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
            }
        } else {
            getWindow().getDecorView().setSystemUiVisibility(on
                    ? View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                      | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    : View.SYSTEM_UI_FLAG_VISIBLE);
        }
    }

    @SuppressWarnings("deprecation")
    @Override
    public void onBackPressed() {
        // Biarkan halaman menutup panel/dialog dulu (mis. kontrol pemutar).
        web.evaluateJavascript("window.__nskBack?__nskBack():false", v -> {
            if ("true".equals(v)) return;
            if (web.canGoBack()) web.goBack();
            else MainActivity.super.onBackPressed();
        });
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (parentMode) {
            parentMode = false; // mode orang tua terkunci lagi saat aplikasi ditinggalkan
            web.evaluateJavascript("window.__nskLocked&&__nskLocked()", null);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        web.onPause();
        if (tts != null) tts.stop();
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.onResume();
    }

    @Override
    protected void onDestroy() {
        if (tts != null) tts.shutdown();
        pool.shutdownNow();
        web.destroy();
        super.onDestroy();
    }
}
