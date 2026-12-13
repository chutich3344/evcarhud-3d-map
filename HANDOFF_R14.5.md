# EVCarHUD V92R14.5 · HERE Premium Navigation

Ngày 13/12/2026 • Nhánh `chatgpt/v92r14-5-here-premium` • Nền R14.4 `227f1d8`

Bản thử nghiệm cục bộ **4.12.5 (481)**. Package `com.evcarhud.map3d.pure` cập nhật tại chỗ R14.4 khi cùng chữ ký. Android 7.0 trở lên. Giữ HERE Explore 4.28.2.0.362203. APK debug có cấu hình HERE lúc build, chỉ chia sẻ trong phạm vi thử nghiệm được phép. Không đưa APK, file cấu hình hoặc bằng chứng vị trí lên Git.

- [APK nội bộ](artifacts/HERE-R14.5-debug.apk) đã xác minh chữ ký v2. SHA-256 `A2542D1CFF82712342B70195F2B84A5366E389464B3FF134CD06B1ED91DAB9F1`.
- SHA-256 APK R14.4 trước và sau vẫn là `DB5DA7E6BC349A38EE5F1A52A46E779DD7B151BD3BCABFC96295CBD8A2F50F92`.

## Thay đổi

- Trong trình xử lý `map.setOnTouchListener` của `Drive`, R14.4 ngắt chế độ bám khi người dùng di chuyển bản đồ nhưng thiếu lịch khôi phục. `FollowController` quản lý thời gian từ khi nhả tay, tạm ngưng khi chạm tiếp và chỉ tự trở về khi dẫn đường hoặc mô phỏng. Khi quay về, nội suy tâm, góc ngắn nhất, độ nghiêng và khoảng cách theo vị trí SUV đang di chuyển. Nút Về xe bắt đầu ngay, thời lượng thiết kế 360 ms. Tự quay về sau 8 giây, thời lượng 850 ms. Mức zoom có giới hạn 0,35–5 lần khoảng cách cơ sở, có thể thay đổi khi chuyển City và Xa lộ.
- `Drive.onLocationChanged` và `Track.Motion` phân biệt nhiễu khi dừng với các bước ngắn liên tiếp cùng hướng. Nếu GPS thiếu vận tốc, đo từ hai mẫu liên tiếp. `Drive.doFrame` tiếp tục cập nhật xe khi người dùng kéo bản đồ. Sau khi bắt lại tuyến, hoàn tất nội suy về tuyến trước khi dùng quãng đường dọc tuyến. Dùng các đỉnh gốc HERE, không tự vẽ làn. Sau 5 giây thiếu fix mới, ngưng chỉ dẫn theo GPS.
- HUD gọn hơn, tách hướng rẽ và khoảng cách, thanh tiến trình, bảng mô phỏng thu gọn, nút Hủy cùng hàng với thông tin GPS. Giữ hai biển tốc độ. Phần yêu cầu P1 nhận được dừng ở chữ “Hỗ”. Chỉ đánh giá phần đã nhận.
- Tệp chính ở `android/pure/src/main/java/com/evcarhud/map3d/pure/`. Build bằng JDK 17 và `android\gradlew.bat -p android :pure:assembleDebug :pure:assembleDebugAndroidTest --offline`. Bài thử hai ngón nằm riêng trong androidTest.

## Kiểm thử cục bộ

AVD VF7_2_3_Screen, Android 13, 2560 × 1600, SwiftShader. Điểm đầu giả lập trên Lê Thánh Tôn, đích Chợ Bến Thành lưu trong Lịch sử. Kết quả phía dưới lấy từ nhóm `rc-*` của APK đã lưu. Các tệp `hud-*`, `p0-*`, `final-*`, `replay-final-*` là các vòng phát triển trước đó.

