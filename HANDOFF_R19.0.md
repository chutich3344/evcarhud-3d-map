# EVCarHUD R19.0 · Road Reality

15/12/2026 · Nhánh `chatgpt/v92r14-7-premium-reality-2` · Nền R18.0 (HEAD `c66c03b`) · Claude Code, Auto Runner, Issue #4

[APK debug 4.17.0 (490)](artifacts/HERE-R19.0-490-test.apk) · [So sánh 11 cặp R18.0/R19.0](artifacts/R190/Compare.html) · [Audit HERE SDK](docs/R19_ROAD_REALITY_AUDIT.md) · [Video sự kiện 4×](artifacts/R190/road-reality-events.mp4) · [Ẩn POI khi chạy](artifacts/R190/poi)

SHA-256 `2652B24AD2B68D505D7637C257B6FBEA86982445493009699BD7AE4EF8844051`, 159.210.103 byte, chữ ký v2 hợp lệ (apksigner 36.0.0).

## Thay đổi

| Hạng mục | Nội dung |
| --- | --- |
| Audit SDK (P0) | `docs/R19_ROAD_REALITY_AUDIT.md`. Với VN, Explore 4.28.2 chỉ có tim đường + thuộc tính (class, ramp, cầu/hầm, z_level, oneway, surface). Polygon mặt đường/vạch làn/dải phân cách chỉ có dữ liệu Nhật. Không có bề rộng, số làn. → Không thêm lớp hình học; chỉ đổi style native. |
| Mặt đường | Lớp mới `RoadStyle` (Java thuần, có test). Mặt nhựa xám theo cấp đường (cấp lớn đậm hơn ban ngày, sáng hơn ban đêm), nền khu dân cư hơi tối hơn để đường tách khỏi nền. Viền dải đường sáng (ngày `#f8fafc`, đêm `#8ea2b6`) và nét viền dày hơn ở zoom lái xe → đọc như vạch biên. **Không đổi bề rộng dải đường** (bề rộng HERE là quy ước bản đồ, không phải số đo). |
| Dữ liệu thật | Mũi tên một chiều từ thuộc tính `oneway` HERE rõ hơn; tim đường chỉ nơi HERE tự vẽ (Category0). |
| POI | Ẩn icon POI cả khi bám xe với GPS thật đang chạy > 12 km/h (hiện lại < 5 km/h). Trước đây chỉ ẩn khi dẫn đường/mô phỏng. |
| Công cụ | `probe.py` chịu được app khởi động chậm (`pidof` lỗi khi chưa có tiến trình). |

## Kết quả (Emulator VF7 `-gpu host -no-window`, KHÔNG phải điện thoại)

Lưu ý: emulator do Runner chạy headless (`-no-window`) nên FPS tuyệt đối thấp hơn số R18 (40) — chỉ so A/B trong cùng phiên.

### A/B R18.0 → R19.0 (xen kẽ 3 vòng, benchmark 8,5 s, `tools/ab.sh`)

|Chỉ số|R18.0|R19.0|Thay đổi|
|---|---:|---:|---:|
|FPS|12,16|12,08|−0,7%|
|P95 ms|105,1|108,4|+3,1%|
|CPU ms / 8,5 s|3504|3184|−9,1%|
|PSS kB|211877|212001|+0,1%|

Từng lượt: `artifacts/R190/ab/{base,proof}{1,2,3}`. Chênh lệch FPS/P95 nằm trong nhiễu A/A trước đây (đến 9%); đổi màu style không thêm khung hình hay đối tượng.

### Hồi quy

| Bài | Kết quả |
| --- | --- |
| Touch 12/12 (pinch/xoay, tự follow lại, 2D/3D, 2×/4×) | PASS |
| Sự kiện: vệt sáng, ùn tắc, dải làn mô phỏng/ẩn với nguồn phát hành, mũi tên rẽ, đến đích | PASS 6/6 (2 lượt) |
| Lệch tuyến GPS → HERE reroute | PASS 5/5 |
| GPS Status + thông báo yếu/mất/khôi phục | PASS |
| Ẩn POI: đứng yên hiện → 25 km/h ẩn → dừng hiện (`poiHidden` log) | PASS |
| NavEvents 36/36, Lanes 15/15, RoadStyle 16/16, Replay | PASS |
| 11 cặp ảnh: 9 cảnh ngày/đêm/cao tốc/2D/giao thông + 2 cận cảnh SUV (`Compare.html`) | PASS (kiểm bằng mắt) |
| Điện thoại thật (OPPO Find X8 Ultra), xe thật, 30 FPS | NOT TESTED |
| Cầu/hầm, đường song song, đường cong thực địa | NOT TESTED (không có cảnh trong tuyến thử Q1) |

## Quyết định ghi lại

- Không vẽ vạch làn/dải phân cách/vùng gạch chéo: không có dữ liệu hợp lệ (xem audit). R20 phần hình học là BLOCKER dữ liệu.
- Không tăng bề rộng đường theo cấp để "giống thật" (vi phạm yêu cầu không suy diễn bề rộng).
- Không bật lighting cho đường: HERE tắt sẵn; hệ số ánh sáng không có tác dụng.

## Việc tiếp theo

1. R20 phần an toàn: route cyan tách biệt live traffic; đánh dấu cầu/hầm/`DIVIDED_ROAD` trên tuyến từ `Span.getStreetAttributes()`.
2. R21: camera nhìn xa hơn (xe thấp hơn), bóng tiếp xúc SUV.
3. R22: tinh chỉnh màu POI/nhà/trời; đo trên điện thoại thật.
4. Chủ dự án: thử R19 trên điện thoại, đánh giá độ tương phản đường ngày/đêm dưới nắng.
