package com.temzit.adan;

import java.util.TimeZone;

/** Offline prayer times fitted to the Moroccan Ministry of Habous timetables. */
final class PrayerCalc {
    static final double FAJR_ANGLE = 19.1, ISHA_ANGLE = 17.0, ELEV_K = 0.028;
    static final int SUNRISE_OFF = -2, DHUHR_OFF = 5, MAGHRIB_OFF = 3;
    // indexes: 0 fajr, 1 sunrise, 2 dhuhr, 3 asr, 4 maghrib, 5 isha

    static double jd(int y, int m, int d, double h) {
        if (m <= 2) { y -= 1; m += 12; }
        int a = y / 100, b = 2 - a + a / 4;
        return (int) (365.25 * (y + 4716)) + (int) (30.6001 * (m + 1)) + d + b - 1524.5 + h / 24;
    }

    /** returns {declination degrees, equation of time minutes} */
    static double[] sunpos(double j) {
        double t = (j - 2451545.0) / 36525;
        double l0 = (280.46646 + t * (36000.76983 + 0.0003032 * t)) % 360;
        double m = 357.52911 + t * (35999.05029 - 0.0001537 * t);
        double e = 0.016708634 - t * (0.000042037 + 0.0000001267 * t);
        double rm = Math.toRadians(m);
        double c = (1.914602 - t * (0.004817 + 0.000014 * t)) * Math.sin(rm)
                + (0.019993 - 0.000101 * t) * Math.sin(2 * rm) + 0.000289 * Math.sin(3 * rm);
        double tl = l0 + c;
        double om = 125.04 - 1934.136 * t;
        double lam = tl - 0.00569 - 0.00478 * Math.sin(Math.toRadians(om));
        double eps0 = 23 + (26 + (21.448 - t * (46.815 + t * (0.00059 - t * 0.001813))) / 60) / 60;
        double eps = eps0 + 0.00256 * Math.cos(Math.toRadians(om));
        double d = Math.toDegrees(Math.asin(Math.sin(Math.toRadians(eps)) * Math.sin(Math.toRadians(lam))));
        double y = Math.pow(Math.tan(Math.toRadians(eps / 2)), 2);
        double rl0 = Math.toRadians(l0);
        double eqt = 4 * Math.toDegrees(y * Math.sin(2 * rl0) - 2 * e * Math.sin(rm)
                + 4 * e * y * Math.sin(rm) * Math.cos(2 * rl0) - 0.5 * y * y * Math.sin(4 * rl0)
                - 1.25 * e * e * Math.sin(2 * rm));
        return new double[]{d, eqt};
    }

    static double ha(double alt, double lat, double decl) {
        double la = Math.toRadians(lat), d = Math.toRadians(decl);
        double c = (Math.sin(Math.toRadians(alt)) - Math.sin(la) * Math.sin(d)) / (Math.cos(la) * Math.cos(d));
        c = Math.max(-1, Math.min(1, c));
        return Math.toDegrees(Math.acos(c)) / 15;
    }

    /** UT minutes from 00:00 UT of the given calendar date, rounded to whole minutes. */
    static long[] utMinutes(int y, int m, int d, double lat, double lon, double elev) {
        double[] sp = sunpos(jd(y, m, d, 12 - lon / 15));
        double noon = 12 - lon / 15 - sp[1] / 60;
        sp = sunpos(jd(y, m, d, noon));
        double decl = sp[0];
        noon = 12 - lon / 15 - sp[1] / 60;
        double horizon = 0.833 + ELEV_K * Math.sqrt(Math.max(elev, 0));
        double la = Math.toRadians(lat);
        double a = Math.toDegrees(Math.atan(1 / (1 + Math.tan(Math.abs(la - Math.toRadians(decl))))));
        double[] h = new double[6];
        h[0] = noon - ha(-FAJR_ANGLE, lat, decl);
        h[1] = noon - ha(-horizon, lat, decl);
        h[2] = noon;
        h[3] = noon + ha(a, lat, decl);
        h[4] = noon + ha(-horizon, lat, decl);
        h[5] = noon + ha(-ISHA_ANGLE, lat, decl);
        int[] off = {0, SUNRISE_OFF, DHUHR_OFF, 0, MAGHRIB_OFF, 0};
        long[] r = new long[6];
        for (int i = 0; i < 6; i++) r[i] = Math.round(h[i] * 60 + off[i]);
        return r;
    }

    /** Epoch milliseconds of the six times for a local calendar date. */
    static long[] times(int y, int m, int d, double lat, double lon, double elev) {
        long[] mins = utMinutes(y, m, d, lat, lon, elev);
        java.util.Calendar c = java.util.Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        c.clear();
        c.set(y, m - 1, d, 0, 0, 0);
        long base = c.getTimeInMillis();
        long[] r = new long[6];
        for (int i = 0; i < 6; i++) r[i] = base + mins[i] * 60000L;
        return r;
    }

    static double qibla(double lat, double lon) {
        double la = Math.toRadians(lat), ka = Math.toRadians(21.4225);
        double dl = Math.toRadians(39.8262 - lon);
        double y = Math.sin(dl);
        double x = Math.cos(la) * Math.tan(ka) - Math.sin(la) * Math.cos(dl);
        return (Math.toDegrees(Math.atan2(y, x)) + 360) % 360;
    }
}
