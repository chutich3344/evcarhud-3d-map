"""R23 routing audit: queries HERE Routing v8 / Geocoding with the local REST key (never printed).
Usage: python tools/route_audit.py route <lat,lng> <lat,lng> [via lat,lng] [--json out]
       python tools/route_audit.py street <lat,lng>   # reverse geocode
Read-only diagnostics; results are not cached into the app or mixed into map data."""
import re, json, sys, urllib.request, urllib.parse, math

def key():
    return re.search(r"HERE_API_KEY\s*=\s*['\"]([A-Za-z0-9_-]+)", open('www/here.local.js', encoding='utf8').read()).group(1)

def get(url, params):
    params = list(params) + [('apiKey', key())]
    return json.load(urllib.request.urlopen(url + '?' + urllib.parse.urlencode(params), timeout=30))

TABLE = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
def decode(s):
    """HERE flexible polyline -> [(lat,lng)]"""
    vals, v, shift = [], 0, 0
    for ch in s:
        d = TABLE.index(ch)
        v |= (d & 0x1f) << shift
        if d & 0x20: shift += 5
        else:
            vals.append(v); v = 0; shift = 0
    def sv(u): return ~(u >> 1) if u & 1 else u >> 1
    prec = vals[1] & 15; third = (vals[1] >> 4) & 7
    k = 10 ** prec; dim = 3 if third else 2
    out, acc = [], [0] * dim
    rest = vals[2:]
    for i in range(0, len(rest), dim):
        for j in range(dim): acc[j] += sv(rest[i + j])
        out.append((acc[0] / k, acc[1] / k))
    return out

def route(o, d, via=None, departure=None, alternatives=2, avoid=None):
    p = [('transportMode', 'car'), ('origin', o), ('destination', d),
         ('return', 'summary,polyline'), ('spans', 'names,length,streetAttributes,functionalClass'),
         ('alternatives', alternatives), ('lang', 'vi-VN')]
    if via: p.append(('via', via))
    if departure: p.append(('departureTime', departure))
    if avoid: p.append(('avoid[features]', avoid))
    return get('https://router.hereapi.com/v8/routes', p)

def legs(rt):
    """[(name, meters, attrs, fc, [points])] merged by name"""
    out = []
    for s in rt['sections']:
        pts = decode(s['polyline'])
        sp = s.get('spans', [])
        for i, x in enumerate(sp):
            a = x['offset']; b = sp[i + 1]['offset'] if i + 1 < len(sp) else len(pts) - 1
            n = (x.get('names') or [{'value': '(không tên)'}])[0]['value']
            attrs = ','.join(x.get('streetAttributes', []))
            if out and out[-1][0] == n:
                out[-1][1] += x.get('length', 0); out[-1][4].extend(pts[a + 1:b + 1])
            else:
                out.append([n, x.get('length', 0), attrs, x.get('functionalClass'), pts[a:b + 1]])
    return out

def summary(r):
    lines = []
    for i, rt in enumerate(r.get('routes', [])):
        L = sum(s['summary']['length'] for s in rt['sections']); T = sum(s['summary']['duration'] for s in rt['sections'])
        B = sum(s['summary'].get('baseDuration', 0) for s in rt['sections'])
        lines.append(f"#{i} {L} m, {T/60:.1f} phút (không kẹt {B/60:.1f}): " + ' → '.join(f"{n} {m}m" for n, m, *_ in legs(rt)))
        for s in rt['sections']:
            for n in s.get('notices', []): lines.append('  notice ' + json.dumps(n, ensure_ascii=False))
    return lines

def street(p):
    r = get('https://revgeocode.search.hereapi.com/v1/revgeocode', [('at', p), ('lang', 'vi-VN'), ('limit', 1)])
    it = r['items'][0] if r.get('items') else {}
    return it.get('address', {}).get('street', '?'), it.get('distance')

if __name__ == '__main__':
    a = sys.argv[1:]
    if a[0] == 'route':
        via = a[3] if len(a) > 3 and not a[3].startswith('--') else None
        for dep in (None, 'any'):
            print('departureTime=' + (dep or 'now (traffic)'))
            for l in summary(route(a[1], a[2], via, dep)): print('  ' + l)
    elif a[0] == 'street':
        print(street(a[1]))
