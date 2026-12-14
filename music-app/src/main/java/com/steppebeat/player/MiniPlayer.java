package com.steppebeat.player;

import android.app.Activity;
import android.content.Intent;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

/** Узкая полоска внизу экрана: что играет сейчас, пауза и «дальше». Нажатие открывает большой плеер. */
final class MiniPlayer {
    private final Activity activity;
    private final PlayerEngine engine;
    private final Library lib;
    private final ImageLoader images;
    private final View root;
    private final ProgressBar progress;
    private final ImageView cover;
    private final TextView title;
    private final TextView artist;
    private final ImageButton play;
    private final int coverPx;

    MiniPlayer(final Activity a) {
        activity = a;
        engine = PlayerEngine.get(a);
        lib = Library.get(a);
        images = ImageLoader.get(a);
        root = a.findViewById(R.id.mini_player);
        progress = (ProgressBar) a.findViewById(R.id.mini_progress);
        cover = (ImageView) a.findViewById(R.id.mini_cover);
        title = (TextView) a.findViewById(R.id.mini_title);
        artist = (TextView) a.findViewById(R.id.mini_artist);
        play = (ImageButton) a.findViewById(R.id.mini_play);
        coverPx = Ui.dp(a, 44);
        progress.setMax(1000);
        a.findViewById(R.id.mini_body).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                a.startActivity(new Intent(a, PlayerActivity.class));
            }
        });
        play.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                engine.toggle();
            }
        });
        a.findViewById(R.id.mini_next).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                engine.next();
            }
        });
    }

    /** Обновляет всё, кроме бегунка: название, обложку, значок «играть/пауза». */
    void update() {
        Track t = engine.currentTrack();
        if (t == null) {
            root.setVisibility(View.GONE);
            return;
        }
        root.setVisibility(View.VISIBLE);
        title.setText(t.displayTitle());
        artist.setText(t.displayArtist());
        images.load(cover, lib.coverPath(t), t.id, coverPx);
        play.setImageResource(engine.isPlaying() ? R.drawable.ic_pause : R.drawable.ic_play);
        updateProgress();
    }

    void updateProgress() {
        int d = engine.duration();
        progress.setProgress(d > 0 ? (int) (engine.position() * 1000L / d) : 0);
    }
}
