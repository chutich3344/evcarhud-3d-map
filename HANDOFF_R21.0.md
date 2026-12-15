# EVCarHUD R21.0 · Vehicle Grounding & camera FSD

15/12/2026 · Nhánh `chatgpt/v92r14-7-premium-reality-2` · Nền R20.0 `ba73446` · Claude Code, Auto Runner, Issue #4

[APK debug 4.19.0 (492)](artifacts/HERE-R21.0-492-test.apk) · [So sánh 11 cặp R20.0/R21.0](artifacts/R210/Compare.html) (camera khóa 0,67 để so cùng góc) · [Camera dẫn đường thật R20|R21](artifacts/R210/fsd-camera-R20-R21.png) · [Bóng tiếp xúc R20|R21](artifacts/R210/suv-contact-R20-R21.png) · [Video thao tác + tự về xe](artifacts/R210/fsd-camera-touch.mp4) · [Menu](artifacts/R210/menu)

SHA-256 `8520D903F42AAC704246AEC712E3FD48228E25CE1400175B7636A05A2F836C93`, 159.217.300 byte, chữ ký v2 hợp lệ.

## Thay đổi

| Hạng mục | Nội dung |
| --- | --- |
| Bóng tiếp xúc SUV | Ảnh SUV PBR (bake R16) kết thúc ở hàng ~236/256, bóng cũ (tâm 206) bị thân xe che. Thêm bóng nền mềm dưới nửa sau vượt qua cản và vệt tiếp xúc đậm dưới hai bánh sau. Tính một lần khi nạp ảnh, chi phí mỗi khung 0. Không có GPU path mới nên không cần fallback thêm (sprite 2D, đã có raster phần mềm nếu thiếu bake). |
| Camera FSD | Khi dẫn đường/mô phỏng 3D, điểm neo xe hạ từ 0,73 xuống 0,765 chiều cao màn hình → thấy thêm mặt đường phía trước. Bầu trời vẫn do `tuneSky` giữ ≈ 25%. Không đổi range, pitch, GPS. |
| Tự về xe | Mục menu mới "Tự về xe · 8 s / 15 s / 30 s" (lưu preference, mặc định 8 s như cũ). Kéo/zoom/xoay tự do khi dẫn đường, tự follow lại sau thời gian đã chọn. |
| Position/hướng | Không đổi: SUV vẫn là sprite ở điểm neo camera, hướng theo camera bám xe; marker HERE 3D khi xem tự do (R14.4). Không xuyên mặt đường vì là lớp phủ 2D. |

## Kết quả (Emulator VF7 `-gpu host -no-window`, KHÔNG phải điện thoại)

### A/B R20.0 → R21.0 (xen kẽ 3 vòng; lượt proof2 lỗi adb GPS tạm thời, đã chạy bù cùng phiên)

|Chỉ số|R20.0|R21.0|Thay đổi|
|---|---:|---:|---:|
|FPS|12,68|12,95|+2,1%|
|P95 ms|103,6|98,6|−4,8%|
|CPU ms / 8,5 s|3416|3550|+3,9%|
|PSS kB|214706|212333|−1,1%|

CPU +3,9% nằm trong biên A/A (đến 9%); thay đổi R21 không chạy mỗi khung.

### Kiểm thử

| Bài | Kết quả |
| --- | --- |
| Touch 12/12 (kéo/pinch/xoay, không về sớm, tự follow lại 8 s, giữ tỉ lệ) | PASS (2 lượt) |
| Events 6/6, reroute 5/5, GPS Status + thông báo, cầu/hầm (tuyến Thủ Thiêm) | PASS |
| Menu "Tự về xe" xoay 8 → 15 → 30 → 8 s | PASS |
| Menu 9 mục trên VF7, điện thoại dọc 1440×3168 và ngang 3168×1440 (560 dpi): mục cuối hiển thị đủ | PASS |
| FollowDelay 12, NavEvents 36, Lanes 15, RoadStyle 16, RoadSpans 15, Replay | PASS |
| Đánh giá bóng tiếp xúc/camera trên điện thoại thật, nắng gắt | NOT TESTED |

## Việc tiếp theo

1. R22: màu môi trường/POI/nhà, trời tối 25%, LOD/frame pacing; đo điện thoại.
2. Chủ dự án: thử camera mới (xe thấp hơn) khi lái thật; nếu che dock trên màn hình nhỏ thì hạ về 0,75.
