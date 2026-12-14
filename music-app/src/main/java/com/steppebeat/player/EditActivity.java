package com.steppebeat.player;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.core.content.FileProvider;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Редактор. Три режима: один трек (название, исполнитель, описание, обложка),
 * плейлист (название, описание, обложка) и «обложка сразу для нескольких треков».
 * Обложку можно взять из галереи или сфотографировать.
 */
public class EditActivity extends Activity {
    private static final String EXTRA_MODE = "mode";
    private static final String EXTRA_ID = "id";
    private static final String EXTRA_IDS = "ids";
    private static final int MODE_TRACK = 0;
    private static final int MODE_PLAYLIST = 1;
    private static final int MODE_BULK = 2;
    private static final int REQ_GALLERY = 21;
    private static final int REQ_CAMERA = 22;

    private static final ExecutorService IO = Executors.newSingleThreadExecutor();

    static void openTrack(Activity a, String trackId) {
        Intent i = new Intent(a, EditActivity.class);
        i.putExtra(EXTRA_MODE, MODE_TRACK);
        i.putExtra(EXTRA_ID, trackId);
        a.startActivity(i);
    }

    static void openPlaylist(Activity a, String playlistId) {
        Intent i = new Intent(a, EditActivity.class);
        i.putExtra(EXTRA_MODE, MODE_PLAYLIST);
        i.putExtra(EXTRA_ID, playlistId);
        a.startActivity(i);
    }

    static void openBulkCover(Activity a, List<String> trackIds) {
        Intent i = new Intent(a, EditActivity.class);
        i.putExtra(EXTRA_MODE, MODE_BULK);
        i.putStringArrayListExtra(EXTRA_IDS, new ArrayList<String>(trackIds));
        a.startActivity(i);
    }

    private Library lib;
    private ImageLoader images;

    private int mode;
    private String itemId;
    private List<String> ids = new ArrayList<>();

    private ImageView cover;
    private Button btnGallery;
    private Button btnCamera;
    private View btnCoverRemove;
    private EditText etTitle;
    private EditText etArtist;
    private EditText etAlbum;
    private EditText etDesc;

    private String initTitle = "";
    private String initArtist = "";
    private String initAlbum = "";
    private String initDesc = "";

