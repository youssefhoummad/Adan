package com.temzit.adan;
import android.app.*;
import android.os.*;
import android.content.*;
import android.content.pm.ActivityInfo;
import android.graphics.Bitmap;
import android.view.*;
import android.widget.*;
import java.io.*;
public class UiProbe extends Instrumentation {
 Bundle args;
 @Override public void onCreate(Bundle b) { args=b; start(); }
 @Override public void onStart() {
  Bundle result=new Bundle();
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
    }
    if(a instanceof CalendarActivity) {
     CalendarActivity cal=(CalendarActivity)a;String before=cal.selG.getText().toString();
     runOnMainSync(()->cal.shift(7));if(before.equals(cal.selG.getText().toString()))throw new AssertionError("Week forward failed");
     runOnMainSync(()->cal.shift(-7));if(!before.equals(cal.selG.getText().toString()))throw new AssertionError("Week back failed");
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
   Thread.sleep(50);
   new AdhanReceiver().onReceive(getTargetContext(),new Intent(getTargetContext(),AdhanReceiver.class).putExtra("prayer",0).putExtra("at",anow));
   if(sp.getLong("lastAt",0)!=played) throw new AssertionError("Repeat adhan was not skipped");
   new AdhanReceiver().onReceive(getTargetContext(),new Intent(getTargetContext(),AdhanReceiver.class).putExtra("prayer",2).putExtra("at",anow-40*60000L));
   if(sp.getLong("lastAt",0)!=played) throw new AssertionError("Very late adhan was not skipped");
   getTargetContext().startService(new Intent(getTargetContext(),AdhanService.class).setAction("stop"));
   result.putString("stream","PASS "+config+" "+lang+": 6 screens launched, root direction correct, screenshots saved, alarm dedup verified\n");finish(Activity.RESULT_OK,result);
  }catch(Throwable t){result.putString("stream","FAIL "+android.util.Log.getStackTraceString(t));finish(Activity.RESULT_CANCELED,result);}
 }
}
