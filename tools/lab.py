"""R27 Lab 3D (A/B/C prototype) on VF7: screenshots, per-mode performance, high-rate replay to arrival.

python tools/lab.py shots  <out>          # same route, same progress, same HERE camera, A/B/C day + night
python tools/lab.py perf   <out> [secs]   # per mode: Choreographer FPS, HERE SurfaceView FPS/P5/P95, CPU, PSS, sync error
python tools/lab.py replay <out> <rate>   # full pilot route at 8x/16x: every maneuver once, in order, then arrival
python tools/lab.py touch  <out>          # drag/rotate the HERE map in B: Filament follows HERE, auto return after 8 s
"""
import os, re, sys, time, subprocess as sp
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from probe import adb, sh, ADB

PKG = 'com.evcarhud.map3d.pure'
ACT = PKG + '/.Lab3D'


def start(mode, *extra):
    adb('logcat', '-c')
    adb('shell', 'am', 'start', '-S', '-W', '-n', ACT, '--es', 'mode', mode, *extra, timeout=60)


def log():
    return adb('logcat', '-d', '-s', 'EVLab:*', 'AndroidRuntime:E', timeout=60).decode('utf8', 'replace')


def blank(path):
    """VF7 sometimes returns a flat grey frame (mean ~51) while the GPU is stalled."""
    from PIL import Image
    im = Image.open(path).convert('L').resize((64, 40))
    lo, hi = im.getextrema()
    return hi - lo < 40 or abs(sum(im.getdata()) / 2560 - 51.3) < 1


def shot(path, tries=4):
    for i in range(tries):
        path.write_bytes(adb('exec-out', 'screencap', '-p', timeout=60))
        if not blank(path):
            return True
        time.sleep(4)
    print('blank screenshot', path.name)
    return False


def scenes(apkdir, out, prefix, specs, modes='BC'):
    """specs: name|extra args (space separated). Installs apkdir/app.apk, captures each mode per scene."""
    out.mkdir(parents=True, exist_ok=True)
    if apkdir != '-':
        adb('install', '-r', '-d', '-g', str(Path(apkdir) / 'app.apk'), timeout=300)
    for spec in specs:
        name, extra = spec.split('|')
        start(modes[0], '--es', 'sync', 'yes', '--es', 'paused', 'yes', *extra.split())
        time.sleep(12)
        for m in modes:
            adb('shell', 'am', 'start', '-n', ACT, '--es', 'mode', m, '--es', 'paused', 'yes')
            time.sleep(6)
            shot(out / f'{prefix}-{m}-{name}.png')


def layer():
    for x in sh('dumpsys', 'SurfaceFlinger', '--list').splitlines():
        if PKG in x and x.startswith('SurfaceView') and 'BLAST' in x:
            return x.strip()


def sf_stats(name):
    """HERE SurfaceView present times over the last 3 s: FPS, P5/P95 frame time (ms)."""
    rows = sh('dumpsys', 'SurfaceFlinger', '--latency', f"'{name}'").splitlines()[1:]
    t = sorted(int(r.split()[1]) for r in rows if len(r.split()) == 3 and 0 < int(r.split()[1]) < 2**62)
    if len(t) < 3:
        return None
    t = [x for x in t if x >= t[-1] - 3e9]
    d = sorted((b - a) / 1e6 for a, b in zip(t, t[1:]))
    if not d:
        return None
    return (len(d) / ((t[-1] - t[0]) / 1e9), d[int(.05 * (len(d) - 1))], d[int(.95 * (len(d) - 1))])


def shots(out):
    """One HERE route per scene; A/B/C switched in place (same route, progress and camera).
    VF7 needs the 'sync' workaround (Filament waits for the GPU each frame) to get Filament frames at all."""
    out.mkdir(parents=True, exist_ok=True)
    for scene, seek, night in [('day-500', '500', False), ('day-1900', '1900', False), ('night-500', '500', True), ('day-4400', '4400', False)]:
        start('A', '--es', 'seek', seek, '--es', 'paused', 'yes', '--es', 'sync', 'yes', *(['--es', 'night', 'yes'] if night else []))
        time.sleep(12)
        for mode in 'ABC':
            adb('shell', 'am', 'start', '-n', ACT, '--es', 'mode', mode, '--es', 'seek', seek, '--es', 'paused', 'yes')
            time.sleep(6)
            shot(out / f'lab-{mode}-{scene}.png')
        l = log()
        sync = re.findall(r'syncMaxPx=([\d.]+)', l)
        print(scene, re.findall(r'route lengthM=\d+', l), 'syncMaxPx', sync, 'crash' if 'FATAL' in l else '')


