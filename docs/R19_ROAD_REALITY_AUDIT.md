# R19 · Audit mặt đường HERE SDK Explore 4.28.2

15/12/2026 · Claude Code (Auto Runner) · nguồn: `android/app/libs/heresdk-explore-android-4.28.2.0.362203.aar` (style JSON trong `assets/geoviz`, API trong `classes.jar`, đọc bằng `javap`).

## Kết luận

Với dữ liệu Việt Nam, HERE Explore 4.28.2 **chỉ có tim đường dạng đường (line)** cùng thuộc tính. Không có bề rộng đường thực, số làn, vạch kẻ làn, dải phân cách hay polygon mặt đường. Vì vậy R19 chỉ **đổi style native** của chính dải đường HERE đang vẽ (màu mặt đường, màu/nét viền, mũi tên một chiều). Không thêm lớp hình học riêng và không suy diễn bề rộng.

## Dữ liệu có trong tile vector (lớp `roads`, technique `line`)

| Thuộc tính | Dùng trong style HERE | Ghi chú |
| --- | --- | --- |
| `kind`, `kind_detail` → `Street.Category0..4` | màu, bề rộng **cartographic** theo zoom | Bề rộng là quy ước bản đồ (`Street.CategoryN.Width`), không phải số đo. R19 không sửa. |
| `is_link` (ramp), `is_bridge`, `is_tunnel`, `z_level` | thứ tự vẽ cầu/hầm, viền cầu | Dữ liệu thật. R14.8 đã tô màu cầu/hầm. |
| `oneway` | mũi tên một chiều (`Street.Arrow.Enabled`) | Dữ liệu thật. R19 làm mũi tên rõ hơn. |
| `surface` (unpaved), `toll` | màu đường đất, thu phí | |
| Tim đường Category0 | `center_lines` (chỉ Category0, không ramp) | Đường kẻ giữa do style HERE vẽ trên tim đường, không phải vạch sơn khảo sát. |

## Dữ liệu KHÔNG có (ngoài Nhật Bản)

- `Is.Japan.HasPolygonalRoads` = thuộc tính `is_present_in_landuse` của nguồn Nhật; `Is.HasPolygonalRoads` = `false` cố định. Toàn bộ `PolygonalRoads.*`, `PolygonalRoads.LaneMarking.*`, `roadSurfaceMarking`, `Divider` (vạch làn, dải phân cách, vùng gạch chéo) chỉ có ở `japan.*.style.json`.
- Không có API `SegmentDataLoader`, `MapMatcher`, lane assistance, `VisualNavigator` trong bản Explore (chỉ bản Navigate).
- `routing.Span` cho: hình học tuyến, `FunctionalRoadClass`, `StreetAttributes` (`DIVIDED_ROAD`, `BRIDGE`, `TUNNEL`, `RAMP`, `ROUNDABOUT`, `MOTORWAY`, …), tốc độ giới hạn. **Không** có số làn hay bề rộng.
- `MapFeatures`: EXTRUDED_BUILDINGS, BUILDING_FOOTPRINTS, TRAFFIC_FLOW, TRAFFIC_INCIDENTS, TRAFFIC_LIGHTS, HOUSE_NUMBERS, STREET_NAMES, ENVIRONMENTAL/CONGESTION/LOW_SPEED_ZONES, ROAD_EXIT_LABELS, SHADOWS, AMBIENT_OCCLUSION. Không có lớp vạch đường.
- Đường không bật lighting (`Lighting.Enabled=false`), nên hệ số ambient/diffuse của đường không có tác dụng (đã thử, bỏ).

## Quyền sử dụng

Chỉ đổi định nghĩa style qua `JsonStyleFactory`/`Style.update` (API công khai của SDK). Không tải tile, không trích xuất hay lưu dữ liệu HERE, không trộn nguồn bản đồ khác. Logo HERE giữ nguyên.

## Hệ quả cho R20 (Traffic Geometry)

Vạch biên/tim đường/đảo giao thông/vùng gạch chéo theo dữ liệu thật: **BLOCKER** với Explore 4.28.2 tại Việt Nam. Không vẽ giả. Hướng mở: (1) HERE SDK Navigate (lane assistance, cần giấy phép khác, chủ dự án quyết định); (2) nguồn làn đo được qua `Lanes.Source` (camera/CAN). Phần R20 an toàn có thể làm: tách bạch route cyan với live traffic, đánh dấu đoạn `DIVIDED_ROAD`/cầu/hầm trên tuyến từ `Span.getStreetAttributes()` (dữ liệu thật).
