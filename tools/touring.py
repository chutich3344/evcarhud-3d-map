"""Generate the EVCarHUD touring crossover. Coordinates in metres, Z up and Y forward."""
from math import cos, sin, pi, sqrt
from pathlib import Path
import struct, zlib, sys, tempfile

out = Path(__file__).resolve().parents[1]/'android/pure/src/main/assets'
# --lod writes only the reduced mesh for the standalone Filament experiment.
lod = '--lod' in sys.argv
if lod:
    temp = tempfile.TemporaryDirectory()
    out = Path(temp.name)
# Matte rubber, gunmetal, rim, cool pearl paint, solar glass, DRLs and brake lights.
colors = '101621 273444 8495ab ced9e3 e9f1f8 ffffff 0a1725 142c43 365774 7599b2 b00b24 ff1a38 ff7964 ffc131 f8faff 0dd0dd 45536a b6c5d6 070d12'.split()
faces = []
def face(a,b,c,m):
    u=[x-y for x,y in zip(b,a)]
    v=[x-y for x,y in zip(c,a)]
    n=[u[(i+1)%3]*v[(i+2)%3]-u[(i+2)%3]*v[(i+1)%3] for i in range(3)]
    length=sqrt(sum(x*x for x in n))
    if length<.000001:return
    n=tuple(x/length for x in n)
    if m==4:
        light=n[2]*.7-n[0]*.22-n[1]*.44
        m=5 if light>.65 else 4 if light>.28 else 3 if light>-.1 else 17
    faces.append((a,b,c,n,m))
def quad(a,b,c,d,m):
    face(a,b,c,m);face(a,c,d,m)
def link(a,b,m):
    for i in range(len(a)):
        j=(i+1)%len(a)
        quad(a[i],a[j],b[j],b[i],m)
def ring(w,back,front,z,corner):
    pts=[]
    for x,y,deg in [(w-corner,front-corner,0),(-w+corner,front-corner,90),(-w+corner,back+corner,180),(w-corner,back+corner,270)]:
        segments=1 if lod else 3
        for j in range(segments+1):
            t=(deg+j*90/segments)*pi/180
            pts.append((x+corner*cos(t),y+corner*sin(t),z))
    return pts
def solid(levels,mats):
    a=ring(*levels[0])
    for level,m in zip(levels[1:],mats):
        b=ring(*level);link(a,b,m);a=b
    for j in range(1,len(a)-1):face(a[0],a[j],a[j+1],mats[-1])
def box(x,y,z,w,d,h,m):
    rings=[[(x+w*i/2,y+d*j/2,z+h*k/2) for i,j in [(-1,-1),(1,-1),(1,1),(-1,1)]] for k in [-1,1]]
    link(*rings,m);quad(*rings[1],m);quad(*reversed(rings[0]),m)
def lens(x0,x1,z0,z1,h,y,m):
    quad((x0,y,z0),(x1,y,z1),(x1,y,z1+h),(x0,y,z0+h),m)
# Contoured beltline, front and rear overhangs.
solid([(.86,-2.19,2.13,.28,.24),(.98,-2.35,2.30,.42,.25),
       (.99,-2.37,2.36,.55,.22),(.99,-2.38,2.37,.59,.24),
       (1.01,-2.36,2.36,.75,.22),(1,-2.32,2.32,1.00,.20),
       (.98,-2.29,2.25,1.12,.22),(.94,-2.20,2.16,1.19,.22)],
      [0,1,2,4,4,4,4])
# Inclined glazing and stepped roof. The rear window slopes towards the spoiler.
solid([(.944,-2.20,1.37,1.18,.20),(.94,-2.18,1.33,1.22,.20),
       (.85,-1.98,.89,1.48,.19),(.804,-1.82,.64,1.65,.17),
       (.798,-1.79,.61,1.70,.18),(.765,-1.75,.54,1.766,.22),
       (.63,-1.63,.46,1.79,.27)], [0,6,7,0,4,4])
