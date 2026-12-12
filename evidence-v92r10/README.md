# V92R10 · Elevation Engine · Android 4.8.0 (472)

- Đạt trong bài thử trên AVD API 33. Build offline, cài, phát lại HERE ở 1×/2×/4×, [video](r10.mp4), [log](r10.csv) 15,2–20,8 FPS. Không có exception JavaScript được ghi nhận trong lượt này.
- Tạo đồ thị cao độ theo kết nối các way, giảm dần ở hai đầu, nối liên tục tại nút đổi layer. Độ cao ước lượng từ thứ tự lớp, không phải dữ liệu khảo sát. Mô hình, xe và tuyến cùng lấy mẫu hàm elevation, ràng buộc bởi hướng và thông tin HERE khi có.
- [Hàng Xanh](r10-fly.png) 5,8 m sau sửa thay vì 1,47 m trên đoạn thử. [Cầu Sài Gòn](r10-bridge.png) 11,6 m. [Mặt đất cạnh metro](r10-metro.png) 0 m. Hầm HC1-01 −5,8 m, [trước](r10a-tunnel.png) cầu che SUV, [sau](r10-tunnel.png) dùng mặt cắt ẩn phần kết cấu phía trên khi ở hầm. Thử hầm bằng đặt vị trí theo tim OSM, chưa chạy liên tục tuyến HERE trong hầm.
- Chưa xác nhận mọi giao cắt, độ dốc thật, độ cao ở nơi thiếu tags, trường hợp nhiễu GPS hoặc tất cả cảnh xe cắt mặt đường. Không cung cấp định vị quán tính khi mất GPS. Chưa đo trên điện thoại.
