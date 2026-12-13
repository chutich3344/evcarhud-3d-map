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
- Điểm thử 106.699,10.737 gần đường Nguyễn Hữu Thọ, không phải điểm đã xác nhận trên Nguyễn Văn Linh. Tại lần đầu tile chưa tải, ảnh bản đồ trống. Lần sau có tile sau khi khôi phục kết nối. Xem phần đính chính và điểm Nguyễn Văn Linh đã xác nhận bên dưới.

## Chưa đạt hoặc chưa kiểm chứng
Chưa có ground truth để đo 50% lệch tuyến hoặc 70% vạch chồng chéo. Map matching topology, đường gom song song, cầu/hầm, sai tuyến và reroute cần kiểm thử thực địa. Hình học có thể còn trùng, HERE/OSM lệch nhau, xe hoặc tuyến có thể sai làn. Chưa chứng minh khắc phục mất lane toàn quốc. Chưa có kết quả 30 phút, GPS thật, FPS OPPO, nhiệt hoặc 30% điểm tổng hợp. R15/R16 chưa được thực hiện.

## Kiểm thử bổ sung map matching
Giới hạn bán kính gắn GPS vào tuyến còn tối đa 6m, yêu cầu đang chuyển động, heading phù hợp và hình học đường có ứng viên rõ ràng. Nếu thiếu dữ liệu, có đường song song hoặc hai tầng mơ hồ, giữ tọa độ GPS và vẫn kiểm tra đi sai tuyến. Kiểm thử tổng hợp trong WebView cho một đường hợp lệ true, ngược chiều false, hai đường song song false, thiếu dữ liệu false. Unit test thêm cầu chồng đường cùng vị trí false. Không xác nhận phân làn thực tế.

Ba fix tổng hợp lệch khoảng 109m được đánh dấu raw-uncertain. Lần thứ ba kích hoạt tính lại tuyến từ tọa độ GPS, hàm routing được thay bằng stub nên chưa kiểm thử mạng HERE. [Log](offroute.json). Kiểm thử nội suy GPS trực tiếp trong WebView 19 frame, heading 359 qua 1 độ, một cập nhật khi đứng yên. [Log](gps-motion-final.json).

Mẫu cuối có 191 cập nhật trên 191 frame, p95 khoảng cập nhật 81,8ms, số frame dài hơn 50ms 54/190. So với R12 68/168, tỷ lệ giảm khoảng 29,8%, chưa đạt 30%, các mẫu đều ngắn và có thể dao động. [Mẫu](r14-match-motion.json).

## Hình học HERE và phép đo đối chiếu bổ sung
Bản kế tiếp giữ nguyên toàn bộ đỉnh route HERE, không chiếu tuyến sang tim OSM hoặc bo góc khi chưa có biên đường xác thực. Khi GPS đã match tin cậy và điểm trước/sau cùng một đoạn đi tới ngắn, nội suy đi qua các đỉnh HERE để hạn chế cắt góc. Unit test kiểm tra rẽ 90 độ và từ chối đoạn ngược chiều. Khi không đủ điều kiện, nội suy theo đường thẳng giữa hai fix, vẫn có thể không theo mặt đường.

Tập hai tuyến HERE được lấy mẫu gần 5m và so với bề rộng đường OSM ước tính gần nhất, có xét hướng. R12 có 68/858 và 75/864 điểm ngoài bề rộng, bản giữ HERE có 129/855 và 136/861. Khoảng cách trung bình tới tim OSM ước tính tăng từ 2,07 lên 3,02m và 1,85 lên 2,79m. R12 đã chiếu tuyến về tim OSM, do đó phép đo thiên về R12. Bề rộng OSM nhiều nơi là ước tính, dữ liệu này không phải khảo sát mặt đường hay ground truth làn, không thể suy ra phiên bản nào đúng thực địa. Đây là cảnh báo lệch hình học chưa được giải quyết, không đạt mục tiêu giảm 50%.

Phép đếm giao cắt hình học nghiêm ngặt giữa các đoạn vạch của những đường khác nhau, cùng tầng, trên 12 vùng OSM đóng gói đều bằng 0 ở cả R12 lẫn R14. Chỉ số này bỏ sót tiếp xúc đầu mút, chồng gần nhau, lỗi trong cùng một way, tile ngoài corridor và các lỗi hiển thị. Không có mẫu lỗi dương tính để chứng minh giảm 70%.

Ảnh cùng góc của bản giữ HERE [R12](r12-fixed.png), [R14](r14-here-fixed.png). Video bản trước phần sửa telemetry [R14](r14-here-video.mp4). GPS dự đoán ngắn hạn chưa triển khai, chưa có dữ liệu đo GPS thực, số frame khựng thay đổi nhiều giữa các lần chạy.

