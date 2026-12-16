# EVCarHUD HERE Pure Native

Nhánh chatgpt/v92r14-3-native-experience. Mốc 98df63c, module android/pure.
Trong repo không có handoff riêng R14.2. evidence-v92r14-linear/README.md nói về WebView, không dùng làm baseline native.
Bản cũ đã lưu artifacts/HERE-R14.2-original.apk (SHA256 06AD67856BCB9BECEB93F593770C079F6903B2CA336BD5A63D37FCB6AE4DBD82).
APK debug chứa cấu hình cục bộ, chỉ lưu tại máy. Không stage .idea hoặc các file ngoài phạm vi.

## R14.3 • 4.12.3 (479)

- PASS build offline bằng JBR 17, apksigner verify. Lần build với JDK 25 FAIL do Gradle 8.2.1. APK artifacts/HERE-R14.3-debug.apk SHA256 C5F8FDBC9EAE14FC8FDEB07FEF62A638DFB1B476DC64B84DBA4CEB111D72042B.
- PASS kiểm thử Java. Chạy từ repo với JDK 17+ bằng hai lệnh phía dưới. Mục tiêu giảm ≥30% RMSE vận tốc hiển thị ở từng ca. Replay 60 s đường thẳng 15 m/s, 60 Hz, bỏ 5 s đầu. So công thức doFrame ở 98df63c với Track.duration/fraction. Dữ liệu tổng hợp, không đo FPS renderer.
- PASS chiếu GPS lên đoạn HERE, đỉnh lặp, rẽ 90°, lệch tuyến, độ chính xác yếu, chặn nhảy tiến độ và giữ vị trí khi hết mẫu. Không ngoại suy. Đổi lại hiển thị trễ khoảng một chu kỳ. Hai đường song song gần nhau vẫn có thể khớp nhầm. Chưa tự tính lại tuyến.
- PASS kiểm tra classes.jar của HERE Explore 4.28.2.0.362203 bằng jar tf và javap. Span và Maneuver không có getter số làn công khai, không dựng làn. NOT TESTED số làn thực tế, GPS ngoài đường, pin và nhiệt.

| Chu kỳ GPS (ms) | RMSE R14.2 (m/s) | RMSE R14.3 (m/s) | Giảm | Trễ tối đa (m) |
|---|---:|---:|---:|---:|
|500|10.313|2.819|72.66%|7.76|
|1000|18.569|2.000|89.23%|15.26|
|2000|29.867|1.452|95.14%|30.26|
|800/1200/1000/900/1100|18.897|6.164|67.38%|18.25|

```powershell
javac -encoding UTF-8 -d "$env:TEMP" android/pure/src/main/java/com/evcarhud/map3d/pure/Track.java tests/pure/Replay.java
java -cp "$env:TEMP" com.evcarhud.map3d.pure.Replay
```

AVD VF7 2560×1600 • PASS cài, cold start 3038 ms. FAIL emu geo fix (Android ghi nhận 0 mẫu), PASS retest bằng cmd location providers test GPS 5 m, nhận 10 fix. Ba cửa sổ chuyển động 180/3.000, 181/3.017, 178/3.000 callback/số giây, max 33.3 ms, camera lệch 0.29/0.22/0.23 m. PSS 163880 kB. Ảnh artifacts/gps43.png. Chưa có khoảng trời ở tilt 54°.

## R14.4 • 4.12.4 (480)

Bản gốc R14.2 và các bản R14.3, RC1, RC2 vẫn còn trong artifacts. Bản cuối artifacts/HERE-R14.4-debug.apk SHA256 DB5DA7E6BC349A38EE5F1A52A46E779DD7B151BD3BCABFC96295CBD8A2F50F92.

