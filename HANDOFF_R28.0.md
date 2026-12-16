# EVCarHUD R28.0 · Vòng đời điểm đến + cầu/hầm theo dữ liệu HERE

16/12/2026 · Issue #7 (R27–R30) · Auto Runner V1.1 (Claude) · `chatgpt/v92r14-7-premium-reality-2` · nền R27.0 `717b783`

[APK debug 4.26.0 (499)](artifacts/HERE-R28.0-499-test.apk) · [8 cặp ảnh + vòng đời đích](artifacts/R28/Compare.html) · [Audit Lab 3D](docs/R27_3D_LAB_AUDIT.md)

SHA-256 `1DE523871C3670888103FC2943BFEB2EDA35AFAA7F34F4C36F3790D770C1A74A`, 182.989.207 byte. Chữ ký v2 hợp lệ. Chỉ thử trên emulator VF7, **điện thoại thật NOT TESTED**.

## 1. Có dữ liệu → đã làm

- **Vòng đời điểm đến trong app lái xe** (mã `Drive` giữ nguyên từ R27, bổ sung kiểm thử). Bài thử `dest` đi qua `select()`, đúng đường chạm kết quả tìm kiếm: lưu lịch sử, đặt ghim, tính tuyến HERE. Tiếp theo là xem trước, dẫn đường 3D, 2D, 16× tới 260 m cuối, 3D gần đích, đến đích, giữ ghim, Hủy gỡ ghim. Bộ thử trả lại điểm đến đã lưu sau khi chạy, để `compare`/`reroute` không bị đổi điểm xuất phát.
- **Không chồng HUD:** trong lượt 16×, lấy 174 mẫu. 25 mẫu có ghim trên màn hình, 0 mẫu ghim (chân và đầu ghim) nằm dưới thẻ chỉ dẫn, panel chuyến đi, đồng hồ tốc độ hay thông báo.
- **Tính lại tuyến giữ ghim:** bài thử `reroute` lệch tuyến GPS → HERE tính lại → ghim vẫn đúng điểm đến.
- **Lab B/C: cầu và hầm từ `Span.getStreetAttributes()`** (cùng quy tắc R20: gộp span cách nhau ≤ 15 m, bỏ đoạn < 25 m). Trên cầu, dải tuyến đổi thành mặt bê tông 3,6 m có hai vạch biên. Trong hầm, không vẽ mặt đường, chỉ vẽ vạch cyan đứt để báo tuyến đi bên dưới. Tuyến thí điểm có cầu Sài Gòn 1.988–3.018 m. Tuyến Q1 → (10.7662,106.7195) có hầm 2.577–2.731 m và 2 cầu.

## 2. Không có dữ liệu → BLOCKER, không làm giả

Bề rộng đường thật, số làn, dải phân cách, vạch qua đường, hình học giao lộ, cao độ cầu dùng để vẽ. HERE SDK Explore tại VN chỉ cung cấp tim đường + thuộc tính (audit R19, R23, R27). Đỉnh tuyến HERE có altitude (tối đa 15–27 m), nhưng bản đồ HERE vẽ phẳng. Nâng lớp Filament theo altitude sẽ lệch khỏi đường HERE, nên giữ cao độ 0. Muốn có các lớp này cần nguồn dữ liệu khác (HD map trả phí hoặc ghi LANE AI thật). Chủ dự án phải quyết định, Agent không mua hay đăng ký.

## 3. Kiểm thử trên VF7

| Hạng mục | Kết quả |
|---|---|
| `dest` qua select(), 16×, HUD 0/25, đến đích, hủy | PASS 11/11 |
| `reroute` + giữ ghim | PASS 6/6 |
| Lab cầu/hầm từ span HERE (2 tuyến) | PASS, log `structures bridge=1988-3018`, `tunnel=2577-2731` |
| Cặp ảnh R27 → R28 Lab B/C (4 cảnh × 2 chế độ) | 8 cặp |
| Hồi quy events/touch/GPS | Không chạy lại: mã `Drive` không đổi so với R27 (đã PASS ở R27) |
| Unit test Java | Không đổi, 207/207 PASS ở R27 |
| Điện thoại, FPS OPPO, nhiệt | NOT TESTED |

## 4. Tiếp theo

R29 (Lab ánh sáng/vật liệu, trời ≤ 25%, ngày/đêm, cyan khác traffic), R30 (`ReplayClock` 1–16× vào app lái xe, đo FPS/P5/P95/CPU/RAM). Runner phụ trách push và phát hành.
