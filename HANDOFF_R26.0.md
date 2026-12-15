# EVCarHUD R26.0 · Hiệu năng và phục hồi

15/12/2026 · Issue #5 · Auto Runner V1.1 (Codex) · `chatgpt/v92r14-7-premium-reality-2` · nền R25.0 `9ae4b41`

[APK debug 4.24.0 (497)](artifacts/HERE-R26.0-497-test.apk) · [So sánh R22](artifacts/R260/Compare.html) · [A/B](artifacts/R260/benchmark.txt) · [Chạy dài](artifacts/R260/soak/summary.md) · [Filament](artifacts/R260/lod/ab.txt) · [Video R22](artifacts/R260/R22-events.mp4) và [R26](artifacts/R260/R26-events.mp4)

SHA-256 `9D1A8CC6000D1AC72B6744E39F9806550B1A19481CAFD5F4332F0FB56942EF31`, 159.144.062 byte. Đã kiểm build offline, chữ ký v2 và phiên bản cài trên VF7.

## Android Pure

- Trên Android 10 trở lên, lấy mức nhiệt hệ thống mỗi khoảng 3 giây. Từ mức vừa, giới hạn HERE 30 FPS. Phải hạ nhiệt liên tục ít nhất 15 giây mới trở về 40 FPS. Nếu đang bật tiết kiệm pin vẫn giữ 30 FPS. Không ghi đè lựa chọn người dùng. Không đổi GPS, Track hay tần suất nhận vị trí.
- Khi mất mạng trước lúc tính tuyến, hiển thị [Thử lại](artifacts/R260/recovery-offline.png). Chạm khi GPS mới và mạng đã có để tính tuyến từ vị trí hiện tại. Không tự gửi yêu cầu liên tiếp. [Sau khi phục hồi](artifacts/R260/recovery-recovered.png). Khi đang đi, mất mạng không xoá tuyến đã lấy. Không có khả năng tìm đường ngoại tuyến.
- Nhật ký cục bộ `adb -s emulator-5554 logcat -s EVHealth:I` chỉ dùng các trường cố định gồm sự kiện, trần FPS, mức nhiệt, tiết kiệm pin, trạng thái GPS, dẫn đường, mô phỏng và số yêu cầu tuyến. Không ghi truy vấn, tọa độ, URL, khóa hay nội dung ngoại lệ vào EVHealth. Probe đo khung bằng SurfaceFlinger, báo riêng callback UI. Lỗi build, cài đặt hoặc instrumentation làm bài đo trả mã lỗi.

## Đo trên emulator VF7, GPU host RTX 2070 SUPER

Ba lượt xen kẽ, tuyến nội đô, 2560×1600, tắt bóng và tiết kiệm pin. Cửa sổ SurfaceFlinger tối đa 3 giây, CPU tiến trình trong 8,5 giây, PSS lúc kết thúc. Đo khi không quay màn hình. Ảnh tĩnh chốt góc giống nhau, 9 cặp JPG và 2 vùng phóng to trong HTML. Chuyển động thực của camera khác R22 do R24. Traffic thay đổi theo HERE.

| Trung vị | R22 (493) | R26 (497) | Chênh lệch |
|---|---:|---:|---:|
| FPS | 39,51 | 38,35 | −2,94% |
| P5 thời gian khung (ms) | 14,84 | 14,75 | −0,62% |
| P95 thời gian khung (ms) | 45,19 | 46,86 | +3,69% |
| CPU (ms) | 4.388 | 4.221 | −3,81% |
| PSS (kB) | 214.325 | 207.118 | −3,36% |

FPS từng cặp 40,20→40,19 / 38,36→38,35 / 39,51→38,34. CPU từng cặp 3.085→3.172 / 4.471→4.221 / 4.388→4.390 ms. Tải thay đổi đáng kể, chưa quy chênh lệch cho riêng thay đổi mã. Một lượt R26 tiết kiệm pin 29,77 FPS, P5/P95 15,13/51,63 ms, CPU 3.743 ms, PSS 208.234 kB. GPU toàn máy chủ 20–40%, 41,6–42,3 °C (mỗi lượt lấy một mẫu NVIDIA). Cảm biến nhiệt Android giả lập ở mức 0 trong A/B. Không quy số GPU và nhiệt máy chủ cho app hoặc OPPO.

## Prototype Filament độc lập

Mô hình PBR được sinh từ cùng mã nguồn bằng `python tools/touring.py --lod`. Lưới gần 2.298 tam giác, xa 1.042 (−54,7%). Đã bù phần vòm bánh cho bản xa để khung bao ba chiều khớp bản gần. Chuyển sang lưới xa khi chiều rộng chiếu ước tính dưới 150 px, trở về lưới gần từ 190 px. Tắt AO ở xa. Không ghép mô hình vào bản đồ phát hành.

Đo bằng `python tools/proto_ab.py artifacts/R260/lod 3 lod` trên app riêng `:fila`. Hai chế độ cùng chu kỳ camera 6 s. CPU và PSS lấy hai cửa sổ liên tiếp sau khởi động, FPS lớp HERE lấy từ SurfaceFlinger. Mỗi lượt adaptive ghi 5 lần đổi mức đúng ngưỡng. Chỉ dùng thư mục `lod` cho kết luận. Thư mục `fila` là phép thử sơ bộ 1.010 tam giác trước khi sửa vòm bánh.