- PASS JBR 17,  .\gradlew.bat :pure:assembleDebug --offline từ thư mục android, apksigner verify, AVD VF7 2560×1600 cài và mở cold 2565 ms. Replay.java PASS cả 4 ca như R14.3, thêm ngưỡng camera và giới hạn scale.
- FAIL RC1 setScale làm xe chỉ còn vài pixel. RC2 sửa scale nhưng có ảnh không thấy xe sau khi kéo và bấm Về xe. PASS retest bản cuối, dùng hình chiếu sau cố định 16° tính một lần từ OBJ gốc khi 3D bám xe, marker HERE 3D khi xem tự do hoặc 2D. Tránh cập nhật tọa độ và hướng của marker ẩn mỗi frame. Ảnh artifacts/simFinal.png, zoomFinal.png, freeFinal.png, backFinal.png.
- PASS HERE trả 2 tuyến tới Chợ Bến Thành, mô phỏng 1× dùng hình học tuyến đã chọn, đường Lê Thánh Tôn, biển 60 km/h và rẽ trái sang Nam Kỳ Khởi Nghĩa. Flash đổi màu 850 ms, log flash offset=6 distance=99. Chỉ dẫn chữ và thông báo trợ năng, chưa có giọng đọc TTS riêng. PASS pan và quay lại khi mô phỏng, không tự khóa khi đang xem. NOT TESTED pinch và xoay nhiều ngón trên màn hình thật.
- PASS chỉ số thay thế cho đường chân trời, chiếu điểm cách 5 km theo hướng camera xuống màn hình, y/H 11.7% ở 195 m, 11.1% sau zoom 142.4 m. Không phải tỷ lệ pixel trời trống, tòa nhà và HUD che một phần. FAIL kiểm tra nhấn Enter trên RC1 phát sinh 2 lượt tìm kiếm, đã lọc key-up, PASS retest Ben Thanh + Enter, log suggest=0 search=1 tại 22:37:48 và 22:37:51 (artifacts/searchFinal.png).
- PASS GPS lệch tuyến hiển thị Không khớp tuyến HERE, sau 5 giây không có mẫu báo GPS yếu và ẩn biển. Xem artifacts/driveFinal.png và staleFinal.png. Khi khớp tuyến dùng vị trí GPS vừa chiếu để báo rẽ, tránh cộng thêm độ trễ hiển thị.
- PASS ghi số liệu ngắn trên AVD. 1071 callback/18.068 s (~59.3 Hz), khung dài nhất 33.3 ms, không khung nào quá 50 ms trong 6 cửa sổ mô phỏng. Camera lệch 0.23 m ở 5 lần đo bám xe. PSS 240817 kB, top 80.0% CPU tại một thời điểm. Không so sánh PSS với R14.3 khi chưa nạp tuyến. NOT TESTED FPS trình dựng HERE, cải thiện CPU/RAM, nhiệt, pin, GPS trên xe thật hoặc độ chính xác từng làn.

| Giờ AVD | callback | s | max ms | bám | tầm m |
|---|---:|---:|---:|---|---:|
|22:34:14|172|3.017|33.3|có|195|
|22:34:17|178|3.000|33.3|có|195|
|22:34:20|181|3.017|16.7|có|142.4|
|22:34:23|179|3.000|33.3|không|142.4|
|22:34:26|180|3.017|33.3|có|142.4|
|22:34:29|181|3.017|16.7|có|142.4|

PASS kiểm tra khôi phục GPS. Mẫu cố ý nằm ngoài tuyến không hiện hướng rẽ. Trên AVD test provider độ chính xác 10 m, 13 mẫu i=0..12 tại (10.77657 - i×0.00010, 106.70121 - i×0.00009) mỗi khoảng 0.9 s. Ảnh artifacts/matched2.png và matched12.png hiển thị xe trên tuyến Lê Thánh Tôn, còn 251 rồi 103 m đến chỗ rẽ, giới hạn 60 km/h. Y/H 9.3%. PSS cuối chuỗi 268304 kB, chưa đo dài hạn. PASS Auto City → Xa lộ khi thử 108 km/h giả lập (artifacts/express.png), range 142.4 → 253.3 → 306.4 m, về City khi chạy chậm. Ngưỡng bật 75 và tắt dưới 62 km/h, dựa vào tốc độ, không xác nhận loại đường.

Mục tiêu ≥30% đạt cho RMSE vận tốc hiển thị trong Replay.java. Không kết luận cải thiện toàn hệ thống 30%. Dừng ở bản debug thử nghiệm. Không dùng kết quả mô phỏng để nghiệm thu lái xe thực tế.


## 14/12/2026 · R14.6 Premium Reality · 4.12.6 (482)

