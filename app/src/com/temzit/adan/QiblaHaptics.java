package com.temzit.adan;

import android.content.Context;
import android.os.Build;
import android.os.VibrationAttributes;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;

/**
 * One strong pulse the moment the phone is on the qibla, and nothing else: no buzz while it
 * approaches, nothing while it stays there, no repeat. It re-arms only after the phone leaves the
 * window, so one alignment gives exactly one confirmation.
 *
 * The pulse is requested with alarm usage, so the phone's ringer mode (silent) and Do Not Disturb
 * do not swallow it: the system only silences ringtone and notification vibrations in those modes.
 */
class QiblaHaptics {
    static final double IN = 1.5;  // degrees: on the qibla, tighter than the 3 degrees the dial paints
    static final double OUT = 5;   // degrees: leave this far before another pulse is allowed
    static final long PULSE_MS = 90;

    private boolean armed = true;
    private int entries = 0;
    private boolean lastAllowed = false;

    void reset() { armed = true; }

    int entries() { return entries; }

    boolean lastAllowed() { return lastAllowed; }

    /** Called on every compass update. Returns true when this update landed on the qibla. */
    boolean onAngle(double diff, Context c) {
        double a = Math.abs(diff);
        if (armed && a <= IN) {
            armed = false;
            entries++;
            lastAllowed = pulse(c);
            return true;
        }
        if (!armed && a > OUT) armed = true;
        return false;
    }

    /** True when the phone has a working vibrator; nothing else in the app gates the pulse. */
    static boolean hasVibrator(Context c) {
        Vibrator v = vibrator(c);
        return v != null && v.hasVibrator();
    }

    private static boolean pulse(Context c) {
        try {
            Vibrator v = vibrator(c);
            if (v == null || !v.hasVibrator()) return false;
            VibrationEffect e = VibrationEffect.createOneShot(PULSE_MS, VibrationEffect.DEFAULT_AMPLITUDE);
            if (Build.VERSION.SDK_INT >= 31) {
                v.vibrate(e, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM));
            } else {
                v.vibrate(e);
            }
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private static Vibrator vibrator(Context c) {
        if (Build.VERSION.SDK_INT >= 31) {
            VibratorManager vm = (VibratorManager) c.getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
            return vm == null ? null : vm.getDefaultVibrator();
        }
        return (Vibrator) c.getSystemService(Context.VIBRATOR_SERVICE);
    }
}
