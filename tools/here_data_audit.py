"""Issue #9 HERE DATA AUDIT (Vietnam, read-only) — gated request planner/runner.

Default is a DRY RUN: prints the planned requests and the budget, makes NO network call.
Live mode needs ALL of:
  --live                          explicit switch
  --billing-ok <file>             owner-written confirmation file (free allowance + charge unit
                                  verified in the HERE platform console, see docs/HERE_DATA_AUDIT_ISSUE9.md §7)
  env EVCARHUD_HERE_AUDIT_OK=1    second, separate confirmation
Safety:
  * hard cap 100 HTTP requests in total (including retries), persisted in artifacts/HERE_AUDIT/budget.json,
    checked BEFORE every request; no automatic retry on 429/503/403/401 (stop and report);
  * the key is read from www/here.local.js and never printed; any URL written to logs has apiKey/apikey redacted;
  * raw responses go to artifacts/HERE_AUDIT/raw/ (not committed, private, delete after 30 days per
    HERE Platform Terms §2.a caching; Vector Tile docs recommend 24 h).

Usage:
  python tools/here_data_audit.py plan                 # dry run (default)
  python tools/here_data_audit.py run --live --billing-ok <file>
  python tools/here_data_audit.py selftest             # tile math only, offline
"""
import json, math, os, re, sys, time, urllib.parse, urllib.request, urllib.error

CAP = 100
OUT = os.path.join('artifacts', 'HERE_AUDIT')
BUDGET = os.path.join(OUT, 'budget.json')

# Pilot sites. Coordinates are approximate and only pick tiles; nothing is inferred from them.
SITES = {
    'landmark81': (10.79510, 106.72180),   # Landmark 81 / Nguyễn Hữu Cảnh
    'vutongphan': (10.80260, 106.74330),   # Vũ Tông Phan (An Phú)
    'q1_hem':     (10.77657, 106.70121),   # app default test point: giao lộ + hẻm Q1
}
ROUTE = ('10.79351,106.71935', '10.80260,106.74330')   # Nguyễn Hữu Cảnh -> Vũ Tông Phan (R31 pilot)

MA_LAYERS = ['LINK_ATTRIBUTE_FC1', 'LINK_ATTRIBUTE_FC2', 'LINK_ATTRIBUTE_FC3', 'LINK_ATTRIBUTE_FC4', 'LINK_ATTRIBUTE_FC5',
             'LANE_FC1', 'LANE_FC2', 'LANE_FC3', 'LANE_FC4', 'LANE_FC5',
             'LANE_CONN_FC1', 'LANE_CONN_FC2', 'LANE_CONN_FC3', 'LANE_CONN_FC4', 'LANE_CONN_FC5',
             'ROAD_GEOM_FC1', 'ROAD_GEOM_FC2', 'ROAD_GEOM_FC3', 'ROAD_GEOM_FC4', 'ROAD_GEOM_FC5',
             'ADAS_ATTRIB_FC1', 'ADAS_ATTRIB_FC2', 'ADAS_ATTRIB_FC3', 'ADAS_ATTRIB_FC4', 'ADAS_ATTRIB_FC5']
MA_DOC_LAYERS = ['LINK_ATTRIBUTE_FC5', 'LANE_FC5', 'LANE_CONN_FC5', 'ROAD_GEOM_FC5', 'ADAS_ATTRIB_FC5', 'BUILDING']


def xyz(lat, lng, z):
    """Web Mercator slippy tile (Vector Tile API v2 'mc' projection)."""
    n = 2 ** z
    x = int((lng + 180.0) / 360.0 * n)
    r = math.radians(lat)
    y = int((1.0 - math.asinh(math.tan(r)) / math.pi) / 2.0 * n)
    return x, y


def here_tile(lat, lng, level):
    """HERE Map Attributes tile id: tileY * 2 * 2^level + tileX, tile size 180/2^level degrees."""
    size = 180.0 / (2 ** level)
    tx = int((lng + 180.0) / size)
    ty = int((lat + 90.0) / size)
    return ty * 2 * (2 ** level) + tx


def nine(lat, lng, z=17):
    x, y = xyz(lat, lng, z)
    return [(z, x + dx, y + dy) for dy in (-1, 0, 1) for dx in (-1, 0, 1)]


