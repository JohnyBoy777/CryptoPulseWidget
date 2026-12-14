package com.steppebeat.player;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.audiofx.BassBoost;
import android.media.audiofx.Equalizer;

/**
 * Эквалайзер и усиление баса. Подключается к тому же звуковому каналу, что и плеер,
 * поэтому работает на любом треке. Настройки хранятся и применяются при каждом запуске.
 */
final class SoundFx {
    private static SoundFx instance;

    static synchronized SoundFx get(Context ctx) {
        if (instance == null) {
            instance = new SoundFx(ctx.getApplicationContext());
        }
        return instance;
    }

    private final SharedPreferences prefs;
    private Equalizer eq;
    private BassBoost bass;
    private int session = -1;

    private SoundFx(Context app) {
        prefs = app.getSharedPreferences("fx", Context.MODE_PRIVATE);
    }

    /** Подключает эффекты к звуку плеера. Можно вызывать сколько угодно раз. */
    synchronized void attach(int sessionId) {
        if (sessionId == session && (eq != null || bass != null)) {
            return;
        }
        release();
        session = sessionId;
        try {
            eq = new Equalizer(0, sessionId);
        } catch (RuntimeException e) {
            eq = null;
        }
        try {
            bass = new BassBoost(0, sessionId);
        } catch (RuntimeException e) {
            bass = null;
        }
        applySaved();
    }

    private void release() {
        if (eq != null) {
            try {
                eq.release();
            } catch (RuntimeException ignored) {
                // уже освобождён
            }
            eq = null;
        }
        if (bass != null) {
            try {
                bass.release();
            } catch (RuntimeException ignored) {
                // уже освобождён
            }
            bass = null;
        }
    }

    private void applySaved() {
        try {
            if (eq != null) {
                short n = eq.getNumberOfBands();
                short[] range = eq.getBandLevelRange();
                for (short i = 0; i < n; i++) {
                    int level = prefs.getInt("band" + i, 0);
                    level = Math.max(range[0], Math.min(range[1], level));
                    eq.setBandLevel(i, (short) level);
                }
                eq.setEnabled(prefs.getBoolean("eq_on", false));
            }
            if (bass != null && bass.getStrengthSupported()) {
                int s = prefs.getInt("bass", 0);
                bass.setStrength((short) s);
                bass.setEnabled(s > 0);
            }
        } catch (RuntimeException ignored) {
            // эффект недоступен на этом телефоне
        }
    }

    synchronized boolean available() {
        return eq != null;
    }

    synchronized boolean isEnabled() {
        return eq != null && prefs.getBoolean("eq_on", false);
    }

    synchronized void setEnabled(boolean on) {
        prefs.edit().putBoolean("eq_on", on).apply();
        if (eq != null) {
            try {
                eq.setEnabled(on);
            } catch (RuntimeException ignored) {
                // ничего
            }
        }
    }

    synchronized int bands() {
        try {
            return eq == null ? 0 : eq.getNumberOfBands();
        } catch (RuntimeException e) {
            return 0;
        }
    }

    /** Нижняя граница уровня полосы, в сотых долях децибела. */
    synchronized int minLevel() {
        try {
            return eq == null ? 0 : eq.getBandLevelRange()[0];
        } catch (RuntimeException e) {
            return 0;
        }
    }

    synchronized int maxLevel() {
        try {
            return eq == null ? 0 : eq.getBandLevelRange()[1];
        } catch (RuntimeException e) {
            return 0;
        }
    }

    /** Средняя частота полосы в герцах. */
    synchronized int centerHz(int band) {
        try {
            return eq == null ? 0 : eq.getCenterFreq((short) band) / 1000;
        } catch (RuntimeException e) {
            return 0;
        }
    }

    synchronized int level(int band) {
        try {
            return eq == null ? 0 : eq.getBandLevel((short) band);
        } catch (RuntimeException e) {
            return 0;
        }
    }

    /** Двигая любой ползунок, человек ждёт, что звук изменится, поэтому эквалайзер включается сам. */
    synchronized void setLevel(int band, int level) {
        if (eq == null) {
            return;
        }
        try {
            eq.setBandLevel((short) band, (short) level);
            SharedPreferences.Editor ed = prefs.edit();
            ed.putInt("band" + band, level);
            ed.putInt("preset", -1);
            if (!prefs.getBoolean("eq_on", false)) {
                ed.putBoolean("eq_on", true);
                eq.setEnabled(true);
            }
            ed.apply();
        } catch (RuntimeException ignored) {
            // ничего
        }
    }

    synchronized int presets() {
        try {
            return eq == null ? 0 : eq.getNumberOfPresets();
        } catch (RuntimeException e) {
            return 0;
        }
    }

    synchronized String presetName(int index) {
        try {
            return eq == null ? "" : eq.getPresetName((short) index);
        } catch (RuntimeException e) {
            return "";
        }
    }

    /** Номер выбранной заготовки или -1, если уровни настроены вручную. */
    synchronized int currentPreset() {
        return prefs.getInt("preset", -1);
    }

    synchronized void usePreset(int index) {
        if (eq == null) {
            return;
        }
        try {
            eq.usePreset((short) index);
            SharedPreferences.Editor ed = prefs.edit();
            short n = eq.getNumberOfBands();
            for (short i = 0; i < n; i++) {
                ed.putInt("band" + i, eq.getBandLevel(i));
            }
            ed.putInt("preset", index);
            if (!prefs.getBoolean("eq_on", false)) {
                ed.putBoolean("eq_on", true);
                eq.setEnabled(true);
            }
            ed.apply();
        } catch (RuntimeException ignored) {
            // ничего
        }
    }

    synchronized boolean bassAvailable() {
        try {
            return bass != null && bass.getStrengthSupported();
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Сила баса от 0 до 1000. */
    synchronized int bass() {
        return prefs.getInt("bass", 0);
    }

    synchronized void setBass(int strength) {
        prefs.edit().putInt("bass", strength).apply();
        if (bass == null) {
            return;
        }
        try {
            bass.setStrength((short) strength);
            bass.setEnabled(strength > 0);
        } catch (RuntimeException ignored) {
            // ничего
        }
    }

    synchronized void reset() {
        int n = bands();
        SharedPreferences.Editor ed = prefs.edit();
        for (int i = 0; i < n; i++) {
            ed.putInt("band" + i, 0);
            if (eq != null) {
                try {
                    eq.setBandLevel((short) i, (short) 0);
                } catch (RuntimeException ignored) {
                    // ничего
                }
            }
        }
        ed.putInt("preset", -1);
        ed.putInt("bass", 0);
        ed.apply();
        if (bass != null) {
            try {
                bass.setStrength((short) 0);
                bass.setEnabled(false);
            } catch (RuntimeException ignored) {
                // ничего
            }
        }
    }
}
