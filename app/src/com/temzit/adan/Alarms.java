package com.temzit.adan;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import java.util.Calendar;

final class Alarms {
    /** Times for a local calendar day with the chosen city. */
    static long[] day(Context c, Calendar cal) {
        double[] p = Cfg.pos(c);
        return PrayerCalc.times(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH), p[0], p[1], p[2]);
    }

    /** Schedules the next prayer that has a sound or notification chosen. Safe to call often. */
    static void scheduleNext(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        Intent in = new Intent(c, AdhanReceiver.class);
        PendingIntent pi = PendingIntent.getBroadcast(c, 1, in, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        am.cancel(pi);
        long now = System.currentTimeMillis();
        Calendar cal = Calendar.getInstance();
        for (int add = 0; add < 3; add++) {
            long[] t = day(c, cal);
            for (int i = 0; i < 6; i++) {
                if (t[i] > now + 1000 && Cfg.sound(c, i) != 0) {
                    Intent x = new Intent(c, AdhanReceiver.class).putExtra("prayer", i).putExtra("at", t[i]);
                    PendingIntent p2 = PendingIntent.getBroadcast(c, 1, x, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                    try {
                        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms())
                            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t[i], p2);
                        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t[i], p2);
                    } catch (SecurityException e) {
                        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t[i], p2);
                    }
                    return;
                }
            }
            cal.add(Calendar.DAY_OF_MONTH, 1);
        }
    }
}
