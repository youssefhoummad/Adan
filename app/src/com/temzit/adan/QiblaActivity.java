package com.temzit.adan;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.Locale;

public class QiblaActivity extends Activity implements SensorEventListener {
    Ui ui;
    SensorManager sm;
    Sensor rot;
    float azimuth = 0;
    float diff = 0;          // signed angle between the phone's heading and the qibla
    boolean haveFix = false; // the first compass sample sets the heading instead of easing from 0
    QiblaHaptics haptics = new QiblaHaptics();
    double bearing;
    Dial dial;
    TextView info;

    class Dial extends View {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final float[] o = new float[2], o2 = new float[2];
        final Path tri = new Path();
        Dial(Context c) { super(c); }
        void pt(Canvas c, float cx, float cy, float r, double deg, float[] out) {
            double a = Math.toRadians(deg - 90);
            out[0] = (float) (cx + r * Math.cos(a));
            out[1] = (float) (cy + r * Math.sin(a));
        }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), r = Math.min(w, h) / 2f - ui.dp(16), cx = w / 2, cy = h / 2;
            double diff = QiblaActivity.this.diff;
            boolean aligned = Math.abs(diff) < 3;
            p.setStyle(Paint.Style.FILL);
            p.setColor(aligned ? ui.accentBg : ui.card);
            c.drawCircle(cx, cy, r, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(ui.dp(1.5f));
            p.setColor(aligned ? ui.accent : ui.tint(ui.sub, 0.35f));
            c.drawCircle(cx, cy, r, p);
            // ticks and letters on the ring; the ring turns with the phone so N points north
            p.setStrokeCap(Paint.Cap.ROUND);
            for (int d = 0; d < 360; d += 5) {
                boolean major = d % 90 == 0, mid = d % 15 == 0;
                float len = ui.dp(major ? 14 : (mid ? 10 : 6));
                p.setStrokeWidth(ui.dp(major ? 2.5f : 1.5f));
                p.setColor(d == 0 ? ui.accent : ui.tint(ui.sub, major ? 0.9f : 0.5f));
                pt(c, cx, cy, r - ui.dp(8), d - azimuth, o);
                pt(c, cx, cy, r - ui.dp(8) - len, d - azimuth, o2);
                c.drawLine(o[0], o[1], o2[0], o2[1], p);
            }
            p.setStyle(Paint.Style.FILL);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(ui.dp(17));
            p.setTypeface(Ui.semibold());
            String[] cardinal = {"N", "E", "S", "W"};
            for (int i = 0; i < 4; i++) {
                pt(c, cx, cy, r - ui.dp(42), i * 90 - azimuth, o);
                p.setColor(i == 0 ? ui.accent : ui.sub);
                c.drawText(cardinal[i], o[0], o[1] + ui.dp(6), p);
            }
            // qibla marker on the ring
            pt(c, cx, cy, r - ui.dp(8), bearing - azimuth, o);
            pt(c, cx, cy, r * 0.30f, bearing - azimuth, o2);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(ui.dp(3));
            p.setColor(ui.accent);
            c.drawLine(o2[0], o2[1], o[0], o[1], p);
            p.setStyle(Paint.Style.FILL);
            pt(c, cx, cy, r - ui.dp(60), bearing - azimuth, o);
            p.setTextSize(ui.dp(34));
            p.setColor(0xFF000000);
            c.drawText("\uD83D\uDD4B", o[0], o[1] + ui.dp(12), p);
            // fixed pointer at top: the direction the phone faces
            tri.reset();
            tri.moveTo(cx, cy - r - ui.dp(2));
            tri.lineTo(cx - ui.dp(9), cy - r - ui.dp(16));
            tri.lineTo(cx + ui.dp(9), cy - r - ui.dp(16));
            tri.close();
            p.setColor(ui.text);
            c.drawPath(tri, p);
            // center readout
            p.setColor(ui.text);
            p.setTextSize(ui.dp(40));
            c.drawText(String.format(Locale.US, "%d°", Math.round(Math.abs(diff))), cx, cy + ui.dp(8), p);
            p.setTextSize(ui.dp(14));
            p.setTypeface(Ui.medium());
            p.setColor(aligned ? ui.accent : ui.sub);
            c.drawText(aligned ? L.t(QiblaActivity.this, "أنت باتجاه القبلة") : L.t(QiblaActivity.this, "الفرق عن القبلة"), cx, cy + ui.dp(34), p);
        }
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        ui = new Ui(this);
        ui.rtl(this);
        double[] pos = Cfg.pos(this);
        bearing = PrayerCalc.qibla(pos[0], pos[1]);
        LinearLayout root = ui.vbox();
        root.setPadding(ui.dp(20), ui.dp(20), ui.dp(20), ui.dp(16));
        TextView t = ui.tv(L.t(QiblaActivity.this, "اتجاه القبلة"), 22, ui.text, true);
        root.addView(t);
        TextView c = ui.tv(Cfg.cityName(this) + "  " + String.format(Locale.US, "%.1f", bearing) + L.t(QiblaActivity.this, "° من الشمال"), 14, ui.sub, false);
        root.addView(c);
        // Center the dial and its hint as one group in the space left below the header.
        LinearLayout mid = ui.vbox();
        mid.setGravity(Gravity.CENTER);
        dial = new Dial(this);
        mid.addView(dial, ui.lp(-1, ui.dp(ui.tablet() ? 440 : 340), 0, 0, 8, 0, 8));
        info = ui.tv("", 13, ui.sub, false);
        info.setGravity(Gravity.CENTER);
        mid.addView(info);
        root.addView(mid, ui.lp(-1, 0, 1, 0, 0, 0, 0));
        setContentView(ui.page(this, root, 2));
        sm = (SensorManager) getSystemService(SENSOR_SERVICE);
        rot = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
        info.setText(rot == null ? L.t(QiblaActivity.this, "لا يوجد حساس بوصلة في هذا الجهاز. استعمل الزاوية المكتوبة أعلاه.") : L.t(QiblaActivity.this, "أمسك الهاتف أفقياً. السهم يشير إلى القبلة. ابتعد عن المعادن والمغناطيس. اهتزازة واحدة قوية تعني أنك على القبلة."));
    }

    @Override protected void onResume() { super.onResume(); haptics.reset(); haveFix = false; if (rot != null) sm.registerListener(this, rot, SensorManager.SENSOR_DELAY_UI); }
    @Override protected void onPause() { super.onPause(); sm.unregisterListener(this); }

    final float[] rm = new float[9], ori = new float[3];

    @Override public void onSensorChanged(SensorEvent e) {
        SensorManager.getRotationMatrixFromVector(rm, e.values);
        SensorManager.getOrientation(rm, ori);
        float az = (float) Math.toDegrees(ori[0]);
        if (haveFix) azimuth = azimuth + ((az - azimuth + 540) % 360 - 180) * 0.25f;
        else { azimuth = az; haveFix = true; }
        diff = (float) ((((bearing - azimuth) % 360) + 540) % 360 - 180);
        haptics.onAngle(diff, this);
        dial.invalidate();
    }

    @Override public void onAccuracyChanged(Sensor s, int a) { }
}
