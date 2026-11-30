package com.temzit.adan;

final class Hijri {
    static final String[] MONTHS = {"محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
            "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة"};

    static long jdn(int y, int m, int d) {
        int a = (14 - m) / 12, yy = y + 4800 - a, mm = m + 12 * a - 3;
        return d + (153 * mm + 2) / 5 + 365L * yy + yy / 4 - yy / 100 + yy / 400 - 32045;
    }

    /** Tabular (civil) Hijri date plus a manual adjustment in days. returns {year, month 1-12, day}. */
    static int[] fromGregorian(int y, int m, int d, int adjust) {
        long jd = jdn(y, m, d) + adjust;
        long l = jd - 1948440 + 10632;
        long n = (l - 1) / 10631;
        l = l - 10631 * n + 354;
        long j = ((10985 - l) / 5316) * ((50 * l) / 17719) + (l / 5670) * ((43 * l) / 15238);
        l = l - ((30 - j) / 15) * ((17719 * j) / 50) - (j / 16) * ((15238 * j) / 43) + 29;
        long month = (24 * l) / 709;
        long day = l - (709 * month) / 24;
        long year = 30 * n + j - 30;
        return new int[]{(int) year, (int) month, (int) day};
    }
}
