# EVCarHUD V92R14.6 · Giao diện và bản đồ HERE

14/12/2026 · Nhánh `chatgpt/v92r14-6-premium-reality` · Nền R14.5 `126e86c`

**Bản thử nghiệm**, chưa nghiệm thu điện thoại hoặc xác nhận mức tăng tổng thể 30%. Giữ HERE Explore 4.28.2.0.362203, không dùng thêm renderer hoặc nguồn hình học khác.

## Bản cài và bằng chứng

[APK 4.12.6 (482)](artifacts/HERE-R14.6-482-test.apk) · 158.945.835 byte · Package `com.evcarhud.map3d.pure`. Chữ ký v2 hợp lệ, đã cài cập nhật R14.5 trên máy ảo. APK debug có chứa cấu hình của ứng dụng, chỉ phân phối riêng cho người được phép.

- SHA-256 R14.6 `A9CC19534A24623FB84127F2AE5648E5E23B46811AB3E988AFC9BAA13DE60970`.
- SHA-256 R14.5 giữ nguyên `A2542D1CFF82712342B70195F2B84A5366E389464B3FF134CD06B1ED91DAB9F1`.
- [Kéo để so sánh 6 cặp ảnh gốc](artifacts/R146/EVCarHUD-Compare.html) · [Khởi động R14.5](artifacts/R146/before-startup.mp4) · [Khởi động R14.6](artifacts/R146/boot-startup.mp4) · [Video mô phỏng](artifacts/R146/delivery-simulation.mp4)
- [Mở khi thiếu GPS](artifacts/R146/boot-cold.png) · [Nhận vị trí](artifacts/R146/boot-fix.png) · [Mở lại](artifacts/R146/boot-warm.png) · [Khung lối tắt](artifacts/R146/correct-shortcuts.png) · [Bản đồ dọc](artifacts/R146/mobile-portrait2.png)
- [R14.5 ban đêm](artifacts/R146/base-night.png) · [R14.6 ban đêm](artifacts/R146/proof-night.png) · [R14.5 ban ngày](artifacts/R146/base-day.png) · [R14.6 ban ngày](artifacts/R146/proof-day.png)

Bản cài cần dùng là `HERE-R14.6-482-test.apk`. Tệp `HERE-R14.6-debug.apk` có cùng mã phiên bản là bản trung gian trước sửa che khuất. Các phép đo thời gian GPS có tên release, ảnh dọc mobile-portrait2 và ảnh hold được ghi trên các lượt R14.6 trung gian. Ảnh proof, video boot và delivery, các bài correct, stable và check dùng bản cuối.

Mốc Git cục bộ gồm `fc875c2` khởi động GPS, `9b172bc` giao diện, `6503b5e` xe và môi trường, `d7abdee` hỗ trợ lái và phục hồi tuyến.

## Đã kiểm tra trên máy ảo VF7

| Hạng mục | Kết quả |
| --- | --- |
| Khởi động | R14.5 dùng tọa độ TP.HCM cố định trong Drive.load. R14.6 chờ GPS, chỉ khám phá bản đồ toàn cầu khi chọn chủ động. Khi chưa biết hướng xe, camera ban đầu nhìn xuống để giảm nhà che vị trí. |
| GPS gần nhất | [Nhật ký](artifacts/R146/release-cache.log) nhận mẫu lưu tuổi 688 ms, sai số 5 m sau 85 ms, bắt đầu hiện bản đồ ở 1.366 ms tính từ Drive.onCreate. Vị trí lưu chỉ dùng khi tuổi ≤ 2,5 giây và sai số ≤ 20 m. |
| GPS mở mới | [Nhật ký](artifacts/R146/release.log) bỏ mẫu cũ 21 giây. Bài thử chủ động trì hoãn gửi fix đến giây 6,276, bản đồ bắt đầu hiện sau đó 253 ms. Đây không phải thời gian bắt vệ tinh thực. |
| Kiểm tra dữ liệu | [Nhật ký](artifacts/R146/release-reject.log) bỏ mẫu lưu 8,337 giây và mẫu sai số 150 m. Fix đầu cần sai số ≤ 30 m. Mất tín hiệu 5 giây thì ẩn SUV và dừng hướng dẫn. |
| Giao diện | VF7 ngang giảm khung tìm kiếm mặc định 1.040 × 216 xuống 752 × 116 px, giảm 61,2%. Gom điều khiển vào menu, giảm từ 7 xuống 2 nút bên phải. Bốn lối tắt nằm dưới biểu tượng ô vuông. Hai biển không chồng lấn. Logo HERE giữ vị trí gốc. |
| Hình ảnh | Dựng SUV trắng mới bằng tools/touring.py, 2.298 tam giác thay 304, có lốp, mâm, trụ kính, tấm kính mái, gương, đèn hậu, cánh gió. Góc tự do và 2D dùng MapMarker3D. Góc bám 3D dùng ảnh chiếu từ cùng OBJ đã tính sẵn và bóng tiếp xúc. Không có phản xạ vật lý hoặc bóng động của xe trên toàn bản đồ. |
| Môi trường | SceneStyle áp dụng thay đổi màu đường, khối nhà, hướng sáng. Khi dẫn đường, ẩn lớp điểm POI tổng quát và số nhà, giữ nhãn đường theo HERE. Kiểm tra trực quan thấy ít nhãn hơn. Cần thử lại tên lớp khi đổi SDK. Tắt ambient occlusion sau khi thấy FPS giảm xuống khoảng 5 trên SwiftShader. Chưa bổ sung cây hoặc mặt đứng nhà chi tiết. |
| Cảnh báo | Kiểm tra đổi giới hạn, cảnh báo vượt tốc, dừng, quẹo và chế độ tự bám. Có âm báo ngắn với thời gian chờ 6 giây, hiệu ứng nhẹ và nút tắt. Chưa kiểm chứng âm thanh trên loa thật. ETA được ước tính theo tỷ lệ quãng đường còn lại và thời lượng tuyến HERE. |
| Tuyến | [GPS giả lập lệch tuyến trên Pasteur](artifacts/R146/correct.log) dẫn tới một yêu cầu tính lại tuyến HERE. Các mẫu sau khớp cả khi trở lại sau khoảng trống 6,896 giây. Tạm ẩn khối nhà nổi khi đi lệch để tránh che xe và bật lại sau khi ổn định như [lượt kiểm tra phục hồi](artifacts/R146/stable.log). [Ảnh trước khi sửa che khuất](artifacts/R146/hold-reroute.png) và [sau sửa](artifacts/R146/correct-reroute.png). |
| Camera | [12 kiểm tra đạt](artifacts/R146/check.log). Kéo, xoay và thu phóng, xe đi tiếp 111 m, camera bám lại sau 8.003 ms, giữ gần mức thu phóng đã chọn. Nút định tâm kích hoạt ngay. Đổi 2D/3D giữ tuyến và tốc độ mô phỏng. Thử [1×](artifacts/R146/delivery-1x.png), [2×](artifacts/R146/delivery-2x.png), [4×](artifacts/R146/delivery-4x.png). |

