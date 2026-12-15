package com.evcarhud.map3d.pure;

import java.util.*;

/**
 * R20 Traffic Geometry: tunnels and bridges on the selected HERE route, taken from
 * Span.getStreetAttributes() (TUNNEL / BRIDGE). Real HERE route data only; nothing is
 * inferred from geometry or road class. Pure Java for tests/pure/RoadSpansTest.java.
 */
final class RoadSpans {
    enum Kind { TUNNEL, BRIDGE }
    /** Spans of one kind closer than this are one structure (HERE splits spans at every attribute change). */
    static final double JOIN_M = 15, MIN_M = 25;
    final List<double[]> tunnels = new ArrayList<>(), bridges = new ArrayList<>();

    /** Adds one HERE span [from, from+length] metres along the route. Spans must come in route order. */
    void add(Kind kind, double from, double length) {
        if (kind == null || !(length > 0) || !(from >= 0)) return;
        List<double[]> list = kind == Kind.TUNNEL ? tunnels : bridges;
        double[] last = list.isEmpty() ? null : list.get(list.size() - 1);
        if (last != null && from - last[1] <= JOIN_M) last[1] = Math.max(last[1], from + length);
        else list.add(new double[]{from, from + length});
    }
    /** Drops slivers shorter than MIN_M (a few metres of tunnel flag at a ramp is not worth an alert). */
    RoadSpans done() {
        tunnels.removeIf(s -> s[1] - s[0] < MIN_M);
        bridges.removeIf(s -> s[1] - s[0] < MIN_M);
        return this;
    }
    List<double[]> of(Kind kind) { return kind == Kind.TUNNEL ? tunnels : bridges; }
    /** Index of the structure containing the position, or -1. */
    int inside(Kind kind, double at) {
        List<double[]> list = of(kind);
        for (int i = 0; i < list.size(); i++) if (at >= list.get(i)[0] && at <= list.get(i)[1]) return i;
        return -1;
    }
    /** Index of the first structure starting ahead within the horizon (not yet entered), or -1. */
    int ahead(Kind kind, double at, double horizon) {
        List<double[]> list = of(kind);
        for (int i = 0; i < list.size(); i++) {
            double start = list.get(i)[0];
            if (start < at) continue;
            return start - at <= horizon ? i : -1;
        }
        return -1;
    }
    double length(Kind kind, int i) { double[] s = of(kind).get(i); return s[1] - s[0]; }
    double start(Kind kind, int i) { return of(kind).get(i)[0]; }
}
