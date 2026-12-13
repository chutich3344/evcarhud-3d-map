# R14 thử nội suy GPS đều

Thay tiến trình nội suy GPS từ đường cong tăng giảm tốc ở mỗi fix sang tiến trình tuyến tính. Khi đang di chuyển và có số đo tần suất callback, thời gian nội suy tối thiểu được căn theo chu kỳ callback, giới hạn 1,5 giây. Giữ thời gian đồng bộ lâu hơn cho lệch lớn. Đây là thay đổi hiển thị và có thể làm vị trí hiển thị trễ hơn GPS gốc tối đa khoảng một chu kỳ. Không dự đoán chuyển động.

Build debug thành công, apksigner verify, cài giả lập Android 13 thành công. Unit test geometry, route và tile chạy thành công. Kiểm thử fix giả lệch khoảng 109 m hiển thị cảnh báo, sau 1,5 giây đi khoảng 26,5 m, sau 9 giây kết thúc, không khẳng định đường nội suy hợp lệ thực địa. Ba điểm giả lệch tuyến kích hoạt tính tuyến mới bằng stub. Kiểm thử GPS ngắn bị tải giả lập cao, chỉ ghi bốn frame và chưa tới đích trong thời gian lấy mẫu. Không đủ cơ sở kết luận xe mượt hơn hoặc giảm giật 50%.

Mô phỏng 1x đo 100 lần cập nhật trên 100 khung hình, phiên giả lập đang khởi động có hiệu năng thấp, không so sánh tỷ lệ với baseline các phiên trước. Chưa kiểm tra GPS thật, OPPO, pin hay nhiệt. Không sửa lỗi tuyến xanh lệch làn hoặc uốn lượn. R15/R16 chưa thực hiện, không khẳng định mục tiêu 30%. Bản chỉ để thử, chưa nghiệm thu.

Chạy lại sau khi giả lập ổn định, ghi 45 cập nhật trong 1,64 giây và đến điểm đích giả, khoảng nghỉ khung dài nhất 160,2ms. Đây là một ca trực tiếp trong WebView, chưa chứng minh giảm giật ngoài đường hoặc cải thiện 50%.
