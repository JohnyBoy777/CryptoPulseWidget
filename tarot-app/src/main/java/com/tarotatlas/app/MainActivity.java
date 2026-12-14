package com.tarotatlas.app;

import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.provider.MediaStore;
import android.view.*;
import android.widget.*;
import android.text.*;
import android.text.method.*;
import android.text.TextUtils;
import org.json.*;
import java.util.*;
import java.io.*;

public class MainActivity extends Activity {
  final int BG=0xff0f101c, PANEL=0xff201c2b, GOLD=0xffe6bc73, TEXT=0xfffaf1e7, MUTED=0xffc7b9ac, RED=0xfff0a3b0;
  LinearLayout root, body, bar, drawer; ScrollView scroll; FrameLayout shell; View scrim; ArrayList<String> activeSpread=new ArrayList<>();
  android.content.SharedPreferences prefs;
  String deck="Райдер — Уэйт — Смит", selected="Шут", query="", section="dashboard", storyNote="", pickedUri="";
  HashSet<String> favorites=new HashSet<>();
  Map<String,String> photos=new HashMap<>(), notes=new HashMap<>();
  ArrayList<String> ownDecks=new ArrayList<>();
  Map<String,ArrayList<String>> ownCards=new LinkedHashMap<>();
  final String[] DECKS=DeckLibrary.TITLES;
  final String[] MAJ={"Шут","Маг","Верховная Жрица","Императрица","Император","Иерофант","Влюблённые","Колесница","Сила","Отшельник","Колесо Фортуны","Справедливость","Повешенный","Смерть","Умеренность","Дьявол","Башня","Звезда","Луна","Солнце","Суд","Мир"};
  final String[] KEY={"новое начало • свобода • доверие","воля • ресурсы • действие","интуиция • тайна • тишина","забота • рост • творчество","структура • ответственность • опора","традиция • наставничество • ценности","выбор • близость • согласие","движение • решимость • управление","мягкая сила • терпение • смелость","поиск ответа • уединение • мудрость","циклы • перемены • шанс","равновесие • честность • последствия","пауза • новый взгляд • принятие","завершение • трансформация • обновление","мера • исцеление • гармония","привязанность • искушение • власть","освобождение • разрушение старого","надежда • вдохновение • доверие","неясность • чувствительность • сны","ясность • тепло • радость","пробуждение • призвание • переоценка","целостность • завершённость • путь"};
  final String[] MEAN={
 "Сделайте первый шаг, даже если путь пока неизвестен. Исследуйте возможности и сохраняйте любопытство.",
 "Вы уже располагаете инструментами, необходимыми для начала. Сформулируйте намерение и действуйте.",
 "Не все ответы находятся снаружи. Доверьтесь наблюдению, интуиции и внутренней тишине.",
 "Создавайте условия для роста. Забота о себе и творческий подход открывают новые возможности.",
 "Пора выстроить ясные границы и надёжную структуру. Зрелое лидерство начинается с ответственности.",
 "Присмотритесь к убеждениям, традициям и наставникам. Найдите опору, не теряя собственный голос.",
 "Важен осознанный выбор, а не только притяжение. Сопоставьте поступки со своими ценностями.",
 "Обозначьте направление и сохраняйте управление. Напряжённые силы можно объединить общей целью.",
 "Настоящая сила проявляется в мягкости и самообладании. Отнеситесь к страху с терпением.",
 "Дайте себе время для размышления. Тихое исследование может принести более честный ответ.",
 "Ситуация меняется, и не всё находится под контролем. Замечайте открывающиеся возможности.",
 "Оцените факты и последствия. Справедливость требует ясности, ответственности и баланса.",
 "Пауза не всегда означает поражение. Попробуйте посмотреть на происходящее под другим углом.",
 "Старый этап подходит к концу. Освободите пространство для нового, даже если переход непрост.",
 "Ищите срединный путь. Небольшие последовательные шаги помогают восстановить равновесие.",
 "Заметьте, что удерживает вас: привычки, страхи или зависимости. Осознанность возвращает выбор.",
 "Устаревшая конструкция больше не выдерживает правды. После перемен можно выстроить более честную опору.",
 "Постепенно возвращаются надежда и вдохновение. Доверяйте восстановлению, не торопя результат.",
 "Не спешите принимать тени за факты. Исследуйте чувства, сомнения и скрытые мотивы.",
 "Наступает время ясности, радости и открытости. Делитесь успехами и замечайте светлую сторону.",
 "Пересмотрите старые решения и услышите внутренний зов. Есть шанс начать следующий этап осознаннее.",
 "Один цикл завершён. Признайте пройденный путь и определите новую перспективу."
  };
  final String[] SUITS={"Жезлов","Кубков","Мечей","Пентаклей"};
  final String[] RANKS={"Туз","Двойка","Тройка","Четвёрка","Пятёрка","Шестёрка","Семёрка","Восьмёрка","Девятка","Десятка","Паж","Рыцарь","Королева","Король"};
  final String[] THEMES={"вдохновение, инициатива и энергия","чувства, отношения и эмоциональная близость","мысли, решения и сложные разговоры","деньги, тело, работа и практические результаты"};
  final String[] RANK_MEAN={"Начало нового импульса.","Выбор направления и первые шаги.","Развитие замысла и сотрудничество.","Укрепление опоры и устойчивость.","Испытание, которое требует пересмотра.","Переход к более спокойному этапу.","Защита ценного и обозначение границ.","Ускорение событий и концентрация.","Зрелость опыта и личная устойчивость.","Итог цикла, результаты и ответственность.","Любознательность и открытость знаниям.","Смелое движение к цели.","Забота, внутреннее понимание и зрелость.","Мастерство, лидерство и разумное распоряжение ресурсами."};
  @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);prefs=getSharedPreferences("atlas-v1",MODE_PRIVATE);restore();showDashboard();}
  void restore(){try{JSONArray a=new JSONArray(prefs.getString("fav","[]"));for(int i=0;i<a.length();i++)favorites.add(a.getString(i));a=new JSONArray(prefs.getString("decks","[]"));for(int i=0;i<a.length();i++)ownDecks.add(a.getString(i));JSONObject o=new JSONObject(prefs.getString("photos","{}"));Iterator<String> it=o.keys();while(it.hasNext()){String k=it.next();photos.put(k,o.getString(k));}o=new JSONObject(prefs.getString("notes","{}"));it=o.keys();while(it.hasNext()){String k=it.next();notes.put(k,o.getString(k));}o=new JSONObject(prefs.getString("custom-cards","{}"));it=o.keys();while(it.hasNext()){String k=it.next();JSONArray cards=o.getJSONArray(k);ArrayList<String> list=new ArrayList<>();for(int j=0;j<cards.length();j++)list.add(cards.getString(j));ownCards.put(k,list);}}catch(Exception ignored){}}
  void store(){try{JSONObject p=new JSONObject(),n=new JSONObject();for(String k:photos.keySet())p.put(k,photos.get(k));for(String k:notes.keySet())n.put(k,notes.get(k));JSONObject u=new JSONObject();for(String k:ownCards.keySet())u.put(k,new JSONArray(ownCards.get(k)));prefs.edit().putString("custom-cards",u.toString()).putString("fav",new JSONArray(favorites).toString()).putString("decks",new JSONArray(ownDecks).toString()).putString("photos",p.toString()).putString("notes",n.toString()).apply();}catch(Exception ignored){}}
  GradientDrawable shape(int color,int stroke,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));if(stroke!=0)d.setStroke(dp(1),stroke);return d;}
  int dp(float x){return (int)(getResources().getDisplayMetrics().density*x+.5f);}
  TextView text(String s,int size,int color,boolean bold){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);v.setLineSpacing(dp(2),1.08f);if(bold)v.setTypeface(null,1);return v;}
  void pad(View v,int t,int l,int b,int r){v.setPadding(dp(l),dp(t),dp(r),dp(b));}
  void add(LinearLayout parent,View child){parent.addView(child,new LinearLayout.LayoutParams(-1,-2));}
  LinearLayout column(){LinearLayout v=new LinearLayout(this);v.setOrientation(1);return v;}
  LinearLayout row(){LinearLayout v=new LinearLayout(this);v.setOrientation(0);v.setGravity(Gravity.CENTER_VERTICAL);return v;}
  void gap(LinearLayout p,int h){View v=new View(this);p.addView(v,new LinearLayout.LayoutParams(1,dp(h)));}
  LinearLayout tile(){LinearLayout v=column();pad(v,15,16,15,16);v.setBackground(shape(PANEL,0xff463b4a,18));return v;}
  TextView action(String label,Runnable task){TextView a=text(label,14,GOLD,true);a.setGravity(Gravity.CENTER);pad(a,10,14,10,14);a.setBackground(shape(0xff352a35,0xff75604b,12));a.setOnClickListener(v->task.run());return a;}
  void init(String title,String subtitle){
    shell=new FrameLayout(this);
    root=column();root.setBackgroundColor(BG);shell.addView(root,new FrameLayout.LayoutParams(-1,-1));
    setContentView(shell);
    LinearLayout top=column();pad(top,10,17,12,17);top.setBackgroundColor(0xff191625);
    LinearLayout head=row();
    TextView menu=text("☰",28,GOLD,false);menu.setGravity(Gravity.CENTER);pad(menu,6,10,6,14);
    head.addView(menu,new LinearLayout.LayoutParams(dp(55),dp(48)));
    menu.setOnClickListener(v->openDrawer());
    LinearLayout brand=column();head.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
    add(brand,text("✦  ТАРО АТЛАС",14,GOLD,true));
    add(brand,text("Личная библиотека",11,MUTED,false));
    ImageView crest=new ImageView(this);crest.setImageResource(com.tarotatlas.app.R.drawable.priestess_icon);
    crest.setScaleType(ImageView.ScaleType.CENTER_CROP);
    LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(dp(45),dp(45));head.addView(crest,cp);
    add(top,head);gap(top,10);
    add(top,text(title,25,TEXT,true));
    if(subtitle!=null)add(top,text(subtitle,12,MUTED,false));
    add(root,top);
    scroll=new ScrollView(this);scroll.setFillViewport(true);body=column();pad(body,12,16,35,16);
    scroll.addView(body);
    root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
    bar=row();pad(bar,8,7,10,7);bar.setBackgroundColor(0xff191625);add(root,bar);nav();
  }
  void nav(){
    bar.removeAllViews();
    String[] labels={"⌂  Главная","✦  Колоды","▣  Мои","☾  Расклады"};
    Runnable[] acts={()->showDashboard(),()->showHome(),()->showMyDecks(),()->showSpreads()};
    for(int i=0;i<labels.length;i++){
      final Runnable r=acts[i];TextView t=text(labels[i],11,GOLD,true);
      t.setGravity(Gravity.CENTER);pad(t,12,4,12,4);
      bar.addView(t,new LinearLayout.LayoutParams(0,-2,1));t.setOnClickListener(v->r.run());
    }
  }
  void openDrawer(){
    if(drawer!=null)return;
    scrim=new View(this);scrim.setBackgroundColor(0xbb05040d);
    shell.addView(scrim,new FrameLayout.LayoutParams(-1,-1));scrim.setOnClickListener(v->closeDrawer());
    ScrollView sc=new ScrollView(this);sc.setFillViewport(true);
    drawer=column();drawer.setBackgroundColor(0xff201b2a);pad(drawer,22,18,20,18);
    FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(dp(300),-1,Gravity.START);
    shell.addView(sc,lp);sc.addView(drawer);
    ImageView priestess=new ImageView(this);priestess.setImageResource(com.tarotatlas.app.R.drawable.priestess_icon);
    priestess.setScaleType(ImageView.ScaleType.CENTER_CROP);
    drawer.addView(priestess,new LinearLayout.LayoutParams(dp(104),dp(104)));
    gap(drawer,15);add(drawer,text("✦  ТАРО АТЛАС",21,GOLD,true));gap(drawer,4);
    add(drawer,text("Личная библиотека и творческая студия",12,MUTED,false));
    gap(drawer,17);
    drawerItem("⌂  Главная",()->showDashboard());
    drawerItem("✦  Все колоды",()->showHome());
    drawerItem("▣  Мои колоды",()->showMyDecks());
    drawerItem("☾  Расклады",()->showSpreads());
    drawerItem("★  Избранное",()->showFavorites());
    drawerItem("✧  Карта дня",()->random());
    drawerItem("✎  Дневник раскладов",()->showJournal());
    drawerItem("◇  Словарь Таро",()->showGlossary());
    drawerItem("▣  Таро-студия",()->showStudio());
    drawerItem("⚙  Настройки и копии",()->showSettings());
    drawerItem("ⓘ  Источники изображений",()->showCredits());
    gap(drawer,18);
    add(drawer,text("Бесплатно • без регистрации и платежей",12,MUTED,false));
  }
  void closeDrawer(){
    if(drawer==null)return;
    shell.removeView((View)drawer.getParent());shell.removeView(scrim);
    drawer=null;scrim=null;
  }
  void drawerItem(String label,Runnable action){
    TextView item=text(label,16,TEXT,false);pad(item,15,8,15,8);
    item.setBackground(shape(0xff2d2738,0xff504457,12));add(drawer,item);gap(drawer,7);
    item.setOnClickListener(v->{closeDrawer();action.run();});
  }
  void showDashboard(){
    section="dashboard";init("Добро пожаловать","Мистическая мастерская, созданная для вдохновения");
    LinearLayout hero=tile();
    ImageView image=new ImageView(this);image.setImageResource(com.tarotatlas.app.R.drawable.priestess_icon);
    image.setScaleType(ImageView.ScaleType.CENTER_CROP);
    hero.addView(image,new LinearLayout.LayoutParams(-1,dp(200)));
    gap(hero,15);add(hero,text("Верховная Жрица",23,GOLD,true));
    gap(hero,6);add(hero,text("Интуиция • знания • сокровенные смыслы",13,MUTED,false));
    gap(hero,11);add(hero,action("✧  Открыть карту дня",()->random()));
    add(body,hero);gap(body,12);
    LinearLayout counts=tile();add(counts,text("Ваша библиотека",19,GOLD,true));
    gap(counts,8);add(counts,text(DeckLibrary.TITLES.length+" иллюстрированных колод · "+CardImages.available()+" изображений",15,TEXT,true));
    add(counts,text(favorites.size()+" в избранном • "+photos.size()+" пользовательских фото",12,MUTED,false));add(body,counts);gap(body,12);
    LinearLayout quick=tile();add(quick,text("Быстрый доступ",19,GOLD,true));gap(quick,10);
    add(quick,action("✦  Просмотреть колоды",()->showHome()));gap(quick,8);add(quick,action("▣  Мои колоды",()->showMyDecks()));gap(quick,8);
    add(quick,action("☾  Сделать расклад",()->showSpreads()));gap(quick,8);
    add(quick,action("✎  Записать в дневник",()->newJournalEntry()));gap(quick,8);
    add(quick,action("▣  Создать сторис",()->showStudio()));add(body,quick);
    gap(body,12);add(body,text("Верховная Жрица напоминает: иногда лучший ответ приходит в тишине.",14,MUTED,false));
  }
  void showSpreads(){
    section="spreads";init("Расклады","Выберите схему и исследуйте значения карт");
    LinearLayout intro=tile();add(intro,text("☾  Ваша практика",19,GOLD,true));
    gap(intro,7);add(intro,text("Карты выбираются случайно. Это инструмент для размышления, а не достоверное предсказание.",13,MUTED,false));
    gap(intro,10);add(intro,action("✧  Одна карта",()->deal(1)));
    gap(intro,8);add(intro,action("☾  Три карты: прошлое, настоящее, перспектива",()->deal(3)));
    gap(intro,8);add(intro,action("✦  Пять карт: глубокий расклад",()->deal(5)));
    add(body,intro);gap(body,12);
    if(!activeSpread.isEmpty())drawSpread();
  }
  void deal(int count){
    activeSpread.clear();ArrayList<String> pool=cards();if(pool.size()<count){deck=DECKS[0];pool=cards();}Collections.shuffle(pool);
    for(int i=0;i<count;i++)activeSpread.add(pool.get(i));
    showSpreads();
  }
  void drawSpread(){
    LinearLayout result=tile();add(result,text("Ваш расклад",21,GOLD,true));gap(result,10);
    String[] three={"Прошлое","Настоящее","Возможная перспектива"};
    String[] five={"Ситуация","Что помогает","Что мешает","На что обратить внимание","Возможное направление"};
    int k=0;
    for(String c:activeSpread){
      final String cardName=c;
      String label=activeSpread.size()==3?three[k]:activeSpread.size()==5?five[k]:"Карта дня";
      add(result,text((k+1)+". "+label,12,MUTED,true));gap(result,4);
      add(result,text("✦  "+c,19,GOLD,true));gap(result,5);
      add(result,text(meaningFor(c),14,TEXT,false));gap(result,10);
      add(result,action("Посмотреть карту",()->{selected=cardName;showCard();}));gap(result,13);
      k++;
    }
    add(result,action("✎  Сохранить расклад в дневник",()->saveSpread()));
    add(body,result);
  }
  String meaningFor(String c){
    String old=selected;selected=c;String m=meaning();selected=old;return m;
  }
  JSONArray journal(){
    try{return new JSONArray(prefs.getString("journal","[]"));}
    catch(Exception e){return new JSONArray();}
  }
  void saveSpread(){
    StringBuilder b=new StringBuilder();
    for(int i=0;i<activeSpread.size();i++)b.append(i+1).append(". ").append(activeSpread.get(i)).append(": ").append(meaningFor(activeSpread.get(i))).append("\n\n");
    addJournal("Расклад на "+activeSpread.size()+" карт",b.toString());
  }
  void addJournal(String title,String content){
    try{
      JSONArray a=journal();JSONObject e=new JSONObject();
      e.put("title",title);e.put("body",content);
      e.put("date",new java.text.SimpleDateFormat("dd.MM.yyyy HH:mm",Locale.getDefault()).format(new Date()));
      a.put(e);prefs.edit().putString("journal",a.toString()).apply();
      showJournal();Toast.makeText(this,"Записано в дневник",Toast.LENGTH_SHORT).show();
    }catch(Exception e){Toast.makeText(this,"Ошибка записи",Toast.LENGTH_SHORT).show();}
  }
  void newJournalEntry(){
    LinearLayout input=column();pad(input,8,18,8,18);
    EditText title=new EditText(this);title.setHint("Тема или вопрос");add(input,title);
    EditText details=new EditText(this);details.setHint("Мысли, трактовки, наблюдения");details.setMinLines(5);add(input,details);
    new AlertDialog.Builder(this).setTitle("Новая запись").setView(input).setNegativeButton("Отмена",null)
    .setPositiveButton("Сохранить",(d,w)->addJournal(title.getText().toString(),details.getText().toString())).show();
  }
  void showJournal(){
    section="journal";init("Дневник","Собственные наблюдения, вопросы и расклады");
    add(body,action("＋  Новая запись",()->newJournalEntry()));gap(body,12);
    JSONArray a=journal();
    if(a.length()==0)add(body,text("Пока записей нет. Добавьте первую мысль или сохраните расклад.",14,MUTED,false));
    for(int i=a.length()-1;i>=0;i--){
      JSONObject e=a.optJSONObject(i);if(e==null)continue;final int at=i;
      LinearLayout entry=tile();add(entry,text(e.optString("date"),12,GOLD,false));gap(entry,4);
      add(entry,text(e.optString("title","Без названия"),17,TEXT,true));gap(entry,8);
      String raw=e.optString("body");add(entry,text(raw.length()>240?raw.substring(0,240)+"…":raw,13,MUTED,false));gap(entry,9);
      add(entry,action("Открыть запись",()->openJournal(at)));add(body,entry);gap(body,9);
    }
  }
  void openJournal(int index){
    JSONObject e=journal().optJSONObject(index);if(e==null)return;
    section="journal-detail";init(e.optString("title"),e.optString("date"));add(body,action("‹  К дневнику",()->showJournal()));gap(body,12);
    LinearLayout entry=tile();add(entry,text(e.optString("body"),15,TEXT,false));add(body,entry);
    gap(body,12);add(body,action("Удалить запись",()->new AlertDialog.Builder(this)
      .setTitle("Удалить запись?").setNegativeButton("Отмена",null).setPositiveButton("Удалить",(d,w)->{
        JSONArray a=journal(),b=new JSONArray();for(int i=0;i<a.length();i++)if(i!=index)b.put(a.opt(i));
        prefs.edit().putString("journal",b.toString()).apply();showJournal();
      }).show()));
  }
  void showGlossary(){
    section="glossary";init("Словарь Таро","Понятные объяснения терминов");
    String[][] terms={
      {"Старшие арканы","22 карты, отражающие универсальные жизненные темы, повороты и архетипы."},
      {"Младшие арканы","56 карт четырёх мастей, связанные с повседневными переживаниями и действиями."},
      {"Жезлы","Символика энергии, идей, творчества и инициативы."},
      {"Кубки","Чувства, близость, взаимоотношения и интуиция."},
      {"Мечи","Мышление, решения, общение и конфликты."},
      {"Пентакли","Практические дела, ресурсы, здоровье и материальная устойчивость."},
      {"Прямое положение","Один из традиционных способов прочтения символики карты."},
      {"Перевёрнутое положение","Вариант прочтения, часто связанный с блокировкой или переизбытком значения."},
      {"Сигнификатор","Карта, используемая как условное обозначение человека или темы расклада."},
      {"Расклад","Схема позиций карт, задающая вопросы для интерпретации."},
      {"Интуитивное чтение","Личная трактовка символов с учётом опыта, контекста и ассоциаций."}
    };
    for(String[] t:terms){LinearLayout item=tile();add(item,text(t[0],18,GOLD,true));gap(item,5);add(item,text(t[1],14,TEXT,false));add(body,item);gap(body,9);}
  }
  void showSettings(){
    section="settings";init("Настройки и данные","Полный контроль над личной коллекцией");
    LinearLayout info=tile();add(info,text("Ваши данные",20,GOLD,true));gap(info,9);
    add(info,text("Колоды: "+allDecks().size()+"\nИзбранное: "+favorites.size()+"\nСнимки карт: "+photos.size()+"\nЗаписи дневника: "+journal().length()+"\nОфлайн-изображения: "+(CardImages.storageUsed(this)/1048576)+" МБ / 1024 МБ",15,TEXT,false));
    gap(info,13);add(info,text("Всё хранится на телефоне. Нет аккаунтов, рекламы и подписки.",13,MUTED,false));add(body,info);gap(body,12);
    LinearLayout backup=tile();add(backup,text("Резервная копия",19,GOLD,true));gap(backup,7);
    add(backup,text("Экспортирует колоды, тексты, избранное и дневник в JSON. Сами фотографии не копируются: храните их отдельно.",12,MUTED,false));gap(backup,12);
    add(backup,action("↓  Сохранить резервную копию",()->startBackup()));gap(backup,8);
    add(backup,action("↑  Восстановить из копии",()->startRestore()));add(body,backup);gap(body,12);
    add(body,text("Версия 0.6 · TAROT ATLAS\n9 иллюстрированных колод + личные фото + творческая студия.",12,MUTED,false));
  }
  void showCredits(){
    section="credits";init("Источники иллюстраций","Происхождение изображений и условия использования");
    LinearLayout notice=tile();
    add(notice,text("Архивные изображения",19,GOLD,true));gap(notice,7);
    add(notice,text("Райдер — Уэйт — Смит, Марсельское Таро, Сола Буска, Вьевиль, Висконти — Сфорца, Освальд Вирт, Эттейла, Таро Нуво. Исторические коллекции из Wikimedia Commons и архивных оцифровок, каталогизованные проектом mixvlad/TarotCards.",14,TEXT,false));add(body,notice);gap(body,11);
    LinearLayout modern=tile();add(modern,text("Soimoi Tarot",19,GOLD,true));gap(modern,6);
    add(modern,text("Автор: Mike Koz (koz.tv). Изображения опубликованы под лицензией Creative Commons Attribution 4.0 (CC BY 4.0). При использовании или распространении сохраняйте указание автора и лицензии.",14,TEXT,false));add(body,modern);gap(body,11);
    add(body,action("Открыть архив изображений в GitHub",()->{
      Intent browser=new Intent(Intent.ACTION_VIEW,Uri.parse("https://github.com/mixvlad/TarotCards"));
      startActivity(browser);
    }));
    gap(body,10);
    add(body,text("Для собственных фотографий убедитесь, что у вас есть право на их публикацию. Карты используются для творчества и рефлексии.",12,MUTED,false));
  }
  void startBackup(){
    Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType("application/json");
    i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_TITLE,"tarot-atlas-backup.json");
    startActivityForResult(i,88);
  }
  void startRestore(){
    Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("application/json");
    i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,89);
  }
  String backupJson() throws Exception{
    JSONObject b=new JSONObject();b.put("format","tarot-atlas-v1");b.put("notes",new JSONObject(prefs.getString("notes","{}")));
    b.put("favorites",new JSONArray(prefs.getString("fav","[]")));b.put("decks",new JSONArray(prefs.getString("decks","[]")));
    b.put("journal",journal());b.put("custom-cards",new JSONObject(prefs.getString("custom-cards","{}")));return b.toString(2);
  }
  void handleBackup(int type,Uri uri){
    try{
      if(type==88){
        try(OutputStream o=getContentResolver().openOutputStream(uri)){
          o.write(backupJson().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
        Toast.makeText(this,"Резервная копия сохранена",Toast.LENGTH_LONG).show();
      }else{
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        try(InputStream in=getContentResolver().openInputStream(uri)){
          byte[] buf=new byte[8192];int n,total=0;
          while((n=in.read(buf))!=-1){total+=n;if(total>3000000)throw new IOException("Слишком большой файл");out.write(buf,0,n);}
        }
        JSONObject b=new JSONObject(out.toString("UTF-8"));
        if(!"tarot-atlas-v1".equals(b.optString("format")))throw new IOException("Неизвестный формат копии");
        prefs.edit().putString("notes",b.getJSONObject("notes").toString())
          .putString("fav",b.getJSONArray("favorites").toString()).putString("decks",b.getJSONArray("decks").toString())
          .putString("journal",b.getJSONArray("journal").toString())
          .putString("custom-cards",b.optJSONObject("custom-cards")==null?"{}":b.getJSONObject("custom-cards").toString()).apply();
        favorites.clear();notes.clear();ownDecks.clear();ownCards.clear();restore();showSettings();
        Toast.makeText(this,"Данные восстановлены",Toast.LENGTH_LONG).show();
      }
    }catch(Exception e){
      new AlertDialog.Builder(this).setTitle("Ошибка работы с копией").setMessage(e.getMessage()).setPositiveButton("OK",null).show();
    }
  }
  ArrayList<String> allDecks(){ArrayList<String> d=new ArrayList<>(Arrays.asList(DECKS));d.addAll(ownDecks);return d;}
  String deckDescription(String d){
    if(ownDecks.contains(d))return "Личная коллекция: свои фотографии и трактовки";
    int count=CardImages.count(d);
    if("Soimoi Tarot".equals(d))return "Иллюстрации Mike Koz · CC BY 4.0 · "+count+" карт";
    return count+" исторических изображений · архивная коллекция";
  }
  String key(){return deck+"|"+selected;}
  ArrayList<String> cards(){
    if(ownDecks.contains(deck))return new ArrayList<>(ownCards.containsKey(deck)?ownCards.get(deck):new ArrayList<String>());
    Map<String,String> m=CardImages.deckImages(deck);
    if(m!=null)return new ArrayList<>(m.keySet());
    ArrayList<String> c=new ArrayList<>(Arrays.asList(MAJ));
    for(String suit:SUITS)for(String rank:RANKS)c.add(rank+" "+suit);
    return c;
  }
  String coverName(String d){
    Map<String,String> m=CardImages.deckImages(d);
    if(m==null||m.isEmpty())return null;
    if(m.containsKey("Верховная Жрица"))return "Верховная Жрица";
    return m.keySet().iterator().next();
  }
  void showMyDecks(){
    section="my-decks";init("Мои колоды","Ваши личные фотографии и трактовки");
    add(body,action("＋  Создать личную колоду",()->addDeck()));gap(body,12);
    if(ownDecks.isEmpty())add(body,text("Пока здесь нет личных колод. Создайте первую и загрузите собственные карты.",15,MUTED,false));
    for(String d:ownDecks){
      LinearLayout t=tile();
      ArrayList<String> owned=ownCards.get(d);
      if(owned!=null&&!owned.isEmpty()){
        String imageUri=photos.get(d+"|"+owned.get(0));
        if(imageUri!=null){
          ImageView cover=new ImageView(this);cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
          t.addView(cover,new LinearLayout.LayoutParams(-1,dp(150)));
          CardImages.loadPersonal(this,Uri.parse(imageUri),cover);gap(t,9);
        }
      }
      add(t,text("✦  "+d,19,GOLD,true));gap(t,8);
      add(t,text((ownCards.containsKey(d)?ownCards.get(d).size():0)+" карт · ваши изображения",13,MUTED,false));
      add(body,t);gap(body,10);t.setOnClickListener(v->{deck=d;showDeck();});
    }
  }
  void importPhotos(){
    Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);
    i.addCategory(Intent.CATEGORY_OPENABLE);
    i.setType("image/*");i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);
    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
    startActivityForResult(i,42);
  }
  String photoName(Uri uri){
    String name=null;
    try(android.database.Cursor cursor=getContentResolver().query(uri,
      new String[]{android.provider.OpenableColumns.DISPLAY_NAME},null,null,null)){
      if(cursor!=null&&cursor.moveToFirst())name=cursor.getString(0);
    }catch(Exception ignored){}
    if(name==null||name.trim().isEmpty())name="Карта "+System.currentTimeMillis();
    int dot=name.lastIndexOf('.');if(dot>0)name=name.substring(0,dot);
    return name.trim();
  }
  void importOne(Uri uri){
    try{getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);}
    catch(Exception ignored){}
    String name=photoName(uri);
    ArrayList<String> existing=ownCards.get(deck);
    if(existing==null){existing=new ArrayList<>();ownCards.put(deck,existing);}
    String base=name;int index=2;
    while(existing.contains(name)){name=base+" ("+(index++)+")";}
    existing.add(name);photos.put(deck+"|"+name,uri.toString());
  }
  void addOwnCard(){
    EditText input=new EditText(this);input.setHint("Название карты");input.setSingleLine(true);
    new AlertDialog.Builder(this).setTitle("Добавить карту").setView(input)
      .setNegativeButton("Отмена",null).setPositiveButton("Добавить",(dialog,which)->{
        String name=input.getText().toString().trim();if(name.length()==0)return;
        ArrayList<String> list=ownCards.get(deck);if(list==null){list=new ArrayList<>();ownCards.put(deck,list);}
        if(!list.contains(name)){list.add(name);store();}
        selected=name;showCard();pickPhoto();
      }).show();
  }
  void showHome(){section="decks";init("Библиотека колод","Тёмная магия, золотые детали и личная коллекция");add(body,action("✦  Мои колоды и фотографии",()->showMyDecks()));gap(body,11);EditText search=new EditText(this);search.setSingleLine(true);search.setHint("Поиск по названию колоды");search.setHintTextColor(MUTED);search.setTextColor(TEXT);search.setTextSize(15);search.setBackground(shape(0xff262235,0xff675546,12));pad(search,8,12,8,12);add(body,search);gap(body,12);LinearLayout list=column();add(body,list);search.addTextChangedListener(watch(()->renderDecks(list,search.getText().toString())));renderDecks(list,"");}
  TextWatcher watch(Runnable r){return new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int a,int b,int c){r.run();}public void afterTextChanged(Editable e){}};}
  void renderDecks(LinearLayout list,String term){
    list.removeAllViews();
    for(String d:allDecks()){
      if(!d.toLowerCase(Locale.ROOT).contains(term.toLowerCase(Locale.ROOT)))continue;
      LinearLayout t=tile();
      String preview=coverName(d);
      if(preview!=null){
        FrameLayout frame=new FrameLayout(this);
        frame.setBackground(shape(0xff302637,GOLD,14));
        ImageView cover=new ImageView(this);cover.setScaleType(ImageView.ScaleType.FIT_CENTER);
        frame.addView(cover,new FrameLayout.LayoutParams(-1,-1));
        t.addView(frame,new LinearLayout.LayoutParams(-1,dp(180)));
        CardImages.loadCover(this,d,preview,cover);
        gap(t,11);
      }
      add(t,text("✧  "+d,19,GOLD,true));gap(t,5);
      add(t,text(deckDescription(d),13,MUTED,false));gap(t,8);
      add(t,text(ownDecks.contains(d)?"Моя коллекция · открыть →":CardImages.count(d)+" иллюстрированных карт · открыть →",13,TEXT,false));
      add(list,t);gap(list,10);t.setOnClickListener(v->{deck=d;showDeck();});
    }
  }
  void downloadCurrentDeck(){
    String name=deck;
    final TextView status=text("Загрузка изображений…",14,GOLD,true);
    final android.app.AlertDialog dialog=new AlertDialog.Builder(this)
      .setTitle("Сохранение колоды").setView(status)
      .setPositiveButton("Закрыть",(d,w)->{}).create();
    dialog.show();
    CardImages.downloadDeck(this,name,(done,total,message)->status.setText(message));
  }
  void addDeck(){EditText input=new EditText(this);input.setHint("Название личной колоды");new AlertDialog.Builder(this).setTitle("Новая колода").setView(input).setNegativeButton("Отмена",null).setPositiveButton("Добавить",(d,w)->{String n=input.getText().toString().trim();if(!n.isEmpty()&&!allDecks().contains(n)){ownDecks.add(n);ownCards.put(n,new ArrayList<String>());store();showMyDecks();}}).show();}
  void showDeck(){section="cards";init(deck,deckDescription(deck));add(body,action("‹  Все колоды",()->showHome()));gap(body,12);if(ownDecks.contains(deck)){add(body,action("＋  Добавить карту и фотографию",()->addOwnCard()));gap(body,8);add(body,action("▣  Импортировать сразу много фотографий",()->importPhotos()));gap(body,12);}else if(CardImages.hasDeck(deck)){add(body,action("↓  Скачать всю колоду для офлайн-доступа · "+CardImages.count(deck)+" карт",()->downloadCurrentDeck()));gap(body,12);}EditText search=new EditText(this);search.setSingleLine(true);search.setHint("Искать карту или аркан");search.setHintTextColor(MUTED);search.setTextColor(TEXT);search.setBackground(shape(0xff262235,0xff675546,12));pad(search,8,12,8,12);add(body,search);gap(body,9);LinearLayout list=column();add(body,list);search.addTextChangedListener(watch(()->renderCards(list,search.getText().toString(),false)));renderCards(list,"",false);}
  void renderCards(LinearLayout list,String term,boolean onlyFav){
    renderCardsPage(list,term,onlyFav,12);
  }
  void renderCardsPage(LinearLayout list,String term,boolean onlyFav,int limit){
    list.removeAllViews();
    ArrayList<String> matches=new ArrayList<>();
    for(String name:cards()){
      if(onlyFav&&!favorites.contains(deck+"|"+name))continue;
      if(name.toLowerCase(Locale.ROOT).contains(term.toLowerCase(Locale.ROOT)))matches.add(name);
    }
    int displayed=Math.min(matches.size(),limit);
    LinearLayout grid=column();add(list,grid);
    for(int i=0;i<displayed;i+=2){
      LinearLayout r=row();r.setGravity(Gravity.TOP);
      for(int j=0;j<2;j++){
        if(j==1){
          View gutter=new View(this);r.addView(gutter,new LinearLayout.LayoutParams(dp(9),1));
        }
        if(i+j>=displayed){
          r.addView(new View(this),new LinearLayout.LayoutParams(0,1,1));continue;
        }
        final String c=matches.get(i+j),ck=deck+"|"+c;
        LinearLayout tile=tile();pad(tile,11,11,12,11);
        FrameLayout artwork=new FrameLayout(this);
        artwork.setBackground(shape(0xff30243b,0xff79604e,11));
        ImageView image=new ImageView(this);
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        artwork.addView(image,new FrameLayout.LayoutParams(-1,-1));
        String local=photos.get(ck);
        if(local!=null){CardImages.loadPersonal(this,Uri.parse(local),image);}
        else if(CardImages.has(deck,c))CardImages.load(this,deck,c,image);
        else{
          image.setImageResource(com.tarotatlas.app.R.drawable.priestess_icon);
          image.setAlpha(.65f);
        }
        tile.addView(artwork,new LinearLayout.LayoutParams(-1,dp(190)));
        gap(tile,9);
        TextView name=text(c,14,TEXT,true);name.setMaxLines(2);name.setEllipsize(TextUtils.TruncateAt.END);
        add(tile,name);
        gap(tile,7);
        TextView fav=text(favorites.contains(ck)?"★  Избранное":"☆  В избранное",11,GOLD,false);
        add(tile,fav);
        fav.setOnClickListener(v->{
          if(!favorites.add(ck))favorites.remove(ck);
          store();fav.setText(favorites.contains(ck)?"★  Избранное":"☆  В избранное");
        });
        r.addView(tile,new LinearLayout.LayoutParams(0,-2,1));
        tile.setOnClickListener(v->{selected=c;showCard();});
      }
      add(grid,r);gap(grid,10);
    }
    if(displayed==0)add(list,text("Здесь пока пусто. Добавьте карты или измените поиск.",15,MUTED,false));
    if(displayed<matches.size())add(list,action("↓  Показать ещё карты ("+(matches.size()-displayed)+")",
      ()->renderCardsPage(list,term,onlyFav,limit+12)));
  }
  void showFavorites(){section="favorites";init("Избранное","Быстрый доступ к важным картам");LinearLayout list=column();add(body,list);for(String d:allDecks()){renderFavoriteDeck(list,d);}if(list.getChildCount()==0)add(list,text("Пока нет избранных карт. Нажмите ☆ рядом с картой.",15,MUTED,false));}
  ArrayList<String> cardsForDeck(String d){
    if(ownDecks.contains(d))return new ArrayList<>(ownCards.containsKey(d)?ownCards.get(d):new ArrayList<String>());
    Map<String,String> m=CardImages.deckImages(d);
    return m==null?new ArrayList<String>():new ArrayList<>(m.keySet());
  }
  void renderFavoriteDeck(LinearLayout list,String d){for(String c:cardsForDeck(d)){if(!favorites.contains(d+"|"+c))continue;LinearLayout t=tile();add(t,text(c,17,GOLD,true));add(t,text(d,12,MUTED,false));add(list,t);gap(list,7);final String dn=d,cn=c;t.setOnClickListener(v->{deck=dn;selected=cn;showCard();});}}
  void random(){if(deck==null||deck.isEmpty()||cards().isEmpty())deck=DECKS[0];ArrayList<String> all=cards();if(all.isEmpty())return;selected=all.get(new Random().nextInt(all.size()));showCard();}
  int majorIndex(){return Arrays.asList(MAJ).indexOf(selected);}
  String keywords(){int i=majorIndex();if(i>=0)return KEY[i];for(int j=0;j<SUITS.length;j++)if(selected.endsWith(SUITS[j]))return THEMES[j];return "исследование • рефлексия";}
  String meaning(){int i=majorIndex();if(i>=0)return MEAN[i];for(int j=0;j<SUITS.length;j++)if(selected.endsWith(SUITS[j])){for(int r=0;r<RANKS.length;r++)if(selected.startsWith(RANKS[r]+" "))return RANK_MEAN[r]+" В этой карте особенно важны "+THEMES[j]+". Присмотритесь, где сегодня можно действовать осознанно и бережно."; }return "Запишите личную трактовку для этой карты.";}
  String reversed(){int i=majorIndex();if(i>=0)return "В перевёрнутом положении тема карты может проявляться как внутреннее сопротивление или избыток: "+KEY[i]+". Спросите себя, что нуждается в балансе.";return "В перевёрнутом положении исследуйте задержки, дисбаланс и скрытые переживания в теме этой карты. Это не предсказание, а повод для размышления.";}
  void showCard(){section="card";init(selected,deck);add(body,action("‹  К колоде",()->showDeck()));gap(body,12);LinearLayout art=column();art.setGravity(Gravity.CENTER);art.setBackground(shape(0xff292135,GOLD,22));pad(art,24,16,24,16);ImageView img=new ImageView(this);img.setAdjustViewBounds(true);img.setScaleType(ImageView.ScaleType.FIT_CENTER);String uri=photos.get(key());if(uri!=null){try{CardImages.loadPersonal(this,Uri.parse(uri),img);art.addView(img,new LinearLayout.LayoutParams(-1,dp(300)));}catch(Exception e){add(art,text("✦",80,GOLD,true));}}else if(CardImages.has(deck,selected)){ImageView original=new ImageView(this);original.setAdjustViewBounds(true);original.setScaleType(ImageView.ScaleType.FIT_CENTER);original.setBackground(shape(0xff171321,GOLD,15));art.addView(original,new LinearLayout.LayoutParams(-1,dp(420)));CardImages.load(this,deck,selected,original);gap(art,8);add(art,text("Классическая иллюстрация • Wikimedia Commons",12,MUTED,false));}else{TarotArtView drawing=new TarotArtView(this,selected);add(art,drawing);gap(art,8);add(art,text("✧  Добавить свою фотографию",12,MUTED,false));}add(body,art);gap(body,10);if(CardImages.has(deck,selected)||photos.containsKey(key())){add(body,action("↓  Сохранить изображение карты",()->saveCardImage()));gap(body,10);}LinearLayout tools=row();TextView photo=action("＋ Фото",()->pickPhoto());TextView fav=action(favorites.contains(key())?"★ В избранном":"☆ Избранное",()->{if(!favorites.add(key()))favorites.remove(key());store();showCard();});tools.addView(photo,new LinearLayout.LayoutParams(0,-2,1));tools.addView(fav,new LinearLayout.LayoutParams(0,-2,1));add(body,tools);gap(body,12);LinearLayout desc=tile();add(desc,text("Ключевые слова",13,GOLD,true));gap(desc,5);add(desc,text(keywords(),15,TEXT,false));gap(desc,15);add(desc,text("Прямое положение",16,GOLD,true));gap(desc,6);add(desc,text(meaning(),15,TEXT,false));gap(desc,15);add(desc,text("Перевёрнутое положение",16,GOLD,true));gap(desc,6);add(desc,text(reversed(),15,TEXT,false));gap(desc,15);add(desc,text("Авторская трактовка",16,GOLD,true));gap(desc,6);add(desc,text(notes.getOrDefault(key(),"Пока нет личных заметок"),15,TEXT,false));gap(desc,12);add(desc,action("✎  Редактировать заметку",()->editNote()));add(body,desc);gap(body,10);add(body,action("✦  Создать сторис с этой картой",()->showStudio()));}
  void saveCardImage(){
    try{
      Bitmap bm=null;
      String uri=photos.get(key());
      if(uri!=null){
        try(InputStream in=getContentResolver().openInputStream(Uri.parse(uri))){bm=BitmapFactory.decodeStream(in);}
      }else bm=CardImages.cached(this,deck,selected);
      if(bm==null){
        Toast.makeText(this,"Карта ещё загружается. Откройте её при наличии интернета и повторите.",Toast.LENGTH_LONG).show();
        return;
      }
      String name="tarot_"+System.currentTimeMillis()+".png";
      android.content.ContentValues v=new android.content.ContentValues();
      v.put(MediaStore.Images.Media.DISPLAY_NAME,name);
      v.put(MediaStore.Images.Media.MIME_TYPE,"image/png");
      v.put(MediaStore.Images.Media.RELATIVE_PATH,"Pictures/TarotAtlas/Cards");
      Uri target=getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,v);
      if(target==null)throw new IOException("Не удалось создать файл");
      try(OutputStream out=getContentResolver().openOutputStream(target)){
        if(!bm.compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException("Не удалось записать изображение");
      }
      Toast.makeText(this,"Сохранено в Pictures/TarotAtlas/Cards",Toast.LENGTH_LONG).show();
    }catch(Exception ex){
      new AlertDialog.Builder(this).setTitle("Не удалось сохранить")
        .setMessage(ex.getMessage()).setPositiveButton("Понятно",null).show();
    }
  }
  void editNote(){EditText e=new EditText(this);e.setText(notes.getOrDefault(key(),""));e.setMinLines(4);new AlertDialog.Builder(this).setTitle("Личная трактовка").setView(e).setNegativeButton("Отмена",null).setPositiveButton("Сохранить",(d,w)->{notes.put(key(),e.getText().toString());store();showCard();}).show();}
  void pickPhoto(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("image/*");i.addCategory(Intent.CATEGORY_OPENABLE);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);startActivityForResult(i,41);}
  @Override protected void onActivityResult(int request,int result,Intent data){
    super.onActivityResult(request,result,data);
    if(result!=RESULT_OK||data==null)return;
    if((request==88||request==89)&&data.getData()!=null){
      handleBackup(request,data.getData());return;
    }
    if(request==42){
      int count=0;
      if(data.getClipData()!=null){
        for(int i=0;i<data.getClipData().getItemCount();i++){
          importOne(data.getClipData().getItemAt(i).getUri());count++;
        }
      }else if(data.getData()!=null){importOne(data.getData());count++;}
      store();showDeck();
      Toast.makeText(this,"Добавлено фотографий: "+count,Toast.LENGTH_LONG).show();
      return;
    }
    if(request==41&&data.getData()!=null){
      Uri uri=data.getData();
      try{getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception ignored){}
      photos.put(key(),uri.toString());store();showCard();
    }
  }
    EditText studioText;int theme=0;
  void showStudio(){section="studio";init("Таро-студия","Готовые сторис для WhatsApp, Instagram и статусов");add(body,action("‹  Назад к карте",()->showCard()));gap(body,12);LinearLayout card=tile();add(card,text("9:16 • 1080 × 1920",13,GOLD,true));gap(card,8);add(card,text("✦  "+selected,24,TEXT,true));gap(card,9);add(card,text(meaning(),15,MUTED,false));gap(card,8);add(card,text("Оригинальное оформление, ваше фото и текст",12,GOLD,false));add(body,card);gap(body,12);add(body,text("Текст публикации (можно изменить)",15,GOLD,true));studioText=new EditText(this);studioText.setText(notes.getOrDefault(key(),"Карта дня: "+selected+"\n\n"+meaning()+"\n\nВопрос для размышления: что эта карта подсказывает мне сегодня?"));studioText.setMinLines(6);studioText.setTextColor(TEXT);studioText.setHintTextColor(MUTED);studioText.setBackground(shape(PANEL,0xff665341,15));pad(studioText,12,14,12,14);add(body,studioText);gap(body,12);add(body,action("◐  Изменить стиль: "+(theme==0?"Тёмное золото":"Ночная слива"),()->{theme=(theme+1)%2;showStudio();}));gap(body,9);add(body,action("↓  Сохранить сторис в галерею",()->exportStory(false)));gap(body,9);add(body,action("↗  Поделиться сторис",()->exportStory(true)));gap(body,10);add(body,text("Для публикации используйте собственные фото или изображения с подходящими правами. Материалы не отправляются на сервер.",12,MUTED,false));}
  Bitmap storyBitmap(){int W=1080,H=1920;Bitmap bmp=Bitmap.createBitmap(W,H,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(bmp);Paint p=new Paint(3);p.setColor(theme==0?0xff11101d:0xff2b172d);c.drawRect(0,0,W,H,p);p.setColor(GOLD);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(5);c.drawRoundRect(55,55,1025,1865,36,36,p);c.drawRoundRect(78,78,1002,1842,30,30,p);p.setStyle(Paint.Style.FILL);drawCenter(c,"✦  T A R O T   A T L A S  ✦",95,45,GOLD,true);int start=190;String uri=photos.get(key());if(uri!=null){try{InputStream is=getContentResolver().openInputStream(Uri.parse(uri));is.close();Bitmap im=CardImages.decodePersonal(this,Uri.parse(uri),1100);if(im!=null){Rect src=new Rect(0,0,im.getWidth(),im.getHeight());Rect dst=new Rect(175,190,905,1130);c.drawBitmap(im,src,dst,p);}}catch(Exception ignored){}}else{Bitmap cached=CardImages.cached(this,deck,selected);if(cached!=null){Rect src=new Rect(0,0,cached.getWidth(),cached.getHeight());Rect dst=new Rect(175,190,905,1130);c.drawBitmap(cached,src,dst,p);}else{TarotArtView drawing=new TarotArtView(this,selected);drawing.measure(View.MeasureSpec.makeMeasureSpec(730,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(940,View.MeasureSpec.EXACTLY));drawing.layout(0,0,730,940);c.save();c.translate(175,190);drawing.draw(c);c.restore();}}drawCenter(c,selected,1230,58,GOLD,true);String content=studioText!=null?studioText.getText().toString():meaning();drawWrapped(c,content,145,1330,800,37,48,TEXT,9);drawCenter(c,"✦  Сохраняй свой свет  ✦",1788,31,GOLD,false);return bmp;}
  void drawCenter(Canvas c,String s,int y,int size,int color,boolean bold){Paint p=new Paint(3);p.setColor(color);p.setTextSize(size);p.setTextAlign(Paint.Align.CENTER);if(bold)p.setTypeface(Typeface.create("serif",Typeface.BOLD));c.drawText(s,540,y,p);}
  void drawWrapped(Canvas c,String s,int x,int y,int max,int size,int line,int color,int maxLines){Paint p=new Paint(3);p.setColor(color);p.setTypeface(Typeface.create("serif",0));p.setTextSize(size);int cy=y,lines=0;for(String para:s.split("\n",-1)){String current="";for(String word:para.split(" ")){String next=current.isEmpty()?word:current+" "+word;if(p.measureText(next)>max&&!current.isEmpty()){c.drawText(current,x,cy,p);cy+=line;lines++;if(lines>=maxLines)return;current=word;}else current=next;}c.drawText(current,x,cy,p);cy+=line;lines++;if(lines>=maxLines)return;}}
  void exportStory(boolean share){try{Bitmap bmp=storyBitmap();String name="tarot_atlas_"+System.currentTimeMillis()+".png";android.content.ContentValues values=new android.content.ContentValues();values.put(MediaStore.Images.Media.DISPLAY_NAME,name);values.put(MediaStore.Images.Media.MIME_TYPE,"image/png");values.put(MediaStore.Images.Media.RELATIVE_PATH,"Pictures/TarotAtlas");Uri uri=getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,values);if(uri==null)throw new IOException("MediaStore");try(OutputStream out=getContentResolver().openOutputStream(uri)){if(!bmp.compress(Bitmap.CompressFormat.PNG,95,out))throw new IOException("PNG");}bmp.recycle();if(share){Intent s=new Intent(Intent.ACTION_SEND);s.setType("image/png");s.putExtra(Intent.EXTRA_STREAM,uri);s.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(Intent.createChooser(s,"Поделиться картой"));}else Toast.makeText(this,"Сохранено в Pictures/TarotAtlas",Toast.LENGTH_LONG).show();}catch(Exception e){new AlertDialog.Builder(this).setMessage("Не удалось сохранить: "+e.getMessage()).setPositiveButton("OK",null).show();}}
  @Override public void onBackPressed(){if(drawer!=null){closeDrawer();return;}if(section.equals("studio"))showCard();else if(section.equals("card"))showDeck();else if(section.equals("journal-detail"))showJournal();else if(section.equals("cards")){if(ownDecks.contains(deck))showMyDecks();else showHome();}else showDashboard();}
}