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
    @Override protected void attachBaseContext(android.content.Context base) { super.attachBaseContext(L.wrap(base)); }
    static final int REQ_FILE = 11;
    static final int REQ_BG = 12;
    Ui ui;
    int scrollY = 0;
    static MediaPlayer preview;
    static int pendingPrayer = -1;
    /** Value labels of the rows that can change in place, so a change never has to rebuild the screen. */
    final java.util.HashMap<String, TextView> rowValue = new java.util.HashMap<>();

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
        b.setTitle(L.t(a, "تنبيه ") + L.t(a, Cfg.PRAYERS[prayer]));
        b.setSingleChoiceItems(L.array(a, Cfg.SOUND_NAMES), sel[0], (d, which) -> { sel[0] = which; play(a, Cfg.SOUND_IDS[which]); });
        b.setPositiveButton(L.t(a, "اختيار"), (d, w) -> {
            stopPreview();
            int id = Cfg.SOUND_IDS[sel[0]];
            if (id == 9) {
                pendingPrayer = prayer;
                Intent in = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("audio/*");
                in.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
                a.startActivityForResult(in, REQ_FILE);
                return;
            }
            Cfg.setSound(a, prayer, id);
            Alarms.scheduleNext(a);
            if (done != null) done.run();
        });
        b.setNegativeButton(L.t(a, "إلغاء"), null);
        b.setOnDismissListener(d -> stopPreview());
        b.show();
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        if (req == REQ_BG && res == RESULT_OK && data != null && data.getData() != null) {
            Uri u = data.getData();
            try { getContentResolver().takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION); } catch (Exception e) { }
            Cfg.setCardBgUri(this, u.toString());
            Cfg.setCardBg(this, 2);
            setRow(L.t(this, "صورة الخلفية"), cardBgName());
            return;
        }
        if (req == REQ_FILE && res == RESULT_OK) {
            int p = applyPickedSound(this, data);
            if (p >= 0) setRow(L.t(this, Cfg.PRAYERS[p]), soundLabel(p));
        }
    }

    /** Keeps the adhan file the picker returned and gives the prayer it was chosen for. Shared with the main screen. */
    static int applyPickedSound(Activity a, Intent data) {
        int prayer = pendingPrayer;
        if (data == null || data.getData() == null || prayer < 0) { pendingPrayer = -1; return -1; }
        Uri u = data.getData();
        try { a.getContentResolver().takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION); } catch (Exception e) { }
        Cfg.setCustomUri(a, u.toString());
        Cfg.setSound(a, prayer, 9);
        Alarms.scheduleNext(a);
        pendingPrayer = -1;
        return prayer;
    }

    /** Card background chooser: none, the bundled default, or an image from the device. */
    void pickCardBg() {
        String[] names = {L.t(this, "بدون صورة"), L.t(this, "الافتراضية (مسجد الحسن الثاني)"), L.t(this, "من الجهاز")};
        final int[] sel = {Cfg.cardBg(this)};
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        b.setTitle(L.t(this, "صورة الخلفية"));
        b.setSingleChoiceItems(names, sel[0], (d, which) -> sel[0] = which);
        b.setPositiveButton(L.t(this, "اختيار"), (d, w) -> {
            if (sel[0] == 2) {
                Intent in = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*");
                in.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
                startActivityForResult(in, REQ_BG);
                return;
            }
            Cfg.setCardBg(this, sel[0]);
            setRow(L.t(this, "صورة الخلفية"), cardBgName());
        });
        b.setNegativeButton(L.t(this, "إلغاء"), null);
        b.show();
    }

    String cardBgName() {
        int m = Cfg.cardBg(this);
        return L.t(this, m == 1 ? "الافتراضية (مسجد الحسن الثاني)" : m == 2 ? "من الجهاز" : "بدون صورة");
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
        v.setMaxWidth(ui.dp(ui.tablet() ? 240 : 154));
        v.setGravity(Gravity.END);
        rowValue.put(title, v);
        r.addView(v);
        if (l != null) r.setOnClickListener(l);
        return r;
    }

    /** Update one row's value in place: no rebuild, no scroll change. */
    void setRow(String title, String value) {
        TextView v = rowValue.get(title);
        if (v != null && !value.contentEquals(v.getText())) v.setText(value);
    }

    String soundLabel(int i) {
        int s = Cfg.soundRaw(this, i);
        return s == 0 ? L.t(this, "بدون") : Cfg.soundName(this, s) + (Cfg.muted(this, i) ? L.t(this, " (مكتوم)") : "");
    }

    String flipLabel() { return L.t(this, Cfg.flipFade(this) ? "مفعّل" : "متوقف"); }

    String jumuahLabel() { return L.t(this, Cfg.jumuahSilent(this) ? "إشعار بدون صوت" : "الصوت كالمعتاد"); }

    /** Re-colour or re-language the screen: one swap, same scroll position, no empty frame in between. */
    void rebuild() {
        scrollY = ui.scroll == null ? 0 : ui.scroll.getScrollY();
        ui = new Ui(this);
        ui.rtl(this);
        build();
    }

    void build() {
        rowValue.clear();
        LinearLayout root = ui.vbox();
        root.setPadding(ui.dp(20), ui.dp(20), ui.dp(20), ui.dp(28));
        TextView title = ui.tv(L.t(SettingsActivity.this, "الإعدادات"), 22, ui.text, true);
        title.setPadding(0, ui.dp(8), 0, ui.dp(8));
        root.addView(title);

        root.addView(sectionTitle(L.en(this) ? "Language" : "اللغة"));
        LinearLayout lang = ui.cardBox();
        lang.addView(item("العربية", !L.en(this) ? "✓" : "", v -> chooseLanguage("ar")));
        lang.addView(item("English", L.en(this) ? "✓" : "", v -> chooseLanguage("en")));
        root.addView(lang);
        root.addView(sectionTitle(L.t(SettingsActivity.this, "المدينة")));
        LinearLayout c1 = ui.cardBox();
        c1.addView(item(L.t(SettingsActivity.this, "المدينة"), Cfg.cityName(this), v -> pickCity()));
        c1.addView(item(L.t(SettingsActivity.this, "إحداثيات مخصصة"), L.t(SettingsActivity.this, "خط العرض والطول والارتفاع"), v -> customCoords()));
        root.addView(c1);

        root.addView(sectionTitle(L.t(SettingsActivity.this, "التاريخ الهجري")));
        LinearLayout c2 = ui.cardBox();
        LinearLayout hr = ui.hbox();
        hr.setPadding(ui.dp(4), ui.dp(8), ui.dp(4), ui.dp(8));
        TextView ht = ui.tv(L.t(SettingsActivity.this, "تعديل التاريخ الهجري (بالأيام)"), 16, ui.text, false);
        TextView minus = step("−"), plus = step("+");
        TextView val = ui.tv((Cfg.hijriAdj(this) > 0 ? "+" : "") + Cfg.hijriAdj(this), 18, ui.text, true);
        val.setTextDirection(View.TEXT_DIRECTION_LTR);
        val.setGravity(Gravity.CENTER);
        minus.setOnClickListener(v -> { Cfg.setHijriAdj(this, Math.max(-3, Cfg.hijriAdj(this) - 1)); val.setText((Cfg.hijriAdj(this) > 0 ? "+" : "") + Cfg.hijriAdj(this)); });
        plus.setOnClickListener(v -> { Cfg.setHijriAdj(this, Math.min(3, Cfg.hijriAdj(this) + 1)); val.setText((Cfg.hijriAdj(this) > 0 ? "+" : "") + Cfg.hijriAdj(this)); });
        hr.addView(ht, ui.lp(0, -2, 1, 0, 0, 0, 0));
        hr.addView(plus, new LinearLayout.LayoutParams(ui.dp(44), ui.dp(44)));
        hr.addView(val, ui.lp(ui.dp(44), -2, 0, 0, 0, 0, 0));
        hr.addView(minus, new LinearLayout.LayoutParams(ui.dp(44), ui.dp(44)));
        c2.addView(hr);
        c2.addView(ui.tv(L.t(SettingsActivity.this, "المغرب يعتمد رؤية الهلال، لذلك قد يختلف الشهر الهجري يوماً عن الحساب. عدّل اليوم بعد إعلان وزارة الأوقاف."), 12, ui.sub, false));
        root.addView(c2);

        root.addView(sectionTitle(L.t(SettingsActivity.this, "التنبيه والأذان لكل صلاة")));
        LinearLayout c3 = ui.cardBox();
        for (int i = 0; i < 6; i++) {
            final int idx = i;
            c3.addView(item(L.t(this, Cfg.PRAYERS[i]), soundLabel(i), v -> pickSound(this, idx, () -> setRow(L.t(this, Cfg.PRAYERS[idx]), soundLabel(idx)))));
        }
        // Friday: the adhan is given at the mosque, so a notification without sound is the default
        c3.addView(item(L.t(this, "الجمعة"), jumuahLabel(), v -> {
            Cfg.setJumuahSilent(this, !Cfg.jumuahSilent(this));
            Alarms.scheduleNext(this);
            setRow(L.t(this, "الجمعة"), jumuahLabel());
        }));
        root.addView(c3);
        TextView jh = ui.tv(L.t(SettingsActivity.this, "يوم الجمعة يُؤذَّن الظهر في المسجد، فالتطبيق يُظهر إشعاراً بلا صوت. اضغط الصف لتشغيل الأذان بدلاً منه."), 12, ui.sub, false);
        jh.setPadding(ui.dp(4), ui.dp(6), ui.dp(4), 0);
        root.addView(jh);
        root.addView(sectionTitle(L.t(SettingsActivity.this, "مستوى صوت الأذان")));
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
        cv.addView(item(L.t(this, "خفض الصوت عند قلب الهاتف"), flipLabel(), v -> {
            Cfg.setFlipFade(this, !Cfg.flipFade(this));
            setRow(L.t(this, "خفض الصوت عند قلب الهاتف"), flipLabel());
        }));
        cv.addView(ui.tv(L.t(SettingsActivity.this, "عند قلب الهاتف على وجهه يخفّ صوت الأذان تدريجياً خلال ثانيتين حتى يسكت. لا يعود الصوت إذا أعدت الهاتف إلى وضعه."), 12, ui.sub, false));
        cv.addView(ui.tv(L.t(SettingsActivity.this, "يعمل على مستوى صوت المنبّه في الهاتف: يخفّض الأذان ولا يرفعه فوق ما يسمح به الهاتف. عند ترك الشريط يُسمَع الصوت للمعاينة."), 12, ui.sub, false));
        root.addView(cv);

        TextView hint = ui.tv(L.t(SettingsActivity.this, "الأذان يُشغَّل بصوت المنبّه. لاستعمال ملف خاص (مثل أذان مغربي تملكه) اختر «ملف من الجهاز»."), 12, ui.sub, false);
        hint.setPadding(ui.dp(4), ui.dp(6), ui.dp(4), 0);
        root.addView(hint);

        root.addView(sectionTitle(L.t(SettingsActivity.this, "لون التطبيق")));
        root.addView(dots(true));
        root.addView(sectionTitle(L.t(SettingsActivity.this, "لون الأيقونة")));
        root.addView(dots(false));
        TextView ih = ui.tv(L.t(SettingsActivity.this, "بعد تغيير لون الأيقونة قد تتأخر الشاشة الرئيسية للهاتف قليلاً في تحديثها، وقد يُغلق التطبيق مرة واحدة."), 12, ui.sub, false);
        ih.setPadding(ui.dp(4), ui.dp(6), ui.dp(4), 0);
        root.addView(ih);

        root.addView(sectionTitle(L.t(SettingsActivity.this, "المظهر")));
        LinearLayout c4 = ui.cardBox();
        String[] tn = {L.t(SettingsActivity.this, "تلقائي (حسب النظام)"), L.t(SettingsActivity.this, "فاتح"), L.t(SettingsActivity.this, "داكن")};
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
            r.setOnClickListener(v -> { Cfg.setTheme(this, idx); rebuild(); });
            c4.addView(r);
        }
        root.addView(c4);

        root.addView(sectionTitle(L.t(SettingsActivity.this, "بطاقة الصلاة القادمة")));
        LinearLayout cb = ui.cardBox();
        cb.addView(item(L.t(SettingsActivity.this, "صورة الخلفية"), cardBgName(), v -> pickCardBg()));
        root.addView(cb);

        root.addView(sectionTitle(L.t(SettingsActivity.this, "عمل الأذان في الخلفية")));
        LinearLayout c5 = ui.cardBox();
        boolean batOk = ((android.os.PowerManager) getSystemService(POWER_SERVICE)).isIgnoringBatteryOptimizations(getPackageName());
        boolean notOk = ((android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE)).areNotificationsEnabled();
        c5.addView(item(L.t(SettingsActivity.this, "العمل في الخلفية"), batOk ? L.t(SettingsActivity.this, "يعمل في الخلفية بكفاءة") : L.t(SettingsActivity.this, "يحتاج"), v -> {
            try { startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)); }
            catch (Exception e) { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
        }));
        c5.addView(item(L.t(SettingsActivity.this, "الإشعارات"), notOk ? L.t(SettingsActivity.this, "مفعّلة وتعمل") : L.t(SettingsActivity.this, "يحتاج"), v -> {
            try { startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName())); }
            catch (Exception e) { startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))); }
        }));
        c5.addView(item(L.t(SettingsActivity.this, "معلومات التطبيق"), L.t(SettingsActivity.this, "التشغيل التلقائي والصلاحيات"), v ->
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())))));
        root.addView(c5);
        TextView xi = ui.tv(L.t(SettingsActivity.this, "في هواتف شاومي: فعّل «التشغيل التلقائي» وغيّر توفير البطارية إلى «بلا قيود» حتى لا يوقف النظام التنبيه."), 12, ui.sub, false);
        xi.setPadding(ui.dp(4), ui.dp(6), ui.dp(4), 0);
        root.addView(xi);

        root.addView(sectionTitle(L.en(this) ? "Adhan log" : "سجل الأذان"));
        LinearLayout cl = ui.cardBox();
        String dbg = Dbg.all(this);
        TextView lg = ui.tv(dbg.isEmpty() ? (L.en(this) ? "No record yet" : "لا يوجد سجل بعد") : dbg, 12, ui.sub, false);
        lg.setTextDirection(View.TEXT_DIRECTION_LOCALE);
        cl.addView(lg);
        root.addView(cl);

        root.addView(sectionTitle(L.t(SettingsActivity.this, "حول")));
        LinearLayout c6 = ui.cardBox();
        c6.addView(item(L.t(SettingsActivity.this, "الشكر والتراخيص"), L.t(SettingsActivity.this, "الأصوات وبيانات المدن"), v -> startActivity(new Intent(this, CreditsActivity.class))));
        c6.addView(item(L.en(this)?"Welcome tour":"جولة ترحيبية", "", v -> startActivity(new Intent(this,IntroActivity.class).putExtra("replay",true))));
        root.addView(c6);
        if (ui.wide()) {
            LinearLayout columns=ui.hbox(), left=ui.vbox(), right=ui.vbox();
            columns.setGravity(Gravity.TOP);
            columns.addView(left,ui.lp(0,-2,1,0,0,12,0));
            columns.addView(right,ui.lp(0,-2,1,12,0,0,0));
            java.util.ArrayList<View> children=new java.util.ArrayList<>();
            for(int k=1;k<root.getChildCount();k++) children.add(root.getChildAt(k));
            boolean appearance=false;
            for(View v:children) {
                if(v instanceof TextView && ((TextView)v).getText().toString().equals(L.t(this,"لون التطبيق"))) appearance=true;
                root.removeView(v); (appearance?right:left).addView(v);
            }
            root.addView(columns);
        }
        // the window background comes from the system theme, which can disagree with the app theme:
        // paint it with the app's own colour so swapping the screen never shows a white frame
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(ui.bg));
        setContentView(ui.page(this, root, 3));
        final android.widget.ScrollView sc = ui.scroll;
        final int keep = scrollY;
        sc.setOnScrollChangeListener((v, x, y, ox, oy) -> scrollY = y);
        if (keep > 0) sc.getViewTreeObserver().addOnGlobalLayoutListener(new android.view.ViewTreeObserver.OnGlobalLayoutListener() {
            @Override public void onGlobalLayout() {
                sc.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                sc.scrollTo(0, keep);
            }
        });
    }

    void chooseLanguage(String lang) {
        if (Cfg.p(this).getString("language","ar").equals(lang)) return;
        Cfg.p(this).edit().putString("language",lang).apply();
        rebuild();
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
            TextView nm = ui.tv(L.t(this, Cfg.ACCENT_NAMES[i]), 12, cur == i ? ui.text : ui.sub, cur == i);
            nm.setGravity(Gravity.CENTER);
            nm.setPadding(0, ui.dp(4), 0, 0);
            col.addView(nm);
            col.setOnClickListener(v -> {
                if (accentRow) Cfg.setAccent(this, idx); else Cfg.setIcon(this, idx);
                rebuild();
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
        q.setHint(L.t(SettingsActivity.this, "بحث"));
        q.setSingleLine();
        q.setTextDirection(L.en(this) ? View.TEXT_DIRECTION_LTR : View.TEXT_DIRECTION_RTL);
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
                if (f.isEmpty() || Cities.AR[i].contains(f) || Cities.FR[i].toLowerCase().contains(f)) { idx.add(i); labels.add(L.en(this) ? Cities.FR[i] : Cities.AR[i]); }
            ad.notifyDataSetChanged();
        };
        fill.run();
        q.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { fill.run(); }
            public void afterTextChanged(Editable s) { }
        });
        AlertDialog d = new AlertDialog.Builder(this).setTitle(L.t(SettingsActivity.this, "اختر المدينة")).setView(box).setNegativeButton(L.t(SettingsActivity.this, "إلغاء"), null).create();
        lv.setOnItemClickListener((p, v, pos, id) -> {
            Cfg.setCity(this, idx.get(pos));
            Alarms.scheduleNext(this);
            d.dismiss();
            setRow(L.t(this, "المدينة"), Cfg.cityName(this));
        });
        d.show();
    }

    void customCoords() {
        double[] p = Cfg.pos(this);
        LinearLayout box = ui.vbox();
        box.setPadding(ui.dp(20), ui.dp(8), ui.dp(20), 0);
        EditText la = field(L.t(SettingsActivity.this, "خط العرض (مثال 31.6342)"), String.valueOf(p[0]));
        EditText lo = field(L.t(SettingsActivity.this, "خط الطول (مثال -7.9999)"), String.valueOf(p[1]));
        EditText el = field(L.t(SettingsActivity.this, "الارتفاع بالأمتار"), String.valueOf(Math.round(p[2])));
        box.addView(la); box.addView(lo); box.addView(el);
        new AlertDialog.Builder(this).setTitle(L.t(SettingsActivity.this, "إحداثيات مخصصة")).setView(box)
                .setPositiveButton(L.t(SettingsActivity.this, "حفظ"), (d, w) -> {
                    try {
                        double a = Double.parseDouble(la.getText().toString().trim());
                        double b = Double.parseDouble(lo.getText().toString().trim());
                        double e = Double.parseDouble(el.getText().toString().trim());
                        if (Math.abs(a) > 66 || Math.abs(b) > 180 || e < -100 || e > 6000) throw new NumberFormatException();
                        Cfg.setCustom(this, a, b, e);
                        Alarms.scheduleNext(this);
                        setRow(L.t(this, "المدينة"), Cfg.cityName(this));
                    } catch (Exception ex) { Toast.makeText(this, L.t(SettingsActivity.this, "قيم غير صالحة"), Toast.LENGTH_SHORT).show(); }
                }).setNegativeButton(L.t(SettingsActivity.this, "إلغاء"), null).show();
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
