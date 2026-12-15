"""Build a self-contained before/after slider page from tools/probe.py compare runs.

usage: python tools/compare_html.py <out.html> <title> <labelA> <dirA/prefixA> <labelB> <dirB/prefixB>
Scene metadata (camera) is read from each run's .log and must match between A and B.
"""
import base64, html, io, json, re, sys
from pathlib import Path
from PIL import Image

NAMES = {'night': 'Đô thị ban đêm', 'highway': 'Góc xa lộ ban đêm', '2d': '2D ban đêm', 'day': 'Đô thị ban ngày',
         'day-highway': 'Góc xa lộ ban ngày', 'day-2d': '2D ban ngày', 'traffic': 'Traffic + tuyến cyan',
         'idle': 'Chờ chọn tuyến', 'routes': 'Tuyến chính và tuyến phụ'}


def meta(run):
    log = Path(str(run) + '.log').read_text(encoding='utf8')
    return {m.group(1): m.group(2) for m in re.finditer(r'scene=(\S+) lat=(.+?) panel', log)}


def uri(img):
    buf = io.BytesIO(); img.save(buf, 'PNG', optimize=True)
    return 'data:image/png;base64,' + base64.b64encode(buf.getvalue()).decode()


def main(out, title, la, a, lb, b):
    a, b = Path(a), Path(b)
    ma, mb = meta(a), meta(b)
    rows = []
    for key, name in NAMES.items():
        if key not in ma or ma[key] != mb.get(key):
            print('camera mismatch', key, ma.get(key), mb.get(key)); continue
        ia = Image.open(f'{a}-{key}.png').convert('RGB'); ib = Image.open(f'{b}-{key}.png').convert('RGB')
        rows.append([name, 'lat=' + ma[key], uri(ia), uri(ib)])
    for key, label in (('day', 'SUV cận cảnh ngày'), ('night', 'SUV cận cảnh đêm')):
        if key not in ma or ma[key] != mb.get(key): continue
        box = (1080, 860, 1480, 1220)
        ia = Image.open(f'{a}-{key}.png').convert('RGB').crop(box).resize((800, 720), Image.LANCZOS)
        ib = Image.open(f'{b}-{key}.png').convert('RGB').crop(box).resize((800, 720), Image.LANCZOS)
        rows.append([label, 'Phóng to vùng xe 2× từ ảnh cùng góc máy, lat=' + ma[key], uri(ia), uri(ib)])
    page = f'''<!DOCTYPE html><html lang="vi"><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"><title>EVCarHUD · {html.escape(title)}</title><style>body{{background:#091421;color:#f2f6fa;font:16px system-ui;max-width:1280px;margin:auto;padding:16px}}b,small{{color:#51d8ff}}select{{padding:10px;background:#163450;color:white;border-radius:10px;border:0}}section{{position:relative}}img{{display:block;width:100%}}#top{{position:absolute;inset:0;clip-path:inset(0 50% 0 0)}}input{{width:100%;accent-color:#00c8ff}}div{{display:flex;justify-content:space-between}}p{{color:#b9cbdb;font-size:13px}}</style><small>EVCarHUD  /  HERE NATIVE  /  VF7</small><h2>So sánh cùng góc máy · {html.escape(title)}</h2><select id="sel"></select><p id="meta"></p><div><b>{html.escape(la)}</b><b>{html.escape(lb)}</b></div><section><img id="after"><img id="top"></section><input aria-label="Kéo để so sánh" id="split" type="range" value="50"><p>Bên trái là {html.escape(la)}, bên phải là {html.escape(lb)}. Cảnh mô phỏng tạm dừng để khớp vị trí. Góc xa lộ thử trên tuyến nội đô. Traffic là dữ liệu HERE tại thời điểm chụp. Máy ảo VF7. Điện thoại thật chưa được kiểm thử.</p><script>const rows={json.dumps(rows)};const sel=document.getElementById("sel");rows.forEach((r,i)=>sel.add(new Option(r[0],i)));function show(){{const r=rows[sel.value];document.getElementById("meta").textContent=r[1];document.getElementById("top").src=r[2];document.getElementById("after").src=r[3]}}sel.onchange=show;document.getElementById("split").oninput=e=>document.getElementById("top").style.clipPath="inset(0 "+(100-e.target.value)+"% 0 0)";show()</script></html>'''
    Path(out).write_text(page, encoding='utf8')
    print(out, len(rows), 'pairs', len(page) // 1024, 'KiB')


if __name__ == '__main__':
    main(*sys.argv[1:7])
