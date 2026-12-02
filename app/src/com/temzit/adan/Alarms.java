package com.temzit.adan;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import java.util.Calendar;

final class Alarms {
    /** One alarm slot per prayer for today and tomorrow, so every prayer stands on its own. */
    static final int SLOTS = 12; // 2 days x 6 prayers

    /** Times for a local calendar day with the chosen city. */
    static long[] day(Context c, Calendar cal) {
        double[] p = Cfg.pos(c);
        return PrayerCalc.times(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH), p[0], p[1], p[2]);
    }

    /** Schedules every upcoming prayer that has a sound or notification chosen, today and tomorrow. Safe to call often. */
    static void scheduleNext(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        for (int r = 0; r < SLOTS; r++) {
            PendingIntent pi = PendingIntent.getBroadcast(c, r, new Intent(c, AdhanReceiver.class), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            am.cancel(pi);
        }
        long now = System.currentTimeMillis();
        Calendar cal = Calendar.getInstance();
        for (int add = 0; add < 2; add++) {
            long[] t = day(c, cal);
            for (int i = 0; i < 6; i++) {
                if (t[i] > now + 1000 && Cfg.sound(c, i) != 0) {
                    int req = add * 6 + i;
                    Intent x = new Intent(c, AdhanReceiver.class).putExtra("prayer", i).putExtra("at", t[i]);
                    PendingIntent p2 = PendingIntent.getBroadcast(c, req, x, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                    try {
                        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms())
                            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t[i], p2);
                        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t[i], p2);
                    } catch (SecurityException e) {
                        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t[i], p2);
                    }
                }
            }
            cal.add(Calendar.DAY_OF_MONTH, 1);
        }
    }
}
