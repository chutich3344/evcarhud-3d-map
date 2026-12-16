"""VF7 emulator regression runner, rebuilt from the R14.6/R14.7 Codex session scripts.

Usage (from repo root):
  python tools/probe.py compare <out_dir> <prefix>   # 9 paired screenshots + 8.5 s benchmark + SurfaceFlinger latency
  python tools/probe.py touch   <out_dir> <prefix>   # GestureProbe touch/follow regression (12 checks)
  python tools/probe.py poi     <out_dir> <prefix>   # drive, weak/lost GPS, stopped recovery
  python tools/probe.py resilience <out_dir> <prefix> # VF7 only, cycles radios + thermal override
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
import shutil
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


NOFIX = False


def fix(y=None, x=None, accuracy=5):
    if NOFIX:
        return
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


def resilience(runner, dump):
    """VF7 only. Refuse a pre-existing override or disabled radio. Restore even after test failure."""
    def radios(enabled):
        for service in ('wifi', 'data'):
            sh('svc', service, 'enable' if enabled else 'disable')

    def settings():
        return [sh('settings', 'get', 'global', name).strip()
                for name in ('airplane_mode_on', 'wifi_on', 'mobile_data')]

    if (sh('getprop', 'ro.kernel.qemu').strip() != '1' or settings() != ['0', '1', '1']
            or 'IsStatusOverride: false' not in sh('dumpsys', 'thermalservice')):
        raise RuntimeError('Expected emulator with radios enabled and no thermal override')
    phase = None
    deadline = time.monotonic() + 95
    try:
        while runner.poll() is None and time.monotonic() < deadline:
            fix()
            events = re.findall(r'EVProbe\s*: phase=(\w+)', dump())
            if events and phase != events[-1]:
                phase = events[-1]
                print('phase', phase, flush=True)
                if phase in ('disconnect', 'warm'):
                    radios(False)
                    if phase == 'warm':
                        sh('cmd', 'thermalservice', 'override-status', '2')
                elif phase in ('reconnect', 'cool'):
                    radios(True)
                    if phase == 'cool':
                        sh('cmd', 'thermalservice', 'reset')
            time.sleep(.55)
    finally:
        try:
            sh('cmd', 'thermalservice', 'reset')
        finally:
            radios(True)
        time.sleep(2)
        if settings() != ['0', '1', '1'] or 'IsStatusOverride: false' not in sh('dumpsys', 'thermalservice'):
            raise RuntimeError('Check VF7 radio and thermal restoration')


def gpu_sample():
    """Host-wide NVIDIA sample. No per-app attribution or simulated device temperature."""
    exe = shutil.which('nvidia-smi')
    if not exe:
        return 'host GPU unavailable'
    try:
        return sp.check_output([exe, '--query-gpu=utilization.gpu,temperature.gpu,memory.used',
                                '--format=csv'], timeout=2, stderr=sp.DEVNULL).decode().strip()
    except (OSError, sp.SubprocessError):
        return 'host GPU unavailable'


def runprobe(mode, out, prefix):
    if mode == 'cold':
        return cold(out, prefix)
    return runprobe_inner(mode, out, prefix)


def runprobe_inner(mode, out, prefix):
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
                   *(['-e', 'resilience', 'yes'] if mode == 'resilience' else []),
                   *(['-e', 'reroute', 'yes'] if mode == 'reroute' else []),
                   *(['-e', 'structures', os.environ.get('STRUCT_DEST', 'yes')] if mode == 'structures' else []),
                   *(['-e', 'dest', os.environ.get('DEST', 'yes')] if mode == 'dest' else []),
                   *(['-e', 'abc', 'yes'] if mode == 'abc' else []),
                   *(['-e', 'offline', 'yes'] if mode == 'offline' else []),
                   *(['-e', 'view', 'yes'] if mode == 'view' else []),
                   *(['-e', 'cold', 'yes'] if mode == 'cold' else []),
                   *(['-e', 'replay', os.environ.get('RATE', '16'), *(['-e', 'replaydest', os.environ['REPLAY_DEST']] if os.environ.get('REPLAY_DEST') else [])] if mode == 'replay' else []),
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
    # R30: on a slow emulator these runs reach their saved-destination route after the seeded fixes are
    # stale (> 5 s), and Drive refuses to route without a fresh fix. Keep the same static fix alive until the
    # end. Modes that move the fix themselves (reroute, gps, resilience, routing) are excluded.
    if mode in ('compare', 'events', 'touch', 'dest', 'replay', 'structures', 'soak', 'abc', 'offline', 'view'):
        import threading
        def keep():
            while runner.poll() is None:
                try:
                    fix()
                except Exception:
                    pass
                time.sleep(.8)
        threading.Thread(target=keep, daemon=True).start()

    def dump():
        return adb('logcat', '-d', '--pid=' + pid, '-s', 'EVProbe:I', 'EVPure:I', 'EVHealth:I', 'AndroidRuntime:E').decode('utf8', 'replace')

    if mode == 'resilience':
        resilience(runner, dump)
    if mode == 'reroute':
        # Leave the route at a right angle (bearing 311 deg) at ~11 m/s, 5 m accuracy.
        y, x = 10.77657, 106.70121
        # R30: hold the start fix until guidance has started on the route; a slow emulator otherwise
        # routes from a fix that is already 50+ m off the road and the start check fails.
        for _ in range(90):
            if runner.poll() is not None or 'guidance starts on route' in dump():
                break
            fix()
            time.sleep(.7)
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
            thermal = [s.strip() for s in sh('dumpsys', 'thermalservice').splitlines()
                       if 'Thermal Status:' in s or 'IsStatusOverride:' in s]
            (out / (prefix + '-device.txt')).write_text(
                'Host NVIDIA (all processes, one sample)\n' + gpu_sample() +
                '\nEmulator (synthetic)\n' + '\n'.join(thermal) + '\n', encoding='utf8')
    if mode == 'soak':
        # Continue draining instrumentation output. UI callbacks alone do not show HERE FPS.
        started = time.monotonic()
        end = started + float(os.environ.get('SOAK_MIN', '10')) * 60 + 120
        while True:
            try:
                data = runner.communicate(timeout=30)[0]
                break
            except sp.TimeoutExpired:
                if time.monotonic() > end:
                    raise
                name = f'{prefix}-sf-{round(time.monotonic()-started)}'
                try:
                    sf(out, name)
                    print(name, frame_stats(out / (name + '.txt')), flush=True)
                except (RuntimeError, StopIteration, sp.SubprocessError) as exc:
                    print(name, 'unavailable', type(exc).__name__, flush=True)
    else:
        data = runner.communicate(timeout=600 if mode in ('structures', 'dest', 'replay', 'abc', 'offline', 'view', 'cold') else 120)[0]
    r = data.decode('utf8', 'replace')
    print(r[-250:])
    lines = dump()
    (out / (prefix + '.log')).write_text(lines, encoding='utf8')
    print('\n'.join(x for x in lines.splitlines() if 'EVProbe' in x or 'camera return' in x or 'FATAL EXCEPTION' in x)[-2500:])
    if mode in ('events', 'reroute', 'structures', 'routing', 'resilience', 'dest', 'replay', 'abc', 'offline', 'view', 'cold'):
        for name in ['pulse', 'pulse2', 'congestion', 'arrow', 'arrow2', 'arrive', 'lanes', 'reroute', 'rerouted', 'structure', 'structure-in', 'tunnel', 'tunnel-in', 'route-offgraph', 'route-ongraph', 'offline', 'recovered', 'dest-preview', 'dest-nav3d', 'dest-near2d', 'dest-near3d', 'dest-arrived', 'dest-cleared', 'replay-arrived', 'abc-drive-route', 'abc-menu', 'abc-A', 'abc-B', 'abc-C', 'abc-back', 'offline-panel', 'offline-cacheonly', 'offline-network', 'view-1', 'view-2', 'view-3', 'view-metric', 'cold-open', 'cold-recenter', 'cold-route', 'cold-sim']:
            data = adb('exec-out', 'run-as', PKG, 'cat', 'files/compare-' + name + '.png')
            if data.startswith(b'\x89PNG'):
                (out / (prefix + '-' + name + '.png')).write_bytes(data)
    if mode == 'compare' and 'DONE' in r:
        for name in SCENES:
            data = adb('exec-out', 'run-as', PKG, 'cat', 'files/compare-' + name + '.png')
            assert data.startswith(b'\x89PNG'), name
            (out / (prefix + '-' + name + '.png')).write_bytes(data)
    if mode == 'view':
        from PIL import Image
        for n in (1, 2, 3):
            f = out / f'{prefix}-view-{n}.png'
            if f.exists():
                im = Image.open(f).convert('RGB')
                w, h = im.size
                # Cyan route/arrow fill (CYAN 0x00c8ff family), map area only (skip top panel and bottom dock).
                px = im.crop((0, int(h * .12), w, int(h * .80))).getdata()
                cyan = sum(1 for r, g, b in px if r < 90 and 150 < g < 235 and b > 200)
                print(f'view stop={n} cyanPx={cyan}')
    if mode == 'offline':
        # R32: the cache clear requested in the panel runs at the next start, before the HERE engine opens it.
        for service in ('wifi', 'data'):
            sh('svc', service, 'enable')
        adb('logcat', '-c')
        adb('shell', 'am', 'start', '-S', '-W', '-n', PKG + '/.Drive', timeout=60)
        for _ in range(12):
            fix()
            time.sleep(1.5)
        lines = adb('logcat', '-d', '-s', 'EVPure:I', 'AndroidRuntime:E').decode('utf8', 'replace')
        (out / (prefix + '-restart.log')).write_text(lines, encoding='utf8')
        cleared = re.search(r'offline cacheCleared bytes=(\d+) files=(\d+)', lines)
        start = re.search(r'offline start cacheOnly=(\w+) cacheLimitBytes=(\d+) sdkOffline=(\w+)', lines)
        print('restart', cleared.group(0) if cleared else 'no cacheCleared', start.group(0) if start else '')
        print(('PASS' if cleared else 'FAIL') + ' cache cleared at the next start')
        print(('PASS' if start and start.group(1) == 'false' and start.group(3) == 'false' else 'FAIL') + ' starts online after the test')
        (out / (prefix + '-restarted.png')).write_bytes(adb('exec-out', 'screencap', '-p', timeout=60))
    return r


def cold(out, prefix):
    """R34: store one good fix, then cold-start the app with the GPS provider and radios off. Always restores."""
    global NOFIX
    fix()
    adb('shell', 'am', 'start', '-S', '-W', '-n', PKG + '/.Drive', timeout=60)
    for _ in range(25):
        fix()
        time.sleep(1)
    adb('shell', 'am', 'force-stop', PKG)
    try:
        sh('cmd', 'location', 'providers', 'set-test-provider-enabled', 'gps', 'false')
        for service in ('wifi', 'data'):
            sh('svc', service, 'disable')
        time.sleep(3)
        NOFIX = True
        r = runprobe_inner('cold', out, prefix)
    finally:
        NOFIX = False
        for service in ('wifi', 'data'):
            sh('svc', service, 'enable')
        sh('cmd', 'location', 'providers', 'set-test-provider-enabled', 'gps', 'true')
        fix()
    return r


def frame_stats(path):
    rows = [x.split() for x in path.read_text().splitlines()]
    t = sorted({int(x[1]) for x in rows if len(x) == 3 and 0 < int(x[1]) < 2 ** 62})
    d = [(b - a) / 1e6 for a, b in zip(t, t[1:]) if a >= t[-1] - 3_000_000_000]
    if not d:
        raise RuntimeError('No SurfaceFlinger frame intervals')
    ordered = sorted(d)
    p5, p95 = (ordered[math.ceil(p * len(d)) - 1] for p in (.05, .95))
    return dict(fps=1000 / statistics.mean(d), mean=statistics.mean(d), p5=p5, p95=p95, n=len(d))


def perf(out, prefix):
    res = frame_stats(out / (prefix + '-motion.txt'))
    cpu, wall, pss = map(int, re.search(r'cpuMs=(\d+) wallMs=(\d+) pssKB=(\d+)',
                                        (out / (prefix + '.log')).read_text(encoding='utf8')).groups())
    res.update(cpu=cpu, wall=wall, pss=pss)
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
        result = runprobe(mode, out, prefix)
        if not re.search(r'result=(PASS|DONE)\b', result):
            sys.exit(1)
        if mode == 'compare':
            perf(out, prefix)
