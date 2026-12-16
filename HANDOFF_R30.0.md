# EVCarHUD R30.0 · Engine replay 1/2/4/8/16× trong app lái xe

16/12/2026 · Issue #7 (R27–R30) · Auto Runner V1.1 (Claude) · `chatgpt/v92r14-7-premium-reality-2` · nền R29.0 `f597451`

[APK debug 4.28.0 (501)](artifacts/HERE-R30.0-501-test.apk) · [11 cặp ảnh R29 → R30](artifacts/R30/Compare.html) · [Video 16×](artifacts/R30/replay-16x.mp4)

SHA-256 `E973F4ACED8EADD48E148DE00CF45734F77BC2E137B42B4EDC829EA715F8D43B`, 183.103.503 byte. Chữ ký v2 hợp lệ. Chỉ thử trên emulator VF7, **điện thoại thật NOT TESTED**.

## Thay đổi

- **`Drive` dùng `ReplayClock`** (trước đây chỉ Lab dùng). Nút tốc độ mô phỏng 1 → 2 → 4 → 8 → 16×. Một đồng hồ ảo chung: các điểm rẽ và điểm đích được vượt qua theo thứ tự, kể cả khi một khung hình phủ nhiều sự kiện. Mỗi lần vượt có log `event=crossing k/N`. Xe tự dừng ở đích ("Đã đến").
- **Thời gian sự kiện theo đồng hồ ảo khi mô phỏng** (`eventNow()`). Cooldown, debounce tên đường và cảnh báo co giãn theo tốc độ phát. Khi lái GPS thật vẫn dùng thời gian thực, không đổi `Track` hay bộ lọc fix.
- **Chờ cảnh báo rẽ** (`holdForAlert`). Ở 8–16× trên máy chậm (~4 FPS), hai điểm rẽ gần nhau (ví dụ cách 84 m) có thể lọt giữa hai lần cập nhật UI, làm mất cảnh báo cho điểm thứ hai. Lượt 16× trước khi sửa: 18/19, FAIL. Bản sửa cho xe chờ cách điểm rẽ kế tiếp 20 m tới khi cảnh báo đã phát. Đồng hồ ảo vẫn chạy trong lúc chờ để cooldown hết hạn. Chờ tối đa 1,5 s thực, sau đó đi tiếp (log `event=hold-timeout`). Chỉ áp dụng khi mô phỏng.
- Ở 4–16×, UI cập nhật dày hơn (`250/rate` ms, tối thiểu 16 ms) để không bỏ sót cửa sổ cảnh báo.
- `Lab3D`: gỡ frame callback ở `onPause`, đăng lại ở `onResume`.
- Probe:
  - `GestureProbe` thêm chế độ `replay`: chọn điểm đến qua `select()`, mô phỏng ở RATE, kiểm vượt/cảnh báo đúng thứ tự, đến đích, tự dừng, ghim còn.
  - `python tools/probe.py replay` (env `RATE`, `REPLAY_DEST`).
  - Giữ GPS giả sống suốt các chế độ tĩnh.
  - reroute giữ fix xuất phát tới khi dẫn đường đã bắt đầu, tránh tranh chấp thời gian trên emulator chậm.
- `ReplayClock.hold/release/holding`: thêm 3 test mới, tổng 30.

## Kiểm thử VF7 (emulator 2560×1600, `-gpu host`)

| Hạng mục | Kết quả |
|---|---|
| Replay 16× (HERE trả tuyến 14,0 km, 16 điểm rẽ) | PASS: vượt 17/17, cảnh báo 16/16 đúng thứ tự, đến đích, dừng, còn ghim |
| Replay 16× tuyến thí điểm → Vũ Tông Phan (7,4 km) | PASS 17/17, 16/16. Điểm rẽ offset 15 (cách điểm trước 84 m, trước đây bị lỡ) cảnh báo ở 20 m nhờ cơ chế chờ |
| Replay 8× | PASS 17/17, 16/16 |
| Replay 4× (bản trước khi thêm chờ) | PASS 14/14, 13/13 |
| Replay 16× bản trước khi thêm chờ (tuyến 14 km, 19 điểm rẽ) | **FAIL 18/19** → đã sửa. Chưa gặp lại đúng tuyến 19 điểm rẽ đó để chạy lại vì HERE trả tuyến khác theo traffic |
| events, dest (bản cuối) | PASS |
| touch | Lượt 1 FAIL "no early return" (emulator chậm), lượt 2 PASS |
| reroute | FAIL 2 lượt do probe dời GPS trước khi app kịp bắt đầu dẫn đường (lệch 59 m). Sửa probe → PASS 2/2, giữ ghim qua tính lại tuyến |
| gps | DONE, đủ 6 ảnh trạng thái |
| resilience (mất mạng + nhiệt, bản trước khi thêm chờ) | PASS 5/5, đã khôi phục |
| compare bản cuối | 3,35 FPS, khung trung bình 299 ms, P5 180 ms, P95 484 ms, CPU 5.881 ms / 8,5 s, PSS 190 MB. VF7 đang suy giảm GPU nặng (R29 cùng điều kiện 3,50/4,00 FPS) |
| A/B R29 → R30 (bản trước khi thêm chờ, 2 lượt) | FPS 3,50/4,00 → 3,72/4,05. CPU 7.165/5.389 → 7.189/6.779 ms. PSS ~196–198 MB. Không thấy suy giảm, nhưng số đo ở mức 4 FPS không đủ tin cậy |
| Unit test Java | ALL PASS (CameraSync, CarSize, FollowDelay, Lanes, NavEvents, PoiGate, ReplayClock 30, RoadSpans, RoadStyle, RouteAudit, RuntimeHealth, Replay) |
| Ảnh trước/sau | 11 cặp (5 sự kiện + 6 vòng đời ghim). Cảnh arrow/congestion ra khung xám ở cả R29 và R30 trong mọi lượt (lớp bản đồ chưa vẽ khi chụp), nên đã loại khỏi bộ so sánh, không phải hồi quy |
| Điện thoại thật, FPS/CPU/nhiệt trên máy thật | NOT TESTED |

## Ghi chú trung thực

- Emulator VF7 phiên này rất chậm: GPU host kẹt ở mức xung thấp, dẫn đường chỉ khoảng 4 FPS so với trần 40 ở R26. Số FPS/CPU chỉ dùng để so tương đối, không đại diện cho máy thật.
- Cơ chế chờ chỉ ảnh hưởng mô phỏng. Ở 1×, hoặc ở 16× trên máy nhanh, xe không bao giờ phải chờ vì cảnh báo đã phát từ 100–120 m.
- Kết thúc Issue #7 R27–R30 trên emulator. Các mục chờ chủ dự án:
  - nghiệm thu bằng mắt Lab 3D và ghim đích trên điện thoại;
  - quyết định có đi tiếp hybrid Filament không (nhà không che được lớp Filament, VN thiếu dữ liệu làn/bề rộng);
  - đo trên điện thoại.
