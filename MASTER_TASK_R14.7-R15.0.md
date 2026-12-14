# MASTER TASK – V92R14.7 PREMIUM REALITY 2.0

1. Baseline và nguyên tắc phát triển

Tiếp tục từ R14.6 Premium Reality – v4.12.6 (482).

- Source commit: "d7abdee".
- Handoff commit: "9349d85".
- Branch: "chatgpt/v92r14-6-premium-reality".
- Đọc HANDOFF và AUTO_PROGRESS.md trước khi sửa.
- Tạo branch và checkpoint R14.7 riêng.
- Giữ HERE Pure Native làm nền tảng duy nhất.
- Không đưa OSM, MapLibre hoặc OSRM trở lại.
- Bảo toàn toàn bộ APK và checkpoint cũ.
- Không merge main.

Người dùng đã trực tiếp test và xác nhận GPS R14.6 ổn định hơn rất nhiều. Không thay đổi tùy tiện thuật toán GPS đang hoạt động tốt.

2. Đổi màu tuyến dẫn đường

Tuyến xanh lá hiện tại dễ nhầm với Live Traffic.

Áp dụng bảng màu mới:

- Tuyến dẫn đường chính: Cyan #00C8FF.
- Tuyến thay thế: #64748B.
- Giao thông thông thoáng: xanh lá.
- Giao thông chậm: vàng cam.
- Ùn tắc: đỏ.
- Ùn tắc nghiêm trọng: đỏ đậm.

Tuyến chính có viền tương phản và hiệu ứng ánh sáng nhẹ, phù hợp cả Day Mode và Night Mode.

Không để tuyến dẫn đường che hoàn toàn thông tin Live Traffic.

3. FSD Camera 3.0

Điều chỉnh theo phản hồi test thực tế:

- Bầu trời chiếm khoảng 25% chiều cao vùng bản đồ ở chế độ FSD 3D mặc định.
- Không để bầu trời chiếm 35–45% như R14.6.
- SUV nằm khoảng 70–75% chiều cao màn hình.
- Khi xe di chuyển, tự động zoom gần theo phong cách Tesla FSD và Vietmap Live.
- Camera tự thích ứng City, Highway và giao lộ.
- Chuyển động camera mượt, không giật khi thay đổi tốc độ hoặc hướng.
- SUV không thay đổi kích thước bất hợp lý khi zoom.
- Khi xe đứng yên, không xoay camera theo nhiễu GPS.

Tương tác bản đồ bắt buộc

Khi người dùng kéo, zoom hoặc xoay bản đồ:

- Tạm dừng Camera Follow ngay lập tức.
- Bản đồ không tự cuộn theo SUV trong lúc thao tác.
- SUV vẫn cập nhật vị trí thực tế.
- Dẫn đường và thông báo vẫn hoạt động.
- Giữ nguyên cơ chế tự follow lại sau 8 giây không tương tác, nếu không có thao tác mới.
- Nhấn nút định tâm để quay về xe ngay.
- Không reset tuyến khi chuyển 2D/3D.

4. Premium 3D Environment

Mục tiêu là nâng cấp đồ họa thực sự, không chỉ thay đổi màu sắc.

Nhà cửa

- Tăng chiều sâu và tương phản giữa các mặt công trình.
- Cải thiện vật liệu, mái nhà, ánh sáng và bóng đổ nếu SDK hỗ trợ.
- Tận dụng dữ liệu công trình 3D có sẵn của HERE.
- Giảm cảm giác các khối bê tông đơn sắc.

Mặt đường

- Phân biệt rõ đường chính, đường phụ, cao tốc và giao lộ.
- Cải thiện độ tương phản giữa mặt đường và môi trường.
- Hiển thị cầu, hầm và đường trên cao đúng theo dữ liệu HERE.
- Không tự tạo số làn hoặc hình học đường không có dữ liệu.

Cảnh quan

- Tận dụng dữ liệu cây xanh, công viên và mảng xanh.
- Cải thiện chiều sâu môi trường.
- Tối ưu ánh sáng Day/Night.
- Giảm POI và nhãn địa điểm không cần thiết khi dẫn đường.

SUV 3D

- Tiếp tục nâng cấp mô hình SUV trắng hiện tại.
- Cải thiện thân xe, kính, bánh xe, đèn và vật liệu.
- Bổ sung bóng tiếp xúc mặt đường nếu khả thi.
- Chuyển động mượt khi tăng tốc, giảm tốc và đổi hướng.
- Không xuyên công trình hoặc trượt khỏi mặt đường trong điều kiện định vị hợp lệ.
- Có LOD phù hợp để bảo vệ hiệu năng.

