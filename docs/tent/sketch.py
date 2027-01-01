"""Draws the sketches for 0.1.1 into docs/concepts/next-update.html: drum sand, the stilltent, the noise line and the passing worm. Writes nothing into the mod."""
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
def cloth(cols,seed):
    r=random.Random(seed);c=[H(x) for x in cols];im=Image.new('RGB',(16,16))
    for y in range(16):
        for x in range(16): im.putpixel((x,y),c[1 if (x+y)%2 and r.random()<.55 else 2])
    for y in(0,8): 
        for x in range(16): im.putpixel((x,y),c[0 if x%3 else 3])
    return im
def flat(col,d=8,seed=1):
    r=random.Random(seed);im=Image.new('RGB',(16,16));c=H(col)
    for p in range(256): k=r.choice((-d,0,0,d));im.putpixel((p%16,p//16),tuple(max(0,min(255,v+k)) for v in c))
    return im
win=Image.new('RGB',(16,16),H('#39b9c4'))
for x in range(16):
    for y in range(6): win.putpixel((x,y),H('#c9f6f0') if y>3 else H('#4a5560'))
T={'sand':SAND,'cloth':cloth(('#7d6a50','#a08a68','#aa9471','#bda883'),3),'rib':flat('#3a332b'),'lip':flat('#55493a'),'dark':flat('#15120f',2),'win':win,'suit':flat('#24262c',5),'skin':flat('#b98a63',5),'visor':flat('#39b9c4',6),**{'drum_'+k:v for k,v in DRUM.items()}}
def el(f,t,tex,near=0,rot=None): return {'f':f,'t':t,'x':tex,'n':near,**({'r':rot} if rot else {})}
# Two blocks long (z from -16 to 16), one wide. 'near' parts are left out of the look inside.
def arch():
    E=[el([0,0,-15],[16,.6,15],'lip')];steps=((0,8,0),(1.2,12,8),(3.4,15,12),(5.8,16.6,15))
    for z0,z1,o,x in [(-14.5,14.5,0,'cloth')]+[(z,z+1.4,.6,'rib') for z in(-15,-5.4,4.2,13.6)]:
        for i,(ix,y1,y0) in enumerate(steps):
            j=ix+2.6 if i<3 else 8;E+=[el([ix-o,y0,z0],[j,y1+o,z1],x,1),el([16-j,y0,z0],[16-ix+o,y1+o,z1],x)]
    # A round mouth that pulls shut, like a knot.
    E+=[el([1.4,.6,14.4],[14.6,12,14.9],'cloth',0),el([4,11,14.4],[12,15.4,14.9],'cloth',0),el([4,1,14.9],[12,11,15.6],'lip'),el([5.2,2.2,15.3],[10.8,9.8,15.9],'rib'),el([6.6,3.8,15.6],[9.4,8.2,16.1],'dark'),el([1.4,.6,-14.9],[14.6,12,-14.4],'cloth'),el([4,11,-14.9],[12,15.4,-14.4],'cloth')]
    E+=[el([-1.5,1.4,-3.2],[0,6,2.2],'rib',1),el([-1.9,2,-2.4],[-1.3,5.4,1.4],'win',1)]
    for x in(-2.6,17.4):
        for z in(-14,13): E.append(el([x,0,z],[x+1.2,2,z+1.2],'rib',x<0))
    return E
def ridge():
    E=[el([-.5,0,-15],[16.5,.6,15],'lip')];a=22.5;h=19
    for z0,z1,o,x in [(-14.5,14.5,0,'cloth')]+[(z,z+1.3,.5,'rib') for z in(-15,-5.3,4.1,13.7)]:
        E+=[el([.2-o,0,z0],[1+o,h,z1],x,1,{'o':[.6,0,0],'a':-a}),el([15-o,0,z0],[15.8+o,h,z1],x,0,{'o':[15.4,0,0],'a':a})]
    E+=[el([7.2,17.1,-16],[8.8,18.4,16.2],'rib')]
    for z in(14.3,-14.6):
        for k in range(8): E.append(el([1.2+k*.9,.6+k*2.1,z],[14.8-k*.9,2.7+k*2.1,z+.4],'cloth'))
    E+=[el([5.4,.6,14.6],[10.6,9.6,15.3],'lip'),el([6.6,.8,14.9],[9.4,8.4,15.6],'dark'),el([1.2,3,-3],[2.4,7,2],'rib',1,{'o':[.6,0,0],'a':-a}),el([-.9,3.4,-2.4],[0,6.6,1.4],'win',1,{'o':[.6,0,0],'a':-a})]
    return E
SITTER=[el([4.2,6.8,-9.2],[11.8,14.2,-1.6],'suit'),el([5,8.6,-1.7],[11,11.4,-1.3],'visor'),el([4.4,.6,-7.4],[11.6,7,-3.6],'suit'),el([4.4,.6,-3.8],[7.8,3.8,7],'suit'),el([8.2,.6,-3.8],[11.6,3.8,7],'suit'),el([2,2,-6.8],[4.4,7,-4],'suit'),el([11.6,2,-6.8],[14,7,-4],'suit')]
def shot(name,box): im=Image.open('docs/wiki/photos/'+name).convert('RGB');w,h=im.size;im=im.crop([int(v*s) for v,s in zip(box,(w,h,w,h))]);im.thumbnail((700,700));return uri(im,'JPEG',quality=80)
DATA={'tex':{k:uri(v) for k,v in T.items()},'arch':arch(),'ridge':ridge(),'sitter':SITTER,'day':shot('thumper.jpg',(.35,.5,1,.95)),'night':shot('camp.jpg',(.3,.55,1,1))}
open('docs/concepts/next-update.html','w').write(open('docs/tent/page.html').read().replace('{{DATA}}',json.dumps(DATA)))
