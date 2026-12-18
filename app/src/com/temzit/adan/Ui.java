package com.temzit.adan;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

final class Ui {
    final Context c;
    final boolean dark;
    android.widget.ScrollView scroll;
    final int bg, card, text, sub, accent, accentTx, onAccent, accentBg;

    Ui(Context c) {
        this.c = c;
        dark = Cfg.dark(c);
        bg = dark ? 0xFF111214 : 0xFFF7F7F5;
        card = dark ? 0xFF1C1D20 : 0xFFFFFFFF;
        text = dark ? 0xFFF2F2F4 : 0xFF202124;
        sub = dark ? 0xFFA1A1A6 : 0xFF77777A;
        int ai = Cfg.accentIndex(c);
        accent = dark ? Cfg.ACCENTS_DARK[ai] : Cfg.ACCENTS[ai];
        accentTx = dark ? Cfg.ACCENTS_DARK[ai] : Cfg.ACCENT_TEXT[ai];
        onAccent = ai == 1 || dark ? 0xFF16181B : 0xFFFFFFFF;
        accentBg = mix(accent, card, dark ? 0.22f : 0.12f);
    }

    static int mix(int a, int b, float t) {
        return Color.rgb(Math.round(Color.red(a) * t + Color.red(b) * (1 - t)),
                Math.round(Color.green(a) * t + Color.green(b) * (1 - t)),
                Math.round(Color.blue(a) * t + Color.blue(b) * (1 - t)));
    }

    int dp(float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    void rtl(Activity a) {
        a.setRequestedOrientation(c.getResources().getConfiguration().smallestScreenWidthDp >= 600 ? android.content.pm.ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR : android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        a.getWindow().getDecorView().setLayoutDirection(L.en(c) ? View.LAYOUT_DIRECTION_LTR : View.LAYOUT_DIRECTION_RTL);
        a.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(bg));
        a.getWindow().setStatusBarColor(bg);
        a.getWindow().setNavigationBarColor(bg);
        int f = dark ? 0 : (View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | (android.os.Build.VERSION.SDK_INT >= 26 ? View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0));
        a.getWindow().getDecorView().setSystemUiVisibility(f);
    }

    TextView tv(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(semibold());
        t.setFontFeatureSettings("tnum");
        t.setTextDirection(L.en(c) ? View.TEXT_DIRECTION_LTR : View.TEXT_DIRECTION_RTL);
        return t;
    }

    static Typeface semibold() {
        return android.os.Build.VERSION.SDK_INT >= 28 ? Typeface.create(Typeface.DEFAULT, 600, false) : Typeface.DEFAULT_BOLD;
    }

    static Typeface medium() {
        return android.os.Build.VERSION.SDK_INT >= 28 ? Typeface.create(Typeface.DEFAULT, 500, false) : Typeface.create("sans-serif-medium", Typeface.NORMAL);
    }

    /** Page = scrollable content above the bottom navigation bar. tab: 0 times, 1 calendar, 2 qibla, 3 settings. */
    boolean tablet() { return c.getResources().getConfiguration().screenWidthDp >= 600; }
    boolean wide() { return c.getResources().getConfiguration().screenWidthDp >= 840; }
    View page(Activity a, View content, int tab) {
        LinearLayout outer = vbox();
        outer.setBackgroundColor(bg);
        android.widget.ScrollView sv = new android.widget.ScrollView(c);
        sv.setFillViewport(true);
        scroll = sv;
        sv.addView(content);
        android.widget.FrameLayout frame = new android.widget.FrameLayout(c);
        android.widget.FrameLayout.LayoutParams fp = new android.widget.FrameLayout.LayoutParams(tablet() ? dp(wide() ? 1100 : 600) : -1, -1, Gravity.CENTER_HORIZONTAL);
        if (tablet()) fp.width = Math.min(fp.width, c.getResources().getDisplayMetrics().widthPixels);
        frame.addView(sv, fp);
        outer.addView(frame, lp(-1, 0, 1, 0, 0, 0, 0));
        View line = new View(c);
        line.setBackgroundColor(tint(sub, 0.25f));
        outer.addView(line, lp(-1, 1, 0, 0, 0, 0, 0));
        LinearLayout nav = new LinearLayout(c);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setBackgroundColor(card);
        String[] names = {L.t(c, "المواقيت"), L.t(c, "التقويم"), L.t(c, "القبلة"), L.t(c, "الإعدادات")};
        int[] icons = {R.drawable.ic_clock, R.drawable.ic_calendar, R.drawable.ic_compass, R.drawable.ic_sliders};
        int[] iconsF = {R.drawable.ic_clock_f, R.drawable.ic_calendar_f, R.drawable.ic_compass_f, R.drawable.ic_sliders_f};
        Class<?>[] cls = {MainActivity.class, CalendarActivity.class, QiblaActivity.class, SettingsActivity.class};
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            int col = i == tab ? accentTx : sub;
            LinearLayout item = vbox();
            item.setGravity(Gravity.CENTER);
            item.setPadding(0, dp(8), 0, dp(8));
            android.widget.ImageView im = new android.widget.ImageView(c);
            im.setImageResource(i == tab ? iconsF[i] : icons[i]);
            im.setColorFilter(col);
            item.addView(im, new LinearLayout.LayoutParams(dp(24), dp(24)));
            TextView t = tv(names[i], 12, col, false);
            t.setTypeface(i == tab ? semibold() : medium());
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, dp(2), 0, 0);
            item.addView(t);
            item.setOnClickListener(v -> {
                if (idx == tab) return;
                Intent in = new Intent(c, cls[idx]).addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION);
                if (idx == 0) in.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                a.startActivity(in);
                if (tab != 0 && idx != 0) a.finish();
                a.overridePendingTransition(0, 0);
            });
            nav.addView(item, lp(0, -2, 1, 0, 0, 0, 0));
            item.setMinimumHeight(dp(64));
        }
        outer.addView(nav);
        return outer;
    }

    GradientDrawable shape(int color, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    LinearLayout vbox() {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    LinearLayout hbox() {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    LinearLayout cardBox() {
        LinearLayout l = vbox();
        l.setBackground(shape(card, 20));
        l.setPadding(dp(16), dp(16), dp(16), dp(16));
        return l;
    }

    TextView button(String s, boolean filled) {
        TextView t = tv(s, 15, filled ? onAccent : accentTx, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(16), dp(12), dp(16), dp(12));
        t.setMinHeight(dp(44));
        GradientDrawable g = shape(filled ? accent : 0x00000000, 16);
        if (!filled) g.setStroke(dp(1.5f), accent);
                t.setBackground(g);
        return t;
    }

    LinearLayout.LayoutParams lp(int w, int h, float weight, int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h, weight);
        p.setMargins(dp(l), dp(t), dp(r), dp(b));
        return p;
    }

    View space(int hDp) {
        View v = new View(c);
        v.setLayoutParams(new ViewGroup.LayoutParams(1, dp(hDp)));
        return v;
    }

    int tint(int color, float a) { return Color.argb((int) (a * 255), Color.red(color), Color.green(color), Color.blue(color)); }
}
