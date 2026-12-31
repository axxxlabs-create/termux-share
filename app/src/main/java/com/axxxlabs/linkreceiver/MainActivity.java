package com.axxxlabs.linkreceiver;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.JsResult;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import org.json.JSONObject;

import java.util.Collections;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final String ASSET_INDEX = "file:///android_asset/index.html";

    private WebView webView;
    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor();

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
                Uri uri = request.getUrl();
                if (uri == null) {
                    return true;
                }
                String url = uri.toString();
                if (ASSET_INDEX.equals(url)) {
                    return false;
                }
                String scheme = uri.getScheme();
                if ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme)) {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, uri));
                    } catch (Exception ignored) {
                    }
                }
                return true;
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onJsConfirm(WebView view, String url, String message, JsResult result) {
                if (isFinishing() || isDestroyed()) {
                    result.cancel();
                    return true;
                }
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("Confirm")
                        .setMessage(message)
                        .setPositiveButton("Delete", (d, w) -> result.confirm())
                        .setNegativeButton("Cancel", (d, w) -> result.cancel())
                        .setOnCancelListener(d -> result.cancel())
                        .show();
                return true;
            }

            @Override
            public boolean onJsAlert(WebView view, String url, String message, JsResult result) {
                if (isFinishing() || isDestroyed()) {
                    result.cancel();
                    return true;
                }
                new AlertDialog.Builder(MainActivity.this)
                        .setMessage(message)
                        .setPositiveButton("OK", (d, w) -> result.confirm())
                        .setOnCancelListener(d -> result.cancel())
                        .show();
                return true;
            }
        });

        webView.addJavascriptInterface(new AxBridge(), "AxBridge");
        webView.loadUrl(ASSET_INDEX);
        setContentView(webView);
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        ioExecutor.shutdownNow();
        if (webView != null) {
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }

    private class AxBridge {
        private BookmarkDb db() {
            return BookmarkDb.get(getApplicationContext());
        }

        @JavascriptInterface
        public String openExternalUrl(String url) {
            try {
                if (url == null || url.trim().isEmpty()) {
                    throw new IllegalArgumentException("No URL to open");
                }
                Uri uri = Uri.parse(url.trim());
                String scheme = uri.getScheme();
                if ((!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme))
                        || uri.getHost() == null || uri.getHost().isEmpty()) {
                    throw new IllegalArgumentException("Only valid HTTP or HTTPS URLs can be opened");
                }
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    try {
                        Intent intent = new Intent(Intent.ACTION_VIEW, uri);
                        intent.addCategory(Intent.CATEGORY_BROWSABLE);
                        startActivity(intent);
                    } catch (Exception e) {
                        Toast.makeText(MainActivity.this, "Unable to open this URL", Toast.LENGTH_LONG).show();
                    }
                });
                return new JSONObject().put("opened", true).toString();
            } catch (Exception e) {
                return errorJson(e);
            }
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
                JSONObject rec = ioExecutor.submit(() -> UrlScraper.scrape(url)).get();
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
                if (!db().update(id, patch)) {
                    throw new IllegalArgumentException("Record not found or no changes supplied");
                }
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
                String targetUrl = existing.getString("requested_url");
                JSONObject scraped = ioExecutor.submit(() -> UrlScraper.scrape(targetUrl)).get();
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
                return new JSONObject(Collections.singletonMap("error", "Unknown error")).toString();
            }
        }
    }
}