- Nhánh `chatgpt/v92r14-6-premium-reality` từ R14.5 `126e86c`. Khởi động GPS `fc875c2`, bố cục `9b172bc`, SUV và HERE Style `6503b5e`, phục hồi tuyến và cảnh báo `d7abdee`.
- [Bàn giao và giới hạn](HANDOFF_R14.6.md) · [APK kiểm thử cuối](artifacts/HERE-R14.6-482-test.apk) · [6 cặp ảnh](artifacts/R146/EVCarHUD-Compare.html) · [Mô phỏng](artifacts/R146/delivery-simulation.mp4).
- Máy ảo VF7 đã chạy GPS replay, thử khởi động, tính lại tuyến, điều khiển và chế độ 1×/2×/4×. Khôi phục quyền vị trí giả lập mặc định. Chưa đo điện thoại hoặc xe thật. 14,91 FPS so với 15,13 FPS và P95 tăng lên 94,07 ms. Chưa đủ cơ sở kết luận cải thiện tổng thể 30%.

## R14.7 · Camera FSD, tuyến cyan và trạng thái GPS

[Bàn giao](HANDOFF_R14.7.md) · [APK](artifacts/HERE-R14.7-483-test.apk) · [Ảnh](artifacts/R147/Compare.html) · VF7 13.11 FPS. Chưa nghiệm thu điện thoại.

## R14.8 · Premium 3D Environment · 4.12.8 (484)

[Bàn giao](HANDOFF_R14.8.md) · [APK](artifacts/HERE-R14.8-484-test.apk) · [Ảnh](artifacts/R148/Compare.html) · [A/B](artifacts/R148/ab/summary.md). Checkpoint R14.7 đã commit `ed3f9f5` (trước đó chưa commit). Ánh sáng khối nhà, cảnh quan, cầu/hầm, SUV đổ bóng + quầng đèn hậu đêm, gộp glow tuyến vào viền đục. VF7 A/B 3 vòng 12,69 → 15,26 FPS (+20,3%), P95 −21,4%. Vẫn FAIL 30 FPS. Bóng đổ HERE làm sập emulator, chặn trên máy ảo. Chưa nghiệm thu điện thoại.

## R14.9 · Traffic & Flash Animation · 4.12.9 (485)

[Bàn giao](HANDOFF_R14.9.md) · [APK](artifacts/HERE-R14.9-485-test.apk) · [Video](artifacts/R149/events-simulation.mp4). NavEvents (cooldown/debounce, 26 unit test PASS), cảnh báo ùn tắc/sự cố từ span HERE, vệt sáng dọc tuyến bằng animation native HERE, biển tốc độ phát sáng, đổi đường, tính lại tuyến, đến đích ✓. Probe events 3/3, reroute GPS 5/5, touch 12/12 PASS. FPS 15,11 → 15,37 (không suy giảm). Ùn tắc thực tế chưa gặp lúc thử, đã kiểm đường hiển thị bằng vùng chèn trong mô phỏng.

## R15.0 · Premium Experience Integration · 4.13.0 (486)

[Bàn giao](HANDOFF_R15.0.md) · [APK](artifacts/HERE-R15.0-486-test.apk) · [So sánh R14.7/R15.0](artifacts/R150/Compare.html). Menu cài đặt có icon, đồng bộ cyan cho dẫn đường, sửa logo HERE bị dock che trên màn hình điện thoại, sửa icon GPS “Mất” trên màn hình chờ. Hồi quy: touch 12/12, sự kiện 3/3, lệch tuyến GPS 5/5, GPS Status, NavEvents 26/26, Replay PASS. Tổng thể R14.7 → R15.0: 12,73 → 15,93 FPS (+25%), P95 109 → 83 ms. Vẫn FAIL 30 FPS trên máy ảo; điện thoại/xe thật NOT TESTED. Lộ trình R14.7–R15.0 xong trên emulator, chờ thử thực địa.

## R16.0 · Advanced Reality Engine · 4.14.0 (487)

