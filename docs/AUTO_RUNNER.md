# EVCarHUD Auto Runner V1

Bộ điều phối phát triển tự động trên Windows. Codex và Claude Code làm việc tuần tự, có quản lý hạn mức, checkpoint và phát hành APK lên Google Drive. Nhiệm vụ có thể nhận từ xa qua GitHub Issues.

## Thành phần

| File | Vai trò |
| --- | --- |
| `AUTO_RUNNER.ps1` | Bộ điều phối PowerShell: `-Action Install/Start/Stop/Status/Tick/Publish/Probe/Accept/Hold/Uninstall` |
| `START_AUTO.cmd`, `STOP_AUTO.cmd`, `STATUS_AUTO.cmd` | Nút bấm nhanh |
| `tools/autorunner/runner.py` | Lõi: khóa, chọn AI, gọi thử hạn mức, chạy chu kỳ, snapshot, kiểm tra quy tắc, phát hành |
| `tools/autorunner/bridge.py` | Remote Task Bridge (GitHub Issues) |
| `tools/autorunner/config.json` | Cấu hình: nhánh, thứ tự AI, giới hạn, lệnh CLI, Drive, Bridge |
| `tools/autorunner/prompt.md` | Lời nhắc mỗi chu kỳ (quy tắc, mốc 15 phút cuối, dấu `TASK-*`) |
| `tests/autorunner/` | Test lõi và Bridge (AI giả, GitHub giả), chạy `python -m unittest tests/autorunner/test_bridge.py` |
| `.autorunner/` (git bỏ qua) | `state.json`, `bridge.json`, `runner.log`, `errors.log`, `logs/`, `STATUS.md`, `handoff_note.md`, `releases/` |
| `LATEST_RELEASE.md` (git bỏ qua) | Phiên bản mới nhất + link tải APK, đồng thời upload lên Drive |

## Một vòng (tick)

Task Scheduler `EVCarHUD Auto Runner` gọi một vòng khi đăng nhập (trễ 2 phút) và sau đó mỗi 10 phút. `MultipleInstances=Parallel` cho phép nhiều vòng chạy cùng lúc. Riêng khóa `.autorunner/lock` bảo đảm chỉ có một chu kỳ AI tại một thời điểm.

1. **Không giữ được khóa:** chạy watchdog để ghi nhịp tim. Chu kỳ vượt 4h45 + 15 phút thì bị dừng cưỡng bức. Sau đó kiểm tra GitHub (chỉ xếp hàng, không ngắt build/kiểm thử) rồi thoát.
2. **Phục hồi:** chu kỳ nào còn trạng thái `running` mà tiến trình đã chết (mất điện, STOP) thì đánh dấu `interrupted`, snapshot WIP vào `refs/autorunner/wip-recovered-*` và ghi chú bàn giao.
3. **Phát hành APK mới** (`artifacts/HERE-R*-test.apk`, từ R18.0). Xem mục Google Drive.
4. **Đọc GitHub Issues** (Bridge), mỗi 10 phút.
5. **Kiểm tra trước khi chạy**, theo thứ tự:
   - có STOP_AUTO
   - tạm dừng (`pause` cục bộ hoặc `/pause` từ GitHub)
   - phiên tương tác đang `claim` working tree
   - cổng nghiệm thu
   - có file vừa sửa trong 20 phút (có người hoặc AI tương tác đang làm)
   - sai nhánh
   - file cấm đang được git theo dõi
6. **Chọn AI.** Mặc định ưu tiên Codex. Giữ nguyên AI đang làm cho tới khi nó hết hạn mức hoặc lỗi 2 lần liên tiếp, rồi chuyển sang AI còn lại. Có thể đặt `policy: alternate` để luân phiên mỗi chu kỳ.
7. **Gọi thử** AI được chọn bằng một lời nhắc rất rẻ ("PONG"). Không bao giờ giả định hạn mức đã reset: hết thời gian chờ vẫn phải gọi thử thành công mới giao chu kỳ.
8. **Chạy chu kỳ** tối đa 285 phút (4h45). Lời nhắc yêu cầu ngừng viết code ở phút 270 và dành 15 phút cuối để build, kiểm thử, lưu APK và checkpoint. Hết 285 phút, Runner dừng cứng cả cây tiến trình.
9. **Sau chu kỳ:**
   - phân loại kết quả `ok/limit/timeout/error/stopped`
   - đặt thời gian chờ theo giờ reset đọc được từ thông báo của CLI; không đọc được thì chờ 60 phút rồi gọi thử lại
   - snapshot WIP, kiểm tra quy tắc (nhánh, `main` không đổi, file cấm)
   - ghi `handoff_note.md` cho AI kế tiếp
   - phát hành APK, cập nhật Issue

