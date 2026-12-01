package com.temzit.adan;
import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.view.*;
import android.widget.*;
public class IntroActivity extends Activity {
 @Override protected void attachBaseContext(android.content.Context b){super.attachBaseContext(L.wrap(b));}
 Ui ui; int page=0; float down; boolean replay;
 final int[] icons={R.drawable.ic_clock,R.drawable.ic_calendar,R.drawable.ic_compass,R.drawable.ic_bell};
 String[] titles, bodies;
 String text(String ar,String en){return L.en(this)?en:ar;}
 @Override public void onCreate(Bundle b){super.onCreate(b);replay=getIntent().getBooleanExtra("replay",false);page=b==null?0:b.getInt("page");
 titles=new String[]{text("صلاتك القادمة","Your next prayer"),text("أيامك أمامك","Plan your days"),text("اتجاه القبلة","Find the Qibla"),text("تنبيهات تختارها","Alerts your way")};
 bodies=new String[]{text("مواقيت محسوبة بلا إنترنت، مع عدّاد للصلاة القادمة. قد تختلف دقيقة عن الجدول الرسمي.","Offline prayer times and a countdown to the next prayer. Times may differ by one minute from the official table."),text("اختر يوماً من التقويم لعرض مواقيته بالتاريخين الهجري والميلادي.","Choose a day to see its prayer times with Gregorian and Hijri dates."),text("بوصلة مستقلة تشير إلى القبلة. أبعد جهازك عن المعادن والمغناطيس.","A separate compass points to the Qibla. Keep your device away from metal and magnets."),text("اختر صوتاً أو اكتمه لكل صلاة. اسمح بالإشعارات والعمل في الخلفية من الإعدادات لتصلك التنبيهات.","Choose a sound or mute each prayer. Enable notifications and background access in Settings for reliable alerts.")};build();}
 @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putInt("page",page);}
 void done(){Cfg.p(this).edit().putBoolean("onboarding_done",true).apply();if(!replay)startActivity(new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));finish();}
 void move(int by){int n=page+by;if(n<0)return;if(n>3){done();return;}page=n;build();}
 void build(){ui=new Ui(this);ui.rtl(this);LinearLayout outer=ui.vbox();outer.setBackgroundColor(ui.bg);
 android.widget.FrameLayout frame=new android.widget.FrameLayout(this);LinearLayout root=ui.vbox();root.setPadding(ui.dp(24),ui.dp(16),ui.dp(24),ui.dp(24));
 android.widget.FrameLayout.LayoutParams fp=new android.widget.FrameLayout.LayoutParams(Math.min(getResources().getDisplayMetrics().widthPixels,ui.dp(568)),-1,Gravity.CENTER_HORIZONTAL);frame.addView(root,fp);outer.addView(frame,new LinearLayout.LayoutParams(-1,-1));
 TextView skip=ui.tv(page==3?"":text("تخطي","Skip"),15,ui.accentTx,true);skip.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);skip.setMinHeight(ui.dp(48));skip.setOnClickListener(v->{if(page<3)done();});root.addView(skip);
 if(page==0){TextView language=ui.tv(L.en(this)?"العربية":"English",15,ui.accentTx,true);language.setGravity(Gravity.CENTER);language.setMinHeight(ui.dp(48));language.setOnClickListener(v->{Cfg.p(this).edit().putString("language",L.en(this)?"ar":"en").apply();recreate();});root.addView(language);}
 ScrollView sv=new ScrollView(this);sv.setFillViewport(true);LinearLayout content=ui.vbox();content.setGravity(Gravity.CENTER);sv.addView(content);root.addView(sv,ui.lp(-1,0,1,0,0,0,0));
 android.widget.FrameLayout tile=new android.widget.FrameLayout(this);tile.setBackground(ui.shape(ui.accentBg,32));ImageView im=new ImageView(this);im.setImageResource(icons[page]);im.setColorFilter(ui.accentTx);tile.addView(im,new android.widget.FrameLayout.LayoutParams(ui.dp(84),ui.dp(84),Gravity.CENTER));LinearLayout.LayoutParams tp=ui.lp(ui.dp(160),ui.dp(160),0,0,0,0,0);tp.gravity=Gravity.CENTER_HORIZONTAL;content.addView(tile,tp);
 TextView title=ui.tv(titles[page],32,ui.text,true);title.setGravity(Gravity.CENTER);content.addView(title,ui.lp(-1,-2,0,0,40,0,0));TextView body=ui.tv(bodies[page],18,ui.sub,false);body.setGravity(Gravity.CENTER);body.setLineSpacing(ui.dp(3),1);content.addView(body,ui.lp(-1,-2,0,0,16,0,24));
 LinearLayout dots=ui.hbox();dots.setGravity(Gravity.CENTER);for(int i=0;i<4;i++){View d=new View(this);d.setBackground(ui.shape(i==page?ui.accent:ui.tint(ui.sub,.2f),5));dots.addView(d,ui.lp(ui.dp(i==page?24:10),ui.dp(10),0,4,0,4,0));}root.addView(dots,ui.lp(-1,ui.dp(24),0,0,12,0,12));
 TextView next=ui.button(page==3?text("ابدأ","Get started"):text("التالي","Next"),true);next.setOnClickListener(v->move(1));root.addView(next);setContentView(outer);
 }
 @Override public boolean dispatchTouchEvent(android.view.MotionEvent e){if(e.getAction()==MotionEvent.ACTION_DOWN)down=e.getX();if(e.getAction()==MotionEvent.ACTION_UP){float dx=e.getX()-down;if(Math.abs(dx)>ui.dp(90)){move((dx<0)==L.en(this)?1:-1);return true;}}return super.dispatchTouchEvent(e);}
 @Override public void onBackPressed(){if(page>0)move(-1);else super.onBackPressed();}
}
