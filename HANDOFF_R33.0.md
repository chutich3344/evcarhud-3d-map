# EVCarHUD R33.0 · Mũi tên vừa phải, ít nhà che đường, trời ≤ 25%, xe theo mét

16/12/2026 · Issue #8 (R31–R34) · Auto Runner V1.1 (Claude) · `chatgpt/v92r14-7-premium-reality-2` · nền R32.0 `09c6226`

[APK debug 4.31.0 (504)](artifacts/HERE-R33.0-504-test.apk) · [11 cặp cảnh cố định R32 → R33](artifacts/R33/Compare.html) · [5 cặp camera tự canh + mũi tên](artifacts/R33/View.html)

SHA-256 `F933745932F3BB9AC2E84ADCAF9345F38B02B0B3AA8F14034A9B2FCEDE81A446`, 183.001.495 byte. Chữ ký v2 hợp lệ. Chỉ thử trên emulator VF7, **điện thoại thật NOT TESTED**.

## Thay đổi (theo góp ý video R30)

- **Mũi tên rẽ nhỏ hơn khoảng 35%**: đầu mũi tên `MapArrow` 18 → 12 dp, thân theo zoom 13/16/18/20 từ 6/12/22/34 xuống 4/8/14/22 dp. Vẫn là `MapArrow` HERE trắng, tô cyan khi qua giao lộ.
- **Giảm nhà che đường**: mục tiêu trời khi dẫn đường hạ từ 22% xuống **18%** (`Drive.SKY_GOAL`, chủ dự án yêu cầu ≤ 25%). Camera bớt nghiêng (75,1° → 74,0° trên tuyến thử), nhìn xuống giữa các khối nhà nhiều hơn. Đây là giải pháp camera. HERE Explore không cho chỉnh độ mờ/độ cao nhà theo vùng, và route polyline vẫn bị depth của nhà HERE che (giới hạn SDK).
- **Xe theo mét**: menu "Cỡ xe" thêm lựa chọn thứ tư **"theo mét"**. Xe vẽ đúng bề rộng VF7 thật 1,89 m tại điểm camera, tính lại theo pixel/mét mỗi khi camera đổi. Ba mức 65/80/100% giữ nguyên, mặc định không đổi (65%).
- Tuyến vẫn cyan, giữ nguyên.
- Probe mới `python tools/probe.py view <dir> <p>`: dừng mô phỏng ở 20/50/80% tuyến, để camera tự canh trời, ghi pitch/tỉ lệ trời, đếm điểm ảnh tuyến cyan còn thấy được.

## Kiểm thử VF7 (`-gpu host`)

| Hạng mục | R32 | R33 |
|---|---|---|
| Trời khi dẫn đường (3 điểm dừng) | 23,1 / 22,9 / 23,1 % | **18,9 / 18,7 / 18,9 %** (≤ 25% PASS) |
| Điểm ảnh tuyến cyan thấy được | 4903 / 3193 / 2039 | **5073 / 3475 / 2192** (+3,5 / +8,8 / +7,5 %) |
| FPS 8,5 s (`compare`, trần 40) | 39,55, P95 35,1 ms | 39,91, P95 35,0 ms |
| events, touch | PASS | PASS |
| Unit test Java | ALL PASS | ALL PASS (không đổi lớp thuần) |
| Chữ ký v2 | | PASS |
| Xe "theo mét" trên điện thoại, FPS/nhiệt OPPO | | NOT TESTED |

## Ghi chú trung thực

- Mức giảm che khuất đo bằng số điểm ảnh tuyến cyan trên một tuyến nội đô ngắn (Q1), không phải đo depth. Cải thiện có nhưng nhỏ (+3–9%). Muốn không còn nhà che đường cần một trong hai: renderer có depth chung (không có với HERE + Filament, xem R27), hoặc tắt nhà 3D. Footprints sẵn có khi xe lệch tuyến.
- Cảnh `compare` khóa pitch 74°, nên trang Compare.html chủ yếu xác nhận không có hồi quy. Khác biệt camera xem ở View.html.
- Offline search/routing (phần R33 của Issue #8): BLOCKER SDK/giấy phép như audit R31/R32, không mua credits.
