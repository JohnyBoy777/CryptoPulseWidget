package com.steppebeat.player;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.Context;
import android.database.Cursor;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.DocumentsContract;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.util.Log;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Добавляет музыку в библиотеку: из выбранных файлов, из папки (со всеми вложенными)
 * или из того, что уже нашла сама система на телефоне. Работает в фоне, показывает прогресс.
 */
final class Importer {
    interface Listener {
        void onImportChanged();
    }

    private static final String TAG = "Importer";
    private static final String[] AUDIO_EXT = {"mp3", "m4a", "aac", "flac", "ogg", "oga", "opus", "wav", "mka", "m4b"};
    private static final String[] NOT_AUDIO_EXT = {"m3u", "m3u8", "pls", "cue", "txt", "jpg", "jpeg", "png", "nfo", "log", "ini"};

    private static Importer instance;

    static synchronized Importer get(Context ctx) {
        if (instance == null) {
            instance = new Importer(ctx.getApplicationContext());
        }
        return instance;
    }

    private static final class Doc {
        final Uri uri;
        final String name;
        final long size;

        Doc(Uri uri, String name, long size) {
            this.uri = uri;
            this.name = name == null ? "" : name;
            this.size = size;
        }
    }

    private final Context app;
    private final Library lib;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private Listener listener;
    private long lastPost;

    volatile boolean running;
    volatile boolean cancelRequested;
    volatile boolean searching;
    volatile int done;
    volatile int total;
    volatile int added;
    volatile int relinked;
    volatile int skipped;
    volatile int failed;
    volatile String currentName = "";
    volatile String summary = "";

    private Importer(Context app) {
        this.app = app;
        this.lib = Library.get(app);
    }

    void setListener(Listener l) {
        listener = l;
    }

    void cancel() {
        cancelRequested = true;
    }

    private synchronized boolean tryBegin() {
        if (running) {
            return false;
        }
        running = true;
        cancelRequested = false;
        searching = true;
        done = 0;
        total = 0;
        added = 0;
        relinked = 0;
        skipped = 0;
        failed = 0;
        currentName = "";
        summary = "";
        return true;
    }

    // ------------------------------------------------------------------ три способа добавить

