# R14 · checkpoint 4.12.0

Đây là bản debug thử nghiệm, P0 chưa được nghiệm thu. Xem thêm báo cáo R13.

## Thay đổi
Kết hợp đường OSM đóng gói và vector tile, bỏ qua tile gần trùng hướng và cùng tầng với OSM. Đây là heuristic, chưa xác nhận mọi trường hợp đường song song hoặc cầu. Giữ hình học cũ khi nguồn đang tải mà không trả đường, thử lại khi nguồn đổi sang đã tải. Debug phân biệt trạng thái loading, ready, no-road-data và error. Giữ nguyên đỉnh rẽ HERE nếu góc rẽ lớn hơn khoảng 37 độ, giảm nguy cơ bo cắt góc. Watchdog GPS tăng thời gian chờ từ 20 đến tối đa 160 giây khi mất fix kéo dài và đặt lại sau fix hợp lệ.

## Kiểm thử
- Unit test có trường hợp đường tile trùng OSM, một đường song song và rẽ 90 độ. Không chứng minh tránh trùng trên mọi địa hình.
- Giả lập Android 13 SwiftShader, tắt Wi-Fi và dữ liệu di động trên giả lập, phát 5 điểm GPS qua test provider, bỏ điểm nhảy ~9 km, cảnh báo khi ngừng cấp, nhận lại vị trí sau cấp tín hiệu, cách điểm phát 0m. Không phải GPS thật. Tín hiệu test provider không có speed/heading.
- Nội suy trong WebView với điểm giả, di chuyển khoảng 11m, 15 frame, heading 359 qua 1 độ, thử đứng yên không di chuyển. Đây là kiểm thử hàm, chưa xác nhận native GPS và hành vi thực địa.
- Mô phỏng 1x/2x/4x trên một tuyến, đồng hồ 50km/h, segment sau mỗi lần thử 4/6/11. Chưa xác nhận tỷ lệ quãng đường chính xác do đoạn có chiều dài khác nhau.
- Cùng giả lập, một tuyến, 1x, khoảng 10s, [R12](r12-motion.json) 118 cập nhật xe / 169 frame, [R14](r14-motion.json) 180 / 180. P95 khoảng cách cập nhật 210,7ms so với 99,2ms. Frame lớn hơn 50ms 68/168 so với 71/179, chưa đạt mục tiêu giảm 30%. Các mẫu ngắn và không chứng minh giảm giật GPS thực.
- [Ảnh R12](r12-fixed.png) và [R14](r14-fixed.png) cùng center 106.72313,10.79794, zoom 19.3085, pitch 58.0588, bearing 79.5135 và padding 300/0/0/0. Ảnh chỉ là một góc và không chứng minh độ chính xác làn thực tế. [Video R14](r14-video.mp4).
- Điểm thử 106.699,10.737 trên Nguyễn Văn Linh không có đường trong corridor OSM đóng gói bán kính 500m. Lúc kiểm tra tile từ nguồn ngoài chưa tải được, bản đồ trống. Không thể đánh giá độ phủ hoặc độ đúng số làn tại đó. Nguồn tile chỉ có thể vẽ thông tin làn nếu thực sự có thuộc tính đáng tin cậy.

## Chưa đạt hoặc chưa kiểm chứng
Chưa có ground truth để đo 50% lệch tuyến hoặc 70% vạch chồng chéo. Map matching topology, đường gom song song, cầu/hầm, sai tuyến và reroute cần kiểm thử thực địa. Hình học có thể còn trùng, HERE/OSM lệch nhau, xe hoặc tuyến có thể sai làn. Chưa chứng minh khắc phục mất lane toàn quốc. Chưa có kết quả 30 phút, GPS thật, FPS OPPO, nhiệt hoặc 30% điểm tổng hợp. R15/R16 chưa được thực hiện.