    /** Новая обложка, которую уже записали в папку обложек, но ещё не привязали к треку. */
    private String pendingCover;
    private boolean coverRemoved;
    private boolean saved;
    private File cameraFile;
    private int coverPx;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_edit);
        lib = Library.get(this);
        images = ImageLoader.get(this);
        coverPx = Ui.dp(this, 120);

        mode = getIntent().getIntExtra(EXTRA_MODE, MODE_TRACK);
        itemId = getIntent().getStringExtra(EXTRA_ID);
        ArrayList<String> extraIds = getIntent().getStringArrayListExtra(EXTRA_IDS);
        if (extraIds != null) {
            ids = extraIds;
        }

        cover = (ImageView) findViewById(R.id.cover);
        btnGallery = (Button) findViewById(R.id.btn_gallery);
        btnCamera = (Button) findViewById(R.id.btn_camera);
        btnCoverRemove = findViewById(R.id.btn_cover_remove);
        etTitle = (EditText) findViewById(R.id.et_title);
        etArtist = (EditText) findViewById(R.id.et_artist);
        etAlbum = (EditText) findViewById(R.id.et_album);
        etDesc = (EditText) findViewById(R.id.et_desc);
        TextView barTitle = (TextView) findViewById(R.id.bar_title);
        TextView btnDelete = (TextView) findViewById(R.id.btn_delete);
        TextView fileInfo = (TextView) findViewById(R.id.file_info);

        if (mode == MODE_TRACK) {
            Track t = lib.track(itemId);
            if (t == null) {
                finish();
                return;
            }
            ids = new ArrayList<>();
            ids.add(t.id);
            barTitle.setText(R.string.edit_track_title);
            initTitle = t.title.isEmpty() ? t.displayTitle() : t.title;
            initArtist = t.artist;
            initAlbum = t.album;
            initDesc = t.description;
            btnDelete.setText(R.string.menu_remove_library);
            StringBuilder info = new StringBuilder(t.fileName);
            if (t.size > 0) {
                info.append(" · ").append(Fmt.size(t.size));
            }
            if (t.durationMs > 0) {
                info.append(" · ").append(Fmt.time(t.durationMs));
            }
            fileInfo.setText(info.toString());
        } else if (mode == MODE_PLAYLIST) {
            Playlist p = lib.playlist(itemId);
            if (p == null) {
                finish();
                return;
            }
            barTitle.setText(R.string.edit_playlist_title);
            ((TextView) findViewById(R.id.label_title)).setText(R.string.field_playlist_name);
            findViewById(R.id.track_only).setVisibility(View.GONE);
            initTitle = p.name;
            initDesc = p.description;
            btnDelete.setText(R.string.menu_delete_playlist);
            fileInfo.setVisibility(View.GONE);
        } else {
            if (ids.isEmpty()) {
                finish();
                return;
            }
            barTitle.setText(getString(R.string.cover_for_tracks, ids.size()));
            findViewById(R.id.fields).setVisibility(View.GONE);
            btnDelete.setVisibility(View.GONE);
            fileInfo.setVisibility(View.GONE);
        }

        if (savedInstanceState != null) {
            pendingCover = savedInstanceState.getString("pending");
            coverRemoved = savedInstanceState.getBoolean("removed", false);
            String cam = savedInstanceState.getString("camera");
            if (cam != null) {
                cameraFile = new File(cam);
            }
        } else {
            etTitle.setText(initTitle);
            etArtist.setText(initArtist);
            etAlbum.setText(initAlbum);
            etDesc.setText(initDesc);
        }

        click(R.id.btn_back, new Runnable() {
            @Override
            public void run() {
                onBackPressed();
            }
        });
        Runnable save = new Runnable() {
            @Override
            public void run() {
                save();
            }
        };
        click(R.id.btn_save, save);
        click(R.id.btn_save_top, save);
        click(R.id.btn_gallery, new Runnable() {
            @Override
            public void run() {
                pickFromGallery();
            }
        });
        click(R.id.btn_camera, new Runnable() {
            @Override
            public void run() {
                takePhoto();
            }
        });
        click(R.id.btn_cover_remove, new Runnable() {
            @Override
            public void run() {
                discardPending();
                coverRemoved = true;
                showCover();
            }
        });
        btnDelete.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                delete();
            }
        });
        showCover();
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
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("pending", pendingCover);
        out.putBoolean("removed", coverRemoved);
        if (cameraFile != null) {
            out.putString("camera", cameraFile.getAbsolutePath());
        }
    }

    @Override
    protected void onDestroy() {
        if (isFinishing() && !saved) {
            discardPending();
        }
        super.onDestroy();
    }

    // ------------------------------------------------------------------ обложка

    private File coverFile(String name) {
        return new File(Covers.dir(this), name);
    }

    private void discardPending() {
        if (pendingCover != null) {
            //noinspection ResultOfMethodCallIgnored
            coverFile(pendingCover).delete();
            pendingCover = null;
        }
    }

    private boolean hasCustomCover() {
        if (mode == MODE_TRACK) {
            Track t = lib.track(ids.get(0));
            return t != null && t.coverFile != null;
        }
        if (mode == MODE_PLAYLIST) {
            Playlist p = lib.playlist(itemId);
            return p != null && p.coverFile != null;
        }
        return true;
    }

    /** Какую картинку показывать в окошке сейчас. */
    private String previewPath() {
        if (pendingCover != null) {
            return coverFile(pendingCover).getAbsolutePath();
        }
        if (mode == MODE_TRACK) {
            Track t = lib.track(ids.get(0));
            if (t == null) {
                return null;
            }
            if (coverRemoved) {
                return t.artFile == null ? null : coverFile(t.artFile).getAbsolutePath();
            }
            return lib.coverPath(t);
        }
        if (mode == MODE_PLAYLIST) {
            Playlist p = lib.playlist(itemId);
            if (p == null || coverRemoved) {
                return null;
            }
            return lib.coverPath(p);
        }
        return null;
    }

    private void showCover() {
        String seed = itemId != null ? itemId : (ids.isEmpty() ? "" : ids.get(0));
        images.load(cover, previewPath(), seed, coverPx);
        boolean removable = pendingCover != null || (!coverRemoved && hasCustomCover());
        btnCoverRemove.setVisibility(removable ? View.VISIBLE : View.GONE);
    }

    private void setBusy(boolean busy) {
        btnGallery.setEnabled(!busy);
        btnCamera.setEnabled(!busy);
        btnGallery.setAlpha(busy ? 0.5f : 1f);
        btnCamera.setAlpha(busy ? 0.5f : 1f);
    }

    private void pickFromGallery() {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("image/*");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        try {
            startActivityForResult(Intent.createChooser(i, getString(R.string.cover_from_gallery)), REQ_GALLERY);
        } catch (ActivityNotFoundException e) {
            Ui.toastLong(this, getString(R.string.no_gallery));
        }
    }

    private void takePhoto() {
        try {
            File dir = new File(getCacheDir(), "camera");
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
            cameraFile = new File(dir, "shot_" + System.currentTimeMillis() + ".jpg");
            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".files", cameraFile);
            Intent i = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
            i.putExtra(MediaStore.EXTRA_OUTPUT, uri);
            i.setClipData(ClipData.newRawUri("", uri));
            i.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivityForResult(i, REQ_CAMERA);
        } catch (ActivityNotFoundException e) {
            Ui.toastLong(this, getString(R.string.no_camera));
        } catch (RuntimeException e) {
            Ui.toastLong(this, getString(R.string.no_camera));
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_GALLERY) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                importCover(data.getData(), null);
            }
        } else if (requestCode == REQ_CAMERA) {
            File shot = cameraFile;
            cameraFile = null;
            if (shot == null) {
                return;
            }
            if (resultCode == RESULT_OK && shot.exists() && shot.length() > 0) {
                importCover(null, shot);
            } else {
                //noinspection ResultOfMethodCallIgnored
                shot.delete();
            }
        }
    }

    /** Уменьшает и сохраняет выбранную картинку в фоне, чтобы экран не замирал. */
    private void importCover(final Uri uri, final File file) {
        setBusy(true);
        final Context app = getApplicationContext();
        IO.execute(new Runnable() {
            @Override
            public void run() {
                final String name = uri != null ? Covers.saveFromUri(app, uri) : Covers.saveFromFile(app, file);
                if (file != null) {
                    //noinspection ResultOfMethodCallIgnored
                    file.delete();
                }
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (isDestroyed() || isFinishing()) {
                            if (name != null) {
                                //noinspection ResultOfMethodCallIgnored
                                new File(Covers.dir(app), name).delete();
                            }
                            return;
                        }
                        setBusy(false);
                        if (name == null) {
                            Ui.toastLong(EditActivity.this, getString(R.string.cover_failed));
                            return;
                        }
                        discardPending();
                        pendingCover = name;
                        coverRemoved = false;
                        showCover();
                    }
                });
            }
        });
    }

    // ------------------------------------------------------------------ сохранение

    private boolean isDirty() {
        if (pendingCover != null || coverRemoved) {
            return true;
        }
        if (mode == MODE_BULK) {
            return false;
        }
        return !etTitle.getText().toString().equals(initTitle)
                || !etArtist.getText().toString().equals(initArtist)
                || !etAlbum.getText().toString().equals(initAlbum)
                || !etDesc.getText().toString().equals(initDesc);
    }

    @SuppressWarnings("deprecation")
    @Override
    public void onBackPressed() {
        if (!isDirty()) {
            super.onBackPressed();
            return;
        }
        Ui.confirm(this, getString(R.string.discard_title), getString(R.string.discard_message),
                getString(R.string.discard_yes), true, new Runnable() {
                    @Override
                    public void run() {
                        finish();
                    }
                });
    }

    private void save() {
        String title = etTitle.getText().toString().trim();
        String desc = etDesc.getText().toString().trim();
        if (mode == MODE_TRACK) {
            lib.updateTrack(ids.get(0), title, etArtist.getText().toString(), etAlbum.getText().toString(), desc);
            applyTrackCover();
        } else if (mode == MODE_PLAYLIST) {
            if (title.isEmpty()) {
                etTitle.setError(getString(R.string.error_empty));
                return;
            }
            lib.updatePlaylist(itemId, title, desc);
            if (pendingCover != null) {
                lib.setPlaylistCover(itemId, pendingCover);
            } else if (coverRemoved) {
                lib.setPlaylistCover(itemId, null);
            }
        } else {
            if (pendingCover == null && !coverRemoved) {
                Ui.toast(this, getString(R.string.cover_not_chosen));
                return;
            }
            applyTrackCover();
        }
        saved = true;
        Ui.toast(this, getString(R.string.saved));
        finish();
    }

    private void applyTrackCover() {
        if (pendingCover != null) {
            lib.setTrackCover(ids, pendingCover);
        } else if (coverRemoved) {
            lib.setTrackCover(ids, null);
        }
    }

    private void delete() {
        if (mode == MODE_TRACK) {
            TrackActions.removeFromLibrary(this, ids, new Runnable() {
                @Override
                public void run() {
                    finish();
                }
            });
        } else if (mode == MODE_PLAYLIST) {
            Playlist p = lib.playlist(itemId);
            String name = p == null ? "" : p.name;
            Ui.confirm(this, getString(R.string.delete_playlist_title), getString(R.string.delete_playlist_message, name),
                    getString(R.string.delete), true, new Runnable() {
                        @Override
                        public void run() {
                            lib.deletePlaylist(itemId);
                            finish();
                        }
                    });
        }
    }
}
