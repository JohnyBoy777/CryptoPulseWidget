package com.tarotatlas.app;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import android.graphics.Paint.Align;
import java.util.Locale;

/** Original, generated decorative card face, used when no user photo exists. */
public class TarotArtView extends View {
  private final String name;
  private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final int GOLD=0xffecc47a, LIGHT=0xffffeac5;
  private static final String[] MAJ={
      "Шут","Маг","Верховная Жрица","Императрица","Император","Иерофант","Влюблённые",
      "Колесница","Сила","Отшельник","Колесо Фортуны","Справедливость","Повешенный",
      "Смерть","Умеренность","Дьявол","Башня","Звезда","Луна","Солнце","Суд","Мир"
  };
  private static final String[] SIGILS={"✧","☼","☾","❀","♜","✠","♡","✦","♌","✧","☸","⚖","◇","✦","⚗","♄","⚡","✶","☽","☀","✺","◉"};
  public TarotArtView(Context c,String title){super(c);this.name=title;setLayerType(View.LAYER_TYPE_SOFTWARE,null);}
  @Override protected void onMeasure(int w,int h){
    int width=MeasureSpec.getSize(w);
    if(width==0)width=(int)(300*getResources().getDisplayMetrics().density);
    setMeasuredDimension(width,(int)(width*1.34f));
  }
  @Override protected void onDraw(Canvas actual){
    super.onDraw(actual);float w=getWidth(),h=getHeight();
    if(w==0||h==0)return;actual.save();actual.scale(w/400f,h/536f);
    Canvas c=actual;
    int major=-1;for(int i=0;i<MAJ.length;i++)if(MAJ[i].equals(name))major=i;
    String sigil=major>=0?SIGILS[major]:name.endsWith("Кубков")?"♡":name.endsWith("Мечей")?"⚔":name.endsWith("Жезлов")?"♧":"◇";
    int main=major<0?0xff51406b:(major%4==0?0xff283b5a:major%4==1?0xff382943:major%4==2?0xff263f42:0xff4d2e3b);
    p.setShader(new LinearGradient(0,0,400,536,new int[]{0xff14111e,main,0xff171020},null,Shader.TileMode.CLAMP));
    c.drawRoundRect(3,3,397,533,22,22,p);p.setShader(null);
    p.setColor(GOLD);p.setStrokeWidth(2);p.setStyle(Paint.Style.STROKE);
    c.drawRoundRect(13,13,387,523,18,18,p);c.drawRoundRect(22,22,378,514,12,12,p);
    p.setStyle(Paint.Style.FILL);
    p.setColor(0x1aecc47a);
    for(int i=0;i<25;i++){
      float x=32+((i*137)%334),y=40+((i*79)%425);
      c.drawCircle(x,y,i%5==0?2.2f:1.2f,p);
    }
    p.setColor(0x44dfb16c);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.4f);
    c.drawCircle(200,230,139,p);c.drawCircle(200,230,126,p);c.drawCircle(200,230,95,p);
    c.drawLine(200,80,200,380,p);c.drawLine(50,230,350,230,p);
    c.drawLine(92,122,308,338,p);c.drawLine(308,122,92,338,p);
    p.setStyle(Paint.Style.FILL);
    p.setShader(new RadialGradient(200,230,122,new int[]{0x99e8c38b,0x11e8c38b,0x00e8c38b},null,Shader.TileMode.CLAMP));c.drawCircle(200,230,122,p);p.setShader(null);
    p.setTextAlign(Align.CENTER);p.setTypeface(Typeface.create("serif",Typeface.NORMAL));
    p.setColor(LIGHT);p.setTextSize(105);c.drawText(sigil,200,272,p);
    p.setTextSize(16);p.setColor(GOLD);p.setTypeface(Typeface.create("serif",Typeface.BOLD));
    c.drawText(major>=0?String.format(Locale.US,"%02d   •   СТАРШИЙ АРКАН",major):"✦   МЛАДШИЙ АРКАН   ✦",200,75,p);
    p.setColor(0xffedcf9f);p.setTypeface(Typeface.create("serif",Typeface.BOLD));
    float size=name.length()>24?22:name.length()>16?25:31;p.setTextSize(size);
    if(p.measureText(name)>320){
      String[] words=name.split(" ");String first="",second="";
      for(String word:words){
        if(first.isEmpty()||p.measureText(first+" "+word)<300)first=first.isEmpty()?word:first+" "+word;
        else second=second.isEmpty()?word:second+" "+word;
      }
      c.drawText(first,200,439,p);c.drawText(second,200,474,p);
    }else c.drawText(name,200,460,p);
    p.setColor(GOLD);p.setTextSize(19);c.drawText("☾     ✦     ☼",200,495,p);
    actual.restore();
  }
}