package com.evcarhud.map3d.pure;

/** R25 POI hiding without flicker under weak GPS. Run with PoiGate.java. */
public final class PoiGateTest {
    static int failed;
    static void check(boolean ok, String label) {
        System.out.println((ok ? "PASS " : "FAIL ") + label);
        if (!ok) failed++;
    }
    public static void main(String[] a) {
        PoiGate g = new PoiGate();
        check(!g.update(true, true, 8, 6, 0), "slow city driving keeps POI");
        check(g.update(true, true, 30, 6, 1000), "hides above 12 km/h on a trusted fix");
        // Weak GPS: speed jumps 0 ↔ 40, accuracy 45 m, fix sometimes stale. Must not toggle.
        int toggles = 0; boolean last = true;
        for (int i = 0; i < 60; i++) {
            boolean h = g.update(true, i % 3 != 0, i % 2 == 0 ? 0 : 40, 45, 2000 + i * 250L);
            if (h != last) toggles++;
            last = h;
        }
        check(toggles == 0 && last, "weak/stale GPS holds the state (0 toggles)");
        check(g.update(true, true, 3, 6, 20000), "short stop at a light: still hidden");
        check(g.update(true, true, 2, 6, 27000), "7 s stopped: still hidden");
        check(!g.update(true, true, 2, 6, 28100), "8 s stopped: POI back");
        check(g.update(true, true, 20, 6, 30000) && g.update(true, true, 3, 6, 31000)
              && g.update(true, true, 15, 6, 35000) && g.update(true, true, 3, 6, 36000)
              && g.update(true, true, 3, 6, 43000), "stop-and-go resets the 8 s timer");
        check(!g.update(false, true, 40, 6, 44000), "free map view (no follow) shows POI");
        PoiGate weak = new PoiGate();
        check(!weak.update(true, true, 40, 45, 0), "never hides on an untrusted fix");
        weak.update(true,true,20,5,1000);
        weak.update(true,true,0,5,2000);
        weak.update(true,false,0,5,8000);
        check(weak.update(true,true,0,5,10100), "lost fix interrupts the stop timer");
        weak.interruptStop();
        check(weak.update(true,true,0,5,20000), "background time is not stopped time");
        System.out.println(failed == 0 ? "ALL PASS" : failed + " FAILED");
        if (failed > 0) System.exit(1);
    }
}
