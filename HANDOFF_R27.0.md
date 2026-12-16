# EVCarHUD R27.0 · Ghim đích 3D + Lab 3D A/B/C

16/12/2026 · Issue #7 (R27–R30) · Auto Runner V1.1 (Claude) · `chatgpt/v92r14-7-premium-reality-2` · nền R26.0 `12da01f` (Runner V2 checkpoint `545911a` không đổi app)

[APK debug 4.25.0 (498)](artifacts/HERE-R27.0-498-test.apk) · [16 cặp ảnh](artifacts/R27/Compare.html) · [Video Lab A/B/C 4×](artifacts/R27/lab-abc-4x.mp4) · [Audit Lab 3D](docs/R27_3D_LAB_AUDIT.md) · [A/B R26→R27](artifacts/R27/ab/ab.txt)

SHA-256 `5365FD66CB5C5B6CF0D69F7ACD7951E90F60E5639FF0CD5B22C28EA17F67FC00`, 183.095.175 byte. Chữ ký v2 hợp lệ (apksigner). Cài trên VF7: 4.25.0 (498). Chỉ thử trên emulator, **điện thoại thật NOT TESTED**.

## 1. Ghim đích 3D trong app lái xe (ưu tiên của chủ dự án)

- `Drive.destinationPin()`: `MapMarker3D` hình ghim (đầu cầu đỏ, chỏm trắng, thân côn, vòng đỏ dưới đất), kích thước cố định 58 dp, tắt depth test nên nhà 3D không che. Sinh bằng `python tools/pin.py` → `assets/dest_pin.obj/png` (528 tam giác, ánh sáng nướng sẵn).
- Vòng đời: hiện ngay khi chọn điểm đến (trước khi có tuyến), giữ khi xem trước 2D/3D, dẫn đường, đổi tuyến, tính lại tuyến và sau khi đến đích. Gỡ khi Hủy (`clear()`).
- Nếu điểm tiếp cận HERE (map-matched arrival) cách ghim > 15 m, vẽ đường nối mảnh từ cuối tuyến tới ghim. Tuyến thử 0,2 m nên không vẽ.
- Bài thử `ORIGIN=10.7880,106.7150 python tools/probe.py dest <dir> <p>` PASS 10/10 (2 lần, bản cuối cũng PASS): ghim hiện ngay khi chọn, đúng toạ độ, nằm trên panel tuyến ở xem trước (1767,558 < 1226), 2D giữ ghim, 3D gần đích giữ ghim, mô phỏng 16× tới đích, sự kiện "✓ Đã đến điểm đích", giữ ghim sau khi đến, Hủy gỡ ghim và đường nối.

## 2. Lab 3D A/B/C (nguyên mẫu, icon riêng "EVCarHUD Lab 3D")

Chi tiết và số đo trong [audit](docs/R27_3D_LAB_AUDIT.md).

- **A** HERE native: polyline cyan + xe `MapMarker3D` của HERE, không thêm gì.
- **B** HERE (tuyến, camera, bản đồ) + lớp Filament PBR: dải tuyến 3 m trên tim tuyến HERE (bề rộng hiển thị, **không** phải bề rộng đường), vạch cyan, SUV PBR mét thật 1:1, đổ bóng.
- **C** B + làn 3,5 m **tổng hợp**, nhãn đỏ "LÀN DEMO TỔNG HỢP, KHÔNG PHẢI DỮ LIỆU THẬT · không có LANE AI". Repo không có bản ghi LANE AI nên không có dữ liệu quan sát.
- Cùng một tuyến HERE thí điểm Nguyễn Hữu Cảnh → Vũ Tông Phan (5.070 m, 17 chỉ dẫn), cùng `ReplayClock` 1/2/4/8/16×, cùng camera. Đổi A/B/C ngay trong Activity, không tính lại tuyến. Có ngày/đêm, tạm dừng, nút "Về xe". Kéo/xoay/thu phóng bản đồ HERE thì lớp Filament đi theo, 8 s sau tự về xe.
- `Drive` không gọi Filament. Lab chỉ chạy khi mở icon Lab. APK có thêm thư viện Filament/gltfio cho 4 ABI (+24 MB, 159 → 183 MB).

## 3. Kết quả trên VF7 (emulator)

