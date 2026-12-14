# EVCarHUD 3D MAP · hướng dẫn cho agent (Codex, Claude)

Trả lời người dùng bằng tiếng Việt có dấu. Đọc theo thứ tự: file này → `AUTO_PROGRESS.md` (mục cuối) → `HANDOFF_*` mới nhất → master task đang chạy (`MASTER_TASK_R16-R18.md`).

## Kiến trúc (không đổi khi chưa có prototype chứng minh)

- App chính: `android/pure` (`com.evcarhud.map3d.pure`), Java 17, **HERE SDK Explore 4.28.2** AAR trong `android/app/libs`. Không OSM, MapLibre, OSRM.
- Các lớp chính: `Drive` (Activity, UI, camera, dẫn đường), `FollowController`, `Track`, `NavEvents` (sự kiện, cooldown), `SatellitePanel` (GPS Status), `SceneStyle` (style HERE), `SuvProjection` (ảnh xe phía sau), `Lanes` (điểm mở rộng LANE ADAS, mặc định không có dữ liệu).
- Prototype Filament: `android/fila` (app id riêng, không phát hành). Kết luận R16: giữ HERE renderer, Filament chỉ dùng để bake ảnh SUV PBR (`docs/R16_REALITY_ENGINE_RESEARCH.md`).

## Quy tắc bắt buộc

- Không sửa trực tiếp `main`, không merge `main`, không force push. Nhánh làm việc hiện tại: `chatgpt/v92r14-7-premium-reality-2`.
- Không xóa/ghi đè APK hoặc checkpoint cũ (`artifacts/HERE-R*-test.apk`). APK debug chứa khóa cục bộ: chỉ lưu tại máy, không commit (`artifacts/` không được stage).
- Không commit credentials (`android/local.properties`, `www/here.local.js`), không stage `android/.idea`, `node_modules`, file `.bak`.
- Không dữ liệu giao thông/làn giả trong chế độ GPS thật. Thiếu dữ liệu làn = không hiển thị, không bao giờ mặc định 1 làn.
- Không đổi tùy tiện thuật toán GPS (`Track`, lọc fix trong `Drive`).
- Mỗi phiên bản: build APK, kiểm chữ ký v2, kiểm thử, ≥ 8 cặp ảnh trước/sau, ghi PASS/FAIL/NOT TESTED, cập nhật `AUTO_PROGRESS.md` + `HANDOFF_R*.md`, commit.
- Phân biệt rõ Emulator và điện thoại thật. Không báo hoàn thành khi chưa build và kiểm thử.
- Codex và Claude không sửa cùng một working tree đồng thời.

## Build và kiểm thử

```
sh tools/build.sh                       # build app + test APK (offline, JBR 17), cài lên emulator-5554, in SHA-256
python tools/probe.py compare <dir> <p> # 9 cảnh + 8,5 s benchmark (FPS SurfaceFlinger)
python tools/probe.py touch|events|reroute|gps <dir> <p>
SOAK_MIN=10 python tools/probe.py soak <dir> <p>   # chạy dài 4x, PSS/CPU mỗi 30 s
sh tools/ab.sh <baseDir> <proofDir> <out> 3        # A/B xen kẽ (mỗi dir có app.apk + test.apk)
python tools/compare_html.py <out.html> <title> <labelA> <dirA/prefix> <labelB> <dirB/prefix>
javac/java tests/pure/*Test.java, tests/pure/Replay.java   # test Java thuần
```

- Emulator: AVD `VF7_2_3_Screen` (2560×1600). Từ R16 dùng `-gpu host` (RTX 2070 SUPER): HERE chạm trần 40 FPS do `map.setFrameRate(40)`. `swiftshader_indirect` cho số đo cũ (~16 FPS) nhưng **sập** với bóng đổ HERE và với Filament.
- GPS giả lập (sau mỗi lần khởi động emulator): `appops set com.android.shell android:mock_location allow`, `cmd location providers add-test-provider gps --supportsBearing --supportsSpeed`, `set-test-provider-enabled gps true`, `set-test-provider-location gps --location 10.77657,106.70121 --accuracy 5`. Gỡ lại khi kết thúc phiên.
- Chuỗi build: lần đầu build `:fila` cần mạng (Filament 1.74.1 từ Maven Central; 1.76+ đòi compileSdk 37).

## Trạng thái mới nhất

- R18.0 (4.16.0, 489), `HANDOFF_R18.0.md`. Các mốc: R16.0 `153371c`, R17.0 `954dd48`, R18.0 commit kế tiếp.
- Tính năng mới R16–R18: SUV PBR bake, mũi tên rẽ `MapArrow`, thông báo GPS, `Lanes`/`LaneStrip`, Tiết kiệm pin 30 FPS, `probe.py soak|gps`, `ECO=1` cho benchmark.
- Mở: CPU R18 +4,8% so với R17 trên emulator chưa rõ nguyên nhân; toàn bộ kiểm thử thiết bị thật NOT TESTED.
