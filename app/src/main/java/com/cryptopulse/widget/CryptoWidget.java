package com.cryptopulse.widget;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;
import org.json.JSONObject;
import java.net.HttpURLConnection;
import java.net.URL;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.text.SimpleDateFormat;
import java.util.Date;
public class CryptoWidget extends AppWidgetProvider {
@Override public void onUpdate(Context c, AppWidgetManager manager, int[] ids){
final android.content.BroadcastReceiver.PendingResult pending=goAsync();
Executors.newSingleThreadExecutor().execute(()->{
try{
URL url=new URL("https://api.coingecko.com/api/v3/simple/price?ids=bitcoin,ethereum,tron&vs_currencies=usd&include_24hr_change=true");
HttpURLConnection con=(HttpURLConnection)url.openConnection();con.setConnectTimeout(10000);con.setReadTimeout(10000);
try(InputStream in=con.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);
JSONObject data=new JSONObject(out.toString("UTF-8"));
for(int id:ids){
RemoteViews rv=new RemoteViews(c.getPackageName(),R.layout.widget);
rv.setTextViewText(R.id.btc,format("BTC",data.getJSONObject("bitcoin")));
rv.setTextViewText(R.id.eth,format("ETH",data.getJSONObject("ethereum")));
rv.setTextViewText(R.id.trx,format("TRX",data.getJSONObject("tron")));
rv.setTextViewText(R.id.status,"Обновлено: "+new SimpleDateFormat("HH:mm",Locale.getDefault()).format(new Date()));
manager.updateAppWidget(id,rv);
}
}finally{con.disconnect();}
}catch(Exception e){for(int id:ids){RemoteViews rv=new RemoteViews(c.getPackageName(),R.layout.widget);
rv.setTextViewText(R.id.status,"Нет данных · повторим позже");manager.partiallyUpdateAppWidget(id,rv);}}
finally{pending.finish();}
});
}
private static String format(String symbol,JSONObject obj){
double price=obj.optDouble("usd",Double.NaN);
double change=obj.optDouble("usd_24h_change",Double.NaN);
return symbol+"  "+(Double.isNaN(price)?"—":String.format(Locale.US,price<1?"$%.5f":"$%,.2f",price))+
"  "+(Double.isNaN(change)?"":String.format(Locale.US,"%+.2f%%",change));
}
}