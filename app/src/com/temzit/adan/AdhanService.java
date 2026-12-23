package com.temzit.adan;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.content.res.AssetFileDescriptor;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;

public class AdhanService extends Service {
    static final String CH = "adhan";
    /** Id of the silent notification. It is posted as a plain notification so it outlives the service. */
    static final int NOTIFY_ID = 9;
    MediaPlayer mp;
    AudioManager am;
    AudioFocusRequest focus;
    SensorManager sm;
    Handler h;
    /** Volume the fade starts from, and when it started. */
    float gain0 = 1f;
    long fadeAt, downSince;
    boolean fading;

    static int rawFor(int id) {
        if (id == 1) return R.raw.adhan_user;
        return 0;
    }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent in, int flags, int startId) {
        if (in == null) { stopSelf(); return START_NOT_STICKY; }
        if ("stop".equals(in.getAction())) { stopSelf(); return START_NOT_STICKY; }
        int prayer = Math.max(0, Math.min(Cfg.PRAYERS.length - 1, in.getIntExtra("prayer", 0)));
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        NotificationChannel ch = new NotificationChannel(CH, L.t(AdhanService.this, "الأذان"), NotificationManager.IMPORTANCE_DEFAULT);
        ch.setSound(null, null);
        ch.enableVibration(false);
        nm.createNotificationChannel(ch);
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stop = PendingIntent.getService(this, 2, new Intent(this, AdhanService.class).setAction("stop"), PendingIntent.FLAG_IMMUTABLE);
        int snd = Cfg.soundNow(this, prayer);
        Notification.Builder nb = new Notification.Builder(this, CH)
                .setSmallIcon(R.drawable.ic_stat_adan)
                .setColor(Cfg.ACCENTS[Cfg.accentIndex(this)])
                .setContentTitle(L.t(AdhanService.this, "حان وقت ") + L.t(this, Cfg.PRAYERS[prayer]))
                .setContentText(Cfg.cityName(this))
                .setContentIntent(open)
                .setCategory(Notification.CATEGORY_ALARM)
                .setOngoing(false);
        // a stop button only makes sense when there is an adhan to stop
        if (snd != 10 && snd != 0)
            nb.addAction(new Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(this, android.R.drawable.ic_media_pause), L.t(AdhanService.this, "إيقاف"), stop).build());
        Notification n = nb.build();
        String pn = L.t(this, Cfg.PRAYERS[prayer]);
        try {
            if (android.os.Build.VERSION.SDK_INT >= 29)
                startForeground(7, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            else startForeground(7, n);
        } catch (Exception e) {
            Dbg.log(this, pn + ": فشل بدء الخدمة (" + e.getClass().getSimpleName() + ")", pn + ": service start failed (" + e.getClass().getSimpleName() + ")");
            Dbg.fallback(this, prayer, e.getClass().getSimpleName());
            stopSelf();
            return START_NOT_STICKY;
        }
        if (snd == 10 || snd == 0) {
            // A silent notification has to outlive the service, so it is posted as a plain notification and the
            // foreground copy tied to the service is dropped. "No alert" leaves nothing behind.
            if (snd == 10) { nm.notify(NOTIFY_ID, n); stopForeground(true); }
            if (snd == 10 && Cfg.jumuahSilentNow(this, prayer))
                Dbg.log(this, pn + ": إشعار بدون صوت (ظهر الجمعة)", pn + ": silent notification (Friday Dhuhr)");
            else
                Dbg.log(this, pn + ": إشعار صامت (الأذان مكتوم)", pn + ": silent notification (adhan muted)");
            stopSelf(); return START_NOT_STICKY;
        }
        try {
            if (mp != null) mp.release();
            mp = new MediaPlayer();
            AudioAttributes attrs = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build();
            mp.setAudioAttributes(attrs);
            // Take the audio focus before the first note: without it, whatever was already playing (music, a
            // podcast, another app) keeps running underneath the adhan. A transient gain makes it pause, and
            // abandoning the focus when the adhan ends lets it carry on afterwards.
            am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(attrs)
                    .setWillPauseWhenDucked(false)
                    .setOnAudioFocusChangeListener(c -> {
                        if (c == AudioManager.AUDIOFOCUS_LOSS || c == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                            Dbg.log(AdhanService.this, "تخلّى تطبيق آخر عن الأذان: توقّف الصوت", "another app took the audio: adhan stopped");
                            stopSelf();
                        }
                    }).build();
            int got = am.requestAudioFocus(focus);
            if (got != AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
                Dbg.log(this, pn + ": تعذّر إيقاف صوت تطبيق آخر", pn + ": could not pause the other app's audio");
            if (snd == 9) {
                String u = Cfg.customUri(this);
                if (u == null) {
                    Dbg.log(this, pn + ": لا يوجد ملف صوت مخصص", pn + ": no custom sound file");
                    Dbg.fallback(this, prayer, "no custom file");
                    stopSelf(); return START_NOT_STICKY;
                }
                mp.setDataSource(this, Uri.parse(u));
            } else {
                AssetFileDescriptor fd = getResources().openRawResourceFd(rawFor(snd));
                mp.setDataSource(fd.getFileDescriptor(), fd.getStartOffset(), fd.getLength());
                fd.close();
            }
            mp.setOnCompletionListener(m -> stopSelf());
            mp.setOnErrorListener((m, w, e) -> {
                Dbg.log(this, pn + ": خطأ في المشغّل (" + w + "/" + e + ")", pn + ": player error (" + w + "/" + e + ")");
                Dbg.fallback(this, prayer, "player " + w + "/" + e);
                stopSelf(); return true;
            });
            mp.prepare();
            gain0 = Cfg.gain(this);
            mp.setVolume(gain0, gain0);
            mp.start();
            if (Cfg.flipFade(this)) watchForFlip();
            int av = am.getStreamVolume(AudioManager.STREAM_ALARM), amax = am.getStreamMaxVolume(AudioManager.STREAM_ALARM);
            Dbg.log(this, pn + ": بدأ الصوت (مستوى المنبّه " + av + "/" + amax + ")", pn + ": sound started (alarm volume " + av + "/" + amax + ")");
        } catch (Exception e) {
            Dbg.log(this, pn + ": تعذّر تشغيل الصوت (" + e.getClass().getSimpleName() + ")", pn + ": could not play (" + e.getClass().getSimpleName() + ")");
            Dbg.fallback(this, prayer, e.getClass().getSimpleName());
            stopSelf();
        }
        return START_NOT_STICKY;
    }

    /** Watches the accelerometer for the phone going face down, so the adhan can fade instead of playing on. */
    void watchForFlip() {
        sm = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        Sensor accel = sm == null ? null : sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        if (accel == null) return;
        downSince = 0;
        if (!sm.registerListener(flip, accel, SensorManager.SENSOR_DELAY_GAME))
            Dbg.log(this, "لا يوجد حساس تسارع في هذا الجهاز", "no accelerometer on this device");
    }

    final SensorEventListener flip = new SensorEventListener() {
        @Override public void onSensorChanged(SensorEvent e) {
            if (fading) return;
            long now = SystemClock.uptimeMillis();
            if (!FlipFade.faceDown(e.values[0], e.values[1], e.values[2])) { downSince = 0; return; }
            if (downSince == 0) { downSince = now; return; }
            if (now - downSince >= FlipFade.CONFIRM_MS) startFade();
        }
        @Override public void onAccuracyChanged(Sensor s, int a) { }
    };

    /** Starts the two-second ramp. It runs once: turning the phone back does not raise the sound or restart it. */
    void startFade() {
        fading = true;
        if (sm != null) { try { sm.unregisterListener(flip); } catch (Exception e) { } }
        if (h == null) h = new Handler(Looper.getMainLooper());
        gain0 = Cfg.gain(this);
        fadeAt = SystemClock.uptimeMillis();
        Dbg.log(this, "قلب الهاتف: خفض الصوت تدريجياً", "phone face down: fading the adhan out");
        h.post(fadeStep);
    }

    final Runnable fadeStep = new Runnable() {
        @Override public void run() {
            long el = SystemClock.uptimeMillis() - fadeAt;
            float g = FlipFade.gainAt(gain0, el);
            try { if (mp != null) mp.setVolume(g, g); } catch (Exception e) { }
            if (el >= FlipFade.DURATION_MS) {
                try { if (mp != null) mp.setVolume(0f, 0f); } catch (Exception e) { }
                Dbg.log(AdhanService.this, "سكت الأذان بعد قلب الهاتف", "adhan silent after the phone was turned over");
                stopSelf();
                return;
            }
            if (h != null) h.postDelayed(this, FlipFade.STEP_MS);
        }
    };

    @Override public void onDestroy() {
        if (h != null) h.removeCallbacksAndMessages(null);
        if (sm != null) { try { sm.unregisterListener(flip); } catch (Exception e) { } sm = null; }
        if (am != null && focus != null) { try { am.abandonAudioFocusRequest(focus); } catch (Exception e) { } }
        focus = null;
        if (mp != null) { try { mp.release(); } catch (Exception e) { } mp = null; }
        stopForeground(true);
        super.onDestroy();
    }
}
