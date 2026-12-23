package com.temzit.adan;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import java.util.Locale;

final class Cfg {
    static final String[] PRAYERS = {"الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء"};
    // sound ids: 0 none, 10 silent notification, 1..8 built-in, 9 custom file
    static final String[] SOUND_NAMES = {"بدون", "تكبيرتان", "ملف من الجهاز", "إشعار صامت"};
    static final int[] SOUND_IDS = {0, 1, 9, 10};
    static final int[] ACCENTS = {0xFF183B35, 0xFFC19A62, 0xFF527A9A};
    static final int[] ACCENTS_DARK = {0xFF5AA595, 0xFFCDA874, 0xFF7FA6C8};
    static final int[] ACCENT_TEXT = {0xFF183B35, 0xFF94723A, 0xFF527A9A};
    static final String[] ACCENT_NAMES = {"أخضر داكن", "ذهبي", "أزرق رمادي"};
    static final String[] MONTHS = {"يناير", "فبراير", "مارس", "أبريل", "ماي", "يونيو", "يوليوز", "غشت", "شتنبر", "أكتوبر", "نونبر", "دجنبر"};
    static final String[] DAYS = {"الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت"};

    static SharedPreferences p(Context c) { return c.getSharedPreferences("cfg", Context.MODE_PRIVATE); }

    static int city(Context c) { return p(c).getInt("city", Cities.defaultIndex()); }
    static void setCity(Context c, int i) { p(c).edit().putInt("city", i).apply(); }

    /** {lat, lon, elev} for the chosen city or custom coordinates (city == -1). */
    static double[] pos(Context c) {
        int i = city(c);
        if (i >= 0 && i < Cities.AR.length) return Cities.POS[i];
        SharedPreferences s = p(c);
        return new double[]{Double.longBitsToDouble(s.getLong("clat", Double.doubleToLongBits(31.6342))),
                Double.longBitsToDouble(s.getLong("clon", Double.doubleToLongBits(-7.9999))),
                Double.longBitsToDouble(s.getLong("celev", Double.doubleToLongBits(450)))};
    }
    static String cityName(Context c) {
        int i = city(c);
        return (i >= 0 && i < Cities.AR.length) ? (L.en(c) ? Cities.FR[i] : Cities.AR[i]) : L.t(c, "إحداثيات مخصصة");
    }
    static void setCustom(Context c, double lat, double lon, double elev) {
        p(c).edit().putInt("city", -1).putLong("clat", Double.doubleToLongBits(lat))
                .putLong("clon", Double.doubleToLongBits(lon)).putLong("celev", Double.doubleToLongBits(elev)).apply();
    }

    static int hijriAdj(Context c) { return p(c).getInt("hadj", 0); }
    static void setHijriAdj(Context c, int v) { p(c).edit().putInt("hadj", v).apply(); }
    static int accentIndex(Context c) { return Math.max(0, Math.min(2, p(c).getInt("acc2", 2))); }
    static void setAccent(Context c, int i) { p(c).edit().putInt("acc2", i).apply(); }
    static int iconIndex(Context c) { return Math.max(0, Math.min(2, p(c).getInt("icon2", 2))); }
    static void setIcon(Context c, int i) {
        p(c).edit().putInt("icon2", i).apply();
        android.content.pm.PackageManager pm = c.getPackageManager();
        for (int k = 0; k < 3; k++)
            pm.setComponentEnabledSetting(new android.content.ComponentName(c, "com.temzit.adan.Icon" + k),
                    k == i ? android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED : android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    android.content.pm.PackageManager.DONT_KILL_APP);
    }

