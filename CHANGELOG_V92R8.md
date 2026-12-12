# EVCarHUD 3D MAP · V92R8 (4.6.9)

Bản debug Android 469, phát triển từ thư mục làm việc V92R7 (4.6.8). Nhánh `chatgpt/v92r8-amap-reality`. Commit cha chỉ chứa giao diện v4.5.1 nên diff bao gồm cả phần web R7 chưa commit.

## Reality 3D

- Giữ hai chế độ HERE Native và Reality. Các thay đổi về hình học, xe và phối cảnh áp dụng cho Reality. Dùng MapLibre GL JS và Three.js trong thư mục web. Style, tile nền và dịch vụ tìm đường vẫn cần mạng.
- Dựng mặt đường bằng các dải đa giác với độ rộng theo mét, vạch mép, vạch đứt và vạch giữa. Ngắt nét ở nút giao chung, giới hạn độ vát ở khúc cong. Vạch có số làn ước lượng hiển thị mờ hơn. Tất cả chỉ để minh họa, không dùng làm lệnh chuyển làn.
- Dùng dữ liệu cục bộ ưu tiên tại khu vực khảo sát và lớp transportation của vector tile ở ngoài vùng. Loại truy vấn Overpass định kỳ. Lập chỉ mục đoạn đường để loại cây gần mặt đường.
- Đối chiếu hướng, tên, tầng, khoảng cách và độ mơ hồ khi chiếu tuyến. Riêng cầu Sài Gòn xét cả chuỗi điểm trên cùng nhánh cầu có tên. Tuyến gốc vẫn dùng để tính tiến độ và điều hướng. Bổ sung mũi tên trắng và đồng bộ tuyến khi mô phỏng.
- SUV trắng dựng bằng bề mặt cong, kính tối, bánh và mâm, dải đèn hậu, bóng và vòng cyan. Vẽ xe sau cảnh với bộ đệm chiều sâu riêng theo lượt vẽ khi follow.
- Camera thành phố 58–60°, cao tốc 61°, bù vị trí trên cầu và làm mượt hướng. Giới hạn mật độ điểm ảnh canvas bản đồ ở 1,35. Giao diện vẫn dùng mật độ màn hình gốc.
- Cầu có mặt, dốc, trụ và lan can. Ga An Phú có mái cong và trụ, tuyến metro có đường ray trên cao. Vị trí theo OSM, chiều cao, tiết diện, bước trụ, vật liệu và chi tiết kiến trúc là ước lượng. Giảm độ sáng cửa sổ và tần suất nhãn đường.

## Lộ trình

- Bảng kéo ba mức bằng Pointer Events, thẻ tuyến, chạm đường thay thế, xem từng chặng và ghim vị trí. Các nút chính nằm ở đáy bảng.
- Giữ các phương án song hành khác nhau do HERE cung cấp. Tăng thời gian chờ lần tính tuyến đầu, giữ giới hạn ngắn hơn khi tính lại. Giữ OSRM dự phòng. Phân loại thêm hướng giữ nhánh. Không suy diễn số đèn hoặc tình trạng giao thông.
- Tách cấu hình web HERE ra `www/here.local.js` chỉ ở máy local. Tệp này khai báo hằng HERE_API_KEY. Không đưa file này, local.properties, APK, AAR hoặc bản sao lưu vào Git. APK debug chứa cấu hình client nên chỉ dùng nội bộ.

## Nguồn và giấy phép

`www/corridor.json` là dữ liệu trích lọc từ [OpenStreetMap](https://www.openstreetmap.org/copyright) qua API map 0.6 ngày 12/12/2026, © OpenStreetMap contributors, theo [ODbL 1.0](https://opendatacommons.org/licenses/odbl/1-0/). Có 1.782 way, giữ ID, một phần tags và dãy tọa độ kinh độ, vĩ độ. Tệp dữ liệu phái sinh này được cung cấp theo ODbL 1.0. Các vùng nhỏ được lấy dọc hành lang cầu Sài Gòn, Võ Nguyên Giáp, Mai Chí Thọ. Không phải bộ dữ liệu phủ toàn thành phố.

## Kiểm tra lại trên máy hiện tại

1. Chạy `node test-reality.cjs` từ thư mục dự án.
2. Đồng bộ nội dung `www` vào `android/app/src/main/assets/public` sau khi thay đổi web. Giữ cấu hình cục bộ hiện có.
3. Dùng JBR 17 và SDK đã cấu hình. Từ thư mục android chạy `.\gradlew.bat assembleDebug --offline`.
4. Xem [báo cáo kiểm thử](TEST_REPORT_V92R8.md).

Dự án Android nền có nhiều tệp chưa được Git theo dõi từ trước R8. Cần giữ thư mục local hoặc bản sao lưu R7 để tái tạo môi trường. Không giả định chỉ clone nhánh là có đủ SDK và dự án Android.