## APK checkpoint giữ HERE sau hiệu chỉnh debug
Kết quả trên APK cuối, 183 cập nhật xe / 183 frame trong mẫu mô phỏng 1x. Khoảng frame trung bình 55,2ms, p95 83,2ms, 67/182 khoảng frame trên 50ms, so với R12 68/168. Tỷ lệ giảm khoảng 9%, chưa đạt giảm 30%. Đây là một phép đo 10 giây trên giả lập SwiftShader. GPS nội suy và đi sai tuyến bằng dữ liệu tổng hợp chạy lại trên APK này. [Log frame](r14-saved-motion.json), [log GPS](gps-motion-saved.json), [log reroute](offroute-saved.json).

## Đính chính vị trí và kiểm thử tile
Điểm 106.699,10.737 là khu vực Nguyễn Hữu Thọ. Đã kiểm tra lại tại 106.70681,10.72848 thuộc đoạn tuyến HERE ghi tên Nguyễn Văn Linh. Khi tile tải xong, có 245 đường được dựng nhưng 0 đường có thuộc tính số làn. Ảnh so sánh cùng tâm, zoom 19,3085, nghiêng 58,0588°, hướng 90°, padding 300/0/0/0 [R12](r12-nvl-fixed.png), [R14](r14-nvl-fixed.png). Ảnh đặt chỉ số mô phỏng trực tiếp để cố định camera, phần tên đường và chỉ dẫn có thể chưa cập nhật, không dùng để đánh giá chỉ dẫn. Chưa biết vạch làn thực tế.

Sửa bộ lọc loại trùng gây mất đường song song cách 5,5m trong ca tổng hợp. Ngưỡng 2m vẫn là heuristic, có thể bỏ sót trùng hoặc gộp nhầm ở tình huống khác. Dữ liệu cũ được giữ nếu tile mới rỗng. Khi tile hoàn tất tại cùng vị trí, thay đổi revision sẽ kích hoạt cập nhật. Unit test xác nhận và 8 giây đứng yên trong giả lập epoch không tăng. Chưa xác nhận chuyển tile trên mọi tuyến.

Cùng AVD, hai tuyến HERE riêng biệt, mỗi mẫu khoảng 10 giây, không quay, ứng dụng chạy tuần tự, cùng tuyến/hệ số. Tile và tải hệ thống có thể khác ở mỗi lần, mỗi trường hợp chỉ có một mẫu.

| Tuyến, tốc độ | R12 FPS | R14 FPS | R12 p95 khung ms | R14 p95 khung ms | R12 % khung >50ms | R14 % khung >50ms |
|---|---:|---:|---:|---:|---:|---:|
| Nguyễn Hữu Thọ – Nguyễn Văn Linh, 1x | 21,0 | 23,4 | 66,7 | 50,1 | 19,0 | 9,8 |
| Cùng tuyến, 4x | 18,2 | 19,1 | 83,4 | 100,0 | 27,3 | 21,8 |
| Nội đô, 1x | 21,1 | 20,9 | 66,7 | 66,7 | 19,3 | 17,1 |
| Nội đô, 4x | 20,2 | 20,1 | 83,3 | 83,4 | 24,4 | 20,3 |

Các số này không chứng minh 30% cải thiện tổng hợp hoặc FPS điện thoại. Hai tuyến thử đã được chọn để kiểm tra, không khẳng định trùng lộ trình trong video gốc.

Ảnh so sánh Nguyễn Văn Linh dùng lệnh đặt chỉ số mô phỏng tới đoạn 28, không phải ảnh quá trình hướng dẫn liên tục. Video mô phỏng [tuyến Quận 7 4x](q7-video.mp4) chạy từ đầu tới đoạn 28, gồm Nguyễn Hữu Thọ và tới đoạn HERE ghi tên Nguyễn Văn Linh. Các file q7/inner 1x/4x là log từng lần đo.

Đo hàm trên một mẫu R14, setCarPosition trung bình 0,655ms, tối đa 15,1ms, chưa bao gồm thời gian GPU toàn khung. Thử tỉ lệ canvas 0,76 và 0,60 cho 215 và 195 frame trong các mẫu ngắn, không chứng minh hạ độ phân giải cải thiện. Không đổi chất lượng theo kết quả này.

## Chạy trọn tuyến Quận 7
Mô phỏng 4x đi đến gần cuối tuyến HERE 3,37km, 56 mẫu cách nhau khoảng một giây, chỉ số đoạn tối đa 51/53 rồi ứng dụng kết thúc hành trình. 49 mẫu báo ready và 7 báo loading, 56/56 mẫu không có thông tin số làn trong đường đang dựng. Khoảng cách lớn nhất tới tim đường gần nhất là 4,28m. 0 mẫu nằm ngoài bề rộng ước tính của đường gần nhất và 0 mẫu thiếu ứng viên, nhưng phép đo không xét hướng, tầng hay độ cũ dữ liệu, bề rộng có thể do mặc định. Kết quả không chứng minh xe ở đúng làn hoặc hoàn thành tiêu chí 50%. [Log](q7-full.json).