| Hạng mục | Kết quả |
|---|---|
| Ghim đích `dest` 10 kiểm tra | PASS |
| Đồng bộ camera HERE→Filament (đỉnh tuyến 500 m phía trước) | PASS: trung vị 0,0–0,1 px, một số cửa sổ 3 s tối đa 3,3–15,8 px khi camera quay nhanh |
| Replay Lab 8× và 16× toàn tuyến | PASS: 17/17 chỉ dẫn đúng thứ tự, trễ tối đa 3 m / 7 m, dừng đúng đích |
| Lab kéo bản đồ (`tools/lab.py touch`) | PASS: bỏ bám xe khi kéo, sai lệch 0,0 px khi đang kéo, tự về sau 8 s |
| Ảnh A/B/C 4 cảnh (ngày, nút Cầu Sài Gòn, đêm, Nguyễn Hoàng) | Đã chụp, cùng tuyến và camera |
| Unit test Java (11 bộ + Replay, có `ReplayClockTest` 27 và `CameraSyncTest` 18 mới) | PASS 207/207 |
| Hồi quy app: events 6/6, touch 12/12, reroute 5/5, GPS, routing (Vũ Tông Phan) | PASS |
| Filament trên VF7 | **FAIL/hạn chế**: chỉ ~10 khung/s, có lúc 0 khung vì frame skipper chờ fence GPU. Prototype R16 `:fila` cũng bị trong cùng phiên. Khởi động lại Android khách không hết. Ảnh Lab chụp với tuỳ chọn `sync` (chờ GPU). |
| A/B R26 → R27 app lái xe (2 vòng, emulator chậm bất thường ~10 FPS) | 10,76 → 10,04 FPS (−6,7%), P95 133 → 139 ms, CPU 4.571 → 4.797 ms trung bình. Thử bỏ ghim: 10,02/10,15 so với có ghim 10,01/10,94 → **ghim không phải nguyên nhân**. Chưa rõ nguyên nhân, nghi do trạng thái emulator. Cần đo trên OPPO. |
| Điện thoại thật, nhiệt, pin, GPS ngoài trời | NOT TESTED |

Emulator hôm nay: GPU host ở P8 (300 MHz), HERE A chỉ ~19 FPS SurfaceFlinger trong Lab và ~10 FPS trong benchmark `compare` (R26 hôm qua ~38–40). Mọi số FPS chỉ so tương đối trong cùng phiên.

## 4. Đánh giá trung thực

- Ghim đích là cải thiện thấy rõ, có dữ liệu thật (toạ độ điểm đến và điểm tiếp cận HERE).
- Lab B/C **không** phải đột phá 3D: không có depth HERE (nhà không che được lớp Filament), không có bề rộng/làn/vạch thật ở VN. Ảnh B so với A khác chủ yếu ở dải tuyến dày hơn và xe PBR nhỏ đúng tỉ lệ. Chưa đủ bằng chứng để đưa hybrid vào app lái xe. Chờ chủ dự án xem Lab trên điện thoại và quyết định.
- Mesh mét thật, làn, dải phân cách, vạch qua đường: **BLOCKER dữ liệu** (giữ kết luận R19/R23).

## 5. Việc tiếp theo (R28–R30 của Issue #7)

- R28: hoàn thiện vòng đời đích trong app (tìm kiếm → ghim → tính lại tuyến → đến đích) với bài thử reroute có ghim. Kiểm tra ghim không chồng HUD khi dẫn đường. Báo cáo BLOCKER dữ liệu hình học.
- R29: Lab ánh sáng/vật liệu, trời ≤ 25%, ngày/đêm, cyan khác màu traffic, giữ cử chỉ khi dẫn đường. A/B cùng tuyến và camera.
- R30: đưa `ReplayClock` (1–16×, sự kiện theo thứ tự) vào app lái xe. Chạy 8×/16× tuyến dài tới đích, lệch tuyến, mất mạng. Đo FPS/P5/P95/CPU/RAM.
- Chủ dự án: mở "EVCarHUD Lab 3D" trên OPPO, so A/B/C và đo FPS thật. Đối chiếu điều khoản HERE nếu muốn phát hành lớp render riêng.

Runner phụ trách push, Drive riêng tư, LATEST_RELEASE.md và bình luận Issue. Phiên này không push hay upload. APK debug chứa khóa HERE cục bộ, không chia sẻ công khai.
