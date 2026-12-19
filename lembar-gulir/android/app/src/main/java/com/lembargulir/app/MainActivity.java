package com.lembargulir.app;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.speech.tts.Voice;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import com.google.mlkit.common.model.DownloadConditions;
import com.google.mlkit.common.model.RemoteModelManager;
import com.google.mlkit.nl.languageid.LanguageIdentification;
import com.google.mlkit.nl.languageid.LanguageIdentifier;
import com.google.mlkit.nl.translate.TranslateLanguage;
import com.google.mlkit.nl.translate.TranslateRemoteModel;
import com.google.mlkit.nl.translate.Translation;
import com.google.mlkit.nl.translate.Translator;
import com.google.mlkit.nl.translate.TranslatorOptions;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Hosts the tikboklhy web app (assets/index.html) in a WebView and adds what a
 * WebView lacks: a file picker for uploads, the device's text-to-speech voices
 * (exposed to the page as a speechSynthesis replacement), on-device translation
 * and language identification (ML Kit, works offline once a language is
 * downloaded), offline copies of the file-reading libraries, shared text from
 * other apps, and an "Artinya?" entry in the system text-selection menu.
 */
public class MainActivity extends Activity {

    // Fixed https origin so localStorage and IndexedDB persist between launches.
    private static final String BASE_URL = "https://lembar-gulir.app/";
    private static final int FILE_REQUEST = 1001;