[Bàn giao](HANDOFF_R16.0.md) · [APK](artifacts/HERE-R16.0-487-test.apk) · [Nghiên cứu](docs/R16_REALITY_ENGINE_RESEARCH.md). Prototype Filament riêng (`android/fila`) chứng minh runtime Filament tốn CPU/RAM và không có depth HERE → giữ HERE renderer. SUV PBR bake bằng Filament đưa vào app, chi phí runtime 0. A/B R15.0 → R16.0 không suy giảm (emulator `-gpu host`, trần 40 FPS). Điện thoại NOT TESTED. Từ đây có AGENTS.md/CLAUDE.md chung cho Codex và Claude.

## R17.0 · Premium Navigation · 4.15.0 (488)

[Bàn giao](HANDOFF_R17.0.md) · [APK](artifacts/HERE-R17.0-488-test.apk) · [So sánh](artifacts/R170/Compare.html). Mũi tên rẽ HERE `MapArrow` trên mặt đường (trắng, tô cyan khi qua giao lộ), banner GPS yếu/mất/khôi phục qua NavEvents, lớp `Lanes` cho LANE ADAS (mặc định không có dữ liệu). Bầu trời FSD 25% đã có và được kiểm lại. Events 4/4, GPS, touch 12/12, reroute 5/5, NavEvents 37/37, Lanes 15/15 PASS. A/B R16 → R17 không suy giảm. Điện thoại NOT TESTED.

## R18.0 · Production Optimization · 4.16.0 (489)

[Bàn giao](HANDOFF_R18.0.md) · [APK](artifacts/HERE-R18.0-489-test.apk) · [Soak](artifacts/R180/soak/summary.md). Chế độ Tiết kiệm pin 30 FPS (CPU trung vị −23% trên emulator), dải làn nối vào HUD qua `Lanes` (ẩn với nguồn phát hành), bài soak 10 phút 48 vòng PASS (0 crash, PSS ổn định), sửa menu tràn và banner đè trên màn hình điện thoại. CPU R18 so với R17 +4,7% chưa rõ nguyên nhân, cần đo trên máy thật. OPPO Find X8 Ultra NOT TESTED.

**Trạng thái cho phiên tiếp theo:** R16–R18 xong trên emulator. Việc còn lại cần thiết bị thật: đo FPS/nhiệt/pin trên OPPO, GPS ngoài trời, bóng đổ. Xem mục "Việc tiếp theo" trong HANDOFF_R18.0.md.

## R19.0 · Road Reality · 4.17.0 (490)

[Bàn giao](HANDOFF_R19.0.md) · [APK](artifacts/HERE-R19.0-490-test.apk) · [So sánh 11 cặp](artifacts/R190/Compare.html) · [Audit SDK](docs/R19_ROAD_REALITY_AUDIT.md). Auto Runner (Claude), Issue #4. Audit HERE Explore 4.28.2: tại VN chỉ có tim đường + thuộc tính, không có bề rộng/làn/vạch/dải phân cách (polygon road chỉ Nhật) → không thêm hình học, chỉ đổi style native: mặt nhựa xám theo cấp, viền sáng như vạch biên, mũi tên một chiều từ dữ liệu `oneway`, ẩn POI khi bám xe đang chạy. Bề rộng đường giữ nguyên. A/B R18 → R19 (emulator headless, 3 vòng): FPS −0,7%, CPU −9,1%, không suy giảm. Touch 12/12, events 6/6, reroute 5/5, GPS, unit test PASS. Điện thoại NOT TESTED. R20 phần vạch/đảo/gạch chéo: BLOCKER dữ liệu.

## R20.0 · Traffic Geometry · 4.18.0 (491)

[Bàn giao](HANDOFF_R20.0.md) · [APK](artifacts/HERE-R20.0-491-test.apk) · [So sánh](artifacts/R200/Compare.html) · [Video](artifacts/R200/bridge-tunnel-4x.mp4). Vạch/đảo/gạch chéo: BLOCKER dữ liệu HERE Explore tại VN, không vẽ giả. Làm phần có dữ liệu: cầu/hầm từ `StreetAttributes` tuyến HERE → thông báo trước 250/600 m, "Mất GPS trong hầm". Thử tuyến thật Q1 → Thủ Thiêm: cầu Ba Son, hầm chui Mai Chí Thọ PASS. Hồi quy PASS (reroute probe sửa lỗi lấy mẫu). A/B R19 → R20 không suy giảm. Điện thoại NOT TESTED.

