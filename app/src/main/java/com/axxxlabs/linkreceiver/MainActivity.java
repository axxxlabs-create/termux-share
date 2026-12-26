package com.axxxlabs.linkreceiver;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebResourceRequest;

import org.json.JSONObject;

public class MainActivity extends Activity {
    private WebView webView;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        webView = new WebView(this);
        webView.setBackgroundColor(0xFF0F1115);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);

        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setAllowFileAccessFromFileURLs(false);
        settings.setAllowUniversalAccessFromFileURLs(false);
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return !"file:///android_asset/index.html".equals(request.getUrl().toString());
            }
        });
        webView.addJavascriptInterface(new AxBridge(), "AxBridge");
        webView.loadUrl("file:///android_asset/index.html");
        setContentView(webView);
    }

    private class AxBridge {
        private BookmarkDb db() {
            return BookmarkDb.get(getApplicationContext());
        }

        @JavascriptInterface
        public String listUrls(String q, int limit, int offset) {
            try {
                return db().list(q, limit, offset).toString();
            } catch (Exception e) {
                return errorJson(e);
            }
        }

        @JavascriptInterface
        public String getUrl(long id) {
            try {
                JSONObject obj = db().getById(id);
                return obj != null ? obj.toString() : "{}";
            } catch (Exception e) {
                return errorJson(e);
            }
        }

        @JavascriptInterface
        public String scrapeAndSave(String url) {
            try {
                JSONObject rec = UrlScraper.scrape(url);
                long id = db().insert(rec);
                rec.put("id", id);
                return rec.toString();
            } catch (Exception e) {
                return errorJson(e);
            }
        }

        @JavascriptInterface
        public String createManual(String jsonPayload) {
            try {
                JSONObject rec = new JSONObject(jsonPayload);
                long id = db().insert(rec);
                rec.put("id", id);
                return rec.toString();
            } catch (Exception e) {
                return errorJson(e);
            }
        }

        @JavascriptInterface
        public String updateUrl(long id, String jsonPatch) {
            try {
                JSONObject patch = new JSONObject(jsonPatch);
                db().update(id, patch);
                JSONObject updated = db().getById(id);
                return updated != null ? updated.toString() : "{}";
            } catch (Exception e) {
                return errorJson(e);
            }
        }

        @JavascriptInterface
        public String rescrapeUrl(long id) {
            try {
                JSONObject existing = db().getById(id);
                if (existing == null) throw new IllegalArgumentException("Record not found");
                JSONObject scraped = UrlScraper.scrape(existing.getString("requested_url"));
                db().update(id, scraped);
                JSONObject updated = db().getById(id);
                return updated != null ? updated.toString() : "{}";
            } catch (Exception e) {
                return errorJson(e);
            }
        }

        @JavascriptInterface
        public String deleteUrl(long id) {
            try {
                boolean ok = db().delete(id);
                return new JSONObject().put("deleted", ok).put("id", id).toString();
            } catch (Exception e) {
                return errorJson(e);
            }
        }

        private String errorJson(Exception e) {
            try {
                return new JSONObject().put("error", e.getMessage() != null ? e.getMessage() : "Error").toString();
            } catch (Exception ignored) {
                return new JSONObject(java.util.Collections.singletonMap("error", "Unknown error")).toString();
            }
        }
    }
}
