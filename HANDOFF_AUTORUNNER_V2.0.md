# Bàn giao · Auto Runner V2.0 (Issue #6) · checkpoint 1

Phiên: Claude (Auto Runner V1.1), 15/12/2026 22:53 →. Không phải phiên bản app: không đổi versionCode, không APK mới (R26.0 497 vẫn là bản mới nhất).

## Trạng thái

- Mã V2 nằm trên **nhánh riêng** `chatgpt/autorunner-v2-issue6`, worktree `.autorunner/stage-v2` (git bỏ qua `.autorunner/`). Commit: `adacdd6` (WIP của Codex chu kỳ 22:33, chưa commit vì Codex hết hạn mức, Claude đã checkpoint nguyên vẹn), `7004bf1`, `1d331bd`.
- V1.1 đang chạy **không bị sửa** (cổng an toàn Issue #6). V2 **chưa kích hoạt**.
- Nhánh V2 **chưa có trên GitHub**: AI không được push, Runner V1 chỉ push nhánh làm việc. Chủ dự án chạy `git push origin chatgpt/autorunner-v2-issue6` nếu muốn xem trên GitHub (không merge `main`).
- Tài liệu đầy đủ: `docs/AUTO_RUNNER_V2.md` trên nhánh V2 (audit V1, kết quả kiểm thử, kích hoạt, rollback, lệnh điện thoại, ChatGPT, remote desktop).

## Kết quả kiểm thử (máy Windows thật, không phải điện thoại)

| Hạng mục | Kết quả |
|---|---|
| 20 unit test V2 (quota, tuần, timeout, shell treo, emulator tiền cảnh, mồ côi, crash, restart, pause/switch, Issue trùng, cả hai hết hạn mức, che bí mật, khóa) | PASS |
| 44 unit test V1 trên nhánh V2 | PASS (6 skip) |
| Smoke thật Claude Code 2.1.347: PONG + lệnh chạy đầy đủ cờ | PASS |
| Smoke thật Codex 0.177.4 | phân loại `quota` PASS, reset 02:13 16/12 đọc đúng; PONG NOT TESTED (hết hạn mức) |
| GitHub thật chỉ đọc, xác thực chủ repo | PASS |
| Đăng trạng thái lên Issue, `serve` thật, emulator do V2 sở hữu, Drive qua V2, 24 giờ | NOT TESTED |
| App EVCarHUD (Emulator/điện thoại) | Không đổi; điện thoại thật NOT TESTED như trước |

Lỗi V1 phát hiện bằng dữ liệu thật: Codex báo "try again at Dec 16th, 2026 2:13 AM" nhưng V1 ghi 23:53 (ước lượng). V2 sửa. V1 không sửa vì đang chạy (sẽ tự gọi thử rồi chờ tiếp, không hại).

## Việc tiếp theo

1. Sau 02:13 16/12: `python -B .autorunner/stage-v2/tools/autorunner/v2/main.py smoke` để có PONG Codex thật.
2. Chủ dự án quyết định: push nhánh V2, rồi kích hoạt theo mục 4 của `docs/AUTO_RUNNER_V2.md` khi V1 rảnh (tắt lịch V1 trước). Cách đưa V2 vào repo chính (checkout nhánh hoặc chép file) cần chủ dự án chọn.
3. Sau kích hoạt: thử `/status`, `/live`, `/switch` thật trên Issue, một chu kỳ `no-code`, rồi một chu kỳ có build.