Phong cách tham chiếu: Tesla FSD, AMAP 3D và MapCar.

Kiểm tra khả năng thực tế của HERE Explore SDK trước khi triển khai. Tính năng không được SDK hỗ trợ phải ghi rõ, không giả lập kết quả để báo hoàn thành.

5. GPS Status Engine

Giữ nguyên nền GPS ổn định của R14.6 và bổ sung hệ thống trạng thái.

Thêm icon vệ tinh GPS ở góc trên bên phải bản đồ, dưới thanh tìm kiếm.

Trạng thái| Màu| Thông báo
Đang tìm GPS| Xanh dương| Đang xác định vị trí của bạn…
GPS tốt| Xanh ngọc| Đã xác định vị trí
GPS yếu| Vàng cam| Bạn đang ở khu vực tín hiệu GPS yếu. Vui lòng chờ trong giây lát…
Mất GPS| Đỏ| Mất tín hiệu GPS. Đang thử kết nối lại…

Khi nhấn icon GPS, hiển thị:

- Độ chính xác vị trí theo mét.
- Thời gian cập nhật vị trí gần nhất.
- Trạng thái định vị.
- Số vệ tinh nếu thiết bị cung cấp dữ liệu.
- Nguồn định vị hiện tại.

Phân loại trạng thái dựa trên dữ liệu thực tế: accuracy, tuổi dữ liệu vị trí và GNSS status nếu có.

Không báo GPS yếu chỉ vì loading lâu.

GPS khởi động và mất tín hiệu

- Không hiển thị tọa độ mặc định sai.
- Không đưa người dùng về vị trí cũ chưa được xác thực.
- Giữ màn hình chờ có thông báo rõ ràng.
- Khi mất GPS trong lúc dẫn đường, giữ vị trí hợp lệ cuối cùng và đánh dấu dữ liệu đã cũ.
- Không hiển thị tốc độ cũ như tốc độ hiện tại.
- Không để SUV nhảy vị trí.
- Tự phục hồi khi GPS hợp lệ trở lại.
- Không làm mất tuyến dẫn đường.

6. Traffic Assistance 2.0

Phát triển hệ thống hỗ trợ giao thông dựa trên dữ liệu HERE và các nguồn EVCarHUD đã được xác thực.

- Giới hạn tốc độ.
- Tốc độ xe hiện tại.
- Live Traffic.
- Cảnh báo ùn tắc.
- Tên đường hiện tại.
- Thông báo đoạn đường tiếp theo.
- Hướng rẽ và khoảng cách.
- Thông tin làn đường khi có dữ liệu.
- Cảnh báo quá tốc độ.
- Tính lại tuyến khi đi sai đường.
- Các cảnh báo giao thông bổ sung khi có nguồn dữ liệu hợp lệ.

Phân biệt rõ total lanes, recommended lanes và unknown.

Không mặc định lane = 1 khi thiếu dữ liệu.

Không hiển thị dữ liệu giao thông giả trong chế độ GPS thật.

7. Flash Animation 2.0

Xây dựng hệ thống animation theo sự kiện, dùng chung cho GPS thật và Simulation 1x/2x/4x.

Sự kiện| Hiệu ứng
Sắp rẽ| Ánh sáng cyan chuyển động nhẹ dọc tuyến
Sắp đến giao lộ| Camera zoom gần khi đang follow
Đổi tên đường| Thông báo chuyển đoạn đường
Đổi giới hạn tốc độ| Biển tốc độ phát sáng ngắn
Quá tốc độ| Viền cảnh báo và âm thanh phù hợp
GPS yếu| Icon GPS chuyển vàng
GPS được khôi phục| Icon GPS chuyển xanh và phát sáng ngắn
Đi sai tuyến| Animation đang tính lại tuyến
Đến đích| Hiệu ứng hoàn thành

Có debounce và cooldown cho từng sự kiện.

Không nhấp nháy liên tục, không phát âm thanh lặp lại và không che khuất bản đồ.

8. Premium UI/UX 2.0

Tiếp tục phát triển giao diện gọn của R14.6.

