# R31 · Audit làn 3D theo mét, offline map và A/B/C trong app

16/12/2026 · Issue #8 (R31–R34) · Auto Runner V1.1 (Claude) · nền R30.0 `cf0db67` (build 501)

Kiểm tra trực tiếp trên `android/app/libs/heresdk-explore-android-4.28.2.0.362203.aar` (`javap` trên `classes.jar`), không dựa vào tài liệu marketing.

## 1. Làn và mặt đường theo mét (R31 P0)

| Cần cho mesh làn thật | Có trong HERE Explore 4.28.2? | Bằng chứng |
|---|---|---|
| Số làn, bề rộng làn | **Không** | `Span` chỉ có tên đường, số hiệu, FRC, giới hạn tốc độ, `StreetAttributes`, `AccessAttributes`, traffic động. Không có trường làn/bề rộng |
| Lane assistance theo chỉ dẫn | **Không** | `Maneuver` không có `getLanes`. Không có lớp `Lane*`, `LaneAssistance`, `JunctionView` nào trong AAR (chỉ có enum `LayerConfiguration.Feature.JUNCTION_VIEW_*` dùng chung cho mọi edition) |
| Vạch liền/đứt, dải phân cách, đảo giao thông | **Không** | Không có API hình học vạch. Audit R19: polygon mặt đường chỉ có ở Nhật |
| Topology giao lộ | Một phần | Chỉ có tọa độ maneuver, góc rẽ (`getTurnAngleInDegrees`), tên giao lộ. Không có hình học nhánh/làn rẽ |
| Tim tuyến HERE | Có | `Route.getGeometry()`. Lab B/C dựng dải tuyến 3 m trên đúng tim này (sai lệch camera trung vị 0,0–0,1 px, R27) |

**Kết luận R31 P0:** mesh mặt đường/làn theo mét đã xác thực cho Nguyễn Hữu Cảnh → Vũ Tông Phan **BLOCKER dữ liệu + SDK**. Không giả định số làn/bề rộng. Không dùng OSM để ghép, không lặp lỗi lệch HERE/OSM. Chế độ C giữ làn 3,5 m tổng hợp, ghi rõ **DEMO**, chỉ trong mô phỏng Lab.

Mở lại khi có một trong:
1. HERE SDK Navigate (có lane assistance) hoặc HD Live Map, kèm giấy phép. Không mua credits.
2. Nguồn làn đo được (ví dụ ghi hình LANE AI) đưa vào qua `Lanes.Source`.

## 2. Offline map (chuẩn bị cho R32/R33)

| Chức năng | HERE Explore 4.28.2 | Ghi chú |
|---|---|---|
| Tải vùng/tỉnh (`MapDownloader`, `Region`, `MapUpdater`) | **Không có lớp** | Đây là chức năng Navigate |
| Tìm kiếm offline (`OfflineSearchEngine`) | **Không có lớp** | |
| Định tuyến offline (`OfflineRoutingEngine`) | **Không có lớp** | |
| Prefetch dọc tuyến (`RoutePrefetcher`) | **Không có lớp** | |
| Cache bản đồ online | Có | `SDKOptions.cachePath`, `cacheSizeInBytes`, `autoUpdateOfOnlineCache` |
| Chế độ offline | Có | `SDKNativeEngine.setOfflineMode(boolean)`: chỉ dùng dữ liệu đã có trong cache |

Hệ quả: quản lý vùng/tỉnh VN, tiến độ tải, cập nhật/xóa từng vùng, tìm kiếm và định tuyến offline đều **BLOCKER SDK/giấy phép** với Explore. Phần làm được hợp lệ: hiển thị dung lượng cache, giới hạn cache, xóa cache, bật/tắt chế độ offline (chỉ dùng cache), cảnh báo rõ khi thiếu dữ liệu. Không dựng "vùng tải" giả.

## 3. A/B/C trong app chính (R31, đã làm)

- Menu cài đặt của `Drive` thêm mục **"So sánh 3D · A/B/C"**. Mở `Lab3D` trong cùng task, nút **"← Lái xe"** quay về `Drive`, tuyến xem trước vẫn còn.
- Truyền **đúng đối tượng `Route` HERE đang chọn** (cùng tiến trình), không tính lại. Lần đầu tính lại thì HERE trả tuyến khác (721 m so với 675 m), nên đã đổi sang truyền thẳng.
- Không có tuyến thì Lab dùng tuyến thí điểm Nguyễn Hữu Cảnh → Vũ Tông Phan.
- Tên ba chế độ hiện trên nút và tiêu đề: **A · HERE native**, **B · HERE + Filament**, **C · Lane DEMO**. Tiêu đề luôn ghi "MÔ PHỎNG". C có băng đỏ "DEMO · … KHÔNG phải dữ liệu thật · Chỉ mô phỏng, không dùng để dẫn đường".
- A/B/C đổi tại chỗ: cùng tuyến, cùng vị trí replay, cùng camera HERE.
- Icon launcher "EVCarHUD Lab 3D" giữ nguyên (nút ghi "← Thoát" khi mở từ icon đó).
- Lab chỉ vẽ Filament khi camera/xe đổi: tạm dừng thì GPU nghỉ. Trên emulator tự bật chờ GPU (`sync`) vì lỗi bỏ khung của VF7.

## 4. Giới hạn đã biết (không che giấu)

- HERE không cấp depth buffer: nhà HERE không che được lớp Filament (B/C). Đây là giới hạn ghép renderer, không sửa bằng mỹ thuật.
- VF7 emulator ở phiên này nhiều lần treo hiển thị (screencap/uiautomator không trả về, launcher ANR). Số đo hiệu năng không đại diện cho điện thoại.
- Điện thoại thật (OPPO): NOT TESTED.
