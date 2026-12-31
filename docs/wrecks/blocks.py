"""Draws the ship blocks: textures, models and block states. Writes them into the mod, and to run/wip/blocks for the preview."""
import json,math,random,base64,io,os
from PIL import Image
OUT='run/wip/blocks/'
os.makedirs(OUT,exist_ok=True)
R=lambda *h:[tuple(int(c[i:i+2],16) for i in(1,3,5)) for c in h]
HULL=R('#4a463e','#6d685c','#8b8576','#a69f8e','#b8b1a0','#cac4b3','#dfdac9')
BURNT=R('#100f0e','#1c1a18','#2a2724','#393530','#4a443d','#5f584f','#7b7265')
RUST=R('#2a1a15','#47291e','#633826','#804a2d','#9a6039','#b27d50')
PAINT=R('#4b2b1a','#74431f','#9a5f2b','#b5773a','#c78d50','#d6a76f','#e8c898')
DARK=R('#100f0f','#1d1c1b','#2e2c2a','#44413d','#5c5852','#7a746a','#a09a8c')
KHAKI=R('#1f1a0f','#3a321c','#574c2b','#75673c','#918250','#ad9e68','#cdbf8b')
def noise(seed,cell):
    r=random.Random(seed);n=16//cell;g=[[r.random() for _ in range(n)] for _ in range(n)]
    s=lambda t:t*t*(3-2*t)
    def f(x,y):
        X,Y=x/cell,y/cell;i,j=int(X),int(Y);u,v=s(X-i),s(Y-j);a=lambda p,q:g[q%n][p%n]
        return (a(i,j)*(1-u)+a(i+1,j)*u)*(1-v)+(a(i,j+1)*(1-u)+a(i+1,j+1)*u)*v
    return f
class Tex:
    def __init__(s): s.p=[[(0,0,0,0)]*16 for _ in range(16)]
    def set(s,x,y,c,a=255):
        if 0<=x<16 and 0<=y<16: s.p[y][x]=tuple(c)+(a,)
    def image(s):
        im=Image.new('RGBA',(16,16));[im.putpixel((x,y),s.p[y][x]) for y in range(16) for x in range(16)];return im
def plate(t,ramp,x0,y0,x1,y1,seed,base=3,edge=2):
    """One sheet of metal: lit from the top left, darker towards the bottom, with a soft mottle."""
    n=noise(seed,4);r=random.Random(seed)
    for y in range(y0,y1+1):
        for x in range(x0,x1+1):
            v=base+.45-(y-y0)/max(1,y1-y0)*.9+(n(x,y)-.5)*1.5
            i=int(round(v+(.22 if (x+y)%2 else -.22)*.6))
            if y==y0: i=base+edge
            elif x==x0: i=base+1
            if y==y1: i=base-edge
            elif x==x1: i=base-1
            if edge>1 and (x,y)==(x0,y0): i=base+3
            if edge>1 and (x,y)==(x1,y1): i=base-3
            t.set(x,y,ramp[max(0,min(len(ramp)-1,i))])
