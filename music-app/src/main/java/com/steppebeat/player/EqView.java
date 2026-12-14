package com.steppebeat.player;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;

/** Маленький «эквалайзер» из трёх полосок: прыгает, пока трек играет. */
public class EqView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private boolean playing;

    public EqView(Context context) {
        super(context);
        init();
    }

    public EqView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public EqView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        paint.setColor(0xFF2EE6C8);
    }

    void setPlaying(boolean playing) {
        if (this.playing != playing) {
            this.playing = playing;
            invalidate();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        float barW = w / 5f;
        float t = SystemClock.uptimeMillis() / 1000f;
        float[] speed = {7.1f, 5.3f, 8.9f};
        float[] phase = {0f, 1.7f, 3.1f};
        float[] still = {0.45f, 0.85f, 0.6f};
        for (int i = 0; i < 3; i++) {
            float k;
            if (playing) {
                k = 0.25f + 0.75f * Math.abs((float) Math.sin(t * speed[i] / 2f + phase[i]));
            } else {
                k = still[i];
            }
            float left = barW * (i * 2);
            rect.set(left, h * (1f - k), left + barW, h);
            canvas.drawRoundRect(rect, barW / 2f, barW / 2f, paint);
        }
        if (playing) {
            postInvalidateOnAnimation();
        }
    }
}
