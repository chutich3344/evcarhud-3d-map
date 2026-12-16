# EVCarHUD R32.0 · Quản lý bản đồ offline trong giới hạn HERE Explore

16/12/2026 · Issue #8 (R31–R34) · Auto Runner V1.1 (Claude) · `chatgpt/v92r14-7-premium-reality-2` · nền R31.0 `eedc462`

[APK debug 4.30.0 (503)](artifacts/HERE-R32.0-503-test.apk) · [Cặp ảnh R31 → R32](artifacts/R32/Compare.html) · [Audit SDK](docs/R31_LANE_OFFLINE_AUDIT.md)

SHA-256 `14FB69C2847A7B3BAF931063112C0123005629407E4517172C9F98D511DD9025`, 183.113.171 byte. Chữ ký v2 hợp lệ. Chỉ thử trên emulator VF7, **điện thoại thật NOT TESTED**.

## Audit (tóm tắt, chi tiết ở `docs/R31_LANE_OFFLINE_AUDIT.md`)

HERE SDK Explore 4.28.2 (AAR trong repo) **không có**:
- `MapDownloader`/`Region`/`MapUpdater`: tải và cập nhật vùng/tỉnh
- `OfflineSearchEngine`, `OfflineRoutingEngine`
- `RoutePrefetcher`

Vì vậy các mục sau **BLOCKER SDK/giấy phép**: quản lý vùng/tỉnh VN, tiến độ tải, Wi-Fi-only cho tải vùng, cập nhật/xóa từng vùng, tìm kiếm và định tuyến offline. Cần HERE Navigate kèm giấy phép. Không mua credits, không dựng danh sách vùng giả.

Topology giao lộ, vạch liền/đứt, dải phân cách, làn rẽ (phần R32 của Issue #8): không có dữ liệu xác thực trong Explore tại VN (`Span`/`Maneuver` không có trường làn/vạch) → BLOCKER, không vẽ.

Explore **có**: cache tile online (mặc định `<cache app>/v1`, giới hạn 256 MB) và `SDKNativeEngine.setOfflineMode`.

## Thay đổi

- Menu thêm **"Bản đồ offline"**, mở bảng:
  - dung lượng đã lưu, đo từ thư mục cache HERE thật (VF7: 12,7 MB / giới hạn 256 MB);
  - trạng thái mạng và chế độ hiện tại;
  - câu nói rõ blocker của Explore;
  - **"Chỉ dùng bản đồ đã lưu"**: bật `setOfflineMode(true)`, nhớ qua lần mở lại;
  - **"Xóa bản đồ đã lưu"**: xóa ở lần mở app kế tiếp, trước khi HERE mở cache. Lúc HERE đang chạy thì không xóa, để tránh hỏng cache.
- **Chip trạng thái** góc trên phải:
  - "OFFLINE · chỉ bản đồ đã lưu" khi bật chế độ chỉ-offline;
  - "Mất mạng · bản đồ đã lưu, không traffic" khi mất mạng thật;
  - ẩn khi online.

  Chip cập nhật qua `ConnectivityManager` callback. Không giả traffic live.
- Ở chế độ chỉ-offline, `offline()` trả về true: không gọi định tuyến online, thẻ ghi "Bản đồ đã lưu · không định tuyến offline" và có nút "Thử lại".
- Probe mới `python tools/probe.py offline <dir> <p>`:
  - bảng offline, chế độ chỉ-cache, ngắt mạng thật (`svc wifi/data`), có mạng lại, yêu cầu xóa;
  - sau đó mở lại app và kiểm tra cache đã xóa, app khởi động online;
  - luôn khôi phục mạng và tắt chỉ-offline khi kết thúc.

## Kiểm thử VF7

| Hạng mục | Kết quả |
|---|---|
| `probe.py offline` | **PASS**: menu, bảng hiện 12,7 MB / 256 MB và blocker; chỉ-offline bật `isOfflineMode`, chip OFFLINE, không gọi định tuyến online, có Thử lại; tắt lại thì online, chip ẩn; mất mạng thật thì chip "Mất mạng", có mạng lại thì ẩn; xóa khi mở lại: 13.285.760 byte, 58 file; mở lại ở chế độ online |
| abc (A/B/C), touch, events | PASS (cả ba) |
| Unit test Java | ALL PASS (không đổi lớp thuần) |
| Chữ ký v2 | PASS |
| Điện thoại thật, Wi-Fi/4G thật, FPS/nhiệt OPPO | NOT TESTED |

## Ghi chú trung thực

- "Offline" ở đây chỉ là các vùng đã xem khi có mạng (cache tự động của HERE). Không tải trước được vùng/tỉnh với Explore.
- Không có API xem cache có trùng vùng đang xem hay không. Cache miss sẽ hiện nền trống. App báo rõ là đang offline nhưng không tự phát hiện được từng tile thiếu.
