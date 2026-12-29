'''Bake the south-facing machines. Run manually with Python 3, no art dependencies.
Coordinates use 16 pixels/block. The placed model splits at the worktop, the
inventory model uses the same geometry plus the Orrery's moving assembly.
'''
import json
from itertools import product
import math
from pathlib import Path
from random import Random
from struct import pack
from zlib import compress, crc32

ROOT = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/luminancy'
TILES = ROOT / 'textures/block/workshop/machines'
TILES.mkdir(exist_ok=True, parents=True)
SIDES = ('north', 'south', 'west', 'east', 'up', 'down')
rng = Random(71)


def write(path, obj):
    path.write_text(json.dumps(obj, indent=2) + '\n', encoding='utf8')


def faces_overlap(a, b):
    # In the common plane, two rectangles can be separated along either one's
    # local axes. Meeting at an edge is intentional, sharing any area is not.
    for rect in (a,b):
        for i in (1,2):
            axis=tuple(q-p for p,q in zip(rect[0],rect[i]))
            u=[sum(x*y for x,y in zip(v,axis)) for v in a]
            v=[sum(x*y for x,y in zip(v,axis)) for v in b]
            if min(max(u),max(v))-max(min(u),min(v)) <= 1e-7:
                return False
    return True


def png(name, size, pixel, frames=1):
    def chunk(tag, data):
        return pack('>I', len(data)) + tag + data + pack('>I', crc32(tag + data))

    header = pack('>2I5B', size, size * frames, 8, 6, 0, 0, 0)
    pixels = bytearray()
    for y in range(size * frames):
        pixels.append(0)
        for x in range(size):
            value = pixel(x, y)
            pixels.extend(value if isinstance(value, tuple) else (*bytes.fromhex(value), 255))
    (TILES / (name + '.png')).write_bytes(
        b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', header) + chunk(b'IDAT', compress(pixels, 9)) + chunk(b'IEND', b''))
    if frames > 1:
        write(TILES / (name + '.png.mcmeta'), {'animation': {'frametime': 2, 'interpolate': True}})


def tint(color, k, alpha=255):
    return (*[min(255, round(v*k)) for v in bytes.fromhex(color)], alpha)


def grain(name, color, vertical=False, seam=0):
    rows = [rng.uniform(.85, 1.13) for _ in range(32)]
    def pixel(x, y):
        if vertical:
            x, y = y, x
        if seam and y % seam == 0:
            return tint(color, .57)
        shade = 1.18 if seam and y % seam == 1 else 1
        return tint(color, shade*(rows[y]+.09*math.sin(x*.55+y*3)+rng.uniform(-.055, .055)))
    png(name, 32, pixel)


def metal(name, color):
    def pixel(x, y):
        k = (.63 if y == 15 else 1.55 if y == 0 else 1.18 if y < 4 else .87 if y > 11 else 1)
        return tint(color, k*(1.19 if x in (2, 3, 12) else .8 if x in (0, 15) else 1)*rng.uniform(.94, 1.06))
    png(name, 16, pixel)


def dial(x, y):
    x, y = x-31.5, y-31.5
    r = math.hypot(x, y)
    if r > 32:
        return (0, 0, 0, 0)
    a = math.atan2(y, x)
    if r > 29.8 or r < 5 or (r > 24 and abs(math.sin(a*16)) < .4):
        return 'e99b59' if x+y < 4 else 'b56034'
    if abs(math.sin(a*4)) < .08 and r > 8:
        return '795044'
    return tint('292638', rng.uniform(.79, 1.15))


def ember(x, y):
    frame, v = divmod(y, 16)
    phase = frame*math.tau/48
    vein = math.cos(x*1.74+v)*.11+math.sin(v*1.62-x*.63)*.15
    heat = (.59+.16*math.sin(phase)+vein+.09*math.sin(phase*7+x+v)
            + .065*math.cos(phase*13+x*4-v) - .2*((x-7.5)**2+(v-7.5)**2)/110)
    return ['781a0b','a4290a','d5430d','ef5c10','ff8318','ffac26','ffdc56','fff5a2'][max(0,min(7,int(heat*8)))]


def textures():
    grain('walnut', '57311d')
    grain('post', '452519', True)
    grain('recess', '372015', True, 8)
    grain('planks', '57321f', False, 8)
    grain('carving', '895032')
    grain('shadow', '21120f')
    grain('worktop', '935932', False, 8)
    grain('tile', 'ad683d')
    grain('tool', '9b5b26', True)
    for mat, color in dict(steel='3b3a49', iron='aba8a6', copper='be6a40', brass='e0a048',
                           patina='965035', cauldron='46414b', stone='37323b', mortar='787379',
                           teal='13cbb2', violet='933ee0', amber='efa518', ruby='ed272b', orange='ff7925',
                           yellow='ffd42a', green='48dc56', blue='3390ee', crystal='c579ff').items():
        metal(mat, color)
    png('velvet',32,lambda x,y:tint('5c2069',(.58 if min(x,y,31-x,31-y)<2 else 1)
                                   *rng.uniform(.82,1.13)*(.93+.1*math.sin((x+y)*.6))))
    png('glass',16,lambda x,y:tint('d3f1ff',1,159 if x in (0,15) or y in (0,15) else
                                   195 if x in (2,3) and 3<y<11 else 88 if (x+y)%16<3 else 42))
    png('dial',64,dial)
    png('embers',16,ember,48)
    # Each tile is one material on the moving-parts sheet. Writing uses broken strokes.
    def details(x,y):
        tile = x//16+4*(y//16)
        x,y = x%16, y%16
        if tile==0:
            return tint('c06c3e',(.66 if y>12 else 1.45 if y<3 else 1)*rng.uniform(.93,1.08))
        if tile==1:
            return tint('ffe5af', .84 if x in (0,15) else rng.uniform(.95,1.02)) if (
                y not in (3,4,7,10,13) or x<2 or x>13 or rng.random()<.3) else '945938'
        if tile==2:
            return tint('73217d',rng.uniform(.81,1.08))
        if tile==3:
            return tint('ffb62c',1.28 if y<4 else .8 if y>11 else 1)
        if tile==4:
            return tint('ffffff',rng.uniform(.89,1))
        if tile==5:
            return tint('ffffff',.75+.16*math.sin(x*.66+y*.72)+rng.random()*.09)
        return 'ffffff'
    png('moving',64,details)


class Model:
    def __init__(self, name, particle):
        self.name = name
        self.particle = particle
        self.parts = []

    def box(self, mat, x,y,z, X,Y,Z, *, turn=None, top=None, hide=()):
        assert 0<=x<X<=16 and 0<=z<Z<=16 and 0<=y<Y<=32, (mat,x,y,z,X,Y,Z)
        assert y>=16 or Y<=16
        faces = {}
        for side in SIDES:
            if side in hide:
                continue
            tex = top if side=='up' and top else mat
            a,b,w,h = (x,z,X-x,Z-z) if side in ('up','down') else (
                (z if side in ('west','east') else x),16-(Y%16),
                (Z-z if side in ('west','east') else X-x),Y-y)
            # Planar walnut grain and hand scaled highlights on the small metal fittings.
            if tex in ('walnut','recess','post','planks','worktop','carving','shadow','tool'):
                if b+h>16.001:
                    b=0
                uv=[a,b,a+w,b+h]
            else:
                uv=[0,0,16,16]
            faces[side]={'texture':'#'+tex,'uv':[round(q,3) for q in uv]}
        e={'from':[x,y,z], 'to':[X,Y,Z], 'faces':faces}
        if turn:
            axis,angle,pivot=turn
            e['rotation']={'axis':axis,'angle':angle,'origin':pivot}
        self.parts.append((mat,e))

    def pillar(self, mat, x,y,z, w,h, **kw):
        self.box(mat,x-w/2,y,z-w/2,x+w/2,y+h,z+w/2,**kw)

    def slab(self, mat, y, Y, inset, corner_edge, *, front=None, top=None):
        # The corner guards own their entire footprint. Stop the wood at their inner
        # edges and keep its UVs in block coordinates so the grain crosses the joins.
        a,b=corner_edge,16-corner_edge
        end=16-inset if front is None else front
        self.box(mat,a,y,inset,b,Y,end,top=top)
        for x,X,join in [(inset,a,'east'),(b,16-inset,'west')]:
            self.box(mat,x,y,a,X,Y,min(b,end),top=top,hide=(join,))

    def octagon(self, mat, x,y,z, radius, height, thickness):
        # Give the diagonal sections a lip on both faces at the eight mitres.
        for side in range(8):
            a = side*math.pi/4
            u,v=x+math.sin(a)*(radius-thickness/2),z+math.cos(a)*(radius-thickness/2)
            w=radius*.41422
            d=thickness/2
            if side%4==2:
                w,d=d,w
            turn=('y',45 if side%4==1 else -45,[u,y,v]) if side%2 else None
            lip=.035 if side%2 else 0
            self.box(mat,u-w,y-lip,v-d,u+w,y+height+lip,v+d,turn=turn)

    def validate(self):
        # Check rotated corners, including items. A clipped part can show through adjacent cabinets.
        planes={}
        for material, part in self.parts:
            corners=[]
            for corner in product(*zip(part['from'],part['to'])):
                v=list(corner)
                if 'rotation' in part:
                    r=part['rotation']
                    k='xyz'.index(r['axis'])
                    i,j=(k+1)%3,(k+2)%3
                    a=math.radians(r['angle'])
                    pivot=r['origin']
                    x,y=v[i]-pivot[i],v[j]-pivot[j]
                    v[i]=pivot[i]+x*math.cos(a)-y*math.sin(a)
                    v[j]=pivot[j]+x*math.sin(a)+y*math.cos(a)
                assert 0<=v[0]<=16 and 0<=v[2]<=16 and 0<=v[1]<=32, (self.name, material, v)
                corners.append(v)
            # product() enumerates corners with x, y and z in bits 2, 1 and 0.
            # Bucket by outward normal and plane so opposite mating faces are allowed.
            for bit,sides in [(4,('west','east')),(2,('down','up')),(1,('north','south'))]:
                for side,mask in zip(sides,(0,bit)):
                    if side not in part['faces']:
                        continue
                    rect=[p for n,p in enumerate(corners) if n&bit==mask]
                    length=math.dist(corners[mask],corners[bit-mask])
                    normal=tuple((x-y)/length for x,y in zip(corners[mask],corners[bit-mask]))
                    distance=sum(x*y for x,y in zip(normal,rect[0]))
                    key=tuple(round(x,6) for x in (*normal,distance))
                    faces=planes.setdefault(key,[])
                    for other,points in faces:
                        assert not faces_overlap(rect,points), (self.name,'overlap',side,material,other,rect)
                    faces.append((material,rect))
            for face in part['faces'].values():
                assert (TILES/(face['texture'][1:]+'.png')).exists()
                assert all(0<=n<=16 for n in face['uv']), face

    def bake(self):
        prefix = 'luminancy:block/workshop/machines/'
        def model(path, parts, offset, item=False):
            base={'parent':'minecraft:block/block','textures':{'particle':prefix+self.particle}}
            if item:
                scale=.435 if self.name=='orrery' else .495
                dy=-3.3 if self.name=='orrery' else -1.75
                base['display']={}
                for key, rot, size, move in [
                    ('gui',[25,-32,0],scale,[0,dy,0]), ('ground',[0,0,0],.25,[0,2,0]),
                    ('fixed',[0,180,0],.52,[0,dy,0]), ('firstperson_righthand',[0,-28,0],.34,[0,-1.3,0]),
                    ('firstperson_lefthand',[0,28,0],.34,[0,-1.3,0]),
                    ('thirdperson_righthand',[70,45,0],.29,[0,2,0]),
                    ('thirdperson_lefthand',[70,45,0],.29,[0,2,0])]:
                    base['display'][key]={'rotation':rot,'scale':[size]*3,'translation':move}
            layers={}
            for mat, part in parts:
                layer = 'translucent' if mat=='glass' else 'cutout' if mat=='dial' else 'solid'
                e=dict(part)
                for key in ('from','to'):
                    x,y,z=part[key]
                    e[key]=[round(x,4),round(y-offset,4),round(z,4)]
                if 'rotation' in e:
                    x,y,z=e['rotation']['origin']
                    e['rotation']=dict(e['rotation'],origin=[round(x,4),round(y-offset,4),round(z,4)])
                layers.setdefault(layer,[]).append(e)
            children={}
            for layer in ('solid','cutout','translucent'):
                if layer not in layers:
                    continue
                elems=layers[layer]
                textures={f['texture'][1:] for e in elems for f in e['faces'].values()}
                child={'render_type':'minecraft:'+layer,'textures':{t:prefix+t for t in sorted(textures)},'elements':elems}
                children[layer]=child
            if len(children)==1:
                child=next(iter(children.values()))
                child['textures'].update(base['textures'])
                base.update(child)
            else:
                base.update(loader='forge:composite',children=children,item_render_order=list(children))
            # Keep generated cuboids on individual lines to make geometry changes reviewable.
            (ROOT/'models'/f'{path}.json').write_text(json.dumps(base,separators=(',',':')).replace('{"from":','\n{"from":')+'\n',encoding='utf8')
        for upper in (False,True):
            name=self.name+('_upper' if upper else '')
            model('block/'+name,[(m,e) for m,e in self.parts if (e['from'][1]>=16)==upper],16 if upper else 0)
        if self.name=='orrery':
            self.orbits()
        self.validate()
        model('item/'+self.name,self.parts,0,True)
        states={}
        for upper in ('false','true'):
            for i,face in enumerate(('south','west','north','east')):
                states[f'facing={face},upper={upper}']={'model':'luminancy:block/'+self.name+('_upper' if upper=='true' else ''),'y':90*i}
        write(ROOT/'blockstates'/(self.name+'.json'),{'variants':states})

    def orbits(self):
        # Static silhouette of the planetary mechanism for inventory and held items.
        for radius,axis in [(6.1,'z'),(5.6,'y'),(4.6,'x')]:
            for side in range(8):
                a=math.pi*side/4
                x,y,z=8,24.2,8
                u,v=radius*math.sin(a),radius*math.cos(a)
                d,w=.15,radius*.422
                # The diagonal braces wrap over both sides of the straight sections.
                depth=.18 if side%2 else .14
                if side%4==2:
                    d,w=w,d
                if axis=='y':
                    x+=u;z+=v
                    dx,dy,dz=w,depth,d
                elif axis=='z':
                    x-=u;y+=v
                    dx,dy,dz=w,d,depth
                else:
                    y+=v;z+=u
                    dx,dy,dz=depth,d,w
                turn=(axis,45 if side%4==1 else -45,[x,y,z]) if side%2 else None
                self.box('copper',x-dx,y-dy,z-dz,x+dx,y+dy,z+dz,turn=turn)
        for mat,x,y,z in [('ruby',8,30.3,8),('orange',3.7,28.5,8),('yellow',12.3,28.5,8),
                          ('green',14,24.2,8),('teal',8,24.2,13.6),('blue',2,24.2,8),('violet',8,18.1,8)]:
            self.pillar(mat,x,y-.71,z,1.42,1.42,turn=('z',45,[x,y,z]))

def artisan():
    m=Model('artisans_bench','walnut')
    b=m.box
    b('shadow',.23,.15,.23,15.77,15.9,14.75)
    for y in (0,14.6):
        b('post',0,y,0,16,y+1.4,16,top='walnut')
    for x in (0,14.65):
        for z in (0,14.65):
            b('post',x,1.4,z,x+1.35,14.6,z+1.22)
        b('walnut',x+.14,1.55,1.5,x+1.21,14.45,14.5)
    b('walnut',1.48,1.56,.12,14.52,14.43,.25)
    b('planks',1.5,1.55,14.7,14.5,14.44,14.96)
    # Top corner plates sit flush on the table. The 3x3 grid starts beyond the back rail.
    b('shadow',2.26,16,3.85,13.74,16.045,14.68)
    for i in range(3):
        for j in range(3):
            x,z=2.83+3.63*i,4.36+3.45*j
            b('tile',x,16.045,z,x+3.08,16.095,z+2.9)
    for x in (1.12,14.88):
        for z in (1.12,14.88):
            m.pillar('copper',x,16,z,1.01,.1)
            m.pillar('brass',x,16.1,z,.39,.08)
        for y in (1.8,13.2):
            b('copper',x-.5,y,15.85,x+.5,y+.91,15.97)
            b('brass',x-.18,y+.29,15.97,x+.18,y+.62,16)
    b('tool',3,11.74,14.96,13,12.98,15.36)
    for x in (5.12,10.98):
        b('steel',x-.34,11.65,15.36,x+.34,13.05,15.6)
        b('iron',x-.14,12.04,15.6,x+.14,12.4,15.81)
    b('tool',4.73,2.56,15.04,5.51,11.76,15.69)
    b('iron',3.82,8.71,15,6.96,10.38,15.93)
    b('iron',3.42,8.88,15.09,3.82,10.21,15.84)
    b('iron',3.05,9.08,15.17,3.42,10.01,15.76)
    b('tool',10.58,8,15.06,11.38,11.7,15.65)
    b('brass',10.56,7.62,15.05,11.4,8,15.69)
    b('iron',10.69,3.75,15.17,11.27,7.62,15.56)
    b('iron',10.54,3.08,15.12,11.42,3.75,15.67)
    b('post',2.55,16,.62,13.45,17.39,3.42,top='walnut')
    m.pillar('tool',4.47,17.39,2,.71,2.37)
    m.pillar('iron',4.47,19.76,2,.37,2.43)
    m.pillar('iron',4.47,22.19,2,.19,.4)
    m.pillar('glass',8,17.39,2,1.03,4.52)
    m.pillar('teal',8,17.48,2,.78,3.35)
    m.pillar('steel',8,21.91,2,1.1,.62)
    m.pillar('copper',11.5,17.39,2,1.69,.61)
    for y,w,h,dx,mat in [(18,1.06,.65,0,'violet'),(18.65,1.52,1.36,.16,'violet'),
                         (20.01,1.14,.9,.36,'crystal'),(20.91,.68,.64,.53,'crystal'),(21.55,.33,.46,.62,'crystal')]:
        m.pillar(mat,11.5+dx,y,2,w,h,turn=('y',45,[11.5+dx,y,2]))
    m.bake()


def corner(m,x,z,y,w,h,mat,stud):
    m.pillar(mat,x,y,z,w,h)
    xx=0 if x<8 else 15.84
    zz=0 if z<8 else 15.84
    mid=y+h/2
    m.box(stud,x-.3,mid-.3,zz,x+.3,mid+.3,zz+.16)
    m.box(stud,xx,mid-.3,z-.3,xx+.16,mid+.3,z+.3)


def frame(m, bottom, height, depth, arch):
    # Raised stepped arch and a thin shadow line just inside its carved edge.
    b=m.box
    for x in (2.86,12.48):
        b('carving',x,bottom+.63,depth,x+.66,height-1.46,depth+.37)
    b('carving',3.52,bottom,depth,12.48,bottom+.63,depth+.37)
    for x in (3.5,11.71):
        b('carving',x,height-1.46,depth,x+.79,height-.68,depth+.37)
    b('carving',4.29,height-.68,depth,11.71,height,depth+.37)
    if arch:
        for x in (3.52,11.91):
            b('carving',x,bottom+.63,depth,x+.57,bottom+1.16,depth+.37)


def cradle():
    m=Model('wandcrafting_cradle','planks')
    b=m.box
    m.slab('post',0,1.77,.42,2.34)
    b('planks',.75,1.77,.75,15.25,13.8,14.93)
    b('shadow',2.1,1.77,14.93,13.9,13.8,15.04)
    b('planks',3.22,2.56,15.04,12.83,12.84,15.16)
    frame(m,2.42,12.84,15.16,True)
    m.slab('walnut',13.8,16,.41,2.34)
    for x in (1.25,14.75):
        for z in (1.25,14.75):
            m.pillar('post',x,2.4,z,1.64,11.2)
            for y in (0,13.6):
                corner(m,x,z,y,2.18,2.4,'steel','iron')
    b('velvet',1.43,16,1.85,14.57,16.49,12.33)
    for z in (1.1,12.33):
        b('carving',1.43,16,z,14.57,16.78,z+.75)
    for x in (.67,14.57):
        b('carving',x,16,1.17,x+.76,16.82,13.04)
    for x in (3.2,9.92):
        m.pillar('steel',x,16.49,7.42,1.54,.52)
        m.pillar('iron',x,17.01,7.42,1.28,.19)
        m.pillar('steel',x,17.2,7.42,.61,4.58)
        b('iron',x-.14,17.21,7.72,x+.13,21.76,7.77)
        b('iron',x-.39,21.78,6.58,x+.39,22.29,8.26)
        for z in (6.4,8.02):
            b('iron',x-.35,22.26,z,x+.35,23.73,z+.42)
    x=4.1
    b('tool',x,16,14.12,x+1.59,16.48,14.66)
    b('brass',x+1.59,16,14.07,x+1.96,16.52,14.71)
    b('iron',x+1.96,16.03,14.21,x+3.48,16.37,14.57)
    b('iron',x+3.48,16.09,14.3,x+3.9,16.29,14.48)
    b('tool',10.2,16,14.12,12.27,16.48,14.66)
    b('iron',9.84,16,14.08,10.2,16.5,14.7)
    b('iron',9.32,16.06,14.22,9.84,16.4,14.56)
    b('iron',8.61,16.14,14.29,9.32,16.32,14.49)
    m.bake()


def orrery():
    m=Model('orrery','post')
    b=m.box
    m.slab('post',0,1.88,.32,2.24,top='walnut')
    b('recess',2.23,1.88,.74,13.77,14.28,11.64)
    for x in (.44,13.77):
        b('post',x,1.88,.57,x+1.79,14.28,15.38)
    for x in (.22,15.52):
        for z in (2.79,12.58):
            b('carving',x,2.84,z,x+.26,13.29,z+.69)
        for y in (2.84,12.6):
            b('carving',x,y,3.48,x+.26,y+.69,12.58)
    for x in (3.11,12.25):
        b('carving',x,2.84,.45,x+.64,13.33,.74)
    for y in (2.84,12.69):
        b('carving',3.75,y,.45,12.25,y+.64,.74)
    for x in (1.2,14.8):
        for z in (1.2,14.8):
            m.pillar('post',x,1.88,z,1.73,12.37,hide=('up','down'))
            corner(m,x,z,0,2.08,1.88,'copper','patina')
            corner(m,x,z,14.25,2.08,1.75,'copper','patina')
    m.slab('walnut',14.28,16,.3,2.24,front=11.64)
    for x in (.27,13.76):
        b('walnut',x,14.28,11.64,x+1.97,16,13.76)
    b('post',2.23,1.88,11.64,13.77,10.77,15.17)
    b('recess',2.24,10.77,11.64,13.76,15.96,12.01)
    frame(m,2.56,9.93,15.17,False)
    b('copper',7.8,4.32,15.17,8.2,8.1,15.41)
    b('copper',6.94,6.05,15.41,9.06,6.48,15.56)
    for x in (5.61,10.39):
        m.pillar('copper',x,6.05,15.4,.44,.46)
    # Same pivot as the dynamic Librum, entirely inside the front profile.
    stand=('x',45,[8,13.43,13.85])
    b('carving',2.44,12.77,11.01,13.56,13.32,15.99,turn=stand)
    b('walnut',2.41,10.87,15.04,13.59,11.51,15.97,top='carving')
    b('dial',2.45,16,.91,13.55,16.14,12.01,hide=('north','south','east','west','down'))
    m.pillar('copper',8,16.14,8,.64,1.91)
    for x in (2.42,13.58):
        m.pillar('patina',x,16,8,1.95,.94)
        m.pillar('copper',x,16.94,8,1.4,.51)
        m.pillar('copper',x,17.45,8,.7,2.31)
        m.pillar('copper',x,19.76,8,1.19,.78)
        m.pillar('patina',x,20.54,8,.88,.54)
    m.bake()

def alchemy():
    m=Model('alchemy_table','stone')
    b=m.box
    m.slab('stone',0,1.73,.42,2.8)
    b('stone',.42,1.73,.42,15.58,5,15.58)
    b('recess',.66,5,.73,15.34,13.56,11.75)
    b('shadow',2.48,5,11.75,13.52,13.56,11.93)
    for x in (1.48,14.52):
        for z in (1.48,14.52):
            m.pillar('stone',x,1.73,z,2.17,11.83,hide=('up','down'))
            corner(m,x,z,13.56,2.64,2.44,'stone','copper')
            m.pillar('stone',x,0,z,2.64,1.73)
        b('stone',x-1,5,11.75,x+1,13.56,13.5)
    m.slab('worktop',13.56,16,.4,2.8)
    b('walnut',2.53,5,11.93,13.47,5.91,15.68,top='worktop')
    b('patina',3.22,2,15.58,12.78,2.59,15.9)
    for x in (3.3,12.7):
        b('copper',x-.51,1.7,15.53,x+.51,2.91,15.98)
    for x,color in [(4.71,'teal'),(8,'violet'),(11.29,'amber')]:
        m.pillar('glass',x,5.91,13.88,2.22,2.94,hide=('up',))
        m.pillar(color,x,6.07,13.88,1.89,2.15)
        m.pillar('glass',x,8.85,13.88,1.24,1.06,hide=('down',))
        m.pillar('tool',x,9.91,13.88,1.35,.65)
    # Distillation stand with two vessels, each glass section shares only its open ends.
    b('patina',.66,16,5.74,5,16.73,8.8)
    m.pillar('copper',1.09,16.73,7.19,.58,6.12)
    m.pillar('patina',3.53,16.73,7.19,1.24,.61)
    b('copper',.61,22.14,6.84,4,22.66,7.54)
    m.pillar('glass',3.53,17.34,7.19,2.43,.57,hide=('up',))
    m.pillar('glass',3.53,17.91,7.19,3.62,2.78,hide=('up','down'))
    m.pillar('teal',3.53,17.54,7.19,2.05,.65)
    m.pillar('teal',3.53,18.19,7.19,3.21,1.08)
    for y,width in [(20.69,3),(21.1,2.25),(21.51,1.65)]:
        m.pillar('glass',3.53,y,7.19,width,.41,hide=('up','down'))
    m.pillar('glass',3.53,21.92,7.19,1.12,1.53,hide=('down','up'))
    m.pillar('copper',3.53,22.08,7.19,1.54,.63)
    b('patina',5.18,16,2,7.66,16.91,4.74)
    m.pillar('glass',6.42,16.91,3.38,1.95,2.53,hide=('up',))
    m.pillar('violet',6.42,17.05,3.38,1.61,1.47)
    # Stepped condenser. Hide mating faces in the translucent pass.
    b('glass',3.17,23.45,6.83,3.89,24.15,7.55,hide=('down','up'))
    b('glass',3.17,24.15,6.83,3.89,24.87,7.55,hide=('down','east'))
    b('glass',3.89,24.15,6.83,6.06,24.87,7.55,hide=('west','east'))
    b('glass',6.06,24.15,6.83,6.78,24.87,7.55,hide=('west','down'))
    b('glass',6.06,23.43,6.83,6.78,24.15,7.55,hide=('up','north'))
    b('glass',6.06,23.43,4.84,6.78,24.15,6.83,hide=('south',))
    b('glass',6.06,22.71,3.74,6.78,23.43,5.56,hide=('up','north'))
    b('glass',6.06,22.71,3.02,6.78,23.43,3.74,hide=('south','down'))
    b('glass',6.06,19.44,3.02,6.78,22.71,3.74,hide=('up','down'))
    # Open iron pot. The liquid surface, flame and bubbles use the same center as these rings.
    x,z=10.96,7.25
    for dx,dz in [(-1.82,1.49),(1.82,1.49),(-1.82,-1.49),(1.82,-1.49)]:
        m.pillar('copper',x+dx,16,z+dz,.72,2.23,turn=('z',22.5 if dx>0 else -22.5,[x+dx,17.08,z+dz]))
    m.pillar('steel',x,16,z,1.91,.27)
    m.pillar('cauldron',x,18.04,z,4.13,.55)
    for y,r,h,t in [(18,2.17,.62,.56),(18.62,2.53,.63,.76),(19.25,2.77,1.42,.64),
                    (20.67,2.56,.9,.46),(21.57,2.8,.55,.61)]:
        m.octagon('cauldron',x,y,z,r,h,t)
    # Stone mortar with a leaning pestle.
    m.pillar('stone',13.01,16,13.25,2.39,.47)
    m.octagon('mortar',13.01,16.47,13.25,1.57,1.26,.53)
    m.pillar('mortar',13.41,16.62,13.25,.67,2.74,turn=('z',-22.5,[13.41,17.81,13.25]))
    m.bake()


if __name__=='__main__':
    textures()
    artisan()
    alchemy()
    cradle()
    orrery()