## Phép đo

AVD VF7_2_3_Screen Android 13, 2560 × 1600, SwiftShader. Cùng tuyến Lê Thánh Tôn tới Chợ Bến Thành. GestureProbe chạy trong APK kiểm thử riêng, giữ tĩnh xe để chụp ảnh rồi chạy 1× trong 8,502 giây. Tệp [base.log](artifacts/R146/base.log) và [proof.log](artifacts/R146/proof.log) ghi CPU của tiến trình ứng dụng và PSS tại cuối lượt. Mẫu SurfaceFlinger lấy chênh lệch thời điểm trình bày liên tiếp của SurfaceView HERE trong 3 giây cuối bộ đệm lúc chạy, bỏ giá trị chờ và trùng. P95 theo thứ hạng gần nhất. Không dùng tần số Choreographer làm FPS.

| Chỉ số | R14.5 | R14.6 |
| --- | ---: | ---: |
| FPS thực của lớp bản đồ | 15,13 | 14,91 |
| Khoảng khung hình trung bình | 66,09 ms | 67,07 ms |
| P95 | 82,18 ms | 94,07 ms |
| CPU tiến trình cộng dồn | 11.125 ms | 9.327 ms |
| PSS | 236.176 kB | 207.784 kB |

CPU thấp hơn 16,2% và PSS thấp hơn 12,0% trong cặp đo ngắn, có thể bị ảnh hưởng bởi cache, tải máy và thời điểm thu gom bộ nhớ. FPS giảm 1,5%, P95 tăng 14,5%. **Chưa đạt 30 FPS trên VF7**. Không suy ra tình trạng nhiệt, pin hoặc FPS trên OPPO từ các số này.

### Đối chiếu ảnh

Mỗi cặp đều khớp tọa độ tới 7 chữ số thập phân, góc hướng, góc nghiêng và khoảng cách camera tới 2 chữ số. Đã kiểm tra 12 PNG nhúng trong HTML trùng từng byte với ảnh gốc. Cảnh mô phỏng dừng ở cùng vị trí nên đồng hồ 0 km/h. Tọa độ 10,7757273 / 106,7004991, hướng 221,25°, nghiêng 74°, khoảng cách 195 m với đô thị, 420 m với góc xa lộ. Ảnh 2D nghiêng 0°. Góc xa lộ chỉ thử camera trên cùng tuyến đô thị. Không coi đây là thử đường cao tốc thực tế. Các tệp có tiền tố khác base và proof trong R146 thuộc các lượt sửa và kiểm thử bổ sung.

### Phần còn lại

- [Replay Java](artifacts/R146/replay.txt) kiểm tra lọc GPS, dừng, góc 0/360°, ngưỡng cảnh báo, tạm dừng và tính lại tuyến. RMSE in trong replay dùng công thức cũ R14.2, không tính vào kết quả so sánh hai bản này.
- Tính năng giao thông dựa trên dữ liệu HERE. Đã thử bật menu lưu lượng, bật lớp sự cố và đèn do SDK cung cấp. Chưa xác nhận độ phủ, loại sự cố, camera tốc độ, chỉ dẫn từng làn, nhận biết làn thực, cảnh báo có giọng nói, phân tầng cầu/hầm hay dữ liệu công trình. Không tự tạo các thông tin này.
- Chưa kiểm thử chạy dài và GPS thật. Trên thiết bị đích cần thử mở trong nhà rồi ra ngoài, khởi động lại, dừng đèn đỏ, đường song song, mất GPS/mạng, cảnh báo âm thanh và nhiệt độ. Nên nhờ hành khách ghi nhận trong lúc di chuyển.
- Build offline với JDK 17 bằng `android\gradlew.bat -p android :pure:assembleDebug :pure:assembleDebugAndroidTest --offline`. Thư mục artifacts cục bộ chứa APK và bằng chứng. Không commit cấu hình bí mật hoặc APK.