    /** Отдельные файлы, выбранные через системное окно. Возвращает false, если уже идёт другой импорт. */
    boolean importFiles(final List<Uri> uris) {
        if (!tryBegin()) {
            return false;
        }
        progress(true);
        worker.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    ContentResolver cr = app.getContentResolver();
                    List<Doc> docs = new ArrayList<>();
                    for (Uri u : uris) {
                        docs.add(describe(cr, u));
                    }
                    process(docs);
                } catch (Throwable t) {
                    Log.w(TAG, "file import failed", t);
                } finally {
                    finish();
                }
            }
        });
        return true;
    }

    /** Папка со всеми вложенными папками. */
    boolean importFolder(final Uri tree) {
        if (!tryBegin()) {
            return false;
        }
        progress(true);
        worker.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    List<Doc> docs = new ArrayList<>();
                    walk(tree, DocumentsContract.getTreeDocumentId(tree), docs, 0);
                    process(docs);
                } catch (Throwable t) {
                    Log.w(TAG, "folder import failed", t);
                } finally {
                    finish();
                }
            }
        });
        return true;
    }

    /** Вся музыка, которую система уже нашла на телефоне. Нужно разрешение на чтение аудио. */
    boolean scanDevice() {
        if (!tryBegin()) {
            return false;
        }
        progress(true);
        worker.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    process(queryMediaStore());
                } catch (Throwable t) {
                    Log.w(TAG, "device scan failed", t);
                } finally {
                    finish();
                }
            }
        });
        return true;
    }

    // ------------------------------------------------------------------ поиск файлов

    private Doc describe(ContentResolver cr, Uri uri) {
        String name = null;
        long size = 0;
        Cursor c = null;
        try {
            c = cr.query(uri, new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE}, null, null, null);
            if (c != null && c.moveToFirst()) {
                name = c.getString(0);
                if (!c.isNull(1)) {
                    size = c.getLong(1);
                }
            }
        } catch (Exception e) {
            // имя возьмём из адреса
        } finally {
            if (c != null) {
                c.close();
            }
        }
        if (name == null || name.isEmpty()) {
            name = uri.getLastPathSegment();
        }
        return new Doc(uri, name, size);
    }

    private void walk(Uri tree, String parentId, List<Doc> out, int depth) {
        if (cancelRequested || depth > 12) {
            return;
        }
        ContentResolver cr = app.getContentResolver();
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentId);
        List<String> subfolders = new ArrayList<>();
        Cursor c = null;
        try {
            c = cr.query(children, new String[]{
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE,
                    DocumentsContract.Document.COLUMN_SIZE}, null, null, null);
            if (c == null) {
                return;
            }
            while (c.moveToNext()) {
                String docId = c.getString(0);
                String name = c.getString(1);
                String mime = c.getString(2);
                long size = c.isNull(3) ? 0L : c.getLong(3);
                if (DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)) {
                    if (name == null || !name.startsWith(".")) {
                        subfolders.add(docId);
                    }
                } else if (isAudio(name, mime)) {
                    out.add(new Doc(DocumentsContract.buildDocumentUriUsingTree(tree, docId), name, size));
                    if (out.size() % 50 == 0) {
                        currentName = "найдено файлов: " + out.size();
                        progress(false);
                    }
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "cannot list folder", e);
        } finally {
            if (c != null) {
                c.close();
            }
        }
        for (String sub : subfolders) {
            if (cancelRequested) {
                return;
            }
            walk(tree, sub, out, depth + 1);
        }
    }

    private List<Doc> queryMediaStore() {
        List<Doc> out = new ArrayList<>();
        Uri base = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
        String selection = MediaStore.Audio.Media.DURATION + " >= 30000"
                + " AND " + MediaStore.Audio.Media.IS_RINGTONE + " = 0"
                + " AND " + MediaStore.Audio.Media.IS_NOTIFICATION + " = 0"
                + " AND " + MediaStore.Audio.Media.IS_ALARM + " = 0"
                + " AND " + MediaStore.Audio.Media.DATA + " NOT LIKE '%WhatsApp%'"
                + " AND " + MediaStore.Audio.Media.DATA + " NOT LIKE '%/Recordings/%'"
                + " AND " + MediaStore.Audio.Media.DATA + " NOT LIKE '%/Call/%'"
                + " AND " + MediaStore.Audio.Media.DATA + " NOT LIKE '%/Voice Recorder/%'";
        Cursor c = null;
        try {
            c = app.getContentResolver().query(base, new String[]{
                    MediaStore.Audio.Media._ID,
                    MediaStore.Audio.Media.DISPLAY_NAME,
                    MediaStore.Audio.Media.SIZE}, selection, null, MediaStore.Audio.Media.DISPLAY_NAME + " ASC");
            if (c != null) {
                while (c.moveToNext()) {
                    long id = c.getLong(0);
                    String name = c.getString(1);
                    long size = c.isNull(2) ? 0L : c.getLong(2);
                    out.add(new Doc(ContentUris.withAppendedId(base, id), name, size));
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "MediaStore query failed", e);
        } finally {
            if (c != null) {
                c.close();
            }
        }
        return out;
    }

    private static boolean isAudio(String name, String mime) {
        String ext = "";
        if (name != null) {
            int dot = name.lastIndexOf('.');
            if (dot >= 0) {
                ext = name.substring(dot + 1).toLowerCase(Locale.US);
            }
        }
        for (String e : NOT_AUDIO_EXT) {
            if (e.equals(ext)) {
                return false;
            }
        }
        if (mime != null && mime.startsWith("audio/")) {
            return true;
        }
        for (String e : AUDIO_EXT) {
            if (e.equals(ext)) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ обработка

    private void process(List<Doc> docs) {
        searching = false;
        total = docs.size();
        progress(true);
        List<Track> batch = new ArrayList<>();
        for (Doc d : docs) {
            if (cancelRequested) {
                break;
            }
            currentName = d.name;
            handle(d, batch);
            done++;
            if (batch.size() >= 20) {
                flush(batch);
            }
            progress(false);
        }
        flush(batch);
    }

    private void handle(Doc d, List<Track> batch) {
        String uriStr = d.uri.toString();
        Track same = lib.findByUri(uriStr);
        if (same != null) {
            lib.clearMissing(same);
            skipped++;
            return;
        }
        Track byName = lib.findByFile(d.name, d.size);
        if (byName != null) {
            // Тот же файл, найденный по другому адресу. Если старый адрес больше не открывается
            // (после переустановки, переноса или удаления), переносим на новый описание и обложку.
            if (byName.missing || !lib.isReadable(byName.uri)) {
                lib.relink(byName, uriStr);
                relinked++;
            } else {
                skipped++;
            }
            return;
        }
        Track t = readTrack(d);
        if (t == null) {
            failed++;
            return;
        }
        batch.add(t);
    }

    private void flush(List<Track> batch) {
        if (batch.isEmpty()) {
            return;
        }
        int n = lib.addAll(new ArrayList<>(batch));
        added += n;
        skipped += batch.size() - n;
        batch.clear();
    }

    private void finish() {
        running = false;
        searching = false;
        StringBuilder sb = new StringBuilder();
        if (cancelRequested) {
            sb.append("Остановлено. ");
        }
        if (added > 0) {
            sb.append("Добавлено: ").append(added).append(". ");
        } else if (!cancelRequested) {
            sb.append("Новых треков не нашлось. ");
        }
        if (relinked > 0) {
            sb.append("Найдены заново: ").append(relinked).append(". ");
        }
        if (skipped > 0) {
            sb.append("Уже были: ").append(skipped).append(". ");
        }
        if (failed > 0) {
            sb.append("Не удалось прочитать: ").append(failed).append(". ");
        }
        summary = sb.toString().trim();
        progress(true);
    }

    private void progress(boolean force) {
        long now = SystemClock.uptimeMillis();
        if (!force && now - lastPost < 150) {
            return;
        }
        lastPost = now;
        main.post(new Runnable() {
            @Override
            public void run() {
                Listener l = listener;
                if (l != null) {
                    l.onImportChanged();
                }
            }
        });
    }

    // ------------------------------------------------------------------ теги

    private Track readTrack(Doc d) {
        Track t = Track.create();
        t.uri = d.uri.toString();
        t.fileName = d.name;
        t.size = d.size;
        t.addedAt = System.currentTimeMillis();
        MediaMetadataRetriever r = new MediaMetadataRetriever();
        try {
            r.setDataSource(app, d.uri);
            t.title = clean(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE));
            t.artist = clean(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST));
            if (t.artist.isEmpty()) {
                t.artist = clean(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST));
            }
            t.album = clean(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM));
            t.durationMs = parseLong(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));
            try {
                byte[] pic = r.getEmbeddedPicture();
                if (pic != null && pic.length > 0) {
                    t.artFile = Covers.saveEmbedded(app, pic);
                }
            } catch (Exception ignored) {
                // без обложки из тегов
            }
        } catch (Exception e) {
            return null;
        } finally {
            try {
                r.release();
            } catch (Exception ignored) {
                // ничего
            }
        }
        fillFromFileName(t);
        return t;
    }

    private static void fillFromFileName(Track t) {
        if (looksBroken(t.title)) {
            t.title = "";
        }
        if (looksBroken(t.artist)) {
            t.artist = "";
        }
        if (looksBroken(t.album)) {
            t.album = "";
        }
        if (!t.title.isEmpty() && !t.artist.isEmpty()) {
            return;
        }
        String base = stripExt(t.fileName).replace('_', ' ').trim();
        base = base.replaceFirst("^\\d{1,3}\\s*[-.)]\\s*", "");
        if (t.title.isEmpty()) {
            int dash = base.indexOf(" - ");
            if (dash > 0 && t.artist.isEmpty()) {
                t.artist = base.substring(0, dash).trim();
                t.title = base.substring(dash + 3).trim();
            } else {
                t.title = base;
            }
        }
        if (t.title.isEmpty()) {
            t.title = stripExt(t.fileName);
        }
    }

    private static String stripExt(String name) {
        if (name == null) {
            return "";
        }
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    private static String clean(String s) {
        if (s == null) {
            return "";
        }
        return s.replace('\u0000', ' ').replaceAll("\\s+", " ").trim();
    }

    /** Теги в неправильной кодировке выглядят как «Ð¢ÐµÑ...»: такому тексту лучше не верить. */
    private static boolean looksBroken(String s) {
        if (s == null || s.length() < 4) {
            return false;
        }
        int odd = 0;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch >= 0x80 && ch <= 0xFF) {
                odd++;
            }
        }
        return odd * 100 / s.length() >= 30;
    }

    private static long parseLong(String s) {
        if (s == null) {
            return 0L;
        }
        try {
            return Long.parseLong(s.trim());
        } catch (NumberFormatException e) {
            return 0L;
        }
    }
}