Khi cả hai AI đều hết hạn mức, vòng 10 phút chỉ đọc `state.json` và không gọi CLI nào cho tới khi hết thời gian chờ.

## Hạn mức, chi phí và Approval

- **Hạn mức:** chỉ dùng gói thuê bao đã đăng nhập (Codex: ChatGPT, Claude Code: claude.ai). Runner xóa `ANTHROPIC_API_KEY`, `OPENAI_API_KEY`, `CODEX_API_KEY`… khỏi môi trường để CLI không chuyển sang tính tiền theo API.
- **Không mua credits:** Runner không mua credits và không nâng cấp tài khoản. Nếu tài khoản claude.ai bật *Extra usage* hoặc ChatGPT bật mua credits, người dùng cần tắt trên web; CLI không kiểm soát được việc này.
- **Codex:** `codex exec --approve-for-me`, sandbox `workspace-write`. Yêu cầu vượt sandbox được bộ duyệt tự động của Codex xét từng lệnh, không chấp thuận hàng loạt. Gọi thử dùng `--sandbox read-only --ephemeral`.
- **Claude:** `claude -p --permission-mode auto`. Bộ phân loại xét từng lệnh. Ngoài ra có `--disallowedTools` chặn `git push --force`, `merge`, `rebase`, `reset --hard`, `clean`, `checkout main`, `rm -rf`, `rclone`. Gọi thử dùng `--permission-mode plan --tools ""`.
- **Git hook** do `install-hooks` cài (`.git/hooks/pre-commit`, `pre-push`), áp dụng cho mọi người và mọi AI:
  - chặn commit trên `main`
  - chặn commit file cấm (khóa, APK, `.idea`, `node_modules`, `.autorunner`)
  - chặn push vào `main`, xóa nhánh từ xa và force push

## Google Drive

