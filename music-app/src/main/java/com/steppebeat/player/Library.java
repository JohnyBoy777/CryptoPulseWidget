package com.steppebeat.player;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Вся библиотека: треки, плейлисты, описания, обложки. Хранится в одном файле library.json
 * во внутренней папке приложения. Все публичные методы можно вызывать из любого потока.
 */
final class Library {
    interface Listener {
        void onLibraryChanged();
    }

    private static final String TAG = "Library";

    private static Library instance;

    static synchronized Library get(Context ctx) {
        if (instance == null) {
            instance = new Library(ctx.getApplicationContext());
        }
        return instance;
    }

    private final Context app;
    private final File dataFile;
    private final File coversDir;
    private final List<Track> tracks = new ArrayList<>();
    private final HashMap<String, Track> byId = new HashMap<>();
    private final HashMap<String, Track> byUri = new HashMap<>();
    private final HashMap<String, Track> byFile = new HashMap<>();
    private final List<Playlist> playlists = new ArrayList<>();
    private final List<Listener> listeners = new ArrayList<>();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private boolean notifyPending;
    private String pendingJson;
    private boolean writeQueued;
    private boolean availabilityChecked;

    private final Runnable fire = new Runnable() {
        @Override
        public void run() {
            synchronized (Library.this) {
                notifyPending = false;
            }
            List<Listener> copy;
            synchronized (listeners) {
                copy = new ArrayList<>(listeners);
            }
            for (Listener l : copy) {
                l.onLibraryChanged();
            }
        }
    };

    private Library(Context app) {
        this.app = app;
        File dir = app.getFilesDir();
        dataFile = new File(dir, "library.json");
        coversDir = new File(dir, "covers");
        //noinspection ResultOfMethodCallIgnored
        coversDir.mkdirs();
        if (!parse(readFile(dataFile))) {
            parse(readFile(new File(dataFile.getPath() + ".bak")));
        }
    }

    // ------------------------------------------------------------------ слушатели

    void addListener(Listener l) {
        synchronized (listeners) {
            if (!listeners.contains(l)) {
                listeners.add(l);
            }
        }
    }

    void removeListener(Listener l) {
        synchronized (listeners) {
            listeners.remove(l);
        }
    }

    private synchronized void changed() {
        scheduleSave();
        if (!notifyPending) {
            notifyPending = true;
            main.post(fire);
        }
    }

    // ------------------------------------------------------------------ чтение

    synchronized List<Track> tracks() {
        return new ArrayList<>(tracks);
    }

    synchronized int trackCount() {
        return tracks.size();
    }

    synchronized Track track(String id) {
        return id == null ? null : byId.get(id);
    }

    /** Треки в том порядке, в каком даны идентификаторы; неизвестные пропускаются. */
    synchronized List<Track> tracksFor(Collection<String> ids) {
        List<Track> out = new ArrayList<>(ids.size());
        for (String id : ids) {
            Track t = byId.get(id);
            if (t != null) {
                out.add(t);
            }
        }
        return out;
    }

    synchronized Track findByUri(String uri) {
        return byUri.get(uri);
    }

    synchronized Track findByFile(String fileName, long size) {
        if (size <= 0 || fileName == null || fileName.isEmpty()) {
            return null;
        }
        return byFile.get(fileKey(fileName, size));
    }

    synchronized long totalDuration() {
        long sum = 0;
        for (Track t : tracks) {
            sum += t.durationMs;
        }
        return sum;
    }

    synchronized long totalSize() {
        long sum = 0;
        for (Track t : tracks) {
            sum += t.size;
        }
        return sum;
    }

    synchronized List<Track> favorites() {
        List<Track> out = new ArrayList<>();
        for (Track t : tracks) {
            if (t.favorite) {
                out.add(t);
            }
        }
        Collections.sort(out, new Comparator<Track>() {
            @Override
            public int compare(Track a, Track b) {
                return Long.compare(b.addedAt, a.addedAt);
            }
        });
        return out;
    }

    // ------------------------------------------------------------------ добавление и привязка

    private static String fileKey(String name, long size) {
        return name + "|" + size;
    }

    private void index(Track t) {
        byId.put(t.id, t);
        if (!t.uri.isEmpty()) {
            byUri.put(t.uri, t);
        }
        if (t.size > 0 && !t.fileName.isEmpty()) {
            byFile.put(fileKey(t.fileName, t.size), t);
        }
    }

    private void unindex(Track t) {
        byId.remove(t.id);
        if (byUri.get(t.uri) == t) {
            byUri.remove(t.uri);
        }
        String key = fileKey(t.fileName, t.size);
        if (byFile.get(key) == t) {
            byFile.remove(key);
        }
    }

