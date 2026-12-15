package com.evcarhud.map3d.pure;

/** R20 tunnel/bridge spans and alert gating. Run with NavEvents.java RoadSpans.java. */
public final class RoadSpansTest {
    static int failed;
    static void check(boolean ok, String label) {
        System.out.println((ok ? "PASS " : "FAIL ") + label);
        if (!ok) failed++;
    }
    public static void main(String[] a) {
        RoadSpans s = new RoadSpans();
        s.add(RoadSpans.Kind.TUNNEL, 500, 120);
        s.add(RoadSpans.Kind.TUNNEL, 625, 200);   // 5 m gap: same tunnel
        s.add(RoadSpans.Kind.TUNNEL, 2000, 10);   // sliver
        s.add(RoadSpans.Kind.BRIDGE, 1200, 300);
        s.add(RoadSpans.Kind.BRIDGE, 1600, 80);   // 100 m gap: another bridge
        s.add(RoadSpans.Kind.BRIDGE, -5, 80);     // invalid
        s.add(null, 0, 10);
        s.done();
        check(s.tunnels.size() == 1 && s.length(RoadSpans.Kind.TUNNEL, 0) == 325, "adjacent tunnel spans merged, sliver dropped");
        check(s.bridges.size() == 2, "separate bridges kept, invalid span ignored");
        check(s.inside(RoadSpans.Kind.TUNNEL, 700) == 0 && s.inside(RoadSpans.Kind.TUNNEL, 900) == -1, "inside tunnel");
        check(s.ahead(RoadSpans.Kind.TUNNEL, 300, 250) == 0, "tunnel 200 m ahead within 250 m");
        check(s.ahead(RoadSpans.Kind.TUNNEL, 200, 250) == -1, "tunnel 300 m ahead beyond horizon");
        check(s.ahead(RoadSpans.Kind.TUNNEL, 600, 250) == -1, "no alert once inside");
        check(s.ahead(RoadSpans.Kind.BRIDGE, 1550, 250) == 1, "next bridge after the first");
        check(new RoadSpans().done().ahead(RoadSpans.Kind.BRIDGE, 0, 1e9) == -1, "route without structures");
        NavEvents n = new NavEvents();
        check(n.structure(RoadSpans.Kind.TUNNEL, 0, 1000), "tunnel alert fires");
        check(!n.structure(RoadSpans.Kind.TUNNEL, 0, 5000), "same tunnel fires once");
        long cd = NavEvents.COOLDOWN[NavEvents.Kind.STRUCTURE.ordinal()];
        check(!n.structure(RoadSpans.Kind.BRIDGE, 0, 1200), "bridge right after a tunnel waits for the shared cooldown");
        check(n.structure(RoadSpans.Kind.BRIDGE, 0, 1000 + cd), "bridge fires after cooldown, own index");
        check(!n.structure(RoadSpans.Kind.BRIDGE, 0, 1000 + 3 * cd), "same bridge fires once");
        check(n.structure(RoadSpans.Kind.BRIDGE, 1, 1000 + 3 * cd), "second bridge after cooldown");
        n.reset();
        check(n.structure(RoadSpans.Kind.TUNNEL, 0, 99000), "new route resets structures");
        System.out.println(failed == 0 ? "ALL PASS" : "FAILED " + failed);
        if (failed > 0) System.exit(1);
    }
}
