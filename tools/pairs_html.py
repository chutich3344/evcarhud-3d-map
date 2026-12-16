"""Before/after slider page from arbitrary image pairs (same layout as compare_html.py).

usage: python tools/pairs_html.py <out.html> <title> <labelA> <labelB> "name|note|imgA|imgB" ...
Images are scaled to 1280 px wide and embedded. Missing files are reported and skipped.
"""
import base64, html, io, json, sys
from pathlib import Path
from PIL import Image


def uri(path):
    img = Image.open(path).convert('RGB')
    if img.width > 1280:
        img = img.resize((1280, round(img.height * 1280 / img.width)), Image.LANCZOS)
    buf = io.BytesIO(); img.save(buf, 'JPEG', quality=86)
    return 'data:image/jpeg;base64,' + base64.b64encode(buf.getvalue()).decode()


def main(out, title, la, lb, specs):
    rows = []
    for spec in specs:
        name, note, a, b = spec.split('|')
        if not Path(a).exists() or not Path(b).exists():
            print('missing', name, a if not Path(a).exists() else b)
            continue
        rows.append([name, note, uri(a), uri(b)])
    page = f'''<!DOCTYPE html><html lang="vi"><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"><title>EVCarHUD · {html.escape(title)}</title><style>body{{background:#091421;color:#f2f6fa;font:16px system-ui;max-width:1280px;margin:auto;padding:16px}}b,small{{color:#51d8ff}}select{{padding:10px;background:#163450;color:white;border-radius:10px;border:0}}section{{position:relative}}img{{display:block;width:100%}}#top{{position:absolute;inset:0;clip-path:inset(0 50% 0 0)}}input{{width:100%;accent-color:#00c8ff}}div{{display:flex;justify-content:space-between}}p{{color:#b9cbdb;font-size:13px}}</style><small>EVCarHUD  /  HERE NATIVE  /  VF7</small><h2>{html.escape(title)}</h2><select id="sel"></select><p id="meta"></p><div><b>{html.escape(la)}</b><b>{html.escape(lb)}</b></div><section><img id="after"><img id="top"></section><input aria-label="Kéo để so sánh" id="split" type="range" value="50"><p>Bên trái là {html.escape(la)}, bên phải là {html.escape(lb)}. Máy ảo VF7. Điện thoại thật chưa được kiểm thử.</p><script>const rows={json.dumps(rows)};const sel=document.getElementById("sel");rows.forEach((r,i)=>sel.add(new Option(r[0],i)));function show(){{const r=rows[sel.value];document.getElementById("meta").textContent=r[1];document.getElementById("top").src=r[2];document.getElementById("after").src=r[3]}}sel.onchange=show;document.getElementById("split").oninput=e=>document.getElementById("top").style.clipPath="inset(0 "+(100-e.target.value)+"% 0 0)";show()</script></html>'''
    Path(out).write_text(page, encoding='utf8')
    print(out, len(rows), 'pairs', len(page) // 1024, 'KiB')


if __name__ == '__main__':
    main(sys.argv[1], sys.argv[2], sys.argv[3], sys.argv[4], sys.argv[5:])
