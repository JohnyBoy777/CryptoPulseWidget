package com.cryptopulse.widget;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.SystemClock;
import android.view.View;
import android.widget.RemoteViews;

import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Виджет «Крипто Пульс»: курсы BTC, ETH и TRX, мини-графики и цветные индикаторы.
 * Данные берутся одним запросом из CoinGecko и кэшируются, поэтому без сети остаются
 * последние сохранённые значения.
 */
public class CryptoWidget extends AppWidgetProvider {

    static final String ACTION_REFRESH = "com.cryptopulse.widget.REFRESH";
    static final String ACTION_AUTO = "com.cryptopulse.widget.AUTO";
    static final String ACTION_MODE = "com.cryptopulse.widget.MODE";
    static final String EXTRA_MODE = "mode";

    /** Как часто обновлять курсы сами. Android может немного сдвигать время ради экономии заряда. */
    private static final long AUTO_INTERVAL_MS = 5L * 60L * 1000L;
    /** Если данные моложе этого срока, лишний запрос в сеть не делаем. */
    private static final long FRESH_MS = 60L * 1000L;

    private static final int POLICY_AUTO = 0;
    private static final int POLICY_FORCE = 1;
    private static final int POLICY_CACHE_ONLY = 2;

    private static final float CHART_W_DP = 168f;
    private static final float CHART_H_DP = 40f;

    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor();

    // Читается и меняется только в WORKER.
    private static boolean lastRefreshFailed;

