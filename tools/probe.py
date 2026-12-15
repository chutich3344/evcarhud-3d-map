"""VF7 emulator regression runner, rebuilt from the R14.6/R14.7 Codex session scripts.

Usage (from repo root):
  python tools/probe.py compare <out_dir> <prefix>   # 9 paired screenshots + 8.5 s benchmark + SurfaceFlinger latency
  python tools/probe.py touch   <out_dir> <prefix>   # GestureProbe touch/follow regression (12 checks)
  python tools/probe.py poi     <out_dir> <prefix>   # drive, weak/lost GPS, stopped recovery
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


def pidof():
    # The app may still be starting: pidof exits 1 until the process exists.
    try:
        return sh('pidof', PKG).strip()
    except sp.CalledProcessError:
        return ''


def batch(*args):
    return sp.Popen([ADB, '-s', 'emulator-5554', *map(str, args)], stdout=sp.PIPE, stderr=sp.STDOUT)


def fix(y=None, x=None, accuracy=5):
    # ORIGIN="lat,lng" moves the default test fix (R23 routing probe); explicit y/x still win.
    oy, ox = (float(v) for v in os.environ.get('ORIGIN', '10.77657,106.70121').split(','))
    y = oy if y is None else y
    x = ox if x is None else x
    sh('cmd', 'location', 'providers', 'set-test-provider-location', 'gps',
       '--location', f'{y},{x}', '--accuracy', accuracy)


def sf(out, name):
    layer = next(x.strip() for x in sh('dumpsys', 'SurfaceFlinger', '--list').splitlines()
                 if PKG in x and x.startswith('SurfaceView') and 'BLAST' in x)
    (out / (name + '.txt')).write_text(sh('dumpsys', 'SurfaceFlinger', '--latency', f"'{layer}'"))


def runprobe(mode, out, prefix):
    out.mkdir(parents=True, exist_ok=True)
    # Seed before Activity startup. A still-fresh fix from the previous probe may otherwise win.
    fix()
    if mode == 'soak':
        adb('logcat', '-G', '8M')
    adb('logcat', '-c')
    # Screenshots of an earlier run stay in the app's files dir: clear them so a run never pulls stale images.
    try:
        adb('shell', f"run-as {PKG} sh -c 'rm -f files/compare-*.png'")
    except Exception as e:
        print('stale screenshot cleanup skipped:', e)
    runner = batch('shell', 'am', 'instrument', '-w', *(['-e', 'compare', 'yes'] if mode == 'compare' else []),
                   *(['-e', 'events', 'yes'] if mode == 'events' else []),
                   *(['-e', 'reroute', 'yes'] if mode == 'reroute' else []),
                   *(['-e', 'structures', os.environ.get('STRUCT_DEST', 'yes')] if mode == 'structures' else []),
                   *(['-e', 'soak', os.environ.get('SOAK_MIN', '10')] if mode == 'soak' else []),
                   *(['-e', 'routing', os.environ.get('ROUTE_DEST', 'yes'), '-e', 'snap', os.environ.get('SNAP', 'no'),
                      '-e', 'origin', os.environ.get('ORIGIN', '10.77657,106.70121')] if mode == 'routing' else []),
                   *(['-e', 'shadows', 'yes'] if SHADOWS else []),
                   *(['-e', 'eco', 'yes'] if os.environ.get('ECO') else []),
                   PKG + '.test/' + PKG + '.GestureProbe')
    time.sleep(1)
    pid = pidof()
    for i in range(9):
        fix()
        if i == 1 or not pid:
            pid = pidof()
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
    r = runner.communicate(timeout=(260 if mode == 'structures' else 120) + (float(os.environ.get('SOAK_MIN', '10')) * 60 if mode == 'soak' else 0))[0].decode('utf8', 'replace')
    print(r[-250:])
    lines = dump()
    (out / (prefix + '.log')).write_text(lines, encoding='utf8')
    print('\n'.join(x for x in lines.splitlines() if 'EVProbe' in x or 'camera return' in x or 'FATAL EXCEPTION' in x)[-2500:])
    if mode in ('events', 'reroute', 'structures', 'routing'):
        for name in ['pulse', 'pulse2', 'congestion', 'arrow', 'arrow2', 'arrive', 'lanes', 'reroute', 'rerouted', 'structure', 'structure-in', 'tunnel', 'tunnel-in', 'route-offgraph', 'route-ongraph']:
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


def shot(out, name):
    data = adb('exec-out', 'screencap', '-p')
    (out / (name + '.png')).write_bytes(data)


def gps(out, prefix):
    """GPS Status Engine run (host only): cold start, good, details, weak (34 m), lost (>5 s), recovered."""
    out.mkdir(parents=True, exist_ok=True)
    sh('am', 'force-stop', PKG)
    # Let the last test fix age past the 2.5 s cache limit so this is a true cold start.
    time.sleep(3.2)
    adb('logcat', '-c')
    sh('am', 'start', '-W', '-n', PKG + '/.Drive')
    time.sleep(1.4); shot(out, prefix + '-cold')
    for _ in range(4):
        fix(); time.sleep(.7)
    time.sleep(1.2); shot(out, prefix + '-good')
    sh('input', 'tap', 2490, 263); time.sleep(.5); fix(); time.sleep(.4); shot(out, prefix + '-detail')
    sh('input', 'tap', 2490, 263)
    fix(10.77657, 106.70121, 34); time.sleep(.9); fix(10.77657, 106.70121, 34); time.sleep(.6); shot(out, prefix + '-weak')
    time.sleep(5.6); shot(out, prefix + '-lost')
    for _ in range(3):
        fix(); time.sleep(.7)
    time.sleep(.5); shot(out, prefix + '-back')
    pid = sh('pidof', PKG).strip()
    lines = adb('logcat', '-d', '--pid=' + pid, '-s', 'EVPure:I').decode('utf8', 'replace')
    (out / (prefix + '.log')).write_text(lines, encoding='utf8')
    states = [l.split('EVPure  : ')[1] for l in lines.splitlines() if 'gpsStatus=' in l]
    print('\n'.join(states))
    seq = [int(x.split('gpsStatus=')[1].split()[0]) for x in states]
    want = [0, 1, 2, 3, 1]
    it = iter(seq)
    ok = all(any(v == w for v in it) for w in want)
    print('PASS' if ok else 'FAIL', 'gps status sequence searching/good/weak/lost/good:', seq)
    # R17: visible notices. At least one warning (weak or lost) and a recovery after it.
    ev = [int(l.split('event=gps state=')[1].split()[0]) for l in lines.splitlines() if 'event=gps state=' in l]
    notice = any(v >= 2 for v in ev) and any(v == 1 for v in ev[[i for i, v in enumerate(ev) if v >= 2][0]:]) if ev else False
    print('PASS' if notice else 'FAIL', 'gps notices (warning then recovery):', ev)
    return ok and notice


def poi(out, prefix):
    """VF7 mock GPS in follow mode, without a route. Check actual HERE layer transitions."""
    out.mkdir(parents=True, exist_ok=True)
    sh('am', 'force-stop', PKG)
    adb('logcat', '-c')
    fix()
    sh('am', 'start', '-W', '-n', PKG + '/.Drive')
    pid = pidof()

    def log():
        return adb('logcat', '-d', '--pid=' + pid, '-s', 'EVPure:I').decode('utf8', 'replace')

    def transitions():
        return re.findall(r'poiHidden=(true|false)', log())

    for _ in range(5):
        fix()
        time.sleep(.7)
    for step in range(1, 7):
        lat = 10.77657 + step * .00009
        fix(lat, 106.70121)
        time.sleep(.7)
    moving = transitions()
    for _ in range(5):
        fix(lat, 106.70121, 34)
        time.sleep(.7)
    time.sleep(5.5)
    lost = transitions()
    for _ in range(6):
        fix(lat, 106.70121)
        time.sleep(.8)
    short = transitions()
    for _ in range(7):
        fix(lat, 106.70121)
        time.sleep(.8)
    stopped = transitions()
    lines = log()
    (out / (prefix + '.log')).write_text(lines, encoding='utf8')
    states = re.findall(r'gpsStatus=(\d)', lines)
    ok = (moving == ['false', 'true'] and moving == lost == short and stopped == moving + ['false']
          and '1231' in ''.join(states))
    print('PASS' if ok else 'FAIL', 'gps', states, 'POI hidden', moving, lost, short, stopped)
    return ok


if __name__ == '__main__':
    mode, out, prefix = sys.argv[1], Path(sys.argv[2]), sys.argv[3]
    if mode == 'perf':
        perf(out, prefix)
    elif mode == 'gps':
        sys.exit(0 if gps(out, prefix) else 1)
    elif mode == 'poi':
        sys.exit(0 if poi(out, prefix) else 1)
    else:
        runprobe(mode, out, prefix)
        if mode == 'compare':
            perf(out, prefix)
