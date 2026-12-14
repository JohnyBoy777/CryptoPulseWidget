package com.steppebeat.player;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.drawable.Icon;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.IBinder;
import android.os.SystemClock;

/**
 * Держит музыку живой, когда экран выключен или приложение свёрнуто:
 * показывает уведомление с кнопками и подключает кнопки наушников и экран блокировки.
 * Сама музыка играет в {@link PlayerEngine}, а сервис только следит за ним.
 */
public class PlaybackService extends Service implements PlayerEngine.Listener {
    static final String ACTION_TOGGLE = "com.steppebeat.player.action.TOGGLE";
    static final String ACTION_NEXT = "com.steppebeat.player.action.NEXT";
    static final String ACTION_PREV = "com.steppebeat.player.action.PREV";
    static final String ACTION_STOP = "com.steppebeat.player.action.STOP";

    private static final String CHANNEL_ID = "playback";
    private static final int NOTIFICATION_ID = 7;

    static void start(Context ctx) {
        try {
            ctx.startService(new Intent(ctx, PlaybackService.class));
        } catch (RuntimeException e) {
            // Система не разрешила запуск из фона: музыка продолжит играть, пока жив процесс.
        }
    }

    private PlayerEngine engine;
    private Library lib;
    private MediaSession session;
    private NotificationManager nm;
    private boolean foreground;
    private Bitmap artCache;
    private String artKey = "";

    @Override
    public void onCreate() {
        super.onCreate();
        engine = PlayerEngine.get(this);
        lib = Library.get(this);
        SoundFx.get(this).attach(engine.audioSessionId());
        nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        NotificationChannel channel = new NotificationChannel(CHANNEL_ID, "Воспроизведение", NotificationManager.IMPORTANCE_LOW);
        channel.setShowBadge(false);
        nm.createNotificationChannel(channel);

        session = new MediaSession(this, "StepBeat");
        session.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS | MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS);
        session.setCallback(new MediaSession.Callback() {
            @Override
            public void onPlay() {
                engine.play();
            }

            @Override
            public void onPause() {
                engine.pause();
            }

            @Override
            public void onSkipToNext() {
                engine.next();
            }

            @Override
            public void onSkipToPrevious() {
                engine.previous();
            }

            @Override
            public void onSeekTo(long pos) {
                engine.seekTo((int) pos);
            }

            @Override
            public void onStop() {
                engine.stopPlayback();
            }
        });
        session.setActive(true);
        engine.addListener(this);
        refresh();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? null : intent.getAction();
        if (ACTION_TOGGLE.equals(action)) {
            engine.toggle();
        } else if (ACTION_NEXT.equals(action)) {
            engine.next();
        } else if (ACTION_PREV.equals(action)) {
            engine.previous();
        } else if (ACTION_STOP.equals(action)) {
            engine.stopPlayback();
            shutdown();
            return START_NOT_STICKY;
        }
        refresh();
        return START_NOT_STICKY;
    }

    @Override
    public void onEngineChanged() {
        refresh();
    }

    @Override
    public void onTaskRemoved(Intent rootIntent) {
        super.onTaskRemoved(rootIntent);
        if (!engine.isPlaying()) {
            shutdown();
        }
    }

    @Override
    public void onDestroy() {
        engine.removeListener(this);
        if (session != null) {
            session.setActive(false);
            session.release();
            session = null;
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void shutdown() {
        foreground = false;
        stopForeground(Service.STOP_FOREGROUND_REMOVE);
        nm.cancel(NOTIFICATION_ID);
        stopSelf();
    }

    private void refresh() {
        if (session == null) {
            return;
        }
        Track t = engine.currentTrack();
        if (t == null) {
            shutdown();
            return;
        }
        updateSession(t);
        Notification n = buildNotification(t);
        if (engine.isPlaying()) {
            if (!foreground) {
                try {
                    if (Build.VERSION.SDK_INT >= 29) {
                        startForeground(NOTIFICATION_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
                    } else {
                        startForeground(NOTIFICATION_ID, n);
                    }
                    foreground = true;
                } catch (RuntimeException e) {
                    nm.notify(NOTIFICATION_ID, n);
                }
            } else {
                nm.notify(NOTIFICATION_ID, n);
            }
        } else {
            if (foreground) {
                stopForeground(Service.STOP_FOREGROUND_DETACH);
                foreground = false;
            }
            nm.notify(NOTIFICATION_ID, n);
        }
    }

    private Bitmap artFor(Track t) {
        String key = t.id + "|" + t.coverName();
        if (artCache == null || !key.equals(artKey)) {
            artCache = ImageLoader.get(this).loadNow(lib.coverPath(t), t.id, 384);
            artKey = key;
        }
        return artCache;
    }

    private void updateSession(Track t) {
        boolean playing = engine.isPlaying();
        session.setMetadata(new MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, t.displayTitle())
                .putString(MediaMetadata.METADATA_KEY_ARTIST, t.hasArtist() ? t.artist : "")
                .putString(MediaMetadata.METADATA_KEY_ALBUM, t.album)
                .putLong(MediaMetadata.METADATA_KEY_DURATION, engine.duration())
                .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, artFor(t))
                .build());
        long actions = PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE
                | PlaybackState.ACTION_SKIP_TO_NEXT | PlaybackState.ACTION_SKIP_TO_PREVIOUS
                | PlaybackState.ACTION_SEEK_TO | PlaybackState.ACTION_STOP;
        session.setPlaybackState(new PlaybackState.Builder()
                .setActions(actions)
                .setState(playing ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED,
                        engine.position(), playing ? 1f : 0f, SystemClock.elapsedRealtime())
                .build());
    }

    private PendingIntent servicePi(String action, int request) {
        Intent i = new Intent(this, PlaybackService.class).setAction(action);
        return PendingIntent.getService(this, request, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private Notification.Action action(int icon, String title, String action, int request) {
        return new Notification.Action.Builder(Icon.createWithResource(this, icon), title, servicePi(action, request)).build();
    }

    private Notification buildNotification(Track t) {
        boolean playing = engine.isPlaying();
        Intent open = new Intent(this, PlayerActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent content = PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_music)
                .setContentTitle(t.displayTitle())
                .setContentText(t.displayArtist())
                .setLargeIcon(artFor(t))
                .setContentIntent(content)
                .setDeleteIntent(servicePi(ACTION_STOP, 5))
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setOngoing(playing)
                .setCategory(Notification.CATEGORY_TRANSPORT)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .addAction(action(R.drawable.ic_prev, "Назад", ACTION_PREV, 1))
                .addAction(action(playing ? R.drawable.ic_pause : R.drawable.ic_play, playing ? "Пауза" : "Играть", ACTION_TOGGLE, 2))
                .addAction(action(R.drawable.ic_next, "Дальше", ACTION_NEXT, 3))
                .addAction(action(R.drawable.ic_close, "Закрыть", ACTION_STOP, 4))
                .setStyle(new Notification.MediaStyle()
                        .setMediaSession(session.getSessionToken())
                        .setShowActionsInCompactView(0, 1, 2))
                .build();
    }
}
