# EVCarHUD R16.0 · Advanced Reality Engine

14/12/2026 · Nhánh `chatgpt/v92r14-7-premium-reality-2` · Nền R15.0 `70a0763` · Claude Code

[APK debug 4.14.0 (487)](artifacts/HERE-R16.0-487-test.apk) · [So sánh 11 cặp R15.0/R16.0](artifacts/R160/Compare.html) · [A/B app](artifacts/R160/ab/summary.md) · [A/B prototype](artifacts/R160/proto-ab/ab.txt) · [Ảnh bake](artifacts/R160/bake) · [Nghiên cứu](docs/R16_REALITY_ENGINE_RESEARCH.md)

SHA-256 `FD76CC1CDB2075F690B3441E8B9137ED3BA1C9ED4864FD5A9DCEF0C9D54E6EF8`, 159.127.690 byte, chữ ký v2 hợp lệ.

## Kết quả

- Prototype riêng `android/fila`: HERE + Filament 1.74.1 overlay SUV PBR. Đo trên VF7 `-gpu host`: Filament mỗi khung +67% một lõi CPU, render khi cần +64 MB RAM; HERE không cho depth nên nhà/cây/cầu bằng Filament không che khuất đúng. **Giữ HERE renderer** (chi tiết trong tài liệu nghiên cứu).
- Giải pháp đưa vào app: Filament **bake** SUV PBR (sơn, kính, cao su, kim loại, đèn phát sáng, IBL studio, bóng mặt trời, SSAO, MSAA 4× + siêu mẫu) đúng phép chiếu của `SuvProjection` → `assets/suv_pbr_{day,night}.png`. App nạp ảnh, giữ bóng tiếp đất và quầng đèn đêm, fallback rasterizer cũ. Không thêm thư viện, chi phí runtime 0.
- Nhà, mặt đường, cầu: giữ style HERE R14.8 (Explore không có cây, landmark, địa hình).

## Kiểm thử (Emulator VF7, `-gpu host`, KHÔNG phải điện thoại)

| Bài | Kết quả |
| --- | --- |
| Bake ngày/đêm, căn khớp tuyến và bóng tiếp đất trong app | PASS (ảnh `artifacts/R160/r16`) |
| Log `suv baked=true` | PASS |
| A/B R15.0 → R16.0, 3 vòng: FPS 39,96 → 39,97 (trần 40), P95 34,9 → 34,7 ms, CPU +2% (trong nhiễu), PSS +0,6% | PASS, không suy giảm |
| So sánh 11 cặp cùng góc máy | PASS |
| Filament trên SwiftShader | FAIL (sập emulator) → chỉ dùng bake |
| Điện thoại OPPO Find X8 Ultra | NOT TESTED |

Lưu ý: từ R16 emulator chạy `-gpu host`; số FPS không so được với các mốc SwiftShader R14.7–R15.0.
