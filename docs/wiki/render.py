"""Draws the mod's own block models at an angle, the way the inventory shows blocks."""
import json,math,os
import numpy as np
from PIL import Image
A='src/main/resources/assets/arrakis/'
CORNERS={'north':((1,1,0),(0,1,0),(0,0,0),(1,0,0)),'south':((0,1,1),(1,1,1),(1,0,1),(0,0,1)),'west':((0,1,0),(0,1,1),(0,0,1),(0,0,0)),'east':((1,1,1),(1,1,0),(1,0,0),(1,0,1)),'up':((0,1,0),(1,1,0),(1,1,1),(0,1,1)),'down':((0,0,1),(1,0,1),(1,0,0),(0,0,0))}
_t={}
def tex(n):
    n=n.split('/')[-1]
    if n not in _t: _t[n]=np.array(Image.open(A+f'textures/block/{n}.png').convert('RGBA')).astype(float)
    return _t[n]
def quads(name,at=(0,0,0)):
    """Every face of a model as four corners, their place on the texture, and the texture."""
    m=json.load(open(A+f'models/block/{name}.json'));T=m.get('textures',{});out=[];at=np.array(at,float)
    def real(k):
        while k.startswith('#'): k=T[k[1:]]
        return k
    if m.get('loader','').endswith('obj'):
        V=[];U=[];t=real(next(v for k,v in T.items() if k!='particle'))
        for l in open(A+'models/block/'+m['model'].split('/')[-1]):
            p=l.split()
            if not p: continue
            if p[0]=='v': V.append([float(x) for x in p[1:4]])
            elif p[0]=='vt': U.append([float(x) for x in p[1:3]])
            elif p[0]=='f': I=[[int(y) for y in x.split('/')[:2]] for x in p[1:]];out.append((np.array([V[i-1] for i,_ in I])+at,np.array([U[j-1] for _,j in I]),t))
        return out
    E=m.get('elements') or [{'from':[0,0,0],'to':[16,16,16],'faces':{f:{'texture':T.get('all') or T.get(f) or T.get('side') or T.get('particle')} for f in CORNERS}}]
    for e in E:
        f,t=e['from'],e['to'];x0,y0,z0=f;x1,y1,z1=t
        for n,F in e['faces'].items():
            P=np.array([[(t if c[i] else f)[i] for i in range(3)] for c in CORNERS[n]],float);r=e.get('rotation')
            if r:
                o=np.array(r['origin'],float);a=math.radians(r['angle']);i,j={'x':(1,2),'y':(2,0),'z':(0,1)}[r['axis']];q=P-o;c,s=math.cos(a),math.sin(a);p=q.copy();p[:,i]=q[:,i]*c-q[:,j]*s;p[:,j]=q[:,i]*s+q[:,j]*c;P=p+o
            u=F.get('uv') or {'north':[16-x1,16-y1,16-x0,16-y0],'south':[x0,16-y1,x1,16-y0],'west':[z0,16-y1,z1,16-y0],'east':[16-z1,16-y1,16-z0,16-y0],'up':[x0,z0,x1,z1],'down':[x0,16-z1,x1,16-z0]}[n]
            out.append((P/16+at,np.array([(u[0],u[1]),(u[2],u[1]),(u[2],u[3]),(u[0],u[3])])/16,real(F['texture'])))
    return out