- **Backend `auto`** (mặc định):
  - Nếu có **Google Drive for Desktop** (`winget Google.GoogleDrive`, đã đăng nhập, ổ `X:\My Drive` hoặc `X:\Drive của tôi`): chép vào thư mục đồng bộ, kiểm tra SHA-256, rồi để Google Drive tự đồng bộ lên mạng.
  - Nếu không: dùng rclone (`winget Rclone.Rclone`), remote `evcarhud`, phạm vi `drive.file`.
  - Lưu ý: ngày 15/12/2026 ứng dụng OAuth dùng chung của rclone bị Google trả `403 rate_limit_exceeded`. Muốn dùng rclone thì tạo client ID riêng (https://rclone.org/drive/#making-your-own-client-id).
- **Thư mục:** `EVCarHUD 3D MAP/AUTO RELEASES/R<x.y> (<build>)/`
  - `HERE-R<x.y>-<build>-test.apk`
  - `SHA256.txt` (kèm kết quả `apksigner`)
  - `CHANGELOG.md` (commit `R<x.y>` và các commit tài liệu đi theo)
  - `HANDOFF_R<x.y>.md`
  - `TEST_REPORT.md` (mục Kết quả của HANDOFF, danh sách nhật ký)
  - `tests/`: nhật ký và kết quả kiểm thử từ `artifacts/R<xy>/`
  - `evidence/`: ảnh/video ở cấp 1 của `artifacts/R<xy>/`, tối đa 60 MB
- **Điều kiện upload:**
  - APK phải qua `apksigner verify` với v2 = true
  - bản sao và bản trên Drive phải khớp SHA-256 / MD5 / kích thước
  - quét bí mật trên mọi file văn bản: chặn mẫu khóa và giá trị thật đọc từ `android/local.properties`, `www/here.local.js`; chặn tên file `local.properties`, `*.local.js`, `rclone.conf`, keystore
- **Sau upload:** với rclone, chạy `rclone check` và lấy ID file làm link thật `https://drive.google.com/file/d/<ID>/view`. Với Drive for Desktop, link là đường dẫn trong My Drive; file đồng bộ ở chế độ riêng tư. File để riêng tư, không tạo link công khai. Sau đó ghi `LATEST_RELEASE.md` (repo và Drive).
- **Lưu ý:** APK debug có khóa HERE cục bộ (do cách build), không chia sẻ công khai.

## Remote Task Bridge (GitHub Issues)

- **Repo:** `chutich3344/evcarhud-3d-map`. Cần `gh` 2.106+ đã xác thực (`gh auth login --web`). Runner không đọc và không in token.
- **Chọn nhiệm vụ:** Issue mở có label `auto-dev`, do chủ repo tạo, hoặc có bình luận `/approve` của chủ repo hay người có quyền admin/maintain. Các Issue khác bị bỏ qua.
- **Trạng thái:** cập nhật bằng label `status:queued|running|testing|done|blocked`, kèm bình luận có dấu `<!-- evcarhud-autorunner -->`.
  - QUEUED: khi nhận
  - RUNNING: mỗi chu kỳ
  - TESTING: kiểm tra quy tắc, chữ ký, upload
  - DONE: kèm commit, link APK và tóm tắt đã che bí mật, rồi đóng Issue
  - BLOCKED: kèm lý do
- **Hàng đợi:** FIFO. Nhiệm vụ đang `running` luôn được ưu tiên tiếp tục. Mỗi Issue chỉ có một bản ghi (chống chạy trùng), và bình luận đã xử lý được ghi nhớ.
- **Khi cổng nghiệm thu đóng:** chỉ Issue có label `no-code` được chạy. Runner tự kiểm tra HEAD và `git diff` không đổi, nếu đổi thì BLOCKED. Issue sửa code giữ ở QUEUED và được thông báo một lần.
- **AI báo kết thúc:** dòng cuối của AI là `TASK-DONE`, `TASK-BLOCKED: lý do` hoặc `TASK-CONTINUE`.
  - Hết hạn mức hoặc timeout: nhiệm vụ vẫn RUNNING và AI kế tiếp tiếp quản.
  - Tối đa 6 chu kỳ, quá thì BLOCKED.
- **Lệnh (bình luận của chủ repo):**
  - `/pause`: chu kỳ đang chạy hoàn tất rồi mới dừng
  - `/resume`
  - `/stop`: gỡ khỏi hàng đợi; nếu đang chạy thì chờ chu kỳ hiện tại xong, không ngắt build, rồi BLOCKED
  - `/approve`

## Vận hành

```
START_AUTO.cmd                       bật lịch + chạy một vòng
STOP_AUTO.cmd                        tắt lịch, dừng chu kỳ AI đang chạy (WIP được snapshot)
STATUS_AUTO.cmd                      trạng thái, hạn mức, phát hành, 15 dòng log cuối
AUTO_RUNNER.ps1 -Action Accept -Version R18.0 [-TaskFile MASTER_TASK_X.md]   mở cổng sau nghiệm thu
AUTO_RUNNER.ps1 -Action Hold -Reason "..."                                    đóng cổng
python tools/autorunner/runner.py claim "Claude tương tác" / release          phiên tương tác giữ working tree
python tools/autorunner/runner.py cycle codex --minutes 15 --task-file F      chu kỳ thử ngắn (bỏ qua cổng)
```

- **Agent tương tác (Codex hoặc Claude do người mở):** trước khi sửa working tree, chạy `claim`, xong việc thì `release`. Runner cũng tự lùi lại khi thấy file vừa sửa trong 20 phút.
- **Khởi động lại sau khi PC khởi động:** tác vụ chạy khi người dùng đăng nhập Windows. Muốn chạy ngay sau khởi động thì bật tự đăng nhập Windows, vì Runner cần phiên người dùng cho CLI, emulator GPU và rclone.