## Nguyên nhân chu kỳ GPS native và bản vá
Kiểm tra @capacitor/geolocation 6.1.1 cho thấy Android LocationRequest.Builder được tạo với chu kỳ 10.000ms. Tham số minimumUpdateInterval=950ms tại WebView chỉ đặt giới hạn dưới, không thay đổi chu kỳ yêu cầu chính. Android dumpsys của cùng giả lập ghi yêu cầu cũ 10 giây, sau bản vá ghi 1 giây, độ chính xác cao. [Log Android](native-cadence-system.log).

Bản sao plugin Android 6.1.1 trong vendor giữ giấy phép gốc. Android settings chọn bản sao này, yêu cầu 1–10 giây theo cấu hình, đồng thời giới hạn batching ở cùng chu kỳ. Đây là sửa cấu hình yêu cầu, không bảo đảm hệ điều hành hoặc thiết bị luôn phát fix mỗi giây. GPS 1Hz có thể tăng tiêu thụ pin, chưa đo pin hoặc nhiệt. Manifest chỉ khai báo vị trí foreground, chưa xác nhận định vị khi chạy nền hoặc chế độ tiết kiệm pin.

Trên giả lập, bơm 15 vị trí test provider cách nhau khoảng 1 giây, plugin cũ nhận 15/15 và plugin mới 15/15. Vì mock làm plugin cũ cũng nhận nhanh, phép thử không chứng minh đã giải quyết tình trạng vài giây ngoài thực tế. [Trước](native-cadence-r12.json), [sau](native-cadence-r14.json). GPS test provider khi tắt Wi-Fi và dữ liệu di động vẫn nhận 5 điểm, loại một điểm nhảy và nhận lại vị trí sau mất tín hiệu. Chưa kiểm tra GPS thực. Reroute bằng stub và mô phỏng 1x được thử lại trên APK mới.

Do R13 và R14 chưa vượt các tiêu chí P0, R15 và R16 chưa được triển khai. Video 30 phút chưa hoàn tất, thử bền trước bản GPS native mới mới có 60 giây, chỉ là dữ liệu thăm dò.

## Điều chỉnh khôi phục GPS lệch xa
Giới hạn tốc độ đồng bộ hình ảnh với fix mới khi khoảng cách lớn, thời gian chuyển tối đa 30 giây, đồng thời hiện thông báo đồng bộ khi khoảng lệch vượt 40m. Khi ứng dụng xuống nền, hủy hoạt ảnh cũ để tránh áp ngay điểm cuối khi trở lại. GPS raw vẫn là đầu vào reroute. Trên WebView giả lập, điểm đích tổng hợp cách khoảng 109m tạo chuyển tiếp khoảng 6 giây. Sau 1,5 giây đã đi khoảng 16,8m và hiện thông báo, sau 9 giây đã đến điểm và hết cảnh báo. [Log](gps-recovery-correction.json). Đây là ca trực tiếp tại lớp hiển thị, không chứng minh GPS thật hoặc đường đi giữa hai điểm luôn hợp lệ. Nếu fix đến liên tục khi lệch lớn, xe hiển thị có thể trễ so với vị trí thực.

Thử Android Home rồi mở lại trong giả lập khi đang chuyển tiếp, document.hidden lần lượt true/false, hoạt ảnh bị hủy và không tự nhảy tới điểm cuối, watcher vẫn báo hoạt động. [Log](gps-background.json). Chưa chứng minh nhận GPS trong nền, hồi phục sau tiến trình bị hệ thống dừng hoặc tiết kiệm pin.

## Giới hạn phương pháp chấm điểm
Trọng số bảy hạng mục đã có từ yêu cầu, nhưng thang điểm định lượng thống nhất cho từng hạng mục và ground truth mặt đường chưa được chốt trước khi sửa R13. Vì vậy không tính điểm tổng hợp hay tuyên bố cải thiện 30%. Các phép đo bổ sung về lane và route chỉ là công cụ chẩn đoán, không thay thế đánh giá độc lập. Cần xác lập tập dữ liệu có tham chiếu cùng bộ quy tắc chấm trước vòng phát triển tiếp theo.

## Kiểm thử bền trên APK GPS recovery
Đã bắt đầu chạy tuyến Quận 7 1x trên giả lập. Một mẫu tại khoảng 30 giây ghi 646 frame RAF, 98 khoảng frame trên 50ms, PSS tiến trình 219.070 KB và mô phỏng đang chạy. Đã dừng khi hạn mức 5 giờ gần ngưỡng checkpoint. Chưa chạy đủ 30 phút, chưa có cơ sở kết luận memory leak, pin hoặc nhiệt. [Log](endurance-gps-recovery.jsonl).
