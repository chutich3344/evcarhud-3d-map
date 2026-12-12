# Kiểm thử EVCarHUD V92R8 · 4.6.9

Thực hiện đêm 12–13/12/2026, giờ Việt Nam. PASS chỉ áp dụng cho tình huống đã quan sát. Mô phỏng không chứng minh độ chính xác ngoài đường hay mức tương đương AMAP.

## Thiết bị và quy trình

- AVD VF7_2_3_Screen, API 33, x86_64, màn hình 2560 × 1600, WebView 1280 × 744 CSS px. Chạy headless, snapshot tắt, chế độ read-only, SwiftShader, WHPX. Dùng ADB, WebView DevTools và ảnh màn hình ADB. Ảnh DevTools trực tiếp bị thiếu lớp WebGL nên loại bỏ.
- Sao lưu `H:\Projects\R7-local-20261212233624`, 5.823 tệp, không có tệp sao chép lỗi. So khớp SHA-256 index.html. Tạo nhánh R8 trước khi sửa. Bản sao có cấu hình riêng, không công bố.
- Build R7 từ assets đã đồng bộ thay vì sử dụng APK v4.5.1 cũ. Chụp Reality tại zoom 19, pitch 59°, padding trên 235 CSS px, đặt vị trí và hướng theo tim đường OSM. Chụp lại cùng tham số ở R8. Dữ liệu nền và nhà tải bất đồng bộ nên số công trình tại thời điểm chụp có thể khác.
- Lấy tuyến thật từ HERE qua WebView, từ 106.723, 10.7979 đến 106.7525, 10.79764. Phát lại phản hồi đã chuẩn hóa để so sánh các bản dựng. Sử dụng sự kiện touch qua DevTools cho bản đồ và tay nắm, kích hoạt nút DOM cho các điều khiển. Tua đến đoạn rẽ bằng chỉ số polyline khi thử giao lộ.
- Android debug build offline với JBR 17.0.14, Gradle 8.2.1, AGP 8.2.1, compile/target 34. Kiểm tra chữ ký bằng apksigner và so sánh hash các assets đã đóng gói.

## Ảnh thực tế

| Vị trí | R7 | R8 | Quan sát |
|---|---|---|---|
| Mai Chí Thọ | [R7](evidence-v92r8/beforemai.png) | [R8](evidence-v92r8/aftermai.png) | Vạch làn và mép đường rõ hơn. Một số đường nhánh còn chồng nét. |
| Xa Lộ Hà Nội, OSM ghi Võ Nguyên Giáp | [R7](evidence-v92r8/beforexl.png) | [R8](evidence-v92r8/afterxl.png) | Đường song hành, có tuyến metro bên trái. |
| Ga An Phú | [R7](evidence-v92r8/beforega.png) | [R8](evidence-v92r8/afterga.png) | Mái, trụ và ray tại vị trí công trình OSM 1046206881. |
| Cầu Sài Gòn | [R7](evidence-v92r8/beforecau.png) | [R8](evidence-v92r8/aftercau.png) | Mặt cầu, mép, trụ và ray song song. Mặt cầu giả lập cao tối đa 12 m. |

Xem [phương án tuyến](evidence-v92r8/choices.png), [chi tiết](evidence-v92r8/steps.png), [ghim từng chặng](evidence-v92r8/collapsed.png), [1×](evidence-v92r8/sim1.png), [2×](evidence-v92r8/sim2.png), [4×](evidence-v92r8/sim4.png), [giao lộ](evidence-v92r8/curve0.png) và [nhánh rẽ](evidence-v92r8/curve3.png).

## Kết quả

