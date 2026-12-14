package com.steppebeat.player;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Locale;
import java.util.UUID;

/** Один аудиофайл в библиотеке и всё, что пользователь о нём написал. */
final class Track {
    final String id;
    String uri = "";
    String fileName = "";
    long size;
    String title = "";
    String artist = "";
    String album = "";
    long durationMs;
    String description = "";
    /** Обложка, выбранная пользователем (имя файла в папке covers) или null. */
    String coverFile;
    /** Обложка, вытащенная из тегов самого файла (имя файла в папке covers) или null. */
    String artFile;
    long addedAt;
    boolean favorite;
    int playCount;
    /** Служебный флаг, в файл не пишется: при последней проверке файл не открылся. */
    boolean missing;

    Track(String id) {
        this.id = id;
    }

    static Track create() {
        return new Track(UUID.randomUUID().toString());
    }

    String displayTitle() {
        if (title != null && !title.trim().isEmpty()) {
            return title.trim();
        }
        if (fileName != null && !fileName.isEmpty()) {
            return fileName;
        }
        return "Без названия";
    }

    String displayArtist() {
        if (artist != null && !artist.trim().isEmpty()) {
            return artist.trim();
        }
        return "Неизвестный исполнитель";
    }

    boolean hasArtist() {
        return artist != null && !artist.trim().isEmpty();
    }

    /** Имя файла обложки: своя, а если её нет, то из тегов. */
    String coverName() {
        if (coverFile != null) {
            return coverFile;
        }
        return artFile;
    }

    /** Строка для поиска: всё, что можно найти, в нижнем регистре. */
    String searchText() {
        return (displayTitle() + " " + artist + " " + album + " " + fileName + " " + description)
                .toLowerCase(Locale.getDefault());
    }

    JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("id", id);
            o.put("uri", uri);
            o.put("file", fileName);
            o.put("size", size);
            o.put("title", title);
            o.put("artist", artist);
            o.put("album", album);
            o.put("dur", durationMs);
            o.put("desc", description);
            if (coverFile != null) {
                o.put("cover", coverFile);
            }
            if (artFile != null) {
                o.put("art", artFile);
            }
            o.put("added", addedAt);
            o.put("fav", favorite);
            o.put("plays", playCount);
        } catch (JSONException e) {
            // Для обычных значений не бывает.
        }
        return o;
    }

    static Track fromJson(JSONObject o) {
        String id = o.optString("id", "");
        if (id.isEmpty()) {
            id = UUID.randomUUID().toString();
        }
        Track t = new Track(id);
        t.uri = o.optString("uri", "");
        t.fileName = o.optString("file", "");
        t.size = o.optLong("size", 0L);
        t.title = o.optString("title", "");
        t.artist = o.optString("artist", "");
        t.album = o.optString("album", "");
        t.durationMs = o.optLong("dur", 0L);
        t.description = o.optString("desc", "");
        t.coverFile = o.has("cover") ? o.optString("cover", null) : null;
        t.artFile = o.has("art") ? o.optString("art", null) : null;
        t.addedAt = o.optLong("added", 0L);
        t.favorite = o.optBoolean("fav", false);
        t.playCount = o.optInt("plays", 0);
        return t;
    }
}
