"""R27 destination pin for HERE MapMarker3D. Metres, Z up, tip on the ground at the origin.

Same flat-swatch OBJ/PNG format as touring.py. Light is baked into swatches because HERE
shades MapMarker3D flatly. The marker is drawn without depth test, so triangles are emitted
back to front: ground ring, stem, then head. The white top cap reads as a pin from straight above (2D view),
the cone + head read as a pin in the 3D follow view, and the ground ring marks the spot.
"""
from math import cos, sin, pi, sqrt
from pathlib import Path
import struct, zlib

out = Path(__file__).resolve().parents[1]/'android/pure/src/main/assets'
# 0-2 red dark/mid/light, 3-4 white shade/light, 5 ring red, 6 ring core dark
colors = 'a3122f e8304f ff6a82 d9dee6 ffffff ff3b5c 4a0a18'.split()
faces = []
LIGHT = (-.35, -.45, .82)

def tri(a, b, c, center, base):
    u = [x-y for x, y in zip(b, a)]; v = [x-y for x, y in zip(c, a)]
    n = [u[1]*v[2]-u[2]*v[1], u[2]*v[0]-u[0]*v[2], u[0]*v[1]-u[1]*v[0]]
    l = sqrt(sum(x*x for x in n))
    if l < 1e-9: return
    n = [x/l for x in n]
    mid = [(a[i]+b[i]+c[i])/3-center[i] for i in range(3)]
    if sum(n[i]*mid[i] for i in range(3)) < 0:
        b, c = c, b; n = [-x for x in n]
    m = base
    if base in (0, 3):  # shaded families: red 0..2, white 3..4
        k = sum(n[i]*LIGHT[i] for i in range(3))
        m = (2 if k > .45 else 1 if k > -.1 else 0) if base == 0 else (4 if k > 0 else 3)
    faces.append((a, b, c, n, m))

SEG = 24
def ringpts(r, z): return [(r*cos(2*pi*i/SEG), r*sin(2*pi*i/SEG), z) for i in range(SEG)]

# Ground ring (annulus) and dark core, both facing up, just above the road.
o, n_, core = ringpts(.42, .006), ringpts(.31, .006), ringpts(.31, .004)
for i in range(SEG):
    k = (i+1) % SEG
    tri(n_[i], o[i], o[k], (0, 0, -1), 5); tri(n_[i], o[k], n_[k], (0, 0, -1), 5)
    tri((0, 0, .004), core[i], core[k], (0, 0, -1), 6)

# Stem: cone from the ground tip up into the head.
top = ringpts(.15, .62)
for i in range(SEG):
    k = (i+1) % SEG
    tri((0, 0, .0), top[i], top[k], (0, 0, .45), 0)
# Head: UV sphere, white polar cap.
cz, R = .72, .25
rows = 10
for j in range(rows):
    t0, t1 = pi*j/rows, pi*(j+1)/rows
    a = [(R*sin(t0)*cos(2*pi*i/SEG), R*sin(t0)*sin(2*pi*i/SEG), cz+R*cos(t0)) for i in range(SEG)]
    b = [(R*sin(t1)*cos(2*pi*i/SEG), R*sin(t1)*sin(2*pi*i/SEG), cz+R*cos(t1)) for i in range(SEG)]
    base = 3 if j < 3 else 0
    for i in range(SEG):
        k = (i+1) % SEG
        tri(a[i], b[i], b[k], (0, 0, cz), base); tri(a[i], b[k], a[k], (0, 0, cz), base)
def vec(prefix, p): return prefix+' '+' '.join(f'{v:.5f}' for v in p)+'\n'
with (out/'dest_pin.obj').open('w', encoding='ascii', newline='\n') as f:
    for i, (a, b, c, n, m) in enumerate(faces):
        for p in [a, b, c]: f.write(vec('v', p))
        f.write(vec('vt', [(m+.5)/len(colors), .5])*3)
        f.write(vec('vn', n)*3)
        f.write('f '+' '.join(f'{j}/{j}/{j}' for j in range(3*i+1, 3*i+4))+'\n')
def chunk(t, b): return struct.pack('>I', len(b))+t+b+struct.pack('>I', zlib.crc32(t+b))
row = b'\0'+b''.join(bytes.fromhex(c)*12 for c in colors)
(out/'dest_pin.png').write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR', struct.pack('>IIBBBBB', 12*len(colors), 12, 8, 2, 0, 0, 0))
                                 + chunk(b'IDAT', zlib.compress(row*12))+chunk(b'IEND', b''))
print('triangles', len(faces))
