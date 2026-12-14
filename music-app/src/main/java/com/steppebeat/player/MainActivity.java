package com.steppebeat.player;

import android.Manifest;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.Collator;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Главный экран: треки, плейлисты и раздел «Ещё», сверху поиск, внизу мини-плеер. */
public class MainActivity extends Activity implements Library.Listener, PlayerEngine.Listener, Importer.Listener {
    private static final int REQ_FILES = 11;
    private static final int REQ_FOLDER = 12;
    private static final int REQ_AUDIO = 13;
    private static final int REQ_BACKUP_SAVE = 14;
    private static final int REQ_BACKUP_LOAD = 15;

    private static final int SORT_TITLE = 0;
    private static final int SORT_ARTIST = 1;
    private static final int SORT_RECENT = 2;
    private static final int SORT_LONGEST = 3;

    private static final class PlaylistRow {
        String id;
        String name;
        String info;
        String cover;
    }

    private Library lib;
    private PlayerEngine engine;
    private Importer importer;
    private ImageLoader images;
    private SharedPreferences prefs;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private TrackAdapter trackAdapter;
    private PlaylistAdapter playlistAdapter;

    private int tab;
    private int sort;
    private String query = "";

    private TextView barTitle;
    private View barNormal;
    private View barSearch;
    private View barSelect;
    private View btnSearch;
    private EditText searchInput;
    private TextView selCount;
    private View importBanner;
    private TextView importText;
    private ProgressBar importProgress;
    private View pageTracks;
    private View pagePlaylists;
    private View pageMore;
    private TextView trackSummary;
    private TextView btnSort;
    private ListView listTracks;
    private ListView listPlaylists;
    private View emptyState;
    private View emptyButtons;
    private TextView emptyTitle;
    private TextView emptyText;
    private LinearLayout moreContainer;
    private MiniPlayer mini;
    private final ImageView[] tabIcons = new ImageView[3];
    private final TextView[] tabLabels = new TextView[3];

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            mini.updateProgress();
            handler.postDelayed(this, 500);
        }
    };

    private final Runnable actPickFiles = new Runnable() {
        @Override
        public void run() {
            pickFiles();
        }
    };
    private final Runnable actPickFolder = new Runnable() {
        @Override
        public void run() {
            pickFolder();
        }
    };
    private final Runnable actScan = new Runnable() {
        @Override
        public void run() {
            scanDevice();
        }
    };

    // ------------------------------------------------------------------ создание

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        lib = Library.get(this);
        engine = PlayerEngine.get(this);
        importer = Importer.get(this);
        images = ImageLoader.get(this);
        prefs = getSharedPreferences("ui", MODE_PRIVATE);
        sort = prefs.getInt("sort", SORT_TITLE);

        bindViews();
        setupBars();
        setupTracks();
        setupPlaylists();
        setupTabs();
        mini = new MiniPlayer(this);
        selectTab(0);
        refreshAll();
        lib.checkAvailability();
        showCrashReportIfAny();
    }

    /** Если прошлый запуск закончился вылетом, показываем причину, чтобы её можно было скопировать. */
    private void showCrashReportIfAny() {
        final String report = CrashLog.read(this);
        if (report == null) {
            return;
        }
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(this, 20), Ui.dp(this, 4), Ui.dp(this, 20), 0);
        TextView hint = new TextView(this);
        hint.setText(R.string.crash_hint);
        hint.setTextColor(getColor(R.color.text_primary));
        hint.setTextSize(14);
        box.addView(hint);
        TextView body = new TextView(this);
        body.setText(report);
        body.setTextColor(getColor(R.color.text_secondary));
        body.setTextSize(11);
        body.setTextIsSelectable(true);
        body.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 8));
        box.addView(body);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        Ui.dialog(this)
                .setTitle(R.string.crash_title)
                .setView(scroll)
                .setPositiveButton(R.string.crash_copy, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                        if (cm != null) {
                            cm.setPrimaryClip(ClipData.newPlainText("crash", report));
                        }
                        Ui.toast(MainActivity.this, getString(R.string.crash_copied));
                    }
                })
                .setNegativeButton(R.string.close, null)
                .setOnDismissListener(new DialogInterface.OnDismissListener() {
                    @Override
                    public void onDismiss(DialogInterface dialog) {
                        CrashLog.clear(MainActivity.this);
                    }
                })
                .show();
    }

    private void click(int id, final Runnable r) {
        findViewById(id).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                r.run();
            }
        });
    }

    private void bindViews() {
        barTitle = (TextView) findViewById(R.id.bar_title);
        barNormal = findViewById(R.id.bar_normal);
        barSearch = findViewById(R.id.bar_search);
        barSelect = findViewById(R.id.bar_select);
        btnSearch = findViewById(R.id.btn_search);
        searchInput = (EditText) findViewById(R.id.search_input);
        selCount = (TextView) findViewById(R.id.sel_count);
        importBanner = findViewById(R.id.import_banner);
        importText = (TextView) findViewById(R.id.import_text);
        importProgress = (ProgressBar) findViewById(R.id.import_progress);
        pageTracks = findViewById(R.id.page_tracks);
        pagePlaylists = findViewById(R.id.page_playlists);
        pageMore = findViewById(R.id.page_more);
        trackSummary = (TextView) findViewById(R.id.track_summary);
        btnSort = (TextView) findViewById(R.id.btn_sort);
        listTracks = (ListView) findViewById(R.id.list_tracks);
        listPlaylists = (ListView) findViewById(R.id.list_playlists);
        emptyState = findViewById(R.id.empty_state);
        emptyButtons = findViewById(R.id.empty_buttons);
        emptyTitle = (TextView) findViewById(R.id.empty_title);
        emptyText = (TextView) findViewById(R.id.empty_text);
        moreContainer = (LinearLayout) findViewById(R.id.more_container);
        tabIcons[0] = (ImageView) findViewById(R.id.tab_tracks_icon);
        tabIcons[1] = (ImageView) findViewById(R.id.tab_playlists_icon);
        tabIcons[2] = (ImageView) findViewById(R.id.tab_more_icon);
        tabLabels[0] = (TextView) findViewById(R.id.tab_tracks_label);
        tabLabels[1] = (TextView) findViewById(R.id.tab_playlists_label);
        tabLabels[2] = (TextView) findViewById(R.id.tab_more_label);
    }

    private void setupBars() {
        click(R.id.btn_search, new Runnable() {
            @Override
            public void run() {
                openSearch();
            }
        });
        click(R.id.btn_search_back, new Runnable() {
            @Override
            public void run() {
                closeSearch();
            }
        });
        click(R.id.btn_add, new Runnable() {
            @Override
            public void run() {
                showAddMenu();
            }
        });
        click(R.id.btn_menu, new Runnable() {
            @Override
            public void run() {
                showTopMenu();
            }
        });
        click(R.id.btn_sel_close, new Runnable() {
            @Override
            public void run() {
                exitSelection();
            }
        });
        click(R.id.btn_sel_all, new Runnable() {
            @Override
            public void run() {
                if (trackAdapter.allSelected()) {
                    exitSelection();
                } else {
                    trackAdapter.selectAll();
                    updateSelectionBar();
                }
            }
        });
        click(R.id.btn_sel_playlist, new Runnable() {
            @Override
            public void run() {
                TrackActions.addToPlaylist(MainActivity.this, trackAdapter.selectedIds(), new Runnable() {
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
                List<String> ids = trackAdapter.selectedIds();
                if (!ids.isEmpty()) {
                    EditActivity.openBulkCover(MainActivity.this, ids);
                    exitSelection();
                }
            }
        });
        click(R.id.btn_sel_delete, new Runnable() {
            @Override
            public void run() {
                TrackActions.removeFromLibrary(MainActivity.this, trackAdapter.selectedIds(), new Runnable() {
                    @Override
                    public void run() {
                        exitSelection();
                    }
                });
            }
        });
        click(R.id.import_cancel, new Runnable() {
            @Override
            public void run() {
                importer.cancel();
            }
        });
        click(R.id.btn_sort, new Runnable() {
            @Override
            public void run() {
                showSortDialog();
            }
        });
        click(R.id.btn_empty_folder, actPickFolder);
        click(R.id.btn_empty_scan, actScan);
        click(R.id.btn_empty_files, actPickFiles);
        click(R.id.btn_new_playlist, new Runnable() {
            @Override
            public void run() {
                createPlaylistDialog();
            }
        });
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                query = s.toString().trim().toLowerCase(Locale.getDefault());
                refreshTracks();
            }
        });
    }

    private void setupTracks() {
        trackAdapter = new TrackAdapter(this);
        trackAdapter.setCallbacks(new TrackAdapter.Callbacks() {
            @Override
            public void onFavorite(Track t) {
                TrackActions.toggleFavorite(MainActivity.this, t);
            }

            @Override
            public void onMore(Track t) {
                TrackActions.showMenu(MainActivity.this, t, null);
            }
        });
        listTracks.setAdapter(trackAdapter);
        listTracks.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                Track t = trackAdapter.getItem(position);
                if (trackAdapter.isSelecting()) {
                    trackAdapter.toggle(t.id);
                    updateSelectionBar();
                    return;
                }
                Ui.hideKeyboard(searchInput);
                TrackActions.playList(MainActivity.this, trackAdapter.itemIds(), position);
            }
        });
        listTracks.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                Track t = trackAdapter.getItem(position);
                if (!trackAdapter.isSelecting()) {
                    enterSelection();
                }
                trackAdapter.select(t.id);
                updateSelectionBar();
                return true;
            }
        });
    }

    private void setupPlaylists() {
        playlistAdapter = new PlaylistAdapter();
        listPlaylists.setAdapter(playlistAdapter);
        listPlaylists.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                CollectionActivity.open(MainActivity.this, playlistAdapter.getItem(position).id);
            }
        });
        listPlaylists.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                showPlaylistMenu(playlistAdapter.getItem(position));
                return true;
            }
        });
    }

    private void setupTabs() {
        click(R.id.tab_tracks, new Runnable() {
            @Override
            public void run() {
                selectTab(0);
            }
        });
        click(R.id.tab_playlists, new Runnable() {
            @Override
            public void run() {
                selectTab(1);
            }
        });
        click(R.id.tab_more, new Runnable() {
            @Override
            public void run() {
                selectTab(2);
            }
        });
    }

    // ------------------------------------------------------------------ жизненный цикл

    @Override
    protected void onResume() {
        super.onResume();
        lib.addListener(this);
        engine.addListener(this);
        importer.setListener(this);
        refreshAll();
        updateEngineViews();
        updateImportBanner();
        handler.removeCallbacks(ticker);
        handler.post(ticker);
    }

    @Override
    protected void onPause() {
        lib.removeListener(this);
        engine.removeListener(this);
        importer.setListener(null);
        handler.removeCallbacks(ticker);
        super.onPause();
    }

    @SuppressWarnings("deprecation")
    @Override
    public void onBackPressed() {
        if (trackAdapter.isSelecting()) {
            exitSelection();
        } else if (barSearch.getVisibility() == View.VISIBLE) {
            closeSearch();
        } else if (tab != 0) {
            selectTab(0);
        } else {
            super.onBackPressed();
        }
    }

    @Override
    public void onLibraryChanged() {
        refreshAll();
    }

    @Override
    public void onEngineChanged() {
        updateEngineViews();
    }

    @Override
    public void onImportChanged() {
        updateImportBanner();
    }

    // ------------------------------------------------------------------ вкладки и панели

    private void selectTab(int i) {
        if (trackAdapter.isSelecting()) {
            exitSelection();
        }
        if (i != 0 && barSearch.getVisibility() == View.VISIBLE) {
            closeSearch();
        }
        tab = i;
        pageTracks.setVisibility(i == 0 ? View.VISIBLE : View.GONE);
        pagePlaylists.setVisibility(i == 1 ? View.VISIBLE : View.GONE);
        pageMore.setVisibility(i == 2 ? View.VISIBLE : View.GONE);
        int active = getColor(R.color.mint);
        int dim = getColor(R.color.text_dim);
        for (int k = 0; k < 3; k++) {
            tabIcons[k].setColorFilter(k == i ? active : dim);
            tabLabels[k].setTextColor(k == i ? active : dim);
        }
        barTitle.setText(i == 0 ? R.string.app_name : (i == 1 ? R.string.tab_playlists : R.string.tab_more));
        btnSearch.setVisibility(i == 0 ? View.VISIBLE : View.GONE);
        if (i == 2) {
            buildMore();
        }
    }

    private void openSearch() {
        barNormal.setVisibility(View.GONE);
        barSearch.setVisibility(View.VISIBLE);
        Ui.showKeyboard(searchInput);
    }

    private void closeSearch() {
        searchInput.setText("");
        query = "";
        Ui.hideKeyboard(searchInput);
        barSearch.setVisibility(View.GONE);
        barNormal.setVisibility(View.VISIBLE);
        refreshTracks();
    }

    private void enterSelection() {
        trackAdapter.setSelecting(true);
        barNormal.setVisibility(View.GONE);
        barSearch.setVisibility(View.GONE);
        barSelect.setVisibility(View.VISIBLE);
        Ui.hideKeyboard(searchInput);
        updateSelectionBar();
    }

    private void exitSelection() {
        trackAdapter.setSelecting(false);
        barSelect.setVisibility(View.GONE);
        if (query.isEmpty()) {
            barNormal.setVisibility(View.VISIBLE);
            barSearch.setVisibility(View.GONE);
        } else {
            barSearch.setVisibility(View.VISIBLE);
            barNormal.setVisibility(View.GONE);
        }
    }

    private void updateSelectionBar() {
        int n = trackAdapter.selectedCount();
        selCount.setText(getString(R.string.selected_count, n));
    }

    // ------------------------------------------------------------------ списки

    private void refreshAll() {
        refreshTracks();
        refreshPlaylists();
        if (tab == 2) {
            buildMore();
        }
        updateEngineViews();
    }

    private void refreshTracks() {
        List<Track> all = lib.tracks();
        List<Track> shown = filter(all);
        sortTracks(shown);
        trackAdapter.setItems(shown);

        boolean libEmpty = all.isEmpty();
        boolean noResults = !libEmpty && shown.isEmpty();
        if (query.isEmpty()) {
            StringBuilder sb = new StringBuilder(Fmt.tracks(all.size()));
            if (!libEmpty) {
                sb.append(" · ").append(Fmt.longTime(lib.totalDuration()));
                String size = Fmt.size(lib.totalSize());
                if (!size.isEmpty()) {
                    sb.append(" · ").append(size);
                }
            }
            trackSummary.setText(sb.toString());
        } else {
            trackSummary.setText(getString(R.string.found_count, shown.size()));
        }
        btnSort.setText(sortLabel(sort));

        emptyState.setVisibility(libEmpty || noResults ? View.VISIBLE : View.GONE);
        listTracks.setVisibility(libEmpty || noResults ? View.GONE : View.VISIBLE);
        if (libEmpty) {
            emptyTitle.setText(R.string.empty_title);
            emptyText.setText(R.string.empty_text);
            emptyButtons.setVisibility(View.VISIBLE);
        } else if (noResults) {
            emptyTitle.setText(R.string.nothing_found_title);
            emptyText.setText(R.string.nothing_found_text);
            emptyButtons.setVisibility(View.GONE);
        }
        if (trackAdapter.isSelecting()) {
            updateSelectionBar();
        }
    }

    private List<Track> filter(List<Track> all) {
        List<Track> out = new ArrayList<>(all.size());
        if (query.isEmpty()) {
            out.addAll(all);
            return out;
        }
        String[] words = query.split("\\s+");
        for (Track t : all) {
            String text = t.searchText();
            boolean ok = true;
            for (String w : words) {
                if (!text.contains(w)) {
                    ok = false;
                    break;
                }
            }
            if (ok) {
                out.add(t);
            }
        }
        return out;
    }

    private void sortTracks(List<Track> list) {
        final Collator collator = Collator.getInstance();
        collator.setStrength(Collator.PRIMARY);
        Comparator<Track> cmp;
        if (sort == SORT_ARTIST) {
            cmp = new Comparator<Track>() {
                @Override
                public int compare(Track a, Track b) {
                    boolean ha = a.hasArtist();
                    boolean hb = b.hasArtist();
                    if (ha != hb) {
                        return ha ? -1 : 1;
                    }
                    int c = collator.compare(a.displayArtist(), b.displayArtist());
                    return c != 0 ? c : collator.compare(a.displayTitle(), b.displayTitle());
                }
            };
        } else if (sort == SORT_RECENT) {
            cmp = new Comparator<Track>() {
                @Override
                public int compare(Track a, Track b) {
                    int c = Long.compare(b.addedAt, a.addedAt);
                    return c != 0 ? c : collator.compare(a.displayTitle(), b.displayTitle());
                }
            };
        } else if (sort == SORT_LONGEST) {
            cmp = new Comparator<Track>() {
                @Override
                public int compare(Track a, Track b) {
                    int c = Long.compare(b.durationMs, a.durationMs);
                    return c != 0 ? c : collator.compare(a.displayTitle(), b.displayTitle());
                }
            };
        } else {
            cmp = new Comparator<Track>() {
                @Override
                public int compare(Track a, Track b) {
                    int c = collator.compare(a.displayTitle(), b.displayTitle());
                    return c != 0 ? c : collator.compare(a.displayArtist(), b.displayArtist());
                }
            };
        }
        Collections.sort(list, cmp);
    }

    private String sortLabel(int mode) {
        if (mode == SORT_ARTIST) {
            return getString(R.string.sort_artist);
        }
        if (mode == SORT_RECENT) {
            return getString(R.string.sort_recent);
        }
        if (mode == SORT_LONGEST) {
            return getString(R.string.sort_longest);
        }
        return getString(R.string.sort_title);
    }

    private void showSortDialog() {
        CharSequence[] labels = new CharSequence[]{
                sortLabel(SORT_TITLE), sortLabel(SORT_ARTIST), sortLabel(SORT_RECENT), sortLabel(SORT_LONGEST)};
        Ui.dialog(this)
                .setTitle(R.string.sort_title_dialog)
                .setSingleChoiceItems(labels, sort, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        sort = which;
                        prefs.edit().putInt("sort", sort).apply();
                        dialog.dismiss();
                        refreshTracks();
                    }
                })
                .show();
    }

    private void refreshPlaylists() {
        List<PlaylistRow> rows = new ArrayList<>();
        List<Track> favs = lib.favorites();
        rows.add(makeRow(Playlist.FAVORITES_ID, getString(R.string.favorites), favs, lib.coverPathForTracks(favs)));
        for (Playlist p : lib.playlists()) {
            rows.add(makeRow(p.id, p.name, lib.playlistTracks(p.id), lib.coverPath(p)));
        }
        playlistAdapter.setRows(rows);
    }

    private PlaylistRow makeRow(String id, String name, List<Track> tracks, String cover) {
        PlaylistRow r = new PlaylistRow();
        r.id = id;
        r.name = name;
        r.cover = cover;
        long ms = 0;
        for (Track t : tracks) {
            ms += t.durationMs;
        }
        r.info = ms > 0 ? Fmt.tracks(tracks.size()) + " · " + Fmt.longTime(ms) : Fmt.tracks(tracks.size());
        return r;
    }

    private void showPlaylistMenu(final PlaylistRow row) {
        Ui.Menu menu = new Ui.Menu(this);
        menu.add(R.string.open, new Runnable() {
            @Override
            public void run() {
                CollectionActivity.open(MainActivity.this, row.id);
            }
        });
        if (!Playlist.FAVORITES_ID.equals(row.id)) {
            menu.add(R.string.menu_edit_playlist, new Runnable() {
                @Override
                public void run() {
                    EditActivity.openPlaylist(MainActivity.this, row.id);
                }
            });
            menu.add(R.string.menu_delete_playlist, new Runnable() {
                @Override
                public void run() {
                    Ui.confirm(MainActivity.this, getString(R.string.delete_playlist_title),
                            getString(R.string.delete_playlist_message, row.name), getString(R.string.delete), true,
                            new Runnable() {
                                @Override
                                public void run() {
                                    lib.deletePlaylist(row.id);
                                }
                            });
                }
            });
        }
        menu.show(row.name);
    }

    private void createPlaylistDialog() {
        Ui.askText(this, getString(R.string.new_playlist_title), getString(R.string.playlist_name_hint), "",
                getString(R.string.create), new Ui.TextCallback() {
                    @Override
                    public void onText(String text) {
                        Playlist p = lib.createPlaylist(text);
                        CollectionActivity.open(MainActivity.this, p.id);
                    }
                });
    }

    // ------------------------------------------------------------------ мини-плеер

    private void updateEngineViews() {
        Track t = engine.currentTrack();
        trackAdapter.setPlaying(t == null ? null : t.id, engine.isPlaying());
        mini.update();
    }

    // ------------------------------------------------------------------ верхнее меню

    private void showTopMenu() {
        Ui.Menu menu = new Ui.Menu(this);
        if (tab == 0) {
            menu.add(R.string.menu_select, new Runnable() {
                @Override
                public void run() {
                    if (trackAdapter.getCount() > 0) {
                        enterSelection();
                    }
                }
            });
            menu.add(R.string.menu_shuffle_all, new Runnable() {
                @Override
                public void run() {
                    TrackActions.shuffleList(MainActivity.this, trackAdapter.itemIds());
                }
            });
            menu.add(R.string.menu_sort, new Runnable() {
                @Override
                public void run() {
                    showSortDialog();
                }
            });
        }
        menu.add(R.string.menu_add_music, new Runnable() {
            @Override
            public void run() {
                showAddMenu();
            }
        });
        menu.add(R.string.about, new Runnable() {
            @Override
            public void run() {
                showAbout();
            }
        });
        menu.show(null);
    }

    private void showAbout() {
        String message = getString(R.string.about_text, getString(R.string.app_version), lib.trackCount(),
                Fmt.longTime(lib.totalDuration()), Fmt.size(lib.totalSize()));
        Ui.dialog(this)
                .setTitle(R.string.app_name)
                .setMessage(message)
                .setPositiveButton(R.string.ok, null)
                .show();
    }

    // ------------------------------------------------------------------ добавление музыки

    private void showAddMenu() {
        new Ui.Menu(this)
                .add(R.string.add_folder_long, actPickFolder)
                .add(R.string.add_scan_long, actScan)
                .add(R.string.add_files_long, actPickFiles)
                .show(getString(R.string.add_music_title));
    }

    private void pickFiles() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"audio/*", "application/ogg"});
        i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(i, REQ_FILES);
    }

    private void pickFolder() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try {
            startActivityForResult(i, REQ_FOLDER);
        } catch (RuntimeException e) {
            Ui.toastLong(this, getString(R.string.no_folder_picker));
        }
    }

    private String audioPermission() {
        return Build.VERSION.SDK_INT >= 33 ? Manifest.permission.READ_MEDIA_AUDIO : Manifest.permission.READ_EXTERNAL_STORAGE;
    }

    private void scanDevice() {
        if (checkSelfPermission(audioPermission()) == PackageManager.PERMISSION_GRANTED) {
            startScan();
        } else {
            requestPermissions(new String[]{audioPermission()}, REQ_AUDIO);
        }
    }

    private void startScan() {
        if (!importer.scanDevice()) {
            Ui.toast(this, getString(R.string.import_busy));
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_AUDIO) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startScan();
            } else {
                Ui.toastLong(this, getString(R.string.audio_permission_denied));
            }
        }
    }

    private void keepAccess(Uri uri) {
        try {
            getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Exception e) {
            // Не все источники дают постоянный доступ; такие файлы будут помечены как пропавшие.
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null) {
            return;
        }
        if (requestCode == REQ_FILES) {
            List<Uri> uris = new ArrayList<>();
            ClipData clip = data.getClipData();
            if (clip != null) {
                for (int i = 0; i < clip.getItemCount(); i++) {
                    Uri u = clip.getItemAt(i).getUri();
                    if (u != null) {
                        uris.add(u);
                    }
                }
            } else if (data.getData() != null) {
                uris.add(data.getData());
            }
            if (uris.isEmpty()) {
                return;
            }
            for (Uri u : uris) {
                keepAccess(u);
            }
            if (!importer.importFiles(uris)) {
                Ui.toast(this, getString(R.string.import_busy));
            }
        } else if (requestCode == REQ_FOLDER) {
            Uri tree = data.getData();
            if (tree == null) {
                return;
            }
            keepAccess(tree);
            if (!importer.importFolder(tree)) {
                Ui.toast(this, getString(R.string.import_busy));
            }
        } else if (requestCode == REQ_BACKUP_SAVE) {
            Uri out = data.getData();
            if (out != null) {
                Ui.toast(this, getString(R.string.backup_working));
                Backup.export(this, out, backupDone);
            }
        } else if (requestCode == REQ_BACKUP_LOAD) {
            final Uri in = data.getData();
            if (in != null) {
                Ui.confirm(this, getString(R.string.backup_restore_title), getString(R.string.backup_restore_message),
                        getString(R.string.backup_restore_yes), true, new Runnable() {
                            @Override
                            public void run() {
                                Ui.toast(MainActivity.this, getString(R.string.backup_working));
                                Backup.restore(MainActivity.this, in, backupDone);
                            }
                        });
            }
        }
    }

    private final Backup.Done backupDone = new Backup.Done() {
        @Override
        public void onDone(boolean ok, String message) {
            Ui.toastLong(MainActivity.this, message);
            if (ok) {
                lib.checkAvailability();
            }
        }
    };

    private void updateImportBanner() {
        if (importer.running) {
            importBanner.setVisibility(View.VISIBLE);
            String name = importer.currentName;
            if (importer.searching) {
                importProgress.setIndeterminate(true);
                String text = getString(R.string.import_searching);
                importText.setText(name == null || name.isEmpty() ? text : text + " " + name);
            } else {
                importProgress.setIndeterminate(false);
                importProgress.setMax(Math.max(1, importer.total));
                importProgress.setProgress(importer.done);
                importText.setText(getString(R.string.import_progress, importer.done, importer.total)
                        + (name == null || name.isEmpty() ? "" : "\n" + name));
            }
            return;
        }
        importBanner.setVisibility(View.GONE);
        String summary = importer.summary;
        if (summary != null && !summary.isEmpty()) {
            importer.summary = "";
            Ui.toastLong(this, summary);
        }
    }

    // ------------------------------------------------------------------ вкладка «Ещё»

    private void section(int titleRes) {
        TextView tv = new TextView(this, null, 0, R.style.SectionTitle);
        tv.setText(getString(titleRes).toUpperCase(Locale.getDefault()));
        tv.setPadding(Ui.dp(this, 20), Ui.dp(this, 22), Ui.dp(this, 20), Ui.dp(this, 6));
        moreContainer.addView(tv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void row(int icon, int titleRes, String subtitle, final Runnable action) {
        View v = getLayoutInflater().inflate(R.layout.item_action, moreContainer, false);
        ((ImageView) v.findViewById(R.id.action_icon)).setImageResource(icon);
        ((TextView) v.findViewById(R.id.action_title)).setText(titleRes);
        TextView sub = (TextView) v.findViewById(R.id.action_subtitle);
        if (subtitle == null || subtitle.isEmpty()) {
            sub.setVisibility(View.GONE);
        } else {
            sub.setText(subtitle);
        }
        v.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                action.run();
            }
        });
        moreContainer.addView(v);
    }

    private void buildMore() {
        moreContainer.removeAllViews();
        section(R.string.more_section_add);
        row(R.drawable.ic_folder, R.string.add_folder_long, getString(R.string.add_folder_sub), actPickFolder);
        row(R.drawable.ic_phone, R.string.add_scan_long, getString(R.string.add_scan_sub), actScan);
        row(R.drawable.ic_note, R.string.add_files_long, getString(R.string.add_files_sub), actPickFiles);

        section(R.string.more_section_player);
        row(R.drawable.ic_fav, R.string.favorites, Fmt.tracks(lib.favorites().size()), new Runnable() {
            @Override
            public void run() {
                CollectionActivity.open(MainActivity.this, Playlist.FAVORITES_ID);
            }
        });
        row(R.drawable.ic_equalizer, R.string.equalizer, getString(R.string.equalizer_sub), new Runnable() {
            @Override
            public void run() {
                startActivity(new Intent(MainActivity.this, EqualizerActivity.class));
            }
        });

        section(R.string.more_section_library);
        int missing = lib.missingCount();
        row(R.drawable.ic_info, R.string.check_files,
                missing > 0 ? getString(R.string.check_files_missing, missing) : getString(R.string.check_files_sub),
                new Runnable() {
                    @Override
                    public void run() {
                        checkFiles();
                    }
                });
        row(R.drawable.ic_export, R.string.backup_save, getString(R.string.backup_save_sub), new Runnable() {
            @Override
            public void run() {
                String stamp = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
                Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("application/zip");
                i.putExtra(Intent.EXTRA_TITLE, "StepBeat-" + stamp + ".zip");
                startActivityForResult(i, REQ_BACKUP_SAVE);
            }
        });
        row(R.drawable.ic_import, R.string.backup_restore, getString(R.string.backup_restore_sub), new Runnable() {
            @Override
            public void run() {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("*/*");
                startActivityForResult(i, REQ_BACKUP_LOAD);
            }
        });
        row(R.drawable.ic_info, R.string.about, getString(R.string.app_version), new Runnable() {
            @Override
            public void run() {
                showAbout();
            }
        });
    }

    private void checkFiles() {
        Ui.toast(this, getString(R.string.check_files_working));
        lib.checkAvailability(true, new Runnable() {
            @Override
            public void run() {
                if (isFinishing()) {
                    return;
                }
                final List<String> missing = lib.missingIds();
                if (missing.isEmpty()) {
                    Ui.toast(MainActivity.this, getString(R.string.check_files_ok));
                    return;
                }
                Ui.confirm(MainActivity.this, getString(R.string.check_files_found_title),
                        getString(R.string.check_files_found_message, missing.size()),
                        getString(R.string.check_files_remove), true, new Runnable() {
                            @Override
                            public void run() {
                                lib.removeTracks(missing);
                            }
                        });
            }
        });
    }

    // ------------------------------------------------------------------ список плейлистов

    private final class PlaylistAdapter extends BaseAdapter {
        private List<PlaylistRow> rows = new ArrayList<>();

        void setRows(List<PlaylistRow> r) {
            rows = r;
            notifyDataSetChanged();
        }

        @Override
        public int getCount() {
            return rows.size();
        }

        @Override
        public PlaylistRow getItem(int position) {
            return rows.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View v = convertView != null ? convertView : getLayoutInflater().inflate(R.layout.item_playlist, parent, false);
            PlaylistRow r = rows.get(position);
            ((TextView) v.findViewById(R.id.name)).setText(r.name);
            ((TextView) v.findViewById(R.id.info)).setText(r.info);
            images.load((ImageView) v.findViewById(R.id.cover), r.cover, r.id, Ui.dp(MainActivity.this, 56));
            return v;
        }
    }
}