## R21.0 · Vehicle Grounding · 4.19.0 (492)

[Bàn giao](HANDOFF_R21.0.md) · [APK](artifacts/HERE-R21.0-492-test.apk) · [So sánh](artifacts/R210/Compare.html) · [Video](artifacts/R210/fsd-camera-touch.mp4). Bóng tiếp xúc SUV dưới bánh/cản sau (tính một lần, 0 chi phí khung), xe thấp hơn trên màn hình khi dẫn đường 3D (0,73 → 0,765) để nhìn xa hơn, mục menu "Tự về xe · 8/15/30 s". Hồi quy PASS, menu 9 mục vừa màn hình điện thoại giả lập. A/B R20 → R21 không suy giảm FPS. Điện thoại NOT TESTED.

## R22.0 · Premium Environment · 4.20.0 (493)

[Bàn giao](HANDOFF_R22.0.md) · [APK](artifacts/HERE-R22.0-493-test.apk) · [So sánh](artifacts/R220/Compare.html) · [Soak](artifacts/R220/soak/summary.md). Cảnh ngày tối hơn ~25% (đo luminance: 3D −27,9%, cao tốc −24,0%; đêm không đổi): trời đậm, sương xa, tường nhà bớt chói. Soak 5 phút PASS, hồi quy PASS. A/B R21 → R22 không suy giảm (emulator giảm thông lượng giữa phiên, chỉ so tương đối). 30 FPS điện thoại NOT TESTED.

**Trạng thái cho phiên tiếp theo:** Issue #4 R19–R22 xong trên emulator (4 checkpoint, 4 APK). Chờ chủ dự án nghiệm thu điện thoại. Vạch làn/dải phân cách: BLOCKER dữ liệu HERE Explore.

## R23.0 · Road Geometry & Routing · 4.21.0 (494)

[Bàn giao](HANDOFF_R23.0.md) · [APK](artifacts/HERE-R23.0-494-test.apk) · [Audit định tuyến](docs/R23_ROUTING_AUDIT.md) · [So sánh](artifacts/R23/Compare.html). Auto Runner (Claude), Issue #5. Tuyến vòng Vũ Tông Phan → Pearl Plaza: đoạn Vũ Tông Phan ~370 m phía TN chưa có trong đồ thị định tuyến HERE (cả đi bộ cũng vòng) → xe trong đoạn đó bị kéo sang đường không tên, tuyến nhanh nhất đi hẻm Đường Số 3. Không phải traffic/app. Không ép tuyến; chủ dự án cần báo lỗi bản đồ cho HERE. App: thẻ tuyến hiện quãng hẻm + đường chính, thông báo khi điểm xuất phát lệch > 25 m khỏi đường HERE. Hybrid Road Reality V2/mesh mét thực: BLOCKER dữ liệu + SDK (giữ HERE native). A/B R22 → R23 không suy giảm. Hồi quy PASS. Điện thoại NOT TESTED.

## R24.0 · Vehicle & Camera · 4.22.0 (495)

[Bàn giao](HANDOFF_R24.0.md) · [APK](artifacts/HERE-R24.0-495-test.apk) · [So sánh](artifacts/R24/Compare.html). Xe mặc định nhỏ hơn 35% (menu "Cỡ xe · 65/80/100%" để A/B trên điện thoại), co giãn quanh điểm GPS nên không nổi; log tỷ lệ so với VF7 thật (R22 ~3–4×, R24 ~2–2,6×). Trời khi dẫn đường 25% → 22% (đo 26,3% → 23,0%), nhiều mặt đường hơn. Events/touch/reroute/unit test PASS, menu vừa màn hình OPPO giả lập. A/B R23 → R24: FPS giữ trần 40, CPU +5,1% (góc camera khác). Điện thoại NOT TESTED.

## R25.0 · Driving Reality · 4.23.0 (496)