| Trung bình 3 lượt | Lưới gần suốt lượt | Đổi theo kích thước |
|---|---:|---:|
| FPS lớp HERE | 38,1 | 37,6 |
| P95 (ms) | 42,8 | 44,2 |
| CPU (% của một lõi) | 181 | 173 |
| PSS (MiB) | 214 | 215 |
| Khung Filament mỗi 3 giây | 81 | 84 |

Chi phí CPU giảm nhẹ, P95 xấu hơn. Không có lợi ích rõ ràng để thay đổi quyết định R16. APK Pure chỉ dùng ảnh SUV PBR đã bake, kiểm archive không có GLB hay thư viện native Filament.

## Hồi quy trên VF7

- PASS 158 kiểm tra Java và Replay. PASS mẫu thời gian khung tổng hợp có trùng lặp, giá trị vô hiệu và cửa sổ 3 s.
- PASS mất mạng và phục hồi 5/5 trên emulator, gồm ngắt trước khi tính tuyến, thử lại đúng một lần, ngắt khi đã có chỉ dẫn, mô phỏng mức nhiệt 2 rồi 0, giữ 30 FPS qua thời gian chờ và trả lại 40 FPS. Xác minh Wi-Fi, dữ liệu di động và trạng thái nhiệt trở về ban đầu.
- PASS events 6/6, touch 12/12, reroute 5/5, GPS yếu/mất/phục hồi, POI và cầu 4/4. Video R22 dùng lại từ đối chứng R25, video R26 ở chế độ ECO. Events có mẫu cảnh báo và làn thử trong mô phỏng. Thấy logo HERE trên ảnh dẫn đường và chọn tuyến.
- PASS routing 18/18. Điểm lệch 35 m và đầu đông bắc Vũ Tông Phan tới Pearl Plaza, cùng hai điểm tiếp cận HERE số 2 và 208 Nguyễn Hữu Cảnh. So 102, 76 và 75 đỉnh tuyến chính với polyline và tiến độ trong SDK, sai số lớn nhất 0 m. Không kiểm chứng được độ chính xác thực địa. Không ép tuyến hay thay đồ thị.
- PASS hầm 4/4 ở trần mặc định. Trên tuyến 3.924 m đi về (10.7662,106.7195), HERE trả một hầm và hai cầu. Thông báo hầm dài 154 m khi còn 236 m, xe mô phỏng đi vào đoạn được gắn cờ.
- PASS kiểm 474 bản ghi EVHealth theo danh sách trường cho phép. 21 tệp ảnh/video ở thư mục gốc, tổng 27.281.374 byte. Đã gỡ test-provider GPS, trả quyền mock về mặc định và khôi phục logcat 2 MiB.
- FAIL bộ thử cũ có thể để lại ECO do lưu bất đồng bộ ngay trước khi thoát. Vì vậy các lượt events, touch, reroute, GPS, POI, cầu, routing và soak 10 phút chạy ở 30 FPS. Đã trả lại cài đặt cũ, sửa instrumentation để chỉ đổi cấu hình trong bộ nhớ, so lại SHA-256 app không đổi. PASS kiểm tra sau sửa, mở app hai lần đều ở 40 FPS, lần đo ECO 29,78 FPS và lần kế mặc định 38,06 FPS. Bộ app/test cuối nằm trong `artifacts/R260/verified`, dùng cặp này khi chạy lại. Lượt A/B ba vòng phía trên hoàn thành trước khi bật ECO.
- Hạn chế giao diện trên VF7. [Thông báo lệch điểm đầu](artifacts/R260/gap-route-offgraph.png) dài chạm mép phải nút tìm kiếm trong 2,6 giây. Biểu tượng và chữ vẫn thấy rõ.

## Chạy dài 4×, đổi ngày đêm mỗi vòng

| Chỉ số | [ECO 10 phút](artifacts/R260/soak/summary.md) | [Mặc định 5 phút](artifacts/R260/default/summary.md) |
|---|---:|---:|
| Vòng / crash | 48 / 0 | 24 / 0 |
| Số mẫu SurfaceFlinger 3 giây | 19 | 9 |
| FPS thấp nhất / trung vị | 29,00 / 30,02 | 35,83 / 38,19 |
| P5 / P95 thời gian khung (ms), trung vị | 15,24 / 52,70 | 14,93 / 46,59 |
| PSS sau phút đầu (MiB) | 194–208 | 189–195 |
| CPU tiến trình (% một lõi) | 56 | 65 |

Hai lượt dài khác thời lượng. Đây là các mẫu định kỳ, không xác nhận mọi khung đều đạt 30 FPS.

## Bàn giao Issue #5

R23 `a61732d` kiểm tra tuyến và báo đoạn thiếu, R24 `40eb6f0` xe 65% và camera, R25 `9ae4b41` mặt đường và GPS, R26 commit này. Giữ HERE Native theo [audit R23](docs/R23_ROUTING_AUDIT.md). BLOCKER cho mesh theo mét, làn, dải phân cách và vạch qua đường do thiếu dữ liệu hợp lệ và đồng bộ renderer. Cần kiểm chứng lại sau khi HERE cập nhật đoạn Vũ Tông Phan. Không kết luận tình trạng lưu thông ngoài thực địa từ đồ thị này.

Điện thoại thật, 30 FPS trên OPPO Find X8 Ultra, GPU riêng của app, nhiệt máy thật, pin và GPS thực địa đều NOT TESTED. TTS tiếng Việt để sau. Runner phụ trách push, phát hành riêng tư, LATEST_RELEASE.md và bình luận Issue. Phiên này không push hay upload.