solid([(.644,-1.51,.414,1.789,.16),(.612,-1.49,.39,1.80,.15)], [7])
box(0,-.58,1.805,1.22,.05,.012,1)
# Spoiler with centre high-mounted stop light, antenna and tailgate.
box(0,-1.893,1.685,1.63,.30,.067,5)
box(0,-2.039,1.65,1.54,.034,.04,1)
box(0,-2.064,1.662,.76,.018,.035,11)
box(0,-1.637,1.83,.074,.21,.09,3)
box(0,-2.018,1.426,.82,.041,.023,8)
box(0,-2.293,1.131,1.59,.050,.085,0)
box(0,-2.333,1.109,1.62,.036,.056,11)
box(0,-2.357,1.126,1.49,.014,.014,12)
box(0,-2.335,1.014,.25,.023,.044,1)
box(0,-2.370,.795,.55,.032,.194,1)
box(0,-2.392,.793,.487,.023,.136,14)
box(0,-2.409,.808,.24,.008,.038,16)
box(0,-2.382,.449,1.27,.06,.104,16)
for s in [-1,1]:
    # Inset rear LED hooks and lower reflectors.
    lens(.56*s,.89*s,1.06,1.09,.106,-2.345,10)
    lens(.54*s,.88*s,1.102,1.13,.052,-2.367,12)
    lens(.67*s,.89*s,.905,1.1,.066,-2.365,11)
    box(.718*s,-2.382,.511,.288,.027,.043,11)
    box(.54*s,-2.419,.427,.21,.02,.032,0)
    box(.716*s,-.565,1.792,.047,2.18,.036,2)
    box(.711*s,-.56,1.816,.04,2.11,.018,5)
    # Raked pillars, bright window sill, mirrors, door cuts, flush handles.
    for a,b,w in [(-2.03,-1.65,.135),(-1.12,-1.16,.071),(-.12,-.19,.11),(1.22,.54,.105)]:
        quad((.95*s,a,1.20),(.95*s,a+w,1.20),(.82*s,b+w,1.68),(.82*s,b,1.68),0 if w<.13 else 3)
    box(.953*s,-.35,1.20,.024,3.21,.035,17)
    box(.958*s,.842,1.25,.19,.09,.054,0)
    box(1.066*s,.834,1.30,.219,.17,.121,4)
    box(1.070*s,.746,1.295,.189,.011,.092,8)
    box(1.021*s,-.027,.504,.032,2.05,.088,0)
    box(1.036*s,-.027,.543,.012,2.05,.019,2)
    for y in [-1.11,.14]:box(1.006*s,y,1.013,.021,.237,.034,2)
    for y in [-.14,.98]:box(1.008*s,y,.87,.016,.012,.57,2)
    # LED headlights and front bumper.
    box(.603*s,2.30,1.026,.475,.070,.106,1)
    box(.611*s,2.344,1.061,.475,.017,.037,14)
    box(.75*s,2.362,.826,.138,.037,.24,0)
    for y in [-1.483,1.471]:
        def wheel(x,r,a):
            return (s*x,y+r*cos(a),.407+s*r*sin(a))
        sides=8 if lod else 20
        def circle(x,r):
            return [wheel(x,r,i*2*pi/sides) for i in range(sides)]
        if lod:
            link(circle(.87,.383),circle(1.046,.403),18)
            link(circle(1.046,.403),circle(1.067,.266),0)
            cap=circle(1.067,.266)
            for j in range(1,sides-1):face(cap[0],cap[j],cap[j+1],2)
            # Preserve the near mesh's silhouette and vertical bounds at the switch.
            for j in range(4):
                a=j*pi/4;b=(j+1)*pi/4
                quad(wheel(1.035,.418,a),wheel(1.035,.468,a),wheel(1.035,.468,b),wheel(1.035,.418,b),1)
            continue
        # Wheel arch, tire shoulder and concentric machined alloy rings.
        for x,r,x2,r2,m in [(.87,.383,1.046,.403,18),(1.046,.403,1.066,.377,0),
                            (1.066,.377,1.067,.296,0),(1.067,.296,1.069,.266,17),
                            (1.069,.266,1.073,.235,1),(1.073,.235,1.074,.018,16)]:
            link(circle(x,r),circle(x2,r2),m)
        for j in range(8):
            a=j*pi/4
            quad(wheel(1.078,.06,a-.19),wheel(1.078,.27,a+.05),wheel(1.078,.27,a+.28),wheel(1.078,.06,a+.23),17)
        cap=circle(1.080,.072)
        for j in range(1,19):face(cap[0],cap[j],cap[j+1],2)
        for j in range(12):
            a=j*pi/12;b=(j+1)*pi/12
            quad(wheel(1.035,.418,a),wheel(1.035,.468,a),wheel(1.035,.468,b),wheel(1.035,.418,b),1)
box(0,2.366,.654,1.18,.046,.158,0)
# Flat material swatches at texel centres. Each triangle owns independent UVs and normals.
def vec(prefix,p):return prefix+' '+' '.join(f'{v:.5f}' for v in p)+'\n'
with (out/'touring.obj').open('w',encoding='ascii',newline='\n') as f:
    for i,(a,b,c,n,m) in enumerate(faces):
        for p in [a,b,c]:f.write(vec('v',p))
        f.write(vec('vt',[(m+.5)/len(colors),.5])*3)
        f.write(vec('vn',n)*3)
        f.write('f '+' '.join(f'{j}/{j}/{j}' for j in range(3*i+1,3*i+4))+'\n')
def chunk(t,b):return struct.pack('>I',len(b))+t+b+struct.pack('>I',zlib.crc32(t+b))
row=b'\0'+b''.join(bytes.fromhex(c)*12 for c in colors)
(out/'touring.png').write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',12*len(colors),12,8,2,0,0,0))+chunk(b'IDAT',zlib.compress(row*12))+chunk(b'IEND',b''))
print('triangles',len(faces))
if lod:
    import obj2glb
    dest=Path(__file__).resolve().parents[1]/'android/fila/src/main/assets/touring_far.glb'
    obj2glb.main(out/'touring.obj', out/'touring.png', dest)
    temp.cleanup()
