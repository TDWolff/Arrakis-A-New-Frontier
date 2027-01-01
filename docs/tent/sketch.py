"""Draws the sketches for 0.1.1 into docs/concepts/next-update.html: drum sand, the stilltent, the noise line and the passing worm. Writes nothing into the mod: build.py does that for the tent."""
import base64,io,json,math,random
from PIL import Image
A='src/main/resources/assets/arrakis/textures/'
def uri(im,f='PNG',**k): b=io.BytesIO();im.save(b,f,**k);return f'data:image/{f.lower()};base64,'+base64.b64encode(b.getvalue()).decode()
H=lambda c:tuple(int(c[i:i+2],16) for i in(1,3,5))
SAND=Image.open(A+'block/dune_sand.png').convert('RGB')
def drum(cols):
    """Packed sand: the grain of dune sand, pressed into soft broken ripples that run on from block to block."""
    c=[H(x) for x in cols];r=random.Random(4);im=Image.new('RGB',(16,16));g=sorted({SAND.getpixel((x,y)) for x in range(16) for y in range(16)})
    for x in range(16):
        for y in range(16):
            n=g.index(SAND.getpixel((x,y)));low=int(y+1.5*math.sin(x*math.pi/8))%8==2 and r.random()<.7
            im.putpixel((x,y),tuple((u+v)//2 for u,v in zip(c[0],c[1])) if low else c[(1,1,2,3)[n]])
    return im
DRUM={'a':drum(('#b57f54','#c68f60','#cc9566','#d39d6d')),'b':drum(('#984f38','#b0654a','#b76c50','#c27a5c')),'c':drum(('#742f26','#8f4234','#974a3a','#a55845'))}
def flat(col,d=8,seed=1):
    r=random.Random(seed);im=Image.new('RGB',(16,16));c=H(col)
    for p in range(256): k=r.choice((-d,0,0,d));im.putpixel((p%16,p//16),tuple(max(0,min(255,v+k)) for v in c))
    return im
win=Image.new('RGB',(16,16),H('#39b9c4'))
for x in range(16):
    for y in range(6): win.putpixel((x,y),H('#c9f6f0') if y>3 else H('#4a5560'))
def hide(cols,seed):
    """Heavy cloth with creases running down it."""
    r=random.Random(seed);c=[H(x) for x in cols];im=Image.new('RGB',(16,16))
    for x in range(16):
        lane=r.choice((1,2,2,2,3))
        for y in range(16): im.putpixel((x,y),c[max(0,min(3,lane+r.choice((-1,0,0,0,0,1))))])
    return im
SKINS={'':(('#1d1b1c','#2a2728','#343031','#433e3e'),('#262324','#353132','#423d3d','#524b4a'),('#141213','#1e1b1c','#272324','#322d2d')),
 '2':(('#55524f','#66625e','#736f6a','#858079'),('#66625e','#787369','#87827a','#98938a'),('#3f3c3a','#4c4946','#575450','#66625d'))}
T={'sand':SAND,**{n+k:hide(v[i],5+i) for k,v in SKINS.items() for i,n in enumerate(('hide','fold','panel'))},'rim':flat('#1c1a1b',4),'strap':flat('#121112',3),'edge':flat('#a5552b',8),'metal':flat('#a39a88',8),'win':win,'suit':flat('#24262c',5),'visor':flat('#39b9c4',6),**{'drum_'+k:v for k,v in DRUM.items()}}
def el(f,t,tex,near=0,rot=None): return {'f':f,'t':t,'x':tex,'n':near,**({'r':rot} if rot else {})}
# Measured in pixels, with the middle at x 8. 'n' marks what the look inside leaves out.
def shell():
    """A low shell of flat plates, tallest towards the back, running down to a metal nose."""
    Q=[];L,W,HI=46,12,17;Z=lambda t:-25+L*t
    def size(t): t=min(.995,max(.005,t));return W*(t/.45)**.4*((1-t)/.55)**.4*(1.0 if t<.45 else 1),HI*(t/.4)**.5*((1-t)/.6)**.75
    N=10;side=lambda k:math.pi*k/N
    def pt(t,k,out=0):
        # Every seam sweeps backwards on its way up.
        lean=.13*math.sin(math.pi*min(1,t*1.15))*math.sin(side(k));w,h=size(t-lean*.35);c=math.cos(side(k));n=math.sin(side(k))
        return [8+math.copysign(abs(c)**.8,c)*(w+out),1.4+max(0,n**.85*(h-1.4+out)),Z(t)-lean*L]
    def quad(p,x,uv,near): Q.append({'q':[[round(v,2) for v in q] for q in p],'x':x,'u':[[round(v/16,3) for v in q] for q in uv],'n':near})
    def strip(ta,tb,x,oa,ob,ks=range(N)):
        v=0
        for k in ks:
            p=[pt(ta,k,oa),pt(tb,k,ob),pt(tb,k+1,ob),pt(ta,k+1,oa)];d=math.dist(p[0],p[3]);quad(p,x,[[ta*L,v],[tb*L,v],[tb*L,v+d],[ta*L,v+d]],int(k>=N/2));v+=d
    # Folded cloth at the back: every fold overlaps the next.
    T0=[0,.07,.15,.23,.31,.39,.47,.55]
    for i in range(7): strip(T0[i],T0[i+1],'hide' if i%2 else 'fold',0,.9);strip(T0[i+1],T0[i+1]+.002,'rim',.9,0)
    strip(.55,.56,'rim',0,1.5);strip(.56,.6,'strap',1.5,1.5);strip(.6,.605,'rim',1.5,-.9)
    # The door, set back a little, with two soft creases.
    for a,b,o,q in((.605,.7,-.9,-.3),(.7,.79,-.3,-1),(.79,.88,-1,-.5),(.88,.96,-.5,-.3),(.96,1,-.3,0)): strip(a,b,'panel',o,q)
    # Hard rim around the foot.
    m=28;R=[]
    for i in range(m+1):
        t=.5-.5*math.cos(math.pi*i/m);R.append((size(t)[0]+.9,Z(t)))
    for sg in(1,-1):
        for i in range(m):
            (w0,z0),(w1,z1)=R[i],R[i+1];nose=z0>17.3;x='metal' if nose else 'rim';top=2.6 if nose else 2;e=.5 if nose else 0
            A,B=[8+sg*(w0+e),0,z0+e],[8+sg*(w1+e),0,z1+e];C,D=[8+sg*(w1+e-.6),top,z1+e-.3],[8+sg*(w0+e-.6),top,z0+e-.3];n=int(sg<0)
            quad([A,B,C,D],x,[[z0,0],[z1,0],[z1,2],[z0,2]],0);quad([D,C,[8+sg*max(0,w1-2.5),top,z1-.3],[8+sg*max(0,w0-2.5),top,z0-.3]],x,[[z0,2],[z1,2],[z1,5],[z0,5]],0)
            quad([[8,.3,z0],[8,.3,z1],[8+sg*w1,.3,z1],[8+sg*w0,.3,z0]],'rim',[[0,z0],[0,z1],[w1,z1],[w0,z0]],0)
    # The strap, from the tail over the top to the nose, with a thin rust edge.
    S=[pt(t,N/2,0) for t in [.1+.9*i/24 for i in range(25)]];S=[[y+.8,z] for _,y,z in S]
    for hw,lift,x in((2.4,0,'edge'),(1.9,.7,'strap')):
        for (y0,z0),(y1,z1) in zip(S,S[1:]):
            y0,y1=y0+lift,y1+lift;quad([[8-hw,y0,z0],[8-hw,y1,z1],[8+hw,y1,z1],[8+hw,y0,z0]],x,[[0,z0],[0,z1],[4,z1],[4,z0]],0)
            for g in(-1,1): quad([[8+g*hw,y0,z0],[8+g*hw,y1,z1],[8+g*hw,y1-1.4,z1],[8+g*hw,y0-1.4,z0]],'strap',[[z0,0],[z1,0],[z1,1.4],[z0,1.4]],0)
    w=size(1)[0]+1.3;E=[el([8-w,0,19.6],[8+w,3.4,21.9],'metal'),el([8-w*.55,1.1,21.7],[8+w*.55,2.1,22.3],'rim')]
    # How much water it has saved shows in the strap, where you can see it from in front.
    for i,x in((17,'win'),(18,'win'),(20,'metal'),(22,'metal')):
        (y0,z0),(y1,z1)=S[i],S[i+1];hw=1.2;k=.35 if x=='metal' else 0;y0,y1,z1=y0+1,y1+1+k*(y0-y1),z1-k*(z1-z0);quad([[8-hw,y0,z0],[8-hw,y1,z1],[8+hw,y1,z1],[8+hw,y0,z0]],x,[[2,2],[2,6],[6,6],[6,2]],0)
    return Q+E
SIZE=1.15
def grow(e):
    """Makes the whole shell bigger around its middle. The pixels of its textures stay as large as they were."""
    at=lambda p:[round(8+(p[0]-8)*SIZE,2),round(p[1]*SIZE,2),round(p[2]*SIZE,2)]
    if 'q' in e: return {**e,'q':[at(p) for p in e['q']],'u':[[round(v*SIZE,3) for v in p] for p in e['u']]}
    return {**e,'f':at(e['f']),'t':at(e['t'])}
SITTER=[el([4.2,6.8,-9.2],[11.8,14.2,-1.6],'suit'),el([5,8.6,-1.7],[11,11.4,-1.3],'visor'),el([4.4,.6,-7.4],[11.6,7,-3.6],'suit'),el([4.4,.6,-3.8],[7.8,3.8,7],'suit'),el([8.2,.6,-3.8],[11.6,3.8,7],'suit'),el([2,2,-6.8],[4.4,7,-4],'suit'),el([11.6,2,-6.8],[14,7,-4],'suit')]
PERSON=[el([26,0,-2],[29.8,12,2],'suit'),el([30.2,0,-2],[34,12,2],'suit'),el([26,12,-2],[34,24,2],'suit'),el([22,12,-2],[25.8,24,2],'suit'),el([34.2,12,-2],[38,24,2],'suit'),el([26,24,-4],[34,32,4],'suit'),el([27,26.5,4],[33,29,4.3],'visor')]
def shot(name,box): im=Image.open('docs/wiki/photos/'+name).convert('RGB');w,h=im.size;im=im.crop([int(v*s) for v,s in zip(box,(w,h,w,h))]);im.thumbnail((700,700));return uri(im,'JPEG',quality=80)
DATA={'tex':{k:uri(v) for k,v in T.items()},'shell':[grow(e) for e in shell()],'person':PERSON,'sitter':SITTER,'day':shot('thumper.jpg',(.35,.5,1,.95)),'night':shot('camp.jpg',(.3,.55,1,1))}
open('docs/concepts/next-update.html','w').write(open('docs/tent/page.html').read().replace('{{DATA}}',json.dumps(DATA)))
