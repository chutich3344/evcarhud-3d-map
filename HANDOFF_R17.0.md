# EVCarHUD R17.0 · Premium Navigation

14/12/2026 · Nhánh `chatgpt/v92r14-7-premium-reality-2` · Nền R16.0 `153371c` · Claude Code

[APK debug 4.15.0 (488)](artifacts/HERE-R17.0-488-test.apk) · [So sánh 11 cặp R16.0/R17.0](artifacts/R170/Compare.html) · [A/B](artifacts/R170/ab/summary.md) · [Mũi tên rẽ](artifacts/R170/events-arrow.png) · [Mũi tên khi qua giao lộ](artifacts/R170/events-arrow2.png) · [GPS yếu/mất/khôi phục](artifacts/R170)

SHA-256 `DB25CA6190A9A204805EB851287BFCF26B522F62500A7A1928DD752F28C6D8D9`, 159.202.828 byte, chữ ký v2 hợp lệ.

## Thay đổi

| Hạng mục | Nội dung |
| --- | --- |
| Mũi tên rẽ trên mặt đường | `MapArrow` HERE (không GL riêng) vẽ từ 42 m trước tới 30 m sau giao lộ (cao tốc 70/46 m), hiện khi còn 260 m (cao tốc 520 m). Trắng trên tuyến cyan, **tô cyan dần** khi xe đi qua, bị nhà che theo chiều sâu, độ rộng theo zoom (≈ bề rộng làn đường). Là thông tin dẫn đường nên vẫn hiện khi tắt Hiệu ứng và ở 2D. Chỉ giao lộ thật (bỏ DEPART/ARRIVE/CONTINUE). |
| Cảnh báo GPS | `NavEvents.gps`: banner “GPS yếu · ±N m · Vị trí có thể lệch”, “Mất GPS · Đang dùng vị trí cuối”, “✓ Đã khôi phục GPS”. Cooldown 15 s cho cùng mức, leo thang (yếu → mất) luôn báo, khôi phục chỉ báo sau một cảnh báo đã hiện. Không báo trong mô phỏng và màn hình chờ. |
| LANE ADAS (chuẩn bị cho R18) | `Lanes`: Snapshot bất biến, Source.NONE mặc định, từ chối số làn < 1, dữ liệu cũ > 1,5 s, độ tin cậy < 0,6, dữ liệu mô phỏng/ước lượng khi GPS thật. Chưa nối UI. |
| Khác | Nhãn app “EVCarHUD” (trước ghi R14.6). Probe `events` chụp mũi tên, probe `gps` kiểm thông báo. |

Đã có từ trước và được kiểm lại, không làm lại: bầu trời FSD tự chỉnh về 25% (log `farY=244–245`), tuyến cyan tách khỏi Live Traffic, kéo/zoom/xoay tự do khi dẫn đường (touch 12/12).

## Kiểm thử (Emulator VF7 `-gpu host`, KHÔNG phải điện thoại)

| Bài | Kết quả |
| --- | --- |
| Sự kiện 4×: vệt sáng rẽ, cảnh báo ùn tắc (vùng chèn thử trong mô phỏng), mũi tên rẽ tô dần, đến đích | PASS 4/4 |
| GPS Status: đang tìm → tốt → yếu → mất → khôi phục; thông báo [yếu, khôi phục, mất, khôi phục] | PASS |
| Touch 12/12, lệch tuyến GPS 5/5 | PASS |
| NavEvents 37/37, Lanes 15/15, Replay | PASS |
| A/B R16.0 → R17.0, 3 vòng: FPS 40,07 → 40,12 (trần 40), P95 và CPU trong nhiễu (bảng bên dưới) | PASS, không suy giảm |
| Điện thoại, xe thật | NOT TESTED |

Lưu ý: ảnh “weak” trong bài GPS có thể còn banner “Đã khôi phục” của lần trước (khoảng trống fix lúc khởi động lạnh tạo một chu kỳ yếu → tốt ngắn), banner tự ẩn sau 2,6 s.

## A/B (emulator `-gpu host`)

|Chỉ số|R16.0 (3 lượt)|R17.0 (3 lượt)|Thay đổi|
|---|---:|---:|---:|
|FPS|40.07|40.12|+0.1%|
|Khung trung bình ms|24.96|24.93|-0.1%|
|P95 ms|34.88|34.99|+0.3%|
|CPU ms / 8,5 s|2340.33|2396.33|+2.4%|
|PSS kB|206693.67|212932.67|+3.0%|