[Bàn giao](HANDOFF_R25.0.md) · [APK](artifacts/HERE-R25.0-496-test.apk) · [A/B R22](artifacts/R250/Compare.html). Viền đường và tuyến mảnh hơn, tên đường tương phản cao, mũi tên theo ngày/đêm, nhà 3D dịu hơn. POI giữ trạng thái khi GPS yếu, GPS ưu tiên hơn cầu/hầm. Emulator VF7 PASS hồi quy, Replay, đối chiếu đỉnh HERE trên ba tuyến. R22 đối chứng trượt 1 mục làn mô phỏng, đã sửa bộ thử. FPS trung vị 40,02, CPU trung vị +16,2% với biến động lớn giữa các lượt. Điện thoại NOT TESTED.

## R26.0 · Performance & hardening · 4.24.0 (497)

[Bàn giao](HANDOFF_R26.0.md) · [APK](artifacts/HERE-R26.0-497-test.apk) · [A/B R22](artifacts/R260/Compare.html) · [Chạy dài ECO](artifacts/R260/soak/summary.md) · [Mặc định](artifacts/R260/default/summary.md). Giới hạn nhiệt 30 FPS, thử lại khi mất mạng, log EVHealth. Filament LOD chỉ ở prototype. Emulator VF7 PASS mất mạng/nhiệt, GPS, touch, reroute, cầu, hầm, hình học HERE, Java và Replay. Bộ thử ECO cũ lưu nhầm cài đặt, đã sửa và kiểm lại. A/B R22→R26 trung vị 39,51→38,35 FPS. Chạy dài 48 + 24 vòng không crash. Điện thoại thật NOT TESTED. Mesh theo mét và làn thật còn chặn theo audit R23. Runner xử lý phát hành.

## Auto Runner V2.0 · checkpoint 1 (Issue #6) · không đổi app

[Bàn giao](HANDOFF_AUTORUNNER_V2.0.md). Nhánh riêng `chatgpt/autorunner-v2-issue6` (worktree `.autorunner/stage-v2`, commit `1d331bd`), V1.1 đang chạy không bị sửa, V2 chưa kích hoạt. Adapter stream-json (Claude) / `exec --json` (Codex), cây tiến trình Windows Job, vòng đời VF7 do Runner sở hữu, giới hạn theo loại lệnh (không coi log im lặng là treo), chu kỳ kế ngay sau TASK-CONTINUE/đổi AI, hàng đợi bền, trạng thái GitHub đã che bí mật, lệnh `/status /live /pause /resume /run /switch /stop` chỉ của chủ repo, nhật ký kiểm toán, migrate/rollback. 20 test V2 + 44 test V1 PASS. Smoke thật: Claude PASS; Codex phân loại hạn mức PASS (reset 02:13 đọc đúng, V1 đọc sai), PONG Codex NOT TESTED. Đăng Issue, `serve` thật, 24 giờ NOT TESTED. Nhánh V2 cần chủ dự án push và quyết định kích hoạt.

## R27.0 · Ghim đích 3D + Lab 3D A/B/C · 4.25.0 (498)

[Bàn giao](HANDOFF_R27.0.md) · [APK](artifacts/HERE-R27.0-498-test.apk) · [16 cặp ảnh](artifacts/R27/Compare.html) · [Audit Lab](docs/R27_3D_LAB_AUDIT.md) · [Video](artifacts/R27/lab-abc-4x.mp4). Auto Runner (Claude), Issue #7. Ghim đích `MapMarker3D` hiện từ lúc chọn điểm đến tới khi Hủy, cả 2D/3D, không bị nhà che (bài thử `dest` 10/10 PASS, 16× tới đích). Lab 3D (icon riêng, `Drive` không đổi): A HERE gốc, B HERE + Filament PBR (dải tuyến 3 m trên tim tuyến HERE, SUV mét thật), C thêm làn DEMO tổng hợp có nhãn. Camera Filament dựng lại từ HERE, sai lệch trung vị 0,0–0,1 px. `ReplayClock` 8×/16× đủ 17/17 chỉ dẫn đúng thứ tự. Hạn chế: không có depth HERE nên nhà không che lớp Filament, thiếu dữ liệu bề rộng/làn ở VN, Filament trên VF7 chỉ ~10 khung/s (emulator suy giảm cả với prototype R16). A/B app R26→R27 −6,7% FPS trên emulator chậm (~10 FPS), thử bỏ ghim xác nhận không do ghim. Hồi quy và 207 unit test PASS. Điện thoại NOT TESTED. Chờ chủ dự án nghiệm thu Lab bằng mắt trước khi tính hybrid.

