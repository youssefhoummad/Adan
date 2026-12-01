package com.temzit.adan;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.Calendar;
import java.util.Locale;

public class MainActivity extends Activity {
    @Override protected void attachBaseContext(android.content.Context base) { super.attachBaseContext(L.wrap(base)); }
    Ui ui;
    int dayOffset = 0;
    TextView city, gDate, hDate, nextName, nextTime, countdown;
    LinearLayout[] rows = new LinearLayout[6];
    android.widget.ImageView[] bells = new android.widget.ImageView[6];
    TextView[] times = new TextView[6], snds = new TextView[6], badges = new TextView[6];
    long nextAt;
    final Handler h = new Handler();
    final Runnable tick = new Runnable() {
        @Override public void run() { updateCountdown(); h.postDelayed(this, 1000); }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (!Cfg.p(this).getBoolean("onboarding_done",false)) {
            startActivity(new Intent(this,IntroActivity.class));finish();return;
        }
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != 0)
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
    }

    @Override protected void onResume() {
        super.onResume();
        if(isFinishing())return;
        build();
        refresh();
        Alarms.scheduleNext(this);
        h.removeCallbacks(tick);
        h.post(tick);
    }

    @Override protected void onPause() { super.onPause(); h.removeCallbacks(tick); }

    void build() {
        ui = new Ui(this);
        ui.rtl(this);
        LinearLayout root = ui.vbox();
        root.setPadding(ui.dp(20), ui.dp(20), ui.dp(20), ui.dp(24));

        LinearLayout body = ui.tablet() ? ui.hbox() : ui.vbox();
        body.setGravity(Gravity.TOP);
        LinearLayout overview = ui.vbox(), schedule = ui.vbox();
        if (ui.tablet()) {
            body.addView(overview, ui.lp(0,-2,1,0,0,12,0));
            body.addView(schedule, ui.lp(0,-2,1,12,0,0,0));
        } else { body.addView(overview); body.addView(schedule); }
        root.addView(body);
        city = ui.tv("", 22, ui.text, true);
        city.setMinHeight(ui.dp(44));
        city.setGravity(Gravity.CENTER_VERTICAL);
        city.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class).putExtra("pickCity", true)));
        overview.addView(city);
        gDate = ui.tv("", 14, ui.sub, false);
        hDate = ui.tv("", 14, ui.sub, false);
        overview.addView(gDate);
        overview.addView(hDate);
        overview.addView(ui.space(24));

        LinearLayout nc = ui.vbox();
        nc.setBackground(ui.shape(ui.accentBg, 20));
        nc.setPadding(ui.dp(20), ui.dp(20), ui.dp(20), ui.dp(20));
        TextView l1 = ui.tv(L.t(MainActivity.this, "الصلاة القادمة"), 14, ui.sub, false);
        nextName = ui.tv("", 26, ui.accentTx, true);
        nextTime = ui.tv("", 18, ui.text, false);
        nextTime.setTypeface(Ui.medium());
        TextView l2 = ui.tv(L.t(MainActivity.this, "الوقت المتبقي"), 14, ui.sub, false);
        countdown = ui.tv("", 42, ui.text, true);
        countdown.setTextDirection(View.TEXT_DIRECTION_LTR);
        countdown.setGravity(Gravity.START);
        nc.addView(l1); nc.addView(nextName); nc.addView(nextTime);
        nc.addView(ui.space(16));
        nc.addView(l2); nc.addView(countdown);
        overview.addView(nc);
        overview.addView(ui.space(28));

        for (int i = 0; i < 6; i++) {
            final int idx = i;
            LinearLayout r = ui.hbox();
            r.setPadding(ui.dp(12), ui.dp(12), ui.dp(12), ui.dp(12));
            TextView n = ui.tv(L.t(this, Cfg.PRAYERS[i]), 18, ui.text, false);
            n.setTypeface(Ui.medium());
            snds[i] = ui.tv("", 13, ui.sub, false);
            badges[i] = ui.tv(L.t(MainActivity.this, "القادمة"), 12, ui.accentTx, true);
            badges[i].setVisibility(View.GONE);
            LinearLayout nb = ui.vbox();
            nb.addView(n);
            times[i] = ui.tv("", 18, ui.text, false);
            times[i].setTypeface(Ui.medium());
            times[i].setTextDirection(View.TEXT_DIRECTION_LTR);
            r.addView(nb, ui.lp(0, -2, 1, 0, 0, 0, 0));
            r.addView(badges[i], ui.lp(-2, -2, 0, 8, 0, 8, 0));
            r.addView(times[i]);
            android.widget.ImageView bell = new android.widget.ImageView(this);
            bell.setPadding(ui.dp(12), ui.dp(12), ui.dp(12), ui.dp(12));
            bell.setOnClickListener(v -> {
                if (Cfg.soundRaw(this, idx) == 0) { SettingsActivity.pickSound(this, idx, this::refresh); return; }
                Cfg.setMuted(this, idx, !Cfg.muted(this, idx));
                Alarms.scheduleNext(this);
                refresh();
            });
            bells[i] = bell;
            r.addView(bell, ui.lp(ui.dp(48), ui.dp(48), 0, 4, 0, 0, 0));
            r.setOnClickListener(v -> SettingsActivity.pickSound(this, idx, this::refresh));
            rows[i] = r;
            schedule.addView(r, ui.lp(-1, -2, 0, 0, i == 0 ? 0 : 8, 0, 0));
        }
        root.addView(ui.space(16));
        TextView note = ui.tv(L.t(MainActivity.this, "المواقيت محسوبة بلا إنترنت وفق جداول وزارة الأوقاف والشؤون الإسلامية، وقد تختلف دقيقة واحدة. التاريخ الهجري تقريبي، ويمكن تعديله من الإعدادات."), 13, ui.sub, false);
        root.addView(note);
        setContentView(ui.page(this, root, 0));
    }

    Calendar day() {
        Calendar c = Calendar.getInstance();
        c.add(Calendar.DAY_OF_MONTH, dayOffset);
        return c;
    }

    String hm(long t) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        return Cfg.two(c.get(Calendar.HOUR_OF_DAY)) + ":" + Cfg.two(c.get(Calendar.MINUTE));
    }

    void refresh() {
        Calendar c = day();
        city.setText(Cfg.cityName(this));
        int y = c.get(Calendar.YEAR), m = c.get(Calendar.MONTH) + 1, d = c.get(Calendar.DAY_OF_MONTH);
        gDate.setText(L.t(this, Cfg.DAYS[c.get(Calendar.DAY_OF_WEEK) - 1]) + " " + d + " " + L.t(this, Cfg.MONTHS[m - 1]) + " " + y);
        int[] hj = Hijri.fromGregorian(y, m, d, Cfg.hijriAdj(this));
        hDate.setText(hj[2] + " " + L.t(this, Hijri.MONTHS[hj[1] - 1]) + " " + hj[0] + L.t(MainActivity.this, " هـ"));
        long[] t = Alarms.day(this, c);
        for (int i = 0; i < 6; i++) {
            times[i].setText(hm(t[i]));
            int s = Cfg.sound(this, i);
            snds[i].setText(s == 0 ? L.t(MainActivity.this, "بدون تنبيه") : Cfg.soundName(this, s));
            boolean on = Cfg.soundRaw(this, i) != 0 && !Cfg.muted(this, i);
            bells[i].setImageResource(on ? R.drawable.ic_bell : R.drawable.ic_bell_off);
            bells[i].setColorFilter(on ? ui.accentTx : ui.sub);
            bells[i].setContentDescription(on ? L.t(MainActivity.this, "كتم الأذان") : L.t(MainActivity.this, "تشغيل الأذان"));
        }
        updateNext();
    }

    void updateNext() {
        long now = System.currentTimeMillis();
        Calendar c = Calendar.getInstance();
        int pick = -1;
        long at = 0;
        for (int add = 0; add < 2 && pick < 0; add++) {
            long[] t = Alarms.day(this, c);
            for (int i = 0; i < 6; i++) {
                if (i == 1) continue;
                if (t[i] > now) { pick = i; at = t[i]; break; }
            }
            c.add(Calendar.DAY_OF_MONTH, 1);
        }
        for (int i = 0; i < 6; i++) { rows[i].setBackground(ui.shape(ui.card, 20)); badges[i].setVisibility(View.GONE); }
        if (pick >= 0) {
            nextName.setText(L.t(this, Cfg.PRAYERS[pick]));
            nextTime.setText(hm(at));
            nextAt = at;
            if (dayOffset == 0 && Calendar.getInstance().get(Calendar.DAY_OF_MONTH) == new java.util.Date(at).getDate()) {
                rows[pick].setBackground(ui.shape(ui.accentBg, 20));
                badges[pick].setVisibility(View.VISIBLE);
            }
        }
        updateCountdown();
    }

    void updateCountdown() {
        long left = nextAt - System.currentTimeMillis();
        if (left < 0) { updateNext(); return; }
        long s = left / 1000;
        countdown.setText(String.format(Locale.US, "%02d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60));
    }
}
