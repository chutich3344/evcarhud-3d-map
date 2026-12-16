# EVCarHUD R34.0 · Khởi động không Internet/GPS, vị trí cuối có tuổi dữ liệu, mô phỏng độc lập GPS

16/12/2026 · Issue #8 (R31–R34) · Auto Runner V1.1 (Claude) · `chatgpt/v92r14-7-premium-reality-2` · nền R33.0 `94650e5`

[APK debug 4.32.0 (505)](artifacts/HERE-R34.0-505-test.apk) · [Khởi động lạnh R33 → R34](artifacts/R34/Cold.html) · [11 cặp cảnh cố định](artifacts/R34/Compare.html) · [Video menu → A/B/C → quay lại](artifacts/R34/abc-menu-A-B-C.mp4) · [Ảnh probe cold](artifacts/R34/cold/)

SHA-256 `0DD033E8ED472B110B7C1734070982A1BD6A0B12CAE516C2EC0BCE5D453128A1`, 183.120.603 byte. Chữ ký v2 hợp lệ. Chỉ thử trên emulator VF7, **điện thoại thật NOT TESTED**.

## Thay đổi

- **Không khóa UI chờ fix.** Màn hình chờ chỉ che lúc tải scene HERE lần đầu. Sau 2,5 s mà chưa có fix, bản đồ tự mở:
  - từ cache khi không có mạng;
  - tại **vị trí cuối**, là vị trí tốt gần nhất của app (lưu tối đa mỗi 15 s, giữ qua khởi động lại tiến trình) hoặc vị trí cuối của hệ thống (GPS/network/fused), lấy cái mới hơn.

  Mở lại app (onResume) hay Hủy tuyến không còn kéo màn chờ về.
- **Chip "Chưa có GPS · vị trí cuối N phút trước"**, cập nhật mỗi giây, ẩn ngay khi có fix mới. Không vẽ xe ở vị trí cũ. Vị trí cuối **không bao giờ đưa vào `Track`**, thuật toán GPS và lọc fix không đổi.
- Nút "Về xe" khi chưa có GPS: về vị trí cuối (có thông báo), không giả xe.
- **Xem tuyến và mô phỏng không cần GPS:**
  - chọn điểm đến khi chưa có fix thì HERE tính tuyến từ vị trí cuối, kèm thông báo "chỉ để xem và mô phỏng";
  - replay 1–16× chạy bình thường;
  - "Bắt đầu" (dẫn đường thật) vẫn bắt buộc có fix mới.
- **Kết nối lại:**
  - định tuyến lỗi khi đang có mạng thì tự thử lại một lần sau 3 s;
  - mạng quay lại mà đang có tuyến xem trước bị lỗi thì tự thử lại sau 1,5 s;
  - nút "Thử lại" vẫn còn.

  Probe `resilience` sửa theo hành vi này: chấp nhận thử lại tự động hoặc bằng tay, vẫn yêu cầu đúng một lần gọi.
- Đã có từ trước, kiểm lại ở R34: cầu/hầm (R20), mất mạng, nhiệt (R26), chip offline/cache (R32).
- Probe mới `python tools/probe.py cold <dir> <p>`:
  - lưu một fix, tắt provider GPS giả và `svc wifi/data`, khởi động lại tiến trình;
  - kiểm tra mở bản đồ, chip, zoom, về vị trí cuối;
  - bật mạng, xem tuyến, xác nhận "Bắt đầu" bị từ chối, mô phỏng 16×, Hủy;
  - luôn khôi phục GPS và mạng.
- Probe `view` thêm kiểm tra "Cỡ xe · theo mét" của R33.

## Kiểm thử VF7 (`-gpu host`)

| Hạng mục | Kết quả |
|---|---|
| `cold` | **PASS**: bản đồ mở 3,6 s sau khi tạo Activity, không GPS, không mạng; chip "vị trí cuối vừa xong" + "Mất mạng"; không vẽ xe; zoom 1800 → 900 m; về vị trí cuối lệch 0 m; có mạng lại thì có tuyến HERE 675 m không cần GPS; "Bắt đầu" bị từ chối; 16× tới đích; Hủy vẫn giữ bản đồ |
| R33 cùng điều kiện | Sau 12 s vẫn kẹt màn "Chạm để bật GPS" (ảnh Cold.html) |
| Cache miss khi offline | Vùng chưa lưu hiện nền trống (ảnh `cold-open`), không vẽ thay |
| `view` (R33 xe theo mét) | PASS: oversize 1,00 (39 px, 20,6 px/m); trời 18,7–18,9% |
| resilience, offline, abc, touch, events | PASS |
| Unit test Java (12 bộ) | ALL PASS |
| FPS `compare` | 39,69 (trần 40). CPU 8,5 s 4.041 ms; chính APK R33 đo lại cùng phiên ra 4.385 ms (lần trước 2.296 ms), nên đây là dao động của emulator, không phải hồi quy |
| Chữ ký v2 | PASS |
| Điện thoại thật: GPS ngoài trời, hầm thật, 4G/Wi-Fi, FPS/nhiệt OPPO | NOT TESTED |

Thử lại tự động khi có mạng lại: lượt `cold` cuối thành công ngay lần đầu nên chưa đi qua nhánh này. Probe `resilience` đi qua nhánh "mạng quay lại".

## Tổng kết Issue #8 (R31–R34) trên emulator

| Bản | Nội dung | Trạng thái |
|---|---|---|
| R31.0 `eedc462` | A/B/C trong menu chính, cùng `Route` HERE, nút quay lại, nhãn DEMO; audit SDK | Emulator PASS |
| R32.0 `09c6226` | Bản đồ offline trong giới hạn Explore (cache, chỉ-offline, xóa, chip) | Emulator PASS |
| R33.0 `94650e5` | Mũi tên nhỏ hơn, trời 18%, ít che đường hơn, xe theo mét | Emulator PASS |
| R34.0 | Khởi động không mạng/GPS, vị trí cuối có tuổi, mô phỏng độc lập GPS, tự thử lại | Emulator PASS |

**BLOCKER, có bằng chứng (`docs/R31_LANE_OFFLINE_AUDIT.md`):**
- mesh làn/mặt đường theo mét;
- vạch liền/đứt, dải phân cách, làn rẽ, topology giao lộ;
- tải vùng/tỉnh, tìm kiếm và định tuyến offline.

Cả ba cần HERE Navigate/HD Live Map kèm giấy phép, hoặc nguồn làn đo được. Không mua credits, không làm giả.

**Chờ chủ dự án:**
- duyệt A/B/C bằng mắt trên điện thoại trước khi promote hybrid (nhà HERE không che được lớp Filament);
- đo FPS/nhiệt trên OPPO;
- quyết định giấy phép HERE Navigate nếu cần làn thật hoặc offline thật.
