package com.steppebeat.player;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Эквалайзер: заготовки, ползунки по частотам и усиление баса. Экран собирается кодом. */
public class EqualizerActivity extends Activity {
    private SoundFx fx;
    private boolean updating;
    private Switch toggle;
    private Button presetButton;
    private SeekBar bassBar;
    private TextView bassValue;
    private final List<SeekBar> bandBars = new ArrayList<>();
    private final List<TextView> bandValues = new ArrayList<>();
    private int minLevel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        fx = SoundFx.get(this);
        fx.attach(PlayerEngine.get(this).audioSessionId());

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(getColor(R.color.bg));
        setContentView(root);

        // верхняя панель
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        root.addView(topBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 56)));

        ImageButton back = new ImageButton(this, null, 0, R.style.ToolButton);
        back.setImageResource(R.drawable.ic_back);
        back.setContentDescription(getString(R.string.cd_back));
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        topBar.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 48), Ui.dp(this, 48)));

        TextView title = label(getString(R.string.equalizer), 20, R.color.text_primary, true);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        titleLp.leftMargin = Ui.dp(this, 8);
        topBar.addView(title, titleLp);

        toggle = new Switch(this);
        LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        swLp.rightMargin = Ui.dp(this, 16);
        topBar.addView(toggle, swLp);

        if (!fx.available()) {
            TextView none = label(getString(R.string.eq_unavailable), 16, R.color.text_secondary, false);
            none.setGravity(Gravity.CENTER);
            none.setPadding(Ui.dp(this, 32), Ui.dp(this, 48), Ui.dp(this, 32), 0);
            root.addView(none, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            toggle.setVisibility(View.GONE);
            return;
        }

        ScrollView scroll = new ScrollView(this);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), Ui.dp(this, 28));
        scroll.addView(body, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        presetButton = new Button(this);
        presetButton.setAllCaps(false);
        presetButton.setTextColor(getColor(R.color.text_primary));
        presetButton.setTextSize(15);
        presetButton.setBackgroundResource(R.drawable.bg_btn_secondary);
        presetButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showPresets();
            }
        });
        body.addView(presetButton, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 52)));

        minLevel = fx.minLevel();
        final int range = fx.maxLevel() - fx.minLevel();
        int bands = fx.bands();
        for (int i = 0; i < bands; i++) {
            final int band = i;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rowLp.topMargin = Ui.dp(this, 18);
            body.addView(row, rowLp);

            TextView name = label(freq(fx.centerHz(i)), 14, R.color.text_secondary, false);
            row.addView(name, new LinearLayout.LayoutParams(Ui.dp(this, 70), ViewGroup.LayoutParams.WRAP_CONTENT));

            SeekBar sb = new SeekBar(this);
            sb.setMax(range);
            sb.setProgress(fx.level(i) - minLevel);
            bandBars.add(sb);
            row.addView(sb, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView value = label("", 14, R.color.text_primary, true);
            value.setGravity(Gravity.END);
            bandValues.add(value);
            row.addView(value, new LinearLayout.LayoutParams(Ui.dp(this, 64), ViewGroup.LayoutParams.WRAP_CONTENT));

            sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                    int level = progress + minLevel;
                    bandValues.get(band).setText(db(level));
                    if (fromUser) {
                        fx.setLevel(band, level);
                        refreshHeader();
                    }
                }

                @Override
                public void onStartTrackingTouch(SeekBar bar) {
                }

                @Override
                public void onStopTrackingTouch(SeekBar bar) {
                }
            });
        }

        if (fx.bassAvailable()) {
            TextView bassTitle = label(getString(R.string.eq_bass), 15, R.color.text_primary, true);
            LinearLayout.LayoutParams bt = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            bt.topMargin = Ui.dp(this, 32);
            body.addView(bassTitle, bt);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rowLp.topMargin = Ui.dp(this, 8);
            body.addView(row, rowLp);

            bassBar = new SeekBar(this);
            bassBar.setMax(1000);
            bassBar.setProgress(fx.bass());
            row.addView(bassBar, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            bassValue = label("", 14, R.color.text_primary, true);
            bassValue.setGravity(Gravity.END);
            row.addView(bassValue, new LinearLayout.LayoutParams(Ui.dp(this, 64), ViewGroup.LayoutParams.WRAP_CONTENT));
            bassBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                    bassValue.setText(progress / 10 + "%");
                    if (fromUser) {
                        fx.setBass(progress);
                    }
                }

                @Override
                public void onStartTrackingTouch(SeekBar bar) {
                }

                @Override
                public void onStopTrackingTouch(SeekBar bar) {
                }
            });
        }

        Button reset = new Button(this);
        reset.setAllCaps(false);
        reset.setText(R.string.eq_reset);
        reset.setTextColor(getColor(R.color.text_primary));
        reset.setBackgroundResource(R.drawable.bg_btn_secondary);
        reset.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                fx.reset();
                syncFromFx();
            }
        });
        LinearLayout.LayoutParams resetLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 52));
        resetLp.topMargin = Ui.dp(this, 32);
        body.addView(reset, resetLp);

        toggle.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                if (!updating) {
                    fx.setEnabled(isChecked);
                }
            }
        });
        syncFromFx();
    }

    private TextView label(String text, int sp, int colorRes, boolean bold) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(sp);
        tv.setTextColor(getColor(colorRes));
        if (bold) {
            tv.setTypeface(tv.getTypeface(), android.graphics.Typeface.BOLD);
        }
        return tv;
    }

    private static String freq(int hz) {
        if (hz >= 1000) {
            float k = hz / 1000f;
            String s = k == Math.round(k) ? String.valueOf(Math.round(k)) : String.format(Locale.US, "%.1f", k);
            return s + " кГц";
        }
        return hz + " Гц";
    }

    private static String db(int millibels) {
        return String.format(Locale.US, "%+.1f дБ", millibels / 100f);
    }

    /** Показывает в окне то, что сейчас записано в настройках звука. */
    private void syncFromFx() {
        updating = true;
        toggle.setChecked(fx.isEnabled());
        for (int i = 0; i < bandBars.size(); i++) {
            int level = fx.level(i);
            bandBars.get(i).setProgress(level - minLevel);
            bandValues.get(i).setText(db(level));
        }
        if (bassBar != null) {
            bassBar.setProgress(fx.bass());
            bassValue.setText(fx.bass() / 10 + "%");
        }
        refreshHeader();
        updating = false;
    }

    private void refreshHeader() {
        int p = fx.currentPreset();
        String name = p >= 0 ? fx.presetName(p) : getString(R.string.eq_custom);
        presetButton.setText(getString(R.string.eq_preset, name));
        boolean on = fx.isEnabled();
        if (toggle.isChecked() != on) {
            boolean was = updating;
            updating = true;
            toggle.setChecked(on);
            updating = was;
        }
    }

    private void showPresets() {
        int n = fx.presets();
        CharSequence[] labels = new CharSequence[n];
        Runnable[] actions = new Runnable[n];
        for (int i = 0; i < n; i++) {
            final int index = i;
            labels[i] = fx.presetName(i);
            actions[i] = new Runnable() {
                @Override
                public void run() {
                    fx.usePreset(index);
                    syncFromFx();
                }
            };
        }
        Ui.choose(this, getString(R.string.eq_presets_title), labels, actions);
    }
}
