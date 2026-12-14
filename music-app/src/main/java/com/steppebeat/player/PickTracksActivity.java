package com.steppebeat.player;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Выбор треков для плейлиста: отмечаете нужные галочками и нажимаете «Добавить». */
public class PickTracksActivity extends Activity {
    private static final String EXTRA_ID = "id";

    static void open(Activity a, String playlistId) {
        Intent i = new Intent(a, PickTracksActivity.class);
        i.putExtra(EXTRA_ID, playlistId);
        a.startActivity(i);
    }

    private Library lib;
    private String playlistId;
    private TrackAdapter adapter;
    private Button btnDone;
    private EditText searchInput;
    private final List<Track> candidates = new ArrayList<>();
    private String query = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_pick);
        lib = Library.get(this);
        playlistId = getIntent().getStringExtra(EXTRA_ID);
        Playlist playlist = lib.playlist(playlistId);
        if (playlist == null) {
            finish();
            return;
        }

        final Collator collator = Collator.getInstance();
        collator.setStrength(Collator.PRIMARY);
        for (Track t : lib.tracks()) {
            if (!playlist.trackIds.contains(t.id)) {
                candidates.add(t);
            }
        }
        Collections.sort(candidates, new Comparator<Track>() {
            @Override
            public int compare(Track a, Track b) {
                return collator.compare(a.displayTitle(), b.displayTitle());
            }
        });

        ListView list = (ListView) findViewById(R.id.list);
        btnDone = (Button) findViewById(R.id.btn_done);
        searchInput = (EditText) findViewById(R.id.search_input);

        adapter = new TrackAdapter(this);
        adapter.setShowButtons(false);
        adapter.setKeepHiddenSelection(true);
        adapter.setSelecting(true);
        list.setAdapter(adapter);
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                adapter.toggle(adapter.getItem(position).id);
                updateButton();
            }
        });

        findViewById(R.id.btn_back).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        btnDone.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                List<String> chosen = adapter.allSelectedIds();
                if (chosen.isEmpty()) {
                    return;
                }
                int n = lib.addToPlaylist(playlistId, chosen);
                Ui.toast(PickTracksActivity.this, getString(R.string.toast_added_count, n));
                finish();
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
                applyFilter();
            }
        });
        applyFilter();
        updateButton();
    }

    private void applyFilter() {
        if (query.isEmpty()) {
            adapter.setItems(new ArrayList<Track>(candidates));
            return;
        }
        String[] words = query.split("\\s+");
        List<Track> out = new ArrayList<>();
        for (Track t : candidates) {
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
        adapter.setItems(out);
    }

    private void updateButton() {
        int n = adapter.selectedCount();
        btnDone.setEnabled(n > 0);
        btnDone.setAlpha(n > 0 ? 1f : 0.5f);
        btnDone.setText(n > 0 ? getString(R.string.pick_done, n) : getString(R.string.pick_hint));
    }
}
