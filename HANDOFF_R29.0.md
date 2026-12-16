# EVCarHUD R29.0 · Lab 3D: traffic trên tuyến, cự ly, ngày/đêm, đối chiếu tiêu chí

16/12/2026 · Issue #7 (R27–R30) · Auto Runner V1.1 (Claude) · `chatgpt/v92r14-7-premium-reality-2` · nền R28.0 `2c62efd`

[APK debug 4.27.0 (500)](artifacts/HERE-R29.0-500-test.apk) · [10 cặp ảnh](artifacts/R29/Compare.html) · [Audit + bảng tiêu chí](docs/R27_3D_LAB_AUDIT.md)

SHA-256 `4D4E95B5DE2B505D40CBDDF04091212FA34F3A02CCCCF13ECE1670644717FA6`, 182.993.303 byte. Chữ ký v2 hợp lệ. Chỉ thử trên emulator VF7, **điện thoại thật NOT TESTED**. App lái xe (`Drive`) không đổi so với R27/R28.

## Thay đổi (chỉ trong Lab 3D)

- Nút **Giao thông**: bật traffic flow HERE. Ở B/C, hai viền dải tuyến tô theo jam factor thật của span HERE trên tuyến: cam từ 5, đỏ từ 8 (cùng ngưỡng `NavEvents.jamLabel`). Vạch tuyến luôn cyan nên không lẫn với màu traffic. Log `structures … jam=from-to/factor`.
- Nút **cự ly** 70/115/180 m (`--es range`). Ở 70 m, xe PBR mét thật nhìn rõ.
- Tỷ lệ trời đo trong log (`skyPct`): 0% ở tilt 62°, đạt mục tiêu ≤ 25%. App lái xe giữ 22–23% từ R24.
- Ngày/đêm: đèn Filament mạnh hơn ban đêm (mặt trời 30.000, IBL 26.000) để thấy dải tuyến và xe. Vạch cyan phát sáng mạnh hơn.
- `tools/lab.py scenes`: chụp nhiều chế độ cho một APK, tự chụp lại khi VF7 trả khung xám.
- Audit thêm bảng đối chiếu tiêu chí kiểu CarView AA. **Không khẳng định ngang bằng.** Repo không có ảnh tham chiếu CarView. B/C hơn A ở dải tuyến, xe và traffic trên tuyến. Kém A vì nhà không che được lớp Filament (không có depth HERE). Thiếu làn/bề rộng thật.

## Kiểm thử VF7

| Hạng mục | Kết quả |
|---|---|
| 10 cặp ảnh R28 → R29 (5 cảnh × B/C, cùng tuyến, cùng vị trí) | Đã chụp. Hai cảnh đêm 70 m phải chụp lại vì app kẹt màn hình khởi động ở chế độ `sync` |
| Replay 16× toàn tuyến (HERE trả tuyến 15 chỉ dẫn lúc chạy) | PASS 15/15 đúng thứ tự, trễ tối đa 11 m, dừng tại đích |
| Kéo bản đồ trong B: bỏ bám, sai lệch 0 px, tự về xe | PASS |
| Jam span HERE trên tuyến | Có (ví dụ 1.514–1.821 m mức 6,1–7,2 lúc 07:44) |
| Bóng SUV | Đã bật trong Filament, chưa thấy rõ trên ảnh VF7. Không tính là đạt |
| Ghi chú VF7 | Chế độ `sync` (chờ GPU mỗi khung) có thể làm kẹt luồng chính khi GPU giả lập bị nghẽn. Chỉ dùng để chụp ảnh, không dùng đo hiệu năng |
| Điện thoại, FPS OPPO, nhiệt | NOT TESTED |

## Tiếp theo

R30: đưa `ReplayClock` (1/2/4/8/16×, sự kiện theo thứ tự, giới hạn bước) vào mô phỏng của app lái xe. Chạy 8×/16× tuyến dài tới đích, lệch tuyến, mất mạng. Đo FPS/P5/P95/CPU/RAM. Runner phụ trách push/phát hành.
