# HERE DATA AUDIT · Việt Nam · chỉ đọc (Issue #9)

16/12/2026 · Auto Runner V1.1 (Claude) · nhánh `chatgpt/v92r14-7-premium-reality-2` · nền R34.0 `2a90604` · không đổi app, không build APK

## 0. Kết luận

**NO-GO cho bước gọi API ở phiên này: BLOCKER xác minh tiền đề.** Số request tới API dữ liệu HERE: **0/100**. Chi phí phát sinh: **0**.

Issue yêu cầu xác minh 4 điều kiện **trước khi gọi**:

1. quyền;
2. điều khoản cache/hiển thị;
3. hạn mức miễn phí còn lại;
4. đơn vị tính phí.

Nếu không xác minh được thì không gọi.

Đã đọc tài liệu chính thức. Điều kiện 2 xác minh được phần lớn. Điều kiện 3 và 4 **không xác minh được** từ nguồn công khai, điều kiện 1 chỉ xác minh được một phần. Vì thế không gọi Vector Tile, Map Attributes hay Routing.

Đã chuẩn bị sẵn `tools/here_data_audit.py`:

- 47 request theo kế hoạch, giới hạn cứng 100;
- không tự thử lại, che key;
- mặc định chạy thử (không có kết nối mạng).

Chủ dự án hoàn tất §7 thì chu kỳ sau chạy được ngay.

Đề xuất theo tài liệu (chưa có dữ liệu thật):

| Hướng | Đề xuất | Lý do |
|---|---|---|
| Polygonal Roads (Vector Tile v2 `core`, lớp `landuse` `kind=major_road`) cho mặt đường theo mét ở VN | **NO-GO dự kiến** | Tài liệu chỉ nêu "some regions", ví dụ duy nhất là Nhật từ zoom 14. Cờ `is_present_in_landuse` ghi là "Japan core only" |
| `content=advanced_roads` làm nguồn làn/bề rộng | **NO-GO** | Theo tài liệu, chỉ thêm thuộc tính hạn chế xe tải (hgv). Không có làn, không có bề rộng mặt đường |
| Map Attributes API (`LANE_FC*`, `LANE_CONN_FC*`, `LINK_ATTRIBUTE_FC*`) cho số làn và kết nối làn | **Có điều kiện**: chỉ sau §7 | Tài liệu có số làn, loại làn, kết nối làn theo link. **Không** thấy tọa độ từng làn. Phạm vi VN và giá chưa xác minh |
| Mesh làn theo mét từ tọa độ từng làn | **NO-GO** | Không nguồn nào đã đọc cung cấp hình học từng làn. Không suy diễn vạch sơn từ tim tuyến |
| Dùng dữ liệu HERE trong HUD trên xe | **Cần chủ dự án đọc điều khoản** | HERE Platform Terms §3.c(i)/(ii) hạn chế tích hợp vào hệ thống xe và ADAS, trừ khi gói đăng ký cho phép (§5) |

## 1. Phạm vi và số request

| Loại | Số lượng | Ghi chú |
|---|---|---|
| HTTP tới API HERE dùng credential (Vector Tile, Map Attributes, Routing, OAuth, Usage) | **0** | Bị chặn bởi điều kiện trước khi gọi |
| Đọc trang tài liệu/điều khoản công khai (không mang key) | ~25 trang | docs.here.com, here.com/en-gb/terms. Không tính vào hạn mức API |
| Chi phí | 0 | Không mua credits, không nâng cấp, không đăng nhập dịch vụ mới |

Credential trên máy:

- `www/here.local.js` có `HERE_API_KEY` (REST);
- `android/local.properties` có `HERE_ACCESS_KEY_ID`/`SECRET` (SDK).

Không commit hai file này.

**Sự cố ghi nhận trung thực:** lệnh che giá trị ở đầu phiên có lỗi regex. Giá trị `HERE_ACCESS_KEY_SECRET` và `HERE_API_KEY` bị in vào nhật ký phiên cục bộ (`.autorunner/logs/…-claude.log`, thư mục không commit). Chưa có gì bị đẩy lên. Đề nghị chủ dự án:

- xem có cần xoay vòng (rotate) hai khóa trong HERE Access Manager không;
- kiểm tra bộ quét bí mật của Runner có chặn log này không trước khi đính kèm vào báo cáo.

## 2. Nguồn chính thức đã đọc

