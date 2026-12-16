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
python tools/probe.py poi|routing|structures <dir> <p>  # POI, đỉnh tuyến HERE, cầu/hầm
python tools/probe.py resilience <dir> <p>  # chỉ VF7, tạm ngắt mạng và giả lập nhiệt, tự hoàn nguyên
SOAK_MIN=10 python tools/probe.py soak <dir> <p>   # chạy dài 4x, PSS/CPU mỗi 30 s
sh tools/ab.sh <baseDir> <proofDir> <out> 3        # A/B xen kẽ (mỗi dir có app.apk + test.apk)
python tools/compare_html.py <out.html> <title> <labelA> <dirA/prefix> <labelB> <dirB/prefix>
javac/java tests/pure/*Test.java, tests/pure/Replay.java   # test Java thuần
```

- Emulator: AVD `VF7_2_3_Screen` (2560×1600). Từ R16 dùng `-gpu host` (RTX 2070 SUPER): HERE chạm trần 40 FPS do `map.setFrameRate(40)`. `swiftshader_indirect` cho số đo cũ (~16 FPS) nhưng **sập** với bóng đổ HERE và với Filament.
- GPS giả lập (sau mỗi lần khởi động emulator): `appops set com.android.shell android:mock_location allow`, `cmd location providers add-test-provider gps --supportsBearing --supportsSpeed`, `set-test-provider-enabled gps true`, `set-test-provider-location gps --location 10.77657,106.70121 --accuracy 5`. Gỡ lại khi kết thúc phiên.
- Chuỗi build: lần đầu build `:fila` cần mạng (Filament 1.74.1 từ Maven Central; 1.76+ đòi compileSdk 37).

## Trạng thái mới nhất

- Issue #9 HERE DATA AUDIT (`HANDOFF_HERE_DATA_AUDIT.md`, `docs/HERE_DATA_AUDIT_ISSUE9.md`): BLOCKER, chưa gọi API (0/100) vì chưa xác minh được hạn mức/đơn vị phí; `tools/here_data_audit.py` mặc định chạy thử, chạy thật cần file xác nhận của chủ dự án và `EVCARHUD_HERE_AUDIT_OK=1`.
- Issue #8 R31–R34. R31.0 (4.29.0, 502), `HANDOFF_R31.0.md`, `docs/R31_LANE_OFFLINE_AUDIT.md`: menu `Drive` → "So sánh 3D · A/B/C" mở `Lab3D` với `Route` đang chọn (`Lab3D.shared`), probe `python tools/probe.py abc <dir> <p>`. Làn theo mét và tải vùng offline BLOCKER với HERE Explore. Điện thoại NOT TESTED.
- R32.0 (4.30.0, 503) `HANDOFF_R32.0.md`: menu "Bản đồ offline" (cache HERE, `setOfflineMode`, xóa khi mở lại, chip `netChip`), probe `python tools/probe.py offline <dir> <p>` (tự ngắt/khôi phục `svc wifi/data`).
- R33.0 (4.31.0, 504) `HANDOFF_R33.0.md`: `MapArrow` 12 dp, `Drive.SKY_GOAL` 18%, "Cỡ xe · theo mét", probe `python tools/probe.py view <dir> <p>` (trời + điểm ảnh tuyến).
- R34.0 (4.32.0, 505) `HANDOFF_R34.0.md` (tổng kết Issue #8): màn chờ GPS chỉ che lúc tải scene, `openWithoutFix`/`lastKnown`/`gpsChip`, tuyến xem trước và replay từ vị trí cuối (`origin()`), tự thử lại định tuyến. Probe `python tools/probe.py cold <dir> <p>` (tự tắt/khôi phục GPS giả + mạng).
- Issue #7 R27–R30. R27.0 (4.25.0, 498), `HANDOFF_R27.0.md`, `docs/R27_3D_LAB_AUDIT.md`. Ghim đích 3D trong `Drive` (`destinationPin`, `tools/pin.py`). Lab 3D A/B/C là Activity riêng `Lab3D` (icon "EVCarHUD Lab 3D", Filament chỉ nạp ở đây; `CameraSync`, `Glb`, `ReplayClock`). Đo Lab: `python tools/lab.py shots|perf|replay|touch`. Trên VF7, Filament hay bị bỏ khung (fence GPU), dùng `--es sync yes` khi chụp ảnh. Điện thoại NOT TESTED.
- R28.0 (499) vòng đời ghim + cầu/hầm Lab, R29.0 (500) traffic trên tuyến Lab, R30.0 (4.28.0, 501) `Drive` mô phỏng bằng `ReplayClock` 1–16× (chờ trước điểm rẽ chưa cảnh báo), `HANDOFF_R30.0.md`, probe `RATE=16 python tools/probe.py replay <dir> <p>`.

- Issue #5 R23–R26 trên nhánh làm việc. Xem `HANDOFF_R26.0.md` và `docs/R23_ROUTING_AUDIT.md`. R23 `a61732d`, R24 `40eb6f0`, R25 `9ae4b41`, R26.0 (4.24.0, 497). Điện thoại thật NOT TESTED.
- R23–R25 giữ hình học HERE gốc, thẻ tuyến có quãng hẻm, xe mặc định 65%, trời mục tiêu 22%, viền mảnh, POI giữ trạng thái khi GPS yếu. Không suy ra kích thước mặt đường thật từ kiểu vẽ.
- R26 `RuntimeHealth` giới hạn 30 FPS khi Android báo nhiệt từ mức vừa, log cục bộ `EVHealth`. LOD Filament chỉ trong `:fila` (tái tạo bằng `python tools/touring.py --lod`, đo bằng `python tools/proto_ab.py <dir> 3 lod`). Soak từ R26 có mẫu SurfaceFlinger riêng với nhịp callback UI.

## Mốc trước Issue #5

- R22.0 (4.20.0, 493), `HANDOFF_R22.0.md` (tổng kết R19–R22); audit `docs/R19_ROAD_REALITY_AUDIT.md`. Các mốc: R16.0 `153371c`, R17.0 `954dd48`, R18.0 `80f30c0`, R19.0 `55dde5f`, R20.0 `ba73446`, R21.0 `54903e0`, R22.0 commit kế tiếp.
- R19: style mặt đường qua `RoadStyle` (chỉ màu/viền, không đổi bề rộng). Vạch làn/dải phân cách không có dữ liệu với HERE Explore tại VN.
- R20: cầu/hầm trên tuyến qua `RoadSpans` (từ `StreetAttributes`), probe `structures`.
- R21: bóng tiếp xúc SUV (`SuvProjection.contact`), điểm neo xe 0,765, `FollowController.idleMs` theo menu "Tự về xe".
- R22: cảnh ngày tối ~25% trong `SceneStyle` (trời, sương, tường nhà). Mở: điện thoại NOT TESTED cho R19–R22.
- Tính năng mới R16–R18: SUV PBR bake, mũi tên rẽ `MapArrow`, thông báo GPS, `Lanes`/`LaneStrip`, Tiết kiệm pin 30 FPS, `probe.py soak|gps`, `ECO=1` cho benchmark.
- Mở: CPU R18 +4,7% so với R17 trên emulator chưa rõ nguyên nhân; toàn bộ kiểm thử thiết bị thật NOT TESTED (R18–R22).

## Auto Runner V1.1 (từ 15/12/2026)

Tài liệu đầy đủ: `docs/AUTO_RUNNER.md`. Task Scheduler `EVCarHUD Auto Runner` chạy `AUTO_RUNNER.ps1 -Action Tick` mỗi 10 phút. Codex và Claude thay phiên **tuần tự** theo hạn mức, không bao giờ chạy cùng lúc.

- **Phiên tương tác** (người mở Codex/Claude): trước khi sửa working tree, chạy `python tools/autorunner/runner.py claim "<tên>"`, xong việc chạy `release`. Nếu thấy `.autorunner/lock` đang thuộc một tiến trình còn sống thì không sửa gì; xem `STATUS_AUTO.cmd`.
- **Phiên do Runner gọi** (biến môi trường `EVCARHUD_AUTORUNNER=1`):
  - đọc ghi chú bàn giao trong lời nhắc
  - ngừng viết code 15 phút trước mốc dừng cứng
  - kết thúc bằng một dòng `TASK-DONE`, `TASK-BLOCKED: lý do` hoặc `TASK-CONTINUE`
  - không push, không upload: Runner tự push nhánh làm việc (fast-forward, đã quét bí mật), phát hành APK đã ký lên Google Drive và bình luận link lên GitHub Issue
  - nhiệm vụ nhiều phiên bản: mỗi phiên bản là một checkpoint trọn vẹn (commit + APK + HANDOFF) trước khi sang bản kế
- **Cổng nghiệm thu:** `hold`, `develop` hoặc `open`.
  - Từ 15/12/2026, chủ dự án cho phép phát triển R19–R22 (Issue #4) khi R18 **chưa** nghiệm thu điện thoại, nên cổng ở `develop`. Không được ghi R18 hay bản nào là PASS trên điện thoại thật.
  - Khi cổng `hold`, Runner chỉ chạy nhiệm vụ có nhãn `no-code`.
  - Chủ repo điều khiển từ xa bằng bình luận trên Issue: `/run`, `/pause`, `/resume`, `/status`, `/develop`, `/hold`, `/stop` (chi tiết trong `docs/AUTO_RUNNER.md`).
- **Git hook** `pre-commit`/`pre-push`: chặn commit hoặc push vào `main`, force push, file khóa, APK, `.idea`, `.autorunner`.
- **Phát hành:** APK đặt tên `artifacts/HERE-R<x.y>-<build>-test.apk`, không ghi đè; ảnh/nhật ký đặt trong `artifacts/R<xy>/`; tạo `HANDOFF_R<x.y>.md`; tiêu đề commit bắt đầu bằng `R<x.y>`. Thiếu một trong các mục này thì gói Drive sẽ thiếu CHANGELOG, báo cáo hoặc minh chứng.
