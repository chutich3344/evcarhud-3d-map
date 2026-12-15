package com.evcarhud.map3d.pure;

/** R23 route explanation from HERE spans. Span values copied from HERE Routing v8 answers of 15/12/2026
 *  (docs/R23_ROUTING_AUDIT.md): Vũ Tông Phan → Pearl Plaza. Run with RouteAudit.java. */
public final class RouteAuditTest {
    static int failed;
    static void check(boolean ok, String label) {
        System.out.println((ok ? "PASS " : "FAIL ") + label);
        if (!ok) failed++;
    }
    public static void main(String[] a) {
        RouteAudit main = new RouteAudit()
            .add("Đường Vũ Tông Phan", 52, 5).add("Đường Nguyễn Hoàng", 316, 4).add("Đường Song Hành", 14, 4)
            .add("Đường Nguyễn Hoàng", 60, 4).add("Xa Lộ Hà Nội", 1809, 3).add("Cầu Sài Gòn", 1162, 2)
            .add("Đường Điện Biên Phủ", 135, 2).add(null, 46, 2).add("Đường Điện Biên Phủ", 277, 2)
            .origin(10.7983, 106.74416, 10.798298, 106.744161);
        check("Cầu Sài Gòn".equals(main.main()), "main road = highest class with enough length: " + main.main());
        check(main.alley == 0 && main.card().equals("3.9 km\nqua Cầu Sài Gòn"), "card without alleys: " + main.card());
        check(!main.snapped() && main.snapNotice() == null, "origin on HERE road: no notice (" + Math.round(main.snap) + " m)");

        // Origin inside the VTP section HERE does not have: snapped 35 m to an unnamed road, then alleys.
        RouteAudit gap = new RouteAudit()
            .add(null, 185, 5).add("Đường Trần Lựu", 95, 5).add("Đường Số 3", 41, 5)
            .add("Hẻm 83 Đường Số 3", 54, 5).add("Hẻm 52 Đường Số 3", 12, 5).add("Hẻm A Đường Số 3", 95, 5)
            .add("Hẻm 81 Đường Số 3", 34, 5).add("Hẻm 35 Đường Số 3", 58, 5).add("Hẻm 21 Đường Số 3", 37, 5)
            .add("Hẻm 12 Đường Số 3", 83, 5).add("Đường Trần Não", 765, 3).add("Cầu Sài Gòn", 1162, 2)
            .add("Đường Điện Biên Phủ", 412, 2)
            .origin(10.79450, 106.73820, 10.79465, 106.73852);
        check(Math.abs(gap.alley - 373) < 1, "alley metres from 'Hẻm' names: " + gap.alley);
        check(gap.card().startsWith("3.0 km  ·  hẻm 0.4 km\n"), "card shows alley share: " + gap.card());
        check(gap.snapped() && gap.snapNotice().contains("chưa có trong dữ liệu HERE"), "snap notice: " + gap.snapNotice());
        check(RouteAudit.alley("Ngõ 5 Láng Hạ") && RouteAudit.alley("Kiệt 12") && !RouteAudit.alley("Đường Hẻm Lớn") && !RouteAudit.alley(null), "alley names");

        RouteAudit empty = new RouteAudit().add(null, 400, 0).add("X", -1, 1);
        check(empty.main() == null && empty.card().equals("0.4 km") && !empty.snapped(), "no names, no origin: plain card");
        RouteAudit local = new RouteAudit().add("Đường Số 22", 140, 5).add("Đường Thái Thuận", 467, 5);
        check("Thái Thuận".equals(local.main()), "short route: longest local street, 'Đường ' prefix dropped");
        System.out.println(failed == 0 ? "ALL PASS" : failed + " FAILED");
        if (failed > 0) System.exit(1);
    }
}
