package com.evcarhud.map3d.pure;

import java.util.*;

/**
 * R19 Road Reality: HERE style definitions for the road surface only.
 *
 * Audit (HERE SDK Explore 4.28.2, docs/R19_ROAD_REALITY_AUDIT.md): outside Japan the vector tiles carry road
 * centerlines with kind/class, ramp, bridge, tunnel, z_level, oneway, surface and toll. There is no road width,
 * lane count, lane marking, divider or polygonal road data (the packaged style gates polygonal roads and lane
 * markings on the Japan-only "is_present_in_landuse"). So this class only recolours what HERE already draws:
 *  - the road ribbon (an HERE cartographic width per class and zoom, NOT a measured width),
 *  - its outline, shown light so the ribbon edge reads like a kerb line (cartographic, not a painted-line survey),
 *  - one-way arrows (HERE "oneway" attribute) and the Category0 centre line HERE's own style already draws.
 * Road ribbon widths are not changed: we must not imply a real road width from road class. Only the edge
 * stroke (Outline.Width) is tuned independently of the road geometry.
 * Pure Java so tests/pure/RoadStyleTest.java can check it without Android.
 */
final class RoadStyle {
    private RoadStyle() {}

    /** Asphalt tones, Category0 (motorway) → Category4 (local). Darker for bigger roads. */
    static final String[] DAY_SURFACE = {"#606e7e", "#6d7988", "#7f8997", "#8b95a1", "#959eaa"};
    static final String[] NIGHT_SURFACE = {"#506176", "#4c5e73", "#48586d", "#445266", "#404e60"};
    /** Ground around roads, so the asphalt separates from built-up land. */
    static final String DAY_GROUND = "#e1e6eb", NIGHT_GROUND = "#132230";
    static final String DAY_EDGE = "#dfe6ed", NIGHT_EDGE = "#8fa3b8";

    static Map<String, Object> definitions(boolean day) {
        Map<String, Object> d = new LinkedHashMap<>();
        String[] surface = day ? DAY_SURFACE : NIGHT_SURFACE;
        String edge = day ? DAY_EDGE : NIGHT_EDGE;
        for (int i = 0; i < 5; i++) {
            String c = "Street.Category" + i;
            d.put(c + ".Color", surface[i]);
            d.put(c + ".Toll.Color", surface[i]);
            d.put(c + ".Outline.Color", edge);
            d.put(c + ".Toll.Outline.Color", edge);
            // Stroke of the ribbon edge (pixels-like style unit). The ribbon width itself is untouched.
            boolean major = i < 2;
            d.put(c + ".Outline.Width", zoomNumber(major ? 12 : 14.5, 0,
                    16, major ? .75 : .4, 18, major ? 1 : .6, 24, major ? 1.6 : .9));
            // Only street names get a crisp halo. Keep HERE's zoom and collision rules.
            d.put(c + ".Label.Color", day ? "#132d45" : "#f0f7ff");
            d.put(c + ".Label.Outline.Color", day ? "#f7fbff" : "#112438");
            // One-way arrows come from the HERE "oneway" attribute. Fade them in from zoom 16.75 like HERE does.
            d.put(c + ".Arrow.Color", zoomColor(16.75, day ? "#ffffff00" : "#c9d6e300", 17.25, day ? "#ffffffc8" : "#c9d6e3a0"));
        }
        d.put("Street.Category0.Centerline.Color", day ? "#fbfcfd" : "#b8c6d4");
        d.put("Street.Category0.Toll.Centerline.Color", day ? "#fbfcfd" : "#b8c6d4");
        d.put("BuiltupArea.Color", day ? DAY_GROUND : NIGHT_GROUND);
        d.put("Street.Pedestrian.Color", day ? "#d7dde3" : "#2c3a48");
        return d;
    }

    /** HERE interpolate expression on zoom between two colours. */
    static List<Object> zoomColor(double z0, String c0, double z1, String c1) {
        return Arrays.asList("interpolate", Collections.singletonList("linear"), Collections.singletonList("zoom"), z0, c0, z1, c1);
    }

    /** HERE interpolate expression on zoom over (zoom, value) pairs. */
    static List<Object> zoomNumber(double... zv) {
        List<Object> l = new ArrayList<>(Arrays.asList("interpolate", Collections.singletonList("linear"), Collections.singletonList("zoom")));
        for (double v : zv) l.add(v);
        return l;
    }

    /** sRGB relative luminance of #rrggbb[aa], 0..1 (alpha ignored). */
    static double luminance(String hex) {
        double[] v = new double[3];
        for (int i = 0; i < 3; i++) {
            double c = Integer.parseInt(hex.substring(1 + 2 * i, 3 + 2 * i), 16) / 255.;
            v[i] = c <= .03928 ? c / 12.92 : Math.pow((c + .055) / 1.055, 2.4);
        }
        return .2126 * v[0] + .7152 * v[1] + .0722 * v[2];
    }

    /** WCAG-style contrast ratio between two colours. */
    static double contrast(String a, String b) {
        double x = luminance(a), y = luminance(b);
        return (Math.max(x, y) + .05) / (Math.min(x, y) + .05);
    }
}
