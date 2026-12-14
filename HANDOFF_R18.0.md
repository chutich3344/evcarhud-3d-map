# EVCarHUD R18.0 · Production Optimization

14/12/2026 · Nhánh `chatgpt/v92r14-7-premium-reality-2` · Nền R17.0 `954dd48` · Claude Code

[APK debug 4.16.0 (489)](artifacts/HERE-R18.0-489-test.apk) · [So sánh 11 cặp R17.0/R18.0](artifacts/R180/Compare.html) · [A/B](artifacts/R180/ab/summary.md) · [Soak 10 phút](artifacts/R180/soak/summary.md) · [Tiết kiệm pin](artifacts/R180/eco) · [Dải làn (mô phỏng)](artifacts/R180/events-lanes.png)

SHA-256 `A3D20A95ACB24BFD59F8618356F5BE6539DCC364FE56C8DE4255E11F00E98B5F`, 159.208.455 byte, chữ ký v2 hợp lệ.

## Thay đổi

| Hạng mục | Nội dung |
| --- | --- |
| Tiết kiệm pin | Mục menu mới “Tiết kiệm pin · 30 FPS / Tắt” (icon lá, lưu trong preference, mặc định Tắt). Giới hạn `MapView.setFrameRate` 30 thay vì 40 khi bản đồ chuyển động. |
| LANE ADAS | `LaneStrip` dưới ô hướng rẽ, chỉ hiện khi `Lanes.visible()` trả dữ liệu hợp lệ. Bản phát hành dùng `Lanes.Source.NONE` → không bao giờ hiện. Nguồn tương lai (camera/HERE Navigate/CAN) chỉ cần cài `Lanes.Source`. |
| Kiểm thử dài hạn | `probe.py soak` (GestureProbe `soak`): mô phỏng 4× lặp tuyến, mỗi vòng đổi ngày/đêm (nạp lại scene), ghi PSS/heap/luồng/CPU mỗi 30 s; `tools/soak_report.py` tổng hợp. |
| Đo nhàn rỗi | Khi xe đứng yên, HERE không render khung nào (render theo nhu cầu), CPU tiến trình ≈ 4% một lõi. Không cần tối ưu thêm cho đèn đỏ. |

## Kết quả (Emulator VF7 `-gpu host`, KHÔNG phải điện thoại)

### Tiết kiệm pin (cùng APK, xen kẽ 3 vòng, benchmark 8,5 s)

| | FPS | P95 ms | CPU ms / 8,5 s |
| --- | ---: | ---: | ---: |
| Tắt (40) | 40,06 | 35,3 | 2667 / 2579 / 2575 (trung vị 2579) |
| Bật (30) | 30,00 | 35,7–50,7 | 1935 / 1995 / 4375 (trung vị 1995) |

CPU trung vị −23%. Vòng eco3 có CPU 4375 ms bất thường (FPS và P95 vẫn bình thường, nghi do máy chủ), ghi nhận nguyên trạng.

### Soak 10 phút

Mô phỏng 4× lặp tuyến HERE 0,7 km, mỗi vòng đổi ngày/đêm. PASS: 0 crash, PSS không tăng bất thường (giới hạn kiểm tra 60 MB sau phút đầu).

|Chỉ số|Giá trị|
|---|---:|
|Cửa sổ FPS 3 s (4×)|199|
|FPS trung bình|55.4|
|FPS thấp nhất / P5|47.1 / 50.0|
|Thời gian|576 s|
|Số vòng tuyến|47|
|PSS đầu → cuối|166 → 207 MB|
|PSS sau phút 1: min / max|192 / 207 MB|
|Java heap đầu → cuối|10 → 5 MB|
|Luồng đầu → cuối|57 → 60|
|CPU tiến trình|54% một lõi|
|FATAL EXCEPTION|0|

FPS ở đây là FPS khung UI của app (Choreographer), không phải FPS SurfaceFlinger của HERE.

