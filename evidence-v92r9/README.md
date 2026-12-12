# V92R9 · Intelligent Road Engine · Android 4.7.0 (471)

Bản gốc d68388d được sao lưu ở H:\Projects\R8-local-d68388d-20261213063822. R8-original.apk và R8-source.zip là bản gốc. Thư mục local lưu cả phần sửa tạm sau R8.

## Kiểm thử 13/12/2026

- [So sánh 22 cặp ảnh](compare.html) gồm 4 địa điểm R8 với hai cỡ cảnh, 3 trạng thái bảng, 3 điểm cầu, 6 điểm nút giao, Hàng Xanh và Dân Chủ. Đặt lại camera trên cả hai APK, so khớp tọa độ, zoom, pitch, bearing và padding theo r8ref.json và r9.json. Bộ 20 ảnh cũ có bốn ảnh R7, các khung động không lưu đủ thông số. Đây là bộ tái dựng có cùng tham số giữa hai lượt mới, không khẳng định trùng từng pixel với bộ cũ. Xe trong ảnh tĩnh đặt theo tọa độ HERE gốc, có chỗ khác tim tuyến đã khớp. Xem [video ADB](r9.mp4) để đánh giá chuyển động thực.
- PASS build offline, ký v2, cài AVD API 33, thử bằng WebView và node test-reality.cjs. Mô phỏng 1×, 2×, 4× trên phản hồi HERE đã lưu. [FPS](r9.csv) 14,5–23,7 khi đo. Chưa đạt 30, chưa đo OPPO.
- PASS có giới hạn. Phép hợp đa giác mặt đường chạy trong worker bằng Clipper 6.4.2, giấy phép Boost và ghi công trong www/lib/clipper.js. Phép hợp float ban đầu lỗi đồng tuyến, sau thay thế kiểm tra trạng thái merged ở 6 vùng, giao lộ ít vạch cắt chéo hơn. Đường thiếu số làn chỉ vẽ biên, bề rộng có thể ước lượng. Còn khoảng hở nét, nhánh chéo ở chỗ nhập và độ lệch cục bộ. Chưa xác nhận mọi vòng xoay hoặc dữ liệu toàn quốc. Ngoài vùng lưu sử dụng tile transportation khi khả dụng.
- Bảng màu theo chỉ số thẻ, nâng lớp đang chọn, dùng xanh khi dẫn đường Reality. Đã kiểm tra ba lựa chọn trên bản phát triển trước khi đóng gói. Chưa kiểm toàn bộ HERE Native.
- 2.424 way OSM, 2.384 đường mặt đất và cầu, 549 có số làn. Bổ sung Hàng Xanh, Công trường Dân Chủ từ API map ngày 13/12. Dữ liệu © OpenStreetMap contributors, [ODbL 1.0](https://www.openstreetmap.org/copyright). Cảnh quan và cao độ minh họa. R9 chưa triển khai hầm. Không dùng geometry ước lượng để sinh lệnh dẫn đường.
