package com.cryptopulse.widget;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** Загрузка курсов из CoinGecko одним запросом, кэш на диске и логотипы монет. */
final class MarketRepo {
    private MarketRepo() {
    }

    private static final String API_URL =
            "https://api.coingecko.com/api/v3/coins/markets?vs_currency=usd"
                    + "&ids=bitcoin,ethereum,tron&order=market_cap_desc&sparkline=true"
                    + "&price_change_percentage=24h,7d";

    private static final String PREFS = "cp_cache";
    private static final String KEY_JSON = "json";
    private static final String KEY_TIME = "time";
    private static final String KEY_MODE = "mode";
    private static final int LOGO_PX = 96;

    /** Одна монета: цена, изменение за 24 часа и 7 дней, график за 7 дней по точке в час. */
    static final class Quote {
        final String id;
        final double price;
        final double change24h;
        final double change7d;
        final double[] series;
        final String imageUrl;

        Quote(String id, double price, double change24h, double change7d,
              double[] series, String imageUrl) {
            this.id = id;
            this.price = price;
            this.change24h = change24h;
            this.change7d = change7d;
            this.series = series;
            this.imageUrl = imageUrl;
        }
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** Когда данные в кэше обновлялись в последний раз (0, если ещё ни разу). */
    static long cacheTime(Context c) {
        return prefs(c).getLong(KEY_TIME, 0L);
    }

    static boolean isFresh(Context c, long maxAgeMs) {
        long t = cacheTime(c);
        long age = System.currentTimeMillis() - t;
        return t > 0 && age >= 0 && age < maxAgeMs && load(c) != null;
    }

    /** 0 = график за 24 часа, 1 = график за 7 дней. */
    static int mode(Context c) {
        return prefs(c).getInt(KEY_MODE, 0) == 1 ? 1 : 0;
    }

    static void setMode(Context c, int mode) {
        prefs(c).edit().putInt(KEY_MODE, mode == 1 ? 1 : 0).apply();
    }

    /** Сохранённые котировки в порядке {@link Coins#IDS} или null, если данных ещё нет. */
    static Quote[] load(Context c) {
        String json = prefs(c).getString(KEY_JSON, null);
        if (json == null) {
            return null;
        }
        try {
            return parse(json);
        } catch (JSONException e) {
            return null;
        }
    }

    /** Скачивает свежие данные и сохраняет их. При ошибке старый кэш остаётся нетронутым. */
    static void refresh(Context c) throws IOException, JSONException {
        String json = new String(httpGet(API_URL, "application/json"), StandardCharsets.UTF_8);
        Quote[] parsed = parse(json);
        prefs(c).edit().putString(KEY_JSON, json).putLong(KEY_TIME, System.currentTimeMillis()).apply();
        for (Quote q : parsed) {
            downloadLogo(c, q);
        }
    }

    static Quote[] parse(String json) throws JSONException {
        JSONArray array = new JSONArray(json);
        Quote[] out = new Quote[Coins.COUNT];
        for (int i = 0; i < array.length(); i++) {
            JSONObject o = array.optJSONObject(i);
            if (o == null) {
                continue;
            }
            int index = Coins.indexOf(o.optString("id", ""));
            if (index < 0) {
                continue;
            }
            double price = o.optDouble("current_price", Double.NaN);
            if (!Double.isFinite(price) || price <= 0) {
                continue;
            }
            double c24 = o.optDouble("price_change_percentage_24h_in_currency", Double.NaN);
            if (!Double.isFinite(c24)) {
                c24 = o.optDouble("price_change_percentage_24h", Double.NaN);
            }
            double c7 = o.optDouble("price_change_percentage_7d_in_currency", Double.NaN);
            if (!Double.isFinite(c24)) c24 = Double.NaN;
            if (!Double.isFinite(c7)) c7 = Double.NaN;
            out[index] = new Quote(Coins.IDS[index], price, c24, c7, readSeries(o),
                    o.optString("image", ""));
        }
        // У всех монет одна метка времени. Сохраняем только полный набор.
        for (int i = 0; i < out.length; i++) {
            if (out[i] == null) {
                throw new JSONException("Missing valid price for " + Coins.IDS[i]);
            }
        }
        return out;
    }

    private static double[] readSeries(JSONObject coin) {
        JSONObject sparkline = coin.optJSONObject("sparkline_in_7d");
        if (sparkline == null) {
            return null;
        }
        JSONArray prices = sparkline.optJSONArray("price");
        if (prices == null || prices.length() < 2) {
            return null;
        }
        int n = prices.length();
        double[] out = new double[n];
        double last = Double.NaN;
        for (int i = 0; i < n; i++) {
            double v = prices.optDouble(i, Double.NaN);
            if (!Double.isFinite(v) || v <= 0) {
                v = last;
            }
            out[i] = v;
            if (!Double.isNaN(v)) {
                last = v;
            }
        }
        // Пропуски в начале заполняем первым известным значением.
        int first = 0;
        while (first < n && Double.isNaN(out[first])) {
            first++;
        }
        if (first == n) {
            return null;
        }
        for (int i = 0; i < first; i++) {
            out[i] = out[first];
        }
        return out;
    }

    // ---- логотипы ----

    private static File logoFile(Context c, String id) {
        return new File(c.getFilesDir(), "logo_" + id + ".png");
    }

    /** Логотип монеты, если он уже скачан, иначе null. */
    static Bitmap logo(Context c, String id) {
        File f = logoFile(c, id);
        if (!f.exists()) {
            return null;
        }
        return BitmapFactory.decodeFile(f.getAbsolutePath());
    }

    private static void downloadLogo(Context c, Quote q) {
        File target = logoFile(c, q.id);
        if (target.exists() || q.imageUrl == null || q.imageUrl.length() == 0) {
            return;
        }
        File tmp = new File(c.getFilesDir(), "logo_" + q.id + ".tmp");
        try {
            byte[] data = httpGet(q.imageUrl, "image/*");
            Bitmap original = BitmapFactory.decodeByteArray(data, 0, data.length);
            if (original == null) {
                return;
            }
            Bitmap small = Bitmap.createScaledBitmap(original, LOGO_PX, LOGO_PX, true);
            FileOutputStream out = new FileOutputStream(tmp);
            try {
                small.compress(Bitmap.CompressFormat.PNG, 100, out);
            } finally {
                out.close();
            }
            if (!tmp.renameTo(target)) {
                tmp.delete();
            }
        } catch (Exception e) {
            // Логотип необязателен: вместо него нарисуем цветной значок.
            tmp.delete();
        }
    }

    // ---- сеть ----

    private static byte[] httpGet(String url, String accept) throws IOException {
        HttpURLConnection con = (HttpURLConnection) new URL(url).openConnection();
        try {
            con.setConnectTimeout(8000);
            con.setReadTimeout(8000);
            con.setRequestProperty("Accept", accept);
            con.setRequestProperty("User-Agent", "CryptoPulseWidget/2.0 (Android)");
            int code = con.getResponseCode();
            if (code != HttpURLConnection.HTTP_OK) {
                throw new IOException("HTTP " + code);
            }
            InputStream in = con.getInputStream();
            try {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                int n;
                while ((n = in.read(buffer)) != -1) {
                    out.write(buffer, 0, n);
                }
                return out.toByteArray();
            } finally {
                in.close();
            }
        } finally {
            con.disconnect();
        }
    }
}
