package com.steppebeat.player;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.Log;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Сердце плеера: очередь, перемешивание, повтор, звук, таймер сна.
 * Живёт один на всё приложение, вызывается только из главного потока.
 * Экраны и сервис подписываются на изменения через {@link Listener}.
 */
final class PlayerEngine implements Library.Listener {
    interface Listener {
        void onEngineChanged();
    }

    static final int REPEAT_OFF = 0;
    static final int REPEAT_ALL = 1;
    static final int REPEAT_ONE = 2;

    private static final String TAG = "PlayerEngine";
    private static final String PREFS = "player_state";

    private static PlayerEngine instance;

    static synchronized PlayerEngine get(Context ctx) {
        if (instance == null) {
            instance = new PlayerEngine(ctx.getApplicationContext());
        }
        return instance;
    }

    private final Context app;
    private final Library lib;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final AudioManager audio;
    private final SharedPreferences prefs;
    private final AudioAttributes attrs;
    private final int sessionId;
    private final Random rnd = new Random();
    private final List<Listener> listeners = new ArrayList<>();

    private MediaPlayer mp;
    private boolean prepared;
    private boolean wantPlay;
    private boolean resumeOnFocus;
    private boolean ducked;
    private boolean noisyRegistered;
    private int loadToken;
    private int pendingSeek;
    private int failStreak;
    private AudioFocusRequest focusRequest;

    private final List<String> queue = new ArrayList<>();
    private final List<String> original = new ArrayList<>();
    private int index = -1;
    private boolean shuffle;
    private int repeat = REPEAT_OFF;

    private long sleepEndsAt;
    private boolean sleepAtTrackEnd;
    private float fade = 1f;

    private PlayerEngine(Context app) {
        this.app = app;
        this.lib = Library.get(app);
        this.audio = (AudioManager) app.getSystemService(Context.AUDIO_SERVICE);
        this.prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        this.attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build();
        int sid = audio.generateAudioSessionId();
        this.sessionId = sid > 0 ? sid : 0;
        restore();
        lib.addListener(this);
    }

    // ------------------------------------------------------------------ подписчики

    void addListener(Listener l) {
        if (!listeners.contains(l)) {
            listeners.add(l);
        }
    }

    void removeListener(Listener l) {
        listeners.remove(l);
    }

    private void notifyChanged() {
        for (Listener l : new ArrayList<>(listeners)) {
            l.onEngineChanged();
        }
    }

    // ------------------------------------------------------------------ состояние

    Track currentTrack() {
        if (index < 0 || index >= queue.size()) {
            return null;
        }
        return lib.track(queue.get(index));
    }

    private String currentId() {
        if (index < 0 || index >= queue.size()) {
            return null;
        }
        return queue.get(index);
    }

    boolean hasQueue() {
        return !queue.isEmpty() && index >= 0;
    }

    /** true, если пользователь хочет, чтобы играло (включая короткое ожидание загрузки). */
    boolean isPlaying() {
        return wantPlay;
    }

    boolean isShuffle() {
        return shuffle;
    }

    int repeatMode() {
        return repeat;
    }

    int queueSize() {
        return queue.size();
    }

    int queueIndex() {
        return index;
    }

    int audioSessionId() {
        return sessionId;
    }

    List<Track> queueTracks() {
        List<Track> out = new ArrayList<>(queue.size());
        for (String id : queue) {
            Track t = lib.track(id);
            if (t != null) {
                out.add(t);
            }
        }
        return out;
    }

    int position() {
        if (mp != null && prepared) {
            try {
                return mp.getCurrentPosition();
            } catch (IllegalStateException e) {
                // вернём запомненную позицию
            }
        }
        return pendingSeek;
    }

    int duration() {
        if (mp != null && prepared) {
            try {
                int d = mp.getDuration();
                if (d > 0) {
                    return d;
                }
            } catch (IllegalStateException e) {
                // возьмём из библиотеки
            }
        }
        Track t = currentTrack();
        return t == null ? 0 : (int) t.durationMs;
    }

    // ------------------------------------------------------------------ запуск очереди

