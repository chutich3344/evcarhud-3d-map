package com.evcarhud.map3d.pure;

import java.util.*;

/** R19 road style checks. Run: javac RoadStyle.java RoadStyleTest.java; java RoadStyleTest */
public final class RoadStyleTest {
    static int failed;
    static void check(boolean ok, String label) {
        System.out.println((ok ? "PASS " : "FAIL ") + label);
        if (!ok) failed++;
    }
    public static void main(String[] a) {
        for (boolean day : new boolean[]{true, false}) {
            String t = day ? "day" : "night";
            Map<String, Object> d = RoadStyle.definitions(day);
            boolean widths = false, lanes = false, hex = true;
            for (Map.Entry<String, Object> e : d.entrySet()) {
                String k = e.getKey();
                if (k.endsWith(".Width") && !k.endsWith("Outline.Width")) widths = true;
                if (k.matches(".*(Lane|Polygonal|Divider|Marking).*")) lanes = true;
                if (e.getValue() instanceof String && !((String) e.getValue()).matches("#[0-9a-f]{6}([0-9a-f]{2})?")) hex = false;
                if (k.contains("Factor") && ((Number) e.getValue()).doubleValue() > 1.3) hex = false;
            }
            check(!widths, t + ": no road width overrides (no width inferred from road class)");
            check(!lanes, t + ": no lane/divider/polygonal keys (no such data outside Japan)");
            check(hex, t + ": colours are #rrggbb[aa], light factors sane");
            String ground = day ? RoadStyle.DAY_GROUND : RoadStyle.NIGHT_GROUND;
            String[] surf = day ? RoadStyle.DAY_SURFACE : RoadStyle.NIGHT_SURFACE;
            double worst = 99;
            for (String c : surf) worst = Math.min(worst, RoadStyle.contrast(c, ground));
            check(worst >= 1.85, t + ": every road class separates from ground, contrast " + String.format(Locale.US, "%.2f", worst));
            String edge = day ? RoadStyle.DAY_EDGE : RoadStyle.NIGHT_EDGE;
            double edgeWorst = 99;
            for (String c : surf) edgeWorst = Math.min(edgeWorst, RoadStyle.contrast(c, edge));
            check(edgeWorst >= 2, t + ": edge line visible on asphalt, contrast " + String.format(Locale.US, "%.2f", edgeWorst));
            boolean ordered = true;
            for (int i = 1; i < 5; i++) if (day ? RoadStyle.luminance(surf[i]) < RoadStyle.luminance(surf[i - 1]) : RoadStyle.luminance(surf[i]) > RoadStyle.luminance(surf[i - 1])) ordered = false;
            check(ordered, t + ": major roads stand out more than local roads");
            for(int i=0;i<5;i++){
                String c="Street.Category"+i;
                check(RoadStyle.contrast((String)d.get(c+".Label.Color"),(String)d.get(c+".Label.Outline.Color"))>=7,
                      t+": label contrast class "+i);
                List<?> line=(List<?>)d.get(c+".Outline.Width");
                check((double)line.get(7)==18 && (double)line.get(8)<=1, t+": slim edge z18 class "+i);
            }
            check(d.containsKey("Street.Category4.Arrow.Color") && d.get("Street.Category4.Arrow.Color") instanceof List, t + ": one-way arrows zoom expression");
        }
        // Cyan route (#00c8ff family) must stay distinct from the road surface.
        check(RoadStyle.contrast("#00c2ff", RoadStyle.NIGHT_SURFACE[0]) >= 3, "night: cyan route contrasts with asphalt");
        check(Math.abs(RoadStyle.luminance("#00c2ff") - RoadStyle.luminance(RoadStyle.DAY_SURFACE[0])) > .1, "day: cyan route brighter than asphalt");
        System.out.println(failed == 0 ? "ALL PASS" : "FAILED " + failed);
        if (failed > 0) System.exit(1);
    }
}
