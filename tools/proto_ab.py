"""R16 Filament prototype A/B on emulator-5554: HERE only vs Filament on demand vs every frame.
HERE FPS comes from the SurfaceFlinger latency of the HERE SurfaceView (last 3 s).
Usage: python tools/proto_ab.py <out dir> <rounds>"""
import os, re, statistics, subprocess, sys, time
from pathlib import Path
ADB = [os.path.expandvars(r'$LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe'), '-s', 'emulator-5554']
PKG = 'com.evcarhud.map3d.fila'
def sh(*a):
    return subprocess.run(ADB + ['shell'] + [str(x) for x in a], capture_output=True, text=True, timeout=60).stdout
def fps(layer):
    rows = [x.split() for x in sh('dumpsys', 'SurfaceFlinger', '--latency', f"'{layer}'").splitlines()[1:]]
    t = sorted({int(r[1]) for r in rows if len(r) == 3 and 0 < int(r[1]) < 2 ** 62})
    d = [(b - a) / 1e6 for a, b in zip(t, t[1:]) if a >= t[-1] - 3_000_000_000]
    return 1000 / statistics.mean(d), sorted(d)[int(.95 * len(d)) - 1]
def run(mode):
    subprocess.run(ADB + ['logcat', '-c'])
    sh('am', 'start', '-S', '-W', '-n', PKG + '/.Proto', '--es', 'mode', mode)
    time.sleep(13)
    layers = sh('dumpsys', 'SurfaceFlinger', '--list').splitlines()
    here = [l for l in layers if l.startswith('SurfaceView[' + PKG) and '(BLAST)' in l][-1]
    f, p95 = fps(here)
    stat = [l for l in subprocess.run(ADB + ['logcat', '-d', '-s', 'EVFila:I'], capture_output=True, text=True).stdout.splitlines() if 'stat ' in l][-1]
    cpu = float(re.search(r'cpuPct=([\d.]+)', stat).group(1)); pss = int(re.search(r'pssKB=(\d+)', stat).group(1))
    ff = int(re.search(r'filamentFrames=(\d+)', stat).group(1))
    return dict(fps=f, p95=p95, cpu=cpu, pss=pss, filament3s=ff)
out = Path(sys.argv[1]); out.mkdir(parents=True, exist_ok=True)
res = {m: [] for m in ('none', 'demand', 'frame')}
lines = []
for r in range(int(sys.argv[2])):
    for m in res:
        x = run(m); res[m].append(x)
        line = f'round{r + 1} {m} ' + ' '.join(f'{k}={v:.2f}' if isinstance(v, float) else f'{k}={v}' for k, v in x.items())
        print(line, flush=True); lines.append(line)
sh('am', 'force-stop', PKG)
table = ['|Chế độ|HERE FPS|P95 ms|CPU % (1 lõi = 100)|PSS MB|Khung Filament / 3 s|', '|---|---:|---:|---:|---:|---:|']
for m, xs in res.items():
    mean = lambda k: statistics.mean(x[k] for x in xs)
    table.append(f"|{m}|{mean('fps'):.1f}|{mean('p95'):.1f}|{mean('cpu'):.0f}|{mean('pss') / 1024:.0f}|{mean('filament3s'):.0f}|")
(out / 'ab.txt').write_text('\n'.join(lines) + '\n\n' + '\n'.join(table) + '\n', encoding='utf8')
print('\n'.join(table))
