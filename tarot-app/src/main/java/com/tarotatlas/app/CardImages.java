package com.tarotatlas.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.widget.ImageView;
import java.net.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.security.MessageDigest;

public class CardImages {
  private static final Map<String,String> RWS = new HashMap<>();
  private static final ExecutorService POOL = Executors.newFixedThreadPool(3);
  private static final Handler UI = new Handler(Looper.getMainLooper());
  static {
    RWS.put("Шут", "https://upload.wikimedia.org/wikipedia/commons/9/90/RWS_Tarot_00_Fool.jpg");
    RWS.put("Маг", "https://upload.wikimedia.org/wikipedia/commons/d/de/RWS_Tarot_01_Magician.jpg");
    RWS.put("Верховная Жрица", "https://upload.wikimedia.org/wikipedia/commons/8/88/RWS_Tarot_02_High_Priestess.jpg");
    RWS.put("Императрица", "https://upload.wikimedia.org/wikipedia/commons/d/d2/RWS_Tarot_03_Empress.jpg");
    RWS.put("Император", "https://upload.wikimedia.org/wikipedia/commons/c/c3/RWS_Tarot_04_Emperor.jpg");
    RWS.put("Иерофант", "https://upload.wikimedia.org/wikipedia/commons/8/8d/RWS_Tarot_05_Hierophant.jpg");
    RWS.put("Влюблённые", "https://upload.wikimedia.org/wikipedia/commons/d/db/RWS_Tarot_06_Lovers.jpg");
    RWS.put("Колесница", "https://upload.wikimedia.org/wikipedia/commons/9/9b/RWS_Tarot_07_Chariot.jpg");
    RWS.put("Сила", "https://upload.wikimedia.org/wikipedia/commons/f/f5/RWS_Tarot_08_Strength.jpg");
    RWS.put("Отшельник", "https://upload.wikimedia.org/wikipedia/commons/4/4d/RWS_Tarot_09_Hermit.jpg");
    RWS.put("Колесо Фортуны", "https://upload.wikimedia.org/wikipedia/commons/3/3c/RWS_Tarot_10_Wheel_of_Fortune.jpg");
    RWS.put("Справедливость", "https://upload.wikimedia.org/wikipedia/commons/e/e0/RWS_Tarot_11_Justice.jpg");
    RWS.put("Повешенный", "https://upload.wikimedia.org/wikipedia/commons/2/2b/RWS_Tarot_12_Hanged_Man.jpg");
    RWS.put("Смерть", "https://upload.wikimedia.org/wikipedia/commons/d/d7/RWS_Tarot_13_Death.jpg");
    RWS.put("Умеренность", "https://upload.wikimedia.org/wikipedia/commons/f/f8/RWS_Tarot_14_Temperance.jpg");
    RWS.put("Дьявол", "https://upload.wikimedia.org/wikipedia/commons/5/55/RWS_Tarot_15_Devil.jpg");
    RWS.put("Башня", "https://upload.wikimedia.org/wikipedia/commons/5/53/RWS_Tarot_16_Tower.jpg");
    RWS.put("Звезда", "https://upload.wikimedia.org/wikipedia/commons/d/db/RWS_Tarot_17_Star.jpg");
    RWS.put("Луна", "https://upload.wikimedia.org/wikipedia/commons/7/7f/RWS_Tarot_18_Moon.jpg");
    RWS.put("Солнце", "https://upload.wikimedia.org/wikipedia/commons/1/17/RWS_Tarot_19_Sun.jpg");
    RWS.put("Суд", "https://upload.wikimedia.org/wikipedia/commons/d/dd/RWS_Tarot_20_Judgement.jpg");
    RWS.put("Мир", "https://upload.wikimedia.org/wikipedia/commons/f/ff/RWS_Tarot_21_World.jpg");
    RWS.put("Туз Кубков", "https://upload.wikimedia.org/wikipedia/commons/3/36/Cups01.jpg");
    RWS.put("Двойка Кубков", "https://upload.wikimedia.org/wikipedia/commons/f/f8/Cups02.jpg");
    RWS.put("Тройка Кубков", "https://upload.wikimedia.org/wikipedia/commons/7/7a/Cups03.jpg");
    RWS.put("Четвёрка Кубков", "https://upload.wikimedia.org/wikipedia/commons/3/35/Cups04.jpg");
    RWS.put("Пятёрка Кубков", "https://upload.wikimedia.org/wikipedia/commons/d/d7/Cups05.jpg");
    RWS.put("Шестёрка Кубков", "https://upload.wikimedia.org/wikipedia/commons/1/17/Cups06.jpg");
    RWS.put("Семёрка Кубков", "https://upload.wikimedia.org/wikipedia/commons/a/ae/Cups07.jpg");
    RWS.put("Восьмёрка Кубков", "https://upload.wikimedia.org/wikipedia/commons/6/60/Cups08.jpg");
    RWS.put("Девятка Кубков", "https://upload.wikimedia.org/wikipedia/commons/2/24/Cups09.jpg");
    RWS.put("Десятка Кубков", "https://upload.wikimedia.org/wikipedia/commons/8/84/Cups10.jpg");
    RWS.put("Паж Кубков", "https://upload.wikimedia.org/wikipedia/commons/a/ad/Cups11.jpg");
    RWS.put("Рыцарь Кубков", "https://upload.wikimedia.org/wikipedia/commons/f/fa/Cups12.jpg");
    RWS.put("Королева Кубков", "https://upload.wikimedia.org/wikipedia/commons/6/62/Cups13.jpg");
    RWS.put("Король Кубков", "https://upload.wikimedia.org/wikipedia/commons/0/04/Cups14.jpg");
    RWS.put("Туз Пентаклей", "https://upload.wikimedia.org/wikipedia/commons/f/fd/Pents01.jpg");
    RWS.put("Двойка Пентаклей", "https://upload.wikimedia.org/wikipedia/commons/9/9f/Pents02.jpg");
    RWS.put("Тройка Пентаклей", "https://upload.wikimedia.org/wikipedia/commons/4/42/Pents03.jpg");
    RWS.put("Четвёрка Пентаклей", "https://upload.wikimedia.org/wikipedia/commons/3/35/Pents04.jpg");
    RWS.put("Пятёрка Пентаклей", "https://upload.wikimedia.org/wikipedia/commons/9/96/Pents05.jpg");
    RWS.put("Шестёрка Пентаклей", "https://upload.wikimedia.org/wikipedia/commons/a/a6/Pents06.jpg");
    RWS.put("Семёрка Пентаклей", "https://upload.wikimedia.org/wikipedia/commons/6/6a/Pents07.jpg");
    RWS.put("Восьмёрка Пентаклей", "https://upload.wikimedia.org/wikipedia/commons/4/49/Pents08.jpg");
    RWS.put("Девятка Пентаклей", "https://upload.wikimedia.org/wikipedia/commons/f/f0/Pents09.jpg");
    RWS.put("Десятка Пентаклей", "https://upload.wikimedia.org/wikipedia/commons/4/42/Pents10.jpg");
    RWS.put("Паж Пентаклей", "https://upload.wikimedia.org/wikipedia/commons/e/ec/Pents11.jpg");
    RWS.put("Рыцарь Пентаклей", "https://upload.wikimedia.org/wikipedia/commons/d/d5/Pents12.jpg");
    RWS.put("Королева Пентаклей", "https://upload.wikimedia.org/wikipedia/commons/8/88/Pents13.jpg");
    RWS.put("Король Пентаклей", "https://upload.wikimedia.org/wikipedia/commons/1/1c/Pents14.jpg");
    RWS.put("Туз Мечей", "https://upload.wikimedia.org/wikipedia/commons/1/1a/Swords01.jpg");
    RWS.put("Двойка Мечей", "https://upload.wikimedia.org/wikipedia/commons/9/9e/Swords02.jpg");
    RWS.put("Тройка Мечей", "https://upload.wikimedia.org/wikipedia/commons/0/02/Swords03.jpg");
    RWS.put("Четвёрка Мечей", "https://upload.wikimedia.org/wikipedia/commons/b/bf/Swords04.jpg");
    RWS.put("Пятёрка Мечей", "https://upload.wikimedia.org/wikipedia/commons/2/23/Swords05.jpg");
    RWS.put("Шестёрка Мечей", "https://upload.wikimedia.org/wikipedia/commons/2/29/Swords06.jpg");
    RWS.put("Семёрка Мечей", "https://upload.wikimedia.org/wikipedia/commons/3/34/Swords07.jpg");
    RWS.put("Восьмёрка Мечей", "https://upload.wikimedia.org/wikipedia/commons/a/a7/Swords08.jpg");
    RWS.put("Девятка Мечей", "https://upload.wikimedia.org/wikipedia/commons/2/2f/Swords09.jpg");
    RWS.put("Десятка Мечей", "https://upload.wikimedia.org/wikipedia/commons/d/d4/Swords10.jpg");
    RWS.put("Паж Мечей", "https://upload.wikimedia.org/wikipedia/commons/4/4c/Swords11.jpg");
    RWS.put("Рыцарь Мечей", "https://upload.wikimedia.org/wikipedia/commons/b/b0/Swords12.jpg");
    RWS.put("Королева Мечей", "https://upload.wikimedia.org/wikipedia/commons/d/d4/Swords13.jpg");
    RWS.put("Король Мечей", "https://upload.wikimedia.org/wikipedia/commons/3/33/Swords14.jpg");
    RWS.put("Туз Жезлов", "https://upload.wikimedia.org/wikipedia/commons/1/11/Wands01.jpg");
    RWS.put("Двойка Жезлов", "https://upload.wikimedia.org/wikipedia/commons/0/0f/Wands02.jpg");
    RWS.put("Тройка Жезлов", "https://upload.wikimedia.org/wikipedia/commons/f/ff/Wands03.jpg");
    RWS.put("Четвёрка Жезлов", "https://upload.wikimedia.org/wikipedia/commons/a/a4/Wands04.jpg");
    RWS.put("Пятёрка Жезлов", "https://upload.wikimedia.org/wikipedia/commons/9/9d/Wands05.jpg");
    RWS.put("Шестёрка Жезлов", "https://upload.wikimedia.org/wikipedia/commons/3/3b/Wands06.jpg");
    RWS.put("Семёрка Жезлов", "https://upload.wikimedia.org/wikipedia/commons/e/e4/Wands07.jpg");
    RWS.put("Восьмёрка Жезлов", "https://upload.wikimedia.org/wikipedia/commons/6/6b/Wands08.jpg");
    RWS.put("Девятка Жезлов", "https://upload.wikimedia.org/wikipedia/commons/4/4d/Tarot_Nine_of_Wands.jpg");
    RWS.put("Десятка Жезлов", "https://upload.wikimedia.org/wikipedia/commons/0/0b/Wands10.jpg");
    RWS.put("Паж Жезлов", "https://upload.wikimedia.org/wikipedia/commons/6/6a/Wands11.jpg");
    RWS.put("Рыцарь Жезлов", "https://upload.wikimedia.org/wikipedia/commons/1/16/Wands12.jpg");
    RWS.put("Королева Жезлов", "https://upload.wikimedia.org/wikipedia/commons/0/0d/Wands13.jpg");
    RWS.put("Король Жезлов", "https://upload.wikimedia.org/wikipedia/commons/c/ce/Wands14.jpg");
  }
  public static int available(){return RWS.size();}
  public static Bitmap cached(Context context,String deck,String card){
    if(!has(deck,card))return null;
    File target=new File(new File(context.getCacheDir(),"rws-images"),safe(card)+".jpg");
    if(!target.exists())return null;
    return BitmapFactory.decodeFile(target.getAbsolutePath());
  }
  public static boolean has(String deck,String card){
    return "Райдер — Уэйт — Смит".equals(deck) && RWS.containsKey(card);
  }
  public static void load(Context context,String deck,String card,ImageView image){
    String url=has(deck,card)?RWS.get(card):null;
    if(url==null)return;
    image.setTag(url);
    File target=new File(new File(context.getCacheDir(),"rws-images"),safe(card)+".jpg");
    Runnable apply=()->{ Bitmap bm=BitmapFactory.decodeFile(target.getAbsolutePath());if(bm!=null&&url.equals(image.getTag()))image.setImageBitmap(bm);};
    if(target.isFile()&&target.length()>1024){POOL.submit(()->UI.post(apply));return;}
    POOL.submit(()->{
      HttpURLConnection c=null;
      try{
        File dir=target.getParentFile();if(!dir.exists())dir.mkdirs();
        c=(HttpURLConnection)new URL(url).openConnection();
        c.setConnectTimeout(12000);c.setReadTimeout(15000);
        c.setRequestProperty("User-Agent","TarotAtlas/0.4 (Android personal educational app)");
        c.setInstanceFollowRedirects(true);
        if(c.getResponseCode()!=200)return;
        String ct=c.getContentType();if(ct==null||!ct.startsWith("image/"))return;
        File tmp=new File(dir,target.getName()+".tmp");
        try(InputStream in=c.getInputStream();FileOutputStream out=new FileOutputStream(tmp)){
          byte[] b=new byte[8192];int n,total=0;
          while((n=in.read(b))!=-1){total+=n;if(total>8000000)throw new IOException("Too large");out.write(b,0,n);}
        }
        if(tmp.length()>1024){tmp.renameTo(target);UI.post(apply);}
        else tmp.delete();
      }catch(Exception ignored){}finally{if(c!=null)c.disconnect();}
    });
  }
  private static String safe(String s){return Integer.toHexString(s.hashCode());}
}