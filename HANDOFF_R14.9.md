# EVCarHUD R14.9 · HERE Explore 4.28.2

Traffic Assistance 2.0, Navigation Event Engine và Flash Animation 2.0

14/12/2026 · Nhánh `chatgpt/v92r14-7-premium-reality-2` · Nền R14.8 `1196bf0` · Claude Code

[APK debug 4.12.9 (485)](artifacts/HERE-R14.9-485-test.apk) · [So sánh 11 cặp R14.8/R14.9](artifacts/R149/Compare.html) · [Video sự kiện 4×](artifacts/R149/events-simulation.mp4) · [Log sự kiện](artifacts/R149/events.log) · [Log lệch tuyến GPS](artifacts/R149/reroute.log) · [Unit test](artifacts/R149/navevents.txt) · [Replay](artifacts/R149/replay.txt)

SHA-256 `5F413CC9D915AAB6CCF4EDC510394DCC8B3D798D41A4B2204698F16F2BF0D41B`, 158.939.606 byte. Chữ ký v2 hợp lệ, đã cài trên máy ảo VF7. Không phát hành công khai.

## Dữ liệu HERE đã kiểm tra (javap)

- `Span.getDynamicSpeedInfo().calculateJamFactor()` (0–10), `Span.getTrafficIncidentIndexes()`, `Section.getTrafficIncidents()` (loại, mức độ, mô tả), `Route/Section.getTrafficDelay()`. Đều là dữ liệu chụp lúc tính tuyến.
- **Không có** API làn (Maneuver/Span) trong Explore 4.28.2. Làn luôn ở trạng thái unknown, ứng dụng không hiển thị số làn, không mặc định 1 làn.

## Đã làm

| Hạng mục | Nội dung |
| --- | --- |
| NavEvents (mới) | Lớp Java thuần, thời gian đơn điệu, dùng chung GPS thật và mô phỏng 1×/2×/4×. Cooldown riêng: rẽ 1,5 s và một lần mỗi maneuver (120 m nội đô, 300 m cao tốc), đổi đường 8 s + debounce 1,5 s (tên đầu tiên không báo, nhấp nháy tên bị bỏ), giới hạn tốc độ 2,5 s (bỏ qua giá trị unknown), quá tốc độ 20 s, ùn tắc/sự cố 45 s và một lần mỗi vùng, tính lại tuyến 12 s, đến đích một lần. |
| Traffic Assistance 2.0 | Gộp span có jam ≥ 5 thành vùng (giữ jam cao nhất). Cảnh báo “Giao thông chậm / Ùn tắc / Đường bị chặn phía trước · N m” trong 800 m (cao tốc 2 km). Sự cố HERE có nhãn tiếng Việt theo loại, cảnh báo trong 600 m (1,5 km). Chỉ dùng dữ liệu tuyến HERE, bỏ cảnh báo khi dữ liệu quá 15 phút. Nút chọn tuyến hiện “kẹt +N'” từ `getTrafficDelay`. |
| Flash 2.0 | Sắp rẽ: vệt sáng chạy dọc tuyến từ xe tới khúc rẽ bằng animation native `polylineProgress` của HERE (đục, 1,3 s, tự gỡ). Cách cập nhật `setGeometry` mỗi khung đã thử và không được vẽ trên VF7. Đổi giới hạn: vòng biển sáng hổ phách rồi về đỏ. Đổi đường: thông báo “Đang vào …”. Đi sai tuyến: thông báo + ETA nhấp nháy tới khi HERE trả tuyến. Đến đích: ô hướng dẫn hiện ✓ + thông báo. GPS yếu/khôi phục giữ cơ chế R14.7. Tất cả tôn trọng nút Hiệu ứng/Âm thanh. |

## Kiểm thử trên VF7 (Android 13, SwiftShader)

- PASS 26/26 unit test NavEvents (rẽ, đổi đường, giới hạn, ùn tắc, sự cố, đến đích, hết hạn dữ liệu).
- PASS probe `events` 3/3 trên tuyến HERE thật Lê Thánh Tôn → Chợ Bến Thành 4×: 2 sự kiện rẽ (110–118 m) kèm vệt sáng, đổi đường sang Nam Kỳ Khởi Nghĩa, giới hạn 60 → 50, đến đích. Dữ liệu HERE lúc thử: 0 vùng ùn tắc, 0 sự cố, trễ 12 s, nên đường hiển thị cảnh báo ùn tắc được kiểm bằng **một vùng chèn thử nghiệm trong mô phỏng** (ghi rõ trong log “injected test congestion zone”). Không chèn trong chế độ GPS.
- PASS probe `reroute` 5/5 bằng GPS giả lập: bắt đầu dẫn đường trên tuyến, đi lệch vuông góc ~37 km/h, HERE tính lại tuyến, phản hồi nhận được, giữ tuyến, dừng hoạt ảnh.
- PASS 12/12 GestureProbe touch, Replay Java.
- Hiệu năng A/B xen kẽ 2 vòng: R14.8 15,11 FPS / P95 92,1 ms → R14.9 15,37 FPS / P95 87,9 ms. Không suy giảm (khác biệt trong nhiễu). Baseline là bản R14.8 trước chỉnh độ sáng quầng đèn hậu (chỉ khác hằng số bitmap, không ảnh hưởng FPS).
- NOT TESTED: âm thanh trên loa thật, ùn tắc/sự cố HERE thực tế trên đường (không có lúc thử), điện thoại, xe thật, chạy dài.

## Lưu ý

- `tools/probe.py events|reroute|touch|compare`. Chế độ `reroute` do host đẩy điểm GPS lệch tuyến hướng 311°.
- File ảnh trong thư mục app được ghi đè giữa các chế độ; probe.py chỉ lấy ảnh tương ứng chế độ, nên xóa ảnh không thuộc lượt chạy.
- R15.0 tiếp theo: hoàn thiện UI/UX, đồng bộ, hồi quy toàn bộ, tối ưu tổng thể (MASTER_TASK mục 8, 9, 11).
