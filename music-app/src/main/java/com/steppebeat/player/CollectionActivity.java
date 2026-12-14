package com.steppebeat.player;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;

import java.util.List;

/** Содержимое плейлиста или «Избранного»: шапка с обложкой и кнопками, ниже список треков. */
public class CollectionActivity extends Activity implements Library.Listener, PlayerEngine.Listener {
    private static final String EXTRA_ID = "id";

    static void open(Activity a, String collectionId) {
        Intent i = new Intent(a, CollectionActivity.class);
        i.putExtra(EXTRA_ID, collectionId);
        a.startActivity(i);
    }

    private Library lib;
    private PlayerEngine engine;
    private ImageLoader images;
    private MiniPlayer mini;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private String id;
    private boolean favorites;

    private ListView list;
    private TrackAdapter adapter;
    private TextView barTitle;
    private View barNormal;
    private View barSelect;
    private View btnMenu;
    private TextView selCount;

    private ImageView headerCover;
    private TextView headerName;
    private TextView headerMeta;
    private TextView headerDesc;
    private View btnPlayAll;
    private View btnShuffleAll;
    private View btnAddTracks;
    private TextView emptyHint;
    private int coverPx;

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            mini.updateProgress();
            handler.postDelayed(this, 500);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_collection);
        lib = Library.get(this);
        engine = PlayerEngine.get(this);
        images = ImageLoader.get(this);
        id = getIntent().getStringExtra(EXTRA_ID);
        favorites = Playlist.FAVORITES_ID.equals(id);
        coverPx = Ui.dp(this, 110);

        list = (ListView) findViewById(R.id.list);
        barTitle = (TextView) findViewById(R.id.bar_title);
        barNormal = findViewById(R.id.bar_normal);
        barSelect = findViewById(R.id.bar_select);
        btnMenu = findViewById(R.id.btn_menu);
        selCount = (TextView) findViewById(R.id.sel_count);

        View header = getLayoutInflater().inflate(R.layout.header_collection, list, false);
        headerCover = (ImageView) header.findViewById(R.id.cover);
        headerName = (TextView) header.findViewById(R.id.name);
        headerMeta = (TextView) header.findViewById(R.id.meta);
        headerDesc = (TextView) header.findViewById(R.id.description);
        btnPlayAll = header.findViewById(R.id.btn_play_all);
        btnShuffleAll = header.findViewById(R.id.btn_shuffle_all);
        btnAddTracks = header.findViewById(R.id.btn_add_tracks);
        emptyHint = (TextView) header.findViewById(R.id.empty_hint);
        list.addHeaderView(header, null, false);

        adapter = new TrackAdapter(this);
        adapter.setCallbacks(new TrackAdapter.Callbacks() {
            @Override
            public void onFavorite(Track t) {
                TrackActions.toggleFavorite(CollectionActivity.this, t);
            }

            @Override
            public void onMore(Track t) {
                TrackActions.showMenu(CollectionActivity.this, t, id);
            }
        });
        list.setAdapter(adapter);
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long rowId) {
                int index = position - list.getHeaderViewsCount();
                if (index < 0 || index >= adapter.getCount()) {
                    return;
                }
                Track t = adapter.getItem(index);
                if (adapter.isSelecting()) {
                    adapter.toggle(t.id);
                    updateSelectionBar();
                } else {
                    TrackActions.playList(CollectionActivity.this, adapter.itemIds(), index);
                }
            }
        });
        list.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long rowId) {
                int index = position - list.getHeaderViewsCount();
                if (index < 0 || index >= adapter.getCount()) {
                    return false;
                }
                if (!adapter.isSelecting()) {
                    enterSelection();
                }
                adapter.select(adapter.getItem(index).id);
                updateSelectionBar();
                return true;
            }
        });

        mini = new MiniPlayer(this);

        click(R.id.btn_back, new Runnable() {
            @Override
            public void run() {
                finish();
            }
        });
        click(R.id.btn_menu, new Runnable() {
            @Override
            public void run() {
                showMenu();
            }
        });
        click(R.id.btn_sel_close, new Runnable() {
            @Override
            public void run() {
                exitSelection();
            }
        });
        click(R.id.btn_sel_playlist, new Runnable() {
            @Override
            public void run() {
                TrackActions.addToPlaylist(CollectionActivity.this, adapter.selectedIds(), new Runnable() {
                    @Override
                    public void run() {
                        exitSelection();
                    }
                });
            }
        });
        click(R.id.btn_sel_cover, new Runnable() {
            @Override
            public void run() {
                List<String> ids = adapter.selectedIds();
                if (!ids.isEmpty()) {
                    EditActivity.openBulkCover(CollectionActivity.this, ids);
                    exitSelection();
                }
            }
        });
        click(R.id.btn_sel_delete, new Runnable() {
            @Override
            public void run() {
                List<String> ids = adapter.selectedIds();
                if (favorites) {
                    for (String trackId : ids) {
                        lib.setFavorite(trackId, false);
                    }
                } else {
                    lib.removeFromPlaylist(id, ids);
                }
                exitSelection();
            }
        });
        btnPlayAll.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                TrackActions.playList(CollectionActivity.this, adapter.itemIds(), 0);
            }
        });
        btnShuffleAll.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                TrackActions.shuffleList(CollectionActivity.this, adapter.itemIds());
            }
        });
        btnAddTracks.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PickTracksActivity.open(CollectionActivity.this, id);
            }
        });
        if (favorites) {
            btnMenu.setVisibility(View.GONE);
            btnAddTracks.setVisibility(View.GONE);
        }
    }

    private void click(int viewId, final Runnable r) {
        findViewById(viewId).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                r.run();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        lib.addListener(this);
        engine.addListener(this);
        if (!reload()) {
            return;
        }
        mini.update();
        handler.removeCallbacks(ticker);
        handler.post(ticker);
    }

    @Override
    protected void onPause() {
        lib.removeListener(this);
        engine.removeListener(this);
        handler.removeCallbacks(ticker);
        super.onPause();
    }

    @SuppressWarnings("deprecation")
    @Override
    public void onBackPressed() {
        if (adapter.isSelecting()) {
            exitSelection();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    public void onLibraryChanged() {
        reload();
    }

    @Override
    public void onEngineChanged() {
        Track t = engine.currentTrack();
        adapter.setPlaying(t == null ? null : t.id, engine.isPlaying());
        mini.update();
    }

    /** Перечитывает содержимое. Возвращает false и закрывает экран, если плейлист удалили. */
    private boolean reload() {
        List<Track> tracks;
        String name;
        String description = "";
        String coverPath;
        if (favorites) {
            tracks = lib.favorites();
            name = getString(R.string.favorites);
            coverPath = lib.coverPathForTracks(tracks);
        } else {
            Playlist p = lib.playlist(id);
            if (p == null) {
                finish();
                return false;
            }
            tracks = lib.playlistTracks(id);
            name = p.name;
            description = p.description == null ? "" : p.description;
            coverPath = lib.coverPath(p);
        }
        adapter.setItems(tracks);
        Track now = engine.currentTrack();
        adapter.setPlaying(now == null ? null : now.id, engine.isPlaying());

        barTitle.setText(name);
        headerName.setText(name);
        long ms = 0;
        for (Track t : tracks) {
            ms += t.durationMs;
        }
        headerMeta.setText(ms > 0 ? Fmt.tracks(tracks.size()) + " · " + Fmt.longTime(ms) : Fmt.tracks(tracks.size()));
        if (description.trim().isEmpty()) {
            headerDesc.setVisibility(View.GONE);
        } else {
            headerDesc.setText(description.trim());
            headerDesc.setVisibility(View.VISIBLE);
        }
        images.load(headerCover, coverPath, id, coverPx);

        boolean empty = tracks.isEmpty();
        btnPlayAll.setEnabled(!empty);
        btnShuffleAll.setEnabled(!empty);
        btnPlayAll.setAlpha(empty ? 0.4f : 1f);
        btnShuffleAll.setAlpha(empty ? 0.4f : 1f);
        emptyHint.setVisibility(empty ? View.VISIBLE : View.GONE);
        emptyHint.setText(favorites ? R.string.favorites_empty : R.string.playlist_empty);
        if (adapter.isSelecting()) {
            updateSelectionBar();
        }
        return true;
    }

    private void showMenu() {
        Ui.Menu menu = new Ui.Menu(this);
        menu.add(R.string.menu_edit_playlist, new Runnable() {
            @Override
            public void run() {
                EditActivity.openPlaylist(CollectionActivity.this, id);
            }
        });
        menu.add(R.string.menu_delete_playlist, new Runnable() {
            @Override
            public void run() {
                Playlist p = lib.playlist(id);
                String name = p == null ? "" : p.name;
                Ui.confirm(CollectionActivity.this, getString(R.string.delete_playlist_title),
                        getString(R.string.delete_playlist_message, name), getString(R.string.delete), true,
                        new Runnable() {
                            @Override
                            public void run() {
                                lib.deletePlaylist(id);
                            }
                        });
            }
        });
        menu.show(null);
    }

    private void enterSelection() {
        adapter.setSelecting(true);
        barNormal.setVisibility(View.GONE);
        barSelect.setVisibility(View.VISIBLE);
        updateSelectionBar();
    }

    private void exitSelection() {
        adapter.setSelecting(false);
        barSelect.setVisibility(View.GONE);
        barNormal.setVisibility(View.VISIBLE);
    }

    private void updateSelectionBar() {
        selCount.setText(getString(R.string.selected_count, adapter.selectedCount()));
    }
}
