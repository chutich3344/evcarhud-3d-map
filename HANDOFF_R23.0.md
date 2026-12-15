# EVCarHUD R23.0 · Road Geometry & Routing

15/12/2026 · Nhánh `chatgpt/v92r14-7-premium-reality-2` · Nền R22.0 `de269e1` · Claude Code, Auto Runner, Issue #5 (R23–R26, bản đầu)

[APK debug 4.21.0 (494)](artifacts/HERE-R23.0-494-test.apk) · [Audit định tuyến + khả thi Hybrid V2](docs/R23_ROUTING_AUDIT.md) · [Kết quả HERE thô](artifacts/R23/route-audit.txt) · [So sánh 11 cặp R22/R23](artifacts/R23/Compare.html) · [Thẻ tuyến trong đoạn thiếu R22|R23](artifacts/R23/routes-gap-R22-R23.png) · [Thẻ tuyến đầu ĐB Vũ Tông Phan R22|R23](artifacts/R23/routes-vtp-R22-R23.png)

SHA-256 `BA8328E0C0A05780303EF38BBA181AC8C6D23F867581F91CC043CFCEB1158402`, 159.219.328 byte, chữ ký v2 hợp lệ.

## Nguyên nhân tuyến vòng Vũ Tông Phan → Pearl Plaza

**Dữ liệu HERE, không phải app/traffic.** Đoạn Vũ Tông Phan ~370 m từ (10.79597, 106.73995) tới (10.7937, 106.7373) **không có trong đồ thị định tuyến HERE** (ô tô, xe máy, cả đi bộ đều phải vòng ~1 km qua Trần Lựu), dù dữ liệu địa chỉ HERE có tên đường ở đó. Xe đứng trong đoạn này bị HERE kéo 14–35 m sang đường không tên, tuyến nhanh nhất đi **Hẻm 83/52/A/81/35/21/12 Đường Số 3** → Trần Não → Cầu Sài Gòn. Từ đầu ĐB Vũ Tông Phan, HERE cho tuyến hợp lý 3,9 km qua Nguyễn Hoàng → Xa Lộ Hà Nội. Có/không traffic: cùng tuyến. Chi tiết, tọa độ, bảng: `docs/R23_ROUTING_AUDIT.md`.

Không ép tuyến, không sửa graph, không dùng graph nguồn khác.

**Việc của chủ dự án:** báo lỗi bản đồ cho HERE (HERE WeGo → Report map issue) cho đoạn trên. Kiểm tra lại khi HERE cập nhật: `python tools/route_audit.py route 10.79597,106.73995 10.7937,106.7373` (đạt khi còn ~370 m thay vì ~1.117 m).

## Thay đổi app

| Hạng mục | Nội dung |
| --- | --- |
| Thẻ chọn tuyến | 3 dòng: thời gian (+kẹt) · độ dài + **quãng hẻm** (khi ≥ 150 m) · **"qua <đường chính>"**. Lấy từ `Span.getStreetNames()`/`getFunctionalRoadClass()` của chính tuyến HERE. Người lái thấy tuyến 1–2 đi hẻm 0,4 km, tuyến 3 không. |
| Thông báo điểm xuất phát lệch | Khi `RoutePlace.originalCoordinates` cách `mapMatchedCoordinates` > 25 m: "Vị trí cách đường HERE gần nhất N m · đường mới có thể chưa có trong dữ liệu HERE". Không đổi tuyến. |
| `RouteAudit` | Lớp Java thuần + `tests/pure/RouteAuditTest.java` (số liệu thật từ audit). |
| Công cụ | `tools/route_audit.py` (HERE Routing v8/Geocode, khóa cục bộ không in ra); `probe.py routing` (`ORIGIN=lat,lng SNAP=yes|no`); probe xóa ảnh cũ trong bộ nhớ app trước mỗi lượt (trước đây có thể kéo nhầm ảnh lượt trước). |
| Hybrid Road Reality V2 / Geometry Fusion | **BLOCKER** dữ liệu + SDK: HERE Explore tại VN chỉ có tim đường, không bề rộng/làn/vạch/cao độ; OSM bị cấm theo AGENTS.md và vướng ODbL/điều khoản HERE; HERE không cấp camera/depth cho renderer ngoài (R16). Giữ HERE native, không thêm feature flag rỗng. Mở lại khi có HERE Navigate/HD hoặc `Lanes.Source` đo được. |

## Kết quả (Emulator VF7 `-gpu host -no-window`, KHÔNG phải điện thoại)

### A/B R22.0 → R23.0 (xen kẽ 2 vòng, `artifacts/R23/ab.txt`)

|Chỉ số|R22.0|R23.0|Thay đổi|
|---|---:|---:|---:|
|FPS|40,12|40,12|0%|
|P95 ms|46,5|43,7|−6%|
|CPU ms / 8,5 s|3139|3195|+1,8%|
|PSS kB|219283|213134|−2,8%|

### Kiểm thử

| Bài | Kết quả |
| --- | --- |
| `probe routing` trong đoạn thiếu (10.79450, 106.73820): 3 tuyến HERE, thẻ có "hẻm 0.4 km"/"qua Cầu Sài Gòn", thông báo lệch 35 m | PASS |
| `probe routing` đầu ĐB Vũ Tông Phan: thẻ "qua Xa Lộ Hà Nội", không thông báo lệch | PASS |
| Cùng probe trên APK R22 (đối chứng): thẻ chỉ có km | FAIL như mong đợi (tính năng mới) |
| Touch 12/12, events 6/6, reroute 5/5 | PASS |
| NavEvents, Lanes, RoadStyle, RoadSpans, RouteAudit, FollowDelay, Replay | PASS |
| Lái thật qua Vũ Tông Phan, điện thoại OPPO | NOT TESTED |

## Việc tiếp theo

R24 Vehicle & Camera (cùng chu kỳ nếu kịp), R25 Driving Reality, R26 Performance. Chủ dự án: báo lỗi bản đồ HERE như trên; thử thẻ tuyến khi xuất phát ở Vũ Tông Phan.
