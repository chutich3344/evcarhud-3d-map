package com.evcarhud.map3d.pure;

import java.util.*;

/**
 * R23 Road Geometry & Routing: explains a HERE route instead of changing it.
 * Input is real HERE span data (street name, length, functional road class) and the departure
 * place (original GPS vs. map-matched point). Output: main road for the route card, metres on
 * alleys ("Hẻm …"), and how far the origin had to be snapped to reach the HERE road graph.
 * A large snap means the car is on a road HERE does not have yet (e.g. a newly connected street);
 * the app says so and keeps HERE's route, it never edits the graph or forces another route.
 * Pure Java for tests/pure/RouteAuditTest.java.
 */
final class RouteAudit {
    /** Origin snap above this is reported: GPS accuracy is usually 5–15 m, a road centre is within ~10 m. */
    static final double SNAP_NOTICE_M = 25;
    /** Alley metres shown on the route card only above this. */
    static final double ALLEY_NOTICE_M = 150;

    private final Map<String, double[]> named = new LinkedHashMap<>();
    double total, alley;
    double snap = Double.NaN;

    static boolean alley(String name) {
        if (name == null) return false;
        String n = name.trim().toLowerCase(Locale.ROOT);
        return n.startsWith("hẻm ") || n.startsWith("ngõ ") || n.startsWith("ngách ") || n.startsWith("kiệt ");
    }

    /** One HERE span in route order. fc = FunctionalRoadClass 1 (main) … 5 (local), 0 if unknown. */
    RouteAudit add(String name, double length, int fc) {
        if (!(length > 0)) return this;
        total += length;
        if (alley(name)) alley += length;
        else if (name != null && !name.trim().isEmpty()) {
            double[] v = named.computeIfAbsent(name.trim(), k -> new double[]{0, 9});
            v[0] += length;
            if (fc > 0) v[1] = Math.min(v[1], fc);
        }
        return this;
    }

    /** Departure place: original (GPS) and map-matched coordinates, in degrees. */
    RouteAudit origin(double lat, double lon, double mLat, double mLon) {
        double dy = (mLat - lat) * 111320, dx = (mLon - lon) * 111320 * Math.cos(Math.toRadians(lat));
        snap = Math.hypot(dx, dy);
        return this;
    }

    /** The road that defines the route: highest class first, then most metres. Null without names. */
    String main() {
        String best = null; double bestFc = 99, bestLen = 0;
        for (var e : named.entrySet()) {
            double len = e.getValue()[0], fc = e.getValue()[1];
            if (len < Math.min(300, total * .15)) continue;
            if (fc < bestFc || (fc == bestFc && len > bestLen)) { best = e.getKey(); bestFc = fc; bestLen = len; }
        }
        if (best == null) for (var e : named.entrySet()) if (e.getValue()[0] > bestLen) { best = e.getKey(); bestLen = e.getValue()[0]; }
        return best == null ? null : best.replaceFirst("^Đường ", "");
    }

    boolean snapped() { return Double.isFinite(snap) && snap > SNAP_NOTICE_M; }

    /** Lines 2–3 of the route card, e.g. "3.7 km  ·  hẻm 0.4 km\nqua Cầu Sài Gòn" (alleys first: narrow cards cut line ends). */
    String card() {
        StringBuilder b = new StringBuilder(String.format(Locale.US, "%.1f km", total / 1000));
        if (alley >= ALLEY_NOTICE_M) b.append(String.format(Locale.US, "  ·  hẻm %.1f km", alley / 1000));
        String m = main();
        if (m != null) b.append("\nqua ").append(m);
        return b.toString();
    }

    /** Message when the origin is off the HERE road graph, or null. */
    String snapNotice() {
        if (!snapped()) return null;
        return "Vị trí cách đường HERE gần nhất " + Math.round(snap) + " m · đường mới có thể chưa có trong dữ liệu HERE";
    }
}
