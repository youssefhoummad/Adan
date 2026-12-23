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
import android.widget.TextView;
import java.util.Calendar;
import java.util.Locale;

public class MainActivity extends Activity {
    @Override protected void attachBaseContext(android.content.Context base) { super.attachBaseContext(L.wrap(base)); }
    Ui ui;
    TextView city, gDate, hDate, nextName, nextTime, countdown;
    LinearLayout[] rows = new LinearLayout[6];
    android.widget.ImageView[] bells = new android.widget.ImageView[6];
    TextView[] times = new TextView[6], snds = new TextView[6], badges = new TextView[6];
    long clockSkew; // 0 in normal use; set by UI tests only
    long now() { return System.currentTimeMillis() + clockSkew; }
    long nextAt, curAt;
    int curPrayer;
    TextView l1, l2;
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

    /** A prayer row can open the sound chooser from this screen, so the picked adhan file lands here. */
    @Override protected void onActivityResult(int req, int res, Intent data) {
        if (req == SettingsActivity.REQ_FILE && res == RESULT_OK) {
            SettingsActivity.applyPickedSound(this, data);
            refresh();
        }
    }

    void build() {
        ui = new Ui(this);
        ui.rtl(this);
        LinearLayout root = ui.vbox();
        root.setPadding(ui.dp(20), ui.dp(20), ui.dp(20), ui.dp(24));

        LinearLayout body = ui.wide() ? ui.hbox() : ui.vbox();
        body.setGravity(Gravity.TOP);
        LinearLayout overview = ui.vbox(), schedule = ui.vbox();
        if (ui.wide()) {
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
        nc.setPadding(ui.dp(20), ui.dp(20), ui.dp(20), ui.dp(20));
        l1 = ui.tv(L.t(MainActivity.this, "الصلاة القادمة"), 14, ui.sub, false);
        nextName = ui.tv("", 26, ui.accentTx, true);
        nextTime = ui.tv("", 18, ui.text, false);
        nextTime.setTypeface(Ui.medium());
        l2 = ui.tv(L.t(MainActivity.this, "الوقت المتبقي"), 14, ui.sub, false);
        countdown = ui.tv("", 42, ui.text, true);
        countdown.setTextDirection(View.TEXT_DIRECTION_LTR);
        countdown.setGravity(Gravity.START);
        nc.addView(l1); nc.addView(nextName); nc.addView(nextTime);
        nc.addView(ui.space(16));
        nc.addView(l2); nc.addView(countdown);
        android.view.View card = cardWithBg(nc);
        overview.addView(card);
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

    Calendar day() { return Calendar.getInstance(); }

    String hm(long t) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        return Cfg.two(c.get(Calendar.HOUR_OF_DAY)) + ":" + Cfg.two(c.get(Calendar.MINUTE));
    }

    /** Next-prayer card: the content over a blurred, dimmed image when one is chosen. */
    android.view.View cardWithBg(android.widget.LinearLayout content) {
        android.graphics.Bitmap bm = cardBitmap();
        if (bm == null) { content.setBackground(ui.shape(ui.accentBg, 20)); return content; }
        android.widget.FrameLayout fl = new android.widget.FrameLayout(this);
        fl.setBackground(ui.shape(ui.accentBg, 20));
        android.widget.ImageView iv = new android.widget.ImageView(this);
        iv.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
        iv.setImageBitmap(bm);
        roundClip(iv, 20);
        fl.addView(iv, new android.widget.FrameLayout.LayoutParams(-1, -1));
        android.view.View scrim = new android.view.View(this);
        scrim.setBackgroundColor(Cfg.dark(this) ? 0x78000000 : 0x5EFFFFFF);
        roundClip(scrim, 20);
        fl.addView(scrim, new android.widget.FrameLayout.LayoutParams(-1, -1));
        fl.addView(content);
        return fl;
    }

    void roundClip(android.view.View v, float dp) {
        final float r = ui.dp(dp);
        v.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override public void getOutline(android.view.View view, android.graphics.Outline o) {
                o.setRoundRect(0, 0, view.getWidth(), view.getHeight(), r);
            }
        });
        v.setClipToOutline(true);
    }

    /** What the cached card image was built for, so a change of picture is picked up and nothing else is redone. */
    String bgKey;
    android.graphics.Bitmap bgBmp;

    /** Bundled default image, or the user's own image with a cheap blur (shrink and stretch). */
    android.graphics.Bitmap cardBitmap() {
        String key = Cfg.cardBg(this) + "|" + Cfg.cardBgUri(this);
        if (bgBmp != null && key.equals(bgKey)) return bgBmp;
        bgBmp = loadCardBitmap();
        bgKey = key;
        return bgBmp;
    }

    android.graphics.Bitmap loadCardBitmap() {
        int mode = Cfg.cardBg(this);
        try {
            if (mode == 1)
                return android.graphics.BitmapFactory.decodeResource(getResources(), R.drawable.card_bg_default);
            if (mode != 2) return null;
            String u = Cfg.cardBgUri(this);
            if (u == null) return null;
            android.net.Uri uri = android.net.Uri.parse(u);
            android.graphics.BitmapFactory.Options bounds = new android.graphics.BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            java.io.InputStream in = getContentResolver().openInputStream(uri);
            android.graphics.BitmapFactory.decodeStream(in, null, bounds);
            in.close();
            android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
            o.inSampleSize = Math.max(1, Math.min(bounds.outWidth, bounds.outHeight) / 600);
            in = getContentResolver().openInputStream(uri);
            android.graphics.Bitmap src = android.graphics.BitmapFactory.decodeStream(in, null, o);
            in.close();
            if (src == null) return null;
            android.graphics.Bitmap small = android.graphics.Bitmap.createScaledBitmap(src, Math.max(1, src.getWidth() / 20), Math.max(1, src.getHeight() / 20), true);
            return android.graphics.Bitmap.createScaledBitmap(small, src.getWidth(), src.getHeight(), true);
        } catch (Exception e) { return null; }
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
        long now = now();
        Calendar c = Calendar.getInstance();
        int pick = -1;
        long at = 0;
        curAt = 0;
        long[] td = Alarms.day(this, Calendar.getInstance());
        for (int i = 0; i < 6; i++) {
            if (i != 1 && td[i] <= now && now - td[i] < 30 * 60000L) { curAt = td[i]; curPrayer = i; }
        }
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
            Calendar atDay = Calendar.getInstance();
            atDay.setTimeInMillis(at);
            Calendar today = Calendar.getInstance();
            if (atDay.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR)
                    && atDay.get(Calendar.YEAR) == today.get(Calendar.YEAR)) {
                rows[pick].setBackground(ui.shape(ui.accentBg, 20));
                badges[pick].setVisibility(View.VISIBLE);
            }
        }
        if (curAt > 0) {
            l1.setText(L.en(this) ? "Current prayer" : "الصلاة الحالية");
            nextName.setText(L.t(this, Cfg.PRAYERS[curPrayer]));
            nextTime.setText(hm(curAt));
            countdown.setVisibility(View.GONE);
            for (int i = 0; i < 6; i++) { rows[i].setBackground(ui.shape(ui.card, 20)); badges[i].setVisibility(View.GONE); }
            rows[curPrayer].setBackground(ui.shape(ui.accentBg, 20));
            badges[curPrayer].setVisibility(View.VISIBLE);
        } else {
            l1.setText(L.t(this, "الصلاة القادمة"));
            l2.setText(L.t(this, "الوقت المتبقي"));
            countdown.setVisibility(View.VISIBLE);
        }
        updateCountdown();
    }

    String agoText(long mins) {
        String n = L.t(this, Cfg.PRAYERS[curPrayer]);
        if (L.en(this)) return mins < 1 ? "Adhan of " + n + " just now" : "Adhan of " + n + " " + mins + (mins == 1 ? " minute ago" : " minutes ago");
        if (mins < 1) return "أُذِّن " + n + " الآن";
        String d = mins == 1 ? "دقيقة" : mins == 2 ? "دقيقتين" : mins <= 10 ? mins + " دقائق" : mins + " دقيقة";
        return "أُذِّن " + n + " منذ " + d;
    }

    void updateCountdown() {
        if (curAt > 0) {
            long el = now() - curAt;
            if (el >= 30 * 60000L || el < 0) { updateNext(); return; }
            l2.setText(agoText(el / 60000));
            return;
        }
        long left = nextAt - now();
        if (left < 0) { updateNext(); return; }
        long s = left / 1000;
        countdown.setText(String.format(Locale.US, "%02d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60));
    }
}
