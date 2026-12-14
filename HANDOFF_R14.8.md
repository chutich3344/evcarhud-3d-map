# EVCarHUD R14.8 · HERE Explore 4.28.2

Premium 3D Environment: ánh sáng khối nhà, cảnh quan, cầu/hầm, SUV có chiếu sáng, tối ưu tuyến cyan

14/12/2026 · Nhánh `chatgpt/v92r14-7-premium-reality-2` · Nền R14.7 `ed3f9f5` · Thực hiện bởi Claude Code (tiếp quản từ Codex)

[APK debug 4.12.8 (484)](artifacts/HERE-R14.8-484-test.apk) · [So sánh 11 cặp ảnh](artifacts/R148/Compare.html) · [A/B hiệu năng](artifacts/R148/ab/summary.md) · [Video mô phỏng](artifacts/R148/drive-simulation.mp4) · [Cảm ứng](artifacts/R148/touch.log) · [Replay](artifacts/R148/replay.txt)

SHA-256 `3DCE507007BC13D136C1336507874FA875466DF9CF4A59354FCD712CB22E499F`, 158.924.166 byte. Đã xác minh chữ ký v2, cài trên máy ảo VF7. Không phát hành công khai.

## Khả năng HERE Explore 4.28.2 đã kiểm tra (javap + scheme JSON trong AAR)

- `MapFeatures` chỉ có: EXTRUDED_BUILDINGS, BUILDING_FOOTPRINTS, TRAFFIC_FLOW/INCIDENTS/LIGHTS, HOUSE_NUMBERS, STREET_NAMES, các vùng, ROAD_EXIT_LABELS, SHADOWS, AMBIENT_OCCLUSION. **Không có** landmark 3D có texture, địa hình, cây 3D trong bản Explore.
- Style cho phép chỉnh ánh sáng khối nhà (`ExtrudedBuilding.Ambient/Diffuse/Gradient/Specular/Roof.Shininess/FakeAO`), sương xa (`Fog.*`), độ mờ nhà xa (`ExtrudedBuilding.FadeDistance.*`), màu Park/Woodland/Water, màu `Street.CategoryN.Bridge/Tunnel`. Mái và tường dùng **cùng một màu** trong rule của HERE, chỉ tách được bằng ánh sáng.

## Đã làm

| Hạng mục | Nội dung |
| --- | --- |
| Công trình | Giảm ambient, tăng diffuse để mặt đón nắng và mặt khuất tách rõ. Gradient tối dần xuống chân nhà, FakeAO 9 m, mái có độ bóng nhẹ. Ban đêm viền khối xanh nhạt 1,3 px, tắt chiếu sáng viền để cạnh nổi. Nhà xa mờ dần sớm hơn (FadeDistance 0,55/0,72) kèm sương theo màu trời. |
| Cảnh quan | Park, Woodland, GolfCourse xanh hơn, Water đậm hơn. Chỉ dùng polygon HERE, không tự tạo cây. |
| Mặt đường | Cầu có bóng đổ đậm hơn và viền rộng hơn (Category0 1,7, Category1 1,5). Hầm xám nhạt, viền riêng. Không tạo làn hay hình học mới. |
| Bóng đổ | Thêm nút “Bóng đổ” trong menu (mặc định tắt, lưu preference). Trên máy ảo (ranchu/goldfish) nút bị khóa: **FAIL** SHADOWS_ALL làm sập tiến trình emulator SwiftShader 2/2 lần. Chưa thử trên điện thoại. |
| SUV | Ảnh xe bám 3D trước đây raster màu phẳng, không chiếu sáng. Nay đổ bóng Lambert + Blinn-Phong theo pháp tuyến mặt, khử răng cưa 2× supersampling, đèn hậu/xi-nhan/DRL tự phát sáng, bản đêm có quầng đèn hậu. Tính một lần trên luồng nền, đổi theo ngày/đêm, không tốn FPS. Bóng tiếp xúc giữ như R14.6. Marker HERE 3D (góc tự do, 2D) giữ nguyên 2.298 tam giác. Chưa làm LOD riêng vì ảnh bám là bitmap tĩnh. |
| Hiệu năng | Bỏ polyline glow 12 dp bán trong suốt riêng. Quầng tuyến nay là viền đục của chính polyline cyan (ngày teal tối, đêm cyan đậm). Thử nghiệm ở [exp](artifacts/R148/exp): bỏ glow +14%, bỏ viền khối nhà chỉ +2% (giữ viền). Viền bán trong suốt cũng gây chậm, nên mọi màu tuyến đều đục. |
| Công cụ | `tools/probe.py` (dựng lại runner Codex), `tools/ab.sh` (A/B xen kẽ, `install -d`), `tools/build.sh`, `tools/compare_html.py`. GestureProbe nhận `-e shadows yes`. |

