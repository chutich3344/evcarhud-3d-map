package com.evcarhud.map3d.pure;

/** R24 car display size choices and the metric oversize ratio. Run with Track.java. */
public final class CarSizeTest {
    static int failed;
    static void check(boolean ok, String label) {
        System.out.println((ok ? "PASS " : "FAIL ") + label);
        if (!ok) failed++;
    }
    public static void main(String[] a) {
        check(Track.carSize(0) == .65, "default is 35% smaller than R22");
        check(Track.carSize(1) == .8 && Track.carSize(2) == 1, "80% and R22 size available for A/B");
        check(Track.carSize(3) == .65 && Track.carSize(-1) == 1, "choice wraps (stored preference out of range)");
        double r22 = 10 * Track.suvScale(195), r24 = r22 * Track.carSize(0);
        check(Math.abs(r24 / r22 - .65) < 1e-9, "scale reduced by 35% at the city range");
        check(Math.abs(Track.oversize(18.9, 10) - 1) < 1e-9, "1.89 m car at 10 px/m drawn 18.9 px wide = real size");
        check(Track.oversize(100, 10) > 5, "R22-like sprite is several times wider than the real car");
        check(Double.isNaN(Track.oversize(50, 0)), "no ratio without a scale");
        System.out.println(failed == 0 ? "ALL PASS" : failed + " FAILED");
        if (failed > 0) System.exit(1);
    }
}
