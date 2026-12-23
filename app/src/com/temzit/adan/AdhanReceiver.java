package com.temzit.adan;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

public class AdhanReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent in) {
        String a = in.getAction();
        if (a == null && in.hasExtra("prayer")) {
            int p = in.getIntExtra("prayer", 0);
            if (p < 0 || p >= Cfg.PRAYERS.length) { Alarms.scheduleNext(c); return; }
            long at = in.getLongExtra("at", 0);
            long now = System.currentTimeMillis();
            long late = now - at;
            String ar = L.t(c, Cfg.PRAYERS[p]);
            Dbg.log(c, ar + ": وصل التنبيه (تأخر " + (late / 1000) + " ث)", ar + ": alarm fired (" + (late / 1000) + " s late)");
            SharedPreferences sp = Cfg.p(c);
            // skip a repeat delivery of the same prayer within 20 minutes
            boolean dup = sp.getInt("lastP", -1) == p && now - sp.getLong("lastAt", 0) < 20 * 60000L;
            // ignore very late deliveries (device was off), and early ones after a clock change
            if (late >= 0 && late < 30 * 60000L && !dup) {
                sp.edit().putInt("lastP", p).putLong("lastAt", now).apply();
                Intent s = new Intent(c, AdhanService.class).putExtra("prayer", p);
                try {
                    c.startForegroundService(s);
                    Dbg.log(c, ar + ": طُلب تشغيل الخدمة", ar + ": service start requested");
                } catch (Exception e) {
                    Dbg.log(c, ar + ": النظام رفض تشغيل الخدمة (" + e.getClass().getSimpleName() + ")", ar + ": system refused the service (" + e.getClass().getSimpleName() + ")");
                    Dbg.fallback(c, p, e.getClass().getSimpleName());
                }
            } else {
                String why = dup ? "مكرر" : (late < 0 ? "مبكر" : "متأخر جداً");
                String whyEn = dup ? "duplicate" : (late < 0 ? "too early" : "too late");
                Dbg.log(c, ar + ": تم التجاهل (" + why + ")", ar + ": skipped (" + whyEn + ")");
            }
        } else if (a == null) {
            Dbg.log(c, "إعادة الجدولة اليومية", "Daily reschedule");
        }
        Alarms.scheduleNext(c);
    }
}
