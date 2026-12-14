# MASTER TASK – EVCarHUD R16–R18 AUTONOMOUS DEVELOPMENT

Sử dụng R15.0 (4.13.0, build 486, commit 70a0763) làm baseline ổn định.

## Mục tiêu

Đẩy nhanh tiến độ phát triển EVCarHUD Android Native, hướng tới trải nghiệm đồ họa AMAP, MapCar và camera Tesla FSD.

Cho phép gộp các giai đoạn phát triển, chủ động nghiên cứu công nghệ, sửa code, build APK, chạy Emulator, kiểm thử A/B và tự sửa lỗi.

## R16 – Advanced Reality Engine

- Nghiên cứu Google Filament, Vulkan, PBR, glTF/GLB, Ambient Occlusion, LOD, GPU Instancing và KTX2.
- Kiểm chứng khả năng tích hợp với HERE Pure Native, bao gồm camera, tọa độ, depth và occlusion.
- Tạo prototype riêng trước khi tích hợp vào ứng dụng chính.
- Nâng cấp mô hình SUV, vật liệu, ánh sáng, nhà cửa, cây xanh, mặt đường và cầu vượt trong phạm vi dữ liệu được phép sử dụng.
- Không dựng dữ liệu làn đường hoặc giao thông giả trong chế độ thực tế.
- Nếu công nghệ mới không hiệu quả hoặc làm giảm hiệu năng nghiêm trọng, giữ HERE renderer và chọn giải pháp phù hợp hơn.

## R17 – Premium Navigation

- Nâng cấp toàn diện UI/UX.
- Hoàn thiện Smart FSD Camera.
- Giữ bầu trời khoảng 25% trong chế độ FSD mặc định.
- Giữ tuyến dẫn đường cyan, phân biệt với Live Traffic.
- Nâng cấp Flash Animation và Traffic Assistance.
- Giữ khả năng kéo, zoom, xoay bản đồ tự do trong khi dẫn đường.
- Hoàn thiện GPS Status, cảnh báo GPS yếu và khôi phục tín hiệu.

## R18 – Production Optimization

- Hướng tới tối thiểu 30 FPS trên OPPO Find X8 Ultra.
- Tối ưu CPU, GPU, RAM, nhiệt độ và pin.
- Kiểm tra GPS, camera follow, rerouting và chạy dài hạn.
- Chuẩn bị kiến trúc mở rộng để tích hợp LANE ADAS sau này.

## Quy trình tự động

1. Mỗi chu kỳ làm việc tối đa 4 giờ 45 phút, hoặc ngắn hơn nếu hạn mức không đủ.
2. Tận dụng hạn mức hiện có, không tự mua credits.
3. Kiểm tra hạn mức định kỳ nếu công cụ hỗ trợ.
4. Khi hạn mức sắp hết, dừng mở rộng tính năng, ưu tiên build APK và lưu checkpoint.
5. Mỗi chu kỳ phải cố gắng xuất APK có thể cài đặt, kiểm chữ ký và lưu kết quả kiểm thử.
6. Cập nhật AUTO_PROGRESS.md, AGENTS.md, CLAUDE.md và HANDOFF mới nhất.
7. Ghi rõ công việc hoàn thành, đang làm dở và nhiệm vụ tiếp theo để phiên Codex hoặc Claude có thể tiếp quản.
8. Khi hạn mức được khôi phục, tiếp tục từ checkpoint mới nhất nếu cơ chế chạy tự động đã được thiết lập.
9. Không yêu cầu người dùng duyệt lại từng thay đổi nhỏ trong phạm vi được cấp quyền.

## Bảo toàn dự án

- Không sửa trực tiếp main.
- Không force push.
- Không xóa APK hoặc checkpoint cũ.
- Không commit credentials.
- Không thay đổi kiến trúc HERE Pure Native khi chưa có prototype chứng minh hiệu quả.
- Codex và Claude không đồng thời sửa cùng một working tree.
- Không báo hoàn thành khi chưa build và kiểm thử.
- Phân biệt rõ kết quả Emulator và điện thoại thật.
