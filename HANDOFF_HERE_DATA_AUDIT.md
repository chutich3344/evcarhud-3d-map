# Bàn giao · HERE DATA AUDIT Việt Nam (Issue #9) · không đổi app

16/12/2026 · Auto Runner V1.1 (Claude) · `chatgpt/v92r14-7-premium-reality-2` · nền R34.0 `2a90604`

[Báo cáo đầy đủ](docs/HERE_DATA_AUDIT_ISSUE9.md) · [Công cụ có cổng chặn](tools/here_data_audit.py) · kế hoạch chạy thử cục bộ: `artifacts/HERE_AUDIT/plan-dryrun.txt` (không commit)

## Kết quả

- **BLOCKER trước khi gọi API**. Đã đọc tài liệu và điều khoản chính thức nhưng không xác minh được hạn mức miễn phí còn lại và đơn vị tính phí. Trang giá chỉ có "Contact Us"; Usage API cần OAuth, realm và quyền chưa rõ. Theo Issue: không gọi.
- **HTTP tới API HERE: 0/100. Chi phí: 0.** Không build APK (theo Issue). App, APK ổn định, main: không đổi.
- Theo tài liệu:
  - Polygonal Roads: dự kiến NO-GO cho VN (ví dụ chỉ có Nhật).
  - `advanced_roads`: chỉ có thuộc tính xe tải (NO-GO cho làn).
  - Map Attributes: có số làn và kết nối làn theo link, không có tọa độ từng làn.
  - Mesh làn theo mét: NO-GO.
- Điều khoản HERE Platform Terms §3.c(i)/(ii) hạn chế tích hợp vào xe/ADAS. Chủ dự án cần đọc trước khi tính dùng dữ liệu HERE ngoài SDK trong HUD.
- **Sự cố:** đầu phiên, regex che bị lỗi nên giá trị `HERE_ACCESS_KEY_SECRET` và `HERE_API_KEY` bị in vào nhật ký phiên cục bộ `.autorunner/logs/20261216-205333-claude.log` (không commit). Cân nhắc xoay vòng khóa, và kiểm tra log này không bị đính kèm ra ngoài.

## Kiểm thử

| Hạng mục | Kết quả |
|---|---|
| `python tools/here_data_audit.py selftest` (công thức tile HERE so với ví dụ tài liệu, 9 tile z17, che key, ngân sách ≤ 60/100) | PASS |
| `plan` chạy thử: 47 request, không có mạng | PASS |
| `run --live` khi thiếu xác nhận: chặn, không tạo thư mục, không gọi mạng | PASS |
| Gọi thật Vector Tile / Map Attributes / Routing | NOT TESTED (BLOCKER) |
| Emulator / điện thoại | Không áp dụng (không đổi app) |

## Việc tiếp theo

1. Chủ dự án làm §7 của báo cáo: xác nhận gói, hạn mức, đơn vị phí, hành vi vượt mức và chấp nhận điều khoản; ghi file xác nhận ngoài repo. Sau đó chạy `run --live`.
2. Khi có dữ liệu: viết bộ giải mã OMV, so sánh 9 tile z17, đối chiếu `segmentRef` ↔ `LINK_ID`, vẽ ảnh minh họa riêng tư (ghi rõ phần suy diễn), cập nhật go/no-go.
3. Chủ dự án xác nhận nghĩa của "AMAP", "VML", "GoFA" trong Issue (báo cáo đang dùng cách hiểu tạm).
