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

    static final int SAFETY_REQ = 100;

    /** Schedules every upcoming prayer that has a sound or notification chosen, today and tomorrow. Safe to call often.
     *  Alarms are replaced in place, never cancelled and skipped, so no prayer can be dropped by a late call. */
    static void scheduleNext(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        long now = System.currentTimeMillis();
        boolean exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms();
        Calendar cal = Calendar.getInstance();
        long first = 0;
        int firstP = -1;
        for (int add = 0; add < 2; add++) {
            long[] t = day(c, cal);
            int dow = cal.get(Calendar.DAY_OF_WEEK);
            for (int i = 0; i < 6; i++) {
                int req = add * 6 + i;
                if (Cfg.soundOn(c, i, dow) == 0) {
                    PendingIntent old = PendingIntent.getBroadcast(c, req, new Intent(c, AdhanReceiver.class), PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
                    if (old != null) { am.cancel(old); old.cancel(); }
                    continue;
                }
                if (t[i] > now) {
                    Intent x = new Intent(c, AdhanReceiver.class).putExtra("prayer", i).putExtra("at", t[i]);
                    PendingIntent p2 = PendingIntent.getBroadcast(c, req, x, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                    try {
                        if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t[i], p2);
                        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t[i], p2);
                    } catch (SecurityException e) {
                        exact = false;
                        try { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t[i], p2); } catch (Exception e2) { }
                    }
                    if (first == 0 || t[i] < first) { first = t[i]; firstP = i; }
                } else {
                    // The prayer is already past today, so any alarm still standing in this slot was set for
                    // another clock or another timezone and would ring at the wrong minute: drop it.
                    PendingIntent old = PendingIntent.getBroadcast(c, req, new Intent(c, AdhanReceiver.class), PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
                    if (old != null) { am.cancel(old); old.cancel(); }
                }
            }
            cal.add(Calendar.DAY_OF_MONTH, 1);
        }
        // daily safety alarm at 04:00 local: rebuilds the schedule even if every prayer alarm was lost
        Calendar s = Calendar.getInstance();
        s.set(Calendar.HOUR_OF_DAY, 4); s.set(Calendar.MINUTE, 0); s.set(Calendar.SECOND, 0); s.set(Calendar.MILLISECOND, 0);
        if (s.getTimeInMillis() <= now) s.add(Calendar.DAY_OF_MONTH, 1);
        PendingIntent sp = PendingIntent.getBroadcast(c, SAFETY_REQ, new Intent(c, AdhanReceiver.class), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        try { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, s.getTimeInMillis(), sp); } catch (Exception e) { }
        // note the next alarm once, so the log shows what was set and whether it is exact
        if (firstP >= 0) {
            String key = first + (exact ? "e" : "i");
            if (!key.equals(Cfg.p(c).getString("dbgNext", ""))) {
                Cfg.p(c).edit().putString("dbgNext", key).apply();
                String n = L.t(c, Cfg.PRAYERS[firstP]);
                Dbg.log(c, "التالي: " + n + " " + Dbg.hms(first).substring(6, 11) + (exact ? " (دقيق)" : " (غير دقيق: إذن المنبّه الدقيق مفقود)"),
                        "Next: " + n + " " + Dbg.hms(first).substring(6, 11) + (exact ? " (exact)" : " (inexact: exact alarm permission missing)"));
            }
        }
    }
}
