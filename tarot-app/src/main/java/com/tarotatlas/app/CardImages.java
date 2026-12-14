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
  private static final Map<String,String> MARSEILLE = new HashMap<>();
  private static final ExecutorService POOL = Executors.newFixedThreadPool(5);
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
     MARSEILLE.put("Шут", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/00_Le_Mat.png");
    MARSEILLE.put("Маг", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/01_Le_Bateleur.png");
    MARSEILLE.put("Верховная Жрица", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/02_La_Papesse.png");
    MARSEILLE.put("Императрица", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/03_L_Imperatrice.png");
    MARSEILLE.put("Император", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/04_L_Empereur.png");
    MARSEILLE.put("Иерофант", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/05_Le_Pape.png");
    MARSEILLE.put("Влюблённые", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/06_L_Amoureux.png");
    MARSEILLE.put("Колесница", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/07_Le_Chariot.png");
    MARSEILLE.put("Справедливость", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/08_La_Justice.png");
    MARSEILLE.put("Отшельник", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/09_L_Ermite.png");
    MARSEILLE.put("Колесо Фортуны", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/10_La_Roue_de_Fortune.png");
    MARSEILLE.put("Сила", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/11_La_Force.png");
    MARSEILLE.put("Повешенный", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/12_Le_Pendu.png");
    MARSEILLE.put("Смерть", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/13_La_Mort.png");
    MARSEILLE.put("Умеренность", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/14_Temperance.png");
    MARSEILLE.put("Дьявол", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/15_Le_Diable.png");
    MARSEILLE.put("Башня", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/16_La_Maison_Dieu.png");
    MARSEILLE.put("Звезда", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/17_L_Etoile.png");
    MARSEILLE.put("Луна", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/18_La_Lune.png");
    MARSEILLE.put("Солнце", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/19_Le_Soleil.png");
    MARSEILLE.put("Суд", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/20_Le_Jugement.png");
    MARSEILLE.put("Мир", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/21_Le_Monde.png");
    MARSEILLE.put("Туз Кубков", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Cups01.png");
    MARSEILLE.put("Двойка Кубков", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Cups02.png");
    MARSEILLE.put("Тройка Кубков", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Cups03.png");
    MARSEILLE.put("Четвёрка Кубков", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Cups04.png");
    MARSEILLE.put("Пятёрка Кубков", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Cups05.png");
    MARSEILLE.put("Шестёрка Кубков", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Cups06.png");
    MARSEILLE.put("Семёрка Кубков", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Cups07.png");
    MARSEILLE.put("Восьмёрка Кубков", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Cups08.png");
    MARSEILLE.put("Девятка Кубков", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Cups09.png");
    MARSEILLE.put("Десятка Кубков", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Cups10.png");
    MARSEILLE.put("Паж Кубков", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Cups11.png");
    MARSEILLE.put("Рыцарь Кубков", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Cups12.png");
    MARSEILLE.put("Королева Кубков", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Cups13.png");
    MARSEILLE.put("Король Кубков", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Cups14.png");
    MARSEILLE.put("Туз Пентаклей", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Pents01.png");
    MARSEILLE.put("Двойка Пентаклей", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Pents02.png");
    MARSEILLE.put("Тройка Пентаклей", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Pents03.png");
    MARSEILLE.put("Четвёрка Пентаклей", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Pents04.png");
    MARSEILLE.put("Пятёрка Пентаклей", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Pents05.png");
    MARSEILLE.put("Шестёрка Пентаклей", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Pents06.png");
    MARSEILLE.put("Семёрка Пентаклей", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Pents07.png");
    MARSEILLE.put("Восьмёрка Пентаклей", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Pents08.png");
    MARSEILLE.put("Девятка Пентаклей", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Pents09.png");
    MARSEILLE.put("Десятка Пентаклей", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Pents10.png");
    MARSEILLE.put("Паж Пентаклей", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Pents11.png");
    MARSEILLE.put("Рыцарь Пентаклей", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Pents12.png");
    MARSEILLE.put("Королева Пентаклей", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Pents13.png");
    MARSEILLE.put("Король Пентаклей", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Pents14.png");
    MARSEILLE.put("Туз Мечей", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Swords01.png");
    MARSEILLE.put("Двойка Мечей", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Swords02.png");
    MARSEILLE.put("Тройка Мечей", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Swords03.png");
    MARSEILLE.put("Четвёрка Мечей", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Swords04.png");
    MARSEILLE.put("Пятёрка Мечей", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Swords05.png");
    MARSEILLE.put("Шестёрка Мечей", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Swords06.png");
    MARSEILLE.put("Семёрка Мечей", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Swords07.png");
    MARSEILLE.put("Восьмёрка Мечей", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Swords08.png");
    MARSEILLE.put("Девятка Мечей", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Swords09.png");
    MARSEILLE.put("Десятка Мечей", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Swords10.png");
    MARSEILLE.put("Паж Мечей", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Swords11.png");
    MARSEILLE.put("Рыцарь Мечей", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Swords12.png");
    MARSEILLE.put("Королева Мечей", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Swords13.png");
    MARSEILLE.put("Король Мечей", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Swords14.png");
    MARSEILLE.put("Туз Жезлов", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Wands01.png");
    MARSEILLE.put("Двойка Жезлов", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Wands02.png");
    MARSEILLE.put("Тройка Жезлов", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Wands03.png");
    MARSEILLE.put("Четвёрка Жезлов", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Wands04.png");
    MARSEILLE.put("Пятёрка Жезлов", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Wands05.png");
    MARSEILLE.put("Шестёрка Жезлов", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Wands06.png");
    MARSEILLE.put("Семёрка Жезлов", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Wands07.png");
    MARSEILLE.put("Восьмёрка Жезлов", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Wands08.png");
    MARSEILLE.put("Девятка Жезлов", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Wands09.png");
    MARSEILLE.put("Десятка Жезлов", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Wands10.png");
    MARSEILLE.put("Паж Жезлов", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Wands11.png");
    MARSEILLE.put("Рыцарь Жезлов", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Wands12.png");
    MARSEILLE.put("Королева Жезлов", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Wands13.png");
    MARSEILLE.put("Король Жезлов", "https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/marseille/720px/Wands14.png");
  }
  public static LinkedHashMap<String,String> deckImages(String deck){
    if("Райдер — Уэйт — Смит".equals(deck))return new LinkedHashMap<>(RWS);
    if("Марсельское Таро".equals(deck))return new LinkedHashMap<>(MARSEILLE);
    return DeckLibrary.get(deck);
  }
  public static int available(){
    int n=RWS.size()+MARSEILLE.size();
    for(Map<String,String> m:DeckLibrary.CATALOG.values())n+=m.size();
    return n;
  }
  public static int count(String deck){Map<String,String> m=deckImages(deck);return m==null?0:m.size();}
  public static boolean has(String deck,String card){
    Map<String,String> m=deckImages(deck);return m!=null&&m.containsKey(card);
  }
  public static boolean hasDeck(String deck){return deckImages(deck)!=null;}
  private static String safe(String s){return Integer.toHexString(s.hashCode());}
  private static File file(Context ctx,String deck,String card){
    return new File(new File(ctx.getFilesDir(),"tarot-illustrations"),safe(deck+"|"+card)+".img");
  }
  public static long storageUsed(Context context){
    File dir=new File(context.getFilesDir(),"tarot-illustrations");long size=0;
    File[] files=dir.listFiles();if(files!=null)for(File f:files)if(f.isFile())size+=f.length();return size;
  }
  public interface DownloadListener { void onProgress(int downloaded,int total,String status); }
  public static void downloadDeck(Context context,String deck,DownloadListener listener){
    Map<String,String> m=deckImages(deck);
    if(m==null){UI.post(()->listener.onProgress(0,0,"Колода без архива изображений"));return;}
    POOL.submit(()->{
      int done=0,errors=0,total=m.size();
      for(Map.Entry<String,String> e:m.entrySet()){
        File dest=file(context,deck,e.getKey());
        if(!dest.isFile()||dest.length()<1024){
          if(storageUsed(context)>1024L*1024*1024 || !downloadOne(e.getValue(),dest))errors++;
        }
        final int complete=++done,failed=errors;
        if(done%4==0||done==total)UI.post(()->listener.onProgress(complete,total,
            "Скачано "+complete+" из "+total+(failed>0?" • ошибки: "+failed:"")));
      }
      final int failed=errors;
      UI.post(()->listener.onProgress(total,total,failed==0?"Колода доступна офлайн":"Недоступные изображения: "+failed+". Повторите позже."));
    });
  }
  private static final android.util.LruCache<String,Bitmap> MEMORY =
      new android.util.LruCache<String,Bitmap>(12*1024*1024){
        @Override protected int sizeOf(String key,Bitmap bmp){return bmp.getByteCount();}
      };
  private static final java.util.Set<String> ACTIVE=java.util.Collections.synchronizedSet(new java.util.HashSet<String>());
  public static Bitmap cached(Context ctx,String deck,String card){
    String key=deck+"|"+card;
    Bitmap bm=MEMORY.get(key);
    if(bm!=null)return bm;
    File target=file(ctx,deck,card);
    if(!target.isFile())return bundledThumb(ctx,key);
    return scaled(target,1100);
  }
  private static Bitmap scaled(File f,int size){
    try{
      BitmapFactory.Options options=new BitmapFactory.Options();
      options.inJustDecodeBounds=true;BitmapFactory.decodeFile(f.getAbsolutePath(),options);
      int sample=1;while(options.outWidth/sample>size*2||options.outHeight/sample>size*3)sample*=2;
      options.inSampleSize=Math.max(1,sample);options.inJustDecodeBounds=false;
      return BitmapFactory.decodeFile(f.getAbsolutePath(),options);
    }catch(Exception e){return null;}
  }
  private static Bitmap bundledThumb(Context ctx,String key){
    try(InputStream in=ctx.getAssets().open("thumbs/"+safe(key)+".webp")){
      return BitmapFactory.decodeStream(in);
    }catch(Exception ignored){return null;}
  }
    private static String assetName(String deck){
    switch(deck){
      case "Райдер — Уэйт — Смит":return "rws";
      case "Марсельское Таро":return "marseille";
      case "Soimoi Tarot":return "soimoi";
      case "Сола Буска":return "sola";
      case "Большая Эттейла":return "etteilla";
      case "Таро Вьевиля":return "vieville";
      case "Висконти — Сфорца":return "visconti";
      case "Таро Освальда Вирта":return "wirth";
      case "Таро Нуво":return "nouveau";
      default:return null;
    }
  }
  public static void loadCover(Context ctx,String deck,String card,ImageView image){
    String asset=assetName(deck);
    if(asset!=null){
      try(InputStream in=ctx.getAssets().open("covers/"+asset+".webp")){
        Bitmap bm=BitmapFactory.decodeStream(in);
        if(bm!=null){image.setImageBitmap(bm);return;}
      }catch(Exception ignored){}
    }
    load(ctx,deck,card,image);
  }
    public static void load(Context ctx,String deck,String card,ImageView image){
    Map<String,String> m=deckImages(deck);if(m==null)return;
    String url=m.get(card);if(url==null)return;
    String key=deck+"|"+card;image.setTag(key);
    Bitmap memory=MEMORY.get(key);
    if(memory!=null){image.setImageBitmap(memory);return;}
    Bitmap preview=bundledThumb(ctx,key);
    if(preview!=null)image.setImageBitmap(preview);
    POOL.submit(()->{
      File target=file(ctx,deck,card);
      if(!target.exists()||target.length()<1024){
        synchronized(ACTIVE){if(ACTIVE.contains(key))return;ACTIVE.add(key);}
        try{if(storageUsed(ctx)<1024L*1024*1024)downloadOne(url,target);}
        finally{ACTIVE.remove(key);}
      }
      Bitmap bitmap=scaled(target,540);
      if(bitmap!=null){MEMORY.put(key,bitmap);UI.post(()->{if(key.equals(image.getTag()))image.setImageBitmap(bitmap);});}
    });
  }
  private static boolean downloadOne(String url,File dest){
    HttpURLConnection connection=null;
    try{
      File dir=dest.getParentFile();if(!dir.exists()&&!dir.mkdirs())return false;
      connection=(HttpURLConnection)new URL(url).openConnection();
      connection.setConnectTimeout(8000);connection.setReadTimeout(14000);
      connection.setRequestProperty("User-Agent","TarotAtlas/0.6 (+personal library)");
      connection.setInstanceFollowRedirects(true);
      if(connection.getResponseCode()!=200)return false;
      if(connection.getContentType()==null||!connection.getContentType().toLowerCase(java.util.Locale.ROOT).startsWith("image/"))return false;
      File part=new File(dir,dest.getName()+".part");
      try(InputStream in=connection.getInputStream();FileOutputStream out=new FileOutputStream(part)){
        byte[] buffer=new byte[16384];int n,total=0;
        while((n=in.read(buffer))!=-1){total+=n;if(total>7000000)throw new IOException("Image limit");out.write(buffer,0,n);}
      }
      if(part.length()<1024){part.delete();return false;}
      if(!part.renameTo(dest)){part.delete();return false;}
      return true;
    }catch(Exception ex){return false;}
    finally{if(connection!=null)connection.disconnect();}
  }
}
