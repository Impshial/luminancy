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
            if tex in ('walnut','recess','post','planks','worktop','carving','shadow','tool','tile'):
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

    def bake(self, right=None):
        prefix = 'luminancy:block/workshop/machines/'
        def model(path, parts, offset, item=False):
            base={'parent':'minecraft:block/block','textures':{'particle':prefix+self.particle}}
            if item:
                scale=.373 if right else .495
                dy=-2.3 if self.name=='orrery' else -1.75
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
        states={}
        combined=[]
        for half, desk in enumerate([self,right] if right else [self]):
            for upper in (False,True):
                name=self.name+('_right' if half else '')+('_upper' if upper else '')
                model('block/'+name,[(m,e) for m,e in desk.parts if (e['from'][1]>=16)==upper],16 if upper else 0)
                for i,face in enumerate(('south','west','north','east')):
                    side=',right='+str(bool(half)).lower() if right else ''
                    states[f'facing={face}{side},upper={str(upper).lower()}']={'model':'luminancy:block/'+name,'y':90*i}
            if self.name=='orrery' and not half:
                self.orbits()
            desk.validate()
            dx=(8 if half else -8) if right else 0
            for mat,part in desk.parts:
                e=dict(part)
                for key in ('from','to'):
                    x,y,z=part[key]
                    e[key]=[x+dx,y,z]
                if 'rotation' in part:
                    x,y,z=part['rotation']['origin']
                    e['rotation']=dict(part['rotation'],origin=[x+dx,y,z])
                combined.append((mat,e))
        model('item/'+self.name,combined,0,True)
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


def desk(name):
    stone=name=='alchemy_table'
    pair=[Model(name,'stone' if stone else 'walnut') for _ in range(2)]
    for side,m in enumerate(pair):
        b=m.box
        x=14 if side else 0
        b('post',0,0,.35,16,1.25,15.65)
        b('carving',0,1.25,.5,16,1.65,15.5)
        b('planks',0,1.65,.65,16,13.6,2)
        if name=='wand_crafter' and not side:
            # Recess just the fabric. Both exposed ends meet the front of the desk.
            b('walnut',0,14,0,1,16,16,hide=('east',))
            b('walnut',1,14,0,15,16,15.73,hide=('east','west','south'))
            b('walnut',15,14,0,16,16,16,hide=('west','east'))
        elif name=='wand_crafter':
            b('walnut',0,14,0,16,16,16,hide=('west',))
            # Mirror the grain across the two block models at the center join.
            for face in ('up','down','north','south'):
                uv=m.parts[-1][1]['faces'][face]['uv']
                uv[0],uv[2]=uv[2],uv[0]
        else:
            b('stone' if stone else 'walnut',0,14,0,16,16,16)
        b('patina' if stone else 'brass',0,13.6,.3,16,14,15.7)
        for z in (2,13.7):
            b('post',x,1.65,z,x+2,13.6,z+1.9)
            b('copper',x,12.5,z-.16,x+2,13.35,z+2.06,hide=('west','east'))
            b('brass',x+.7,12.62,z+2.06,x+1.3,13.22,z+2.23)
        if stone or name=='orrery' and side:
            b('planks',0 if side else 2,1.65,2,14 if side else 16,2.3,13.68)
            b('post',x,2.3,2.1,x+2,13.59,13.68,hide=('west','east'))
            if stone and not side:
                for col,i in zip(('teal','violet','amber'),(4,8,12)):
                    m.pillar('glass',i,2.3,10,2.8,4.7,hide=('up',))
                    m.pillar(col,i,2.6,10,2.4,3.6)
                    m.pillar('tool',i,7,10,1.8,1)
            else:
                for i,col in enumerate(('violet','teal','ruby','tool','green','blue')):
                    a=.8+i*2.05
                    h=10+(i*7)%3
                    b(col,a,2.3,5,a+1.93,h,13)
                    for y in (3,h-1):
                        b('brass',a,y,13,a+1.93,y+.38,13.15)
        elif name=='orrery':
            b('recess',2,1.65,2,15.9,13.6,14.8)
            b('planks',2.8,2.45,14.8,15,12.85,15.32)
            for y in (3.15,11.78):
                b('carving',3.3,y,15.32,14.52,y+.52,15.49)
            for u in (3.3,14):
                b('carving',u,3.67,15.32,u+.52,11.78,15.49)
            b('brass',12,7.4,15.32,13.2,8.6,15.87)
        else:
            a=5.4 if side else 2.15
            b('shadow',a,1.65,2,a+8.45,13.6,14.65)
            for y in (2,5.9,9.8):
                b('planks',a+.2,y,14.65,a+8.25,y+3.56,15.35)
                b('brass',a+3.64,y+1.35,15.35,a+4.81,y+2.35,15.96)
            a=0 if side else 10.6
            b('walnut',a,1.65,2,a+5.4,2.42,14.35)
            b('carving',a,2.42,5,a+5.4,6.18,13.88)
            for y in (2.85,5.36):
                b('post',a,y,13.88,a+5.4,y+.52,14.06)
            for k,col in enumerate(('blue','tool','violet')):
                b(col,a+.2,6.18+k*1.7,6,a+5.2,7.79+k*1.7,13.6)
    return pair