    /** Играет список с позиции start. Если включено перемешивание, остальные треки идут вразброс. */
    void playQueue(List<String> ids, int start) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        if (start < 0 || start >= ids.size()) {
            start = 0;
        }
        original.clear();
        original.addAll(ids);
        queue.clear();
        if (shuffle) {
            List<String> rest = new ArrayList<>(ids);
            String first = rest.remove(start);
            Collections.shuffle(rest, rnd);
            queue.add(first);
            queue.addAll(rest);
            index = 0;
        } else {
            queue.addAll(ids);
            index = start;
        }
        failStreak = 0;
        resumeOnFocus = false;
        loadCurrent(true, 0);
    }

    /** Включает перемешивание и играет список с случайного трека. */
    void shufflePlay(List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        shuffle = true;
        playQueue(ids, rnd.nextInt(ids.size()));
    }

    void playNext(String id) {
        if (!hasQueue()) {
            List<String> one = new ArrayList<>();
            one.add(id);
            playQueue(one, 0);
            return;
        }
        queue.add(index + 1, id);
        int oi = original.indexOf(currentId());
        original.add(oi >= 0 ? oi + 1 : original.size(), id);
        persist();
        notifyChanged();
    }

    void addToQueue(String id) {
        if (!hasQueue()) {
            List<String> one = new ArrayList<>();
            one.add(id);
            playQueue(one, 0);
            return;
        }
        queue.add(id);
        original.add(id);
        persist();
        notifyChanged();
    }

    void jumpTo(int i) {
        if (i < 0 || i >= queue.size()) {
            return;
        }
        index = i;
        failStreak = 0;
        loadCurrent(true, 0);
    }

    // ------------------------------------------------------------------ управление

    void toggle() {
        if (wantPlay) {
            pause();
        } else {
            play();
        }
    }

    void play() {
        if (!hasQueue()) {
            return;
        }
        resumeOnFocus = false;
        if (mp == null) {
            loadCurrent(true, pendingSeek);
            return;
        }
        wantPlay = true;
        if (prepared) {
            startPlayback();
        } else {
            notifyChanged();
        }
    }

    void pause() {
        pauseInternal(true);
    }

    /** Полная остановка из уведомления: пауза и снятие звукового фокуса, очередь остаётся. */
    void stopPlayback() {
        pauseInternal(true);
    }

    void next() {
        advance(true, true);
    }

    void previous() {
        if (!hasQueue()) {
            return;
        }
        if (position() > 3000) {
            seekTo(0);
            return;
        }
        index = index - 1;
        if (index < 0) {
            index = queue.size() - 1;
        }
        failStreak = 0;
        loadCurrent(true, 0);
    }

    void seekTo(int ms) {
        if (mp != null && prepared) {
            try {
                mp.seekTo(ms);
            } catch (IllegalStateException e) {
                pendingSeek = ms;
            }
        } else {
            pendingSeek = ms;
        }
        notifyChanged();
    }

    void setShuffle(boolean on) {
        if (shuffle == on) {
            return;
        }
        shuffle = on;
        String cur = currentId();
        if (!queue.isEmpty()) {
            if (on) {
                List<String> rest = new ArrayList<>(queue);
                if (cur != null) {
                    rest.remove(cur);
                }
                Collections.shuffle(rest, rnd);
                queue.clear();
                if (cur != null) {
                    queue.add(cur);
                    index = 0;
                } else {
                    index = -1;
                }
                queue.addAll(rest);
            } else {
                queue.clear();
                queue.addAll(original);
                index = cur == null ? -1 : queue.indexOf(cur);
                if (index < 0 && !queue.isEmpty()) {
                    index = 0;
                }
            }
        }
        persist();
        notifyChanged();
    }

    void setRepeat(int mode) {
        repeat = mode;
        applyLooping();
        persist();
        notifyChanged();
    }

    void cycleRepeat() {
        setRepeat((repeat + 1) % 3);
    }

    // ------------------------------------------------------------------ загрузка трека

    private void releasePlayer() {
        MediaPlayer p = mp;
        mp = null;
        prepared = false;
        loadToken++;
        if (p != null) {
            try {
                p.setOnPreparedListener(null);
                p.setOnCompletionListener(null);
                p.setOnErrorListener(null);
                p.release();
            } catch (Exception e) {
                // уже освобождён
            }
        }
    }

    private void loadCurrent(boolean autoStart, int seekMs) {
        releasePlayer();
        wantPlay = autoStart;
        pendingSeek = seekMs;
        final Track t = currentTrack();
        if (t == null) {
            wantPlay = false;
            notifyChanged();
            return;
        }
        if (autoStart) {
            PlaybackService.start(app);
        } else {
            abandonFocus();
            unregisterNoisy();
        }
        final int token = ++loadToken;
        MediaPlayer p = new MediaPlayer();
        mp = p;
        try {
            if (sessionId > 0) {
                p.setAudioSessionId(sessionId);
            }
            p.setAudioAttributes(attrs);
            p.setWakeMode(app, PowerManager.PARTIAL_WAKE_LOCK);
            p.setDataSource(app, Uri.parse(t.uri));
            p.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override
                public void onPrepared(MediaPlayer player) {
                    onPlayerPrepared(token);
                }
            });
            p.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override
                public void onCompletion(MediaPlayer player) {
                    onPlayerCompleted(token);
                }
            });
            p.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override
                public boolean onError(MediaPlayer player, int what, int extra) {
                    Log.w(TAG, "player error " + what + "/" + extra);
                    onPlayerFailed(token);
                    return true;
                }
            });
            p.prepareAsync();
        } catch (Exception e) {
            Log.w(TAG, "cannot open " + t.uri, e);
            onPlayerFailed(token);
            return;
        }
        persist();
        notifyChanged();
    }

    private void onPlayerPrepared(int token) {
        if (token != loadToken || mp == null) {
            return;
        }
        prepared = true;
        failStreak = 0;
        Track t = currentTrack();
        if (t != null) {
            if (t.missing) {
                lib.setMissing(t.id, false);
            }
            if (t.durationMs <= 0) {
                try {
                    lib.setDuration(t.id, mp.getDuration());
                } catch (IllegalStateException ignored) {
                    // ничего
                }
            }
        }
        try {
            if (pendingSeek > 0) {
                mp.seekTo(pendingSeek);
            }
            pendingSeek = 0;
        } catch (IllegalStateException ignored) {
            pendingSeek = 0;
        }
        applyLooping();
        applyVolume();
        if (wantPlay) {
            startPlayback();
        } else {
            notifyChanged();
        }
    }

    private void onPlayerCompleted(int token) {
        if (token != loadToken) {
            return;
        }
        Track t = currentTrack();
        if (t != null) {
            lib.markPlayed(t.id);
        }
        if (sleepAtTrackEnd) {
            sleepAtTrackEnd = false;
            sleepEndsAt = 0;
            advance(false, false);
            return;
        }
        advance(false, true);
    }

    private void onPlayerFailed(int token) {
        if (token != loadToken) {
            return;
        }
        Track t = currentTrack();
        boolean wasPlaying = wantPlay;
        releasePlayer();
        if (t != null) {
            lib.setMissing(t.id, true);
            Toast.makeText(app, "Не удалось открыть: " + t.displayTitle(), Toast.LENGTH_SHORT).show();
        }
        failStreak++;
        if (!wasPlaying || failStreak >= Math.min(Math.max(queue.size(), 1), 5)) {
            wantPlay = false;
            unregisterNoisy();
            notifyChanged();
            return;
        }
        advance(false, true);
    }

    private void advance(boolean fromUser, boolean autoStart) {
        if (queue.isEmpty()) {
            return;
        }
        int n = index + 1;
        if (n >= queue.size()) {
            if (repeat == REPEAT_ALL || fromUser) {
                if (shuffle && queue.size() > 1) {
                    String last = queue.get(queue.size() - 1);
                    Collections.shuffle(queue, rnd);
                    if (queue.get(0).equals(last)) {
                        Collections.swap(queue, 0, 1 + rnd.nextInt(queue.size() - 1));
                    }
                }
                n = 0;
            } else {
                // Дошли до конца очереди: показываем первый трек и ждём.
                index = 0;
                loadCurrent(false, 0);
                return;
            }
        }
        index = n;
        if (fromUser) {
            failStreak = 0;
        }
        loadCurrent(autoStart, 0);
    }

    // ------------------------------------------------------------------ звук

    private void startPlayback() {
        if (mp == null || !prepared) {
            wantPlay = true;
            return;
        }
        if (!requestFocus()) {
            wantPlay = false;
            notifyChanged();
            return;
        }
        try {
            applyVolume();
            mp.start();
        } catch (IllegalStateException e) {
            Log.w(TAG, "start failed", e);
            onPlayerFailed(loadToken);
            return;
        }
        wantPlay = true;
        registerNoisy();
        scheduleTick();
        PlaybackService.start(app);
        notifyChanged();
    }

    private void pauseInternal(boolean abandon) {
        wantPlay = false;
        resumeOnFocus = false;
        if (mp != null && prepared) {
            try {
                if (mp.isPlaying()) {
                    mp.pause();
                }
            } catch (IllegalStateException e) {
                // уже на паузе
            }
        }
        unregisterNoisy();
        main.removeCallbacks(tick);
        if (abandon) {
            abandonFocus();
        }
        persist();
        notifyChanged();
    }

    private void applyLooping() {
        if (mp != null && prepared) {
            try {
                mp.setLooping(repeat == REPEAT_ONE);
            } catch (IllegalStateException ignored) {
                // ничего
            }
        }
    }

    private void applyVolume() {
        if (mp != null && prepared) {
            float v = (ducked ? 0.25f : 1f) * fade;
            try {
                mp.setVolume(v, v);
            } catch (IllegalStateException ignored) {
                // ничего
            }
        }
    }

    private boolean requestFocus() {
        if (focusRequest == null) {
            focusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(attrs)
                    .setOnAudioFocusChangeListener(focusListener, main)
                    .build();
        }
        return audio.requestAudioFocus(focusRequest) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
    }

    private void abandonFocus() {
        if (focusRequest != null) {
            audio.abandonAudioFocusRequest(focusRequest);
        }
        ducked = false;
    }

    private final AudioManager.OnAudioFocusChangeListener focusListener = new AudioManager.OnAudioFocusChangeListener() {
        @Override
        public void onAudioFocusChange(int change) {
            switch (change) {
                case AudioManager.AUDIOFOCUS_GAIN:
                    ducked = false;
                    applyVolume();
                    if (resumeOnFocus && mp != null && prepared) {
                        resumeOnFocus = false;
                        startPlayback();
                    }
                    break;
                case AudioManager.AUDIOFOCUS_LOSS:
                    pauseInternal(false);
                    break;
                case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT:
                    if (wantPlay) {
                        pauseInternal(false);
                        resumeOnFocus = true;
                    }
                    break;
                case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK:
                    ducked = true;
                    applyVolume();
                    break;
                default:
                    break;
            }
        }
    };

    private final BroadcastReceiver noisyReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (AudioManager.ACTION_AUDIO_BECOMING_NOISY.equals(intent.getAction())) {
                pause();
            }
        }
    };

    private void registerNoisy() {
        if (!noisyRegistered) {
            app.registerReceiver(noisyReceiver, new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY));
            noisyRegistered = true;
        }
    }

    private void unregisterNoisy() {
        if (noisyRegistered) {
            try {
                app.unregisterReceiver(noisyReceiver);
            } catch (IllegalArgumentException ignored) {
                // уже снят
            }
            noisyRegistered = false;
        }
    }

    // ------------------------------------------------------------------ таймер сна

    void startSleepTimer(int minutes) {
        cancelSleep();
        long ms = minutes * 60000L;
        sleepEndsAt = SystemClock.elapsedRealtime() + ms;
        main.postDelayed(sleepFire, ms);
        notifyChanged();
    }

    void sleepAtEndOfTrack() {
        cancelSleep();
        sleepAtTrackEnd = true;
        notifyChanged();
    }

    void cancelSleep() {
        main.removeCallbacks(sleepFire);
        main.removeCallbacks(fadeStep);
        sleepEndsAt = 0;
        sleepAtTrackEnd = false;
        fade = 1f;
        applyVolume();
        notifyChanged();
    }

    boolean isSleepActive() {
        return sleepEndsAt != 0 || sleepAtTrackEnd;
    }

    boolean isSleepAtTrackEnd() {
        return sleepAtTrackEnd;
    }

    long sleepRemainingMs() {
        if (sleepEndsAt == 0) {
            return 0;
        }
        return Math.max(0L, sleepEndsAt - SystemClock.elapsedRealtime());
    }

    private final Runnable sleepFire = new Runnable() {
        @Override
        public void run() {
            if (!wantPlay) {
                sleepEndsAt = 0;
                notifyChanged();
                return;
            }
            fade = 1f;
            main.post(fadeStep);
        }
    };

    private final Runnable fadeStep = new Runnable() {
        @Override
        public void run() {
            fade -= 0.06f;
            if (fade <= 0f) {
                pause();
                fade = 1f;
                sleepEndsAt = 0;
                applyVolume();
                notifyChanged();
                return;
            }
            applyVolume();
            main.postDelayed(this, 150);
        }
    };

    // ------------------------------------------------------------------ сохранение состояния

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (wantPlay) {
                persist();
                main.postDelayed(this, 15000);
            }
        }
    };

    private void scheduleTick() {
        main.removeCallbacks(tick);
        main.postDelayed(tick, 15000);
    }

    void persist() {
        prefs.edit()
                .putString("queue", TextUtils.join(",", queue))
                .putString("original", TextUtils.join(",", original))
                .putString("current", currentId() == null ? "" : currentId())
                .putInt("pos", position())
                .putBoolean("shuffle", shuffle)
                .putInt("repeat", repeat)
                .apply();
    }

    private void restore() {
        shuffle = prefs.getBoolean("shuffle", false);
        repeat = prefs.getInt("repeat", REPEAT_OFF);
        for (String id : TextUtils.split(prefs.getString("queue", ""), ",")) {
            if (lib.track(id) != null) {
                queue.add(id);
            }
        }
        for (String id : TextUtils.split(prefs.getString("original", ""), ",")) {
            if (lib.track(id) != null) {
                original.add(id);
            }
        }
        if (original.isEmpty()) {
            original.addAll(queue);
        }
        String cur = prefs.getString("current", "");
        index = queue.isEmpty() ? -1 : Math.max(0, queue.indexOf(cur));
        pendingSeek = prefs.getInt("pos", 0);
    }

    // ------------------------------------------------------------------ изменения библиотеки

    @Override
    public void onLibraryChanged() {
        pruneQueue();
        notifyChanged();
    }

    /** Если трек удалили из библиотеки, убираем его и из очереди. */
    private void pruneQueue() {
        int oldIndex = index;
        List<String> kept = new ArrayList<>(queue.size());
        int keptBefore = 0;
        int newIndex = -1;
        boolean currentGone = false;
        boolean any = false;
        for (int i = 0; i < queue.size(); i++) {
            String id = queue.get(i);
            if (lib.track(id) != null) {
                if (i == oldIndex) {
                    newIndex = kept.size();
                }
                if (i < oldIndex) {
                    keptBefore++;
                }
                kept.add(id);
            } else {
                any = true;
                if (i == oldIndex) {
                    currentGone = true;
                }
            }
        }
        if (!any) {
            return;
        }
        for (Iterator<String> it = original.iterator(); it.hasNext(); ) {
            if (lib.track(it.next()) == null) {
                it.remove();
            }
        }
        queue.clear();
        queue.addAll(kept);
        if (!currentGone) {
            index = newIndex;
            persist();
            return;
        }
        boolean was = wantPlay;
        releasePlayer();
        wantPlay = false;
        pendingSeek = 0;
        if (queue.isEmpty()) {
            index = -1;
            abandonFocus();
            unregisterNoisy();
            persist();
            return;
        }
        index = keptBefore >= queue.size() ? 0 : keptBefore;
        loadCurrent(was, 0);
    }
}
