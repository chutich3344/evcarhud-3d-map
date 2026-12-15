# EVCarHUD R22.0 · Premium Environment

15/12/2026 · Nhánh `chatgpt/v92r14-7-premium-reality-2` · Nền R21.0 `54903e0` · Claude Code, Auto Runner, Issue #4 (bản cuối R19–R22)

[APK debug 4.20.0 (493)](artifacts/HERE-R22.0-493-test.apk) · [So sánh 11 cặp R21.0/R22.0](artifacts/R220/Compare.html) · [Ngày R21|R22](artifacts/R220/day-R21-R22.png) · [Độ sáng](artifacts/R220/luminance.txt) · [Soak 5 phút](artifacts/R220/soak/summary.md) · [Video sự kiện](artifacts/R220/day-night-events.mp4)

SHA-256 `BE8F96B81C34577595F2B6A1A3038A6D28C16498AC494FF4DE8EFD13C774C995`, 159.139.966 byte, chữ ký v2 hợp lệ.

## Thay đổi

| Hạng mục | Nội dung |
| --- | --- |
| "Trời tối khoảng 25%" | Cách hiểu (ghi lại vì không có người xác nhận): cảnh **ban ngày** tối hơn ~25%. Bầu trời đậm hơn (`Sky.Top/Intermediate/Bottom.Color.Day`), sương xa `#c6d2de`, mặt nhà `#bfc9d4` với ambient .54/diffuse .66 (trước .62/.78, tường gần trắng chói). Ban đêm không đổi. Tỉ lệ bầu trời ~25% (R17) giữ nguyên. |
| Màu mặt đường | Từ R19 (`RoadStyle`), không đổi. Tương phản đường/nền vẫn đạt test RoadStyle. |
| POI | Từ R19: ẩn icon khi dẫn đường/mô phỏng và khi bám xe > 12 km/h. Nhãn địa danh lớn của HERE giữ. |
| Cây/nhà/LOD | Không có dữ liệu cây ngoài polygon land use (đã tô từ R14.8); không thêm cây giả. LOD: giữ fade nhà xa R14.8 (`FadeDistance` .55/.72). Không đổi frame pacing (40/30 FPS R18). |

### Độ sáng tương đối (luminance tuyến tính trung bình, cùng góc máy compare)

| Cảnh | R21.0 | R22.0 | Thay đổi |
| --- | ---: | ---: | ---: |
| Ngày 3D đô thị | 0,617 | 0,445 | −27,9% |
| Ngày 3D cao tốc | 0,621 | 0,472 | −24,0% |
| Ngày 2D | 0,767 | 0,689 | −10,2% |
| Đêm | 0,052 | 0,052 | 0% |

Thẻ hướng dẫn, banner cảnh báo, tuyến cyan, mũi tên rẽ: không bị che, vẫn đọc rõ (Compare.html, video).

## Kết quả (Emulator VF7 `-gpu host -no-window`, KHÔNG phải điện thoại)

### A/B R21.0 → R22.0 (xen kẽ 3 vòng)

Từ ~18:40 thông lượng emulator giảm (cả R21 lẫn R22 ~7,4 FPS, trước đó ~12,9) — nguyên nhân phía máy chủ/emulator, không do bản build. Lượt đầu khi máy chủ bận lưu ở `artifacts/R220/ab-hostbusy`. Chỉ so tương đối:

|Chỉ số|R21.0|R22.0|Thay đổi|
|---|---:|---:|---:|
|FPS|7,41|7,39|−0,3%|
|P95 ms|165,6|165,6|0,0%|
|CPU ms / 8,5 s|3714|3777|+1,7%|
|PSS kB|211344|206385|−2,3%|

### Kiểm thử

| Bài | Kết quả |
| --- | --- |
| Soak 5 phút 4×, đổi ngày/đêm mỗi vòng: 21–23 vòng, 0 crash, PSS tăng 2 MB sau phút đầu (max 202 MB) | PASS |
| Touch 12/12, events 6/6, reroute 5/5, GPS Status + thông báo, hầm (Thủ Thiêm) | PASS |
| NavEvents 36, Lanes 15, RoadStyle 16, RoadSpans 15, FollowDelay 12, Replay | PASS |
| 30 FPS trên điện thoại thật (OPPO Find X8 Ultra), nhiệt, pin | NOT TESTED — không tuyên bố đạt |

## Tổng kết R19–R22 (Issue #4)

| Bản | Commit | Nội dung | Emulator | Điện thoại |
| --- | --- | --- | --- | --- |
| R19.0 (490) | `55dde5f` | Audit SDK, mặt đường nhựa + viền sáng, ẩn POI khi chạy | PASS | NOT TESTED |
| R20.0 (491) | `ba73446` | Cầu/hầm từ dữ liệu HERE; vạch/đảo/gạch chéo BLOCKER dữ liệu | PASS | NOT TESTED |
| R21.0 (492) | `54903e0` | Bóng tiếp xúc SUV, camera nhìn xa hơn, tự về xe 8/15/30 s | PASS | NOT TESTED |
| R22.0 (493) | commit này | Cảnh ngày tối ~25%, soak | PASS | NOT TESTED |

## Việc tiếp theo (cần người/thiết bị)

1. Chủ dự án nghiệm thu R22 trên điện thoại/xe: độ tương phản đường dưới nắng, cảnh ngày tối hơn có hợp ý không, camera xe thấp hơn, thông báo cầu/hầm, "Mất GPS trong hầm" khi qua hầm Thủ Thiêm.
2. Đo FPS/nhiệt/pin trên OPPO (lệnh trong `HANDOFF_R18.0.md`).
3. Vạch làn/dải phân cách thật chỉ khi có nguồn hợp lệ (HERE Navigate hoặc `Lanes.Source` đo được) — cần chủ dự án quyết định giấy phép.
4. Emulator: khởi động lại AVD nếu FPS benchmark còn ~7 (giảm giữa phiên 15/12).
