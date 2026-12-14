package com.steppebeat.player;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Простая загрузка обложек: фоновое чтение, кэш в памяти, заглушка пока грузится. */
final class ImageLoader {
    private static ImageLoader instance;

    static synchronized ImageLoader get(Context ctx) {
        if (instance == null) {
            instance = new ImageLoader(ctx.getApplicationContext());
        }
        return instance;
    }

    private final Context app;
    private final LruCache<String, Bitmap> cache;
    private final ExecutorService pool = Executors.newFixedThreadPool(2);
    private final Handler main = new Handler(Looper.getMainLooper());

    private ImageLoader(Context app) {
        this.app = app;
        int max = (int) (Runtime.getRuntime().maxMemory() / 8);
        cache = new LruCache<String, Bitmap>(max) {
            @Override
            protected int sizeOf(String key, Bitmap value) {
                return value.getByteCount();
            }
        };
    }

    private Bitmap placeholder(String seed, int px) {
        String key = "ph|" + seed + "|" + px;
        Bitmap b = cache.get(key);
        if (b == null) {
            b = Covers.placeholder(app, seed, px);
            cache.put(key, b);
        }
        return b;
    }

    /**
     * Показывает картинку из файла path. Если path пустой или файл не читается,
     * остаётся цветная заглушка, цвет которой зависит от seed.
     */
    void load(final ImageView view, final String path, final String seed, final int px) {
        if (path == null) {
            view.setTag(R.id.tag_img, "ph|" + seed + "|" + px);
            view.setImageBitmap(placeholder(seed, px));
            return;
        }
        final String key = path + "|" + px;
        view.setTag(R.id.tag_img, key);
        Bitmap hit = cache.get(key);
        if (hit != null) {
            view.setImageBitmap(hit);
            return;
        }
        view.setImageBitmap(placeholder(seed, px));
        pool.execute(new Runnable() {
            @Override
            public void run() {
                if (!key.equals(view.getTag(R.id.tag_img))) {
                    return;
                }
                final Bitmap b = Covers.decodeFile(path, px);
                if (b == null) {
                    return;
                }
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        cache.put(key, b);
                        if (key.equals(view.getTag(R.id.tag_img))) {
                            view.setImageBitmap(b);
                        }
                    }
                });
            }
        });
    }

    /** Сразу возвращает готовую картинку (для уведомления и экрана блокировки). */
    Bitmap loadNow(String path, String seed, int px) {
        if (path != null) {
            String key = path + "|" + px;
            Bitmap hit = cache.get(key);
            if (hit != null) {
                return hit;
            }
            Bitmap b = Covers.decodeFile(path, px);
            if (b != null) {
                cache.put(key, b);
                return b;
            }
        }
        return placeholder(seed, px);
    }
}
