"""Designs the three wrecks block by block. Writes the preview page, and the files the game builds them from.

Run docs/wrecks/blocks.py first, then this, both from the top of the repository."""
import json,math,random,base64,gzip,os,struct
from collections import deque
AIR='air'
def round(v): return math.floor(v+.5)
class Yard:
    def __init__(s,seed,rust=.27,low=.2): s.drape={};s.doors=set();s.rust=rust;s.low=low;s.c={};s.seed=seed;s.r=random.Random(seed);s.turns={}
    def patch(s,x,y,z,size,salt):
        h=hash((s.seed,salt,x//size,y//size,z//size))&0xffffffff;h=(h*2654435761)&0xffffffff;h^=h>>15;h=(h*2246822519)&0xffffffff;h^=h>>13
        return h/2**32
    def soft(s,x,y,z,size,salt):
        """Smooth noise, for large stains."""
        f=lambda t:t*t*(3-2*t);X,Y,Z=x/size,y/size,z/size;i,j,k=math.floor(X),math.floor(Y),math.floor(Z);u,v,w=f(X-i),f(Y-j),f(Z-k);t=0
        for a in(0,1):
            for b in(0,1):
                for c in(0,1): t+=s.patch(i+a,j+b,k+c,1,salt)*(u if a else 1-u)*(v if b else 1-v)*(w if c else 1-w)
        return t
    def put(s,x,y,z,b): s.c[(x,y,z)]=b
    def solid(s,p): return s.c.get(p,AIR)!=AIR
    def skin(s,x,y,z,burn=0,paint=False):
        """Bleached on top, rusty towards the sand, burnt where it broke or burned."""
        b=s.soft(x,y,z,5,1)*.92+s.patch(x,y,z,1,2)*.08
        if b<burn: return 'scorched'
        low=max(0,(3-y)/3)*s.low
        if s.soft(x,y,z,5,3)*.92+s.patch(x,y,z,1,4)*.08<s.rust+low: return 'rusted'
        if paint: return 'painted' if s.patch(x,y,z,2,5)>.08 else 'hull'
        return 'hull'
    def hull(s,cx,cy,cz,rx,ry,back,front,nose=0,point=1,tail=0,stub=1,dip=0,turn=0,seams=(),burn=lambda a:0,paint=(),torn=0,tornfront=0,window=None,port=False,flat=2.0,cut=None):
        """A hull along z. It may be wider than it is tall, and `flat` above 2 squares it off."""
        R=math.ceil(max(rx,ry,-back,front))+2
        for ox in range(-R,R+1):
            for oz in range(-R,R+1):
                ah=oz*math.cos(turn)+ox*math.sin(turn);ac=ox*math.cos(turn)-oz*math.sin(turn)
                for oy in range(-R,R+1):
                    al=ah*math.cos(dip)-oy*math.sin(dip);up=oy*math.cos(dip)+ah*math.sin(dip)
                    if al<back or al>front: continue
                    n=max(0,(al-front+nose)/nose) if nose else 0;q=max(0,(back+tail-al)/tail) if tail else 0
                    k=(1-(1-point)*n**2.2)*(1-(1-stub)*q**2.2);a,b=rx*k,ry*k
                    seam=any(abs(al-m)<.75 for m in seams)
                    if seam: a-=.9;b-=.9
                    norm=lambda e:(abs(ac)/max(.3,a-e))**flat+(abs(up)/max(.3,b-e))**flat
                    if norm(0)>1: continue
                    x,y,z=round(cx+ox),round(cy+oy),round(cz+oz)
                    tip=nose and al>front-1.05
                    if norm(1.1)<=1 and not tip:
                        if y>=0 and (x,y,z) not in s.c: s.put(x,y,z,AIR)
                        continue
                    if cut and cut(al,ac,up): 
                        if y>=0: s.put(x,y,z,AIR)
                        continue
                    o=max((back+torn-al)/torn if torn else 0,(al-front+tornfront)/tornfront if tornfront else 0,0)
                    rib=math.floor(al-back)%3==0
                    if y>=0 and o>0 and s.patch(x,y,z,2,6)<.25+.75*o: 
                        if rib and s.patch(x,0,z,3,7)>.25: s.put(x,y,z,'frame')
                        else: s.put(x,y,z,AIR)
                        continue
                    if y>=1 and not tip and s.patch(x,y,z,2,8)<.035: s.put(x,y,z,AIR);continue
                    if seam: s.put(x,y,z,'frame' if s.patch(x,y,z,1,9)<.4 else 'scorched');continue
                    if port and al>front-2.4:
                        d=math.hypot(ac,up);w=min(a,b)
                        if d<w*.42: s.put(x,y,z,'viewport');continue
                        if d<w*.72: s.put(x,y,z,'frame');continue
                    if window and window(al,ac,up): s.put(x,y,z,'viewport');continue
                    s.put(x,y,z,s.skin(x,y,z,burn(al),any(abs(al-m)<1.1 for m in paint)))
    def dome(s,cx,cy,cz,rx,ry,rz,side,burn=.12):
        """A shoulder: a swelling beside the hull with an open bay in its flank, where the bare ribs show."""
        for x in range(math.floor(cx-rx)-1,math.ceil(cx+rx)+2):
            for y in range(-3,math.ceil(cy+ry)+2):
                for z in range(math.floor(cz-rz)-1,math.ceil(cz+rz)+2):
                    n=lambda e:((x-cx)/(rx-e))**2+((y-cy)/(ry-e))**2+((z-cz)/(rz-e))**2
                    if n(0)>1: continue
                    out=(x-cx)*side
                    if n(1.15)<=1:
                        # Ribs stand a little way inside the mouth of the bay.
                        if abs(out-(rx*.42))<.6 and (z-round(cz))%2==0 and y>=0: s.put(x,y,z,'frame')
                        elif y>=0 and s.c.get((x,y,z)) not in('frame',): s.put(x,y,z,AIR)
                        continue
                    bay=((y-cy+ry*.25)/(ry*.82))**2+((z-cz)/(rz*.74))**2<1 and out>rx*.42
                    if bay:
                        if y>=0: s.put(x,y,z,AIR)
                        continue
                    if s.solid((x,y,z)): continue
                    s.put(x,y,z,s.skin(x,y,z,burn))
    def wing(s,x0,y0,z0,length,root,tip,drop,side,sweep=0,burn=.1,ragged=3):
        """Leaves the hull level and curves down until the sand covers it."""
        for i in range(length):
            f=i/(length-1);y=y0+1.2*math.sin(f*math.pi*.6)-drop*f*f;half=(root+(tip-root)*f)/2;mid=z0+sweep*f
            for z in range(math.floor(mid-half),math.ceil(mid+half)+1):
                e=min(z-mid+half,mid+half-z)
                if i>length-ragged and s.patch(i,0,z,2,11)<.45: continue
                x=x0+side*i;top=round(y)
                for d in range(2 if e>1 and f<.8 else 1):
                    s.put(x,top-d,z,'painted' if d==0 and .55<f<.63 else 'rusted' if e<=.8 and s.patch(x,0,z,2,12)<.6 else s.skin(x,top-d,z,burn))
    def drop_loose(s):
        held=set(p for p in s.c if s.solid(p) and p[1]<=0);q=deque(held)
        while q:
            x,y,z=q.popleft()
            for a in(-1,0,1):
                for b in(-1,0,1):
                    for c in(-1,0,1):
                        p=(x+a,y+b,z+c)
                        if p not in held and s.solid(p): held.add(p);q.append(p)
        for p in list(s.c):
            if s.solid(p) and p not in held: s.c[p]=AIR
    def finish(s,scrap,lockers):
        s.drop_loose()
        inside=[p for p in sorted(s.c) if s.c[p]==AIR and p[1]==0 and s.c.get((p[0],1,p[2]),AIR)==AIR and abs(p[0])<40]
        got=[]
        s.r.shuffle(inside)
        for p in inside:
            for d,(a,c) in enumerate(((0,-1),(1,0),(0,1),(-1,0))):
                if s.solid((p[0]+a,0,p[2]+c)) and s.c.get((p[0]-a,0,p[2]-c))==AIR and all((p[0]-q[0])**2+(p[2]-q[2])**2>=30 for q in got) and len(got)<lockers:
                    s.put(*p,'locker');s.turns[p]=(d+2)%4;got.append(p);break
        out=[p for p in sorted(s.c) if s.c[p] in('hull','rusted','armour') and 0<=p[1]<=6 and any(s.c.get((p[0]+a,p[1]+b,p[2]+c),None if p[1]+b>=0 else 'x') in(None,AIR) for a,b,c in((1,0,0),(-1,0,0),(0,1,0),(0,0,1),(0,0,-1)))]
        s.r.shuffle(out)
        # In the game every wreck picks its own.
        s.plain=dict(s.c)
        for p in out[:scrap]: s.put(*p,'loose')
def lay(y,x,h,z,tip=False):
    v=math.floor(h);p=(math.floor(x+.5),v,math.floor(z+.5))
    if not y.solid(p): y.put(*p,'tip' if tip else 'blade');y.turns[p]=int((h-v)*4)
def wingblade(y,x,h,z,dx,dz,length,rise,droop=0,wide=2,start=0,painted=True):
    """A long thin blade. It starts narrow at the joint, is widest a third of the way out, and ends in a clipped tip."""
    n=math.hypot(dx,dz);dx/=n;dz/=n
    for k in range(int(start*2),int(length*2)+1):
        s=k/2;f=s/length;w=0 if f<.10 else wide-1 if f<.93 else max(0,wide-2);H=h+rise*s-droop*f*f
        if H<-.3: break
        for q in range(w+1): lay(y,x+dx*s-dz*(q-.0),max(0,H),z+dz*s+dx*(q-.0),painted and .74<f<.86)
def ornithopter():
    y=Yard(17,rust=.17,low=.12);cy=2.0;dip=.17;roll=-.13
    def size(a):
        """Half the width and height of the body: a blunt wedge of a nose, broad shoulders, and a long thin tail."""
        if a>6.6: return 0,0
        if a>1: f=(a-1)/5.6;return 3.1-1.7*f**1.6,2.7-1.9*f**1.35
        if a>-3.4: return 3.1,2.7
        f=min(1,(-3.4-a)/8);return max(.75,3.1-2.6*f**.72),max(.75,2.7-2.0*f**.7)
    for x in range(-6,7):
        for z in range(-14,9):
            for v in range(-3,9):
                a=z*math.cos(dip)-(v-cy)*math.sin(dip);up=(v-cy)*math.cos(dip)+z*math.sin(dip)
                c=x*math.cos(roll)+up*math.sin(roll);u=-x*math.sin(roll)+up*math.cos(roll)
                w,h=size(a)
                if a>6.6 or a<-11.6: continue
                # Keeled below, faceted above.
                d=(abs(c)/w)**1.7+(abs(u)/h)**1.7
                if d>1: continue
                wi,hi=max(.1,w-1.1),max(.1,h-1.1)
                if (abs(c)/wi)**1.7+(abs(u)/hi)**1.7<=1 and a<5.4 and w>1.5:
                    if v>=0: y.put(x,v,z,AIR)
                    continue
                # The cockpit takes up most of the nose, with a spar down the middle and one across.
                if 1.6<a<6 and u>-.35:
                    y.put(x,v,z,'frame' if abs(a-3.7)<.5 and u>.6 else 'viewport' if y.patch(x,v,z,1,60)>.10 else AIR);continue
                # The side door has gone.
                if -1.6<a<1.2 and c>1.5 and -1.3<u<1.5 and v>=0: y.put(x,v,z,AIR);continue
                if a<-6 and u>0 and abs(a+7.5)<.6: y.put(x,v,z,'painted');continue
                y.put(x,v,z,y.skin(x,v,z,.42 if -6<a<-2.6 and c<1 else .08))
    # Shoulder joints, two to a side, and the hump between them that drives the wings.
    for z in(-3,-2,-1,0): y.put(0,5,z,'scorched' if z<-1 else 'hull')
    for side in(-1,1):
        for z in(-3,0):
            v=4 if side>0 else 3
            y.put(side*2,v,z,'frame') if not y.solid((side*2,v,z)) else None;y.put(side*3,v,z,'frame');y.put(side*4,v,z,'engine');y.turns[(side*4,v,z)]=1
    # Four wings, and none where it should be.
    wingblade(y,-5,3.5,0,-1,.11,19,.02,droop=4.2)
    wingblade(y,5,4.4,0,1,.13,18,.21)
    wingblade(y,5,4.3,-3,.17,-1,15,-.05,droop=2.4)
    wingblade(y,-5,3.4,-3,-1,-.12,3.4,-.04,painted=False)
    # What broke off that last one stands in the sand where it fell.
    for i in range(10):
        lean=i*.32;X=-10-lean;wx=math.floor(X)
        for q in((0,1) if 0<i<9 else (0,)): p=(wx,i,-9+q);y.put(*p,'tip' if i in(6,7) else 'blade');y.turns[p]=4+int((X-wx)*4)
    # Tail blades, and the skids: one still down, one torn off.
    for s in(-1,1):
        for i in range(4): lay(y,s*(1.2+i),2.9+cy-1.2+i*.24,-11.2-i*.5,i==3);lay(y,s*(1.2+i),2.9+cy-1.2+i*.24,-10.4-i*.5,i==3)
    for z in range(0,5): y.put(3,0,z,'frame') if z in(0,4) else None
    for i in range(5): lay(y,7+i*.9,.1,5+i*.55)
    y.put(6,0,5,'frame')
    # The door lies a little way off.
    y.put(6,0,-1,'loose');y.put(7,0,-1,'hull')
    y.finish(3,1)
    for p in [p for p in y.c if y.c[p]=='locker']: y.c[p]=AIR
    # Its one locker fell out through the doorway.
    y.put(6,0,2,'locker');y.turns[(6,0,2)]=1
    return y,[(0,8,4.4,2.8,2.7),(-3.4,-12,1.6,8,1.3),(3.6,-13,1.6,7,1.0),(0,-13,2.0,8.5,-2.9),(-4.5,4,2.2,3.5,1.2),(-20,6,4,3,1.6),(16,-12,7,7,1.2)]
def lighter():
    """A wide flat flyer. It lies tilted, one edge under the sand and the other in the air."""
    y=Yard(12,rust=.2,low=.14);tilt=.17
    def width(a):
        if a<-9: return 8.4+(a+12)*.8
        if a<0: return 10.8+.9*math.sin((a+9)/9*math.pi)
        return max(2.6,10.8-(a/13)**1.35*8.0)
    def top(a,c):
        w=width(a);e=max(0,1-(abs(c)/w)**2.6);h=2.5*e**.55
        h+=1.5*max(0,1-(abs(c)/3.6)**4)**.5*max(0,min(1,(13.4-a)/5))*min(1,(a+13.5)/3)
        return h*min(1,(14.4-a)/4.5)
    def belly(a,c): return -(.55+2.3*max(0,1-(abs(c)/width(a))**2))
    fans=((-6.3,-3.2),(6.3,-3.2));R=3.4
    for x in range(-15,16):
        for z in range(-13,15):
            for v in range(-4,9):
                c=x*math.cos(tilt)+(v-1.1)*math.sin(tilt);u=-x*math.sin(tilt)+(v-1.1)*math.cos(tilt);a=z
                w=width(a)
                if abs(c)>w or a>14 or u<belly(a,c) or u>top(a,c): continue
                h=top(a,c);skin=u>h-1.05 or abs(c)>w-1.15 or a<-12 or a>12.7 or u<belly(a,c)+1.05
                fan=next(((c-fc,a-fa) for fc,fa in fans if math.hypot(c-fc,a-fa)<R+.95),None)
                if fan:
                    # A ring standing a little proud, with a hub, four struts, and darkness below.
                    d=math.hypot(*fan)
                    if d>R-.1: y.put(x,v,z,'painted' if u>h-1.05 else 'scorched')
                    elif u>h-1.05:
                        if v>=0: y.put(x,v,z,'engine' if d<1.1 else 'frame' if min(abs(fan[0]),abs(fan[1]))<.6 else AIR)
                    else: y.put(x,v,z,'scorched')
                    continue
                if not skin:
                    if v>=0: y.put(x,v,z,AIR)
                    continue
                # A hatch stands open along the spine, with the ribs bare underneath.
                if abs(c)<1.9 and -4.4<a<3.4 and u>0:
                    if v>=0: y.put(x,v,z,'frame' if round(a)%3==0 else AIR)
                    continue
                # The stern door is gone.
                if a<-11 and abs(c)<2.7 and v>=0: y.put(x,v,z,AIR);continue
                if v>=0 and a<-8.5 and y.patch(x,v,z,2,50)<.22: y.put(x,v,z,'frame' if y.patch(x,v,z,1,51)<.45 else AIR);continue
                if 6.4<a<9.4 and abs(c)<2.7 and u>h-1.05: y.put(x,v,z,'viewport');continue
                if abs(c)>w-1.15 and a>-8: y.put(x,v,z,'painted' if (round(a)//2)%4==0 else y.skin(x,v,z,.12));continue
                burn=.52 if a<-8 else .34 if c<-4 and a<3 else .1
                if abs(a-4.6)<.55 and u>h-1.05 and abs(c)<w-1.2: y.put(x,v,z,'scorched');continue
                y.put(x,v,z,y.skin(x,v,z,burn))
    # Tail fins, one of them snapped, and a long probe at the nose.
    for i in range(5):
        for z in range(-12+i//2,-8+(i//3)): y.put(8+i//2,3+i,z,'painted' if i==3 else y.skin(8,3+i,z,.2))
    for z in(-12,-11,-10): y.put(-8,0,z,'scorched')
    y.put(-8,1,-11,'frame')
    for i in range(4): y.put(1,1 if i<2 else 0,15+i,'frame' if i<3 else 'painted')
    y.finish(12,4)
    # Cargo that slid out of the stern.
    for x,z,d in((-3,-17,1),(2,-19,0)): y.put(x,0,z,'locker');y.turns[(x,0,z)]=d
    n=[p for p in sorted(y.c) if y.c[p]=='locker' and p[2]>-15]
    for p in n[2:]: y.c[p]=AIR
    return y,[(-14,-1,3.2,9,2.6),(-8,13,6,3.6,2.0),(3,18,6,3,1.3),(20,8,6,9,1.4),(-24,-14,8,9,1.4)]
DECK=6
# The hull at a few places along it: half its width at the shoulder, how high the shoulder is, how high and wide its flat
# back is, and how far that leans to one side. Everything between is dead straight, so the hull is all flat planes.
STATIONS=[(-46,2.5,3.5,5,1.0,0),(-37,11,3.5,9.6,4.2,1.0),(-19,14.5,4.5,13.2,7.0,1.6),(9,16,5.6,13.8,8.0,.5),(27,13.5,6.2,12.6,5.8,-1.0),(41,6.5,6.2,9.8,2.8,-.5),(47,1.8,5.4,7.2,.8,0)]
KEEL=-7
def station(z):
    for a,b in zip(STATIONS,STATIONS[1:]):
        if a[0]<=z<=b[0]: f=(z-a[0])/(b[0]-a[0]);return [p+(q-p)*f for p,q in zip(a[1:],b[1:])]
def solid_hull(x,v,z):
    s=station(z)
    if not s: return False
    w,c,top,flat,lean=s
    if v>top or v<KEEL: return False
    if v>=c: f=(v-c)/(top-c);return abs(x-lean*f)<=w+(flat-w)*f
    return abs(x)<=w*(1-.62*(c-v)/(c-KEEL))
def ends_of(part): return range(-45,9) if part==0 else range(10,46)
def hulk():
    """A vast flat-sided hull that broke its back. The stern stands clear, and the bow has sunk by exactly one deck."""
    y=Yard(31,rust=.13,low=.2);BREAK=9
    for part in(0,1):
        sx,sv=(0,0) if part==0 else (3,-DECK)
        def tear(x,v): return (y.soft(x,v,part*50,4,60)-.5)*7+(y.patch(x,v,part,2,61)-.5)*2.4
        def there(x,v,z):
            if part==0 and z>BREAK-2+tear(x,v): return False
            if part==1 and z<BREAK+4+tear(x,v): return False
            return solid_hull(x,v,z)
        for z in range(-46,49):
            for x in range(-18,19):
                for v in range(-7+0,21):
                    if not there(x,v,z): continue
                    X,V=x+sx,v+sv
                    if V<-3: continue
                    broken=(part==0 and z>BREAK-5.5+tear(x,v)) or (part==1 and z<BREAK+7.5+tear(x,v))
                    skin=any(not solid_hull(x+a,v+b,z+c) for a,b,c in((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1)))
                    if not skin:
                        if V>=0: y.put(X,V,z,AIR)
                        continue
                    w,c,top,flat,lean=station(z)
                    # Long cuts across the planes, and dark trim where two planes meet.
                    side=1 if x>lean*max(0,(v-c)/(top-c)) else -1
                    groove=(z*1.0+v*1.55*side)%23<1.05 and v>c+.5 and v<top-1.2 or (z*1.0-v*.9)%31<1.0 and v<c-1
                    trim=abs(v-c)<.55 or any(abs(z-s[0])<.55 for s in STATIONS[1:-1]) and v>c
                    if V>=1 and y.soft(X,V,z,4,62)<.13 and not trim: 
                        y.put(X,V,z,'frame' if (z%3==0 or V%4==0) else AIR);continue
                    if groove: y.put(X,V,z,'scorched');continue
                    if trim: y.put(X,V,z,'scorched');continue
                    if broken and y.patch(X,V,z,2,65)<.6: y.put(X,V,z,'scorched');continue
                    # Sun and sand have bleached the flat back and the edges that stand proud.
                    up=max(0,(v-top+2.6)/2.6)
                    if up>0 and y.soft(X,V,z,6,66)*.92+y.patch(X,V,z,1,67)*.08<.36*up: y.put(X,V,z,'hull');continue
                    if y.soft(X,V,z,5,68)<.17+max(0,3-V)*.05: y.put(X,V,z,'rusted');continue
                    if part==1 and 33.5<z<36 and v>c: y.put(X,V,z,'painted');continue
                    y.put(X,V,z,'armour')
        inside=lambda x,v,z: there(x,v,z) and y.c.get((x+sx,v+sv,z))==AIR
        def fill(xs,vs,zs,b,only=True):
            for x in xs:
                for v in vs:
                    for z in zs:
                        if inside(x,v,z) and v+sv>=0: y.put(x+sx,v+sv,z,b(x,v,z) if callable(b) else b)
        def hatch(x,v,z): y.doors.add((x+sx,v+sv,z));return AIR
        # Tread plate on the lowest floor too, with sand blown in from the break.
        for x in range(-17,18):
            for z in ends_of(part):
                low=6 if part else 0
                if there(x,low-1,z) and inside(x,low,z) and abs(z-(BREAK+1))>5+4*y.soft(x,0,z,4,72): y.put(x+sx,-1,z,'deck')
        ends=range(-45,9) if part==0 else range(10,46);HOLD=range(-16,-4)
        # Decks, left open over the hold.
        for d in(5,):
            for x in range(-17,18):
                for z in ends:
                    if part==0 and z in HOLD and d==5 and not(abs(x)<=2): continue
                    if part==0 and z in HOLD and d==11: pass
                    if inside(x,d,z) and d+sv>=0: y.put(x+sx,d+sv,z,'deck')
        floors=((0,5),(6,14)) if part==0 else ((6,14),)
        bulk=(-35,-26,-16,-4) if part==0 else (22,32)
        for lo,hi in floors:
            # Walls across the ship, each with a door in the passage.
            for z in bulk:
                fill(range(-17,18),range(lo,hi),(z,),lambda x,v,z:hatch(x,v,z) if abs(x)<=1 and v<lo+3 else 'wall')
            # The passage down the middle, with a door to every room.
            rooms=[(a,b) for a,b in zip((ends[0],)+bulk,bulk+(ends[-1],))]
            for a,b in rooms:
                if part==0 and (a,b)==(-16,-4): continue
                if part==1 and a==32: continue
                mid=(a+b)//2
                fill((-2,2),range(lo,hi),range(a+1,b),lambda x,v,z:hatch(x,v,z) if z in(mid,mid+1) and v<lo+3 else 'wall')
        if part==0:
            # The hold is two decks high, with a railed walk across it and steps up to that.
            for z in HOLD:
                for x in(-2,2):
                    if z>-13 and y.c.get((x,6,z))==AIR and z%2==0: y.put(x,6,z,'frame')
            for i in range(6):
                for x in(-5,-4):
                    for v in range(i+1): y.put(x,v,-14+i,'deck')
            for z in(-9,-8):
                for x in(-5,-4,-3): y.put(x,5,z,'deck')
            for x in(-2,): 
                for z in(-9,-8): y.put(x,6,z,AIR)
            # Its loading door is down, on the side that is not buried.
            for z in range(-13,-7):
                for v in range(0,5):
                    for x in range(6,18):
                        if y.solid((x,v,z)) and y.c[(x,v,z)]!='deck': y.put(x,v,z,'frame' if v==4 and z in(-13,-8) else AIR)
            for x in range(11,17):
                for z in range(-12,-8): y.put(x,0 if x<15 else -1,z,'deck')
            # Cells along one side of the passage.
            for z in range(-25,-16):
                for v in range(0,5):
                    if inside(6,v,z): y.put(6,v,z,'frame')
            for x in range(3,6):
                for v in range(0,3):
                    pass
            for z in(-22,-19):
                for x in range(7,16):
                    for v in range(0,5):
                        if inside(x,v,z): y.put(x,v,z,'wall')
            for z in(-24,-20,-17):
                for v in(0,1): y.put(6,v,z,AIR)
            # What drove it: a dead core in the stern.
            for z in range(-34,-27):
                for x in(-6,-5,5,6):
                    for v in range(0,4):
                        if inside(x,v,z) : y.put(x,v,z,'engine' if v in(1,2) else 'frame')
        else:
            # The bridge takes up the whole nose, behind one long slit of glass.
            for z in range(32,47):
                for x in range(-12,13):
                    for v in(8,9):
                        X,V=x+sx,v+sv
                        if y.solid((X,V,z)) and solid_hull(x,v,z) and z>35 and not inside(x,v,z): y.put(X,V,z,'viewport')
            for x in range(-2,3):
                if inside(x,6,38): y.put(x+sx,0,38,'frame' if abs(x)==2 else 'loose')
    # Broken decks and ribs reach across the gap.
    for z in range(6,16):
        for x in(-9,-3,4,10):
            for v in(5,):
                if y.patch(x,v,z,2,70)<.45 and not y.solid((x,v,z)) and (z<10 or v<8): y.put(x,v if z<11 else v-6,z,'frame')
    # Slabs of armour that came off when it hit.
    for cx,cz,w,l in((22,16,3,4),(-21,18,4,3),(24,-24,3,3)):
        for x in range(cx-w,cx+w+1):
            for z in range(cz-l,cz+l+1):
                if abs(x-cx)/w+abs(z-cz)/l<1.35 and y.patch(x,0,z,2,71)<.92: y.put(x,0,z,'armour')
    y.finish(35,11)
    return y,[(-18,-14,6,16,6.4),(-15,14,6,9,3.6),(-10,38,9,9,4.6),(14,42,8,7,3.2),(19,26,5,8,3),(4,-46,10,5,3),(24,-34,8,7,2),(-36,12,11,16,3),(36,4,9,14,1.8)]
def pack(y,drifts,size):
    keys=['hull','rusted','painted','scorched','frame','engine','viewport','loose','locker','blade','tip','armour','deck','wall'];out=[]
    air={}
    sand=[]
    for x in range(-size[0],size[0]+1):
        for z in range(-size[1],size[1]+1):
            h=sum(t*math.exp(-(((x-cx)/w)**2+((z-cz)/l)**2)) for cx,cz,w,l,t in drifts)+.8*math.sin(x*.11+z*.05)*math.sin(z*.09)*(.6)
            h=max(-2,math.floor(h+.5));v=min(0,h)
            if y.c.get((x,-1,z))=='deck': sand.append(-1);continue
            while v<h and (x,v,z) not in y.c: v+=1
            sand.append(v)
    for (x,v,z),b in y.c.items():
        if b!=AIR and v>=-3: out.append([x,v,z,keys.index(b),y.turns.get((x,v,z),0)])
    return {'size':size,'sand':sand,'blocks':out,'air':[list(p) for p,b in y.c.items() if b==AIR and p[1]==0]}
def walk(y,start):
    """Everywhere someone can get to on foot from outside, stepping up one block at a time and dropping at most three."""
    full=lambda p:y.solid(p) or (p[1]<0 and p not in y.c)
    ok=lambda x,v,z:full((x,v-1,z)) and not full((x,v,z)) and not full((x,v+1,z)) and y.c.get((x,v-1,z))!='locker'
    seen={start};q=deque(seen)
    while q:
        x,v,z=q.popleft()
        for a,c in((1,0),(-1,0),(0,1),(0,-1)):
            for d in(1,0,-1,-2,-3):
                p=(x+a,v+d,z+c)
                if abs(p[0])>50 or abs(p[2])>55 or p in seen or not ok(*p): continue
                if d==1 and full((x,v+2,z)): continue
                if d<0 and any(full((p[0],k,p[2])) for k in range(p[1],v+2)): continue
                seen.add(p);q.append(p);break
    return seen
def rooms(y):
    """Splits the inside into rooms at the doorways, and says which can be reached."""
    got=walk(y,(40,0,-50));cells={p for p in y.c if y.c[p]==AIR and p[1] in(0,6,12) and p not in y.doors and (y.solid((p[0],p[1]-1,p[2])) or p[1]==0)};out=[]
    while cells:
        s=[cells.pop()];q=list(s)
        while q:
            x,v,z=q.pop()
            for p in((x+1,v,z),(x-1,v,z),(x,v,z+1),(x,v,z-1)):
                if p in cells: cells.remove(p);q.append(p);s.append(p)
        if len(s)>=9: out.append((s[0][1],len(s),sum(p in got for p in s),tuple(sum(p[k] for p in s)//len(s) for k in(0,2))))
    return sorted(out)
KINDS=['air','hull','rusted','painted','scorched','frame','engine','viewport','loose','locker','blade','tip','armour','deck','wall']
def export(n,y):
    """For the game: how many, then x, y, z, kind and quarter turns of each, one byte apiece."""
    c={p:(b if b!='loose' or y.plain.get(p)=='loose' or p not in y.plain else y.plain[p]) for p,b in y.c.items()}
    os.makedirs('src/main/resources/data/arrakis/wreck',exist_ok=True)
    data=struct.pack('>i',len(c))+b''.join(struct.pack('>bbbbb',*p,KINDS.index(c[p]),y.turns.get(p,0)) for p in sorted(c))
    with open(f'src/main/resources/data/arrakis/wreck/{n}.bin.gz','wb') as f: f.write(gzip.compress(data,9,mtime=0))
SHIPS={}
for n,f,size in(('small',ornithopter,(29,23)),('medium',lighter,(34,30)),('large',hulk,(52,60))):
    y,d=f();export(n,y);SHIPS[n]=pack(y,d,size);P=[p for p in y.c if y.solid(p)];print(n,len(P),'blocks; x',min(p[0] for p in P),max(p[0] for p in P),'y',max(p[1] for p in P),'z',min(p[2] for p in P),max(p[2] for p in P),'lockers',sum(b=='locker' for b in y.c.values()),'loose',sum(b=='loose' for b in y.c.values()))
    if n=='large':
        for v,size_,reached,mid in rooms(y): print('  floor',v//6,'size',size_,'reachable',reached,'at',mid)
tex=json.load(open('run/wip/blocks/textures.json'));tex['sand']='data:image/png;base64,'+base64.b64encode(open('src/main/resources/assets/arrakis/textures/block/dune_sand.png','rb').read()).decode()
page=open('docs/wrecks/page.html').read().replace('/*TEXTURES*/',json.dumps(tex)).replace('/*MODELS*/',open('run/wip/blocks/models.json').read()).replace('/*SHIPS*/',json.dumps(SHIPS,separators=(',',':')))
open('docs/concepts/blocks.html','w').write(page)