## Đo trên Android 13, VF7 2560 × 1600, SwiftShader

A/B xen kẽ 3 vòng trong cùng phiên emulator, cài lại cặp APK mỗi lượt. Baseline build lại từ `ed3f9f5`, SHA trùng APK R14.7 (`823DEEB6…`). Cùng kịch bản GestureProbe compare: đêm, 1×, Lê Thánh Tôn → Chợ Bến Thành, SurfaceFlinger SurfaceView HERE 3 giây cuối.

|Chỉ số|R14.7 (3 lượt)|R14.8 (3 lượt)|Thay đổi|
|---|---:|---:|---:|
|FPS|12.69|15.26|+20.3%|
|Khung trung bình ms|78.85|65.60|-16.8%|
|P95 ms|111.19|87.45|-21.4%|
|CPU ms / 8,5 s|9755.67|9576.67|-1.8%|
|PSS kB|205084.33|205061.67|-0.0%|

Từng lượt: R14.7 12,64 / 12,43 / 13,00 FPS, R14.8 15,80 / 15,38 / 14,60 FPS. Lượt riêng bản cuối 15,69 FPS. **Vẫn FAIL mục tiêu 30 FPS** trên máy ảo. Số đo trước khi emulator khởi động lại (13,06 FPS R14.7) không trộn vào bảng.

## Kiểm thử

- PASS 12/12 GestureProbe touch (pinch, xoay, giữ zoom, tự bám lại sau ~8 s, định tâm, 2D/3D giữ tuyến, 2×/4×), chạy 2 lần.
- PASS Replay Java (lọc GPS, góc, ngưỡng camera, tạm dừng, tính lại tuyến). Không đổi Track.java, thuật toán GPS R14.6/R14.7 giữ nguyên.
- PASS 9 cảnh cùng tọa độ/hướng/nghiêng/khoảng cách tới 2 chữ số (kiểm trong compare_html.py) + 2 cặp cận cảnh SUV.
- PASS Traffic: tuyến cyan thu hẹp, dải xanh lá HERE vẫn thấy.
- FAIL bóng đổ HERE trên máy ảo (sập emulator). Đã chặn trên máy ảo.
- NOT TESTED: điện thoại OPPO Find X8 Ultra, xe thật, GNSS ngoài trời, nhiệt, pin, chạy dài; hiển thị cầu/hầm trên tuyến có cầu vượt thực (chỉ áp style, chưa có cảnh kiểm chứng); bóng đổ trên GPU thật.

## Lưu ý cho phiên sau

- Emulator: `emulator -avd VF7_2_3_Screen -port 5554 -no-window -no-snapshot -no-audio -gpu swiftshader_indirect`. Sau khi khởi động: `appops set com.android.shell android:mock_location allow`, `cmd location providers add-test-provider gps`, `set-test-provider-enabled gps true`. Khi xong nên khôi phục quyền vị trí giả lập mặc định.
- Nếu preference `shadows` bị lưu `true` trên máy ảo cũ, R14.8 vẫn tắt bóng đổ do kiểm tra `SceneStyle.EMULATOR`.
- R14.9 tiếp theo: Traffic Assistance 2.0, Navigation Event Engine, Flash Animation 2.0 (xem MASTER_TASK_R14.7-R15.0.md mục 6, 7).
