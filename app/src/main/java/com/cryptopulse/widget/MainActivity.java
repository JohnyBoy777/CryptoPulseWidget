package com.cryptopulse.widget;
import android.app.Activity;
import android.os.Bundle;
import android.widget.TextView;
public class MainActivity extends Activity {
@Override public void onCreate(Bundle b){super.onCreate(b);
TextView v=new TextView(this);v.setPadding(40,80,40,40);
v.setText("Крипто Пульс\n\nУдерживайте пустое место на главном экране → Виджеты → Крипто Пульс.\n\nКурсы обновляются примерно раз в 30 минут, когда Android разрешает обновление.");
setContentView(v);}
}