    // ---- события ----

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        if (ACTION_REFRESH.equals(action)) {
            update(context, POLICY_FORCE);
        } else if (ACTION_AUTO.equals(action)) {
            update(context, POLICY_AUTO);
        } else if (ACTION_MODE.equals(action)) {
            MarketRepo.setMode(context, intent.getIntExtra(EXTRA_MODE, 0));
            update(context, POLICY_CACHE_ONLY);
        } else if (Intent.ACTION_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            scheduleAutoUpdate(context);
            update(context, POLICY_AUTO);
        } else {
            super.onReceive(context, intent);
        }
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        scheduleAutoUpdate(context);
        update(context, POLICY_AUTO);
    }

    @Override
    public void onEnabled(Context context) {
        scheduleAutoUpdate(context);
    }

    @Override
    public void onDisabled(Context context) {
        cancelAutoUpdate(context);
    }

    /** Просит виджет обновиться прямо сейчас (например, из экрана приложения). */
    static void requestRefresh(Context context) {
        context.sendBroadcast(new Intent(context, CryptoWidget.class).setAction(ACTION_REFRESH));
    }

    // ---- обновление ----

    private void update(final Context context, final int policy) {
        final Context app = context.getApplicationContext();
        final BroadcastReceiver.PendingResult pending = goAsync();
        WORKER.execute(() -> {
            try {
                runUpdate(app, policy);
            } catch (Throwable ignored) {
                // Виджет не должен падать из-за сбоя обновления.
            } finally {
                if (pending != null) {
                    pending.finish();
                }
            }
        });
    }

    private static void runUpdate(Context app, int policy) {
        AppWidgetManager manager = AppWidgetManager.getInstance(app);
        int[] ids = manager.getAppWidgetIds(new ComponentName(app, CryptoWidget.class));
        if (ids == null || ids.length == 0) {
            cancelAutoUpdate(app);
            return;
        }

        boolean cacheOnly = policy == POLICY_CACHE_ONLY
                || (policy == POLICY_AUTO && MarketRepo.isFresh(app, FRESH_MS));
        if (cacheOnly) {
            render(app, manager, ids, false, lastRefreshFailed || MarketRepo.load(app) == null);
            return;
        }

        // Вращающийся индикатор: при ручном обновлении и пока данных ещё нет совсем.
        if (policy == POLICY_FORCE || MarketRepo.load(app) == null) {
            render(app, manager, ids, true, false);
        }
        try {
            MarketRepo.refresh(app);
            lastRefreshFailed = false;
        } catch (Exception e) {
            lastRefreshFailed = true;
        }
        render(app, manager, ids, false, lastRefreshFailed);
    }

    private static void render(Context app, AppWidgetManager manager, int[] ids,
                               boolean spinner, boolean failed) {
        manager.updateAppWidget(ids, buildViews(app, spinner, failed));
    }

    // ---- разметка ----

    private static RemoteViews buildViews(Context ctx, boolean spinner, boolean failed) {
        float dp = ctx.getResources().getDisplayMetrics().density;
        int mode = MarketRepo.mode(ctx);
        MarketRepo.Quote[] quotes = MarketRepo.load(ctx);
        long updated = MarketRepo.cacheTime(ctx);

        RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget);

        // Шапка: время обновления или причина, почему данных нет.
        String status;
        int statusColor = ctx.getColor(R.color.text_secondary);
        if (quotes == null) {
            status = failed ? "Ошибка обновления" : "Загрузка…";
        } else if (failed) {
            status = "Сбой · " + Fmt.time(updated);
        } else {
            status = "Обновлено " + Fmt.time(updated);
        }
        if (failed) {
            statusColor = ctx.getColor(R.color.warn);
        }
        rv.setTextViewText(R.id.status, status);
        rv.setTextColor(R.id.status, statusColor);

        rv.setViewVisibility(R.id.spinner, spinner ? View.VISIBLE : View.GONE);
        rv.setViewVisibility(R.id.btn_refresh, spinner ? View.INVISIBLE : View.VISIBLE);

        setTab(ctx, rv, R.id.tab_24h, mode == 0);
        setTab(ctx, rv, R.id.tab_7d, mode == 1);

        rv.setOnClickPendingIntent(R.id.btn_refresh, broadcast(ctx, 2, ACTION_REFRESH, 0));
        rv.setOnClickPendingIntent(R.id.tab_24h, broadcast(ctx, 3, ACTION_MODE, 0));
        rv.setOnClickPendingIntent(R.id.tab_7d, broadcast(ctx, 4, ACTION_MODE, 1));
        rv.setOnClickPendingIntent(R.id.title_block, openApp(ctx));

        // Строки с монетами.
        int chartW = Math.min(Math.round(CHART_W_DP * dp), 640);
        int chartH = Math.min(Math.round(CHART_H_DP * dp), 170);
        int logoPx = Math.round(28f * dp);
        for (int i = 0; i < Coins.COUNT; i++) {
            MarketRepo.Quote q = quotes == null ? null : quotes[i];
            double[] series = seriesFor(q, mode);
            double pct = changeFor(q, mode, series);
            int trend = Fmt.trend(pct);

            Bitmap logo = MarketRepo.logo(ctx, Coins.IDS[i]);
            rv.setImageViewBitmap(Coins.LOGO[i],
                    ChartPainter.badge(logo, Coins.GLYPHS[i], Coins.BRAND[i], logoPx));
            rv.setImageViewBitmap(Coins.CHART[i],
                    ChartPainter.sparkline(series, chartW, chartH, dp, trendColor(ctx, trend)));

            rv.setTextViewText(Coins.PRICE[i], q == null ? "—" : Fmt.price(q.price));
            rv.setTextViewText(Coins.CHANGE[i], Fmt.percent(pct));
            rv.setInt(Coins.CHANGE[i], "setBackgroundResource",
                    trend > 0 ? R.drawable.pill_up
                            : (trend < 0 ? R.drawable.pill_down : R.drawable.pill_flat));
            rv.setTextColor(Coins.CHANGE[i], ctx.getColor(
                    trend > 0 ? R.color.up_text
                            : (trend < 0 ? R.color.down_text : R.color.flat)));

            rv.setOnClickPendingIntent(Coins.ROW[i], coinPage(ctx, i));
        }
        return rv;
    }

    private static void setTab(Context ctx, RemoteViews rv, int viewId, boolean active) {
        rv.setInt(viewId, "setBackgroundResource",
                active ? R.drawable.tab_active : R.drawable.tab_idle);
        rv.setTextColor(viewId, ctx.getColor(active ? R.color.on_gold : R.color.text_secondary));
    }

    private static int trendColor(Context ctx, int trend) {
        return ctx.getColor(trend > 0 ? R.color.up : (trend < 0 ? R.color.down : R.color.flat));
    }

    /** Ряд цен для графика: либо последние 24 часа, либо вся неделя. Конец ряда равен текущей цене. */
    private static double[] seriesFor(MarketRepo.Quote q, int mode) {
        if (q == null || q.series == null || q.series.length < 2) {
            return null;
        }
        double[] s = Arrays.copyOf(q.series, q.series.length + 1);
        s[s.length - 1] = q.price;
        if (mode == 0) {
            s = Arrays.copyOfRange(s, Math.max(0, s.length - 25), s.length);
        }
        return ChartPainter.resample(s, 56);
    }

    /** Изменение цены за выбранный период в процентах (NaN, если данных нет). */
    private static double changeFor(MarketRepo.Quote q, int mode, double[] series) {
        if (q == null) {
            return Double.NaN;
        }
        double v = mode == 0 ? q.change24h : q.change7d;
        if (Double.isNaN(v) && series != null && series[0] != 0) {
            v = (series[series.length - 1] / series[0] - 1.0) * 100.0;
        }
        return v;
    }

    // ---- нажатия ----

    private static PendingIntent broadcast(Context c, int requestCode, String action, int mode) {
        Intent intent = new Intent(c, CryptoWidget.class)
                .setAction(action)
                .putExtra(EXTRA_MODE, mode);
        return PendingIntent.getBroadcast(c, requestCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static PendingIntent openApp(Context c) {
        Intent intent = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return PendingIntent.getActivity(c, 5, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static PendingIntent coinPage(Context c, int index) {
        Intent intent = new Intent(Intent.ACTION_VIEW,
                Uri.parse("https://www.coingecko.com/en/coins/" + Coins.IDS[index]))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return PendingIntent.getActivity(c, 100 + index, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    // ---- автообновление ----

    private static void scheduleAutoUpdate(Context c) {
        AlarmManager alarms = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (alarms == null) {
            return;
        }
        alarms.setInexactRepeating(AlarmManager.ELAPSED_REALTIME,
                SystemClock.elapsedRealtime() + AUTO_INTERVAL_MS, AUTO_INTERVAL_MS,
                broadcast(c, 1, ACTION_AUTO, 0));
    }

    private static void cancelAutoUpdate(Context c) {
        AlarmManager alarms = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (alarms != null) {
            alarms.cancel(broadcast(c, 1, ACTION_AUTO, 0));
        }
    }
}
