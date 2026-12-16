"""R31: A/B/C comparison opened from the main driving app menu (real taps, uiautomator), VF7 emulator.

python tools/abc.py <out> [prefix]

1. Drive starts with a mock GPS fix at the pilot origin (Nguyen Huu Canh).
2. Optional route: the "Lịch sử" shortcut (last destination) gives a HERE route preview in Drive.
3. Menu -> "So sánh 3D · A/B/C" opens the Lab in the same task with that route (or the pilot route).
4. A, B, C tapped in turn: each mode name visible on screen, same route length, same replay position.
5. "← Lái xe" returns to Drive (resumed activity), route preview still there.
Writes <prefix>-*.png and <prefix>-abc.log, prints PASS/FAIL per check.
"""
import os, re, sys, time
import xml.etree.ElementTree as ET
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from probe import adb, sh, PKG

results = []


def check(ok, label):
    results.append((ok, label))
    print(('PASS ' if ok else 'FAIL ') + label, flush=True)


def dump():
    for _ in range(4):
        try:
            sh('uiautomator', 'dump', '/sdcard/ui.xml')
            return ET.fromstring(adb('exec-out', 'cat', '/sdcard/ui.xml').decode('utf8', 'replace'))
        except Exception as e:
            print('dump retry', e)
            time.sleep(2)
    return None


