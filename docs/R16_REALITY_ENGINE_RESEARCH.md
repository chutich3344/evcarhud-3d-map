# R16 · Nghiên cứu Advanced Reality Engine

14/12/2026 · Claude Code · Prototype: `android/fila` (app id `com.evcarhud.map3d.fila`, không phát hành)

## Câu hỏi

Có thể thay hoặc bổ sung HERE renderer bằng Google Filament (PBR, glTF/GLB, AO, LOD, instancing, KTX2, Vulkan) để đạt chất lượng AMAP/MapCar mà không phá kiến trúc HERE Pure Native?

## Ràng buộc kỹ thuật đã kiểm chứng

| Hạng mục | Kết quả |
| --- | --- |
| Truy cập GL context / depth buffer của HERE | **Không có.** `MapView` là SurfaceView riêng, HERE Explore 4.28.2 không mở API render tùy chỉnh, không chia sẻ depth. |
| Hệ quả | Vật thể Filament không thể bị nhà HERE che khuất đúng (occlusion). Chỉ vật thể **gắn màn hình** (xe ở chế độ follow) ghép được an toàn. Nhà, cây, cầu bằng Filament sẽ "nổi" trên nhà HERE → loại. |
| Tọa độ / camera | Đồng bộ được bằng `geoToViewCoordinates` + tilt/bearing/range của HERE, nhưng sai số 1 khung (hai renderer độc lập) gây trượt khi xoay nhanh. Không cần cho xe follow vì xe đứng yên trên màn hình. |
| Filament mới nhất (1.76–1.81) | Yêu cầu compileSdk 37, không hợp AGP 8.2.1 của dự án. Dùng **1.74.1** (compileSdk 34 được). |
| SwiftShader (máy ảo cũ) | Filament làm **sập tiến trình emulator** (exit 139) ngay khung đầu, giống bóng đổ HERE. Chạy được với `-gpu host` (RTX 2070 SUPER). |
| Vulkan | Filament hỗ trợ, nhưng HERE vẫn dùng GLES; hai API song song không giảm chi phí. Không thử. |
| Cây xanh, landmark, địa hình | HERE Explore không có các lớp này; dựng bằng Filament sẽ không có occlusion và không có dữ liệu vị trí cây được phép dùng → không làm. |
| Làn đường / giao thông | Không dựng dữ liệu giả. |

## Prototype và số đo (máy ảo VF7, `-gpu host`, 3 vòng xen kẽ)

Overlay Filament 300 dp chứa SUV PBR (GLB 170 KB từ `tools/obj2glb.py`), sun + IBL, MSAA 4×, SSAO, trên HERE 3D đang di chuyển 15 m/s.

|Chế độ|HERE FPS|P95 ms|CPU % (1 lõi = 100)|PSS MB|Khung Filament / 3 s|
|---|---:|---:|---:|---:|---:|
|Chỉ HERE|59.4|22.9|48|150|0|
|Filament khi cần|58.5|29.8|47|214|0|
|Filament mỗi khung|58.9|28.6|115|215|174|

- Render Filament mỗi khung: **+67% một lõi CPU** → nhiệt và pin, không chấp nhận cho xe.
- Render khi cần: CPU không đổi nhưng **+64 MB RAM**, APK +21 MB, thêm một GL context, và vẫn sập trên SwiftShader.
- HERE FPS gần như không đổi vì GPU host dư sức; trên điện thoại GPU dùng chung, hai renderer sẽ cạnh tranh.

## Quyết định

**Giữ HERE renderer.** Dùng Filament như **công cụ bake ngoại tuyến**:

1. `android/fila` chế độ `bake` render SUV PBR (vật liệu sơn/kính/cao su/kim loại/đèn phát sáng, IBL studio tự sinh có mip, mặt trời đổ bóng, SSAO, MSAA 4× + siêu mẫu 2×, tone mapping Khronos PBR Neutral) với **đúng phép chiếu trực giao** của `SuvProjection` (152 px/m ở 512 px, gốc 256,388, nhìn từ sau 20°).
2. Kết quả `suv_pbr_day.png`, `suv_pbr_night.png` (≈125 KB mỗi ảnh) nằm trong assets app chính. `SuvProjection` nạp chúng làm lớp thân xe, giữ bóng tiếp đất và quầng đèn đêm, có fallback về rasterizer cũ.
3. Chi phí runtime: **0** (không thư viện mới, không GL context, cùng một ImageView như trước).

Nếu sau này cần xe xoay tự do bằng 3D thật (chế độ free view), có thể dùng cách bake nhiều góc (sprite sheet theo bearing) trước khi cân nhắc Filament runtime.

## Tái tạo

```
python tools/obj2glb.py android/pure/src/main/assets/touring.obj android/pure/src/main/assets/touring.png android/fila/src/main/assets/touring.glb
gradlew -p android :fila:assembleDebug           # lần đầu cần mạng để tải Filament 1.74.1
adb install -r android/fila/build/outputs/apk/debug/fila-debug.apk
adb shell am start -n com.evcarhud.map3d.fila/.Proto --es mode bake      # emulator -gpu host hoặc điện thoại
adb pull /sdcard/Android/data/com.evcarhud.map3d.fila/files/suv_pbr_day.png
python tools/proto_ab.py artifacts/R160/proto-ab 3                        # A/B none / demand / frame
```
