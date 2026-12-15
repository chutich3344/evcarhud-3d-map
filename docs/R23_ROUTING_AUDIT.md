# R23 · Audit định tuyến Vũ Tông Phan → Pearl Plaza và khả thi Hybrid Road Reality V2

15/12/2026 · Claude Code (Auto Runner, Issue #5) · Công cụ: `tools/route_audit.py` (HERE Routing v8 + Geocoding/Search v1, khóa REST cục bộ, không in khóa). Kết quả thô: `artifacts/R23/route-audit.txt`.

HERE SDK Explore 4.28.2 tính tuyến online qua cùng dịch vụ HERE Routing v8, nên truy vấn REST với `transportMode=car`, `alternatives=2` tái hiện đúng hành vi app (app: FASTEST, 3 tuyến, tiếng Việt). Mỗi truy vấn chạy hai lần: có traffic (`departureTime` mặc định) và không traffic (`departureTime=any`); kết quả tuyến giống nhau, chỉ khác thời gian → **traffic không phải nguyên nhân**.

## 1. Đường Vũ Tông Phan trong dữ liệu HERE

- Geocode: "Đường Vũ Tông Phan, An Phú, Thủ Đức", khung 10.79358–10.79986 N, 106.73721–106.74962 E (chạy chéo ĐB–TN).
- Reverse geocode lưới 9×7 điểm: tên Vũ Tông Phan có ở cả đầu TN (10.7936, 106.7372) lẫn đầu ĐB → **dữ liệu địa chỉ** HERE biết toàn tuyến.
- **Đồ thị định tuyến** HERE: Vũ Tông Phan chỉ đi được từ Nguyễn Hoàng (10.79851, 106.74458) tới điểm cụt (10.79597, 106.73995), dài ~590 m. Đoạn ~370 m tiếp theo về phía TN tới (10.7937, 106.7373) **không có cạnh** trong đồ thị:

| Truy vấn (2 điểm cùng trên Vũ Tông Phan, cách ~370 m) | Kết quả HERE |
| --- | --- |
| car, cả hai chiều | 1.117 m, vòng Trần Lựu (751 m) + đường không tên |
| scooter | 1.026 m, vòng Trần Lựu |
| pedestrian | 954–956 m, vòng Trần Lựu |

Ngay cả người đi bộ cũng phải vòng → không phải cấm ô tô, một chiều hay hạn chế quyền lưu thông; **đoạn nối chưa có trong graph HERE** (dữ liệu chưa cập nhật so với thực tế chủ dự án xác nhận).

## 2. Hệ quả cho tuyến tới Pearl Plaza

| Điểm xuất phát | Bám đường HERE | Tuyến nhanh nhất HERE |
| --- | --- | --- |
| Đầu ĐB Vũ Tông Phan (10.7983, 106.74416) | 0 m | 3,9 km: Vũ Tông Phan → Nguyễn Hoàng → Xa Lộ Hà Nội → Cầu Sài Gòn → Điện Biên Phủ. Hợp lý. |
| Trong đoạn thiếu (10.7945, 106.7382) | 35 m, sang đường không tên | 3,7 km qua **Hẻm 83/52/A/81/35/21/12 Đường Số 3** → Trần Não. Đây là "vòng qua đường nhánh". |
| Trong đoạn thiếu (10.7950, 106.7388) | 14 m | tương tự, qua hẻm Đường Số 3 |

Phụ: nếu chọn POI cửa hàng "Andrew Christian Pearl Plaza" (geocode 10.79993, 106.71634) thì điểm đến bám vào **Cầu Văn Thánh 1** (chiều ngược) → quay đầu ở ngã tư Hàng Xanh, 5,3 km thay vì 3,9 km. App đã dùng điểm tiếp cận `access` của HERE Discover ("Pearl Plaza" → 10.80001, 106.71808, 3,9 km), nên kết quả tìm kiếm chính không bị lỗi này.

## 3. Kết luận và việc đã làm

- **Nguyên nhân:** thiếu đoạn nối Vũ Tông Phan trong graph HERE (dữ liệu), không phải traffic, chiều đường hay app. Không ép tuyến, không sửa graph, không trộn graph nguồn khác.
- **Việc của chủ dự án (cần tài khoản):** gửi báo lỗi bản đồ cho HERE (HERE WeGo "Report map issue" hoặc HERE Map Feedback) cho đoạn (10.79597, 106.73995) → (10.7937, 106.7373). Theo dõi bằng `python tools/route_audit.py route 10.79597,106.73995 10.7937,106.7373`: khi HERE cập nhật, tuyến sẽ còn ~370 m thay vì ~1,1 km.
- **App R23 (dữ liệu thật của chính tuyến HERE):**
  - Thẻ chọn tuyến: đường chính ("qua Cầu Sài Gòn") và quãng hẻm ("hẻm 0.4 km") từ `Span.getStreetNames()`/`getFunctionalRoadClass()` → người lái thấy ngay tuyến nào đi hẻm và tự chọn tuyến khác.
  - Khi điểm xuất phát bị HERE kéo > 25 m tới đường gần nhất (`RoutePlace.originalCoordinates` vs `mapMatchedCoordinates`): thông báo "Vị trí cách đường HERE gần nhất N m · đường mới có thể chưa có trong dữ liệu HERE".
  - `RouteAudit` (Java thuần) + `tests/pure/RouteAuditTest.java` dùng số liệu thật ở trên.

## 4. Hybrid Road Reality V2 / Geometry Fusion Engine — khả thi

| Câu hỏi | Kết quả |
| --- | --- |
| Geometry đường hợp lệ từ HERE Explore 4.28.2 | Chỉ tim đường (polyline tuyến, tile vector `roads` dạng line). Không bề rộng, số làn, vạch, dải phân cách, cao độ (xem `docs/R19_ROAD_REALITY_AUDIT.md`). |
| HERE Navigate | Có lane assistance/`SegmentDataLoader` nhưng là SDK/giấy phép khác; không có trong repo, không được nâng cấp tài khoản → chủ dự án quyết định. |
| OSM bổ sung | AGENTS.md cấm đưa OSM/MapLibre/OSRM trở lại. Ngoài ra ODbL yêu cầu share-alike cho cơ sở dữ liệu dẫn xuất, và điều khoản HERE hạn chế kết hợp nội dung HERE với dữ liệu bản đồ khác → không trộn khi chưa có ý kiến pháp lý. Không tải dữ liệu OSM. |
| Mesh theo mét thực | Cần bề rộng/làn thật. Dựng từ tim đường = bịa bề rộng → vi phạm "không bịa số làn/vạch". |
| Đồng bộ camera/depth với HERE renderer | R16 đã chứng minh: HERE MapView không cấp ma trận camera/depth cho renderer ngoài; overlay Filament không che khuất đúng bởi nhà HERE → lặp lỗi lệch R8–R12. |

**BLOCKER dữ liệu + SDK:** Geometry Fusion Engine/mesh mặt đường thật trên Nguyễn Hữu Cảnh và Vũ Tông Phan không làm được hợp lệ với HERE Explore tại VN. Giữ HERE native (fallback là chế độ duy nhất). Không thêm feature flag rỗng. Mở lại khi có (a) giấy phép HERE Navigate/HD Live Map, hoặc (b) nguồn làn đo được qua `Lanes.Source`.
