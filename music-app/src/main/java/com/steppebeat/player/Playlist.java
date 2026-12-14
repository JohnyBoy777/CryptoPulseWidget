package com.steppebeat.player;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Подборка треков со своим названием, описанием и обложкой. */
final class Playlist {
    /** Служебный идентификатор «Избранного»: это не настоящий плейлист, а выборка по сердечку. */
    static final String FAVORITES_ID = "favorites";

    final String id;
    String name = "";
    String description = "";
    String coverFile;
    long createdAt;
    final List<String> trackIds = new ArrayList<>();

    Playlist(String id) {
        this.id = id;
    }

    static Playlist create(String name) {
        Playlist p = new Playlist(UUID.randomUUID().toString());
        p.name = name;
        p.createdAt = System.currentTimeMillis();
        return p;
    }

    JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("id", id);
            o.put("name", name);
            o.put("desc", description);
            if (coverFile != null) {
                o.put("cover", coverFile);
            }
            o.put("created", createdAt);
            JSONArray arr = new JSONArray();
            for (String t : trackIds) {
                arr.put(t);
            }
            o.put("tracks", arr);
        } catch (JSONException e) {
            // Для обычных значений не бывает.
        }
        return o;
    }

    static Playlist fromJson(JSONObject o) {
        String id = o.optString("id", "");
        if (id.isEmpty()) {
            id = UUID.randomUUID().toString();
        }
        Playlist p = new Playlist(id);
        p.name = o.optString("name", "");
        p.description = o.optString("desc", "");
        p.coverFile = o.has("cover") ? o.optString("cover", null) : null;
        p.createdAt = o.optLong("created", 0L);
        JSONArray arr = o.optJSONArray("tracks");
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                String t = arr.optString(i, "");
                if (!t.isEmpty()) {
                    p.trackIds.add(t);
                }
            }
        }
        return p;
    }
}
