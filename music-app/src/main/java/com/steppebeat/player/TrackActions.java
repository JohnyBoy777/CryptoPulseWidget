package com.steppebeat.player;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;

import java.util.ArrayList;
import java.util.List;

/** Действия над треками, которые одинаково нужны на разных экранах. */
final class TrackActions {
    static final int REQ_NOTIFICATIONS = 77;

    private TrackActions() {
    }

    /** Запускает воспроизведение списка и один раз просит разрешение на уведомление с кнопками. */
    static void playList(Activity a, List<String> ids, int start) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        PlayerEngine.get(a).playQueue(ids, start);
        askNotificationPermissionOnce(a);
    }

    static void shuffleList(Activity a, List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        PlayerEngine.get(a).shufflePlay(ids);
        askNotificationPermissionOnce(a);
    }

    static void askNotificationPermissionOnce(Activity a) {
        if (Build.VERSION.SDK_INT < 33) {
            return;
        }
        if (a.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
            return;
        }
        SharedPreferences sp = a.getSharedPreferences("ui", Context.MODE_PRIVATE);
        if (sp.getBoolean("asked_notifications", false)) {
            return;
        }
        sp.edit().putBoolean("asked_notifications", true).apply();
        a.requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIFICATIONS);
    }

    static void toggleFavorite(Context c, Track t) {
        Library.get(c).setFavorite(t.id, !t.favorite);
    }

    /**
     * Меню одного трека. collectionId — плейлист (или «избранное»), из которого оно открыто:
     * тогда добавляется пункт «Убрать из плейлиста».
     */
    static void showMenu(final Activity a, final Track t, final String collectionId) {
        final Library lib = Library.get(a);
        final PlayerEngine engine = PlayerEngine.get(a);
        final List<String> one = new ArrayList<>();
        one.add(t.id);
        Ui.Menu menu = new Ui.Menu(a);
        menu.add(R.string.menu_play_next, new Runnable() {
            @Override
            public void run() {
                engine.playNext(t.id);
                Ui.toast(a, a.getString(R.string.toast_play_next));
                askNotificationPermissionOnce(a);
            }
        });
        menu.add(R.string.menu_add_queue, new Runnable() {
            @Override
            public void run() {
                engine.addToQueue(t.id);
                Ui.toast(a, a.getString(R.string.toast_added_queue));
                askNotificationPermissionOnce(a);
            }
        });
        menu.add(R.string.menu_add_playlist, new Runnable() {
            @Override
            public void run() {
                addToPlaylist(a, one, null);
            }
        });
        menu.add(R.string.menu_edit, new Runnable() {
            @Override
            public void run() {
                EditActivity.openTrack(a, t.id);
            }
        });
        if (collectionId != null) {
            final boolean favorites = Playlist.FAVORITES_ID.equals(collectionId);
            menu.add(favorites ? R.string.menu_remove_favorite : R.string.menu_remove_from_playlist, new Runnable() {
                @Override
                public void run() {
                    if (favorites) {
                        lib.setFavorite(t.id, false);
                    } else {
                        lib.removeFromPlaylist(collectionId, one);
                    }
                }
            });
        }
        menu.add(R.string.menu_remove_library, new Runnable() {
            @Override
            public void run() {
                removeFromLibrary(a, one, null);
            }
        });
        menu.show(t.displayTitle());
    }

    /** Окно «Куда добавить»: избранное, существующий плейлист или новый. */
    static void addToPlaylist(final Activity a, final List<String> ids, final Runnable done) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        final Library lib = Library.get(a);
        final List<Playlist> lists = lib.playlists();
        Ui.Menu menu = new Ui.Menu(a);
        menu.add(R.string.new_playlist_item, new Runnable() {
            @Override
            public void run() {
                Ui.askText(a, a.getString(R.string.new_playlist_title), a.getString(R.string.playlist_name_hint), "",
                        a.getString(R.string.create), new Ui.TextCallback() {
                            @Override
                            public void onText(String text) {
                                Playlist p = lib.createPlaylist(text);
                                addTo(a, p.id, p.name, ids, done);
                            }
                        });
            }
        });
        menu.add(R.string.favorites, new Runnable() {
            @Override
            public void run() {
                for (String id : ids) {
                    lib.setFavorite(id, true);
                }
                Ui.toast(a, a.getString(R.string.toast_to_favorites, ids.size()));
                if (done != null) {
                    done.run();
                }
            }
        });
        for (final Playlist p : lists) {
            menu.add(p.name + " · " + Fmt.tracks(p.trackIds.size()), new Runnable() {
                @Override
                public void run() {
                    addTo(a, p.id, p.name, ids, done);
                }
            });
        }
        menu.show(a.getString(R.string.add_to_playlist_title));
    }

    private static void addTo(Activity a, String playlistId, String name, List<String> ids, Runnable done) {
        int n = Library.get(a).addToPlaylist(playlistId, ids);
        if (n == 0) {
            Ui.toast(a, a.getString(R.string.toast_already_in_playlist, name));
        } else {
            Ui.toast(a, a.getString(R.string.toast_added_to_playlist, n, name));
        }
        if (done != null) {
            done.run();
        }
    }

    /** Убирает треки из приложения. Сами файлы на телефоне не трогаются. */
    static void removeFromLibrary(final Activity a, final List<String> ids, final Runnable done) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        final Library lib = Library.get(a);
        String message = ids.size() == 1
                ? a.getString(R.string.remove_one_message)
                : a.getString(R.string.remove_many_message, ids.size());
        Ui.confirm(a, a.getString(R.string.remove_title), message, a.getString(R.string.remove_yes), true, new Runnable() {
            @Override
            public void run() {
                lib.removeTracks(ids);
                if (done != null) {
                    done.run();
                }
            }
        });
    }
}
