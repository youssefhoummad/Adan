package com.temzit.adan;

/**
 * Turning the phone face down takes the adhan to silence over two seconds.
 * The detector and the ramp live here, free of Android types, so the numbers can be checked off-device.
 */
final class FlipFade {
    /** Length of the ramp he asked for: two seconds from the current volume to silence. */
    static final long DURATION_MS = 2000;
    /** How often the ramp steps. 25 ms is 80 steps, too fine to hear as steps. */
    static final long STEP_MS = 25;

    /**
     * Gravity along z is about +9.8 m/s^2 with the screen up and about -9.8 with the screen on the floor,
     * so a face-down phone reads -7 or lower. The side limits keep a phone that is standing on its edge,
     * tilted in a hand or sliding into a pocket from counting as face down.
     */
    static final float FACE_DOWN_Z = -7f;
    static final float FLAT_SIDE = 3.5f;
    /** The face-down state has to hold this long, so a bump or a single bad reading does not silence the adhan. */
    static final long CONFIRM_MS = 250;

    static boolean faceDown(float x, float y, float z) {
        return z <= FACE_DOWN_Z && Math.abs(x) <= FLAT_SIDE && Math.abs(y) <= FLAT_SIDE;
    }

    /** Volume at elapsedMs into the ramp: a straight amplitude ramp from start to silence. */
    static float gainAt(float start, long elapsedMs) {
        if (elapsedMs <= 0) return start;
        if (elapsedMs >= DURATION_MS) return 0f;
        return start * (1f - (float) elapsedMs / (float) DURATION_MS);
    }
}
