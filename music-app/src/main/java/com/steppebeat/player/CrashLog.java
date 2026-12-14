package com.steppebeat.player;

import android.content.Context;
import android.os.Build;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * Если приложение вылетит, причина сохранится в файл, и при следующем запуске её можно
 * скопировать и показать тому, кто делал приложение. Сеть для этого не нужна.
 */
final class CrashLog {
    private static final String FILE = "last_crash.txt";
    private static final int MAX_CHARS = 6000;

    private CrashLog() {
    }

    static void install(final Context context) {
        final Context app = context.getApplicationContext();
        final Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            @Override
            public void uncaughtException(Thread thread, Throwable error) {
                try {
                    write(app, thread, error);
                } catch (Throwable ignored) {
                    // отчёт не получился, но падение всё равно надо передать системе
                }
                if (previous != null) {
                    previous.uncaughtException(thread, error);
                }
            }
        });
    }

    private static void write(Context app, Thread thread, Throwable error) throws IOException {
        StringWriter sw = new StringWriter();
        PrintWriter pw = new PrintWriter(sw);
        pw.println("Степной бит 1.0");
        pw.println(new Date().toString());
        pw.println(Build.MANUFACTURER + " " + Build.MODEL + ", Android " + Build.VERSION.RELEASE
                + " (API " + Build.VERSION.SDK_INT + ")");
        pw.println("Поток: " + thread.getName());
        pw.println();
        error.printStackTrace(pw);
        pw.flush();
        String text = sw.toString();
        if (text.length() > MAX_CHARS) {
            text = text.substring(0, MAX_CHARS) + "\n…";
        }
        FileOutputStream out = new FileOutputStream(new File(app.getFilesDir(), FILE));
        try {
            out.write(text.getBytes(StandardCharsets.UTF_8));
            out.getFD().sync();
        } finally {
            out.close();
        }
    }

    /** Текст последнего вылета или null, если вылетов не было. */
    static String read(Context context) {
        File f = new File(context.getFilesDir(), FILE);
        if (!f.exists()) {
            return null;
        }
        try {
            FileInputStream in = new FileInputStream(f);
            try {
                ByteArrayOutputStream buf = new ByteArrayOutputStream();
                byte[] chunk = new byte[4096];
                int n;
                while ((n = in.read(chunk)) > 0) {
                    buf.write(chunk, 0, n);
                }
                String s = new String(buf.toByteArray(), StandardCharsets.UTF_8).trim();
                return s.isEmpty() ? null : s;
            } finally {
                in.close();
            }
        } catch (IOException e) {
            return null;
        }
    }

    static void clear(Context context) {
        //noinspection ResultOfMethodCallIgnored
        new File(context.getFilesDir(), FILE).delete();
    }
}