- Phong cách hiện đại, tối giản, automotive.
- Bản đồ chiếm tối đa diện tích.
- Đồng bộ icon, màu sắc, font chữ và khoảng cách.
- Giữ thanh tìm kiếm gọn.
- Giữ hai nút nổi Layers và Recenter.
- Bổ sung GPS Status.
- Thiết kế lại bảng hướng rẽ, ETA và thông tin giao thông.
- Tốc độ xe và giới hạn tốc độ dễ đọc.
- Không hiện nút Bắt đầu khi đang dẫn đường hoặc mô phỏng.
- Menu cài đặt sử dụng icon trực quan.
- Hỗ trợ màn hình điện thoại dọc, ngang và Emulator VF7.
- Không che logo và attribution bắt buộc của HERE.

9. Hiệu năng

R14.6 vẫn còn hạn chế về FPS trên Emulator.

Số liệu baseline:

- FPS: 14,91.
- Frame time trung bình: 67,07 ms.
- Frame time P95: 94,07 ms.
- RAM PSS: 208 MB.

Ưu tiên:

- Tối ưu CPU/GPU.
- Giảm redraw và cập nhật camera không cần thiết.
- Tối ưu model SUV và animation.
- Sử dụng LOD hợp lý.
- Giảm giật khi zoom, xoay và tìm kiếm.
- Không đánh đổi độ ổn định GPS lấy hiệu ứng đồ họa.
- Hướng đến 30 FPS ổn định trên OPPO Find X8 Ultra.
- Theo dõi RAM, CPU, frame time và nhiệt độ khi có thiết bị thật.

Đo trước và sau trong cùng điều kiện. Không dùng FPS video ghi màn hình thay cho FPS renderer.

10. Kiểm thử và bằng chứng

Chủ động sửa code, build APK, chạy Emulator, phân tích lỗi và tự sửa lại.

Bắt buộc kiểm thử:

- GPS khởi động.
- GPS yếu, mất GPS và khôi phục GPS.
- Camera Follow.
- Pan/Zoom/Rotate/Recenter.
- Chuyển 2D/3D.
- Day/Night.
- Simulation 1x/2x/4x.
- City/Highway.
- Live Traffic và tuyến cyan.
- Flash Animation.
- Đổi giới hạn tốc độ.
- Đi sai tuyến và tính lại tuyến.
- Hiệu năng và crash.

Xuất ít nhất 8 cặp ảnh Before/After R14.6 và R14.7 tại cùng tọa độ, camera và điều kiện ánh sáng.

Bổ sung video mô phỏng và video kiểm thử GPS Status.

Báo cáo PASS / FAIL / NOT TESTED cho từng hạng mục.

Không báo đã kiểm thử điện thoại thật nếu chỉ chạy Emulator.

11. Quy trình tự động triển khai

Thực hiện lần lượt:

R14.7 – Camera & GPS Experience

- Camera FSD.
- Bầu trời 25%.
- Tuyến cyan.
- GPS Status.
- Tương tác bản đồ.

R14.8 – Premium 3D Environment

- SUV.
- Công trình.
- Cảnh quan.
- Ánh sáng.
- Mặt đường.
- Tối ưu hiệu năng.

R14.9 – Traffic & Flash Animation

- Traffic Assistance.
- Navigation Event Engine.
- Flash Animation.
- Thông báo và cảnh báo.

R15.0 – Premium Experience Integration

- Hoàn thiện UI/UX.
- Đồng bộ toàn bộ hệ thống.
- Kiểm thử hồi quy.
- Tối ưu hiệu năng tổng thể.

Mỗi phiên bản phải có APK, commit, checkpoint, báo cáo và bằng chứng kiểm thử riêng trước khi chuyển sang phiên bản tiếp theo.

12. Quyền hạn và bàn giao

- Chủ động triển khai trong phạm vi MASTER TASK.
- Không cần chờ người dùng duyệt từng thay đổi nhỏ.
- Không tự mua credits.
- Không thay đổi credentials hoặc commit API key.
- Không force push.
- Không merge main.
- Không ghi đè APK cũ.
- Cập nhật AUTO_PROGRESS.md sau mỗi checkpoint.
- Nếu đọc được hạn mức, bảo toàn khoảng 15% để xử lý lỗi và bàn giao.
- Nếu gặp giới hạn quyền truy cập hoặc SDK, lưu checkpoint và báo rõ.
- Không báo hoàn thành nếu chưa build và kiểm thử.

Bắt đầu triển khai ngay từ R14.7, tiếp tục tuần tự đến R15.0 trong phạm vi hạn mức và quyền hiện có.

> Nguồn: prompt người dùng giao Codex ngày 14/12/2026, lưu lại để các phiên sau đọc được.