- [R14.4 sau kéo](artifacts/R145/r144-pan10.png) và [R14.5 sau kéo](artifacts/R145/rc-pan10.png) chụp khoảng 10 giây sau khi thả tay. Cùng AVD, tuyến, hướng di chuyển và mô phỏng 1×. R14.4 vẫn tự do, xe đã ra khỏi khung. R14.5 bắt đầu bám lại sau 8,000 giây, hoàn tất sau 850 ms. Xe đi thêm 111 m trong lúc tạm ngưng bám. Tọa độ và thời điểm chụp không trùng tuyệt đối.
- [Bài thử đa điểm](artifacts/R145/rc-probe.log) đạt 12/12 kiểm tra. Chụm và xoay được SDK tiếp nhận, camera quay về sau 8,016 giây. Khoảng cách camera 109,69 m trước và 112,02 m sau. Về xe bắt đầu ngay và ổn định sau 370 ms. Đổi 2D/3D giữ tuyến, 1×/2×/4× tiếp tục chạy. Xem trước tuyến không tự quay về. [Hai lựa chọn HERE trả về cho Chợ Bến Thành](artifacts/R145/rc-preview.png).
- [GPS giả lập](artifacts/R145/rc-gps.log) có 26 mẫu. Camera bắt đầu trở lại sau 8,014 giây, xe đi thêm 102 m khi camera tự do. Các mẫu 17–20 giữ 0 km/h, mẫu 21 lệch khoảng 39 m chuyển sang `free` và dừng hướng dẫn. Mất tín hiệu 8,606 giây rồi nối lại ở mẫu 22. Mẫu 23 giữ vị trí để lọc nhiễu, mẫu 24–26 đều báo 10 km/h. Ở vòng trước, xe chạy chậm có lúc hiển thị 0 rồi 20 km/h. Chuỗi giả lập có bước nhảy chủ động, không dùng để suy ra độ chính xác thực địa.
- [Dừng](artifacts/R145/rc-gps-stop.png) · [Lệch tuyến](artifacts/R145/rc-gps-off.png) · [Mất GPS](artifacts/R145/rc-gps-stale.png) · [Khôi phục](artifacts/R145/rc-gps-restore.png)
- [Replay JVM](artifacts/R145/replay-slow.txt) kiểm tra nhả tay, giữ tay, ngắt quá trình quay lại, góc qua 0°, dừng xe, di chuyển chậm và khớp tuyến. Các dòng RMSE so với công thức R14.2 không đo mức tăng so với R14.4. Với chu kỳ GPS 2 giây, bài thử 15 m/s vẫn có độ trễ hiển thị tới 30,26 m.
- Có thể chạy lại trên AVD chuyên kiểm thử đã có tuyến trong Lịch sử, cùng độ phân giải và cổng 5554, đã cài APK ứng dụng và APK androidTest, quyền GPS chính xác. Từ thư mục dự án chạy `python artifacts/R145/avd-replay.py ten_luot_moi`. Script dùng tọa độ chạm cố định cho AVD này, cần HERE trực tuyến để lấy tuyến và khôi phục quyền mock của shell về mặc định sau lượt chạy.

## Tốc độ hiển thị

[Phép đo](artifacts/R145/measure.py) lấy các khoảng giữa thời điểm trình bày của SurfaceView HERE trong 3 giây gần nhất từ SurfaceFlinger. P95 theo thứ hạng gần nhất. Mẫu ngắn, số khung hình của lớp bản đồ khác với tần số callback Choreographer. Chỉ đối chiếu 1× cùng chế độ đêm. Thời điểm tương tác, tải máy và cache có thể khác nhau.

| Bản và chế độ | Khoảng khung hình | FPS | Trung bình (ms) | P95 (ms) |
| --- | ---: | ---: | ---: | ---: |
| R14.4 1× | 39 | 13,36 | 74,83 | 103,81 |
| [R14.5 1×](artifacts/R145/rc-sim.png) | 43 | 14,62 | 68,40 | 90,76 |
| [R14.5 2×](artifacts/R145/rc-2x.png) | 31 | 10,65 | 93,92 | 205,35 |
| [R14.5 4× ngày](artifacts/R145/rc-4x.png) | 32 | 11,00 | 90,89 | 186,00 |

Chưa có bằng chứng đạt 30 FPS bền vững hoặc tăng 30% chất lượng tổng thể. Chưa đo trên điện thoại thật, khi chạy dài, khi máy nóng hoặc khi GPS bị che khuất. HERE Explore vẫn có thể khớp sai trên đường song song. Chưa tự tính lại tuyến và chưa có TTS riêng.

## Cần kiểm tra trên điện thoại

1. Khi đang đỗ, chạy mô phỏng 1×/2×/4×, kéo và xoay, giữ tay trên 8 giây, thả tay rồi thử Về xe. Kiểm tra đổi 2D/3D, chế độ sáng tối và bố cục ngang dọc.
2. Nhờ hành khách quan sát khi chạy chậm, dừng đèn đỏ, ra khỏi hầm, vào đường gom hoặc rời tuyến. Ghi lại thời điểm nếu SUV rung, nhảy, quay sai hoặc chậm bám.
3. Kiểm tra FPS và nhiệt độ khi dẫn đường đủ lâu trên OPPO. Đánh giá riêng màn hình nhỏ, cỡ chữ lớn và độ trễ sau khi GPS phục hồi.
