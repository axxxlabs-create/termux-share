package com.axxxlabs.linkreceiver;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.text.SimpleDateFormat;
import java.net.URI;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

public class BookmarkDb extends SQLiteOpenHelper {
    private static final String DB_NAME = "ax_bookmarks.db";
    private static final int DB_VERSION = 1;
    public static final String TABLE = "scraped_urls";

    private static BookmarkDb instance;

    public static synchronized BookmarkDb get(Context context) {
        if (instance == null) {
            instance = new BookmarkDb(context.getApplicationContext());
        }
        return instance;
    }

    private BookmarkDb(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL(
            "CREATE TABLE " + TABLE + " (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
            "requested_url TEXT NOT NULL, " +
            "final_url TEXT NOT NULL, " +
            "status_code INTEGER NOT NULL, " +
            "title TEXT, " +
            "open_graph TEXT, " +
            "twitter TEXT, " +
            "meta_tags TEXT, " +
            "links TEXT, " +
            "json_ld TEXT, " +
            "scraped_at TEXT NOT NULL" +
            ")"
        );
        db.execSQL("CREATE INDEX idx_final_url ON " + TABLE + "(final_url)");
        db.execSQL("CREATE INDEX idx_scraped_at ON " + TABLE + "(scraped_at DESC)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Handle future migrations here
    }

    private static String nowIso() {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
        sdf.setTimeZone(TimeZone.getTimeZone("UTC"));
        return sdf.format(new Date());
    }

    public long insert(JSONObject rec) throws JSONException {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("requested_url", rec.getString("requested_url"));
        cv.put("final_url", rec.optString("final_url", rec.getString("requested_url")));
        cv.put("status_code", rec.optInt("status_code", 200));
        cv.put("title", rec.isNull("title") ? null : rec.optString("title", null));
        cv.put("open_graph", rec.optJSONObject("open_graph") != null ? rec.getJSONObject("open_graph").toString() : "{}");
        cv.put("twitter", rec.optJSONObject("twitter") != null ? rec.getJSONObject("twitter").toString() : "{}");
        cv.put("meta_tags", rec.optJSONObject("meta") != null ? rec.getJSONObject("meta").toString() : "{}");
        cv.put("links", rec.optJSONObject("links") != null ? rec.getJSONObject("links").toString() : "{}");
        cv.put("json_ld", rec.optJSONArray("json_ld") != null ? rec.getJSONArray("json_ld").toString() : "[]");
        cv.put("scraped_at", nowIso());
        return db.insertOrThrow(TABLE, null, cv);
    }

    /** Import is all-or-nothing and intentionally preserves duplicate entries. */
    public int importBookmarks(String json) throws JSONException {
        JSONTokener tokener = new JSONTokener(json);
        Object root = tokener.nextValue();
        if (tokener.nextClean() != 0) throw new JSONException("Unexpected content after bookmark data");
        JSONArray records;
        if (root instanceof JSONArray) {
            records = (JSONArray) root;
        } else if (root instanceof JSONObject) {
            JSONObject object = (JSONObject) root;
            if (object.has("format") && !"axai-bookmarks-v1".equals(object.optString("format"))) {
                throw new JSONException("Unsupported bookmark file format");
            }
            records = object.optJSONArray("items");
            if (records == null) throw new JSONException("Missing items array");
        } else {
            throw new JSONException("Expected a bookmark array or backup object");
        }
        if (records.length() > 50000) throw new JSONException("Too many entries (maximum 50000)");

        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            for (int i = 0; i < records.length(); i++) {
                try {
                    JSONObject item = records.getJSONObject(i);
                    requireString(item, "requested_url", true);
                    requireString(item, "final_url", true);
                    requireString(item, "title", false);
                    requireString(item, "scraped_at", false);
                    requireType(item, "open_graph", JSONObject.class);
                    requireType(item, "twitter", JSONObject.class);
                    requireType(item, "meta", JSONObject.class);
                    requireType(item, "links", JSONObject.class);
                    requireType(item, "json_ld", JSONArray.class);
                    if (item.has("status_code") && !(item.opt("status_code") instanceof Number)) {
                        throw new JSONException("status_code must be a number");
                    }
                    long id = insert(item);
                    if (item.has("scraped_at") && !item.isNull("scraped_at")) {
                        ContentValues value = new ContentValues();
                        value.put("scraped_at", item.getString("scraped_at"));
                        db.update(TABLE, value, "id = ?", new String[]{String.valueOf(id)});
                    }
                } catch (JSONException e) {
                    throw new JSONException("Item " + (i + 1) + ": " + e.getMessage());
                }
            }
            db.setTransactionSuccessful();
            return records.length();
        } finally {
            db.endTransaction();
        }
    }