- Map Attributes:
  - [intro](https://docs.here.com/map-attributes/docs/intro-map-attributes)
  - get-started
  - maps-and-layers
  - here-map-content-for-map-display
- Vector Tile v2:
  - [polygonal-roads](https://docs.here.com/map-rendering/docs/polygonal-roads)
  - map-parameter
  - quickstart
  - layers
  - roads
  - buildings
  - coverage-info-vector-tile-api
  - cache-maps-vector-tile-api
- Chính sách:
  - policies/limits-and-quotas
  - usage/get-started (Cost Management)
- Điều khoản:
  - [HERE Platform Terms](https://www.here.com/en-gb/terms/here-platform-terms) (hiệu lực 14/11/2026)
  - HERE End User Terms
  - Documentation License
  - Service Terms 2015 (cũ)
- Giá: here.com/get-started/pricing ("HERE Base Plan Pricing").

## 3. Xác minh điều kiện trước khi gọi

| Điều kiện | Kết quả | Bằng chứng |
|---|---|---|
| Quyền Vector Tile v2 | **Một phần** | Auth bằng `apikey` query. Không có trang nói Base plan có hay không có Vector Tile. Key hiện tại chưa từng dùng cho `vector.hereapi.com` trong repo |
| Quyền Map Attributes | **Một phần** | Auth `apiKey` hoặc Bearer. "Evaluation and limited volumes are free of charge… Contact us for your use case and volumes". Không rõ key Base plan có được cấp lớp `LANE_*` hay không |
| Điều khoản cache | **Có** | Platform Terms §2.a: cache theo header HTTP, không có header thì tối đa **30 ngày**. Vector Tile docs: khuyến nghị 24 h, cấm "building a repository of location assets or scaling one request to serve multiple end users". Map Attributes: "Caching… up to one month" |
| Điều khoản hiển thị | **Có** | §2.a(iii)/(iv): được lớp/ghép nội dung không phải HERE với HERE Content để hiển thị, kèm ghi nguồn đúng. Ngoại lệ Nhật Bản |
| Điều khoản hạn chế liên quan | **Có, quan trọng** | §3.c:<br>(i) tích hợp vào hệ thống xe;<br>(ii) ADAS/HAD;<br>(vi) tác phẩm phái sinh;<br>(vii) học máy/AI;<br>(viii) benchmark tập dữ liệu bên thứ ba;<br>(xi) một request phục vụ nhiều người dùng.<br>Ngoại lệ chỉ theo gói đăng ký |
| Hạn mức miễn phí còn lại | **KHÔNG** | Trang giá chỉ có "Contact Us" / "Get started for free", không có con số. Usage API (`usage.bam.api.here.com/v2/usage/realms/{realm}`) cần OAuth token, mã realm và quyền chưa xác minh. Tài liệu chỉ có ví dụ geocoding, trả `usageValue`/`billableValue`, không trả "còn lại" |
| Đơn vị tính phí | **KHÔNG** | Không trang nào nêu một transaction của Vector Tile/Map Attributes là gì (mỗi tile? mỗi lớp? mỗi request nhiều tile?). Terms §5.a có "overage fees", không nêu mức |
| Hành vi khi vượt | Một phần | limits-and-quotas: "the API returns a HTTP 429/503". Không nói tài khoản miễn phí bị chặn hay bị tính phí vượt |

→ Theo Issue: **không gọi, báo BLOCKER**.

## 4. Schema theo tài liệu (chưa đối chiếu dữ liệu thật)

### 4.1 Vector Tile API v2

URL: `https://vector.hereapi.com/v2/vectortiles/{map}/mc/{z}/{x}/{y}/omv?apikey=…`, định dạng OMV (protobuf).

- `{map}` ∈ {`base`, `core`}.
- Tham số `content` ∈ {`default`, `advanced_roads`}.
- Độ phủ VN: "HERE Map" (mức đầy đủ).

| Lớp | Zoom | Thuộc tính liên quan |
|---|---|---|
| `roads` | 3–17 | `kind`, `kind_detail`, `fclass`, `is_bridge`, `is_tunnel` (chỉ có khi true, bị gộp mất ở zoom thấp/trung), `is_link`, `has_polygonal_geometry`, `z_level` (−4…5), `sort_rank`, `oneway`, `toll`, `surface`, `name`, `ref`, `service`. Chỉ Nhật `core`: `is_present_in_landuse`, `is_present_in_city`. **Không có** `lanes`, `width` |
| `roads` + `advanced_roads` | — | Thêm `hgv`, `hgv_restriction` (kể cả hạn chế "width" là giới hạn xe, không phải bề rộng đường), `all_tpr`… |
| `landuse` (polygonal roads) | ≥ 14 (ví dụ Nhật) | `kind: major_road` = polygon mặt đường. Tài liệu: "for some regions of the world" |
| `buildings` | 14–17 | `kind`, `kind_detail`, `height` (m, mái so với mặt đất), `min_height`, `has_landmark`, `has_3d_model`, `layer`, `name` |

Ghi chú: HERE SDK Explore trong app dùng cùng họ dữ liệu này. Audit R19 đã thấy `roads` là `line`, không có polygon ở VN (`docs/R19_ROAD_REALITY_AUDIT.md`).

### 4.2 Map Attributes API v8

- URL: `GET/POST https://smap.hereapi.com/v8/maps/attributes?layers=<A,B>&in=tile:<id>`.
- Phản hồi: `{"Tiles":[{"Meta":{layerName,tileId,level,mapRegion,mapRelease},"Rows":[{…}]}]}`.
- Tile: `tileId = tileY·2·2^level + tileX`, ô `180/2^level` độ. Lớp link theo FC dùng level = FC + 8. `BUILDING`/mặc định level 12. Công thức đã tự kiểm với ví dụ 72503709 của tài liệu.
- Vùng: ANTARC, APAC, AUSL, CHN, EEU, HKG, IND, JPN, MEA, NA, SAM, TWN, WEU. **VN không được nêu tên.** APAC là khả năng duy nhất nhưng chưa xác minh.

| Lớp | Mô tả chính thức | Cột đã thấy trong tài liệu |
|---|---|---|
| `LINK_ATTRIBUTE_FC1…5` | "Basic link info for routing and map display" | `LINK_ID`, `FUNCTIONAL_CLASS`, `TO_REF_NUM_LANES`, `FROM_REF_NUM_LANES`, `PHYSICAL_NUM_LANES`, `LANE_CATEGORY`, `OVERPASS_UNDERPASS`, `SPEED_CATEGORY` |
| `LINK_ATTRIBUTE2_FC1…5` | "Advanced link info…" | chưa thấy |
| `LANE_FC1…5` | "Link lane attributes" | chưa thấy (danh sách cột chỉ có qua `layers/doc.html` cần key) |
| `LANE_CONN_FC1…5` | "Lane-level guidance link connectivity info" | chưa thấy |
| `ROAD_GEOM_FC1…5` | "Road link info and geometry for map display" | hình học theo link, mỗi tọa độ một cột |
| `ADAS_ATTRIB_FC1…5`, `BASIC_HEIGHT_FC1…5` | độ cong, cao độ, độ dốc | `HPX/HPY/HPZ`, `SLOPES`, `CURVATURES`, `DTM_*_HEIGHT` |
| `BUILDING` | "Building type, height, and footprint geometry" | chưa thấy |
| `VIRT_CONN`, `SIGNPOST`, `TRAFFIC_SIGN_FC*` | — | — |

**Không có tài liệu nào nói Map Attributes có tọa độ từng làn.** Dữ liệu làn là thuộc tính theo link: số làn, loại, kết nối.

## 5. Ma trận câu hỏi của Issue

| Câu hỏi | Trả lời theo tài liệu | Dữ liệu thật VN |
|---|---|---|
| Tim tuyến vs polygon mặt đường thật | Polygon chỉ ở vùng có polygonal roads (ví dụ Nhật). VN không được nêu | NOT TESTED (chặn) |
| Số làn / bề rộng / kết nối vs tọa độ từng làn | Số làn, loại làn, kết nối làn: có (Map Attributes). Bề rộng làn: không thấy cột. Tọa độ từng làn: **không có** | NOT TESTED |
| Cầu/hầm, `sort_rank`, `z_level` | Vector Tile có `is_bridge`/`is_tunnel`/`z_level`/`sort_rank`. Map Attributes có `OVERPASS_UNDERPASS`. Tuyến app dùng `StreetAttributes` (R20) | NOT TESTED qua REST. R20 đã có trên SDK |
| Chiều cao nhà | Vector Tile `height`/`min_height` (m). Map Attributes `BUILDING` | NOT TESTED |
| Khớp tuyến | Routing v8 `segmentRef` ↔ `LINK_ID` (kế hoạch có 1 request) | NOT TESTED. R23 đã đối chiếu đỉnh tuyến với SDK |
| Độ phủ và null | Vector Tile: VN "HERE Map". Map Attributes: vùng VN chưa rõ | NOT TESTED |
| So sánh 9 tile z17 | Endpoint hỗ trợ z17 (roads 3–17, buildings 14–17). Kế hoạch: 9 tile quanh Landmark 81 + 9 quanh Vũ Tông Phan | NOT TESTED |
| Ảnh minh họa dữ liệu thật | Không có dữ liệu thì không có ảnh. Không vẽ ảnh suy diễn thay thế | — |
| Vạch sơn | Không suy diễn từ tim tuyến (theo Issue và AGENTS.md) | — |

## 6. AMAP, VML/GoFA và offline

Issue không định nghĩa "AMAP", "VML" và "GoFA", các trang tài liệu đã đọc cũng không. Dưới đây là cách hiểu đang dùng, **chủ dự án cần xác nhận**:

- **AMAP** = hướng dùng Map Attributes API cho app.
  - Kỹ thuật: khả thi một phần. Chỉ có thuộc tính làn theo link (đủ cho gợi ý làn kiểu biểu đồ, không đủ cho mesh làn theo mét).
  - Thương mại: chưa xác minh được ("Contact us").
  - Pháp lý: §3.c(i)/(ii) (xe/ADAS), §3.c(vi) (phái sinh: dựng mesh làn riêng từ dữ liệu HERE có thể rơi vào đây).
  - Cache tối đa 1 tháng (Map Attributes) / 30 ngày (Terms), **không có quyền lưu offline lâu dài**.
- **VML / GoFA** (hiểu là các lớp/catalog bản đồ dạng dữ liệu của HERE platform, ví dụ HD Live Map / lớp bản đồ vector, cấp qua hợp đồng):
  - Không có trong Base plan theo những gì đã đọc.
  - Cần liên hệ HERE, ngoài phạm vi "không mua credits".
  - Không đánh giá được khi chưa có quyền truy cập.
- **Offline**:
  - Chỉ cache theo điều khoản (theo header, mặc định ≤ 30 ngày; Vector Tile khuyến nghị 24 h).
  - Không xây kho dữ liệu, không phục vụ nhiều người dùng từ một request.
  - Tải vùng offline thật là chức năng HERE SDK Navigate (audit R31). R32 đã làm phần hợp lệ: cache của SDK.

## 7. Điều kiện mở khóa (việc của chủ dự án)

Đăng nhập HERE platform bằng tài khoản hiện có (Runner không được đăng nhập dịch vụ). Ghi vào một file riêng tư ngoài repo, ví dụ `%USERPROFILE%\here_audit_ok.txt`:

1. Gói hiện tại (Base/Freemium?) và các dịch vụ được bật cho app chứa `HERE_API_KEY`: Vector Tile, Map Attributes, Routing.
2. Hạn mức miễn phí tháng này cho từng dịch vụ và lượng đã dùng (Usage / Cost Management).
3. Đơn vị tính phí: 1 transaction = ? (tile, request, lớp).
4. Vượt mức thì bị chặn (429) hay bị tính phí.
5. Chủ dự án chấp nhận điều khoản §3.c cho mục đích audit nội bộ (không phát hành dữ liệu, xóa trong 30 ngày).

Rồi chạy (hoặc để Runner chạy):

```
set EVCARHUD_HERE_AUDIT_OK=1
python tools/here_data_audit.py plan                                   # xem 47 request
python tools/here_data_audit.py run --live --billing-ok %USERPROFILE%\here_audit_ok.txt
```

Công cụ:

- lưu raw riêng tư ở `artifacts/HERE_AUDIT/raw/` (không commit, xóa sau 30 ngày);
- đếm request trong `budget.json` (tối đa 100 kể cả lỗi);
- dừng ngay khi gặp 401/403/429/503, không tự thử lại;
- log chỉ chứa URL đã che `apiKey`.

Lượt sau còn thiếu bộ giải mã OMV (protobuf) và bước vẽ ảnh minh họa, chỉ làm khi có dữ liệu.

## 8. Không đổi

APK ổn định, `Drive`, `Lab3D`, thuật toán GPS, nhánh main: không đổi. Không build APK (theo Issue). R31–R34 không bị gián đoạn.
