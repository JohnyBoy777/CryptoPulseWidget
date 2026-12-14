package com.steppebeat.player;

import java.util.Locale;

/** Небольшие помощники для текста: время, размер, русские окончания. */
final class Fmt {
    private Fmt() {
    }

    /** 3:05 или 1:02:09 */
    static String time(long ms) {
        long total = Math.max(0L, ms) / 1000L;
        long h = total / 3600L;
        long m = (total % 3600L) / 60L;
        long s = total % 60L;
        if (h > 0) {
            return String.format(Locale.US, "%d:%02d:%02d", h, m, s);
        }
        return String.format(Locale.US, "%d:%02d", m, s);
    }

    /** «5 ч 20 мин» или «42 мин» */
    static String longTime(long ms) {
        long minutes = Math.max(0L, ms) / 60000L;
        long h = minutes / 60L;
        long m = minutes % 60L;
        if (h > 0) {
            return h + " ч " + m + " мин";
        }
        return m + " мин";
    }

    /** Выбирает форму слова: 1 трек, 2 трека, 5 треков. */
    static String plural(long n, String one, String few, String many) {
        long n100 = Math.abs(n) % 100L;
        long n10 = n100 % 10L;
        if (n100 >= 11 && n100 <= 14) {
            return many;
        }
        if (n10 == 1) {
            return one;
        }
        if (n10 >= 2 && n10 <= 4) {
            return few;
        }
        return many;
    }

    static String tracks(int n) {
        return n + " " + plural(n, "трек", "трека", "треков");
    }

    /** 8.4 МБ, 2.3 ГБ */
    static String size(long bytes) {
        if (bytes <= 0) {
            return "";
        }
        double mb = bytes / (1024.0 * 1024.0);
        if (mb >= 1024.0) {
            return String.format(Locale.US, "%.1f ГБ", mb / 1024.0);
        }
        if (mb >= 10.0) {
            return String.format(Locale.US, "%.0f МБ", mb);
        }
        return String.format(Locale.US, "%.1f МБ", mb);
    }
}
