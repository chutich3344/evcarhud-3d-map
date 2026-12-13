# EVCarHUD V92R12 · 4.10.0 (474)

Bản debug nội bộ, Reality 3D và dịch vụ HERE. Kiểm thử trên AVD VF7_2_3_Screen Android 13, SwiftShader. Không dùng kết quả này để kết luận tốc độ trên OPPO.

## Đã kiểm tra
- Mô phỏng 1x/2x/4x, [video](r12.mp4), [ảnh ngang](r12-drive.png), [ảnh dọc](r12-phone.png). Giảm độ phân giải theo tải, giảm chi tiết xa và hoạt ảnh khi FPS thấp.
- Trong mô phỏng, kéo lệch 77 m, tự bám lại sau khoảng 8 giây, xoay 79° xuống 42°, zoom 19,31 lên 20,21 và nút đưa về xe. Đổi 2D rồi 3D, góc nghiêng 0° rồi 58°. [Ảnh khi kéo](gest-pan.png).
- Phát lại ba tuyến HERE tới Crescent Mall. Chọn bằng thẻ và chạm nét tuyến trên bản đồ. [Tuyến 1 xanh](r12-color1.png), [2 cam](r12-color2.png), [3 tím](r12-color3.png). Khi chạy, Reality dùng màu xanh cho tuyến dẫn đường. Kiểm tra lại tìm đường sau mô phỏng, đệm camera về 0 ở cả bốn cạnh. Vuốt bảng qua ba chiều cao 139, 230 và 860 px CSS trên màn hình 440 × 884. [Thu gọn](r12-compact.png), [mở rộng](r12-steps.png).
- GPS thử qua Android test provider, 5/5 điểm vào Capacitor, bỏ một điểm nhảy khoảng 9 km. Ngừng cấp dữ liệu khoảng 20 giây, [cảnh báo](gps12-stale.png) và khởi động lại theo dõi (11 → 13), nhận lại điểm sau khoảng 2,6 giây với chênh lệch 0 m so với tọa độ đưa vào. Đây là kiểm tra luồng dữ liệu giả lập.

## Chưa đạt và chưa kiểm chứng
- [12 mẫu không quay](r12-no-record.csv) trung bình số học 26,36 FPS, khoảng 18,4–29,3, tỉ lệ canvas 0,76. P95 thời gian khung hình có lúc 139 ms ở 4x. [Khi quay](r12.csv) 17,5–24,9 FPS. Chưa duy trì 30 FPS. Mẫu ngắn, các đoạn đường khác nhau.
- Còn góc rẽ gắt trong ảnh dọc, cảnh thưa cây ở mức chi tiết thấp. Chưa xác nhận toàn bộ giao lộ, cao độ thực, độ khớp mọi tuyến HERE, hay mức 90% AMAP.
- Chưa thử trên OPPO Find X8 Ultra, chưa đo nhiệt, pin, RAM dài hạn, mất sóng trong hầm thực, GPS ngoài đường và dẫn đường liên tục. Chưa nghiệm thu.
