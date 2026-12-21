package com.temzit.adan;

/** Off-device check of the face-down detector and the two-second ramp. Run: java com.temzit.adan.FlipFadeTest */
public class FlipFadeTest {
    static int checks = 0;

    static void ok(boolean c, String what) {
        checks++;
        if (!c) throw new AssertionError(what);
    }

    public static void main(String[] a) {
        // face down on a table, phone lying flat
        ok(FlipFade.faceDown(0f, 0f, -9.81f), "flat face down not detected");
        ok(FlipFade.faceDown(0.4f, -0.6f, -9.4f), "nearly flat face down not detected");
        ok(FlipFade.faceDown(2f, -2f, -9.2f), "face down with a slight slope not detected");
        // screen up, upright, on its edge, in a pocket
        ok(!FlipFade.faceDown(0f, 0f, 9.81f), "face up counted as face down");
        ok(!FlipFade.faceDown(0f, 9.81f, 0f), "standing upright counted as face down");
        ok(!FlipFade.faceDown(0f, 0f, -4f), "tilted 65 degrees counted as face down");
        ok(!FlipFade.faceDown(7f, 1f, -7f), "leaning on its side counted as face down");
        ok(!FlipFade.faceDown(0f, -8f, -6.5f), "upside down in a pocket counted as face down");

        // the ramp: starts where the adhan was, reaches half at one second, silent at two, never rises
        float start = 0.81f;
        ok(Math.abs(FlipFade.gainAt(start, 0) - start) < 1e-4f, "ramp does not start at the current volume");
        ok(Math.abs(FlipFade.gainAt(start, 500) - start * 0.75f) < 1e-4f, "quarter of the way at 500 ms");
        ok(Math.abs(FlipFade.gainAt(start, 1000) - start * 0.5f) < 1e-4f, "not half way at one second");
        ok(Math.abs(FlipFade.gainAt(start, 1500) - start * 0.25f) < 1e-4f, "not three quarters of the way at 1500 ms");
        ok(FlipFade.gainAt(start, 2000) == 0f, "not silent at two seconds");
        ok(FlipFade.gainAt(start, 5000) == 0f, "goes past silence");
        ok(FlipFade.gainAt(start, -10) == start, "negative time");
        ok(FlipFade.DURATION_MS == 2000, "the ramp is not two seconds");
        float prev = start;
        int steps = 0;
        for (long t = 0; t <= FlipFade.DURATION_MS; t += FlipFade.STEP_MS) {
            float g = FlipFade.gainAt(start, t);
            ok(g <= prev + 1e-6f, "ramp rises at " + t + " ms");
            prev = g;
            steps++;
        }
        ok(steps >= 80, "too few steps for a smooth ramp: " + steps);
        // a cut would drop to silence in one step; the ramp must not fall faster than the duration allows
        ok(FlipFade.gainAt(start, 100) > start * 0.9f, "the ramp drops too fast to be a two-second fade");
        System.out.println("PASS FlipFadeTest: " + checks + " checks, ramp " + FlipFade.DURATION_MS + " ms in " + steps + " steps");
    }
}
