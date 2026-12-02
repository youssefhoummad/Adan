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
            long at = in.getLongExtra("at", 0);
            long now = System.currentTimeMillis();
            long late = now - at;
            SharedPreferences sp = Cfg.p(c);
            // skip a repeat delivery of the same prayer within 20 minutes
            boolean dup = sp.getInt("lastP", -1) == p && now - sp.getLong("lastAt", 0) < 20 * 60000L;
            // ignore very late deliveries (device was off), and early ones after a clock change
            if (late >= 0 && late < 30 * 60000L && !dup) {
                sp.edit().putInt("lastP", p).putLong("lastAt", now).apply();
                Intent s = new Intent(c, AdhanService.class).putExtra("prayer", p);
                try { c.startForegroundService(s); } catch (Exception e) { /* background start refused */ }
            }
        }
        Alarms.scheduleNext(c);
    }
}
