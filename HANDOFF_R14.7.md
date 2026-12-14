# EVCarHUD R14.7 · HERE Explore 4.28.2

Camera FSD, tuyến cyan và trạng thái GPS

[APK debug](artifacts/HERE-R14.7-483-test.apk) · [So sánh 9 cặp ảnh](artifacts/R147/Compare.html) · [Log](artifacts/R147/proof.log) · [SurfaceFlinger](artifacts/R147/proof-motion.txt) · [Replay](artifacts/R147/replay.txt)

SHA-256 `823DEEB641E706EF8669C565038746373CAF68EE345023D0789FE74A39AA8132`. Đã xác minh chữ ký v2 và cài trên máy ảo VF7. Không phát hành công khai.

## Kết quả thử nghiệm

- PASS trên [GPS replay](artifacts/R147/gps.log) và [video](artifacts/R147/gps-gps.mp4). Khởi động chờ vị trí, mẫu 5 m báo tốt, mẫu 34 m báo yếu. Mất cập nhật 5,196 s báo mất, giữ mờ xe và bỏ tốc độ. Mẫu mới sau 7,792 s trở lại mode=route. Vệ tinh không có số liệu trên replay. Trong mô phỏng, icon vẫn thể hiện GPS của thiết bị.
- PASS [12 kiểm tra](artifacts/R147/touch.log) gồm pinch, xoay, giữ zoom, trở lại sau 8.005 ms, định tâm, 2D/3D và thay tốc độ. [Video mô phỏng](artifacts/R147/drive-simulation.mp4) ghi pan, tự bám lại sau 8.006 ms, 1×/2×/4×. Không hiện Bắt đầu trong mô phỏng.
- PASS gần mục tiêu FSD theo điểm chiếu cách 5 km ở 23,7–24,2% vùng bản đồ và điểm đặt xe 73%. Zoom 195 xuống 150,2 m. Bầu trời nhìn thấy tùy vật cản, chưa xác nhận 25% pixel trời ở mọi vị trí.
- PASS tuyến cyan, viền tối, tuyến phụ xám, nét thu hẹp khi bật [Traffic](artifacts/R147/proof-traffic.png). Có thấy nét xanh lá của HERE cạnh tuyến. NOT TESTED đủ mức kẹt xe.
- FAIL mục tiêu 30 FPS trên máy ảo. Cần giảm tải cập nhật khung hình. Tính lại tuyến, hiệu ứng và giao diện tích hợp sẽ thử ở mốc tiếp theo.

## Đo trên Android 13, VF7 2560 × 1600, SwiftShader

|Phiên bản|FPS|Trung bình ms|P95 ms|CPU ms|Thời gian ms|PSS kB|Số khoảng khung|
|---|---:|---:|---:|---:|---:|---:|---:|
|R14.6 đo lại|14.23|70.26|86.90|9329|8503|195463|42|
|R14.7|13.11 | 76.27 | 106.48 | 9386 | 8502 | 202712 | 39|

Chạy 1× từ cùng điểm trên Lê Thánh Tôn hướng Chợ Bến Thành. Lấy thời điểm trình bày SurfaceView HERE trong ba giây cuối mẫu, bỏ trùng và giá trị chờ. CPU tiến trình trong khoảng 8,5 s, PSS tại cuối lượt. Phép đo đơn có nhiễu do tải máy và cache. Không dùng FPS video hoặc Choreographer để chấm. Số liệu bàn giao cũ R14.6 là 14,91 FPS, 67,07 ms và P95 94,07 ms.

Ảnh tĩnh khóa máy theo R14.6. So tọa độ tới 7 chữ số thập phân, hướng, độ nghiêng và khoảng cách tới 2 chữ số. Chế độ xa lộ chỉ đổi camera trên cùng tuyến đô thị. Ảnh Traffic dùng dữ liệu tại thời điểm chụp. Không dùng chỉ số RMSE cũ trong Replay để suy diễn cải thiện.

NOT TESTED trên OPPO Find X8 Ultra, xe thật, GNSS ngoài trời, nhiệt độ, pin và chạy dài. Chưa xác nhận độ chính xác cấp làn, cầu và hầm trên đường thực. Không đổi Track.java, credentials hoặc kiến trúc HERE Pure Native.
