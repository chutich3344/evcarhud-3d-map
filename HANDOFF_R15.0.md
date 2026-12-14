# EVCarHUD R15.0 · HERE Explore 4.28.2

Premium Experience Integration: hoàn thiện UI/UX, đồng bộ, hồi quy toàn bộ R14.7–R15.0

14/12/2026 · Nhánh `chatgpt/v92r14-7-premium-reality-2` · Nền R14.9 `2a69ee6` · Claude Code

[APK debug 4.13.0 (486)](artifacts/HERE-R15.0-486-test.apk) · [So sánh 11 cặp R14.7/R15.0](artifacts/R150/Compare.html) · [A/B](artifacts/R150/ab/summary.md) · [Video GPS Status](artifacts/R150/gps-status.mp4) · [Video sự kiện 4×](artifacts/R150/events-simulation.mp4) · [Menu](artifacts/R150/ui-menu.png) · [Điện thoại dọc/ngang](artifacts/R150/phone)

SHA-256 `05647B19B4E9C90935044B8448F7068BBC21B09898AC08C90E6B0D51EC688033`, 158.941.006 byte. Chữ ký v2 hợp lệ, cài trên máy ảo VF7. Bản kiểm thử, không phát hành công khai. **Đây là APK nên cài để thử trên điện thoại.**

## Thay đổi R15.0

| Hạng mục | Nội dung |
| --- | --- |
| Menu cài đặt | 7 mục có icon vector riêng (3D, camera, ngày/đêm, giao thông, âm thanh, hiệu ứng, bóng đổ), trạng thái bật tô cyan, nhãn gọn “Mục · Trạng thái”, khung rộng 222 dp. |
| Đồng bộ màu | Cyan `#00C8FF` cho mọi thành phần dẫn đường: tuyến, ô hướng rẽ, khoảng cách, thanh tiến trình, ETA, tốc độ mô phỏng, chữ chớp khi rẽ. Xanh ngọc giữ cho trạng thái tích cực (GPS tốt, ✓ đến đích). Đỏ/cam cho cảnh báo. |
| Logo HERE | **Sửa lỗi**: trên màn hình cỡ điện thoại (1440×3168 dọc và 3168×1440 ngang), dock dưới che logo HERE khi chọn tuyến/dẫn đường. Nay `setWatermarkLocation` tự nâng logo lên trên dock khi chồng lấn, trả về góc khi dock ẩn. |
| GPS Status | **Sửa lỗi**: mở lại app với vị trí cũ hết hạn, màn hình chờ ghi “Đang xác định…” nhưng icon đỏ “Mất”. Nay khi màn hình chờ hiển thị và chưa có vị trí mới, icon là “Đang tìm” (xanh dương). Trong dẫn đường vẫn báo “Mất” và giữ vị trí cuối. |
| Công cụ | `tools/probe.py gps` kiểm chuỗi trạng thái GPS bằng host (khởi động lạnh, chi tiết, yếu 34 m, mất >5 s, khôi phục). |

R14.7 (camera FSD, cyan, GPS Status), R14.8 (môi trường 3D, SUV, +20% FPS) và R14.9 (Traffic, NavEvents, Flash 2.0) giữ nguyên, xem HANDOFF_R14.7/8/9.

## Hồi quy trên VF7 (Android 13, 2560×1600, SwiftShader)

| Bài | Kết quả |
| --- | --- |
| GestureProbe touch: pinch, xoay, tạm dừng follow, không tự bám sớm, xe vẫn chạy, tự bám lại ~8 s, giữ zoom, 2D/3D giữ tuyến, 2×/4×, định tâm ngay | PASS 12/12 |
| Sự kiện 4× trên tuyến HERE thật: rẽ + vệt sáng, ùn tắc (vùng chèn thử trong mô phỏng), đến đích ✓, đổi đường, đổi giới hạn | PASS 3/3 |
| Lệch tuyến bằng GPS giả lập → HERE tính lại tuyến, giữ tuyến, dừng hoạt ảnh | PASS 5/5 |
| GPS Status: đang tìm → tốt → yếu → mất → khôi phục, bảng chi tiết (độ chính xác, giờ cập nhật, vệ tinh “—” do máy ảo không có GNSS status, nguồn) | PASS |
| Unit NavEvents 26/26, Replay Java (GPS, góc, ngưỡng camera, lệch tuyến) | PASS |
| 9 cảnh cùng góc máy (đêm/ngày, xa lộ, 2D, Traffic, chọn tuyến) + 2 cận cảnh SUV | PASS, [Compare](artifacts/R150/Compare.html) |
| Bố cục điện thoại dọc và ngang (wm size), logo HERE, không chồng lấn | PASS sau sửa logo |
| Bóng đổ HERE trên máy ảo | FAIL (sập emulator), đã khóa trên máy ảo |
| Crash ứng dụng trong toàn bộ lượt | Không ghi nhận FATAL EXCEPTION |

Trong lượt thử điện thoại giả lập, launcher hệ thống (Pixel Launcher) báo lỗi do đổi `wm density`; không liên quan ứng dụng.

## Hiệu năng tổng thể (A/B xen kẽ 3 vòng, cùng phiên emulator)

|Chỉ số|R14.7 (3 lượt)|R15.0 (3 lượt)|Thay đổi|
|---|---:|---:|---:|
|FPS|12.73|15.93|+25.2%|
|Khung trung bình ms|78.72|62.78|-20.2%|
|P95 ms|108.98|83.24|-23.6%|
|CPU ms / 8,5 s|9671.00|9652.67|-0.2%|
|PSS kB|199219.33|202417.00|+1.6%|

FPS lấy từ SurfaceFlinger (SurfaceView HERE, 3 s cuối), không dùng video hay Choreographer. Nguồn cải thiện chính: bỏ polyline glow bán trong suốt (R14.8). **FAIL mục tiêu 30 FPS trên máy ảo SwiftShader**; chưa đo trên OPPO Find X8 Ultra (GPU thật có thể khác hoàn toàn).

## NOT TESTED / giới hạn

- Điện thoại OPPO Find X8 Ultra, xe thật, GNSS ngoài trời, số vệ tinh thực, nhiệt độ, pin, chạy liên tục ≥30 phút.
- Âm thanh cảnh báo trên loa thật. Ùn tắc/sự cố HERE thực tế trên đường (lúc thử HERE trả 0 vùng, 0 sự cố).
- Bóng đổ HERE trên GPU thật. Cầu/hầm trên tuyến có cầu vượt thực (đã áp style, chưa có cảnh kiểm chứng).
- Làn đường: Explore 4.28.2 không có API làn, ứng dụng không hiển thị làn (không tự suy diễn).

## Đề xuất thử trên điện thoại

1. Cài `artifacts/HERE-R15.0-486-test.apk`. Mở trong nhà rồi ra ngoài, xem icon GPS chuyển xanh dương → xanh ngọc, nhấn icon xem độ chính xác và số vệ tinh.
2. Menu Layers → bật “Bóng đổ” để thử trên GPU thật, so FPS cảm nhận khi bật/tắt.
3. Dẫn đường thật: rẽ (vệt sáng), đổi đường, đổi biển tốc độ, đi sai tuyến, dừng đèn đỏ, mất GPS trong hầm.
4. Ghi lại FPS bằng `adb shell dumpsys SurfaceFlinger --latency` hoặc `tools/probe.py` nếu kết nối được.
