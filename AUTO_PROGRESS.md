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