def perf(out, secs=24):
    out.mkdir(parents=True, exist_ok=True)
    lines = []
    for mode in 'ABC':
        start(mode, '--es', 'seek', '300', *os.environ.get('LAB_EXTRA', '').split())
        time.sleep(4)
        samples = []
        name = layer()
        for _ in range(int(secs // 6)):
            time.sleep(6)
            s = sf_stats(name) if name else None
            if s:
                samples.append(s)
        l = log()
        (out / f"perf{os.environ.get('LAB_TAG', '')}-{mode}.log").write_text(l, encoding='utf8')
        stats = [dict(re.findall(r'(\w+)=([\w.]+)', x)) for x in l.splitlines() if ' stat ' in x][2:]
        med = lambda k: sorted(float(s[k]) for s in stats)[len(stats) // 2] if stats else float('nan')
        sfm = lambda i: sorted(s[i] for s in samples)[len(samples) // 2] if samples else float('nan')
        row = (f"| {mode} | {med('uiFps'):.1f} | {sfm(0):.1f} | {sfm(1):.1f} | {sfm(2):.1f} | {med('cpuPct'):.0f} | "
               f"{med('pssKB') / 1024:.0f} | {med('filamentFrames'):.0f} | {med('filamentMainMs'):.2f} | {max((float(s['syncMaxPx']) for s in stats), default=float('nan')):.1f} | {len(stats)} |")
        print(row)
        lines.append(row)
    head = ('| Chế độ | FPS Choreographer | FPS lớp HERE (SF) | P5 ms | P95 ms | CPU % một lõi | PSS MiB | Khung Filament / 3 s | Filament ms/khung (luồng chính) | Sai lệch camera tối đa px | mẫu 3 s |\n'
            '|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|')
    (out / ('perf' + os.environ.get('LAB_TAG', '') + '.md')).write_text(head + '\n' + '\n'.join(lines) + '\n', encoding='utf8')


def replay(out, rate):
    out.mkdir(parents=True, exist_ok=True)
    start('B', '--es', 'rate', str(rate))
    end = time.time() + 600
    l = ''
    while time.time() < end:
        time.sleep(5)
        l = log()
        if ' arrived ' in l or 'FATAL' in l:
            break
    (out / f'replay-{rate}x.log').write_text(l, encoding='utf8')
    total = int(re.search(r'maneuvers=(\d+)', l).group(1))
    ev = [(int(a), int(b), float(c), float(d)) for a, b, c, d in re.findall(r'event (\d+)/(\d+) offsetM=([\d.]+) progressM=([\d.]+)', l)]
    order = [e[0] for e in ev] == list(range(1, total + 1))
    late = max((e[3] - e[2] for e in ev), default=0)
    arrived = re.search(r'arrived fired=(\d+)/(\d+) virtualS=(\d+)', l)
    ok = order and arrived is not None and arrived.group(1) == arrived.group(2) and 'FATAL' not in l
    print(f'{rate}x events={len(ev)}/{total} inOrder={order} maxLateM={late:.1f} arrived={arrived.group(0) if arrived else None}')
    print('PASS' if ok else 'FAIL')
    return ok


def touch(out):
    out.mkdir(parents=True, exist_ok=True)
    start('B', '--es', 'seek', '600', '--es', 'rate', '2')
    time.sleep(10)
    shot(out / 'touch-0-follow.png')
    adb('shell', 'input', 'swipe', '1280', '600', '1700', '900', '600')   # pan
    time.sleep(1.5)
    shot(out / 'touch-1-pan.png')
    adb('shell', 'input', 'swipe', '900', '400', '900', '900', '700')     # second drag
    time.sleep(3.5)
    shot(out / 'touch-2-pan2.png')
    time.sleep(10)
    shot(out / 'touch-3-return.png')
    l = log()
    (out / 'touch.log').write_text(l, encoding='utf8')
    stats = [dict(re.findall(r'(\w+)=([\w.]+)', x)) for x in l.splitlines() if ' stat ' in x]
    follow = [s.get('follow') for s in stats]
    sync = [float(s['syncMaxPx']) for s in stats if s.get('follow') == 'false']
    print('follow per 3 s:', follow, 'syncMaxPx while panned:', sync)
    ok = 'false' in follow and follow[-1] == 'true' and (not sync or max(sync) < 20) and 'FATAL' not in l
    print('PASS' if ok else 'FAIL')
    return ok


if __name__ == '__main__':
    cmd, out = sys.argv[1], Path(sys.argv[2])
    if cmd == 'shots':
        shots(out)
    elif cmd == 'perf':
        perf(out, float(sys.argv[3]) if len(sys.argv) > 3 else 24)
    elif cmd == 'scenes':
        # python tools/lab.py scenes <out> <apkdir|-> <prefix> <modes> "name|--es seek 1600 ..." ...
        scenes(sys.argv[3], out, sys.argv[4], sys.argv[6:], sys.argv[5])
    elif cmd == 'touch':
        sys.exit(0 if touch(out) else 1)
    elif cmd == 'replay':
        sys.exit(0 if replay(out, int(sys.argv[3])) else 1)