## R28.0 · Vòng đời điểm đến + cầu/hầm từ HERE · 4.26.0 (499)

[Bàn giao](HANDOFF_R28.0.md) · [APK](artifacts/HERE-R28.0-499-test.apk) · [So sánh](artifacts/R28/Compare.html). Bài thử điểm đến đi qua `select()`: ghim, 16× tới đích, Hủy. Ghim không bị HUD che (0/25 mẫu), giữ qua tính lại tuyến. Lab B/C vẽ cầu (mặt bê tông) và hầm (vạch đứt) chỉ từ `StreetAttributes` của tuyến HERE. Bề rộng/làn/dải phân cách/vạch qua đường vẫn BLOCKER dữ liệu, không làm giả. Emulator PASS, điện thoại NOT TESTED.

## R29.0 · Lab 3D: traffic trên tuyến, cự ly, đối chiếu tiêu chí · 4.27.0 (500)

[Bàn giao](HANDOFF_R29.0.md) · [APK](artifacts/HERE-R29.0-500-test.apk) · [10 cặp ảnh](artifacts/R29/Compare.html). Chỉ đổi Lab. Viền dải tuyến cam/đỏ theo jam factor thật của span HERE, tuyến luôn cyan. Nút Giao thông, cự ly 70/115/180 m, trời 0% (≤ 25%). Thêm bảng tiêu chí kiểu CarView AA trong audit: không khẳng định ngang bằng. Nhà không che được lớp Filament, thiếu dữ liệu làn. Replay 16× và kéo bản đồ PASS trên VF7. Điện thoại NOT TESTED.

## R30.0 · Engine replay 1–16× trong app lái xe · 4.28.0 (501)

[Bàn giao](HANDOFF_R30.0.md) · [APK](artifacts/HERE-R30.0-501-test.apk) · [11 cặp ảnh](artifacts/R30/Compare.html) · [Video 16×](artifacts/R30/replay-16x.mp4). Mô phỏng của `Drive` dùng đồng hồ ảo `ReplayClock` 1/2/4/8/16×, sự kiện theo thời gian ảo, vượt điểm rẽ và điểm đích theo thứ tự, tự dừng ở đích. Lượt 16× đầu lỡ 1/19 cảnh báo rẽ (hai điểm rẽ cách 84 m, máy ảo ~4 FPS) → thêm cơ chế chờ trước điểm rẽ tới khi cảnh báo đã phát (tối đa 1,5 s). Sau sửa: 16× (2 tuyến) và 8× PASS, đủ cảnh báo đúng thứ tự. Probe `replay` mới. reroute probe sửa tranh chấp thời gian. Hồi quy và unit test PASS trên VF7. VF7 rất chậm (≈ 4 FPS), số hiệu năng chỉ để so tương đối. Kết thúc R27–R30 trên emulator. Điện thoại NOT TESTED.

## R31.0 · A/B/C trong menu chính + audit làn/offline · 4.29.0 (502)

[Bàn giao](HANDOFF_R31.0.md) · [APK](artifacts/HERE-R31.0-502-test.apk) · [9 cặp ảnh Lab](artifacts/R31/Compare.html) · [Audit](docs/R31_LANE_OFFLINE_AUDIT.md). Auto Runner (Claude), Issue #8. Menu chính có "So sánh 3D · A/B/C": mở Lab cùng task với đúng `Route` HERE đang chọn (không tính lại), nút "← Lái xe" quay về còn tuyến. Tên A · HERE native / B · HERE + Filament / C · Lane DEMO hiện đầy đủ, C có băng DEMO đỏ, Lab chỉ mô phỏng. Filament chỉ vẽ khi camera/xe đổi. Audit AAR Explore 4.28.2: không có dữ liệu làn/bề rộng/vạch, không có `MapDownloader`/tìm kiếm/định tuyến offline → mesh làn theo mét và tải vùng: BLOCKER, không làm giả. Probe `abc` PASS, touch/events PASS, 12 bộ unit test PASS. VF7 treo hiển thị 2 lần, đã khởi động lại. Điện thoại NOT TESTED.