def draw(parts,size=320,turn=45,tilt=30,ss=2,Q=None):
    Q=Q or [q for p in parts for q in quads(*p)];a,b=math.radians(turn),math.radians(tilt);ca,sa,cb,sb=math.cos(a),math.sin(a),math.cos(b),math.sin(b)
    def view(P): x=P[:,0]*ca-P[:,2]*sa;z=P[:,0]*sa+P[:,2]*ca;return np.stack([x,P[:,1]*cb-z*sb,P[:,1]*sb+z*cb],1)
    S=[(view(P),U,t,P) for P,U,t in Q];al=np.concatenate([s[0] for s in S]);lo,hi=al.min(0),al.max(0);N=size*ss;k=(N-4*ss)/max(hi[0]-lo[0],hi[1]-lo[1]);W=int((hi[0]-lo[0])*k)+4*ss;H=int((hi[1]-lo[1])*k)+4*ss
    img=np.zeros((H,W,4));dep=np.full((H,W),-1e9)
    for V,U,t,P in S:
        n=np.cross(P[1]-P[0],P[2]-P[0]);l=np.linalg.norm(n)
        if l<1e-9: continue
        n/=l
        if np.cross(V[1]-V[0],V[2]-V[0])[2]<0: n=-n
        shade=n[0]**2*.66+n[2]**2*.84+n[1]**2*(1 if n[1]>0 else .55);X=tex(t);h,w=X.shape[:2];sx=(V[:,0]-lo[0])*k+2*ss;sy=(hi[1]-V[:,1])*k+2*ss
        for i in range(1,len(V)-1):
            I=[0,i,i+1];x,y=sx[I],sy[I];d=(y[1]-y[2])*(x[0]-x[2])+(x[2]-x[1])*(y[0]-y[2])
            if abs(d)<1e-9: continue
            X0,X1=max(0,int(x.min())),min(W,int(x.max())+2);Y0,Y1=max(0,int(y.min())),min(H,int(y.max())+2);gx,gy=np.meshgrid(np.arange(X0,X1)+.5,np.arange(Y0,Y1)+.5)
            A_=((y[1]-y[2])*(gx-x[2])+(x[2]-x[1])*(gy-y[2]))/d;B=((y[2]-y[0])*(gx-x[2])+(x[0]-x[2])*(gy-y[2]))/d;C=1-A_-B;ok=(A_>=-1e-6)&(B>=-1e-6)&(C>=-1e-6);z=A_*V[I[0],2]+B*V[I[1],2]+C*V[I[2],2]
            u=np.clip(((A_*U[I[0],0]+B*U[I[1],0]+C*U[I[2],0])*w-1e-6).astype(int),0,w-1);v=np.clip(((A_*U[I[0],1]+B*U[I[1],1]+C*U[I[2],1])*h-1e-6).astype(int),0,h-1);c=X[v,u];ok&=(c[...,3]>60)&(z>dep[Y0:Y1,X0:X1]+1e-6);c=c.copy();c[...,:3]*=shade;c[...,3]=255;img[Y0:Y1,X0:X1][ok]=c[ok];dep[Y0:Y1,X0:X1][ok]=z[ok]
    return Image.fromarray(img.clip(0,255).astype('uint8')).resize((W//ss,H//ss),Image.LANCZOS)

KINDS=['','hull_plating_','rusted_hull_plating_','painted_hull_plating_','scorched_hull_plating_','hull_frame','ship_engine','ship_viewport_','loose_plating','ship_locker','wing_blade_','wing_blade_tip_','armour_plating_','deck_plating','ship_wall_']
def ship(tier,size,turn):
    """A whole wreck lying on the sand, from the file the game builds it from."""
    import gzip,struct
    d=gzip.open(f'src/main/resources/data/arrakis/wreck/{tier}.bin.gz').read();B={}
    for i in range(struct.unpack('>i',d[:4])[0]): x,y,z,k,t=struct.unpack('5b',d[4+i*5:9+i*5]);B[x,y,z]=(k,t)
    solid={p for p,(k,_) in B.items() if k in(1,2,3,4,8,9,12,13,14)};a=math.radians(turn);side=[('up',(0,1,0)),('south' if math.cos(a)>0 else 'north',(0,0,1 if math.cos(a)>0 else -1)),('east' if math.sin(a)>0 else 'west',(1 if math.sin(a)>0 else -1,0,0))]
    cache={};Q=[];R=max(max(abs(x),abs(z)) for (x,y,z),(k,_) in B.items() if k and y>=0)+2
    def add(p,m,only=None,spin=0):
        if (m,spin) not in cache:
            L=quads(m)
            for _ in range(spin): L=[(np.stack([1-P[:,2],P[:,1],P[:,0]],1),U,t) for P,U,t in L]
            cache[m,spin]=L
        for P,U,t in cache[m,spin]:
            if only is not None:
                n=np.cross(P[1]-P[0],P[2]-P[0]);c=P.mean(0)-.5
                if not any(np.dot(c,o)>.45 for o in only): continue
            Q.append((P+np.array(p,float),U,t))
    for p,(k,t) in B.items():
        if not k or p[1]<0: continue
        x,y,z=p;open_=[o for _,o in side if (x+o[0],y+o[1],z+o[2]) not in solid]
        if not open_: continue
        n=KINDS[k];h=(x*73856093^y*19349663^z*83492791)&1023
        if k in(10,11): add(p,n+str(t))
        elif k in(6,9): add(p,n,spin=t%4)
        elif k in(5,8): add(p,n)
        else: add(p,n+(str({1:[0,0,0,0,0,1,1,1,2,3][h%10],2:h%4,3:h%2,4:h%3,7:h%2,12:h%4,14:h%2}[k]) if n.endswith('_') else ''),open_)
    for x in range(-R,R+1):
        for z in range(-R,R+1):
            if math.hypot(x,z)<R+.5 and not((x,-1,z) in B and B[x,-1,z][0] and (x,0,z) in solid): add((x,-1,z),'dune_sand',[(0,1,0)])
    return draw(None,size,turn,28,1,Q)
