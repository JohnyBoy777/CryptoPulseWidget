package com.cryptopulse.widget;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

/** Рисует мини-графики и значки монет картинками для виджета. */
final class ChartPainter {
    private ChartPainter() {
    }

    /** Цвет фона под точкой на конце линии: даёт тонкий зазор между точкой и графиком. */
    private static final int RING = 0xFF121830;

    /**
     * Мини-график: сглаженная линия, мягкая заливка под ней, точка текущей цены на конце
     * и пунктир на уровне цены в начале периода.
     *
     * @param data  значения цены слева направо (может быть null)
     * @param w     ширина картинки в пикселях
     * @param h     высота картинки в пикселях
     * @param dp    плотность экрана, чтобы толщина линий была одинаковой на любых телефонах
     * @param color цвет линии
     */
    static Bitmap sparkline(double[] data, int w, int h, float dp, int color) {
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);

        float left = 8f * dp;
        float right = w - 8f * dp;
        float top = 6f * dp;
        float bottom = h - 6f * dp;

        if (data == null || data.length < 2) {
            Paint dash = new Paint(Paint.ANTI_ALIAS_FLAG);
            dash.setStyle(Paint.Style.STROKE);
            dash.setStrokeWidth(1.5f * dp);
            dash.setColor(0x40FFFFFF);
            dash.setPathEffect(new DashPathEffect(new float[]{4f * dp, 4f * dp}, 0f));
            canvas.drawLine(left, h / 2f, right, h / 2f, dash);
            return bmp;
        }

        int n = data.length;
        double min = data[0];
        double max = data[0];
        for (int i = 1; i < n; i++) {
            if (data[i] < min) {
                min = data[i];
            }
            if (data[i] > max) {
                max = data[i];
            }
        }
        double span = max - min;
        if (span < 1e-12) {
            span = 1.0;
            min -= 0.5;
        }

        float[] xs = new float[n];
        float[] ys = new float[n];
        for (int i = 0; i < n; i++) {
            xs[i] = left + (right - left) * i / (n - 1);
            ys[i] = (float) (bottom - (bottom - top) * ((data[i] - min) / span));
        }

        // Пунктир на уровне цены в начале периода: сразу видно, выше мы или ниже.
        Paint base = new Paint(Paint.ANTI_ALIAS_FLAG);
        base.setStyle(Paint.Style.STROKE);
        base.setStrokeWidth(Math.max(1f, dp));
        base.setColor(0x2EFFFFFF);
        base.setPathEffect(new DashPathEffect(new float[]{3f * dp, 3f * dp}, 0f));
        canvas.drawLine(left, ys[0], right, ys[0], base);

        // Плавная кривая через все точки (кубические кривые Безье).
        Path line = new Path();
        line.moveTo(xs[0], ys[0]);
        for (int i = 0; i < n - 1; i++) {
            int p0 = i == 0 ? 0 : i - 1;
            int p3 = i + 2 < n ? i + 2 : n - 1;
            float c1x = xs[i] + (xs[i + 1] - xs[p0]) / 6f;
            float c1y = clamp(ys[i] + (ys[i + 1] - ys[p0]) / 6f, top, bottom);
            float c2x = xs[i + 1] - (xs[p3] - xs[i]) / 6f;
            float c2y = clamp(ys[i + 1] - (ys[p3] - ys[i]) / 6f, top, bottom);
            line.cubicTo(c1x, c1y, c2x, c2y, xs[i + 1], ys[i + 1]);
        }

        // Заливка под линией.
        Path area = new Path(line);
        area.lineTo(xs[n - 1], h);
        area.lineTo(xs[0], h);
        area.close();
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setStyle(Paint.Style.FILL);
        fill.setShader(new LinearGradient(0f, top, 0f, h,
                withAlpha(color, 0x59), withAlpha(color, 0x00), Shader.TileMode.CLAMP));
        canvas.drawPath(area, fill);

        // Мягкое свечение и сама линия.
        Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        glow.setStyle(Paint.Style.STROKE);
        glow.setStrokeCap(Paint.Cap.ROUND);
        glow.setStrokeJoin(Paint.Join.ROUND);
        glow.setStrokeWidth(5f * dp);
        glow.setColor(withAlpha(color, 0x2E));
        canvas.drawPath(line, glow);

        Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        stroke.setStrokeWidth(2f * dp);
        stroke.setColor(color);
        canvas.drawPath(line, stroke);

        // Точка текущей цены: ореол, зазор и сама точка.
        float ex = xs[n - 1];
        float ey = ys[n - 1];
        Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
        dot.setStyle(Paint.Style.FILL);
        dot.setColor(withAlpha(color, 0x38));
        canvas.drawCircle(ex, ey, 7f * dp, dot);
        dot.setColor(RING);
        canvas.drawCircle(ex, ey, 4.2f * dp, dot);
        dot.setColor(color);
        canvas.drawCircle(ex, ey, 2.8f * dp, dot);

        return bmp;
    }

    /**
     * Сжимает длинный ряд до нужного числа точек, усредняя соседние. Последняя точка
     * остаётся точной, чтобы конец графика совпадал с текущей ценой.
     */
    static double[] resample(double[] data, int target) {
        if (data == null || data.length <= target || target < 2) {
            return data;
        }
        double[] out = new double[target];
        for (int i = 0; i < target; i++) {
            int from = (int) Math.floor(i * (double) data.length / target);
            int to = (int) Math.floor((i + 1) * (double) data.length / target);
            if (to <= from) {
                to = from + 1;
            }
            if (to > data.length) {
                to = data.length;
            }
            double sum = 0;
            for (int k = from; k < to; k++) {
                sum += data[k];
            }
            out[i] = sum / (to - from);
        }
        out[target - 1] = data[data.length - 1];
        return out;
    }

    /** Круглый значок монеты: логотип, а если его нет, то цветной круг с символом. */
    static Bitmap badge(Bitmap logo, String glyph, int brandColor, int size) {
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        if (logo != null) {
            canvas.drawBitmap(logo, new Rect(0, 0, logo.getWidth(), logo.getHeight()),
                    new RectF(0f, 0f, size, size), paint);
            return out;
        }
        paint.setColor(brandColor);
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint);
        paint.setColor(0xFFFFFFFF);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(size * 0.56f);
        Paint.FontMetrics fm = paint.getFontMetrics();
        canvas.drawText(glyph, size / 2f, size / 2f - (fm.ascent + fm.descent) / 2f, paint);
        return out;
    }

    private static float clamp(float v, float lo, float hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    private static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (alpha << 24);
    }
}
