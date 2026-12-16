# R27 · Audit 3D Reality Prototype A/B/C (Issue #7)

16/12/2026 · Auto Runner V1.1 (Claude) · HERE SDK Explore 4.28.2 · Filament 1.74.1 · Emulator VF7 `-gpu host` (RTX 2070 SUPER). Điện thoại thật NOT TESTED.

## 1. Kết luận ngắn

- **Đồng bộ camera HERE → Filament khả thi và chính xác.** Dựng lại camera HERE thành camera lỗ kim (mục tiêu, bearing, tilt, khoảng cách từ `MapCamera.State`, điểm chính và tiêu cự đo bằng `geoToViewCoordinates`). Sai lệch so với chiếu của chính HERE (đỉnh tuyến trong 500 m phía trước, mỗi 10 khung): trung vị mỗi cửa sổ 3 s 0,0–0,1 px. Tối đa từng cửa sổ thường 0,1 px, có cửa sổ 3,3 / 10,9 / 15,8 px khi camera đổi hướng nhanh (HERE vẽ trên luồng riêng nên có thể lệch một khung). Không có sai lệch hệ tọa độ HERE/OSM vì chỉ dùng hình học HERE.
- **Không ghép được chiều sâu.** HERE không cho truy cập depth buffer hay GL context. Lớp Filament luôn nằm trên toàn bộ HERE: nhà 3D không thể che tuyến hoặc xe Filament. Ở góc nhìn bám đường (đường trước mặt, nhà hai bên) lỗi này ít lộ, nhưng ở chỗ rẽ sau nhà cao tầng thì tuyến Filament vẽ đè lên tường. Đây là giới hạn kiến trúc, không sửa được bằng code app.
- **Không có dữ liệu để làm mặt đường "thật".** HERE Explore tại VN chỉ có tim đường + thuộc tính (audit R19/R23). Không có bề rộng, số làn, vạch, đảo, vạch qua đường. Lớp B vì vậy chỉ là **dải tuyến 3 m** trên tim tuyến HERE (bề rộng hiển thị, không phải bề rộng đường). Lớp C có làn 3,5 m **tổng hợp**, gắn nhãn DEMO đỏ trên màn hình.
- **Chi phí lớn trên emulator.** B/C tăng CPU từ ~55% lên ~150% một lõi. Trên VF7 hôm nay, Filament chỉ ra ~10 khung/s (bộ đếm fence của gfxstream). Chưa đo được trên OPPO.
- **Đề xuất:** giữ HERE Native cho app lái xe. Hybrid B chỉ đáng thử tiếp nếu chủ dự án thấy giá trị hình ảnh trên điện thoại thật. Không nâng cấp lên hybrid trước khi có nghiệm thu bằng mắt của chủ dự án (Issue #7).

## 2. Khả năng HERE SDK Explore 4.28.2 (đã kiểm)

| Hạng mục | Có / Không | Ghi chú |
|---|---|---|
| Tuyến, chỉ dẫn, traffic, tìm kiếm | Có | Dùng trong app (R14–R26). |
| Hình học tuyến | Có | 117 đỉnh cho tuyến thí điểm 5.070 m. Đỉnh có **cao độ** (tối đa 15 m). |
| Bề rộng đường, làn, vạch, đảo (VN) | Không | Audit R19, R23. Polygon đường chỉ Nhật Bản. |
| Cầu/hầm theo span | Có | `StreetAttributes`, R20. |
| `MapCamera.State` (mục tiêu, bearing, tilt, khoảng cách) | Có | Đủ để dựng camera ngoài. |
| `geoToViewCoordinates` | Có | Chiếu một điểm. Có xét cao độ nếu `GeoCoordinates` có altitude. |
| Depth buffer / GL context / custom render pass | Không | Không ghép depth được. |
| `MapMarker3D` (OBJ + texture) | Có | Dùng cho xe và ghim đích. Không PBR, tắt depth để luôn thấy. |

**Bẫy đã gặp:** đo sai lệch bằng đỉnh tuyến có cao độ cho kết quả 120–180 px. Nguyên nhân: `geoToViewCoordinates` nâng điểm theo altitude (≈20 px mỗi mét ở 115–150 m). Sau khi chiếu ở mặt đất (altitude bỏ đi, đúng như HERE vẽ bản đồ phẳng), sai lệch về 0 px. Lớp Filament vẽ ở cao độ 0.

**Giấy phép:** Lab dùng cùng khóa SDK Explore, không gọi dịch vụ mới, không lưu tile HERE. Logo HERE vẫn hiển thị trong mọi ảnh. Việc phủ lớp render riêng lên bản đồ HERE trong sản phẩm phát hành cần chủ dự án tự đối chiếu điều khoản HERE (Agent không đọc được hợp đồng tài khoản).

## 3. Kiến trúc Lab 3D (đã dựng, chạy được)

- `Lab3D` là Activity riêng, có icon launcher riêng "EVCarHUD Lab 3D". `Drive` không mở hay tham chiếu tới Filament. Mặc định của app lái xe không đổi.
- HERE `MapView` (SurfaceView) ở dưới. Filament vẽ trong SurfaceView trong suốt lớp `media overlay` ở giữa. HUD Android ở trên. TextureView được thử trước và bị kẹt trên VF7.
- Mỗi khung: `ReplayClock` → vị trí xe → `MapCamera.lookAt` (khi bám xe) → đọc lại `MapCamera.State` → `CameraSync` → `Camera.lookAt` + `setCustomProjection` của Filament. Khi người dùng kéo, thu phóng hoặc xoay, HERE tự đổi camera, Filament đi theo. Sau 8 s tự về xe, có nút "Về xe".
- Lưới runtime: `Glb` viết glTF nhị phân (vị trí, pháp tuyến, chỉ số, vật liệu PBR), nạp bằng gltfio ubershader. Dải tuyến 3 m nhựa (roughness 0,88) + vạch cyan 1,1 m phát sáng nhẹ. Chế độ C thêm vạch đứt 3/6 m tại ±1,75 m và vạch biên ±5,15 m (DEMO).
- SUV: `touring.glb` (R16 PBR, mét thật 1:1), đổ bóng mặt trời (cascade 2, xa 140 m).
- Ngày/đêm: HERE `NORMAL_DAY/NIGHT` + đổi cường độ đèn Filament.

## 4. Đo trên VF7 (không quy cho OPPO)

Tuyến thí điểm Nguyễn Hữu Cảnh (10.7880,106.7150) → Vũ Tông Phan đầu ĐB (10.7983,106.74416), 5.070 m, 17 chỉ dẫn HERE. 2560×1600, emulator `-gpu host`. GPU host ở P8 (300 MHz) lúc đo, HERE chỉ đạt ~19 FPS SurfaceFlinger cả ở chế độ A (R26 hôm qua ~38–40). Chỉ dùng số dưới đây để so tương đối giữa A/B/C trong cùng phiên.

`python tools/lab.py perf artifacts/R27/lab 24` (mặc định) và `LAB_EXTRA="--es sync yes"` (chờ GPU mỗi khung):

| Chế độ | FPS Choreographer | FPS lớp HERE | P95 ms | CPU % một lõi | PSS MiB | Khung Filament / 3 s |
|---|---:|---:|---:|---:|---:|---:|
| A HERE gốc | 54,0 | 19,1 | 75,2 | 54 | 215 | 0 |
| B HERE + PBR | 33,1 | 16,1 | 97,3 | 154 | 221 | 32 |
| C Concept | 38,0 | 16,3 | 97,5 | 152 | 216 | 30 |
| B (sync) | 8,9 | 17,1 | 86,8 | 149 | 218 | 27 |

- Filament dùng ~60 ms luồng chính mỗi khung (đa phần chờ `beginFrame`). Trên VF7 khung Filament bị bỏ (frame skipper đợi fence GPU). Ở một số lần chạy ra 0 khung trong nhiều giây. Prototype R16 `:fila` cũng bị tương tự trong cùng phiên, nên đây là trạng thái emulator. Khởi động lại Android khách không hết. Bật `sync` thì ra khung đều nhưng chậm (~115 ms). **Không kết luận được FPS Filament trên điện thoại.**
- Replay `ReplayClock` chạy đủ tuyến ở 8× và 16×. Cả 17/17 chỉ dẫn được phát một lần, đúng thứ tự. Trễ tối đa 3 m (8×) và 7 m (16×) sau điểm chỉ dẫn. Dừng đúng ở đích, sau 456–457 s thời gian ảo. `python tools/lab.py replay artifacts/R27/lab 16`.

## 5. Phương án thay thế (nếu hybrid không đạt)

1. **Giữ HERE Native, tăng chất lượng phần có dữ liệu:** ghim đích 3D (đã làm R27), mũi tên, cầu/hầm, ánh sáng. Rẻ, an toàn, không lệch.
2. **Hybrid chỉ cho vật thể neo màn hình** (xe, ghim, mũi tên gần) mà không cần bị nhà che. Đây là phạm vi R16 đã chứng minh.
3. **Dữ liệu làn thật:** cần nguồn khác (HERE HD Live Map, gói trả phí và cần tài khoản), hoặc ghi LANE AI thật từ camera xe. Cả hai cần chủ dự án quyết định và không thuộc phạm vi Agent (không mua credits, không đăng nhập dịch vụ mới).
4. **Renderer riêng toàn phần (bỏ HERE renderer):** cần tile vector có giấy phép render riêng. Hiện không có. Trái với kiến trúc khóa của dự án.

## 6. R28–R29 bổ sung trong Lab

- R28: cầu và hầm theo `Span.getStreetAttributes()` của tuyến HERE. Cầu vẽ mặt bê tông 3,6 m với vạch biên, hầm chỉ vẽ vạch cyan đứt. Không dùng altitude để nâng lớp Filament (HERE vẽ bản đồ phẳng, nâng sẽ lệch).
- R29: nút "Giao thông" (HERE traffic flow) và viền dải tuyến tô theo jam factor thật của span HERE: cam từ 5 (chậm), đỏ từ 8 (ùn tắc/chặn), cùng ngưỡng `NavEvents.jamLabel`. Vạch tuyến luôn cyan nên không lẫn với màu traffic. Nút cự ly 70/115/180 m. Tỷ lệ trời đo bằng chiếu điểm cách 20 km trên mặt đất: 0% ở tilt 62° (mọi cự ly). App lái xe giữ 22–23% (R24).

## 7. Đối chiếu tiêu chí kiểu CarView AA (không khẳng định ngang bằng)

Không có ảnh tham chiếu CarView AA trong repo. Bảng dưới đây so theo tiêu chí, dựa trên ảnh VF7 trong `artifacts/R27`–`R29`.

| Tiêu chí | A HERE gốc | B HERE + PBR | C Concept | Ghi chú |
|---|---|---|---|---|
| Mặt đường đúng bề rộng, số làn | Không (HERE vẽ theo cấp đường) | Không. Dải tuyến 3 m hiển thị | Không. Làn DEMO | BLOCKER dữ liệu VN |
| Vạch làn, vạch qua đường, đảo | Không | Không | Tổng hợp, có nhãn | Không dùng ở chế độ GPS thật |
| Xe 3D tỷ lệ thật, PBR | Marker cố định dp | Có (1:1 mét) | Có | Ở 115 m xe nhỏ, 70 m rõ hơn |
| Ánh sáng, bóng | Phẳng | Mặt trời + IBL. Đã bật bóng xe nhưng không thấy rõ trên ảnh VF7 | Như B | Không có bóng lên mặt bản đồ HERE |
| Tuyến tách khỏi màu traffic | Có | Có, viền cam/đỏ theo jam | Như B | |
| Ngày/đêm | Có | Có | Có | |
| Trời ≤ 25% | 0% | 0% | 0% | |
| Nhà che tuyến/xe đúng | Đúng | **Sai** (không có depth) | **Sai** | Giới hạn kiến trúc |
| Cử chỉ kéo, xoay, về xe | PASS | PASS (lớp Filament bám theo, 0 px) | PASS | `tools/lab.py touch` |
| Chi phí | Thấp | CPU ~3×, Filament ~10 khung/s trên VF7 | Như B | Điện thoại NOT TESTED |

Kết luận: B/C đẹp hơn A ở dải tuyến, xe và traffic trên tuyến. Kém hơn A ở việc nhà không che được lớp Filament, và chi phí cao hơn. Chưa đạt mức "3D chân thực" kiểu CarView. Thiếu dữ liệu làn/bề rộng và depth HERE.