def plan():
    """Ordered list of (tag, url, params). Kept small; total must stay <= CAP with retry reserve."""
    reqs = [('vt-info', 'https://vector.hereapi.com/v2/info', [])]
    for site in ('landmark81', 'vutongphan'):
        for z, x, y in nine(*SITES[site]):
            reqs.append((f'vt-core-{site}-{z}-{x}-{y}', f'https://vector.hereapi.com/v2/vectortiles/core/mc/{z}/{x}/{y}/omv', []))
    z = 17; x, y = xyz(*SITES['landmark81'], z)
    reqs.append((f'vt-core-adv-landmark81-{z}-{x}-{y}', f'https://vector.hereapi.com/v2/vectortiles/core/mc/{z}/{x}/{y}/omv',
                 [('content', 'advanced_roads')]))
    x, y = xyz(*SITES['q1_hem'], z)
    reqs.append((f'vt-core-q1_hem-{z}-{x}-{y}', f'https://vector.hereapi.com/v2/vectortiles/core/mc/{z}/{x}/{y}/omv', []))
    reqs.append(('ma-layers-list', 'https://smap.hereapi.com/v8/maps/layers/list.html', []))
    for layer in MA_DOC_LAYERS:
        reqs.append((f'ma-doc-{layer}', 'https://smap.hereapi.com/v8/maps/layers/doc.html', [('layer', layer)]))
    for site in SITES:
        lat, lng = SITES[site]
        for fc in range(1, 6):
            lvl = fc + 8
            layers = [l for l in MA_LAYERS if l.endswith(f'FC{fc}')]
            reqs.append((f'ma-{site}-fc{fc}', 'https://smap.hereapi.com/v8/maps/attributes',
                         [('layers', ','.join(layers)), ('in', f'tile:{here_tile(lat, lng, lvl)}')]))
        reqs.append((f'ma-{site}-building', 'https://smap.hereapi.com/v8/maps/attributes',
                     [('layers', 'BUILDING'), ('in', f'tile:{here_tile(lat, lng, 12)}')]))
    reqs.append(('route-nhc-vtp', 'https://router.hereapi.com/v8/routes',
                 [('transportMode', 'car'), ('origin', ROUTE[0]), ('destination', ROUTE[1]),
                  ('return', 'polyline,summary'), ('spans', 'segmentId,segmentRef,streetAttributes,functionalClass,length')]))
    return reqs


def redact(s):
    return re.sub(r'(?i)(api_?key=)[^&\s]+', r'\1<REDACTED>', s)


def key():
    src = open(os.path.join('www', 'here.local.js'), encoding='utf8').read()
    return re.search(r"HERE_API_KEY\s*=\s*['\"]([A-Za-z0-9_-]+)", src).group(1)


def load_budget():
    try:
        return json.load(open(BUDGET, encoding='utf8'))
    except FileNotFoundError:
        return {'used': 0, 'log': []}


def run(billing_ok):
    if os.environ.get('EVCARHUD_HERE_AUDIT_OK') != '1' or not billing_ok or not os.path.isfile(billing_ok):
        sys.exit('BLOCKED: live mode needs --billing-ok <owner file> and EVCARHUD_HERE_AUDIT_OK=1 (see docs/HERE_DATA_AUDIT_ISSUE9.md §7)')
    os.makedirs(os.path.join(OUT, 'raw'), exist_ok=True)
    b = load_budget()
    k = key()
    for tag, url, params in plan():
        if any(e['tag'] == tag and e['status'] == 200 for e in b['log']):
            continue
        if b['used'] >= CAP:
            print('STOP: request cap reached'); break
        b['used'] += 1
        q = list(params) + [('apikey' if 'vector.' in url else 'apiKey', k)]
        full = url + '?' + urllib.parse.urlencode(q)
        entry = {'tag': tag, 'url': redact(full), 't': time.strftime('%Y-%m-%dT%H:%M:%S')}
        try:
            with urllib.request.urlopen(full, timeout=30) as r:
                body = r.read()
                entry.update(status=r.status, bytes=len(body), ctype=r.headers.get('Content-Type'),
                             cache=r.headers.get('Cache-Control'))
                ext = 'omv' if url.endswith('/omv') else ('html' if url.endswith('.html') else 'json')
                open(os.path.join(OUT, 'raw', f'{tag}.{ext}'), 'wb').write(body)
        except urllib.error.HTTPError as e:
            entry.update(status=e.code, error=redact(e.read()[:300].decode('utf8', 'replace')))
        except Exception as e:  # network error: count it, never retry automatically
            entry.update(status=-1, error=redact(str(e))[:300])
        b['log'].append(entry)
        json.dump(b, open(BUDGET, 'w', encoding='utf8'), ensure_ascii=False, indent=1)
        print(entry['status'], tag, entry.get('bytes', ''))
        if entry['status'] in (401, 403, 429, 503):
            print('STOP: auth/quota status, no retry'); break


def selftest():
    # Docs example: tile 72503709 is level 13 -> x=4509, y=4425 (Panama area).
    lvl = 13
    t = 72503709
    ty, tx = divmod(t, 2 * 2 ** lvl)
    size = 180.0 / 2 ** lvl
    assert here_tile(ty * size - 90 + size / 2, tx * size - 180 + size / 2, lvl) == t
    assert xyz(0.0, 0.0, 1) == (1, 1)
    assert len(nine(*SITES['landmark81'])) == 9
    n = len(plan())
    assert n <= 60, n   # leaves >= 40 of the 100 cap for retries/follow-ups
    assert redact('https://x/y?a=1&apiKey=SECRET&b=2') == 'https://x/y?a=1&apiKey=<REDACTED>&b=2'
    assert redact('https://x/y?apikey=SECRET') == 'https://x/y?apikey=<REDACTED>'
    print('selftest PASS, planned requests:', n)


if __name__ == '__main__':
    cmd = sys.argv[1] if len(sys.argv) > 1 else 'plan'
    if cmd == 'selftest':
        selftest()
    elif cmd == 'run' and '--live' in sys.argv:
        i = sys.argv.index('--billing-ok') + 1 if '--billing-ok' in sys.argv else None
        run(sys.argv[i] if i and i < len(sys.argv) else None)
    else:
        reqs = plan()
        for tag, url, params in reqs:
            print(f'{tag:44s} {url} {urllib.parse.urlencode(params)}')
        print(f'DRY RUN: {len(reqs)} planned requests, cap {CAP}, budget used {load_budget()["used"]}. No network call made.')
