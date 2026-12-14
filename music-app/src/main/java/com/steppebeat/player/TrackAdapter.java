package com.steppebeat.player;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Список треков: обложка, название, исполнитель, сердечко и меню; умеет выделение и «сейчас играет». */
final class TrackAdapter extends BaseAdapter {
    interface Callbacks {
        void onFavorite(Track t);

        void onMore(Track t);
    }

    private static final class Holder {
        final View row;
        final ImageView cover;
        final ImageView check;
        final TextView title;
        final EqView eq;
        final TextView subtitle;
        final ImageButton fav;
        final ImageButton more;
        boolean selectedBackground;

        Holder(View v) {
            row = v;
            cover = (ImageView) v.findViewById(R.id.cover);
            check = (ImageView) v.findViewById(R.id.check);
            title = (TextView) v.findViewById(R.id.title);
            eq = (EqView) v.findViewById(R.id.eq);
            subtitle = (TextView) v.findViewById(R.id.subtitle);
            fav = (ImageButton) v.findViewById(R.id.fav);
            more = (ImageButton) v.findViewById(R.id.more);
        }
    }

    private final Context ctx;
    private final LayoutInflater inflater;
    private final ImageLoader images;
    private final Library lib;
    private final int coverPx;
    private final int colorPrimary;
    private final int colorActive;
    private final int colorDim;
    private final int colorSecondary;
    private final int colorHot;

    private List<Track> items = new ArrayList<>();
    private final Set<String> selected = new HashSet<>();
    private boolean selecting;
    private boolean keepHiddenSelection;
    private boolean buttons = true;
    private String playingId;
    private boolean playing;
    private Callbacks callbacks;

    TrackAdapter(Context ctx) {
        this.ctx = ctx;
        this.inflater = LayoutInflater.from(ctx);
        this.images = ImageLoader.get(ctx);
        this.lib = Library.get(ctx);
        this.coverPx = Ui.dp(ctx, 52);
        this.colorPrimary = ctx.getResources().getColor(R.color.text_primary, null);
        this.colorActive = ctx.getResources().getColor(R.color.mint, null);
        this.colorDim = ctx.getResources().getColor(R.color.text_dim, null);
        this.colorSecondary = ctx.getResources().getColor(R.color.text_secondary, null);
        this.colorHot = ctx.getResources().getColor(R.color.hot, null);
    }

    void setCallbacks(Callbacks cb) {
        callbacks = cb;
    }

    /** Показывать ли справа сердечко и меню. */
    void setShowButtons(boolean on) {
        buttons = on;
        notifyDataSetChanged();
    }

    /** Не сбрасывать выделение у треков, которые сейчас не видны (например, из-за поиска). */
    void setKeepHiddenSelection(boolean on) {
        keepHiddenSelection = on;
    }

    /** Все выделенные идентификаторы, даже если трек сейчас скрыт поиском. */
    List<String> allSelectedIds() {
        return new ArrayList<>(selected);
    }

    void setItems(List<Track> list) {
        items = list == null ? new ArrayList<Track>() : list;
        if (!keepHiddenSelection && !selected.isEmpty()) {
            Set<String> present = new HashSet<>();
            for (Track t : items) {
                present.add(t.id);
            }
            selected.retainAll(present);
        }
        notifyDataSetChanged();
    }

    List<Track> items() {
        return items;
    }

    List<String> itemIds() {
        List<String> ids = new ArrayList<>(items.size());
        for (Track t : items) {
            ids.add(t.id);
        }
        return ids;
    }

    void setPlaying(String id, boolean isPlaying) {
        boolean same = (id == null ? playingId == null : id.equals(playingId)) && isPlaying == playing;
        playingId = id;
        playing = isPlaying;
        if (!same) {
            notifyDataSetChanged();
        }
    }

    // ------------------------------------------------------------------ выделение

    boolean isSelecting() {
        return selecting;
    }

    void setSelecting(boolean on) {
        selecting = on;
        if (!on) {
            selected.clear();
        }
        notifyDataSetChanged();
    }

    /** Возвращает true, если после нажатия трек выделен. */
    boolean toggle(String id) {
        boolean now;
        if (selected.contains(id)) {
            selected.remove(id);
            now = false;
        } else {
            selected.add(id);
            now = true;
        }
        notifyDataSetChanged();
        return now;
    }

    void select(String id) {
        selected.add(id);
        notifyDataSetChanged();
    }

    void selectAll() {
        for (Track t : items) {
            selected.add(t.id);
        }
        notifyDataSetChanged();
    }

    int selectedCount() {
        return selected.size();
    }

    boolean allSelected() {
        return !items.isEmpty() && selected.size() >= items.size();
    }

    /** Выделенные треки в том порядке, в каком они стоят в списке. */
    List<String> selectedIds() {
        List<String> out = new ArrayList<>();
        for (Track t : items) {
            if (selected.contains(t.id)) {
                out.add(t.id);
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ BaseAdapter

    @Override
    public int getCount() {
        return items.size();
    }

    @Override
    public Track getItem(int position) {
        return items.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        Holder h;
        if (convertView == null) {
            convertView = inflater.inflate(R.layout.item_track, parent, false);
            h = new Holder(convertView);
            convertView.setTag(h);
        } else {
            h = (Holder) convertView.getTag();
        }
        final Track t = items.get(position);
        boolean current = t.id.equals(playingId);
        boolean isSelected = selected.contains(t.id);

        images.load(h.cover, lib.coverPath(t), t.id, coverPx);

        h.title.setText(t.displayTitle());
        h.title.setTextColor(current ? colorActive : (t.missing ? colorDim : colorPrimary));

        String sub;
        if (t.missing) {
            sub = ctx.getString(R.string.file_missing);
        } else {
            StringBuilder sb = new StringBuilder(t.displayArtist());
            if (t.durationMs > 0) {
                sb.append(" · ").append(Fmt.time(t.durationMs));
            }
            sub = sb.toString();
        }
        h.subtitle.setText(sub);

        h.eq.setVisibility(current ? View.VISIBLE : View.GONE);
        h.eq.setPlaying(current && playing);
        h.check.setVisibility(isSelected ? View.VISIBLE : View.GONE);
        h.row.setAlpha(t.missing ? 0.6f : 1f);

        if (isSelected != h.selectedBackground) {
            h.row.setBackgroundResource(isSelected ? R.drawable.bg_row_selected : R.drawable.row_background);
            h.selectedBackground = isSelected;
        }

        boolean showButtons = buttons && !selecting;
        h.fav.setVisibility(showButtons ? View.VISIBLE : View.GONE);
        h.more.setVisibility(showButtons ? View.VISIBLE : View.GONE);
        h.fav.setImageResource(t.favorite ? R.drawable.ic_fav : R.drawable.ic_fav_border);
        h.fav.setColorFilter(t.favorite ? colorHot : colorDim);
        h.fav.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (callbacks != null) {
                    callbacks.onFavorite(t);
                }
            }
        });
        h.more.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (callbacks != null) {
                    callbacks.onMore(t);
                }
            }
        });
        return convertView;
    }
}