## R32.0 · Bản đồ offline trong giới hạn HERE Explore · 4.30.0 (503)

[Bàn giao](HANDOFF_R32.0.md) · [APK](artifacts/HERE-R32.0-503-test.apk) · [Cặp ảnh](artifacts/R32/Compare.html). Menu "Bản đồ offline":
- dung lượng cache HERE thật;
- chế độ "chỉ dùng bản đồ đã lưu" (`setOfflineMode`);
- xóa cache ở lần mở kế tiếp;
- chip trạng thái OFFLINE/Mất mạng (không giả traffic).

Tải vùng/tỉnh, tìm kiếm/định tuyến offline, vạch/làn/giao lộ: BLOCKER với HERE Explore 4.28.2 (không có lớp API), không mua credits. Probe `offline` mới PASS (cả ngắt mạng thật và xóa khi mở lại), abc/touch/events PASS trên VF7. Điện thoại NOT TESTED.

## R33.0 · Mũi tên, nhà che đường, trời, xe theo mét · 4.31.0 (504)

[Bàn giao](HANDOFF_R33.0.md) · [APK](artifacts/HERE-R33.0-504-test.apk) · [Cảnh cố định](artifacts/R33/Compare.html) · [Camera + mũi tên](artifacts/R33/View.html).
- Mũi tên rẽ HERE hẹp hơn ~35%.
- Mục tiêu trời khi dẫn đường 22% → 18%: đo được 23% → 18,8%, điểm ảnh tuyến thấy được +3,5–8,8%.
- Menu "Cỡ xe · theo mét" (bề rộng VF7 1,89 m).
- FPS 39,55 → 39,91. events/touch/unit PASS. Probe `view` mới.

Offline search/routing: BLOCKER Explore. Điện thoại NOT TESTED.

## R34.0 · Khởi động không mạng/GPS, mô phỏng độc lập GPS · 4.32.0 (505)

[Bàn giao](HANDOFF_R34.0.md) · [APK](artifacts/HERE-R34.0-505-test.apk) · [Khởi động lạnh R33/R34](artifacts/R34/Cold.html) · [Cảnh cố định](artifacts/R34/Compare.html) · [Video A/B/C](artifacts/R34/abc-menu-A-B-C.mp4).
- Bản đồ tự mở sau 2,5 s khi chưa có fix, kể cả không mạng (cache), tại vị trí cuối.
- Chip "Chưa có GPS · vị trí cuối N phút trước". Vị trí cuối không đưa vào `Track`.
- Xem tuyến và replay 16× không cần GPS. Dẫn đường thật vẫn cần fix.
- Tự thử lại định tuyến một lần, và khi có mạng lại.
- Probe `cold` mới PASS. view/resilience/offline/abc/touch/events/unit PASS.

Kết thúc Issue #8 R31–R34 trên emulator. Làn theo mét/offline vùng: BLOCKER Explore. Điện thoại NOT TESTED.

## HERE DATA AUDIT Việt Nam (Issue #9) · không đổi app

[Bàn giao](HANDOFF_HERE_DATA_AUDIT.md) · [Báo cáo](docs/HERE_DATA_AUDIT_ISSUE9.md). Đã đọc tài liệu chính thức về Map Attributes, Vector Tile v2/Polygonal Roads, giới hạn, Usage và HERE Platform Terms. **BLOCKER:** không xác minh được hạn mức miễn phí và đơn vị tính phí, nên không gọi API (0/100 request, 0 chi phí).
- Theo tài liệu: Polygonal Roads không nêu VN, `advanced_roads` chỉ có dữ liệu xe tải, Map Attributes có số làn/kết nối theo link và không có tọa độ từng làn.
- Terms §3.c hạn chế dùng trong xe/ADAS.
- `tools/here_data_audit.py` có cổng chặn (47 request theo kế hoạch, giới hạn 100) chờ chủ dự án xác nhận §7.
- Không build APK, điện thoại/emulator không áp dụng.
- Sự cố: khóa bị in vào log phiên cục bộ, cân nhắc xoay vòng.

