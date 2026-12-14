package com.steppebeat.player;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Большой плеер: обложка, перемотка, управление, таймер сна и описание трека. */
public class PlayerActivity extends Activity implements PlayerEngine.Listener, Library.Listener {
    private PlayerEngine engine;
    private Library lib;
    private ImageLoader images;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private View glow;
    private SquareImageView cover;
    private TextView title;
    private TextView artist;
    private ImageButton btnFav;
    private SeekBar seek;
    private TextView pos;
    private TextView dur;
    private ImageButton btnShuffle;
    private ImageButton btnPrev;
    private ImageButton btnPlay;
    private ImageButton btnNext;
    private ImageButton btnRepeat;
    private ImageView sleepIcon;
    private TextView sleepLabel;
    private TextView desc;
    private TextView btnAddDesc;
    private TextView fileInfo;

    private boolean tracking;
    private String shownKey = "";
    private int coverPx;
    private int colorMint;
    private int colorHot;
    private int colorPrimary;
    private int colorSecondary;

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            updateProgress();
            handler.postDelayed(this, 250);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_player);
        engine = PlayerEngine.get(this);
        lib = Library.get(this);
        images = ImageLoader.get(this);

        DisplayMetrics dm = getResources().getDisplayMetrics();
        coverPx = Math.min(dm.widthPixels, 1080);
        colorMint = getColor(R.color.mint);
        colorHot = getColor(R.color.hot);
        colorPrimary = getColor(R.color.text_primary);
        colorSecondary = getColor(R.color.text_secondary);

        glow = findViewById(R.id.glow);
        cover = (SquareImageView) findViewById(R.id.cover);
        title = (TextView) findViewById(R.id.title);
        artist = (TextView) findViewById(R.id.artist);
        btnFav = (ImageButton) findViewById(R.id.btn_fav);
        seek = (SeekBar) findViewById(R.id.seek);
        pos = (TextView) findViewById(R.id.pos);
        dur = (TextView) findViewById(R.id.dur);
        btnShuffle = (ImageButton) findViewById(R.id.btn_shuffle);
        btnPrev = (ImageButton) findViewById(R.id.btn_prev);
        btnPlay = (ImageButton) findViewById(R.id.btn_play);
        btnNext = (ImageButton) findViewById(R.id.btn_next);
        btnRepeat = (ImageButton) findViewById(R.id.btn_repeat);
        sleepIcon = (ImageView) findViewById(R.id.tool_sleep_icon);
        sleepLabel = (TextView) findViewById(R.id.tool_sleep_label);
        desc = (TextView) findViewById(R.id.desc);
        btnAddDesc = (TextView) findViewById(R.id.btn_add_desc);
        fileInfo = (TextView) findViewById(R.id.file_info);

        seek.setMax(1000);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (fromUser) {
                    pos.setText(Fmt.time((long) progress * engine.duration() / 1000L));
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
                tracking = true;
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
                tracking = false;
                engine.seekTo((int) ((long) bar.getProgress() * engine.duration() / 1000L));
            }
        });

        click(R.id.btn_back, new Runnable() {
            @Override
            public void run() {
                close();
            }
        });
        click(R.id.btn_queue, new Runnable() {
            @Override
            public void run() {
                showQueue();
            }
        });
        click(R.id.btn_fav, new Runnable() {
            @Override
            public void run() {
                Track t = engine.currentTrack();
                if (t != null) {
                    TrackActions.toggleFavorite(PlayerActivity.this, t);
                }
            }
        });
        click(R.id.btn_play, new Runnable() {
            @Override
            public void run() {
                engine.toggle();
            }
        });
        click(R.id.btn_next, new Runnable() {
            @Override
            public void run() {
                engine.next();
            }
        });
        click(R.id.btn_prev, new Runnable() {
            @Override
            public void run() {
                engine.previous();
            }
        });
        click(R.id.btn_shuffle, new Runnable() {
            @Override
            public void run() {
                engine.setShuffle(!engine.isShuffle());
            }
        });
        click(R.id.btn_repeat, new Runnable() {
            @Override
            public void run() {
                engine.cycleRepeat();
            }
        });
        click(R.id.tool_sleep, new Runnable() {
            @Override
            public void run() {
                showSleepMenu();
            }
        });
        click(R.id.tool_eq, new Runnable() {
            @Override
            public void run() {
                startActivity(new Intent(PlayerActivity.this, EqualizerActivity.class));
            }
        });
        click(R.id.tool_playlist, new Runnable() {
            @Override
            public void run() {
                Track t = engine.currentTrack();
                if (t != null) {
                    List<String> one = new ArrayList<>();
                    one.add(t.id);
                    TrackActions.addToPlaylist(PlayerActivity.this, one, null);
                }
            }
        });
        Runnable edit = new Runnable() {
            @Override
            public void run() {
                Track t = engine.currentTrack();
                if (t != null) {
                    EditActivity.openTrack(PlayerActivity.this, t.id);
                }
            }
        };
        click(R.id.tool_edit, edit);
        click(R.id.btn_add_desc, edit);
    }

    private void click(int id, final Runnable r) {
        findViewById(id).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                r.run();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        engine.addListener(this);
        lib.addListener(this);
        bind();
        handler.removeCallbacks(ticker);
        handler.post(ticker);
    }

    @Override
    protected void onPause() {
        engine.removeListener(this);
        lib.removeListener(this);
        handler.removeCallbacks(ticker);
        super.onPause();
    }

    @SuppressWarnings("deprecation")
    @Override
    public void onBackPressed() {
        close();
    }

    private void close() {
        if (isTaskRoot()) {
            startActivity(new Intent(this, MainActivity.class));
        }
        finish();
    }

    @Override
    public void onEngineChanged() {
        bind();
    }

    @Override
    public void onLibraryChanged() {
        bind();
    }

    private void bind() {
        Track t = engine.currentTrack();
        if (t == null) {
            close();
            return;
        }
        title.setText(t.displayTitle());
        artist.setText(t.displayArtist());
        btnFav.setImageResource(t.favorite ? R.drawable.ic_fav : R.drawable.ic_fav_border);
        btnFav.setColorFilter(t.favorite ? colorHot : colorPrimary);

        String key = t.id + "|" + t.coverName();
        if (!key.equals(shownKey)) {
            shownKey = key;
            String path = lib.coverPath(t);
            images.load(cover, path, t.id, coverPx);
            setGlow(images.loadNow(path, t.id, 48));
        }

        btnPlay.setImageResource(engine.isPlaying() ? R.drawable.ic_pause : R.drawable.ic_play);
        btnShuffle.setColorFilter(engine.isShuffle() ? colorMint : colorSecondary);
        int repeat = engine.repeatMode();
        btnRepeat.setImageResource(repeat == PlayerEngine.REPEAT_ONE ? R.drawable.ic_repeat_one : R.drawable.ic_repeat);
        btnRepeat.setColorFilter(repeat == PlayerEngine.REPEAT_OFF ? colorSecondary : colorMint);

        String d = t.description == null ? "" : t.description.trim();
        if (d.isEmpty()) {
            desc.setVisibility(View.GONE);
            btnAddDesc.setVisibility(View.VISIBLE);
        } else {
            desc.setText(d);
            desc.setVisibility(View.VISIBLE);
            btnAddDesc.setVisibility(View.GONE);
        }

        StringBuilder info = new StringBuilder();
        if (t.missing) {
            info.append(getString(R.string.file_missing)).append("\n");
        }
        info.append(t.fileName);
        if (t.size > 0) {
            info.append(" · ").append(Fmt.size(t.size));
        }
        if (t.album != null && !t.album.isEmpty()) {
            info.append("\n").append(getString(R.string.album_prefix)).append(" ").append(t.album);
        }
        fileInfo.setText(info.toString());
        updateProgress();
    }

    private void setGlow(android.graphics.Bitmap small) {
        int c = Covers.glowColor(small);
        int top = Color.argb(0x99, Color.red(c), Color.green(c), Color.blue(c));
        int bottom = Color.argb(0, 13, 11, 26);
        glow.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{top, bottom}));
    }

    private void updateProgress() {
        int d = engine.duration();
        int p = engine.position();
        dur.setText(Fmt.time(d));
        if (!tracking) {
            seek.setProgress(d > 0 ? (int) (p * 1000L / d) : 0);
            pos.setText(Fmt.time(p));
        }
        if (engine.isSleepAtTrackEnd()) {
            sleepLabel.setText(R.string.sleep_end_of_track_short);
            sleepLabel.setTextColor(colorMint);
            sleepIcon.setColorFilter(colorMint);
        } else if (engine.isSleepActive()) {
            sleepLabel.setText(Fmt.time(engine.sleepRemainingMs()));
            sleepLabel.setTextColor(colorMint);
            sleepIcon.setColorFilter(colorMint);
        } else {
            sleepLabel.setText(R.string.sleep_timer_short);
            sleepLabel.setTextColor(colorSecondary);
            sleepIcon.setColorFilter(colorSecondary);
        }
    }

    // ------------------------------------------------------------------ таймер сна

    private void showSleepMenu() {
        Ui.Menu menu = new Ui.Menu(this);
        final int[] minutes = {15, 30, 45, 60, 90};
        for (final int m : minutes) {
            menu.add(getString(R.string.sleep_minutes, m), new Runnable() {
                @Override
                public void run() {
                    engine.startSleepTimer(m);
                    Ui.toast(PlayerActivity.this, getString(R.string.sleep_set, m));
                }
            });
        }
        menu.add(R.string.sleep_end_of_track, new Runnable() {
            @Override
            public void run() {
                engine.sleepAtEndOfTrack();
                Ui.toast(PlayerActivity.this, getString(R.string.sleep_set_end));
            }
        });
        if (engine.isSleepActive()) {
            menu.add(R.string.sleep_off, new Runnable() {
                @Override
                public void run() {
                    engine.cancelSleep();
                    Ui.toast(PlayerActivity.this, getString(R.string.sleep_cancelled));
                }
            });
        }
        menu.show(getString(R.string.sleep_title));
    }

    // ------------------------------------------------------------------ очередь

    private void showQueue() {
        List<Track> queue = engine.queueTracks();
        if (queue.isEmpty()) {
            return;
        }
        ListView list = new ListView(this);
        list.setDivider(null);
        TrackAdapter adapter = new TrackAdapter(this);
        adapter.setShowButtons(false);
        adapter.setItems(queue);
        Track now = engine.currentTrack();
        adapter.setPlaying(now == null ? null : now.id, engine.isPlaying());
        list.setAdapter(adapter);
        final AlertDialog dialog = Ui.dialog(this)
                .setTitle(getString(R.string.queue_title, queue.size()))
                .setView(list)
                .setNegativeButton(R.string.close, null)
                .create();
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                engine.jumpTo(position);
                dialog.dismiss();
            }
        });
        dialog.show();
        list.setSelection(Math.max(0, engine.queueIndex() - 2));
    }
}
