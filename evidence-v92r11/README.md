# V92R11 · Visual Quality · Android 4.9.0 (473)

- PASS trong bài thử ngang 1280 × 744 CSS px. Chân bảng dẫn đường giảm từ khoảng 110 xuống 64 px. Tách biểu tượng, thông báo rẽ và tên đường hiện tại. [Ảnh HUD](r11-hud.png)
- [SUV trước chỉnh](v11a-suv.png) có lỗ kính tròn. [Sau chỉnh](r11-suv.png) dùng tấm kính cong góc, dải đèn sau và bóng chuyển sắc. Gộp theo vật liệu, 12 nhóm vẽ xe. Thân cây và tán dùng hai InstancedMesh, quan sát 11 cây và hai batch. Giảm độ sáng mặt dựng. Chưa xác nhận toàn bộ vị trí cây, nhà hay tín hiệu xoay ở mọi góc.
- [Video mô phỏng](r11.mp4) và [log FPS](r11.csv) qua AVD 1×, 2×, 4×. Mẫu 13,9–20,3 FPS. Chưa đạt 30 FPS, chưa thử OPPO và chưa có thước đo tương đương AMAP. Camera nội suy theo vận tốc và khoảng cách tới nút rẽ, chưa kiểm tra tốc độ cao thực tế.
