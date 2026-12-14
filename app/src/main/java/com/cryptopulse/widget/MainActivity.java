package com.cryptopulse.widget;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.os.Bundle;
import android.widget.Toast;

/** Стартовый экран: кнопка «Добавить виджет» и ручное обновление курсов. */
public class MainActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        findViewById(R.id.btn_add).setOnClickListener(v -> addWidget());
        findViewById(R.id.btn_refresh).setOnClickListener(v -> {
            CryptoWidget.requestRefresh(this);
            Toast.makeText(this, R.string.refreshing, Toast.LENGTH_SHORT).show();
        });
    }

    private void addWidget() {
        AppWidgetManager manager = getSystemService(AppWidgetManager.class);
        if (manager != null && manager.isRequestPinAppWidgetSupported()) {
            manager.requestPinAppWidget(new ComponentName(this, CryptoWidget.class), null, null);
        } else {
            Toast.makeText(this, R.string.add_manual, Toast.LENGTH_LONG).show();
        }
    }
}
