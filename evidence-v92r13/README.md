# R13 · checkpoint 4.11.0

R12 gốc f09f9b5, giả lập VF7_2_3_Screen Android 13 SwiftShader. Cùng tuyến và điều kiện đo, mỗi mẫu khoảng 10 giây, 1x. Công cụ ghi thời điểm setCarPosition và requestAnimationFrame.

R12 118 lần cập nhật xe trên 169 frame, khoảng cập nhật trung bình 88,1 ms, p95 210,7 ms. R13 177 cập nhật trên 177 frame, trung bình 56,6 ms, p95 95,3 ms. Ở đây p95 giảm khoảng 55%, chỉ là phép đo một mẫu, không phải bằng chứng độ giật xe giảm 50%. Frame dài hơn 50 ms là 68/168 so với 64/176, chưa đạt giảm 30% và cần nhiều lần đo hơn.

GPS test provider Android, 5 điểm nhận, loại điểm nhảy khoảng 9 km, sau ngừng cấp tín hiệu ~20 giây hiện cảnh báo và theo dõi khởi động lại, phục hồi ở điểm kiểm thử, chênh lệch 0m so với điểm phát. Không xác nhận GPS thực hay bridge latency bằng phép thử này. Không có dữ liệu tốc độ và heading thực ở tập replay này.

Đã chuyển simulation sang frame, GPS nội suy tối đa 1,2 giây giữa vị trí đã hiển thị và fix mới, chưa có dự đoán quán tính, không xác nhận xe đứng yên, tăng giảm tốc và khôi phục hoàn hảo. Debug bật trong cài đặt, có Hz, age, accuracy, latency tại JS, FPS, frame time, frame quá 50ms, heading, tốc độ GPS, khoảng cách tuyến và trạng thái tải đường. Chưa đo được độ trễ riêng bridge, GPS speed nội suy, CPU, RAM, nhiệt độ hoặc lane status.

Chưa kiểm chứng chuyển động thực, tình huống tạm dừng khi ứng dụng nền, 1x/2x/4x cùng điều kiện, 30 phút, an toàn đường đi khi sai tuyến. Chưa đạt tiêu chí P0 và 30% tổng thể. Chưa thử OPPO Find X8 Ultra. APK debug là checkpoint thử nghiệm, không phải bản nghiệm thu.