    /** Добавляет новые треки. Возвращает, сколько реально добавлено. */
    synchronized int addAll(List<Track> list) {
        int n = 0;
        for (Track t : list) {
            if (t.uri.isEmpty() || byUri.containsKey(t.uri)) {
                continue;
            }
            tracks.add(t);
            index(t);
            n++;
        }
        if (n > 0) {
            changed();
        }
        return n;
    }

    /** Файл с тем же именем и размером нашёлся по новому адресу: переносим описание и обложку на него. */
    synchronized void relink(Track t, String newUri) {
        if (byUri.get(t.uri) == t) {
            byUri.remove(t.uri);
        }
        t.uri = newUri;
        byUri.put(newUri, t);
        t.missing = false;
        changed();
    }

    synchronized void clearMissing(Track t) {
        if (t.missing) {
            t.missing = false;
            changed();
        }
    }

    boolean isReadable(String uri) {
        ParcelFileDescriptor pfd = null;
        try {
            pfd = app.getContentResolver().openFileDescriptor(Uri.parse(uri), "r");
            return pfd != null;
        } catch (Exception e) {
            return false;
        } finally {
            if (pfd != null) {
                try {
                    pfd.close();
                } catch (IOException ignored) {
                    // ничего
                }
            }
        }
    }

    /** Один раз за запуск проверяет в фоне, какие файлы пропали, и помечает их. */
    void checkAvailability() {
        checkAvailability(false, null);
    }

    /**
     * Проверяет, открываются ли файлы. force=true проверяет заново, даже если уже проверяли.
     * Когда проверка закончена, done вызывается в главном потоке.
     */
    void checkAvailability(boolean force, final Runnable done) {
        synchronized (this) {
            if (availabilityChecked && !force) {
                if (done != null) {
                    main.post(done);
                }
                return;
            }
            availabilityChecked = true;
        }
        io.execute(new Runnable() {
            @Override
            public void run() {
                List<Track> snapshot = tracks();
                List<String> bad = new ArrayList<>();
                List<String> good = new ArrayList<>();
                for (Track t : snapshot) {
                    if (isReadable(t.uri)) {
                        good.add(t.id);
                    } else {
                        bad.add(t.id);
                    }
                }
                synchronized (Library.this) {
                    boolean any = false;
                    for (String id : bad) {
                        Track t = byId.get(id);
                        if (t != null && !t.missing) {
                            t.missing = true;
                            any = true;
                        }
                    }
                    for (String id : good) {
                        Track t = byId.get(id);
                        if (t != null && t.missing) {
                            t.missing = false;
                            any = true;
                        }
                    }
                    if (any) {
                        changed();
                    }
                }
                if (done != null) {
                    main.post(done);
                }
            }
        });
    }

    synchronized List<String> missingIds() {
        List<String> out = new ArrayList<>();
        for (Track t : tracks) {
            if (t.missing) {
                out.add(t.id);
            }
        }
        return out;
    }

    synchronized int missingCount() {
        int n = 0;
        for (Track t : tracks) {
            if (t.missing) {
                n++;
            }
        }
        return n;
    }

    synchronized void setMissing(String id, boolean missing) {
        Track t = byId.get(id);
        if (t != null && t.missing != missing) {
            t.missing = missing;
            changed();
        }
    }

    // ------------------------------------------------------------------ правки треков

    synchronized void updateTrack(String id, String title, String artist, String album, String description) {
        Track t = byId.get(id);
        if (t == null) {
            return;
        }
        t.title = title.trim();
        t.artist = artist.trim();
        t.album = album.trim();
        t.description = description.trim();
        changed();
    }

    /** Ставит свою обложку нескольким трекам сразу; null убирает свою обложку. */
    synchronized void setTrackCover(Collection<String> ids, String coverFile) {
        List<String> old = new ArrayList<>();
        for (String id : ids) {
            Track t = byId.get(id);
            if (t == null) {
                continue;
            }
            if (t.coverFile != null) {
                old.add(t.coverFile);
            }
            t.coverFile = coverFile;
        }
        for (String name : old) {
            deleteCoverIfUnused(name);
        }
        changed();
    }

    synchronized void setFavorite(String id, boolean favorite) {
        Track t = byId.get(id);
        if (t != null && t.favorite != favorite) {
            t.favorite = favorite;
            changed();
        }
    }

    synchronized void setDuration(String id, long ms) {
        Track t = byId.get(id);
        if (t != null && ms > 0 && t.durationMs != ms) {
            t.durationMs = ms;
            changed();
        }
    }

    synchronized void markPlayed(String id) {
        Track t = byId.get(id);
        if (t != null) {
            t.playCount++;
            scheduleSave();
        }
    }

