# EVCarHUD R31.0 · A/B/C trong menu chính + audit làn/offline

16/12/2026 · Issue #8 (R31–R34) · Auto Runner V1.1 (Claude) · `chatgpt/v92r14-7-premium-reality-2` · nền R30.0 `cf0db67` (build 501)

[APK debug 4.29.0 (502)](artifacts/HERE-R31.0-502-test.apk) · [9 cặp ảnh Lab R30 → R31](artifacts/R31/Compare.html) · [Audit làn/offline](docs/R31_LANE_OFFLINE_AUDIT.md) · [Ảnh bài thử A/B/C](artifacts/R31/abc/)

SHA-256 `591B21265CE543E3FD0277F378A5A857BB2AB9D07A8B9EDE75814B69D821EB7F`, 183.105.046 byte. Chữ ký v2 hợp lệ (apksigner 36.0.0). Chỉ thử trên emulator VF7, **điện thoại thật NOT TESTED**.

## Thay đổi

- **Menu cài đặt của `Drive` thêm "So sánh 3D · A/B/C"**:
  - Mở `Lab3D` trong cùng task. Nút **"← Lái xe"** đóng Lab, quay về `Drive`, tuyến xem trước vẫn còn.
  - Lab nhận **đúng đối tượng `Route` HERE đang chọn** (cùng tiến trình), không tính lại. Lượt thử đầu tính lại thì HERE trả tuyến khác (721 m so với 675 m), nên đã sửa.
  - Đang mô phỏng thì Lab nhận cả vị trí và tốc độ replay, đồng thời tạm dừng mô phỏng ở Drive.
  - Nhận thêm cự ly camera, ngày/đêm, traffic. Chế độ chọn lần trước được nhớ.
  - Chưa chọn tuyến thì Lab dùng tuyến thí điểm Nguyễn Hữu Cảnh → Vũ Tông Phan.
- **Tên ba chế độ hiển thị rõ** trên nút (độ rộng cố định, không bị cắt) và tiêu đề:
  - **A · HERE native**
  - **B · HERE + Filament**
  - **C · Lane DEMO**

  Tiêu đề luôn có "MÔ PHỎNG", dòng phụ giải thích từng chế độ. C có băng đỏ "DEMO · C là làn tổng hợp 3,5 m, KHÔNG phải dữ liệu thật · Chỉ mô phỏng, không dùng để dẫn đường". Lab không bao giờ dẫn đường GPS thật.
- Thanh điều khiển Lab chia hai hàng (chế độ, điều khiển) cho vừa màn hình điện thoại ngang. Icon launcher "EVCarHUD Lab 3D" giữ nguyên; mở từ icon đó thì nút ghi "← Thoát".
- Làn DEMO của C sáng và rộng hơn (0,15 → 0,22 m vạch đứt, viền 0,26 m) theo góp ý "lane chưa rõ". Vẫn là bố cục tổng hợp, có nhãn.
- Filament chỉ vẽ lại khi camera HERE hoặc xe đổi. Replay tạm dừng thì GPU nghỉ. Trên emulator tự bật chờ GPU (lỗi bỏ khung VF7 từ R27), tắt bằng extra `nosync`.
- Log thời gian huỷ Lab (`destroy totalMs`).
- Probe mới `python tools/probe.py abc <dir> <p>`: instrumentation bấm thật menu → A → B → C → "← Lái xe", chụp 6 ảnh. `tools/abc.py` là bản bấm qua uiautomator (dự phòng, chạy không ổn định khi VF7 chậm). `tools/pairs_html.py` dựng trang so sánh từ cặp ảnh bất kỳ.

## R31 P0 · làn 3D theo mét: BLOCKER, có bằng chứng

Kiểm trực tiếp trên AAR HERE Explore 4.28.2 (`javap`, chi tiết ở `docs/R31_LANE_OFFLINE_AUDIT.md`):

- `Span` và `Maneuver` không có số làn, bề rộng hay vạch.
- Không có lớp `Lane*`/`JunctionView` nào.
- Không có `MapDownloader`, `OfflineSearchEngine`, `OfflineRoutingEngine`.

Kết luận:
- Mesh làn đã xác thực cho Nguyễn Hữu Cảnh – Vũ Tông Phan **không làm được hợp lệ**.
- Không giả định số làn/bề rộng, không ghép OSM.
- Mở lại khi có HERE Navigate/HD Live Map kèm giấy phép, hoặc nguồn làn đo được qua `Lanes.Source`.

## Kiểm thử VF7 (emulator 2560×1600, `-gpu host`)

| Hạng mục | Kết quả |
|---|---|
| `probe.py abc` (bản cuối) | **PASS**: mục menu trong màn hình; Lab mở; cùng tuyến Drive 675/675 m; nút "← Lái xe"; 3 tên đầy đủ, không bị cắt; tiêu đề đúng từng chế độ; DEMO chỉ ở C; Filament vẽ ở B và C; cùng vị trí replay A/B/C; quay về Drive còn tuyến; huỷ Lab 19 ms |
| `tools/abc.py` (uiautomator, bản giữa phiên) | 18/18 PASS một lượt. Các lượt sau hỏng do uiautomator/hiển thị VF7 treo, không phải lỗi app |
| touch, events | PASS |
| Unit test Java (12 bộ) | ALL PASS |
| Cặp ảnh Lab R30 → R31 | 9 cặp (A/B/C × ngày 500 m, ngày 1.900 m, đêm 500 m) |
| Chữ ký v2 | PASS |
| Điện thoại thật, FPS/nhiệt OPPO | NOT TESTED |

## Ghi chú trung thực

- Có một lượt quay lại bị ANR 5,5 s khi VF7 đã suy giảm GPU. Sau khi khởi động lại emulator, huỷ Lab còn 19 ms. Trên điện thoại chưa đo.
- VF7 treo hiển thị hai lần trong phiên (screencap/uiautomator không trả về, Pixel Launcher ANR). Đã khởi động lại emulator đúng tham số cũ (`-no-window -no-snapshot -no-audio -gpu host`).
- Nhà HERE vẫn không che được lớp Filament (không có depth). Promote hybrid cần chủ dự án duyệt bằng mắt trên điện thoại.

## Việc tiếp theo

- R32: quản lý bản đồ offline ở mức Explore cho phép (cache, chế độ chỉ-offline, xóa, trạng thái mạng). Tải vùng/tỉnh: BLOCKER.
- R33: mũi tên rẽ vừa phải, giảm nhà che đường, trời ≤ 25%, tuyến cyan, xe theo mét.
- R34: khởi động không mạng/GPS, không khóa UI chờ fix, vị trí cuối có tuổi dữ liệu.