def find(text=None, desc=None, contains=False):
    root = dump()
    if root is None:
        return None
    for n in root.iter('node'):
        t, d = n.get('text', ''), n.get('content-desc', '')
        if (text is not None and (text in t if contains else t == text)) or (desc is not None and d == desc):
            b = [int(v) for v in re.findall(r'\d+', n.get('bounds'))]
            return ((b[0] + b[2]) // 2, (b[1] + b[3]) // 2), t
    return None


def tap(text=None, desc=None, contains=False, wait=2.0):
    hit = find(text, desc, contains)
    if hit is None:
        print('not found', text or desc)
        return None
    (x, y), t = hit
    sh('input', 'tap', x, y)
    time.sleep(wait)
    return t


def screen_has(text, contains=True):
    return find(text, contains=contains) is not None


def shot(out, name):
    p = out / f'{name}.png'
    p.write_bytes(adb('exec-out', 'screencap', '-p', timeout=60))
    return p


def resumed():
    s = sh('dumpsys', 'activity', 'activities')
    m = re.search(r'(?:mResumedActivity|topResumedActivity)[^\n]*?(' + re.escape(PKG) + r'/\.\w+)', s)
    return m.group(1) if m else ''


def fix(y=10.7880, x=106.7150):
    sh('cmd', 'location', 'providers', 'set-test-provider-location', 'gps', '--location', f'{y},{x}', '--accuracy', 5)


def keep_fix(stop):
    import subprocess
    from probe import ADB
    while not stop.is_set():
        subprocess.run([ADB, '-s', 'emulator-5554', 'shell', 'cmd', 'location', 'providers', 'set-test-provider-location',
                        'gps', '--location', '10.7880,106.7150', '--accuracy', '5'], capture_output=True)
        stop.wait(1)


def main(out, prefix, with_route):
    import threading
    out.mkdir(parents=True, exist_ok=True)
    fix()
    stop = threading.Event()
    threading.Thread(target=keep_fix, args=(stop,), daemon=True).start()
    adb('logcat', '-c')
    adb('shell', 'am', 'start', '-S', '-W', '-n', PKG + '/.Drive', timeout=60)
    for _ in range(10):
        time.sleep(2)
        fix()
    shot(out, f'{prefix}-drive')
    if with_route:
        tap(desc='Điểm đã lưu và lịch sử', wait=1.5)
        if tap(text='Lịch sử', wait=2) is None:
            print('no history shortcut')
        for _ in range(20):
            fix()
            time.sleep(1.5)
            if screen_has('Tuyến 1'):
                break
        check(screen_has('Tuyến 1'), 'HERE route preview in Drive from the history shortcut')
        sh('input', 'keyevent', '111')  # hide keyboard if any
        shot(out, f'{prefix}-drive-route')
    tap(desc='Cài đặt bản đồ', wait=1.5)
    shot(out, f'{prefix}-menu')
    check(screen_has('So sánh 3D · A/B/C', contains=False), 'menu shows "So sánh 3D · A/B/C"')
    tap(text='So sánh 3D · A/B/C', wait=3)
    ok = False
    for _ in range(30):
        time.sleep(2)
        fix()
        if 'route lengthM' in log():
            ok = True
            break
    time.sleep(6)
    check(resumed().endswith('.Lab3D'), 'Lab opened from the menu (' + resumed() + ')')
    check(ok, 'Lab computed the HERE route')
    names = {'A': 'A · HERE native', 'B': 'B · HERE + Filament', 'C': 'C · Lane DEMO'}
    root = dump()
    texts = [n.get('text', '') for n in root.iter('node')] if root is not None else []
    check(all(any(t == v for t in texts) for v in names.values()), 'all three mode names visible: ' + ', '.join(names.values()))
    check(any(t.startswith('← Lái xe') for t in texts), 'back button "← Lái xe" visible')
    progress = []
    for m in 'ABC':
        tap(text=names[m], wait=1)
        if m == 'A':
            tap(text='⏸', wait=.5)  # pause: same replay position across modes
        time.sleep(7)
        shot(out, f'{prefix}-{m}')
        for attempt in range(3):
            root = dump()
            texts = [n.get('text', '') for n in root.iter('node')] if root is not None else []
            title = next((t for t in texts if t.startswith('So sánh 3D')), '')
            if names[m] in title:
                break
            print('retap', m, '(uiautomator missed the tap)')
            tap(text=names[m], wait=5)
            shot(out, f'{prefix}-{m}')
        check(names[m] in title, f'title names mode {m}: {title}')
        demo = any('DEMO' in t and 'KHÔNG phải dữ liệu thật' in t for t in texts)
        check(demo == (m == 'C'), f'DEMO warning shown only in C (mode {m}: {demo})')
        km = next((t for t in texts if ' km' in t and '/' in t), '')
        progress.append(km.split(' · ')[1] if ' · ' in km else km)
    lg = log()
    check(all(f'mode={m} name=' in lg for m in 'ABC'), 'Lab log records every mode switch')
    check(len(set(progress)) == 1 and progress[0] != '', 'same route position in A/B/C: ' + ' | '.join(progress))
    drive_len = re.search(r'route 0 lengthM=(\d+)', lg)
    lab_len = re.search(r'EVLab.*route lengthM=(\d+)', lg)
    if with_route and drive_len and lab_len:
        d, l = int(drive_len.group(1)), int(lab_len.group(1))
        check(abs(d - l) <= max(30, d * .02), f'Lab uses the Drive route (Drive {d} m, Lab {l} m)')
    tap(text='← Lái xe', wait=4)
    check(resumed().endswith('.Drive'), 'back returns to Drive (' + resumed() + ')')
    shot(out, f'{prefix}-back')
    if with_route:
        check(screen_has('Tuyến 1'), 'route preview kept after returning')
    crash = 'FATAL EXCEPTION' in lg or 'AndroidRuntime' in lg and 'FATAL' in lg
    check(not crash, 'no crash')
    (out / f'{prefix}-abc.log').write_text(log(), encoding='utf8')
    stop.set()
    fails = [l for ok, l in results if not ok]
    print(f'abc {len(results) - len(fails)}/{len(results)} PASS')
    return not fails


def log():
    return adb('logcat', '-d', '-s', 'EVLab:*', 'EVPure:I', 'AndroidRuntime:E', timeout=60).decode('utf8', 'replace')


if __name__ == '__main__':
    out = Path(sys.argv[1])
    prefix = sys.argv[2] if len(sys.argv) > 2 else 'abc'
    ok = main(out, prefix, os.environ.get('ROUTE', '1') == '1')
    sys.exit(0 if ok else 1)