    synchronized void removeTracks(Collection<String> ids) {
        if (ids.isEmpty()) {
            return;
        }
        Set<String> set = new HashSet<>(ids);
        List<String> covers = new ArrayList<>();
        for (Iterator<Track> it = tracks.iterator(); it.hasNext(); ) {
            Track t = it.next();
            if (!set.contains(t.id)) {
                continue;
            }
            it.remove();
            unindex(t);
            if (t.artFile != null) {
                deleteCoverFile(t.artFile);
            }
            if (t.coverFile != null) {
                covers.add(t.coverFile);
            }
        }
        for (Playlist p : playlists) {
            p.trackIds.removeAll(set);
        }
        for (String name : covers) {
            deleteCoverIfUnused(name);
        }
        changed();
    }

    // ------------------------------------------------------------------ плейлисты

    synchronized List<Playlist> playlists() {
        return new ArrayList<>(playlists);
    }

    synchronized Playlist playlist(String id) {
        for (Playlist p : playlists) {
            if (p.id.equals(id)) {
                return p;
            }
        }
        return null;
    }

    synchronized Playlist createPlaylist(String name) {
        Playlist p = Playlist.create(name.trim());
        playlists.add(p);
        changed();
        return p;
    }

    synchronized void updatePlaylist(String id, String name, String description) {
        Playlist p = playlist(id);
        if (p == null) {
            return;
        }
        p.name = name.trim();
        p.description = description.trim();
        changed();
    }

    synchronized void setPlaylistCover(String id, String coverFile) {
        Playlist p = playlist(id);
        if (p == null) {
            return;
        }
        String old = p.coverFile;
        p.coverFile = coverFile;
        if (old != null) {
            deleteCoverIfUnused(old);
        }
        changed();
    }

    synchronized void deletePlaylist(String id) {
        Playlist p = playlist(id);
        if (p == null) {
            return;
        }
        playlists.remove(p);
        if (p.coverFile != null) {
            deleteCoverIfUnused(p.coverFile);
        }
        changed();
    }

    /** Добавляет треки в плейлист, пропуская уже добавленные. Возвращает число добавленных. */
    synchronized int addToPlaylist(String playlistId, Collection<String> trackIds) {
        Playlist p = playlist(playlistId);
        if (p == null) {
            return 0;
        }
        int n = 0;
        for (String id : trackIds) {
            if (byId.containsKey(id) && !p.trackIds.contains(id)) {
                p.trackIds.add(id);
                n++;
            }
        }
        if (n > 0) {
            changed();
        }
        return n;
    }

    synchronized void removeFromPlaylist(String playlistId, Collection<String> trackIds) {
        Playlist p = playlist(playlistId);
        if (p == null) {
            return;
        }
        p.trackIds.removeAll(new HashSet<>(trackIds));
        changed();
    }

    synchronized List<Track> playlistTracks(String playlistId) {
        Playlist p = playlist(playlistId);
        if (p == null) {
            return new ArrayList<>();
        }
        return tracksFor(p.trackIds);
    }

    // ------------------------------------------------------------------ обложки

    File coversDir() {
        return coversDir;
    }

    String coverPath(Track t) {
        String name = t.coverName();
        return name == null ? null : new File(coversDir, name).getAbsolutePath();
    }

    /** Обложка плейлиста: своя, а если нет, то обложка первого трека, у которого она есть. */
    synchronized String coverPath(Playlist p) {
        if (p.coverFile != null) {
            return new File(coversDir, p.coverFile).getAbsolutePath();
        }
        for (String id : p.trackIds) {
            Track t = byId.get(id);
            if (t != null && t.coverName() != null) {
                return coverPath(t);
            }
        }
        return null;
    }

    synchronized String coverPathForTracks(List<Track> list) {
        for (Track t : list) {
            if (t.coverName() != null) {
                return coverPath(t);
            }
        }
        return null;
    }

    private void deleteCoverFile(String name) {
        //noinspection ResultOfMethodCallIgnored
        new File(coversDir, name).delete();
    }

    /** Удаляет файл своей обложки, если на него больше никто не ссылается. */
    private void deleteCoverIfUnused(String name) {
        if (name == null) {
            return;
        }
        for (Track t : tracks) {
            if (name.equals(t.coverFile)) {
                return;
            }
        }
        for (Playlist p : playlists) {
            if (name.equals(p.coverFile)) {
                return;
            }
        }
        deleteCoverFile(name);
    }