    private WebView web;
    private ValueCallback<Uri[]> fileCallback;
    private TextToSpeech tts;
    private volatile boolean ttsReady = false;
    private boolean pageLoaded = false;
    private String pendingMessage = null;
    private final Map<String, Translator> translators = new HashMap<>();
    private LanguageIdentifier languageId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        web = new WebView(this);
        setContentView(web);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setTextZoom(100);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(true);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);

        web.addJavascriptInterface(new TtsBridge(), "AndroidTTS");
        web.addJavascriptInterface(new MlBridge(), "AndroidML");

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri url = request.getUrl();
                if (BASE_URL.startsWith(url.getScheme() + "://" + url.getHost())) return false;
                // Links such as Google Translate and KBBI open in the browser.
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, url));
                } catch (ActivityNotFoundException ignored) {
                }
                return true;
            }

            // The PDF, Word, Excel and EPUB readers ship inside the app, so files open without internet.
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                Uri url = request.getUrl();
                String host = url.getHost();
                if ("cdnjs.cloudflare.com".equals(host) || "cdn.jsdelivr.net".equals(host)) {
                    String name = url.getLastPathSegment();
                    if (name != null && name.endsWith(".js")) {
                        try {
                            InputStream in = getAssets().open("lib/" + name);
                            WebResourceResponse r = new WebResourceResponse("application/javascript", "UTF-8", in);
                            Map<String, String> headers = new HashMap<>();
                            headers.put("Access-Control-Allow-Origin", "*");
                            headers.put("Cache-Control", "max-age=31536000");
                            r.setResponseHeaders(headers);
                            return r;
                        } catch (Exception ignored) {
                            // not bundled: load it from the internet as usual
                        }
                    }
                }
                return super.shouldInterceptRequest(view, request);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                pageLoaded = true;
                deliverPending();
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (fileCallback != null) fileCallback.onReceiveValue(null);
                fileCallback = callback;
                Intent pick = new Intent(Intent.ACTION_GET_CONTENT);
                pick.addCategory(Intent.CATEGORY_OPENABLE);
                pick.setType("*/*");
                try {
                    startActivityForResult(Intent.createChooser(pick, "Pilih buku"), FILE_REQUEST);
                } catch (ActivityNotFoundException e) {
                    fileCallback = null;
                    return false;
                }
                return true;
            }
        });

        tts = new TextToSpeech(this, status -> {
            ttsReady = status == TextToSpeech.SUCCESS;
            if (ttsReady) {
                tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                    @Override public void onStart(String id) { ttsEvent(id, "start", ""); }
                    @Override public void onDone(String id) { ttsEvent(id, "end", ""); }
                    @Override public void onError(String id) { ttsEvent(id, "error", "synthesis-failed"); }
                    @Override public void onError(String id, int code) { ttsEvent(id, "error", "synthesis-failed"); }
                    @Override public void onStop(String id, boolean interrupted) { ttsEvent(id, "error", "interrupted"); }
                });
            }
            web.post(() -> web.evaluateJavascript("window.__ttsReady && window.__ttsReady()", null));
        });

        web.loadDataWithBaseURL(BASE_URL, readAsset("index.html"), "text/html", "UTF-8", null);
        handleIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        handleIntent(intent);
    }

    private void handleIntent(Intent intent) {
        if (intent == null) return;
        try {
            JSONObject msg = new JSONObject();
            if (Intent.ACTION_SEND.equals(intent.getAction())) {
                CharSequence text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT);
                if (text == null) return;
                msg.put("type", "text");
                msg.put("text", text.toString());
                String subject = intent.getStringExtra(Intent.EXTRA_SUBJECT);
                msg.put("title", subject == null ? "" : subject);
            } else if (Intent.ACTION_PROCESS_TEXT.equals(intent.getAction())) {
                CharSequence text = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT);
                if (text == null) return;
                msg.put("type", "word");
                msg.put("text", text.toString());
            } else {
                return;
            }
            pendingMessage = msg.toString();
            deliverPending();
        } catch (Exception ignored) {
        }
    }

    private void deliverPending() {
        if (!pageLoaded || pendingMessage == null) return;
        String js = "window.__fromAndroid && window.__fromAndroid(" + JSONObject.quote(pendingMessage) + ")";
        pendingMessage = null;
        web.evaluateJavascript(js, null);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != FILE_REQUEST || fileCallback == null) return;
        Uri[] result = null;
        if (resultCode == RESULT_OK && data != null) {
            if (data.getData() != null) {
                result = new Uri[]{data.getData()};
            } else if (data.getClipData() != null && data.getClipData().getItemCount() > 0) {
                result = new Uri[]{data.getClipData().getItemAt(0).getUri()};
            }
        }
        fileCallback.onReceiveValue(result);
        fileCallback = null;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        // Let the page close a sheet or go back to the feed first.
        web.evaluateJavascript("window.__back ? window.__back() : false", value -> {
            if (!"true".equals(value)) MainActivity.super.onBackPressed();
        });
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (tts != null) tts.stop();
    }

    @Override
    protected void onDestroy() {
        if (tts != null) tts.shutdown();
        for (Translator t : translators.values()) t.close();
        if (languageId != null) languageId.close();
        if (web != null) web.destroy();
        super.onDestroy();
    }

    private void ttsEvent(String id, String type, String err) {
        String js = "window.__ttsEvent && window.__ttsEvent(" + JSONObject.quote(id) + "," + JSONObject.quote(type) + "," + JSONObject.quote(err) + ")";
        web.post(() -> web.evaluateJavascript(js, null));
    }

    private void mlEvent(String id, boolean ok, String result) {
        String js = "window.__mlEvent && window.__mlEvent(" + JSONObject.quote(id) + "," + ok + "," + JSONObject.quote(result == null ? "" : result) + ")";
        web.post(() -> web.evaluateJavascript(js, null));
    }

    private String readAsset(String name) {
        try (InputStream in = getAssets().open(name)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toString(StandardCharsets.UTF_8.name());
        } catch (Exception e) {
            return "<p>Aplikasi tidak bisa dimuat.</p>";
        }
    }

    /** Called from the page's speechSynthesis replacement. */
    private class TtsBridge {
        @JavascriptInterface
        public String voices() {
            JSONArray list = new JSONArray();
            if (!ttsReady) return list.toString();
            try {
                Set<Voice> all = tts.getVoices();
                if (all != null) {
                    Locale id = new Locale("id");
                    Map<String, Integer> perLocale = new HashMap<>();
                    for (Voice v : all) {
                        Locale loc = v.getLocale();
                        if (loc == null) continue;
                        Set<String> features = v.getFeatures();
                        if (features != null && features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)) continue;
                        String tag = loc.toLanguageTag();
                        int n = perLocale.containsKey(tag) ? perLocale.get(tag) + 1 : 1;
                        perLocale.put(tag, n);
                        JSONObject o = new JSONObject();
                        o.put("name", v.getName());
                        o.put("lang", tag);
                        o.put("label", loc.getDisplayName(id) + " · suara " + n + (v.isNetworkConnectionRequired() ? " · online" : " · offline"));
                        list.put(o);
                    }
                }
            } catch (Exception ignored) {
            }
            return list.toString();
        }

        @JavascriptInterface
        public void speak(String id, String text, String lang, float rate, float volume, float pitch, String voiceName) {
            if (!ttsReady) {
                ttsEvent(id, "error", "synthesis-unavailable");
                return;
            }
            boolean voiceSet = false;
            if (voiceName != null && !voiceName.isEmpty()) {
                try {
                    for (Voice v : tts.getVoices()) {
                        if (voiceName.equals(v.getName())) { tts.setVoice(v); voiceSet = true; break; }
                    }
                } catch (Exception ignored) {
                }
            }
            if (!voiceSet && lang != null && !lang.isEmpty()) {
                int r = tts.setLanguage(Locale.forLanguageTag(lang));
                if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                    ttsEvent(id, "error", "language-unavailable");
                    return;
                }
            }
            tts.setSpeechRate(rate > 0 ? rate : 1f);
            tts.setPitch(pitch > 0 ? pitch : 1f);
            Bundle params = new Bundle();
            params.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, Math.max(0f, Math.min(1f, volume)));
            String say = text == null || text.trim().isEmpty() ? " " : text;
            if (tts.speak(say, TextToSpeech.QUEUE_ADD, params, id) != TextToSpeech.SUCCESS) {
                ttsEvent(id, "error", "synthesis-failed");
            }
        }

        @JavascriptInterface
        public void stop() {
            if (tts != null) tts.stop();
        }
    }

    /** On-device translation and language identification (ML Kit). */
    private class MlBridge {
        @JavascriptInterface
        public String languages() {
            JSONArray list = new JSONArray();
            for (String l : TranslateLanguage.getAllLanguages()) list.put(l);
            return list.toString();
        }

        @JavascriptInterface
        public void translate(String id, String text, String src, String tgt) {
            String from = TranslateLanguage.fromLanguageTag(src == null ? "" : src);
            String to = TranslateLanguage.fromLanguageTag(tgt == null ? "" : tgt);
            if (from == null || to == null) { mlEvent(id, false, "unsupported"); return; }
            String key = from + ">" + to;
            Translator tr;
            synchronized (translators) {
                tr = translators.get(key);
                if (tr == null) {
                    tr = Translation.getClient(new TranslatorOptions.Builder().setSourceLanguage(from).setTargetLanguage(to).build());
                    translators.put(key, tr);
                }
            }
            final Translator t = tr;
            t.downloadModelIfNeeded(new DownloadConditions.Builder().build())
                .addOnSuccessListener(v -> t.translate(text)
                    .addOnSuccessListener(res -> mlEvent(id, true, res))
                    .addOnFailureListener(e -> mlEvent(id, false, "translate: " + e.getMessage())))
                .addOnFailureListener(e -> mlEvent(id, false, "download: " + e.getMessage()));
        }

        @JavascriptInterface
        public void identify(String id, String text) {
            if (languageId == null) languageId = LanguageIdentification.getClient();
            languageId.identifyLanguage(text == null ? "" : text)
                .addOnSuccessListener(code -> mlEvent(id, true, code))
                .addOnFailureListener(e -> mlEvent(id, false, e.getMessage()));
        }

        @JavascriptInterface
        public void models(String id) {
            RemoteModelManager.getInstance().getDownloadedModels(TranslateRemoteModel.class)
                .addOnSuccessListener(set -> {
                    JSONArray list = new JSONArray();
                    Set<String> seen = new HashSet<>();
                    for (TranslateRemoteModel m : set) if (seen.add(m.getLanguage())) list.put(m.getLanguage());
                    mlEvent(id, true, list.toString());
                })
                .addOnFailureListener(e -> mlEvent(id, false, e.getMessage()));
        }

        @JavascriptInterface
        public void download(String id, String lang) {
            String l = TranslateLanguage.fromLanguageTag(lang == null ? "" : lang);
            if (l == null) { mlEvent(id, false, "unsupported"); return; }
            RemoteModelManager.getInstance().download(new TranslateRemoteModel.Builder(l).build(), new DownloadConditions.Builder().build())
                .addOnSuccessListener(v -> mlEvent(id, true, l))
                .addOnFailureListener(e -> mlEvent(id, false, e.getMessage()));
        }

        @JavascriptInterface
        public void remove(String id, String lang) {
            String l = TranslateLanguage.fromLanguageTag(lang == null ? "" : lang);
            if (l == null || TranslateLanguage.ENGLISH.equals(l)) { mlEvent(id, false, "unsupported"); return; }
            RemoteModelManager.getInstance().deleteDownloadedModel(new TranslateRemoteModel.Builder(l).build())
                .addOnSuccessListener(v -> mlEvent(id, true, l))
                .addOnFailureListener(e -> mlEvent(id, false, e.getMessage()));
        }
    }
}
