"""R16: convert the bundled touring.obj (Z up, Y forward, palette UVs) to a PBR glTF binary.

Palette indices come from tools/touring.py. Baked paint shades (3, 4, 5, 17) and glass
gradient shades are merged into one physical material each, because Filament lights them.
glTF axes: X = -obj X, Y = obj Z (up), Z = obj Y (forward). Determinant +1, winding kept.
Usage: python tools/obj2glb.py <touring.obj> <touring.png> <out.glb>
"""
import json, struct, sys
from PIL import Image

def srgb(h):
    c = [int(h[i:i + 2], 16) / 255 for i in (0, 2, 4)]
    return [x / 12.92 if x <= .04045 else ((x + .055) / 1.055) ** 2.4 for x in c]

# name: (indices, base hex, metallic, roughness, emissive strength)
MATERIALS = {
    'tyre': ([0], '101621', 0, .92, 0),
    'gunmetal': ([1], '273444', .55, .42, 0),
    'rim': ([2], '8495ab', 1, .28, 0),
    'paint': ([3, 4, 5, 17], 'dfe7ef', .35, .32, 0),
    'glass': ([6, 7, 8, 9], '0b1a2a', 0, .06, 0),
    'brake': ([10, 11, 12], 'ff1a38', 0, .4, 1.4),
    'amber': ([13], 'ffc131', 0, .4, 1.2),
    'head': ([14], 'f8faff', 0, .2, .8),
    'drl': ([15], '0dd0dd', 0, .3, 1.2),
    'trim': ([16, 18], '2a3342', .2, .6, 0),
}

def main(obj, png, out):
    pal = Image.open(png).convert('RGB')
    width = pal.size[0]
    count = width // 12
    index_of = {i: name for name, (ids, *_) in MATERIALS.items() for i in ids}
    groups = {name: [] for name in MATERIALS}
    v, uv = [], 0.0
    for line in open(obj, encoding='utf8'):
        if line.startswith('v '):
            x, y, z = map(float, line.split()[1:4])
            v.append((-x, z, y))
        elif line.startswith('vt '):
            uv = float(line.split()[1])
        elif line.startswith('f '):
            if len(v) >= 3:
                tri = v[-3:]
                groups[index_of.get(min(int(uv * count), count - 1), 'trim')].append(tri)
    blob = bytearray(); views, accessors, mats, prims = [], [], [], []
    lo = [min(p[i] for g in groups.values() for t in g for p in t) for i in range(3)]
    hi = [max(p[i] for g in groups.values() for t in g for p in t) for i in range(3)]
    for name, tris in groups.items():
        if not tris:
            continue
        pos, nor = [], []
        for a, b, c in tris:
            u = [b[i] - a[i] for i in range(3)]; w = [c[i] - a[i] for i in range(3)]
            n = [u[1] * w[2] - u[2] * w[1], u[2] * w[0] - u[0] * w[2], u[0] * w[1] - u[1] * w[0]]
            l = sum(x * x for x in n) ** .5 or 1
            n = [x / l for x in n]
            for p in (a, b, c):
                pos += p; nor += n
        acc = []
        for data, kind in ((pos, 'POSITION'), (nor, 'NORMAL')):
            off = len(blob); blob += struct.pack('<%df' % len(data), *data)
            views.append({'buffer': 0, 'byteOffset': off, 'byteLength': len(data) * 4, 'target': 34962})
            a = {'bufferView': len(views) - 1, 'componentType': 5126, 'count': len(data) // 3, 'type': 'VEC3'}
            if kind == 'POSITION':
                a['min'] = [min(data[i::3]) for i in range(3)]; a['max'] = [max(data[i::3]) for i in range(3)]
            accessors.append(a); acc.append(len(accessors) - 1)
        ids, base, metal, rough, glow = MATERIALS[name]
        m = {'name': name, 'doubleSided': True,
             'pbrMetallicRoughness': {'baseColorFactor': srgb(base) + [1], 'metallicFactor': metal, 'roughnessFactor': rough}}
        if glow:
            m['emissiveFactor'] = srgb(base)
            m['extensions'] = {'KHR_materials_emissive_strength': {'emissiveStrength': glow}}
        mats.append(m)
        prims.append({'attributes': {'POSITION': acc[0], 'NORMAL': acc[1]}, 'material': len(mats) - 1})
    gltf = {'asset': {'version': '2.0', 'generator': 'EVCarHUD obj2glb R16'},
            'extensionsUsed': ['KHR_materials_emissive_strength'],
            'scene': 0, 'scenes': [{'nodes': [0]}], 'nodes': [{'mesh': 0, 'name': 'touring'}],
            'meshes': [{'primitives': prims}], 'materials': mats, 'accessors': accessors,
            'bufferViews': views, 'buffers': [{'byteLength': len(blob)}]}
    js = json.dumps(gltf, separators=(',', ':')).encode()
    js += b' ' * (-len(js) % 4); blob += b'\0' * (-len(blob) % 4)
    total = 12 + 8 + len(js) + 8 + len(blob)
    with open(out, 'wb') as f:
        f.write(struct.pack('<III', 0x46546C67, 2, total))
        f.write(struct.pack('<II', len(js), 0x4E4F534A)); f.write(js)
        f.write(struct.pack('<II', len(blob), 0x004E4942)); f.write(blob)
    print(out, total, 'bytes', {k: len(t) for k, t in groups.items()}, 'bounds', lo, hi)

if __name__ == '__main__':
    main(*sys.argv[1:4])
