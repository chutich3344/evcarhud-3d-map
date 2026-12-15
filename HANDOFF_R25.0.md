# EVCarHUD R25.0 · Driving Reality

15/12/2026 · Issue #5 · Auto Runner V1.1 (Codex) · nhánh `chatgpt/v92r14-7-premium-reality-2` · nền R24.0 `40eb6f0`

[APK debug 4.23.0 (496)](artifacts/HERE-R25.0-496-test.apk) · [A/B cùng camera](artifacts/R250/Compare.html) · [Số đo](artifacts/R250/benchmark.txt) · [R22](artifacts/R250/R22-events-250.mp4) và [R25](artifacts/R250/R25-final.mp4) mô phỏng 4×.

## Quyết định

- Giữ HERE Explore 4.28.2. Viền ở zoom 18 giảm từ 1,9 xuống 1 đơn vị với đường chính, từ 1,5 xuống 0,6 với đường phụ. Tách năm sắc độ mặt đường, tăng tương phản chữ với quầng nhãn. Bề rộng đường, tầng và thuộc tính cầu/hầm do HERE cung cấp. Không tạo thêm làn, dải phân cách hay vạch qua đường.
- Tuyến chính cyan 5 dp, viền 1,4 dp khi tắt traffic. Giữ 3,5 dp khi bật traffic. Mũi tên rẽ nhỏ hơn, xanh đậm ban ngày và trắng ban đêm. Thẻ tuyến vẫn giữ quãng hẻm và trục đường chính trong ba dòng. Giảm tương phản tường và viền nhà, cho nhà xa mờ sớm hơn. Bản thử đầu làm cảnh đêm tối thêm 10–16% nên đã bù sáng mái nhà.
- Tiếp quản hai tệp PoiGate chưa được Git theo dõi từ chu kỳ trước. Khi theo xe, ẩn POI trên 12 km/h với GPS tốt. Chỉ hiện lại khi dưới 5 km/h đủ 8 giây liên tục có GPS tốt. Mất tín hiệu hoặc tạm dừng ứng dụng sẽ ngắt bộ đếm. Trong dẫn đường, mô phỏng hoặc khi nhìn xa trên 1.250 m luôn ẩn POI. Không đổi Track hay lọc fix.
- Khi GPS yếu hoặc mất, hoãn báo cầu/hầm. Chờ hết thông báo phục hồi 2,6 giây rồi xét lại khoảng cách trước khi đánh dấu đã báo. Test thuần kiểm tra cả hai nhánh. Cảnh thật trong hầm chưa thử.
- Sửa công cụ build để lỗi Gradle dừng trước khi cài APK cũ. Đặt thời điểm mẫu làn mô phỏng trước khi HUD đọc. Bài định tuyến chụp trong cửa sổ thông báo và đối chiếu từng đỉnh HERE với polyline cùng vị trí theo quãng đường. Báo cáo ảnh loại cảnh lệch camera và bỏ nhãn SwiftShader cố định.

## Kết quả trên emulator VF7 2560×1600, GPU host

SHA-256 `1BA2CBE63D8D924EB5A40EDCF7FADBBCCF9C7242C3691C1239E66FFBC4551670`, 159.225.584 byte. Build offline, cài và chữ ký v2 PASS. Khóa Runner thuộc Codex, SHA-256 R22–R24 khớp bàn giao.

A/B xen kẽ ba vòng với R22 build 493, benchmark 8,5 giây, không quay màn hình trong lúc đo. Cả hai tắt bóng và tiết kiệm pin. FPS và phân vị khoảng cách hai khung lấy từ SurfaceFlinger trong cửa sổ 3 giây. Số trong bảng là trung vị ba lượt.

| Chỉ số | R22 | R25 |
|---|---:|---:|
| FPS | 40,03 | 40,02 |
| P5 / P95 (ms) | 9,45 / 45,46 | 10,43 / 44,33 |
| CPU tiến trình (ms) | 2.371 | 2.755 |
| PSS (kB) | 215.233 | 209.368 |

CPU trung vị +16,2%. Từng cặp 2.300→2.283, 2.371→2.763, 2.757→2.755 ms. Không kết luận chi phí riêng R25 từ ba lượt này. Camera động và kích thước xe đã đổi từ R24. Ảnh tĩnh cùng camera gồm 9 cặp JPG và 2 vùng phóng to trong HTML. Độ chói tuyến tính trung bình toàn khung ngày 3D +5,1%, ngày góc xa +7,1%, ngày 2D +0,4%, đêm 3D +7,5%, đêm góc xa +7,0%, đêm 2D −2,7%. Nhãn, tuyến, logo HERE hiển thị trên ảnh VF7. Không suy rộng khả năng đọc dưới nắng.

- PASS 145 kiểm tra Java, Replay, events 6/6. Video 30 giây theo lệnh, thời lượng tệp R22 29,97 s và R25 28,83 s. Ùn tắc và làn trong video events là dữ liệu thử của instrumentation, chỉ khi mô phỏng.
- FAIL đối chứng R22 ở 1/6 mục events (làn mô phỏng). Có thể xảy ra khi mẫu được đóng dấu thời gian sau mốc kiểm tra. Đã sửa cách cấp mẫu trong test R25, không nới điều kiện nguồn làn.
- Loại kết quả định tuyến bản thử trong `artifacts/R25-trials` vì GPS cache từng khiến lượt thứ hai dùng lại điểm đầu cũ. Probe cuối nạp fix trước khi chạy Activity, kiểm tra vị trí yêu cầu với departure HERE và kiểm tra độ lệch độc lập với nội dung banner.
- PASS touch 12/12, reroute 5/5, structures 4/4, GPS tìm→tốt→yếu→mất→tốt và thông báo. Probe poi ghi đúng ba trạng thái hiện→ẩn→hiện, không bật lại giữa chừng khi GPS yếu, mất hoặc dừng ngắn.
- PASS routing 18/18. Điểm trong khoảng trống Vũ Tông Phan lệch 35 m, tuyến 3,7 km qua hẻm. Điểm đầu đông bắc cho tuyến 3,9 km qua Xa Lộ Hà Nội. Nguyễn Hữu Cảnh từ điểm tiếp cận HERE số 2 tới 208 cho tuyến 2,6 km. Trên ba tuyến chính, đối chiếu lần lượt 97, 71 và 75 đỉnh với đường vẽ và tiến độ, sai số lớn nhất 0 m trong tọa độ SDK. Không xác nhận chính xác ngoài thực địa.
- NOT TESTED điện thoại thật, OPPO, điều kiện nắng, chất lượng ngoài đường. BLOCKER mesh và vạch thực như [audit R23](docs/R23_ROUTING_AUDIT.md). Không tuyên bố ngang CarView. Tiếp theo R26, kiểm tra biến động CPU, mất mạng và khôi phục. Phát hành và LATEST_RELEASE.md do Runner quản lý.
