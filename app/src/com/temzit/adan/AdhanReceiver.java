package com.temzit.adan;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class AdhanReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent in) {
        String a = in.getAction();
        if (a == null && in.hasExtra("prayer")) {
            int p = in.getIntExtra("prayer", 0);
            long at = in.getLongExtra("at", 0);
            // ignore very late deliveries (device was off), still keep the chain going
            if (System.currentTimeMillis() - at < 10 * 60000L) {
                Intent s = new Intent(c, AdhanService.class).putExtra("prayer", p);
                try { c.startForegroundService(s); } catch (Exception e) { /* background start refused */ }
            }
        }
        Alarms.scheduleNext(c);
    }
}