| Hạng mục | Kết quả | Bằng chứng, phạm vi |
|---|---|---|
| Build, chữ ký, cài và mở | PASS | assembleDebug, chữ ký v2, ADB cài thành công, package 4.6.9 (469). Hash của HTML, JS Reality, CSS, dữ liệu OSM và cấu hình web local trùng APK. |
| Audit R7 | PASS | WebView có 280–680 feature transportation khi lấy mẫu nhưng mảng đường R7 bằng 0. Mẫu tile kiểm tra thuộc tính lanes không có số làn. R7 bỏ qua cầu, đường thiếu lanes hoặc thiếu phân bổ hướng. Overpass GET trả 406 từ máy kiểm thử, chưa chứng minh mọi POST của R7 đều lỗi. API OSM map trả 200. |
| Hình học | PASS có giới hạn | node test-reality.cjs kiểm tra số hữu hạn, vòng khép kín, bề rộng, vạch độc lập, loại hầm, loại cây, kiểm tra chiều, đường song hành, vòng xoay và nút giao tổng hợp. Trong 1.749 đường, 405 có số làn từ tags. Các đường khác dùng ước lượng. |
| Đúng làn thực tế mọi nơi | CHƯA ĐẠT | Thiếu tags, mô hình hóa vạch giữa thay vì hình học đầy đủ cho mọi dải phân cách. Nút nhập phức tạp còn giao nét. Không phát chỉ dẫn chuyển làn từ lớp này. |
| HERE Routing | PASS | HTTP 200, 2 tuyến dài 4.118 và 4.137 m, 64 và 68 điểm, 4 và 7 chặng. R7 loại nhầm một tuyến do hai đường gần nhau. Lượt đầu từng timeout, tăng thời gian chờ lần đầu lên tối đa 45 giây. |
| OSRM dự phòng | PASS trên bản trung gian | Quan sát một tuyến dài 4.119,8 m, 69 điểm, 6 chặng khi HERE timeout. Không kiểm tra mất mạng hoàn toàn. |
| Bảng kéo | PASS | Kéo 246 → 720 → 246 → 142 → 246 → 720 CSS px. Bấm chặng thứ hai thu bảng và ghim vị trí. Nút Bắt đầu ở đáy. |
| Đổi tuyến | PASS | Bấm thẻ đổi 0 → 1, chạm tuyến thay thế trên bản đồ đổi 1 → 0. Kiểm tra khi dùng Reality. |
| Xe và camera | PASS có giới hạn | SUV dựng mới, vòng cyan, đèn đỏ, bỏ lỗi quay ngược và xuyên xe. Ảnh follow trên cầu cho thấy tâm xe gần 2/3 chiều cao vùng ứng dụng. Chưa đo đầy đủ khi dừng đèn đỏ, đi cao tốc và qua các tòa nhà cao. |
| Cầu và ga | PASS minh họa | Dùng hình chiếu ngang OSM, kết cấu và cao độ ước tính. Không có mô hình khảo sát độ cao hoặc đồng bộ tất cả cầu vượt. |
| Đèn tín hiệu và traffic | CHƯA XÁC MINH | Không có nguồn đủ tin cậy để đếm đèn. Không hiển thị số giả. Giữ lớp HERE Traffic, chưa kiểm chứng mã màu trực tiếp theo từng chặng. |
| Nhãn và cây | MỘT PHẦN | Vùng cấm cây tính theo nửa bề rộng cộng 6 m. Ưu tiên tên tiếng Việt, màu trắng và tăng khoảng cách nhãn. Còn có thể lặp giữa các đường song hành. |
| Mô phỏng, 2D/3D và follow | PASS | Tốc độ 1×, 2×, 4× có tiến độ khác nhau. Nút zoom giảm từ 19,4 xuống 18,4, nút follow khôi phục 19,4. Chuyển 2D về 16,8 và pitch 0°, trở lại 3D ở 19,4 và 58°. Chưa thử đầy đủ xoay và pinch hai ngón. |
| Khớp tuyến và rẽ | MỘT PHẦN | Đã sửa đứt đoạn dốc cầu, hướng xe, xuyên thân và mất xe sau thay đổi depth. Chiếu toàn chặng cùng tên và chiều trên cầu. Bo đỉnh nhẹ với sai lệch giữa đường cong và đỉnh gốc tối đa 0,85 m sau khi khớp. Nhánh Mai Chí Thọ còn đoạn lệch tâm và chuyển hướng gắt. Chưa xác nhận mọi giao cắt khác tầng. |
| Giới hạn tốc độ | PASS trên replay HERE | Hai tuyến có 13 span mỗi tuyến, quan sát chuyển từ 80 sang 60 km/h. Giữ hai bong bóng và thông báo tên đường. Dữ liệu provider chưa đối chiếu biển báo thực địa. |
| HERE Search | MỘT PHẦN | “Cầu Sài Gòn” trả 3 kết quả, “Mai Chí Thọ” trả 1. Chuỗi dài kèm thành phố gặp AbortError với timeout 6,5 giây. |
| Rerouting | MỘT PHẦN | Kiểm tra trực tiếp logic với 3 mẫu lệch tuyến. Lần 66,7 m giữ tuyến cũ, lần 81,8 m chuyển sang tuyến HERE mới. Chưa thử nối tiếp từ cảm biến thật. |
| GPS hệ điều hành | FAIL trên AVD | Có quyền chính xác, watch Capacitor đăng ký thành công, ADB geo fix trả OK nhưng dumpsys location vẫn báo last location null. Không hạ ngưỡng kiểm tra độ chính xác. |
| Phát lại GPS ở WebView | PASS | Năm mẫu đưa trực tiếp vào handleGPSFix ở 13,5 m/s hiển thị 49 km/h. Không dùng làm bằng chứng GPS Android. |
| TTS tiếng Việt, HERE Native | CHƯA XÁC MINH | Giữ mã TTS và bridge native. Bridge báo sẵn sàng. Chưa nghe xác nhận tiếng nói hoặc thử toàn bộ chế độ native. |

## Hiệu năng và ổn định

Bộ đếm render MapLibre lấy mẫu theo cửa sổ 2 giây, không phải phép đo frame time của toàn hệ thống. Phiên bản trung gian có mẫu 7,5 FPS. Sau tối ưu, canvas rộng 1.728 px thay vì 2.560 px. Lần chạy cuối đo 18,0 / 18,8 / 18,3 FPS ở 1× / 2× / 4× trên cầu, 22,7–25,0 FPS ở đoạn rẽ, còn 11 FPS khi zoom. Chưa ổn định 30 FPS. Mẫu dumpsys meminfo của tiến trình ứng dụng có PSS 248.190 KB, RSS 384.868 KB. Không bao gồm toàn bộ tiến trình WebView tách riêng.

Không ghi nhận ngoại lệ JavaScript không bắt được qua Runtime.exceptionThrown trong lượt replay cuối. Không thấy ứng dụng đóng trong chuỗi này. Chưa chạy thử kéo dài, chưa loại trừ lỗi GPU, rò bộ nhớ hoặc lỗi chỉ xuất hiện trên xe. Ảnh so sánh không chứng minh đạt chất lượng AMAP.

## Bàn giao

- APK nội bộ tại `H:\Projects\evcarhud-3d-map\android\app\build\outputs\apk\debug\app-debug.apk`, 160.661.377 byte.
- SHA-256 `3FBA3452357E737A0D6A7EE2D65D21C21FFA163737F8AF224E7DD7E6866A494B`.
- Xem [thay đổi và giấy phép dữ liệu](CHANGELOG_V92R8.md). Cấu hình HERE local, APK và bản sao lưu không đưa vào commit.
