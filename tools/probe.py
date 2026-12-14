"""VF7 emulator regression runner, rebuilt from the R14.6/R14.7 Codex session scripts.

Usage (from repo root):
  python tools/probe.py compare <out_dir> <prefix>   # 9 paired screenshots + 8.5 s benchmark + SurfaceFlinger latency
  python tools/probe.py touch   <out_dir> <prefix>   # GestureProbe touch/follow regression (12 checks)
  python tools/probe.py perf    <out_dir> <prefix>   # print FPS / mean / P95 / CPU / PSS from <prefix>-motion.txt and <prefix>.log

Requires: emulator-5554 running, app + androidTest APK installed, GPS test provider enabled
(cmd location providers add-test-provider gps; set-test-provider-enabled gps true).
FPS is taken from SurfaceFlinger present timestamps of the HERE SurfaceView in the last 3 s,
never from screen recordings or Choreographer callbacks.
"""
import math, re, statistics, subprocess as sp, sys, time
from pathlib import Path

ADB = r'C:\Users\KEVIN\AppData\Local\Android\Sdk\platform-tools\adb.exe'
PKG = 'com.evcarhud.map3d.pure'
import os
SHADOWS = os.environ.get('SHADOWS') == '1'
SCENES = ['idle', 'routes', 'night', 'highway', '2d', 'day', 'day-highway', 'day-2d', 'traffic']


def adb(*args, timeout=25):
    return sp.check_output([ADB, '-s', 'emulator-5554', *map(str, args)], timeout=timeout)


def sh(*args):
    return adb('shell', *args).decode('utf8', 'replace')


def batch(*args):
    return sp.Popen([ADB, '-s', 'emulator-5554', *map(str, args)], stdout=sp.PIPE, stderr=sp.STDOUT)


def fix(y=10.77657, x=106.70121, accuracy=5):
    sh('cmd', 'location', 'providers', 'set-test-provider-location', 'gps',
       '--location', f'{y},{x}', '--accuracy', accuracy)


def sf(out, name):
    layer = next(x.strip() for x in sh('dumpsys', 'SurfaceFlinger', '--list').splitlines()
                 if PKG in x and x.startswith('SurfaceView') and 'BLAST' in x)
    (out / (name + '.txt')).write_text(sh('dumpsys', 'SurfaceFlinger', '--latency', f"'{layer}'"))


def runprobe(mode, out, prefix):
    out.mkdir(parents=True, exist_ok=True)
    adb('logcat', '-c')
    runner = batch('shell', 'am', 'instrument', '-w', *(['-e', 'compare', 'yes'] if mode == 'compare' else []),
                   *(['-e', 'events', 'yes'] if mode == 'events' else []),
                   *(['-e', 'reroute', 'yes'] if mode == 'reroute' else []),
                   *(['-e', 'shadows', 'yes'] if SHADOWS else []),
                   PKG + '.test/' + PKG + '.GestureProbe')
    time.sleep(1)
    pid = sh('pidof', PKG).strip()
    for i in range(9):
        fix()
        if i == 1 or not pid:
            pid = sh('pidof', PKG).strip()
        time.sleep(.72)

    def dump():
        return adb('logcat', '-d', '--pid=' + pid, '-s', 'EVProbe:I', 'EVPure:I', 'AndroidRuntime:E').decode('utf8', 'replace')

    if mode == 'reroute':
        # Leave the route at a right angle (bearing 311 deg) at ~11 m/s, 5 m accuracy.
        y, x = 10.77657, 106.70121
        for k in range(1, 40):
            if runner.poll() is not None:
                break
            d = 8 * k
            fix(y + d * 0.656 / 111320, x - d * 0.755 / (111320 * math.cos(math.radians(y))))
            time.sleep(.7)
    if mode == 'compare':
        for _ in range(85):
            if 'benchmark begin' in dump() or runner.poll() is not None:
                break
            time.sleep(.65)
        if runner.poll() is None:
            time.sleep(2.5)
            mem = sh('dumpsys', 'meminfo', PKG)
            cpu = sh('dumpsys', 'cpuinfo')
            (out / (prefix + '-usage.txt')).write_text('\n'.join(
                [x for x in mem.splitlines() if 'TOTAL PSS' in x] + [x for x in cpu.splitlines() if PKG + ':' in x]))
            time.sleep(1.25)
            sf(out, prefix + '-motion')
    r = runner.communicate(timeout=120)[0].decode('utf8', 'replace')
    print(r[-250:])
    lines = dump()
    (out / (prefix + '.log')).write_text(lines, encoding='utf8')
    print('\n'.join(x for x in lines.splitlines() if 'EVProbe' in x or 'camera return' in x or 'FATAL EXCEPTION' in x)[-2500:])
    if mode in ('events', 'reroute'):
        for name in ['pulse', 'pulse2', 'congestion', 'arrive', 'reroute', 'rerouted']:
            data = adb('exec-out', 'run-as', PKG, 'cat', 'files/compare-' + name + '.png')
            if data.startswith(b'\x89PNG'):
                (out / (prefix + '-' + name + '.png')).write_bytes(data)
    if mode == 'compare' and 'DONE' in r:
        for name in SCENES:
            data = adb('exec-out', 'run-as', PKG, 'cat', 'files/compare-' + name + '.png')
            assert data.startswith(b'\x89PNG'), name
            (out / (prefix + '-' + name + '.png')).write_bytes(data)
    return r


def perf(out, prefix):
    rows = [x.split() for x in (out / (prefix + '-motion.txt')).read_text().splitlines()]
    t = sorted({int(x[1]) for x in rows if len(x) == 3 and 0 < int(x[1]) < 2 ** 62})
    d = [(b - a) / 1e6 for a, b in zip(t, t[1:]) if a >= t[-1] - 3_000_000_000]
    cpu, wall, pss = map(int, re.search(r'cpuMs=(\d+) wallMs=(\d+) pssKB=(\d+)',
                                        (out / (prefix + '.log')).read_text(encoding='utf8')).groups())
    p95 = sorted(d)[math.ceil(.95 * len(d)) - 1]
    res = dict(fps=1000 / statistics.mean(d), mean=statistics.mean(d), p95=p95, cpu=cpu, wall=wall, pss=pss, n=len(d))
    print(' '.join(f'{k}={v:.2f}' if isinstance(v, float) else f'{k}={v}' for k, v in res.items()))
    return res


if __name__ == '__main__':
    mode, out, prefix = sys.argv[1], Path(sys.argv[2]), sys.argv[3]
    if mode == 'perf':
        perf(out, prefix)
    else:
        runprobe(mode, out, prefix)
        if mode == 'compare':
            perf(out, prefix)