    /** Заменяет всю библиотеку содержимым резервной копии. Возвращает false, если копия не читается. */
    synchronized boolean replaceAll(String json) {
        List<Track> oldTracks = new ArrayList<>(tracks);
        List<Playlist> oldPlaylists = new ArrayList<>(playlists);
        tracks.clear();
        playlists.clear();
        byId.clear();
        byUri.clear();
        byFile.clear();
        if (!parse(json)) {
            tracks.addAll(oldTracks);
            playlists.addAll(oldPlaylists);
            for (Track t : tracks) {
                index(t);
            }
            return false;
        }
        availabilityChecked = false;
        changed();
        return true;
    }

    /** Удаляет файлы обложек, на которые больше никто не ссылается. */
    synchronized void pruneCovers() {
        Set<String> used = new HashSet<>();
        for (Track t : tracks) {
            if (t.coverFile != null) {
                used.add(t.coverFile);
            }
            if (t.artFile != null) {
                used.add(t.artFile);
            }
        }
        for (Playlist p : playlists) {
            if (p.coverFile != null) {
                used.add(p.coverFile);
            }
        }
        File[] files = coversDir.listFiles();
        if (files == null) {
            return;
        }
        for (File f : files) {
            if (f.isFile() && !used.contains(f.getName())) {
                //noinspection ResultOfMethodCallIgnored
                f.delete();
            }
        }
    }

    // ------------------------------------------------------------------ хранение

    private synchronized void scheduleSave() {
        pendingJson = toJsonString();
        if (writeQueued) {
            return;
        }
        writeQueued = true;
        io.execute(new Runnable() {
            @Override
            public void run() {
                String json;
                synchronized (Library.this) {
                    json = pendingJson;
                    pendingJson = null;
                    writeQueued = false;
                }
                if (json != null) {
                    writeFile(json);
                }
            }
        });
    }

    synchronized String toJsonString() {
        JSONObject root = new JSONObject();
        try {
            root.put("version", 1);
            JSONArray ta = new JSONArray();
            for (Track t : tracks) {
                ta.put(t.toJson());
            }
            root.put("tracks", ta);
            JSONArray pa = new JSONArray();
            for (Playlist p : playlists) {
                pa.put(p.toJson());
            }
            root.put("playlists", pa);
        } catch (Exception e) {
            Log.w(TAG, "toJson failed", e);
        }
        return root.toString();
    }

    private void writeFile(String json) {
        try {
            File tmp = new File(dataFile.getPath() + ".tmp");
            FileOutputStream out = new FileOutputStream(tmp);
            try {
                out.write(json.getBytes(StandardCharsets.UTF_8));
                out.getFD().sync();
            } finally {
                out.close();
            }
            File bak = new File(dataFile.getPath() + ".bak");
            if (dataFile.exists()) {
                //noinspection ResultOfMethodCallIgnored
                bak.delete();
                //noinspection ResultOfMethodCallIgnored
                dataFile.renameTo(bak);
            }
            if (!tmp.renameTo(dataFile)) {
                Log.w(TAG, "could not move library.json into place");
            }
        } catch (IOException e) {
            Log.w(TAG, "could not save library", e);
        }
    }

    private static String readFile(File f) {
        if (!f.exists()) {
            return null;
        }
        try {
            FileInputStream in = new FileInputStream(f);
            try {
                ByteArrayOutputStream buf = new ByteArrayOutputStream();
                byte[] chunk = new byte[16 * 1024];
                int n;
                while ((n = in.read(chunk)) > 0) {
                    buf.write(chunk, 0, n);
                }
                return new String(buf.toByteArray(), StandardCharsets.UTF_8);
            } finally {
                in.close();
            }
        } catch (IOException e) {
            return null;
        }
    }

    /** Разбирает JSON в память. Возвращает false, если текста нет или он повреждён. */
    private boolean parse(String json) {
        if (json == null || json.isEmpty()) {
            return false;
        }
        try {
            JSONObject root = new JSONObject(json);
            JSONArray ta = root.optJSONArray("tracks");
            if (ta != null) {
                for (int i = 0; i < ta.length(); i++) {
                    JSONObject o = ta.optJSONObject(i);
                    if (o == null) {
                        continue;
                    }
                    Track t = Track.fromJson(o);
                    if (t.uri.isEmpty() || byId.containsKey(t.id)) {
                        continue;
                    }
                    tracks.add(t);
                    index(t);
                }
            }
            JSONArray pa = root.optJSONArray("playlists");
            if (pa != null) {
                for (int i = 0; i < pa.length(); i++) {
                    JSONObject o = pa.optJSONObject(i);
                    if (o != null) {
                        playlists.add(Playlist.fromJson(o));
                    }
                }
            }
            return true;
        } catch (Exception e) {
            Log.w(TAG, "library file is broken", e);
            tracks.clear();
            playlists.clear();
            byId.clear();
            byUri.clear();
            byFile.clear();
            return false;
        }
    }
}
