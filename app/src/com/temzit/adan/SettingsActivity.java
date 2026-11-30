package com.temzit.adan;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ArrayAdapter;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;

public class SettingsActivity extends Activity {
    static final int REQ_FILE = 11;
    Ui ui;
    int scrollY = 0;
    static MediaPlayer preview;
    static int pendingPrayer = -1;
    static Runnable pendingDone;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        ui = new Ui(this);
        ui.rtl(this);
        build();
        if (getIntent().getBooleanExtra("pickCity", false)) pickCity();
    }

    boolean first = true;
    @Override protected void onResume() { super.onResume(); if (first) first = false; else build(); }

    @Override protected void onPause() { super.onPause(); stopPreview(); }

    static void stopPreview() {
        if (preview != null) { try { preview.release(); } catch (Exception e) { } preview = null; }
    }

    static void play(Activity a, int id) {
        stopPreview();
        try {
            preview = new MediaPlayer();
            preview.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build());
            if (id == 9) {
                String u = Cfg.customUri(a);
                if (u == null) return;
                preview.setDataSource(a, Uri.parse(u));
            } else if (AdhanService.rawFor(id) != 0) {
                android.content.res.AssetFileDescriptor fd = a.getResources().openRawResourceFd(AdhanService.rawFor(id));
                preview.setDataSource(fd.getFileDescriptor(), fd.getStartOffset(), fd.getLength());
                fd.close();
            } else { stopPreview(); return; }
            preview.prepare();
            float g = Cfg.gain(a);
            preview.setVolume(g, g);
            preview.start();
        } catch (Exception e) { stopPreview(); }
    }

    /** Sound chooser for one prayer. Selecting an item previews it; the button confirms. */
    static void pickSound(Activity a, int prayer, Runnable done) {
        final int[] sel = {0};
        int cur = Cfg.soundRaw(a, prayer);
        for (int i = 0; i < Cfg.SOUND_IDS.length; i++) if (Cfg.SOUND_IDS[i] == cur) sel[0] = i;
        AlertDialog.Builder b = new AlertDialog.Builder(a);
        b.setTitle("تنبيه " + Cfg.PRAYERS[prayer]);
        b.setSingleChoiceItems(Cfg.SOUND_NAMES, sel[0], (d, which) -> { sel[0] = which; play(a, Cfg.SOUND_IDS[which]); });
        b.setPositiveButton("اختيار", (d, w) -> {
            stopPreview();
            int id = Cfg.SOUND_IDS[sel[0]];
            if (id == 9) {
                pendingPrayer = prayer;
                pendingDone = done;
                Intent in = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("audio/*");
                in.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
                a.startActivityForResult(in, REQ_FILE);
                return;
            }
            Cfg.setSound(a, prayer, id);
            Alarms.scheduleNext(a);
            if (done != null) done.run();
        });
        b.setNegativeButton("إلغاء", null);
        b.setOnDismissListener(d -> stopPreview());
        b.show();
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        if (req == REQ_FILE && res == RESULT_OK && data != null && data.getData() != null) {
            Uri u = data.getData();
            try { getContentResolver().takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION); } catch (Exception e) { }
            Cfg.setCustomUri(this, u.toString());
            if (pendingPrayer >= 0) { Cfg.setSound(this, pendingPrayer, 9); Alarms.scheduleNext(this); }
            pendingPrayer = -1;
            build();
        }
    }

    TextView sectionTitle(String s) {
        TextView t = ui.tv(s, 15, ui.sub, true);
        t.setPadding(ui.dp(4), ui.dp(28), ui.dp(4), ui.dp(8));
        return t;
    }

    LinearLayout item(String title, String value, View.OnClickListener l) {
        LinearLayout r = ui.hbox();
        r.setPadding(ui.dp(4), ui.dp(12), ui.dp(4), ui.dp(12));
        TextView t = ui.tv(title, 16, ui.text, false);
        TextView v = ui.tv(value, 14, ui.sub, false);
        r.addView(t, ui.lp(0, -2, 1, 0, 0, 0, 0));
        r.addView(v);
        if (l != null) r.setOnClickListener(l);
        return r;
    }

    void build() {
        LinearLayout root = ui.vbox();
        root.setPadding(ui.dp(20), ui.dp(20), ui.dp(20), ui.dp(28));
        TextView title = ui.tv("الإعدادات", 22, ui.text, true);
        title.setPadding(0, ui.dp(8), 0, ui.dp(8));
        root.addView(title);

        root.addView(sectionTitle("المدينة"));
        LinearLayout c1 = ui.cardBox();
        c1.addView(item("المدينة", Cfg.cityName(this), v -> pickCity()));
        c1.addView(item("إحداثيات مخصصة", "خط العرض والطول والارتفاع", v -> customCoords()));
        root.addView(c1);

        root.addView(sectionTitle("التاريخ الهجري"));
        LinearLayout c2 = ui.cardBox();
        LinearLayout hr = ui.hbox();
        hr.setPadding(ui.dp(4), ui.dp(8), ui.dp(4), ui.dp(8));
        TextView ht = ui.tv("تعديل التاريخ الهجري (بالأيام)", 16, ui.text, false);
        TextView minus = step("−"), plus = step("+");
        TextView val = ui.tv((Cfg.hijriAdj(this) > 0 ? "+" : "") + Cfg.hijriAdj(this), 18, ui.text, true);
        val.setTextDirection(View.TEXT_DIRECTION_LTR);
        val.setGravity(Gravity.CENTER);
        minus.setOnClickListener(v -> { Cfg.setHijriAdj(this, Math.max(-3, Cfg.hijriAdj(this) - 1)); build(); });
        plus.setOnClickListener(v -> { Cfg.setHijriAdj(this, Math.min(3, Cfg.hijriAdj(this) + 1)); build(); });
        hr.addView(ht, ui.lp(0, -2, 1, 0, 0, 0, 0));
        hr.addView(plus, new LinearLayout.LayoutParams(ui.dp(44), ui.dp(44)));
        hr.addView(val, ui.lp(ui.dp(44), -2, 0, 0, 0, 0, 0));
        hr.addView(minus, new LinearLayout.LayoutParams(ui.dp(44), ui.dp(44)));
        c2.addView(hr);
        c2.addView(ui.tv("المغرب يعتمد رؤية الهلال، لذلك قد يختلف الشهر الهجري يوماً عن الحساب. عدّل اليوم بعد إعلان وزارة الأوقاف.", 12, ui.sub, false));
        root.addView(c2);

        root.addView(sectionTitle("التنبيه والأذان لكل صلاة"));
        LinearLayout c3 = ui.cardBox();
        for (int i = 0; i < 6; i++) {
            final int idx = i;
            int s = Cfg.soundRaw(this, i);
            c3.addView(item(Cfg.PRAYERS[i], s == 0 ? "بدون" : Cfg.soundName(this, s) + (Cfg.muted(this, i) ? " (مكتوم)" : ""), v -> pickSound(this, idx, this::build)));
        }
        root.addView(c3);
        root.addView(sectionTitle("مستوى صوت الأذان"));
        LinearLayout cv = ui.cardBox();
        TextView vl = ui.tv(Cfg.volume(this) + "%", 16, ui.text, true);
        vl.setTextDirection(View.TEXT_DIRECTION_LTR);
        android.widget.SeekBar sb = new android.widget.SeekBar(this);
        sb.setMax(90);
        sb.setProgress(Cfg.volume(this) - 10);
        sb.setProgressTintList(android.content.res.ColorStateList.valueOf(ui.accent));
        sb.setThumbTintList(android.content.res.ColorStateList.valueOf(ui.accent));
        sb.setMinimumHeight(ui.dp(48));
        sb.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(android.widget.SeekBar s, int p, boolean user) { vl.setText((p + 10) + "%"); }
            public void onStartTrackingTouch(android.widget.SeekBar s) { }
            public void onStopTrackingTouch(android.widget.SeekBar s) {
                Cfg.setVolume(SettingsActivity.this, s.getProgress() + 10);
                play(SettingsActivity.this, 1);
            }
        });
        LinearLayout vr = ui.hbox();
        vr.addView(sb, ui.lp(0, -2, 1, 0, 0, 12, 0));
        vr.addView(vl, ui.lp(ui.dp(52), -2, 0, 0, 0, 0, 0));
        cv.addView(vr);
        cv.addView(ui.tv("يعمل على مستوى صوت المنبّه في الهاتف: يخفّض الأذان ولا يرفعه فوق ما يسمح به الهاتف. عند ترك الشريط يُسمَع الصوت للمعاينة.", 12, ui.sub, false));
        root.addView(cv);

        TextView hint = ui.tv("الأذان يُشغَّل بصوت المنبّه. لاستعمال ملف خاص (مثل أذان مغربي تملكه) اختر «ملف من الجهاز».", 12, ui.sub, false);
        hint.setPadding(ui.dp(4), ui.dp(6), ui.dp(4), 0);
        root.addView(hint);

        root.addView(sectionTitle("لون التطبيق"));
        root.addView(dots(true));
        root.addView(sectionTitle("لون الأيقونة"));
        root.addView(dots(false));
        TextView ih = ui.tv("بعد تغيير لون الأيقونة قد تتأخر الشاشة الرئيسية للهاتف قليلاً في تحديثها، وقد يُغلق التطبيق مرة واحدة.", 12, ui.sub, false);
        ih.setPadding(ui.dp(4), ui.dp(6), ui.dp(4), 0);
        root.addView(ih);

        root.addView(sectionTitle("المظهر"));
        LinearLayout c4 = ui.cardBox();
        String[] tn = {"تلقائي (حسب النظام)", "فاتح", "داكن"};
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            boolean on = Cfg.theme(this) == i;
            LinearLayout r = ui.hbox();
            r.setMinimumHeight(ui.dp(48));
            r.setPadding(ui.dp(4), ui.dp(8), ui.dp(4), ui.dp(8));
            TextView nm = ui.tv(tn[i], 16, on ? ui.accentTx : ui.text, on);
            TextView ck = ui.tv(on ? "✓" : "", 18, ui.accentTx, true);
            r.addView(nm, ui.lp(0, -2, 1, 0, 0, 0, 0));
            r.addView(ck);
            r.setOnClickListener(v -> { Cfg.setTheme(this, idx); ui = new Ui(this); ui.rtl(this); build(); });
            c4.addView(r);
        }
        root.addView(c4);

        root.addView(sectionTitle("عمل الأذان في الخلفية"));
        LinearLayout c5 = ui.cardBox();
        boolean batOk = ((android.os.PowerManager) getSystemService(POWER_SERVICE)).isIgnoringBatteryOptimizations(getPackageName());
        boolean notOk = ((android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE)).areNotificationsEnabled();
        c5.addView(item("العمل في الخلفية", batOk ? "يعمل في الخلفية بكفاءة" : "يحتاج", v -> {
            try { startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)); }
            catch (Exception e) { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
        }));
        c5.addView(item("الإشعارات", notOk ? "مفعّلة وتعمل" : "يحتاج", v -> {
            try { startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName())); }
            catch (Exception e) { startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))); }
        }));
        c5.addView(item("معلومات التطبيق", "التشغيل التلقائي والصلاحيات", v ->
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())))));
        root.addView(c5);
        TextView xi = ui.tv("في هواتف شاومي: فعّل «التشغيل التلقائي» وغيّر توفير البطارية إلى «بلا قيود» حتى لا يوقف النظام التنبيه.", 12, ui.sub, false);
        xi.setPadding(ui.dp(4), ui.dp(6), ui.dp(4), 0);
        root.addView(xi);

        root.addView(sectionTitle("حول"));
        LinearLayout c6 = ui.cardBox();
        c6.addView(item("الشكر والتراخيص", "الأصوات وبيانات المدن", v -> startActivity(new Intent(this, CreditsActivity.class))));
        root.addView(c6);
        setContentView(ui.page(this, root, 3));
        final android.widget.ScrollView sc = ui.scroll;
        final int keep = scrollY;
        sc.setOnScrollChangeListener((v, x, y, ox, oy) -> scrollY = y);
        if (keep > 0) sc.post(() -> sc.scrollTo(0, keep));
    }

    TextView step(String sym) {
        TextView t = ui.tv(sym, 22, ui.accentTx, true);
        t.setGravity(Gravity.CENTER);
        t.setIncludeFontPadding(false);
        t.setPadding(0, 0, 0, 0);
        t.setTextDirection(View.TEXT_DIRECTION_LTR);
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        g.setColor(ui.accentBg);
        t.setBackground(g);
        return t;
    }

    View dots(boolean accentRow) {
        LinearLayout c = ui.cardBox();
        LinearLayout cr = ui.hbox();
        int cur = accentRow ? Cfg.accentIndex(this) : Cfg.iconIndex(this);
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            LinearLayout col = ui.vbox();
            col.setGravity(Gravity.CENTER);
            View dot = new View(this);
            android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
            g.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            g.setColor(Cfg.ACCENTS[i]);
            g.setStroke(ui.dp(cur == i ? 3 : 1), cur == i ? ui.text : ui.tint(ui.sub, 0.5f));
            dot.setBackground(g);
            col.addView(dot, new LinearLayout.LayoutParams(ui.dp(44), ui.dp(44)));
            TextView nm = ui.tv(Cfg.ACCENT_NAMES[i], 12, cur == i ? ui.text : ui.sub, cur == i);
            nm.setGravity(Gravity.CENTER);
            nm.setPadding(0, ui.dp(4), 0, 0);
            col.addView(nm);
            col.setOnClickListener(v -> {
                if (accentRow) Cfg.setAccent(this, idx); else Cfg.setIcon(this, idx);
                ui = new Ui(this); ui.rtl(this); build();
            });
            cr.addView(col, ui.lp(0, -2, 1, 0, 0, 0, 0));
        }
        c.addView(cr);
        return c;
    }

    void pickCity() {
        final List<Integer> idx = new ArrayList<>();
        final List<String> labels = new ArrayList<>();
        LinearLayout box = ui.vbox();
        EditText q = new EditText(this);
        q.setHint("بحث");
        q.setSingleLine();
        q.setTextDirection(View.TEXT_DIRECTION_RTL);
        ListView lv = new ListView(this);
        ArrayAdapter<String> ad = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, labels);
        lv.setAdapter(ad);
        box.addView(q);
        box.addView(lv, ui.lp(-1, ui.dp(360), 0, 0, 0, 0, 0));
        box.setPadding(ui.dp(16), ui.dp(8), ui.dp(16), 0);
        final Runnable fill = () -> {
            String f = q.getText().toString().trim().toLowerCase();
            idx.clear(); labels.clear();
            for (int i = 0; i < Cities.AR.length; i++)
                if (f.isEmpty() || Cities.AR[i].contains(f) || Cities.FR[i].toLowerCase().contains(f)) { idx.add(i); labels.add(Cities.AR[i]); }
            ad.notifyDataSetChanged();
        };
        fill.run();
        q.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { fill.run(); }
            public void afterTextChanged(Editable s) { }
        });
        AlertDialog d = new AlertDialog.Builder(this).setTitle("اختر المدينة").setView(box).setNegativeButton("إلغاء", null).create();
        lv.setOnItemClickListener((p, v, pos, id) -> {
            Cfg.setCity(this, idx.get(pos));
            Alarms.scheduleNext(this);
            d.dismiss();
            build();
        });
        d.show();
    }

    void customCoords() {
        double[] p = Cfg.pos(this);
        LinearLayout box = ui.vbox();
        box.setPadding(ui.dp(20), ui.dp(8), ui.dp(20), 0);
        EditText la = field("خط العرض (مثال 31.6342)", String.valueOf(p[0]));
        EditText lo = field("خط الطول (مثال -7.9999)", String.valueOf(p[1]));
        EditText el = field("الارتفاع بالأمتار", String.valueOf(Math.round(p[2])));
        box.addView(la); box.addView(lo); box.addView(el);
        new AlertDialog.Builder(this).setTitle("إحداثيات مخصصة").setView(box)
                .setPositiveButton("حفظ", (d, w) -> {
                    try {
                        double a = Double.parseDouble(la.getText().toString().trim());
                        double b = Double.parseDouble(lo.getText().toString().trim());
                        double e = Double.parseDouble(el.getText().toString().trim());
                        if (Math.abs(a) > 66 || Math.abs(b) > 180 || e < -100 || e > 6000) throw new NumberFormatException();
                        Cfg.setCustom(this, a, b, e);
                        Alarms.scheduleNext(this);
                        build();
                    } catch (Exception ex) { Toast.makeText(this, "قيم غير صالحة", Toast.LENGTH_SHORT).show(); }
                }).setNegativeButton("إلغاء", null).show();
    }

    EditText field(String hint, String v) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setText(v);
        e.setSingleLine();
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        e.setTextDirection(View.TEXT_DIRECTION_LTR);
        return e;
    }
}
