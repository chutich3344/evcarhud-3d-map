# EVCarHUD R20.0 · Traffic Geometry (phần có dữ liệu)

15/12/2026 · Nhánh `chatgpt/v92r14-7-premium-reality-2` · Nền R19.0 `55dde5f` · Claude Code, Auto Runner, Issue #4

[APK debug 4.18.0 (491)](artifacts/HERE-R20.0-491-test.apk) · [So sánh 11 cặp R19.0/R20.0](artifacts/R200/Compare.html) · [Video cầu/hầm 4×](artifacts/R200/bridge-tunnel-4x.mp4) · Ảnh: [cầu phía trước](artifacts/R200/reg/structures-structure.png), [trên cầu Ba Son](artifacts/R200/reg/structures-structure-in.png), [hầm phía trước](artifacts/R200/reg/tunnel-tunnel.png), [trong hầm](artifacts/R200/reg/tunnel-tunnel-in.png)

SHA-256 `F06392C190EF2A3FEFB1937186D6054FA1C0C946F6EDEF11CD6820068CF70488`, 159.139.966 byte, chữ ký v2 hợp lệ.

## Phạm vi và blocker

| Yêu cầu R20 | Quyết định |
| --- | --- |
| Vạch biên, tim đường, đảo giao thông, vùng gạch chéo, ngã tư chi tiết | **BLOCKER dữ liệu**: HERE Explore 4.28.2 không có tại VN (xem `docs/R19_ROAD_REALITY_AUDIT.md`). Không vẽ giả. Viền dải đường R19 là style bản đồ, không phải vạch khảo sát. |
| Cầu/hầm | **Làm**: lấy từ `Span.getStreetAttributes()` (TUNNEL/BRIDGE) của tuyến HERE đang chọn. |
| Route cyan tách live traffic | Đã có từ R14.8: khi bật Giao thông, tuyến thu còn 3,5 dp để lộ màu luồng HERE; không đổi. |
| Flash, cảnh báo giao thông, reroute, GPS status | Giữ nguyên, hồi quy PASS. |

## Thay đổi

- `RoadSpans` (Java thuần): gom span HERE liền nhau (khe ≤ 15 m) thành một cây cầu/hầm, bỏ mẩu < 25 m; `ahead`/`inside`.
- `NavEvents.structure`: mỗi cầu/hầm báo một lần mỗi tuyến, cooldown chung 6 s (không dồn thông báo cầu ngay sau hầm).
- `Drive`: thông báo "Cầu/Hầm phía trước · N m · dài L m" trước 250 m (cao tốc 600 m). Với GPS thật, hầm thêm "GPS có thể mất". Khi mất GPS mà vị trí dẫn đường cuối nằm trong hầm của tuyến: "Mất GPS trong hầm · Đang dùng vị trí cuối". Không đổi thuật toán GPS.
- Probe: chế độ `structures` (`STRUCT_DEST=lat,lon`), định tuyến HERE thật Q1 → Thủ Thiêm, không ghi đè lịch sử; reroute probe không bỏ lỡ phản hồi HERE nhanh (< 80 ms).

## Kết quả (Emulator VF7 `-gpu host -no-window`, KHÔNG phải điện thoại)

### A/B R19.0 → R20.0 (xen kẽ 3 vòng)

|Chỉ số|R19.0|R20.0|Thay đổi|
|---|---:|---:|---:|
|FPS|12,16|12,52|+2,9%|
|P95 ms|132,4|109,1|−17,6%|
|CPU ms / 8,5 s|3477|3359|−3,4%|
|PSS kB|209954|209804|−0,1%|

Chênh lệch nằm trong nhiễu máy ảo headless; R20 không thêm đối tượng vẽ. Không suy giảm.

### Kiểm thử

| Bài | Kết quả |
| --- | --- |
| Tuyến HERE Q1 → Thủ Thiêm (10.7745,106.7255): 3 cầu; báo "Cầu phía trước · 245 m · dài 415 m" (cầu Ba Son), xe tới cầu | PASS |
| Tuyến Q1 → 10.7662,106.7195: 1 hầm 2 cầu; báo "Hầm phía trước · 245 m · dài 154 m" (hầm chui nút Mai Chí Thọ theo cờ HERE), xe vào hầm | PASS |
| Mô phỏng không hiện "GPS có thể mất" | PASS |
| "Mất GPS trong hầm" với GPS thật trong hầm | NOT TESTED (cần đi thực tế; máy ảo không có hầm GPS thật) |
| Touch 12/12, events 6/6, GPS Status + thông báo | PASS |
| Reroute 5/5 | Lượt đầu FAIL do probe lấy mẫu chậm hơn phản hồi HERE (log: requested → received 167 ms); sửa probe, PASS 2/2 |
| NavEvents 36, Lanes 15, RoadStyle 16, RoadSpans 15, Replay | PASS |
| Điện thoại thật / xe thật | NOT TESTED |

## Việc tiếp theo

1. R21: camera nhìn xa hơn (xe thấp hơn trên màn hình), bóng tiếp xúc SUV, kiểm tra không xuyên mặt đường.
2. R22: màu môi trường/POI, trời tối 25%, đo điện thoại.
3. Chủ dự án: chạy qua hầm Thủ Thiêm thật để kiểm "Mất GPS trong hầm".
