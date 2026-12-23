package com.temzit.adan;
import android.app.*;
import android.os.*;
import android.content.*;
import android.content.pm.ActivityInfo;
import android.graphics.Bitmap;
import android.media.AudioManager;
import android.view.*;
import android.widget.*;
import java.io.*;
public class UiProbe extends Instrumentation {
 Bundle args;
 int topIn(android.widget.ScrollView sc, View v) { int off=v.getTop(); android.view.ViewParent p=v.getParent(); while(p instanceof View && p!=sc){off+=((View)p).getTop();p=((View)p).getParent();} return off; }
 View findText(View v, String s) {
  if(v instanceof TextView && s.equals(((TextView)v).getText().toString())) return v;
  if(v instanceof ViewGroup) for(int i=0;i<((ViewGroup)v).getChildCount();i++){ View r=findText(((ViewGroup)v).getChildAt(i),s); if(r!=null) return r; }
  return null;
 }
 @Override public void onCreate(Bundle b) { args=b; start(); }
 @Override public void onStart() {
  Bundle result=new Bundle();
  final StringBuilder hapNote=new StringBuilder();
  try {
   String lang=args.getString("language","ar"), config=args.getString("config","phone");
   getTargetContext().getSharedPreferences("cfg",0).edit().putString("language",lang).putBoolean("onboarding_done",true).commit();
   Class<?>[] screens={MainActivity.class,CalendarActivity.class,QiblaActivity.class,SettingsActivity.class,CreditsActivity.class,IntroActivity.class};
   if(!Cfg.cityName(getTargetContext()).isEmpty() && Cfg.soundRaw(getTargetContext(),0)!=1) throw new AssertionError("Unexpected sound default");
   String first=L.t(getTargetContext(),Cfg.PRAYERS[0]);
   if(!first.equals(lang.equals("en")?"Fajr":"الفجر")) throw new AssertionError("Prayer localization");
   File dir=new File(getTargetContext().getExternalFilesDir(null),"proof");dir.mkdirs();
   for(Class<?> screen:screens) {
    Activity a=startActivitySync(new Intent(getTargetContext(),screen).putExtra("replay",true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    Thread.sleep(1500);waitForIdleSync();
    boolean tablet=a.getResources().getConfiguration().smallestScreenWidthDp>=600;
    int expected=tablet?ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR:ActivityInfo.SCREEN_ORIENTATION_PORTRAIT;
    if(a.getRequestedOrientation()!=expected) throw new AssertionError("Orientation policy "+screen);
    final int[] direction={-1};runOnMainSync(()-> direction[0]=a.getWindow().getDecorView().getLayoutDirection());
    if(direction[0]!=(lang.equals("en")?View.LAYOUT_DIRECTION_LTR:View.LAYOUT_DIRECTION_RTL)) throw new AssertionError("Wrong direction "+screen);
    if(a instanceof MainActivity) {
     MainActivity main=(MainActivity)a;
     boolean before=Cfg.muted(a,0);
     runOnMainSync(()->main.bells[0].performClick());
     if(Cfg.muted(a,0)==before)throw new AssertionError("Bell did not toggle");
     runOnMainSync(()->main.bells[0].performClick());
     if(Cfg.muted(a,0)!=before)throw new AssertionError("Bell state not restored");
     for(int i=0;i<6;i++)if(main.times[i].getText().length()!=5)throw new AssertionError("Time format");
     // current prayer within 30 minutes replaces the next prayer on the card
     long asr=Alarms.day(a,java.util.Calendar.getInstance())[3];
     main.clockSkew=asr+12*60000L-System.currentTimeMillis();
     runOnMainSync(()->main.updateNext());waitForIdleSync();Thread.sleep(300);
     if(!main.l1.getText().toString().equals(lang.equals("en")?"Current prayer":"الصلاة الحالية"))throw new AssertionError("Current prayer label");
     if(!main.nextName.getText().toString().equals(L.t(a,Cfg.PRAYERS[3])))throw new AssertionError("Current prayer name");
     if(!main.l2.getText().toString().contains("12"))throw new AssertionError("Minutes since adhan: "+main.l2.getText());
     Bitmap cur=getUiAutomation().takeScreenshot();
     if(cur!=null){try(FileOutputStream f=new FileOutputStream(new File(dir,config+"-"+lang+"-MainActivity-current.png"))){cur.compress(Bitmap.CompressFormat.PNG,100,f);}cur.recycle();}
     main.clockSkew=asr+31*60000L-System.currentTimeMillis();
     runOnMainSync(()->main.updateNext());waitForIdleSync();
     if(main.curAt!=0||!main.l1.getText().toString().equals(L.t(a,"الصلاة القادمة")))throw new AssertionError("Card did not return to next prayer after 30 minutes");
     main.clockSkew=0;runOnMainSync(()->main.updateNext());waitForIdleSync();
     // 2.24: a sound file picked for a prayer from this screen used to be dropped, because only the settings
     // screen handled the picker result. The shared path must store it and give it to the prayer it was picked for.
     SettingsActivity.pendingPrayer=4;
     SettingsActivity.applyPickedSound(main,new Intent().setData(android.net.Uri.parse("content://com.temzit.adan.proof/picked.mp3")));
     if(Cfg.soundRaw(a,4)!=9)throw new AssertionError("A file picked from the main screen was dropped: sound "+Cfg.soundRaw(a,4));
     if(Cfg.customUri(a)==null)throw new AssertionError("The picked file was not remembered");
     Cfg.setSound(a,4,1);
    }
    if(a instanceof CalendarActivity) {
     CalendarActivity cal=(CalendarActivity)a;String before=cal.selG.getText().toString();
     runOnMainSync(()->cal.shift(7));if(before.equals(cal.selG.getText().toString()))throw new AssertionError("Week forward failed");
     runOnMainSync(()->cal.shift(-7));if(!before.equals(cal.selG.getText().toString()))throw new AssertionError("Week back failed");
    }
    if(a instanceof QiblaActivity) {
     QiblaActivity q=(QiblaActivity)a;
     final Context ctx=a;
     final boolean[] fired=new boolean[5];
     runOnMainSync(()->{
       q.haptics.reset();
       fired[0]=q.haptics.onAngle(1.0,ctx);   // on the qibla: one pulse
       fired[1]=q.haptics.onAngle(2.0,ctx);   // 2 degrees off: already too far, no pulse
       fired[2]=q.haptics.onAngle(4.0,ctx);   // still near, no pulse
       fired[3]=q.haptics.onAngle(6.5,ctx);   // leaves the window: no pulse, re-armed
       fired[4]=q.haptics.onAngle(1.0,ctx);   // back on the qibla: one pulse
     });
     if(!fired[0])throw new AssertionError("No pulse when the phone landed on the qibla");
     if(fired[1]||fired[2]||fired[3])throw new AssertionError("Qibla pulse repeated without a new alignment");
     if(!fired[4])throw new AssertionError("Qibla pulse did not re-arm after leaving the qibla");
     if(q.haptics.entries()!=2)throw new AssertionError("Qibla window entries "+q.haptics.entries());
     final boolean vib=QiblaHaptics.hasVibrator(ctx);
     final boolean[] entry0={false}, allowed0={false};
     runOnMainSync(()->{ q.haptics.reset(); entry0[0]=q.haptics.onAngle(1.0,ctx); allowed0[0]=q.haptics.lastAllowed(); });
     if(!entry0[0])throw new AssertionError("Qibla entry not registered");
     if(allowed0[0]!=vib)throw new AssertionError("Qibla pulse gated by something other than the vibrator");
     String silentNote="silent-not-tested";
     AudioManager am=(AudioManager)a.getSystemService(Context.AUDIO_SERVICE);
     try {
       int ringer=am.getRingerMode();
       am.setRingerMode(AudioManager.RINGER_MODE_SILENT);
       final boolean[] entry={false}, allowed={false};
       runOnMainSync(()->{ q.haptics.reset(); entry[0]=q.haptics.onAngle(1.0,ctx); allowed[0]=q.haptics.lastAllowed(); });
       am.setRingerMode(ringer);
       if(!entry[0])throw new AssertionError("Silent mode suppressed the qibla pulse");
       if(allowed[0]!=vib)throw new AssertionError("Qibla pulse gated in silent mode");
       silentNote="pulseInSilent="+allowed[0];
     } catch (SecurityException ignored) { silentNote="silent-not-changeable-by-instrumentation"; }
     hapNote.setLength(0);
     hapNote.append(" [qibla vibrator=").append(vib).append(" ").append(silentNote).append("]");
     // the emulator's virtual compass reads 0 degrees: stop it and put the dial on the qibla to capture the aligned state
     runOnMainSync(()->{ q.sm.unregisterListener(q); q.azimuth=(float)q.bearing; q.diff=0; q.dial.invalidate(); });
     waitForIdleSync();Thread.sleep(400);
     Bitmap al=getUiAutomation().takeScreenshot();
     if(al!=null){try(FileOutputStream f=new FileOutputStream(new File(dir,config+"-"+lang+"-QiblaActivity-aligned.png"))){al.compress(Bitmap.CompressFormat.PNG,100,f);}al.recycle();}
    }
    if(a instanceof SettingsActivity) {
     SettingsActivity sa=(SettingsActivity)a;
     View sec=findText(sa.ui.scroll,L.t(a,"بطاقة الصلاة القادمة"));
     if(sec==null)throw new AssertionError("Card background section missing");
     int off=sec.getTop();android.view.ViewParent par=sec.getParent();
     while(par instanceof View && par!=sa.ui.scroll){off+=((View)par).getTop();par=((View)par).getParent();}
     final int sy=Math.max(0,off-100);
     runOnMainSync(()->sa.ui.scroll.scrollTo(0,sy));
     waitForIdleSync();Thread.sleep(400);
     Bitmap card=getUiAutomation().takeScreenshot();
     if(card!=null){try(FileOutputStream f=new FileOutputStream(new File(dir,config+"-"+lang+"-SettingsActivity-cardbg.png"))){card.compress(Bitmap.CompressFormat.PNG,100,f);}card.recycle();}
     View logSec=findText(sa.ui.scroll,lang.equals("en")?"Adhan log":"سجل الأذان");
     if(logSec==null)throw new AssertionError("Adhan log section missing");
     int loff=logSec.getTop();android.view.ViewParent lpar=logSec.getParent();
     while(lpar instanceof View && lpar!=sa.ui.scroll){loff+=((View)lpar).getTop();lpar=((View)lpar).getParent();}
     final int ly=Math.max(0,loff-100);
     runOnMainSync(()->sa.ui.scroll.scrollTo(0,ly));
     waitForIdleSync();Thread.sleep(400);
     Bitmap lg=getUiAutomation().takeScreenshot();
     if(lg!=null){try(FileOutputStream f=new FileOutputStream(new File(dir,config+"-"+lang+"-SettingsActivity-log.png"))){lg.compress(Bitmap.CompressFormat.PNG,100,f);}lg.recycle();}
     View jum=findText(sa.ui.scroll,L.t(a,"الجمعة"));
     if(jum==null)throw new AssertionError("Friday row missing");
     if(findText(sa.ui.scroll,L.t(a,"ظهر الجمعة"))!=null)throw new AssertionError("Old Friday label still on screen");
     runOnMainSync(()->sa.ui.scroll.scrollTo(0,Math.max(0,topIn(sa.ui.scroll,jum)-140)));
     waitForIdleSync();Thread.sleep(400);
     Bitmap jm=getUiAutomation().takeScreenshot();
     if(jm!=null){try(FileOutputStream f=new FileOutputStream(new File(dir,config+"-"+lang+"-SettingsActivity-jumuah.png"))){jm.compress(Bitmap.CompressFormat.PNG,100,f);}jm.recycle();}
     boolean jb=Cfg.jumuahSilent(a);
     final android.widget.ScrollView scj=sa.ui.scroll;
     final int jy0=scj.getScrollY();
     final View jrow=(View)jum.getParent();
     runOnMainSync(()->jrow.performClick());
     waitForIdleSync();Thread.sleep(300);
     if(Cfg.jumuahSilent(a)==jb)throw new AssertionError("Friday row did not toggle");
     if(sa.ui.scroll!=scj)throw new AssertionError("Friday row rebuilt the screen instead of updating in place");
     if(sa.ui.scroll.getScrollY()!=jy0)throw new AssertionError("Friday row moved the screen: "+jy0+" -> "+sa.ui.scroll.getScrollY());
     if(findText(sa.ui.scroll,L.t(a,jb?"الصوت كالمعتاد":"إشعار بدون صوت"))==null)throw new AssertionError("Friday row value did not update in place");
     View jum2=findText(sa.ui.scroll,L.t(a,"الجمعة"));
     if(jum2==null)throw new AssertionError("Friday row lost after toggle");
     final View jrow2=(View)jum2.getParent();
     runOnMainSync(()->jrow2.performClick());
     waitForIdleSync();Thread.sleep(300);
     if(Cfg.jumuahSilent(a)!=jb)throw new AssertionError("Friday row did not toggle back");
     if(sa.ui.scroll!=scj)throw new AssertionError("Friday row rebuilt the screen on the way back");
     // flip to silence: the row sits in the volume card, toggles in place and keeps the scroll
     View ff=findText(sa.ui.scroll,L.t(a,"خفض الصوت عند قلب الهاتف"));
     if(ff==null)throw new AssertionError("Face-down fade row missing");
     runOnMainSync(()->sa.ui.scroll.scrollTo(0,Math.max(0,topIn(sa.ui.scroll,ff)-140)));
     waitForIdleSync();Thread.sleep(400);
     Bitmap ffs=getUiAutomation().takeScreenshot();
     if(ffs!=null){try(FileOutputStream f=new FileOutputStream(new File(dir,config+"-"+lang+"-SettingsActivity-flipfade.png"))){ffs.compress(Bitmap.CompressFormat.PNG,100,f);}ffs.recycle();}
     boolean fdef=Cfg.flipFade(a);
     if(!fdef)throw new AssertionError("Face-down fade is off by default");
     final android.widget.ScrollView scf=sa.ui.scroll;
     final int fy0=scf.getScrollY();
     final View frow=(View)ff.getParent();
     runOnMainSync(()->frow.performClick());
     waitForIdleSync();Thread.sleep(300);
     if(Cfg.flipFade(a)==fdef)throw new AssertionError("Face-down row did not toggle");
     if(sa.ui.scroll!=scf)throw new AssertionError("Face-down row rebuilt the screen instead of updating in place");
     if(sa.ui.scroll.getScrollY()!=fy0)throw new AssertionError("Face-down row moved the screen: "+fy0+" -> "+sa.ui.scroll.getScrollY());
     if(findText(sa.ui.scroll,L.t(a,Cfg.flipFade(a)?"مفعّل":"متوقف"))==null)throw new AssertionError("Face-down row value did not update in place");
     View ff2=findText(sa.ui.scroll,L.t(a,"خفض الصوت عند قلب الهاتف"));
     if(ff2==null)throw new AssertionError("Face-down row lost after the toggle");
     final View frow2=(View)ff2.getParent();
     runOnMainSync(()->frow2.performClick());
     waitForIdleSync();Thread.sleep(300);
     if(Cfg.flipFade(a)!=fdef)throw new AssertionError("Face-down row did not toggle back");
     // a colour change re-colours the screen: it must keep the scroll position instead of jumping to the top
     View th=findText(sa.ui.scroll,L.t(a,"المظهر"));
     if(th==null)throw new AssertionError("Theme section missing");
     runOnMainSync(()->sa.ui.scroll.scrollTo(0,Math.max(0,topIn(sa.ui.scroll,th)-120)));
     waitForIdleSync();Thread.sleep(400);
     int ty0=sa.ui.scroll.getScrollY();
     int th0=Cfg.theme(a), ac0=Cfg.accentIndex(a);
     View dk=findText(sa.ui.scroll,L.t(a,"داكن"));
     if(dk==null)throw new AssertionError("Dark theme row missing");
     final View dkr=(View)dk.getParent();
     runOnMainSync(()->dkr.performClick());
     waitForIdleSync();Thread.sleep(600);
     if(Cfg.theme(a)!=2)throw new AssertionError("Theme did not change");
     if(Math.abs(sa.ui.scroll.getScrollY()-ty0)>2)throw new AssertionError("Theme change moved the screen: "+ty0+" -> "+sa.ui.scroll.getScrollY());
     Bitmap ths=getUiAutomation().takeScreenshot();
     if(ths!=null){try(FileOutputStream f=new FileOutputStream(new File(dir,config+"-"+lang+"-SettingsActivity-theme.png"))){ths.compress(Bitmap.CompressFormat.PNG,100,f);}ths.recycle();}
     int ty1=sa.ui.scroll.getScrollY();
     View gd=findText(sa.ui.scroll,L.t(a,"ذهبي"));
     if(gd==null)throw new AssertionError("Accent row missing after the theme change");
     // the flash: the window must be painted with the app colour (never the white theme background),
     // the activity must not be recreated, and the frames across the change are recorded to be checked
     android.graphics.drawable.Drawable wb=a.getWindow().getDecorView().getBackground();
     if(!(wb instanceof android.graphics.drawable.ColorDrawable)||((android.graphics.drawable.ColorDrawable)wb).getColor()!=sa.ui.bg)
       throw new AssertionError("Window background is not the app colour: "+wb);
     final View deco0=a.getWindow().getDecorView();
     final java.io.File vid=new File(dir,"flash-"+config+"-"+lang+".mp4");
     Thread rec=new Thread(()->{ try{
       android.os.ParcelFileDescriptor p=getUiAutomation().executeShellCommand("screenrecord --time-limit 6 --bit-rate 4000000 "+vid.getAbsolutePath());
       java.io.InputStream is=new java.io.FileInputStream(p.getFileDescriptor());
       byte[] buf=new byte[4096]; while(is.read(buf)>=0){ }
       is.close(); p.close();
     }catch(Exception e){} });
     rec.start();
     Thread.sleep(1500);
     final View gdr=(View)gd.getParent();
     runOnMainSync(()->gdr.performClick());
     waitForIdleSync();Thread.sleep(3000);
     rec.join(8000);
     if(a.isDestroyed()||a.isFinishing())throw new AssertionError("Settings activity was recreated by a preference change");
     if(a.getWindow().getDecorView()!=deco0)throw new AssertionError("Window was rebuilt by a preference change");
     if(vid.length()<10000)throw new AssertionError("No recording of the change: "+vid.length()+" bytes");
     if(Cfg.accentIndex(a)==ac0)throw new AssertionError("Accent did not change");
     if(Math.abs(sa.ui.scroll.getScrollY()-ty1)>2)throw new AssertionError("Accent change moved the screen: "+ty1+" -> "+sa.ui.scroll.getScrollY());
     Cfg.setTheme(a,th0);Cfg.setAccent(a,ac0);
     runOnMainSync(()->sa.rebuild());waitForIdleSync();Thread.sleep(300);
     runOnMainSync(()->sa.ui.scroll.scrollTo(0,0));
     waitForIdleSync();
    }
    waitForIdleSync();
    Bitmap image=getUiAutomation().takeScreenshot();if(image==null)throw new AssertionError("No screenshot");
    try(FileOutputStream f=new FileOutputStream(new File(dir,config+"-"+lang+"-"+screen.getSimpleName()+".png"))){image.compress(Bitmap.CompressFormat.PNG,100,f);}
    image.recycle();
    if(a instanceof IntroActivity){
      IntroActivity intro=(IntroActivity)a;
      for(int page=1;page<4;page++){
        runOnMainSync(()->intro.move(1));waitForIdleSync();Thread.sleep(200);
        Bitmap pic=getUiAutomation().takeScreenshot();
        try(FileOutputStream f=new FileOutputStream(new File(dir,config+"-"+lang+"-Intro-page"+page+".png"))){pic.compress(Bitmap.CompressFormat.PNG,100,f);}pic.recycle();
      }
      getTargetContext().getSharedPreferences("cfg",0).edit().putBoolean("onboarding_done",false).commit();
      runOnMainSync(()->intro.done());waitForIdleSync();
      if(!Cfg.p(getTargetContext()).getBoolean("onboarding_done",false))throw new AssertionError("Intro flag not persisted");
    }
    runOnMainSync(()->a.finish());waitForIdleSync();
   }
   // alarm receiver logic: first delivery plays, a repeat within 20 min is skipped, a very late one is skipped
   android.content.SharedPreferences sp=Cfg.p(getTargetContext());
   sp.edit().remove("lastP").remove("lastAt").commit();
   long anow=System.currentTimeMillis();
   new AdhanReceiver().onReceive(getTargetContext(),new Intent(getTargetContext(),AdhanReceiver.class).putExtra("prayer",0).putExtra("at",anow));
   long played=sp.getLong("lastAt",0);
   if(played<=0||sp.getInt("lastP",-1)!=0) throw new AssertionError("First adhan delivery not recorded");
   // the adhan service is now running: capture the notification shade with the app icon
   Thread.sleep(1200);
   getUiAutomation().performGlobalAction(4); // GLOBAL_ACTION_NOTIFICATIONS
   Thread.sleep(1200);
   Bitmap nb=getUiAutomation().takeScreenshot();
   if(nb==null) throw new AssertionError("No notification screenshot");
   try(FileOutputStream f=new FileOutputStream(new File(dir,config+"-"+lang+"-Notification.png"))){nb.compress(Bitmap.CompressFormat.PNG,100,f);}
   nb.recycle();
   getUiAutomation().performGlobalAction(1); // GLOBAL_ACTION_BACK
   Thread.sleep(400);
   Thread.sleep(50);
   new AdhanReceiver().onReceive(getTargetContext(),new Intent(getTargetContext(),AdhanReceiver.class).putExtra("prayer",0).putExtra("at",anow));
   if(sp.getLong("lastAt",0)!=played) throw new AssertionError("Repeat adhan was not skipped");
   new AdhanReceiver().onReceive(getTargetContext(),new Intent(getTargetContext(),AdhanReceiver.class).putExtra("prayer",2).putExtra("at",anow-40*60000L));
   if(sp.getLong("lastAt",0)!=played) throw new AssertionError("Very late adhan was not skipped");
   getTargetContext().startService(new Intent(getTargetContext(),AdhanService.class).setAction("stop"));
   String dl=Dbg.all(getTargetContext());
   if(!dl.contains(lang.equals("en")?"alarm fired":"وصل التنبيه")||!dl.contains(lang.equals("en")?"skipped":"تم التجاهل"))throw new AssertionError("Adhan log incomplete: "+dl);
   // Friday Dhuhr: silent notification by default, other prayers untouched, option off restores the sound
   boolean jDef=Cfg.jumuahSilent(getTargetContext());
   Cfg.setJumuahSilent(getTargetContext(),true);
   if(Cfg.soundOn(getTargetContext(),2,java.util.Calendar.FRIDAY)!=10)throw new AssertionError("Friday Dhuhr is not a silent notification by default");
   if(Cfg.soundOn(getTargetContext(),2,java.util.Calendar.THURSDAY)!=Cfg.sound(getTargetContext(),2))throw new AssertionError("Thursday Dhuhr was made silent");
   if(Cfg.soundOn(getTargetContext(),3,java.util.Calendar.FRIDAY)!=Cfg.sound(getTargetContext(),3))throw new AssertionError("Friday Asr was made silent");
   String started=lang.equals("en")?"Dhuhr: sound started":"الظهر: بدأ الصوت";
   String silentMark=lang.equals("en")?"Friday Dhuhr)":"ظهر الجمعة";
   Cfg.dowOverride=java.util.Calendar.FRIDAY;
   sp.edit().remove("lastP").remove("lastAt").commit();
   new AdhanReceiver().onReceive(getTargetContext(),new Intent(getTargetContext(),AdhanReceiver.class).putExtra("prayer",2).putExtra("at",System.currentTimeMillis()));
   Thread.sleep(1500);
   String jlog=Dbg.all(getTargetContext());
   if(!jlog.contains(silentMark))throw new AssertionError("Friday Dhuhr log line missing: "+jlog);
   if(jlog.contains(started))throw new AssertionError("Friday Dhuhr played the adhan");
   NotificationManager jnm=(NotificationManager)getTargetContext().getSystemService(Context.NOTIFICATION_SERVICE);
   boolean inShade=false;
   StringBuilder ids=new StringBuilder();
   for(android.service.notification.StatusBarNotification sb:jnm.getActiveNotifications()){ids.append(sb.getId()).append(":").append(sb.getPackageName()).append(" ");if(sb.getId()==AdhanService.NOTIFY_ID)inShade=true;}
   if(!inShade)throw new AssertionError("Friday Dhuhr notification is not in the shade; active=["+ids+"] enabled="+jnm.areNotificationsEnabled()+" log="+Dbg.all(getTargetContext()));
   for(android.service.notification.StatusBarNotification sb:jnm.getActiveNotifications())
     if(sb.getId()==AdhanService.NOTIFY_ID && sb.getNotification().actions!=null && sb.getNotification().actions.length>0)
       throw new AssertionError("Silent notification offers a stop action although nothing is playing");
   getUiAutomation().performGlobalAction(4);Thread.sleep(1200);
   Bitmap jn=getUiAutomation().takeScreenshot();
   if(jn!=null){try(FileOutputStream f=new FileOutputStream(new File(dir,config+"-"+lang+"-NotificationJumuah.png"))){jn.compress(Bitmap.CompressFormat.PNG,100,f);}jn.recycle();}
   getUiAutomation().performGlobalAction(1);Thread.sleep(300);
   Cfg.setJumuahSilent(getTargetContext(),false);
   sp.edit().remove("lastP").remove("lastAt").commit();
   new AdhanReceiver().onReceive(getTargetContext(),new Intent(getTargetContext(),AdhanReceiver.class).putExtra("prayer",2).putExtra("at",System.currentTimeMillis()));
   Thread.sleep(1500);
   if(!Dbg.all(getTargetContext()).contains(started))throw new AssertionError("Friday Dhuhr did not sound with the option off: "+Dbg.all(getTargetContext()));
   getTargetContext().startService(new Intent(getTargetContext(),AdhanService.class).setAction("stop"));
   jnm.cancel(AdhanService.NOTIFY_ID);
   Cfg.setJumuahSilent(getTargetContext(),jDef);
   Cfg.dowOverride=0;
   // visible fallback alert when the sound cannot play
   Dbg.fallback(getTargetContext(),3,"test");
   Thread.sleep(1000);
   getUiAutomation().performGlobalAction(4);Thread.sleep(1200);
   Bitmap fb=getUiAutomation().takeScreenshot();
   if(fb!=null){try(FileOutputStream f=new FileOutputStream(new File(dir,config+"-"+lang+"-NotificationFallback.png"))){fb.compress(Bitmap.CompressFormat.PNG,100,f);}fb.recycle();}
   getUiAutomation().performGlobalAction(1);Thread.sleep(300);
   // flip to silence: the detector and the two-second ramp, on the app's own class
   if(!FlipFade.faceDown(0.2f,-0.4f,-9.6f))throw new AssertionError("A phone face down on the floor is not detected");
   if(FlipFade.faceDown(0f,0f,9.6f)||FlipFade.faceDown(0f,9.8f,0f)||FlipFade.faceDown(0f,0f,-4f)||FlipFade.faceDown(8f,1f,-7f))
     throw new AssertionError("A phone that is not face down counts as face down");
   if(FlipFade.DURATION_MS!=2000)throw new AssertionError("The fade is not two seconds: "+FlipFade.DURATION_MS);
   if(Math.abs(FlipFade.gainAt(1f,1000)-0.5f)>0.01f)throw new AssertionError("The fade is not half way at one second: "+FlipFade.gainAt(1f,1000));
   if(FlipFade.gainAt(1f,2000)!=0f)throw new AssertionError("The fade does not end in silence");
   float prevg=1f;int fsteps=0;
   for(long t=0;t<=2000;t+=FlipFade.STEP_MS){float g=FlipFade.gainAt(1f,t);if(g>prevg)throw new AssertionError("The fade rises at "+t+" ms");prevg=g;fsteps++;}
   if(fsteps<80)throw new AssertionError("The fade has too few steps to be smooth: "+fsteps);
   // 2.24: an old built-in sound id (2..8, no longer inside the app) is read as the recording that replaced it,
   // so the alarm is not scheduled for a sound the player cannot open
   sp.edit().putInt("snd0",3).commit();
   if(Cfg.soundRaw(getTargetContext(),0)!=1)throw new AssertionError("Old sound id 3 was not read as the recording: "+Cfg.soundRaw(getTargetContext(),0));
   sp.edit().remove("snd0").commit();
   // 2.24: a slot whose prayer has already passed today is cancelled, so an alarm left over from another clock
   // or timezone cannot ring at the minute it was set for in the previous zone
   android.app.AlarmManager amgr=(android.app.AlarmManager)getTargetContext().getSystemService(Context.ALARM_SERVICE);
   long[] todayT=Alarms.day(getTargetContext(),java.util.Calendar.getInstance());
   int pastSlot=-1;
   for(int i=0;i<6;i++)if(todayT[i]<System.currentTimeMillis()
       && Cfg.soundOn(getTargetContext(),i,java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK))!=0){pastSlot=i;break;}
   if(pastSlot>=0){
     android.app.PendingIntent spi=android.app.PendingIntent.getBroadcast(getTargetContext(),pastSlot,
       new Intent(getTargetContext(),AdhanReceiver.class).putExtra("prayer",pastSlot).putExtra("at",0L),
       android.app.PendingIntent.FLAG_UPDATE_CURRENT|android.app.PendingIntent.FLAG_IMMUTABLE);
     try { amgr.setExactAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP,System.currentTimeMillis()+120000L,spi); }
     catch(Exception e){ amgr.set(android.app.AlarmManager.RTC_WAKEUP,System.currentTimeMillis()+120000L,spi); }
     if(android.app.PendingIntent.getBroadcast(getTargetContext(),pastSlot,new Intent(getTargetContext(),AdhanReceiver.class),android.app.PendingIntent.FLAG_NO_CREATE|android.app.PendingIntent.FLAG_IMMUTABLE)==null)
       throw new AssertionError("The stale alarm was not there to begin with");
     Alarms.scheduleNext(getTargetContext());
     if(android.app.PendingIntent.getBroadcast(getTargetContext(),pastSlot,new Intent(getTargetContext(),AdhanReceiver.class),android.app.PendingIntent.FLAG_NO_CREATE|android.app.PendingIntent.FLAG_IMMUTABLE)!=null)
       throw new AssertionError("A passed prayer slot kept its old alarm");
   }
   // audio focus: with something else playing, the adhan must take the focus so the other app pauses
   AudioManager fam=(AudioManager)getTargetContext().getSystemService(Context.AUDIO_SERVICE);
   final int[] lost={Integer.MIN_VALUE};
   android.media.AudioAttributes faa=new android.media.AudioAttributes.Builder()
     .setUsage(android.media.AudioAttributes.USAGE_MEDIA).setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC).build();
   android.media.AudioFocusRequest myFocus=new android.media.AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
     .setAudioAttributes(faa).setOnAudioFocusChangeListener(c->lost[0]=c).build();
   if(fam.requestAudioFocus(myFocus)!=AudioManager.AUDIOFOCUS_REQUEST_GRANTED)throw new AssertionError("Could not hold the audio focus for the test");
   sp.edit().remove("lastP").remove("lastAt").commit();
   new AdhanReceiver().onReceive(getTargetContext(),new Intent(getTargetContext(),AdhanReceiver.class).putExtra("prayer",4).putExtra("at",System.currentTimeMillis()));
   Thread.sleep(1500);
   if(lost[0]!=AudioManager.AUDIOFOCUS_LOSS&&lost[0]!=AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
     throw new AssertionError("The adhan did not take the audio focus, so another app can play underneath it: "+lost[0]);
   fam.abandonAudioFocusRequest(myFocus);
   getTargetContext().startService(new Intent(getTargetContext(),AdhanService.class).setAction("stop"));
   result.putString("stream","PASS "+config+" "+lang+": 6 screens launched, root direction correct, qibla pulse edge-triggered, Friday row in place, colour changes keep the scroll, screenshots saved, alarm dedup verified, picked file kept from the main screen, old sound id repaired, stale alarm dropped"+hapNote+"\n");finish(Activity.RESULT_OK,result);
  }catch(Throwable t){result.putString("stream","FAIL "+android.util.Log.getStackTraceString(t));finish(Activity.RESULT_CANCELED,result);}
 }
}
