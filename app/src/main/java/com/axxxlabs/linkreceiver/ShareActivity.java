package com.axxxlabs.linkreceiver;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ShareActivity extends Activity {
    private static final Pattern URL_PATTERN =
            Pattern.compile("https?://[^\\s<>\"']+", Pattern.CASE_INSENSITIVE);

    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        handleShare();
    }

    @Override
    protected void onDestroy() {
        ioExecutor.shutdownNow();
        super.onDestroy();
    }

    private void handleShare() {
        CharSequence shared = getIntent().getCharSequenceExtra(Intent.EXTRA_TEXT);
        if (shared == null) {
            Toast.makeText(this, "Share a URL to AxAI URL Bookmarks", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        Matcher matcher = URL_PATTERN.matcher(shared);
        LinkedHashSet<String> urls = new LinkedHashSet<>();
        while (matcher.find()) {
            String cleaned = trimTrailingPunctuation(matcher.group());
            if (!cleaned.isEmpty()) urls.add(cleaned);
        }

        if (urls.isEmpty()) {
            Toast.makeText(this, "No HTTP URL found", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        final List<String> list = new ArrayList<>(urls);
        Toast.makeText(this, "Scraping " + list.size() + " URL(s)...", Toast.LENGTH_SHORT).show();

        ioExecutor.execute(() -> {
            int ok = 0;
            String lastErr = null;
            BookmarkDb db = BookmarkDb.get(getApplicationContext());
            for (String url : list) {
                try {
                    JSONObject record = UrlScraper.scrape(url);
                    db.insert(record);
                    ok++;
                } catch (Exception e) {
                    lastErr = e.getMessage();
                }
            }
            final int saved = ok;
            final String err = lastErr;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (saved == list.size()) {
                    Toast.makeText(this, "Saved " + saved + " bookmark(s)", Toast.LENGTH_SHORT).show();
                } else if (saved > 0) {
                    Toast.makeText(this, "Saved " + saved + "/" + list.size() + " (" + err + ")", Toast.LENGTH_LONG).show();
                } else {
                    Toast.makeText(this, "Scrape failed: " + err, Toast.LENGTH_LONG).show();
                }
                finish();
            });
        });
    }

    private static String trimTrailingPunctuation(String raw) {
        int end = raw.length();
        while (end > 0) {
            char c = raw.charAt(end - 1);
            if (c == ')' || c == ']' || c == '}' || c == ',' || c == '.' || c == ';' || c == '!') {
                end--;
            } else {
                break;
            }
        }
        return raw.substring(0, end);
    }
}
