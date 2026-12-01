package com.temzit.adan;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.Calendar;

public class CalendarActivity extends Activity {
    @Override protected void attachBaseContext(android.content.Context base) { super.attachBaseContext(L.wrap(base)); }
    // Week starts on Monday.
    static final String[] WD = {"إثن", "ثلا", "أرب", "خمس", "جمع", "سبت", "أحد"};
    Ui ui;
    int sy, sm, sd; // selected day
    TextView monthTitle, monthSub, selG, selH;
    LinearLayout grid, timesBox;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Calendar c = Calendar.getInstance();
        sy = c.get(Calendar.YEAR);
        sm = c.get(Calendar.MONTH);
        sd = c.get(Calendar.DAY_OF_MONTH);
        if(b!=null){sy=b.getInt("sy",sy);sm=b.getInt("sm",sm);sd=b.getInt("sd",sd);}
    }

    @Override protected void onSaveInstanceState(Bundle out) { super.onSaveInstanceState(out);out.putInt("sy",sy);out.putInt("sm",sm);out.putInt("sd",sd); }

    @Override protected void onResume() { super.onResume(); build(); refresh(); }

    TextView navBtn(String s) {
        TextView t = ui.tv(s, 22, ui.accentTx, true);
        t.setGravity(Gravity.CENTER);
        t.setMinWidth(ui.dp(48));
        t.setMinHeight(ui.dp(48));
        return t;
    }

    void build() {
        ui = new Ui(this);
        ui.rtl(this);
        LinearLayout root = ui.vbox();
        root.setPadding(ui.dp(20), ui.dp(12), ui.dp(20), ui.dp(12));

        LinearLayout top = ui.hbox();
        TextView title = ui.tv(L.t(CalendarActivity.this, "التقويم"), 22, ui.text, true);
        title.setMinHeight(ui.dp(44));
        title.setGravity(Gravity.CENTER_VERTICAL);
        TextView today = ui.tv(L.t(CalendarActivity.this, "اليوم"), 15, ui.accentTx, true);
        today.setGravity(Gravity.CENTER);
        today.setMinHeight(ui.dp(44));
        today.setMinWidth(ui.dp(56));
        today.setOnClickListener(v -> {
            Calendar c = Calendar.getInstance();
            sy = c.get(Calendar.YEAR); sm = c.get(Calendar.MONTH); sd = c.get(Calendar.DAY_OF_MONTH);
            refresh();
        });
        top.addView(title, ui.lp(0, -2, 1, 0, 0, 0, 0));
        top.addView(today);
        root.addView(top);
        root.addView(ui.space(16));

        LinearLayout body = ui.tablet() ? ui.hbox() : ui.vbox();
        body.setGravity(Gravity.TOP);
        LinearLayout dates = ui.vbox(), prayers = ui.vbox();
        if (ui.tablet()) {
            body.addView(dates,ui.lp(0,-2,1,0,0,12,0)); body.addView(prayers,ui.lp(0,-2,1,12,0,0,0));
        } else { body.addView(dates); body.addView(prayers); }
        root.addView(body);
        LinearLayout card = ui.vbox();
        card.setBackground(ui.shape(ui.card, 20));
        card.setPadding(ui.dp(8), ui.dp(8), ui.dp(8), ui.dp(8));
        LinearLayout head = ui.hbox();
        // Arabic reading order: the right side goes back, the left side goes forward.
        TextView prev = navBtn(L.en(this) ? "\u2190" : "\u2192");
        TextView next = navBtn(L.en(this) ? "\u2192" : "\u2190");
        prev.setOnClickListener(v -> shift(-7));
        next.setOnClickListener(v -> shift(7));
        LinearLayout mid = ui.vbox();
        mid.setGravity(Gravity.CENTER);
        monthTitle = ui.tv("", 17, ui.text, true);
        monthTitle.setGravity(Gravity.CENTER);
        monthSub = ui.tv("", 13, ui.sub, false);
        monthSub.setGravity(Gravity.CENTER);
        mid.addView(monthTitle);
        mid.addView(monthSub);
        head.addView(prev);
        head.addView(mid, ui.lp(0, -2, 1, 0, 0, 0, 0));
        head.addView(next);
        card.addView(head);
        grid = ui.hbox();
        card.addView(grid);
        dates.addView(card);
        root.addView(ui.space(16));

        selG = ui.tv("", 17, ui.text, true);
        selH = ui.tv("", 13, ui.sub, false);
        prayers.addView(selG);
        prayers.addView(selH);
        root.addView(ui.space(8));
        timesBox = ui.vbox();
        prayers.addView(timesBox);
        setContentView(ui.page(this, root, 1));
    }

    void shift(int days) {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(sy, sm, sd, 12, 0, 0);
        c.add(Calendar.DAY_OF_MONTH, days);
        sy = c.get(Calendar.YEAR); sm = c.get(Calendar.MONTH); sd = c.get(Calendar.DAY_OF_MONTH);
        refresh();
    }

    String hijriText(int y, int m, int d) {
        int[] hj = Hijri.fromGregorian(y, m, d, Cfg.hijriAdj(this));
        return hj[2] + " " + L.t(this, Hijri.MONTHS[hj[1] - 1]) + " " + hj[0] + L.t(CalendarActivity.this, " هـ");
    }

    void refresh() {
        Calendar sel = Calendar.getInstance();
        sel.clear();
        sel.set(sy, sm, sd, 12, 0, 0);
        monthTitle.setText(L.t(this, Cfg.MONTHS[sm]) + " " + sy);
        int[] h = Hijri.fromGregorian(sy, sm + 1, sd, Cfg.hijriAdj(this));
        monthSub.setText(L.t(this, Hijri.MONTHS[h[1] - 1]) + " " + h[0] + L.t(CalendarActivity.this, " هـ"));

        Calendar start = (Calendar) sel.clone();
        start.add(Calendar.DAY_OF_MONTH, -((sel.get(Calendar.DAY_OF_WEEK) + 5) % 7)); // Monday
        Calendar now = Calendar.getInstance();
        grid.removeAllViews();
        for (int i = 0; i < 7; i++) {
            Calendar d = (Calendar) start.clone();
            d.add(Calendar.DAY_OF_MONTH, i);
            final int yy = d.get(Calendar.YEAR), mm = d.get(Calendar.MONTH), dd = d.get(Calendar.DAY_OF_MONTH);
            boolean isSel = yy == sy && mm == sm && dd == sd;
            boolean isToday = yy == now.get(Calendar.YEAR) && mm == now.get(Calendar.MONTH) && dd == now.get(Calendar.DAY_OF_MONTH);
            int[] hj = Hijri.fromGregorian(yy, mm + 1, dd, Cfg.hijriAdj(this));
            LinearLayout c = ui.vbox();
            c.setGravity(Gravity.CENTER);
            TextView w = ui.tv(L.t(this, WD[i]), 12, isSel ? ui.onAccent : ui.sub, false);
            w.setGravity(Gravity.CENTER);
            TextView g = ui.tv(String.valueOf(dd), 17, isSel ? ui.onAccent : (isToday ? ui.accentTx : ui.text), isSel || isToday);
            g.setGravity(Gravity.CENTER);
            TextView hh = ui.tv(String.valueOf(hj[2]), 11, isSel ? ui.onAccent : ui.sub, false);
            hh.setGravity(Gravity.CENTER);
            c.addView(w); c.addView(g); c.addView(hh);
            if (isSel) c.setBackground(ui.shape(ui.accent, 14));
            else if (isToday) c.setBackground(ui.shape(ui.accentBg, 14));
            c.setOnClickListener(v -> { sy = yy; sm = mm; sd = dd; refresh(); });
            c.setPadding(0, ui.dp(8), 0, ui.dp(10));
            c.setMinimumHeight(ui.dp(72));
            grid.addView(c, ui.lp(0, -2, 1, 2, 4, 2, 6));
        }

        selG.setText(L.t(this, Cfg.DAYS[sel.get(Calendar.DAY_OF_WEEK) - 1]) + " " + sd + " " + L.t(this, Cfg.MONTHS[sm]) + " " + sy);
        selH.setText(hijriText(sy, sm + 1, sd) + "  ·  " + Cfg.cityName(this));
        long[] t = Alarms.day(this, sel);
        timesBox.removeAllViews();
        for (int i = 0; i < 6; i++) {
            LinearLayout r = ui.hbox();
            r.setBackground(ui.shape(ui.card, 20));
            r.setPadding(ui.dp(20), ui.dp(18), ui.dp(20), ui.dp(18));
            r.setMinimumHeight(ui.dp(64));
            TextView n = ui.tv(L.t(this, Cfg.PRAYERS[i]), 18, ui.text, false);
            n.setTypeface(Ui.medium());
            Calendar x = Calendar.getInstance();
            x.setTimeInMillis(t[i]);
            TextView tm = ui.tv(Cfg.two(x.get(Calendar.HOUR_OF_DAY)) + ":" + Cfg.two(x.get(Calendar.MINUTE)), 18, ui.text, false);
            tm.setTypeface(Ui.medium());
            tm.setTextDirection(View.TEXT_DIRECTION_LTR);
            r.addView(n, ui.lp(0, -2, 1, 0, 0, 0, 0));
            r.addView(tm);
            timesBox.addView(r, ui.lp(-1, -2, 0, 0, i == 0 ? 0 : 8, 0, 0));
        }
    }
}
