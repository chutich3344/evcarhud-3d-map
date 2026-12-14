"""R18 soak summary from probe.py soak output: app FPS windows (EVPure frames/seconds, 3 s each),
PSS/heap/threads/CPU samples (EVProbe soak lines). Usage: python tools/soak_report.py <soak.log> [out.md]"""
import re, statistics, sys
from pathlib import Path

text = Path(sys.argv[1]).read_text(encoding='utf8', errors='replace')
fps = [int(m.group(1)) / float(m.group(2)) for m in re.finditer(r'sim=true rate=4 frames=(\d+) seconds=([\d.]+)', text)]
rows = [dict(zip(('t', 'laps', 'pss', 'heap', 'threads', 'cpu'), map(int, m.groups())))
        for m in re.finditer(r'soak t=(\d+) laps=(\d+) pssKB=(\d+) heapKB=(\d+) threads=(\d+) cpuMs=(\d+)', text)]
fatal = text.count('FATAL EXCEPTION')
lines = ['|Chỉ số|Giá trị|', '|---|---:|']
if fps:
    s = sorted(fps)
    lines += [f'|Cửa sổ FPS 3 s (4×)|{len(fps)}|', f'|FPS trung bình|{statistics.mean(fps):.1f}|',
              f'|FPS thấp nhất / P5|{s[0]:.1f} / {s[max(0, int(len(s) * .05) - 1)]:.1f}|']
if rows:
    a, b = rows[0], rows[-1]
    after = [r for r in rows if r['t'] >= 60] or rows
    lines += [f"|Thời gian|{b['t']} s|", f"|Số vòng tuyến|{b['laps']}|",
              f"|PSS đầu → cuối|{a['pss'] // 1024} → {b['pss'] // 1024} MB|",
              f"|PSS sau phút 1: min / max|{min(r['pss'] for r in after) // 1024} / {max(r['pss'] for r in after) // 1024} MB|",
              f"|Java heap đầu → cuối|{a['heap'] // 1024} → {b['heap'] // 1024} MB|",
              f"|Luồng đầu → cuối|{a['threads']} → {b['threads']}|",
              f"|CPU tiến trình|{b['cpu'] / 1000 / max(1, b['t']) * 100:.0f}% một lõi|"]
lines.append(f'|FATAL EXCEPTION|{fatal}|')
table = '\n'.join(lines)
print(table)
if len(sys.argv) > 2:
    Path(sys.argv[2]).write_text(table + '\n\n' + '\n'.join(
        f"t={r['t']} laps={r['laps']} pssMB={r['pss'] // 1024} heapMB={r['heap'] // 1024} threads={r['threads']}" for r in rows) + '\n', encoding='utf8')
