package com.cryptopulse.widget;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Форматирование цен, процентов и времени. */
final class Fmt {
    private Fmt() {
    }

    /** Изменение меньше этого порога считаем нулевым. */
    private static final double FLAT = 0.005;

    static String price(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) {
            return "—";
        }
        if (v >= 1000) {
            return String.format(Locale.US, "$%,.0f", v);
        }
        if (v >= 1) {
            return String.format(Locale.US, "$%,.2f", v);
        }
        if (v >= 0.01) {
            return String.format(Locale.US, "$%.4f", v);
        }
        return String.format(Locale.US, "$%.6f", v);
    }

    /** -1 падение, 0 без изменений или нет данных, +1 рост. */
    static int trend(double pct) {
        if (Double.isNaN(pct) || Double.isInfinite(pct)) {
            return 0;
        }
        if (pct >= FLAT) {
            return 1;
        }
        if (pct <= -FLAT) {
            return -1;
        }
        return 0;
    }

    static String percent(double pct) {
        if (Double.isNaN(pct) || Double.isInfinite(pct)) {
            return "—";
        }
        int t = trend(pct);
        String arrow = t > 0 ? "▲ " : (t < 0 ? "▼ " : "");
        return arrow + String.format(Locale.US, "%.2f%%", Math.abs(pct));
    }

    static String time(long millis) {
        return new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date(millis));
    }
}