    static int soundRaw(Context c, int prayer) {
        int s = p(c).getInt("snd" + prayer, prayer == 1 ? 0 : 1);
        // 2..8 were the built-in adhan set that is no longer inside the app. A phone that still carries one
        // of those values would schedule an alarm the player cannot open, so it is read as the recording
        // those sounds were replaced with.
        if (s != 0 && s != 1 && s != 9 && s != 10) s = 1;
        return s;
    }
    static boolean muted(Context c, int prayer) { return p(c).getBoolean("mute" + prayer, false); }
    static void setMuted(Context c, int prayer, boolean m) { p(c).edit().putBoolean("mute" + prayer, m).apply(); }
    /** Effective sound: a muted prayer keeps its notification but plays no adhan (id 10). */
    static int sound(Context c, int prayer) {
        int s = soundRaw(c, prayer);
        return (s != 0 && muted(c, prayer)) ? 10 : s;
    }
    static void setSound(Context c, int prayer, int s) { p(c).edit().putInt("snd" + prayer, s).apply(); }
    /** Friday Dhuhr (Jumu'ah): notification without the adhan sound by default, because the adhan is given at the mosque. */
    static boolean jumuahSilent(Context c) { return p(c).getBoolean("jumuah", true); }
    static void setJumuahSilent(Context c, boolean v) { p(c).edit().putBoolean("jumuah", v).apply(); }

    /** Test hook: non-zero forces the weekday the Friday rule reads (0 = the real day). */
    static int dowOverride = 0;
    static int dow() { return dowOverride != 0 ? dowOverride : java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK); }

    /** Effective sound for a prayer on a given weekday (java.util.Calendar day constant). */
    static int soundOn(Context c, int prayer, int dow) {
        int s = sound(c, prayer);
        if (s != 0 && prayer == 2 && dow == java.util.Calendar.FRIDAY && jumuahSilent(c)) return 10;
        return s;
    }
    /** Effective sound right now, with the Friday Dhuhr rule applied. */
    static int soundNow(Context c, int prayer) { return soundOn(c, prayer, dow()); }
    /** True when the silence is the Friday Dhuhr rule rather than the mute bell or a chosen silent notification. */
    static boolean jumuahSilentNow(Context c, int prayer) {
        return prayer == 2 && soundRaw(c, prayer) != 0 && jumuahSilent(c) && dow() == java.util.Calendar.FRIDAY;
    }

    static String customUri(Context c) { return p(c).getString("customUri", null); }
    static void setCustomUri(Context c, String u) { p(c).edit().putString("customUri", u).apply(); }

    static String soundName(Context c, int id) {
        for (int i = 0; i < SOUND_IDS.length; i++) if (SOUND_IDS[i] == id) return L.t(c, SOUND_NAMES[i]);
        return L.t(c, SOUND_NAMES[0]);
    }

    /** Turning the phone face down fades the adhan to silence in two seconds. On by default; the row in the settings turns it off. */
    static boolean flipFade(Context c) { return p(c).getBoolean("flipfade", true); }
    static void setFlipFade(Context c, boolean v) { p(c).edit().putBoolean("flipfade", v).apply(); }

    static int volume(Context c) { return Math.max(10, Math.min(100, p(c).getInt("vol", 100))); }
    static void setVolume(Context c, int v) { p(c).edit().putInt("vol", v).apply(); }
    /** Player gain 0..1 from the slider: squared curve so the low half is finer. It only lowers the alarm-stream volume. */
    static float gain(Context c) { float x = volume(c) / 100f; return x * x; }

    static int theme(Context c) { return p(c).getInt("theme", 0); }
    static void setTheme(Context c, int v) { p(c).edit().putInt("theme", v).apply(); }

    /** Next-prayer card background: 0 none, 1 bundled default, 2 custom image from device. */
    static int cardBg(Context c) { return p(c).getInt("cardbg", 1); }
    static void setCardBg(Context c, int v) { p(c).edit().putInt("cardbg", v).apply(); }
    static String cardBgUri(Context c) { return p(c).getString("cardbgUri", null); }
    static void setCardBgUri(Context c, String u) { p(c).edit().putString("cardbgUri", u).apply(); }

    static boolean dark(Context c) {
        int th = theme(c);
        if (th == 1) return false;
        if (th == 2) return true;
        return (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }
    static String two(int v) { return String.format(Locale.US, "%02d", v); }
}
