# EVCarHUD R24.0 · Vehicle & Camera

15/12/2026 · Nhánh `chatgpt/v92r14-7-premium-reality-2` · Nền R23.0 `a61732d` · Claude Code, Auto Runner, Issue #5

[APK debug 4.22.0 (495)](artifacts/HERE-R24.0-495-test.apk) · [So sánh 11 cặp R23/R24](artifacts/R24/Compare.html) · Dẫn đường thật R22|R24: [rẽ](artifacts/R24/guidance-arrow-R22-R24.png), [vệt sáng](artifacts/R24/guidance-pulse-R22-R24.png), [ùn tắc](artifacts/R24/guidance-congestion-R22-R24.png), [đến đích](artifacts/R24/guidance-arrive-R22-R24.png) · [Menu điện thoại ngang](artifacts/R24/menu/phone-menu-3168x1440.png)

SHA-256 `6C858A0ECEF7D963CDA66885BAB40C33A6804C22D10D3D5DDC688AB7B31E1D17`, 159.144.062 byte, chữ ký v2 hợp lệ.

## Thay đổi

| Hạng mục | Nội dung |
| --- | --- |
| Kích thước xe | Mặc định **65%** so với R22 (nhỏ hơn 35%). Mục menu mới **"Cỡ xe · 65% / 80% / 100%"** (lưu preference) để chủ dự án A/B ngay trên điện thoại; 100% = R22. |
| Tỷ lệ mét thực | Log `oversize` = bề rộng xe vẽ / bề rộng VF7 thật 1,89 m tại điểm xe (đo 1 m ngang, không bị phối cảnh). R22 ≈ 3,1–4×, R24 ≈ 2,0–2,6× trong dẫn đường. Không ép 1× vì bề rộng đường HERE là cartographic (không phải mét thật), xe 1× trông nhỏ hơn làn đường bản đồ và khó thấy; quyết định ghi lại để chủ dự án chọn qua menu. |
| Neo xe | Sprite co giãn quanh điểm mục tiêu camera (pivot 48 dp) → xe nhỏ vẫn nằm trên vị trí GPS, không "nổi"; vị trí 0,765 chiều cao (R21) giữ nguyên, cách dock dưới. |
| Camera | Mục tiêu đường chân trời khi dẫn đường 25% → **22%** (`tuneSky`): góc nhìn cao hơn, nhiều mặt đường hơn, trời tối đa ~25%. Đo: R22 `farY` 26,3% → R24 23,0%. Không đổi range, pan/zoom/rotate/recenter, GPS/filter. |
| Icon | Glyph "car" cho mục Cỡ xe. |

## Kết quả (Emulator VF7 `-gpu host -no-window`, KHÔNG phải điện thoại)

### A/B R23.0 → R24.0 (xen kẽ 4 vòng, `artifacts/R24/ab.txt`, `ab2.txt`; emulator khởi động lại trước khi đo vì lượt đầu sập adb giữa chừng)

|Chỉ số|R23.0|R24.0|Thay đổi|
|---|---:|---:|---:|
|FPS|39,93|40,03|+0,3% (trần 40)|
|P95 ms|34,7|34,6|0%|
|CPU ms / 8,5 s|2103|2211|+5,1%|
|PSS kB|210292|209513|−0,4%|

CPU +5,1%: benchmark `compare` dùng `tuneSky`, mục tiêu trời 22% đổi góc camera nên cảnh vẽ khác (không phải chi phí mã mới: `metric()` chạy 3 s/lần, `body()` 1 lần/ảnh). Cần đo trên OPPO.

### Kiểm thử

| Bài | Kết quả |
| --- | --- |
| Events 6/6 (R22 đối chứng 6/6), touch 12/12 (pan/pinch/xoay/về xe khi dẫn đường), reroute 5/5 | PASS |
| Menu 10 mục vừa màn hình 3168×1440 @560 dpi (giả lập kích thước OPPO); Cỡ xe đổi vòng 65→80→100→65 | PASS |
| CarSize, NavEvents, Lanes, RoadStyle, RoadSpans, RouteAudit, FollowDelay, Replay | PASS |
| Cảm nhận kích thước xe/camera trên điện thoại/xe thật | NOT TESTED |

## Việc tiếp theo

R25 Driving Reality. Chủ dự án: thử "Cỡ xe" 65/80/100% khi lái, báo mức ưng ý để đặt mặc định.