    private static void requireString(JSONObject item, String key, boolean required) throws JSONException {
        if (!item.has(key) || item.isNull(key)) {
            if (required) throw new JSONException(key + " is required");
            return;
        }
        Object value = item.opt(key);
        if (!(value instanceof String) || (required && ((String) value).trim().isEmpty())) {
            throw new JSONException(key + " must be " + (required ? "a non-empty string" : "a string"));
        }
    }

    private static void requireType(JSONObject item, String key, Class<?> type) throws JSONException {
        if (item.has(key) && !item.isNull(key) && !type.isInstance(item.opt(key))) {
            throw new JSONException(key + " has the wrong type");
        }
    }

    public boolean update(long id, JSONObject patch) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        if (patch.has("requested_url")) cv.put("requested_url", patch.optString("requested_url"));
        if (patch.has("final_url")) cv.put("final_url", patch.optString("final_url"));
        if (patch.has("status_code")) cv.put("status_code", patch.optInt("status_code", 200));
        if (patch.has("title")) cv.put("title", patch.isNull("title") ? null : patch.optString("title", null));
        if (patch.has("open_graph")) cv.put("open_graph", patch.opt("open_graph") != null ? patch.opt("open_graph").toString() : "{}");
        if (patch.has("twitter")) cv.put("twitter", patch.opt("twitter") != null ? patch.opt("twitter").toString() : "{}");
        if (patch.has("meta")) cv.put("meta_tags", patch.opt("meta") != null ? patch.opt("meta").toString() : "{}");
        if (patch.has("links")) cv.put("links", patch.opt("links") != null ? patch.opt("links").toString() : "{}");
        if (patch.has("json_ld")) cv.put("json_ld", patch.opt("json_ld") != null ? patch.opt("json_ld").toString() : "[]");
        if (cv.size() == 0) return false;
        return db.update(TABLE, cv, "id = ?", new String[]{String.valueOf(id)}) > 0;
    }

    public boolean delete(long id) {
        SQLiteDatabase db = getWritableDatabase();
        return db.delete(TABLE, "id = ?", new String[]{String.valueOf(id)}) > 0;
    }

    public JSONObject list(String query, int limit, int offset) throws JSONException {
        SQLiteDatabase db = getReadableDatabase();
        String q = query == null ? "" : query.trim();
        String where = "";
        String[] args = null;
        if (!q.isEmpty()) {
            String like = "%" + q + "%";
            where = "WHERE title LIKE ? OR requested_url LIKE ? OR final_url LIKE ? " +
                    "OR open_graph LIKE ? OR twitter LIKE ? OR meta_tags LIKE ?";
            args = new String[]{like, like, like, like, like, like};
        }

        int total = 0;
        try (Cursor c = db.rawQuery("SELECT COUNT(*) FROM " + TABLE + " " + where, args)) {
            if (c.moveToFirst()) total = c.getInt(0);
        }

        JSONArray items = new JSONArray();
        String sql = "SELECT id, requested_url, final_url, status_code, title, open_graph, twitter, meta_tags, scraped_at " +
                "FROM " + TABLE + " " + where + " ORDER BY scraped_at DESC, id DESC LIMIT " + limit + " OFFSET " + offset;

        try (Cursor c = db.rawQuery(sql, args)) {
            while (c.moveToNext()) {
                JSONObject og = parseObj(c.getString(5));
                JSONObject tw = parseObj(c.getString(6));
                JSONObject meta = parseObj(c.getString(7));
                String finalUrl = c.getString(2);
                String title = c.isNull(4) ? null : c.getString(4);
                if (title == null || title.isEmpty()) {
                    title = og.optString("og:title", finalUrl);
                }
                String desc = firstNonEmpty(
                    firstString(og, "og:description"),
                    firstString(meta, "description"),
                    firstString(tw, "twitter:description")
                );
                String image = resolveImageUrl(finalUrl, firstNonEmpty(
                    firstString(og, "og:image"),
                    firstString(tw, "twitter:image")
                ));
                JSONObject item = new JSONObject();
                item.put("id", c.getLong(0));
                item.put("requested_url", c.getString(1));
                item.put("final_url", finalUrl);
                item.put("status_code", c.getInt(3));
                item.put("title", title);
                item.put("description", desc);
                item.put("image", image);
                item.put("site_name", firstString(og, "og:site_name"));
                item.put("scraped_at", c.getString(8));
                items.put(item);
            }
        }

        JSONObject res = new JSONObject();
        res.put("total", total);
        res.put("limit", limit);
        res.put("offset", offset);
        res.put("items", items);
        return res;
    }

    public JSONObject getById(long id) throws JSONException {
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor c = db.rawQuery(
                "SELECT id, requested_url, final_url, status_code, title, open_graph, twitter, meta_tags, links, json_ld, scraped_at " +
                "FROM " + TABLE + " WHERE id = ?",
                new String[]{String.valueOf(id)})) {
            if (!c.moveToFirst()) return null;
            JSONObject obj = new JSONObject();
            obj.put("id", c.getLong(0));
            obj.put("requested_url", c.getString(1));
            obj.put("final_url", c.getString(2));
            obj.put("status_code", c.getInt(3));
            obj.put("title", c.isNull(4) ? JSONObject.NULL : c.getString(4));
            obj.put("open_graph", parseObj(c.getString(5)));
            obj.put("twitter", parseObj(c.getString(6)));
            obj.put("meta", parseObj(c.getString(7)));
            obj.put("links", parseObj(c.getString(8)));
            obj.put("json_ld", parseArr(c.getString(9)));
            obj.put("scraped_at", c.getString(10));
            return obj;
        }
    }

    private static JSONObject parseObj(String s) {
        if (s == null || s.isEmpty()) return new JSONObject();
        try { return new JSONObject(s); } catch (JSONException e) { return new JSONObject(); }
    }

    private static JSONArray parseArr(String s) {
        if (s == null || s.isEmpty()) return new JSONArray();
        try { return new JSONArray(s); } catch (JSONException e) { return new JSONArray(); }
    }

    private static String firstString(JSONObject obj, String key) {
        if (!obj.has(key)) return "";
        Object val = obj.opt(key);
        if (val instanceof JSONArray) {
            return ((JSONArray) val).optString(0, "");
        }
        return val != null ? String.valueOf(val) : "";
    }

    private static String firstNonEmpty(String... vals) {
        for (String v : vals) {
            if (v != null && !v.isEmpty()) return v;
        }
        return "";
    }

    private static String resolveImageUrl(String base, String image) {
        if (image == null || image.trim().isEmpty()) return "";
        try {
            URI resolved = URI.create(base).resolve(image.trim());
            String scheme = resolved.getScheme();
            if (("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))
                    && resolved.getHost() != null && !resolved.getHost().isEmpty()) {
                return resolved.toString();
            }
        } catch (IllegalArgumentException ignored) {
            // An invalid image URL should not prevent the other saved items from loading.
        }
        return "";
    }
}
