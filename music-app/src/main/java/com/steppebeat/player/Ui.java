package com.steppebeat.player;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/** Мелкие помощники для экранов: размеры, всплывающие подсказки и стандартные окна. */
final class Ui {
    interface TextCallback {
        void onText(String text);
    }

    private Ui() {
    }

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static void toast(Context c, String text) {
        Toast.makeText(c, text, Toast.LENGTH_SHORT).show();
    }

    static void toastLong(Context c, String text) {
        Toast.makeText(c, text, Toast.LENGTH_LONG).show();
    }

    static AlertDialog.Builder dialog(Context c) {
        return new AlertDialog.Builder(c, R.style.AppDialog);
    }

    static void hideKeyboard(View v) {
        if (v == null) {
            return;
        }
        InputMethodManager imm = (InputMethodManager) v.getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.hideSoftInputFromWindow(v.getWindowToken(), 0);
        }
    }

    static void showKeyboard(final View v) {
        v.requestFocus();
        v.post(new Runnable() {
            @Override
            public void run() {
                InputMethodManager imm = (InputMethodManager) v.getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
                if (imm != null) {
                    imm.showSoftInput(v, InputMethodManager.SHOW_IMPLICIT);
                }
            }
        });
    }

    /** Окно с одной строкой ввода. Пустой текст не принимается. */
    static void askText(final Context c, String title, String hint, String initial, String positive, final TextCallback cb) {
        final EditText et = new EditText(c);
        et.setSingleLine(true);
        et.setHint(hint);
        et.setText(initial == null ? "" : initial);
        et.setSelection(et.getText().length());
        FrameLayout box = new FrameLayout(c);
        box.setPadding(dp(c, 22), dp(c, 6), dp(c, 22), 0);
        box.addView(et, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        final AlertDialog d = dialog(c)
                .setTitle(title)
                .setView(box)
                .setPositiveButton(positive, null)
                .setNegativeButton(R.string.cancel, null)
                .create();
        if (d.getWindow() != null) {
            d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        }
        d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String s = et.getText().toString().trim();
                if (s.isEmpty()) {
                    et.setError(c.getString(R.string.error_empty));
                    return;
                }
                d.dismiss();
                cb.onText(s);
            }
        });
        et.requestFocus();
    }

    static void confirm(Context c, String title, String message, String positive, boolean danger, final Runnable yes) {
        final AlertDialog d = dialog(c)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton(positive, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        yes.run();
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .create();
        d.show();
        if (danger) {
            d.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(c.getResources().getColor(R.color.danger, null));
        }
    }

    /** Список пунктов: подписи и действия идут парами. */
    static void choose(Context c, String title, final CharSequence[] labels, final Runnable[] actions) {
        AlertDialog.Builder b = dialog(c);
        if (title != null) {
            b.setTitle(title);
        }
        b.setItems(labels, new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                if (which >= 0 && which < actions.length && actions[which] != null) {
                    actions[which].run();
                }
            }
        });
        b.show();
    }

    /** Собирает меню из пунктов по одному и показывает списком. */
    static final class Menu {
        private final Context c;
        private final List<CharSequence> labels = new ArrayList<>();
        private final List<Runnable> actions = new ArrayList<>();

        Menu(Context c) {
            this.c = c;
        }

        Menu add(int labelRes, Runnable action) {
            return add(c.getString(labelRes), action);
        }

        Menu add(String label, Runnable action) {
            labels.add(label);
            actions.add(action);
            return this;
        }

        void show(String title) {
            choose(c, title, labels.toArray(new CharSequence[0]), actions.toArray(new Runnable[0]));
        }
    }
}
