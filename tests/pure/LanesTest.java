package com.evcarhud.map3d.pure;

/** R18 lane extension point checks. Run: javac Lanes.java LanesTest.java; java LanesTest */
public final class LanesTest {
    static int failed;
    static void check(boolean ok, String label) {
        System.out.println((ok ? "PASS " : "FAIL ") + label);
        if (!ok) failed++;
    }
    public static void main(String[] a) {
        check(Lanes.visible(Lanes.Source.NONE, false, 1000) == null, "shipping source shows no lanes");
        check(Lanes.visible(null, true, 1000) == null, "null source is hidden");
        check(Lanes.Snapshot.of(0, 0, -1, Lanes.Origin.MEASURED, 1, 0) == null, "zero lanes rejected (no default lane)");
        check(Lanes.Snapshot.of(9, 1, 0, Lanes.Origin.MEASURED, 1, 0) == null, "more than 8 lanes rejected");
        check(Lanes.Snapshot.of(3, 0b1000, 0, Lanes.Origin.MEASURED, 1, 0) == null, "recommended lane outside road rejected");
        check(Lanes.Snapshot.of(3, 0b010, 3, Lanes.Origin.MEASURED, 1, 0) == null, "current lane outside road rejected");
        check(Lanes.Snapshot.of(3, 0b010, 1, Lanes.Origin.MEASURED, Double.NaN, 0) == null, "NaN confidence rejected");
        Lanes.Snapshot measured = Lanes.Snapshot.of(4, 0b0110, 2, Lanes.Origin.MEASURED, .9, 1000);
        check(measured != null && measured.recommended(1) && measured.recommended(2) && !measured.recommended(0) && !measured.recommended(4), "recommended mask");
        check(Lanes.visible(() -> measured, false, 1500) == measured, "fresh measured lanes shown in GPS mode");
        check(Lanes.visible(() -> measured, false, 2600) == null, "stale lanes dropped after 1.5 s");
        check(Lanes.visible(() -> measured, false, 900) == null, "future timestamp rejected");
        Lanes.Snapshot sim = Lanes.Snapshot.of(3, 0b001, 0, Lanes.Origin.SIMULATED, 1, 1000);
        check(Lanes.visible(() -> sim, false, 1100) == null, "simulated lanes never shown with real GPS");
        check(Lanes.visible(() -> sim, true, 1100) == sim, "simulated lanes allowed in simulation");
        Lanes.Snapshot est = Lanes.Snapshot.of(3, 0b001, 0, Lanes.Origin.ESTIMATED, 1, 1000);
        check(Lanes.visible(() -> est, false, 1100) == null, "estimated lanes not shown with real GPS");
        Lanes.Snapshot weak = Lanes.Snapshot.of(3, 0b001, 0, Lanes.Origin.MEASURED, .4, 1000);
        check(Lanes.visible(() -> weak, false, 1100) == null, "low confidence hidden");
        System.out.println(failed == 0 ? "ALL PASS" : "FAILED " + failed);
        if (failed > 0) System.exit(1);
    }
}