### A/B R17.0 → R18.0 (Tiết kiệm pin Tắt)

|Chỉ số|R17.0 (3 lượt)|R18.0 (3 lượt)|Thay đổi|
|---|---:|---:|---:|
|FPS|40.12|39.86|-0.7%|
|Khung trung bình ms|24.93|25.09|+0.7%|
|P95 ms|36.26|36.97|+1.9%|
|CPU ms / 8,5 s|4204.33|4360.67|+3.7%|
|PSS kB|212496.67|212261.33|-0.1%|

FPS và P95 không đổi. CPU: gộp mọi lượt của phiên (A/B 5 vòng, đảo thứ tự 2 vòng, A/A 2+2), R17 trung bình 4190 ms, R18 4388 ms (**+4.7%**). A/A cùng APK chênh tới 9% giữa hai lượt, nhưng R18 cao hơn ở 7/7 cặp R17–R18. Thay đổi R18 không chạy mỗi khung (dải làn ẩn, một lời gọi `Lanes.visible` mỗi 250 ms), chưa tìm ra nguyên nhân → **cần đo lại trên điện thoại**. Lưu ý: sau bài soak CPU của cả hai bản tăng từ ~2400 lên ~4200 ms (nhiễu máy chủ), nên chỉ so trong cùng phiên.

Bản APK cuối có thêm sửa bố cục điện thoại (menu, banner) sau A/B; các sửa này không đổi bố cục VF7 (1280×800 dp).

### Hồi quy

| Bài | Kết quả |
| --- | --- |
| Sự kiện 4×: vệt sáng, ùn tắc (vùng chèn thử), mũi tên rẽ, dải làn (nguồn SIMULATED chèn thử trong mô phỏng) hiện rồi ẩn với nguồn phát hành, đến đích | PASS 6/6 |
| GPS Status + thông báo [yếu, khôi phục, mất, khôi phục] | PASS |
| Touch 12/12, lệch tuyến GPS 5/5 | PASS |
| NavEvents 37/37, Lanes 16/16, Replay | PASS |
| Điện thoại ngang/dọc (wm size 3168×1440 / 1440×3168, 560 dpi): **sửa** menu 8 mục bị tràn (mục cuối bị cắt) và banner đè nút tìm kiếm | PASS sau sửa (`artifacts/R180/phone-*.png`) |
| FATAL EXCEPTION trong toàn bộ log R18 | 0 |

## 30 FPS trên OPPO Find X8 Ultra

NOT TESTED — chưa có thiết bị trong phiên. Dữ kiện để đánh giá: VF7 GPU host đạt trần 40 FPS với P95 ≈ 35 ms; SwiftShader (CPU) 15,9 FPS. App đã khóa 40 FPS và có chế độ 30 FPS. Đề nghị đo trên máy thật:

```
adb shell dumpsys SurfaceFlinger --latency "SurfaceView[com.evcarhud.map3d.pure/com.evcarhud.map3d.pure.Drive](BLAST)#N"
python tools/probe.py compare artifacts/phone phone          # khi máy nối adb, cùng script
SOAK_MIN=30 python tools/probe.py soak artifacts/phone soak  # nhiệt độ: adb shell dumpsys thermalservice
```

## Việc tiếp theo cho phiên sau

1. Đo trên OPPO Find X8 Ultra: FPS (40 và 30), nhiệt (`dumpsys thermalservice`), pin (`dumpsys batterystats`), bật thử Bóng đổ.
2. Chạy GPS thật ngoài trời: cảnh báo GPS yếu/mất trong hầm, mũi tên rẽ, lệch tuyến.
3. Nếu có nguồn làn hợp lệ: cài `Lanes.Source` (MEASURED/MAP), không dùng ESTIMATED khi GPS thật.
4. Cân nhắc bake SUV nhiều góc (sprite theo bearing) cho chế độ xem tự do.
