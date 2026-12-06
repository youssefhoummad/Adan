package com.temzit.adan;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import java.util.Calendar;

/** Small on-device record of what the adhan alarms did, plus a visible fallback when sound cannot play. */
final class Dbg {
    static final int KEEP = 10;
    static final String CH = "adhan_alert";

    static String hms(long t) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        return Cfg.two(c.get(Calendar.DAY_OF_MONTH)) + "/" + Cfg.two(c.get(Calendar.MONTH) + 1) + " "
                + Cfg.two(c.get(Calendar.HOUR_OF_DAY)) + ":" + Cfg.two(c.get(Calendar.MINUTE)) + ":" + Cfg.two(c.get(Calendar.SECOND));
    }

    /** Newest line first, kept in the language of the moment it was written. */
    static synchronized void log(Context c, String ar, String en) {
        try {
            SharedPreferences sp = Cfg.p(c);
            String line = hms(System.currentTimeMillis()) + "  " + (L.en(c) ? en : ar);
            String old = sp.getString("dbg", "");
            String[] parts = old.isEmpty() ? new String[0] : old.split("\n");
            StringBuilder b = new StringBuilder(line);
            for (int i = 0; i < parts.length && i < KEEP - 1; i++) b.append('\n').append(parts[i]);
            sp.edit().putString("dbg", b.toString()).commit();
        } catch (Exception e) { /* logging must never break the alarm */ }
    }

    static String all(Context c) { return Cfg.p(c).getString("dbg", ""); }

    /** Visible, audible alert for when the adhan sound could not start. */
    static void fallback(Context c, int prayer, String why) {
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            NotificationChannel ch = new NotificationChannel(CH, L.en(c) ? "Adhan alert" : "تنبيه الأذان", NotificationManager.IMPORTANCE_HIGH);
            ch.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                    new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
            nm.createNotificationChannel(ch);
            PendingIntent open = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
            Notification n = new Notification.Builder(c, CH)
                    .setSmallIcon(R.drawable.ic_stat_adan)
                    .setColor(Cfg.ACCENTS[Cfg.accentIndex(c)])
                    .setContentTitle(L.t(c, "حان وقت ") + L.t(c, Cfg.PRAYERS[prayer]))
                    .setContentText(L.en(c) ? "The adhan sound could not play" : "تعذّر تشغيل صوت الأذان")
                    .setContentIntent(open)
                    .setCategory(Notification.CATEGORY_ALARM)
                    .setAutoCancel(true).build();
            nm.notify(8, n);
            log(c, "تنبيه بديل: " + why, "Fallback alert: " + why);
        } catch (Exception e) { /* nothing more can be done */ }
    }
}