def wandCrafter():
    m,right=desk('wand_crafter')
    for mat,a,d in [('brass',1,1.48),('velvet',1.48,14.52),('brass',14.52,15)]:
        # Unroll one continuous strip over the top and down the apron. The
        # placed model is split at y=16, midway down the front of the cloth.
        u,U=(0,16) if mat=='velvet' else (2,3)
        fold=round(16*15/18.55,3)
        join=round(16*15.49/18.55,3)
        m.box(mat,a,16,1,d,16.49,16,hide=('down',))
        top=m.parts[-1][1]['faces']
        top['up']['uv']=[u,0,U,fold]
        top['south']['uv']=[u,fold,U,join]
        top['north']['uv']=[u,0,U,.49]
        m.box(mat,a,12.94,15.73,d,16,16,hide=('up',))
        front=m.parts[-1][1]['faces']
        front['south']['uv']=[u,join,U,16]
        front['north']['uv']=[u,join,U,16]
        front['down']['uv']=[u,15.73,U,16]
        for edge in ('west','east'):
            top[edge]['uv']=[0,0,15,.49]
            front[edge]['uv']=[u,join,u+.27,16]
    b=m.box
    for x in (3.2,9.92):
        m.pillar('patina',x,16.49,7.42,1.54,.52)
        m.pillar('brass',x,17.01,7.42,1.28,.19)
        m.pillar('patina',x,17.2,7.42,.61,4.58)
        b('brass',x-.14,17.21,7.72,x+.13,21.76,7.77)
        b('brass',x-.39,21.78,6.58,x+.39,22.29,8.26)
        for z in (6.4,8.02):
            b('brass',x-.35,22.26,z,x+.35,23.73,z+.42)
    b=right.box
    b('recess',1,16,2,10,16.5,8)
    for z in (2,7.42):
        b('carving',1,16.5,z,10,17.65,z+.58)
    for x in (1,9.42):
        b('carving',x,16.5,2.58,x+.58,17.65,7.42)
    for x,mat in ((3,'brass'),(5,'steel'),(7,'copper')):
        right.pillar(mat,x,16.5,5.1,1.5,1.11)
    for y in (16,19):
        right.pillar('tool',12.6,y,5,3,.5)
    right.pillar('violet',12.6,16.5,5,2.5,2.5)
    right.pillar('crystal',11.7,16.3,11,2,2.6,turn=('z',45,[11.7,17.5,11]))
    for sign in (-1,1):
        turn=('y',22.5*sign,[6,16.4,11.6])
        b('iron',4.3,16.06+sign*.035,11.3,8,16.51+sign*.035,11.9,turn=turn)
        b('tool',1.6,16,11.2,4.3,16.65,12,turn=turn)
    right.pillar('brass',6,16.51,11.6,.8,.32)
    m.bake(right)


def orrery():
    m,r=desk('orrery')
    m.box('dial',1.13,16,1.13,14.87,16.14,14.87,hide=('north','south','east','west','down'))
    m.pillar('copper',8,16.14,8,.64,1.91)
    for x in (2.42,13.58):
        m.pillar('patina',x,16,8,1.95,.94)
        m.pillar('copper',x,16.94,8,1.4,.51)
        m.pillar('copper',x,17.45,8,.7,2.31)
        m.pillar('copper',x,19.76,8,1.19,.78)
        m.pillar('patina',x,20.54,8,.88,.54)
    r.box('post',4,16,6,12,18.82,9)
    r.box('carving',2.44,18.74,6.16,13.56,19.29,11.14,turn=('x',45,[8,19.4,9]))
    r.pillar('brass',13,16,3,2.7,.62)
    r.pillar('crystal',13,16.84,3,1.61,2.16,turn=('z',45,[13,17.92,3]))
    m.bake(r)


def alchemy():
    m,right=desk('alchemy_table')
    # Open iron pot. The liquid surface, flame and bubbles use the same center as these rings.
    x,z=8,8
    for dx,dz in [(-1.82,1.49),(1.82,1.49),(-1.82,-1.49),(1.82,-1.49)]:
        m.pillar('copper',x+dx,16,z+dz,.72,2.23,turn=('z',22.5 if dx>0 else -22.5,[x+dx,17.08,z+dz]))
    m.pillar('steel',x,16,z,1.91,.27)
    m.pillar('cauldron',x,18.04,z,4.13,.55)
    for y,r,h,t in [(18,2.17,.62,.56),(18.62,2.53,.63,.76),(19.25,2.77,1.42,.64),
                    (20.67,2.56,.9,.46),(21.57,2.8,.55,.61)]:
        m.octagon('copper' if y>21 else 'cauldron',x,y,z,r,h,t)
    r=right
    b=r.box
    b('walnut',1,16,2,14,16.75,6)
    for x in (1,13):
        b('post',x,16.75,2.2,x+1,22,5.8)
    for z in (2.22,5.2):
        b('carving',2,19,z,13,19.7,z+.55)
    for x,col in ((4,'teal'),(7.5,'orange'),(11,'green')):
        r.pillar('glass',x,16.75,4,2.24,4.57,hide=('up',))
        r.pillar(col,x,16.99,4,1.94,3.2)
        r.pillar('glass',x,21.32,4,1.42,1.35,hide=('down',))
        r.pillar('tool',x,22.67,4,1.55,.67)
    left,m=m,r
    # Stone mortar with a leaning pestle.
    m.pillar('stone',11.01,16,13.25,2.39,.47)
    m.octagon('mortar',11.01,16.47,13.25,1.57,1.26,.53)
    m.pillar('mortar',11.41,16.62,13.25,.67,2.74,turn=('z',-22.5,[11.41,17.81,13.25]))
    left.bake(r)


if __name__=='__main__':
    textures()
    artisan()
    alchemy()
    wandCrafter()
    orrery()
