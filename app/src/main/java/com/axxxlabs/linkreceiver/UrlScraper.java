package com.axxxlabs.linkreceiver;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.jsoup.Connection;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

import java.io.IOException;
import java.net.URI;
import java.util.Locale;

public class UrlScraper {
    private static final String UA = "Mozilla/5.0 (Android 16; Mobile) AxLinkReceiver/2.0";

    public static boolean isSafeUrl(String rawUrl) {
        try {
            URI uri = URI.create(rawUrl);
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.US);
            if (!scheme.equals("http") && !scheme.equals("https")) return false;
            String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.US);
            if (host.isEmpty() || host.equals("localhost") || host.equals("127.0.0.1")
                    || host.equals("::1") || host.equals("0.0.0.0")) return false;
            if (host.endsWith(".local") || host.startsWith("10.") || host.startsWith("192.168.")) return false;
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static JSONObject scrape(String targetUrl) throws IOException, JSONException {
        if (!isSafeUrl(targetUrl)) {
            throw new IllegalArgumentException("Blocked local or non-HTTP target URL");
        }

        Connection.Response resp = Jsoup.connect(targetUrl)
                .userAgent(UA)
                .timeout(15000)
                .followRedirects(true)
                .ignoreContentType(false)
                .execute();

        String finalUrl = resp.url().toString();
        Document doc = resp.parse();

        JSONObject openGraph = new JSONObject();
        JSONObject twitter = new JSONObject();
        JSONObject metaTags = new JSONObject();

        for (Element tag : doc.select("meta")) {
            String content = tag.attr("content").trim();
            if (content.isEmpty()) continue;

            String prop = tag.hasAttr("property") ? tag.attr("property") : tag.attr("itemprop");
            String name = tag.attr("name");
            String httpEquiv = tag.attr("http-equiv");

            if (!prop.isEmpty()) {
                String pLower = prop.trim().toLowerCase(Locale.US);
                if (pLower.startsWith("og:")) {
                    addKv(openGraph, pLower, content);
                } else {
                    addKv(metaTags, pLower, content);
                }
            }
            if (!name.isEmpty()) {
                String nLower = name.trim().toLowerCase(Locale.US);
                if (nLower.startsWith("twitter:")) {
                    addKv(twitter, nLower, content);
                }
                addKv(metaTags, nLower, content);
            }
            if (!httpEquiv.isEmpty()) {
                addKv(metaTags, "http-equiv:" + httpEquiv.trim().toLowerCase(Locale.US), content);
            }
        }

        JSONObject links = new JSONObject();
        for (Element link : doc.select("link[rel][href]")) {
            String absHref = link.absUrl("href");
            if (absHref.isEmpty()) continue;
            for (String rel : link.attr("rel").trim().toLowerCase(Locale.US).split("\\s+")) {
                if (rel.isEmpty()) continue;
                JSONArray arr = links.optJSONArray(rel);
                if (arr == null) {
                    arr = new JSONArray();
                    links.put(rel, arr);
                }
                if (!contains(arr, absHref)) arr.put(absHref);
            }
        }

        JSONArray jsonLd = new JSONArray();
        for (Element script : doc.select("script[type*=ld+json]")) {
            String raw = script.data().trim();
            if (raw.isEmpty()) continue;
            try {
                if (raw.startsWith("[")) jsonLd.put(new JSONArray(raw));
                else jsonLd.put(new JSONObject(raw));
            } catch (JSONException e) {
                JSONObject fallback = new JSONObject();
                fallback.put("_raw", raw);
                jsonLd.put(fallback);
            }
        }

        JSONObject record = new JSONObject();
        record.put("requested_url", targetUrl);
        record.put("final_url", finalUrl);
        record.put("status_code", resp.statusCode());
        String title = doc.title().trim();
        record.put("title", title.isEmpty() ? JSONObject.NULL : title);
        record.put("open_graph", openGraph);
        record.put("twitter", twitter);
        record.put("meta", metaTags);
        record.put("links", links);
        record.put("json_ld", jsonLd);
        return record;
    }

    private static void addKv(JSONObject bucket, String key, String value) throws JSONException {
        if (!bucket.has(key)) {
            bucket.put(key, value);
            return;
        }
        Object existing = bucket.get(key);
        if (existing instanceof JSONArray) {
            JSONArray arr = (JSONArray) existing;
            if (!contains(arr, value)) arr.put(value);
        } else if (!value.equals(String.valueOf(existing))) {
            JSONArray arr = new JSONArray();
            arr.put(existing);
            arr.put(value);
            bucket.put(key, arr);
        }
    }

    private static boolean contains(JSONArray arr, String value) {
        for (int i = 0; i < arr.length(); i++) {
            if (value.equals(arr.optString(i))) return true;
        }
        return false;
    }
}
