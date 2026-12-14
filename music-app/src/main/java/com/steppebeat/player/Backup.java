package com.steppebeat.player;

import android.content.ContentResolver;
import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Резервная копия: один zip с описаниями, плейлистами и обложками (без самой музыки).
 * Нужна на случай переустановки: после восстановления достаточно заново добавить музыку.
 */
final class Backup {
    interface Done {
        void onDone(boolean ok, String message);
    }

    private static final String TAG = "Backup";
    private static final java.util.concurrent.ExecutorService IO = java.util.concurrent.Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private Backup() {
    }

    private static void finish(final Done done, final boolean ok, final String message) {
        MAIN.post(new Runnable() {
            @Override
            public void run() {
                done.onDone(ok, message);
            }
        });
    }

    static void export(final Context ctx, final Uri out, final Done done) {
        final Context app = ctx.getApplicationContext();
        IO.execute(new Runnable() {
            @Override
            public void run() {
                Library lib = Library.get(app);
                try {
                    OutputStream raw = app.getContentResolver().openOutputStream(out, "wt");
                    if (raw == null) {
                        finish(done, false, app.getString(R.string.backup_failed));
                        return;
                    }
                    int covers = 0;
                    ZipOutputStream zip = new ZipOutputStream(new BufferedOutputStream(raw));
                    try {
                        zip.putNextEntry(new ZipEntry("library.json"));
                        zip.write(lib.toJsonString().getBytes(StandardCharsets.UTF_8));
                        zip.closeEntry();
                        File[] files = lib.coversDir().listFiles();
                        if (files != null) {
                            byte[] buf = new byte[16 * 1024];
                            for (File f : files) {
                                if (!f.isFile()) {
                                    continue;
                                }
                                zip.putNextEntry(new ZipEntry("covers/" + f.getName()));
                                FileInputStream in = new FileInputStream(f);
                                try {
                                    int n;
                                    while ((n = in.read(buf)) > 0) {
                                        zip.write(buf, 0, n);
                                    }
                                } finally {
                                    in.close();
                                }
                                zip.closeEntry();
                                covers++;
                            }
                        }
                    } finally {
                        zip.close();
                    }
                    finish(done, true, app.getString(R.string.backup_saved, lib.trackCount(), covers));
                } catch (Exception e) {
                    Log.w(TAG, "export failed", e);
                    finish(done, false, app.getString(R.string.backup_failed));
                }
            }
        });
    }

    static void restore(final Context ctx, final Uri in, final Done done) {
        final Context app = ctx.getApplicationContext();
        IO.execute(new Runnable() {
            @Override
            public void run() {
                Library lib = Library.get(app);
                try {
                    ContentResolver cr = app.getContentResolver();
                    InputStream raw = cr.openInputStream(in);
                    if (raw == null) {
                        finish(done, false, app.getString(R.string.backup_bad_file));
                        return;
                    }
                    String json = null;
                    File dir = lib.coversDir();
                    ZipInputStream zip = new ZipInputStream(new BufferedInputStream(raw));
                    try {
                        ZipEntry e;
                        byte[] buf = new byte[16 * 1024];
                        while ((e = zip.getNextEntry()) != null) {
                            String name = e.getName();
                            if (e.isDirectory()) {
                                continue;
                            }
                            if ("library.json".equals(name)) {
                                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                                int n;
                                while ((n = zip.read(buf)) > 0) {
                                    bytes.write(buf, 0, n);
                                }
                                json = new String(bytes.toByteArray(), StandardCharsets.UTF_8);
                            } else if (name.startsWith("covers/")) {
                                String fileName = name.substring("covers/".length());
                                if (fileName.isEmpty() || fileName.indexOf('/') >= 0 || fileName.indexOf('\\') >= 0
                                        || fileName.contains("..")) {
                                    continue;
                                }
                                File target = new File(dir, fileName);
                                OutputStream out = new FileOutputStream(target);
                                try {
                                    int n;
                                    while ((n = zip.read(buf)) > 0) {
                                        out.write(buf, 0, n);
                                    }
                                } finally {
                                    out.close();
                                }
                            }
                        }
                    } finally {
                        zip.close();
                    }
                    if (json == null || !looksLikeLibrary(json) || !lib.replaceAll(json)) {
                        finish(done, false, app.getString(R.string.backup_bad_file));
                        return;
                    }
                    lib.pruneCovers();
                    finish(done, true, app.getString(R.string.backup_restored, lib.trackCount()));
                } catch (IOException e) {
                    Log.w(TAG, "restore failed", e);
                    finish(done, false, app.getString(R.string.backup_bad_file));
                } catch (RuntimeException e) {
                    Log.w(TAG, "restore failed", e);
                    finish(done, false, app.getString(R.string.backup_bad_file));
                }
            }
        });
    }

    private static boolean looksLikeLibrary(String json) {
        try {
            JSONObject o = new JSONObject(json);
            return o.has("tracks");
        } catch (Exception e) {
            return false;
        }
    }
}