def rivet(t,ramp,x,y,base=3): t.set(x,y,ramp[min(6,base+2)]);t.set(x+1,y,ramp[base-1]);t.set(x,y+1,ramp[base-1]);t.set(x+1,y+1,ramp[max(0,base-3)])
def scratch(t,ramp,x,y,n,base=3):
    for i in range(n): t.set(x+i,y-i//2,ramp[min(len(ramp)-1,base+2)]);t.set(x+i,y+1-i//2,ramp[base-2])
def hull(kind,ramp=HULL,seed=1):
    t=Tex()
    if kind==0:
        plate(t,ramp,0,0,15,15,seed,edge=1)
        for x,y in((2,2),(12,2),(2,12),(12,12)): rivet(t,ramp,x,y)
    if kind==4:
        plate(t,ramp,0,0,15,15,seed+8,edge=1)
        for x,y in((2,2),(12,2),(2,12),(12,12)): rivet(t,ramp,x,y)
        scratch(t,ramp,5,10,6);scratch(t,ramp,9,6,3)
    if kind==1:
        plate(t,ramp,0,0,15,7,seed+1,edge=1);plate(t,ramp,0,8,9,15,seed+2,edge=1);plate(t,ramp,10,8,15,15,seed+3,edge=1)
        for x in range(16): t.set(x,7,ramp[1])
        for y in range(8,16): t.set(9,y,ramp[1])
        for x,y in((2,3),(7,3),(12,3),(2,11),(6,11),(12,11)): rivet(t,ramp,x,y)
    if kind==2:
        plate(t,ramp,0,0,15,15,seed+4,edge=1)
        # A maintenance hatch, let into the plate.
        for i in range(3,13): t.set(i,3,ramp[0]);t.set(3,i,ramp[0]);t.set(i,13,ramp[5]);t.set(13,i,ramp[4])
        plate(t,ramp,4,4,12,12,seed+5)
        for y in(6,8,10):
            for x in range(6,11): t.set(x,y,ramp[0]);t.set(x,y+1,ramp[5])
    if kind==3:
        plate(t,ramp,0,0,15,15,seed+6,edge=1)
        # A patch welded over an old hole.
        plate(t,ramp,4,5,11,11,seed+7,base=4)
        for i in range(4,12):
            t.set(i,12,ramp[1]);
            if i%2: t.set(i,4,ramp[5]);t.set(3,i if i>4 else 5,ramp[5])
        for x,y in((5,6),(9,6),(5,9),(9,9)): t.set(x,y,ramp[6]);t.set(x+1,y+1,ramp[1])
    return t
def level(c): return (c[0]*.3+c[1]*.59+c[2]*.11)/255
def grime(t,seed,amount=1):
    r=random.Random(seed+500);n=noise(seed+501,8)
    for _ in range(int(5*amount)):
        x=r.randrange(16);y=r.choice((0,0,8,2));L=r.randint(3,9)
        for i in range(L):
            if y+i<16: c=t.p[y+i][x][:3];k=.80+.16*i/L;t.set(x,y+i,tuple(int(v*k*m) for v,m in zip(c,(1,.97,.91))))
    for y in range(16):
        for x in range(16):
            d=(y-9)/7*.30+(n(x,y)-.5)*.42
            if d>0: c=t.p[y][x][:3];d=min(.38,d);t.set(x,y,tuple(int(a*(1-d)+b*d) for a,b in zip(c,(150,104,62))))
    return t
def rusted(kind,seed,more=0):
    """Rust that creeps in from the seams and runs down. The plate underneath still shows its shape."""
    t=hull(kind,seed=seed);n=noise(seed+20,8);m=noise(seed+21,4);r=random.Random(seed);d=[[0]*16 for _ in range(16)]
    for y in range(16):
        for x in range(16):
            seam=max(0,1-min(y,15-y,x,15-x,abs(y-8) if kind==1 else 9)/3.5)
            d[y][x]=n(x,y)*.8+m(x,y)*.35+seam*.28-.66+more
    for _ in range(4):
        x,y=r.randrange(1,15),r.choice((0,3,8))
        for i in range(r.randint(4,7)): d[min(15,y+i)][x]=max(d[min(15,y+i)][x],.12-i*.014)
    for y in range(16):
        for x in range(16):
            if d[y][x]<=0: continue
            old=t.p[y][x][:3];i=(level(old)-.38)*8.2+(.35 if (x*3+y*5)%7==0 else 0)-(.5 if d[y][x]>.3 else 0)
            c=RUST[max(0,min(5,int(round(i))))]
            if d[y][x]<.05: c=tuple(int(a*.5+b*.5) for a,b in zip(old,RUST[3]))
            t.set(x,y,c)
    return t
def painted(kind,seed):
    """Orange paint, worn through where the plate is most exposed: along its top edge and at the corners."""
    t=hull(kind,PAINT,seed);n=noise(seed+30,4);bare=hull(kind,HULL,seed);cut=set()
    for y in range(16):
        for x in range(16):
            if n(x,y)>.60+min(y,(x+3),(18-x),17-y)*.075: cut.add((x,y))
    for x,y in cut: t.p[y][x]=bare.p[y][x]
    for x,y in cut:
        if (x,y+1) not in cut and y<15: t.set(x,y+1,PAINT[1])
        if (x+1,y) not in cut and x<15: t.set(x+1,y,PAINT[2])
    return t
def beam():
    """Girder steel, used in strips."""
    t=Tex();n=noise(50,4)
    for y in range(16):
        for x in range(16):
            i=3+int(round((n(x,y)-.5)*1.6))
            if y%4==0: i=5
            if y%4==3: i=1
            t.set(x,y,DARK[max(1,min(6,i))])
    for x in(1,6,11):
        for y in(1,9): t.set(x,y,DARK[6]);t.set(x+1,y+1,DARK[0])
    return t
def fins():
    """The outside of an engine: cooling rings, blued and browned by heat."""
    t=Tex();n=noise(60,8)
    H=R('#3a3f55','#5b5566','#7a5a4c','#8c5a35')
    for y in range(16):
        k=y%4
        for x in range(16):
            i=[5,4,2,0][k];c=DARK[i]
            heat=n(x,y)
            if k in(0,1) and heat>.5: c=tuple(int(a*.55+b*.45) for a,b in zip(c,H[min(3,int((heat-.5)*8))]))
            t.set(x,y,c)
    for y in(1,9): 
        for x in(3,11): t.set(x,y,DARK[6])
    return t
def throat():
    """Looking into the nozzle."""
    t=Tex()
    for y in range(16):
        for x in range(16):
            d=math.hypot(x-7.5,y-7.5);a=math.atan2(y-7.5,x-7.5);lit=math.cos(a+math.pi*.75)
            if d<2.4: c=R('#07090a')[0]
            elif d<3.4: c=RUST[2] if lit>0 else RUST[1]
            elif d<5: c=DARK[1] if int((a+math.pi)*12/math.tau)%2 else DARK[0]
            elif d<6: c=DARK[4] if lit>0 else DARK[2]
            else: c=RUST[3] if lit>.3 else RUST[2] if lit>-.4 else RUST[1]
            t.set(x,y,c)
    return t
def rim():
    t=Tex();n=noise(70,4)
    for y in range(16):
        for x in range(16):
            e=min(x,y,15-x,15-y);i=5 if (y==0 or x==0) else 1 if (y==15 or x==15) else 4 if e==1 else 3
            c=DARK[max(0,min(6,i+(1 if n(x,y)>.66 else 0)))]
            if e==2: c=RUST[3] if (x+y)<16 else RUST[1]
            t.set(x,y,c)
    for x,y in((1,1),(13,1),(1,13),(13,13)): rivet(t,DARK,x,y,3)
    return t
def viewport(cracked):
    """Thick dark blue glass in a steel frame. The glass lets about half the light through."""
    t=Tex();G=R('#0a1f3c','#0f2c52','#153a68','#235486','#4c7fae','#a3cbe0')
    for y in range(16):
        for x in range(16):
            i=1+(1 if y<6 else 0)
            s=(x+y)
            a=152
            if s in(9,10,11,12): i=3;a=158
            if s in(15,): i=3;a=155
            t.set(x,y,G[i],a)
    # Cracked where something hit it.
    for x,y in () if not cracked else ((10,8),(11,7),(12,6),(12,5),(9,9),(8,10),(8,11),(7,12),(10,9),(11,10),(12,11),(9,7),(8,6)): t.set(x,y,G[5],176)
    for x,y in((10,8),) if cracked else (): t.set(x,y,(222,238,242),220)
    for i in range(16):
        for x,y,c in((i,0,5),(0,i,4),(i,15,1),(15,i,2)): t.set(x,y,DARK[c])
    for i in range(1,15): t.set(i,1,DARK[1],210);t.set(1,i,DARK[1],210)
    for x,y in((0,0),(15,0),(0,15),(15,15)): t.set(x,y,DARK[6])
    return t
def sheet():
    """A plate that has come away. Its corners are bent or gone, so what is behind shows."""
    t=hull(0,seed=90);r=rusted(0,93)
    for y in range(16):
        for x in range(16):
            if (x-15)**2+(y-15)**2<44 or x+y<4: t.p[y][x]=r.p[y][x]
    gone={(x,y) for y in range(16) for x in range(16) if x+y<3 or (15-x)+(15-y)<5 or (x>13 and y<2) or (y in(7,8) and x<3) or (x in(9,10) and y>13)}
    for x,y in gone: t.p[y][x]=(0,0,0,0)
    for y in range(16):
        for x in range(16):
            if (x,y) not in gone and any((x+a,y+b) in gone for a,b in((1,0),(-1,0),(0,1),(0,-1))): t.set(x,y,HULL[6] if (x+y)%3 else HULL[5])
    # A long tear.
    for i,(x,y) in enumerate(((3,10),(4,10),(5,9),(6,9),(7,8),(8,8),(9,7),(10,7),(11,6))): t.p[y][x]=(0,0,0,0);t.set(x,y+1,HULL[6]);t.set(x,y-1,HULL[1])
    return t
def locker(part):
    t=Tex()
    if part=='side':
        plate(t,KHAKI,0,0,15,15,120)
        for y in(4,11):
            for x in range(1,15): t.set(x,y,KHAKI[1]);t.set(x,y+1,KHAKI[5])
        for x,y in((2,2),(12,2),(2,13),(12,13)): t.set(x,y,KHAKI[6]);t.set(x+1,y,KHAKI[1])
    if part=='door':
        plate(t,KHAKI,0,0,15,15,121,base=4)
        for x in range(1,15):
            t.set(x,3,PAINT[4]);t.set(x,4,PAINT[2])
            if x%4<2: t.set(x,3,KHAKI[1]);t.set(x,4,KHAKI[0])
        for y in(8,10,12):
            for x in range(3,9): t.set(x,y,KHAKI[0]);t.set(x,y+1,KHAKI[6])
        for x,y in((13,7),(13,8),(13,9),(13,10)): t.set(x,y,KHAKI[1])
        for x,y in((1,1),(14,1),(1,14),(14,14)): t.set(x,y,KHAKI[6])
    if part=='inside':
        for y in range(16):
            for x in range(16):
                i=0 if y<9 else 1
                t.set(x,y,KHAKI[i] if (x+y)%5 else DARK[1])
        for x in range(16): t.set(x,8,KHAKI[4]);t.set(x,9,KHAKI[2])
    if part=='metal':
        plate(t,DARK,0,0,15,15,122,base=4)
    return t
def blade(tip):
    """A wing blade: a thin skin over ribs, worn along its leading edge."""
    t=Tex();P=R('#2f2a25','#4d463d','#6b6254','#857a68','#9c907b','#b3a78f','#cdc2a8');n=noise(320,8);m=noise(321,4)
    for y in range(16):
        for x in range(16):
            i=3.5+(n(x,y)-.5)*1.8+(m(x,y)-.5)*.9
            if x%4==0: i-=1.5
            if x%4==1: i+=.8
            if y==0: i=5.6
            if y==15: i=1.2
            t.set(x,y,(PAINT if tip and 3<x<13 else P)[max(0,min(6,int(round(i))))])
    for x in(2,10):
        for y in(3,12): t.set(x,y,P[6]);t.set(x+1,y,P[1])
    return t
T={}
ARM=R('#1b1a19','#2a2826','#393633','#494541','#5a554f','#6e685f','#878074')
def armour(kind):
    """Slabs of dark armour, streaked downwards and scoured by sand. The big sheets run on from block to block."""
    t=Tex();n=noise(400+kind,8);m=noise(410+kind,4);r=random.Random(420+kind);streak=[r.random() for _ in range(16)]
    for y in range(16):
        for x in range(16):
            v=3+(n(x,y)-.5)*2.2+(m(x,y)-.5)*1.1+(streak[x]-.5)*1.5+(.25 if (x+y)%2 else -.1)
            t.set(x,y,ARM[max(1,min(5,int(round(v))))])
    if kind==1:
        for x in range(16): t.set(x,7,ARM[0]);t.set(x,8,ARM[5])
        for x in(3,11): t.set(x,10,ARM[6]);t.set(x,11,ARM[0])
    if kind==2:
        for y in range(16): t.set(7,y,ARM[0]);t.set(8,y,ARM[5])
        for y in(3,11): t.set(10,y,ARM[6]);t.set(10,y+1,ARM[0])
    if kind==3:
        for i in range(9): t.set(3+i,12-i//2,ARM[6]);t.set(3+i,13-i//2,ARM[0])
        for i in range(5): t.set(8+i,4-i//3,ARM[5])
    return t
def deck():
    """Raised tread plate, worn smooth along the middle."""
    t=Tex();n=noise(430,8)
    P=R('#262422','#383532','#4c4844','#615c56','#7a746b','#989184')
    for y in range(16):
        for x in range(16):
            i=2.6+(n(x,y)-.5)*1.6
            k=((x+y)%8==0 and x%8<4) or ((x-y)%8==4 and x%8>=4)
            if k: i+=1.7
            if ((x+y)%8==1 and x%8<4) or ((x-y)%8==5 and x%8>=4): i-=1
            if x==0 or y==0: i=1
            if x==15 or y==15: i=min(i,1.6)
            t.set(x,y,P[max(0,min(5,int(round(i))))])
    return t
def panel(kind):
    """Inside walls: pale panels over a dark skirting, with a faded stripe at shoulder height."""
    t=Tex();P=R('#3d3a34','#5a564c','#787262','#928b78','#a8a18c','#bdb69f','#d2ccb6');n=noise(440+kind,8);m=noise(441+kind,4)
    for y in range(16):
        for x in range(16):
            i=3.7+(n(x,y)-.5)*1.5+(m(x,y)-.5)*.8
            if x==0: i=1
            if x==1: i=5
            if x==15: i=2.4
            if y==0: i=5
            if y==15: i=1
            t.set(x,y,P[max(0,min(6,int(round(i))))])
    for x,y in((3,2),(12,2),(3,13),(12,13)): t.set(x,y,P[6]);t.set(x+1,y+1,P[1])
    if kind==1:
        for x in range(3,13):
            for y in range(5,11): t.set(x,y,P[1] if y%2 else P[3])
        for x in range(3,13): t.set(x,4,P[0]);t.set(x,11,P[6])
    return t
T['wing_blade']=blade(False)
for k in range(4): T[f'armour_plating_{k}']=armour(k)
T['deck_plating']=deck()
for k in range(2): T[f'ship_wall_{k}']=panel(k)
T['wing_blade_tip']=blade(True)
for k in range(5): T[f'hull_plating_{k}']=grime(hull(k,seed=10+k*9),k)
for k in range(4): T[f'rusted_hull_plating_{k}']=rusted((0,1,0,1)[k],(41,57,75,66)[k],(-.04,.02,.4,.3)[k])
for k in range(3):
    b=hull((0,1,4)[k],BURNT,200+k*11);n=noise(210+k,4);m=noise(220+k,8);pale=T[f'hull_plating_{(0,1,4)[k]}']
    for y in range(16):
        for x in range(16):
            v=n(x,y)*.6+m(x,y)*.6
            if v>.86: b.p[y][x]=pale.p[y][x]
            elif v>.77: b.p[y][x]=tuple(int(a*.55+c*.45) for a,c in zip(b.p[y][x][:3],pale.p[y][x][:3]))+(255,)
    T[f'scorched_hull_plating_{k}']=b
for k in range(2): T[f'painted_hull_plating_{k}']=painted(k,(80,88)[k])
T.update(hull_frame=beam(),ship_engine_side=fins(),ship_engine_throat=throat(),ship_engine_rim=rim(),ship_viewport_0=viewport(False),ship_viewport_1=viewport(True),loose_plating=sheet(),
         ship_locker_side=locker('side'),ship_locker_door=locker('door'),ship_locker_inside=locker('inside'),ship_locker_handle=locker('metal'))
IM={k:v.image() for k,v in T.items()}
for k,v in IM.items(): v.save(OUT+k+'.png')
# ---- models, as Minecraft reads them ----
def el(f,t,tex,faces='north south east west up down',rot=None,uv=None,per={}):
    e={'from':f,'to':t,'faces':{}}
    if rot: e['rotation']=rot
    for n in faces.split():
        x0,y0,z0=f;x1,y1,z1=t
        u={'north':[16-x1,16-y1,16-x0,16-y0],'south':[x0,16-y1,x1,16-y0],'west':[z0,16-y1,z1,16-y0],'east':[16-z1,16-y1,16-z0,16-y0],'up':[x0,z0,x1,z1],'down':[x0,16-z1,x1,16-z0]}[n]
        e['faces'][n]={'uv':(uv or {}).get(n,u),'texture':'#'+per.get(n,tex)}
    return e
def bar(f,t): 
    """A beam. Its texture runs along it, whichever way it lies."""
    size=[t[i]-f[i] for i in range(3)];a=size.index(max(size));e=el(f,t,'beam');L=size[a]
    for n,fc in e['faces'].items():
        along={'north':0,'south':0,'east':2,'west':2,'up':0,'down':0}[n];up={'north':1,'south':1,'east':1,'west':1,'up':2,'down':2}[n]
        if a==along: fc['uv']=[0,0,L,4]
        elif a==up: fc['uv']=[0,0,L,4];fc['rotation']=90
        else: fc['uv']=[0,4,3,7]
    return e
cube=lambda t:[el([0,0,0],[16,16,16],t)]
M={}
for k in T:
    if 'plating_' in k or 'wall_' in k or k=='deck_plating': M[k]={'t':{'all':k},'e':cube('all')}
for k in range(2): M[f'ship_viewport_{k}']={'t':{'all':f'ship_viewport_{k}'},'e':cube('all'),'glass':1}
b=[]
for y in(0,13):
    for z in(0,13): b.append(bar([0,y,z],[16,y+3,z+3]))
    for x in(0,13): b.append(bar([x,y,3],[x+3,y+3,13]))
for x in(0,13):
    for z in(0,13): b.append(bar([x,3,z],[x+3,13,z+3]))
for z in(1,14): b.append({**bar([1.5,7.2,z],[14.5,8.8,z+1]),'rotation':{'origin':[8,8,z+.5],'axis':'z','angle':45,'rescale':False}})
for x in(1,14): b.append({**bar([x,7.2,1.5],[x+1,8.8,14.5]),'rotation':{'origin':[x+.5,8,8],'axis':'x','angle':45,'rescale':False}})
M['hull_frame']={'t':{'beam':'hull_frame'},'e':b}
M['ship_engine']={'t':{'side':'ship_engine_side','rim':'ship_engine_rim','throat':'ship_engine_throat'},'e':[
    el([0,13,0],[16,16,16],'side',per={'north':'rim','south':'rim'}),el([0,0,0],[16,3,16],'side',per={'north':'rim','south':'rim'}),
    el([0,3,0],[3,13,16],'side',per={'north':'rim','south':'rim'}),el([13,3,0],[16,13,16],'side',per={'north':'rim','south':'rim'}),
    el([3,3,5],[13,13,11],'throat','north south')]+[el([x,y,0],[x+2,y+2,16],'side','north south east west up down',per={'north':'rim','south':'rim'},uv={'north':[1,1,3,3],'south':[1,1,3,3]}) for x in(3,11) for y in(3,11)]}
sh=[el([1,1,1],[15,15,15],'beam',uv={n:[1,1,15,15] for n in('north','south','east','west','up','down')})]
o={'north':([0,0,0],[16,16,.6],'x',-1),'south':([0,0,15.4],[16,16,16],'x',1),'west':([0,0,0],[.6,16,16],'z',1),'east':([15.4,0,0],[16,16,16],'z',-1),'up':([0,15.4,0],[16,16,16],'x',0),'down':([0,0,0],[16,.6,16],'x',0)}
for n,(f,t,ax,s) in o.items():
    back={'north':'south','south':'north','west':'east','east':'west','up':'down','down':'up'}[n]
    sh.append(el(f,t,'sheet',n+' '+back))
M['loose_plating']={'t':{'beam':'hull_frame','sheet':'loose_plating'},'e':sh}
body=[el([0,0,1],[16,16,16],'side','south east west up down'),el([0,14,0],[16,16,1],'side','north east west up down'),el([0,0,0],[16,2,1],'side','north east west up down'),el([0,2,0],[1.5,14,1],'side','north east west'),el([14.5,2,0],[16,14,1],'side','north east west')]
full={'north':[0,0,16,16],'south':[16,0,0,16]}
M['ship_locker']={'t':{'side':'ship_locker_side','door':'ship_locker_door','handle':'ship_locker_handle'},'e':body+[el([1.5,2,.4],[14.5,14,1],'door','north',uv=full),el([2.6,6.5,-.6],[3.6,10.5,.4],'handle',uv={n:[6,4,7,8] for n in('north','south','east','west')}|{n:[6,4,7,5] for n in('up','down')})]}
M['ship_locker_open']={'t':{'side':'ship_locker_side','door':'ship_locker_door','handle':'ship_locker_handle','inside':'ship_locker_inside'},'e':[
    el([0,0,15],[16,16,16],'side','south east west up down',per={}),el([0,14,0],[16,16,15],'side'),el([0,0,0],[16,2,15],'side'),el([0,2,0],[1.5,14,15],'side'),el([14.5,2,0],[16,14,15],'side'),
    el([1.5,2,14],[14.5,14,15],'inside','north'),el([1.5,7.5,4],[14.5,8.3,14],'handle'),
    {**el([14,2,-12.4],[14.6,14,.4],'door','east west',uv={'east':[0,0,16,16],'west':[16,0,0,16]}),'rotation':{'origin':[14.5,8,.4],'axis':'y','angle':-22.5}}]}
for n in('wing_blade','wing_blade_tip'):
    side={k:[0,0,16,4] for k in('north','south','east','west')}
    # Lying at any of four heights, so that a drooping wing slopes smoothly. Upright, it leans the same way.
    for h in range(4): M[f'{n}_{h}']={'t':{'b':n},'e':[el([0,h*4,0],[16,h*4+4,16],'b',uv=side)]}
    for h in range(4): M[f'{n}_{h+4}']={'t':{'b':n},'e':[el([h*4,0,0],[h*4+4,16,16],'b',uv={'north':[0,0,4,16],'south':[0,0,4,16],'up':[0,0,4,16],'down':[0,0,4,16]})]}
json.dump(M,open(OUT+'models.json','w'))
data={k:'data:image/png;base64,'+base64.b64encode((lambda b:(v.save(b,'PNG'),b.getvalue())[1])(io.BytesIO())).decode() for k,v in IM.items()}
json.dump(data,open(OUT+'textures.json','w'))
# ---- into the mod ----
A='src/main/resources/assets/arrakis/'
NAMES={'hull_frame':'hull_frame','ship_engine':'ship_engine','loose_plating':'loose_plating','ship_locker':'ship_locker','ship_locker_open':'ship_locker_open','deck_plating':'deck_plating'}
def w(p,o):
    os.makedirs(os.path.dirname(A+p),exist_ok=True);open(A+p,'w').write(json.dumps(o,indent=2)+'\n')
def model(n,m):
    kind='minecraft:translucent' if m.get('glass') else 'minecraft:cutout' if n=='loose_plating' else None
    if len(m['e'])==1 and m['e'][0]['from']==[0,0,0] and m['e'][0]['to']==[16,16,16]:
        o={'parent':'minecraft:block/cube_all','textures':{'all':'arrakis:block/'+m['t']['all']}}
    else:
        o={'parent':'minecraft:block/block','textures':{**{k:'arrakis:block/'+v for k,v in m['t'].items()},'particle':'arrakis:block/'+next(iter(m['t'].values()))},'elements':json.loads(json.dumps(m['e']))}
        # A face right on the edge of the block is hidden by a solid neighbour.
        for e in o['elements']:
            if 'rotation' in e: continue
            for f,(i,at) in {'north':(2,0),'south':(2,16),'west':(0,0),'east':(0,16),'down':(1,0),'up':(1,16)}.items():
                if f in e['faces'] and e['to' if at else 'from'][i]==at: e['faces'][f]['cullface']=f
    if kind: o['render_type']=kind
    w(f'models/block/{n}.json',o)
for old in os.listdir(A+'textures/block'):
    if old.startswith(('hull_','rusted_hull','painted_hull','ship_','loose_plating','scorched_','armour_','deck_','wing_blade')): os.remove(A+'textures/block/'+old)
for old in os.listdir(A+'models/block'):
    if old.startswith(('hull_','rusted_hull','painted_hull','ship_','loose_plating','scorched_','armour_','deck_','wing_blade')): os.remove(A+'models/block/'+old)
for k,v in IM.items(): v.save(A+f'textures/block/{k}.png')
for n,m in M.items(): model(n,m)
MIX={'hull_plating':(50,25,6,7,12),'rusted_hull_plating':(1,1,1,1),'painted_hull_plating':(3,2),'scorched_hull_plating':(8,7,5),'armour_plating':(62,14,14,10),'ship_wall':(82,18),'ship_viewport':(4,1)}
for n,weights in MIX.items():
    w(f'blockstates/{n}.json',{'variants':{'':[{'model':f'arrakis:block/{n}_{i}','weight':x} for i,x in enumerate(weights)]}});w(f'models/item/{n}.json',{'parent':f'arrakis:block/{n}_0'})
for n in('hull_frame','loose_plating','deck_plating'):
    w(f'blockstates/{n}.json',{'variants':{'':{'model':'arrakis:block/'+n}}});w(f'models/item/{n}.json',{'parent':'arrakis:block/'+n})
w('blockstates/ship_engine.json',{'variants':{'axis=z':{'model':'arrakis:block/ship_engine'},'axis=x':{'model':'arrakis:block/ship_engine','y':90}}});w('models/item/ship_engine.json',{'parent':'arrakis:block/ship_engine'})
TURN=(('north',0),('east',90),('south',180),('west',270))
w('blockstates/ship_locker.json',{'variants':{f'facing={f},open={o}':{'model':'arrakis:block/ship_locker'+('_open' if o=='true' else ''),'y':y} for f,y in TURN for o in('false','true')}});w('models/item/ship_locker.json',{'parent':'arrakis:block/ship_locker'})
for n,m in(('wing_blade','wing_blade'),('painted_wing_blade','wing_blade_tip')):
    w(f'blockstates/{n}.json',{'variants':{f'facing={f},step={h},upright={u}':{'model':f'arrakis:block/{m}_{h+(4 if u=="true" else 0)}','y':y} for f,y in TURN for h in range(4) for u in('false','true')}});w(f'models/item/{n}.json',{'parent':f'arrakis:block/{m}_1'})
