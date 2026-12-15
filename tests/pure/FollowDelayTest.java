package com.evcarhud.map3d.pure;

/** R21 configurable return-to-car delay. Run with FollowController.java. */
public final class FollowDelayTest {
    static int failed;
    static void check(boolean ok, String label) {
        System.out.println((ok ? "PASS " : "FAIL ") + label);
        if (!ok) failed++;
    }
    public static void main(String[] a) {
        check(FollowController.choice(0) == FollowController.IDLE_MS, "default stays 8 s");
        check(FollowController.choice(1) == 15000 && FollowController.choice(2) == 30000, "15 s and 30 s choices");
        check(FollowController.choice(3) == 8000 && FollowController.choice(-1) == 30000, "choices wrap");
        for (long idle : FollowController.IDLE_CHOICES) {
            FollowController c = new FollowController();
            c.idleMs = idle;
            c.down(); c.explore(); c.release(1000);
            check(!c.due(1000 + idle - 1) && c.due(1000 + idle), "returns after " + idle / 1000 + " s, not before");
            c.down();
            check(!c.due(1000 + idle * 3), "never returns while touching");
            c.release(50000);
            check(!c.due(50000 + idle - 1) && c.due(50000 + idle), "a new gesture restarts the " + idle / 1000 + " s wait");
        }
        System.out.println(failed == 0 ? "ALL PASS" : "FAILED " + failed);
        if (failed > 0) System.exit(1);
    }
}
