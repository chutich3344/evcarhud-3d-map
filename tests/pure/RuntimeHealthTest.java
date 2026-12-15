package com.evcarhud.map3d.pure;

public class RuntimeHealthTest {
    static void check(boolean ok, String test) {
        if (!ok) throw new AssertionError(test);
        System.out.println("PASS " + test);
    }

    public static void main(String[] args) {
        RuntimeHealth h = new RuntimeHealth();
        h.sample(-1, 0);
        check(h.cap(false) == 40 && h.cap(true) == 30, "unsupported platform respects settings");
        h.sample(2, 1000);
        check(h.cap(false) == 30, "moderate limits motion immediately");
        h.sample(1, 2000);
        h.sample(0, 16999);
        check(h.cap(false) == 30, "cooling requires 15 seconds");
        h.sample(3, 17000);
        h.sample(1, 18000);
        h.sample(-1, 30000);
        h.sample(0, 35000);
        check(h.cap(false) == 30, "reheating and unknown samples interrupt cooldown");
        h.sample(0, 50000);
        check(h.cap(false) == 40 && h.cap(true) == 30, "recovery keeps power saving");
        for (RuntimeHealth.Event e : RuntimeHealth.Event.values()) {
            check(h.diagnostic(e,false,1,true,false,2).matches(
                    "event=[A-Z_]+ cap=40 thermal=0 eco=false gps=1 guiding=true sim=false routeCalls=2"),
                    "fixed diagnostic fields " + e);
        }
    }
}
