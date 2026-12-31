"""Draws the thatch bed: textures, models and icon. Writes them into the mod, and a preview into docs/concepts/thatch-bed.html."""
import base64,io,json,os,random
from PIL import Image
A='src/main/resources/assets/arrakis/'
R=lambda *h:[tuple(int(c[i:i+2],16) for i in(1,3,5)) for c in h]
S=R('#4a3a1c','#6b5629','#8c7338','#a98e4b','#c4aa63','#dbc583','#eddca6')
ROPE=R('#3b2614','#5d3d22','#7f5733','#a0764a')
def top():
    """Straw laid lengthwise, a little uneven, with a few strands across."""
    r=random.Random(3);im=Image.new('RGBA',(16,16));lane=[r.choice((2,3,3,4,4,5)) for _ in range(16)]
    for x in range(16):
        run=0;off=0
        for y in range(16):
            if run==0: run=r.randint(3,7);off=r.choice((-1,0,0,1))
            run-=1;i=lane[x]+off
            if run==0: i-=1
            im.putpixel((x,y),S[max(1,min(6,i))]+(255,))
    for x,y in((3,4),(4,5),(5,5),(10,11),(11,10),(12,10),(7,13),(8,13)): im.putpixel((x,y),S[6]+(255,))
    return im
def side():
    """The bundle from the side: long strands, darker underneath."""
    r=random.Random(5);im=Image.new('RGBA',(16,16))
    for y in range(16):
        x=0
        while x<16:
            n=r.randint(3,8);c=max(0,min(6,5-(y%8)//2+r.choice((-1,0,0,1))))
            for k in range(x,min(16,x+n)): im.putpixel((k,y),S[c if k<x+n-1 else max(0,c-1)]+(255,))
            x+=n
    return im
def end():
    """Cut ends of the straw."""
    r=random.Random(7);im=Image.new('RGBA',(16,16),S[2]+(255,))
    for y in range(0,16,2):
        for x in range(y//2%2,16,2):
            im.putpixel((x,y),S[r.choice((3,4,4,5))]+(255,))
            if y<15: im.putpixel((x,y+1),S[r.choice((2,2,3))]+(255,))
    return im
def rope():
    im=Image.new('RGBA',(16,16))
    for y in range(16):
        for x in range(16): im.putpixel((x,y),ROPE[(1,3,2,0)[(x+y)%4]]+(255,))
    return im
def icon():
    rows='''................
................
................
................
................
.oooo...........
oPPPpooooooooo..
oPRPpSsRSsSRsSo.
oPPPpsSRsSsRSso.
oPRPpSSRSsSRsSo.
oqqqqdDrdDdrdDo.
.oooooooooooooo.
................
................
................
................'''.split('\n')
    p={'o':S[0],'S':S[5],'s':S[3],'R':ROPE[2],'r':ROPE[0],'P':S[6],'p':S[4],'q':S[3],'d':S[2],'D':S[1]};im=Image.new('RGBA',(16,16))
    for y,l in enumerate(rows):
        assert len(l)==16,(y,len(l))
        for x,c in enumerate(l):
            if c in p: im.putpixel((x,y),p[c]+(255,))
    return im
IM={'thatch_top':top(),'thatch_side':side(),'thatch_end':end(),'thatch_rope':rope()}
for k,v in IM.items(): v.save(A+f'textures/block/{k}.png')
icon().save(A+'textures/item/thatch_bed.png')
def el(f,t,tex,skip=(),rot=None):
    (x0,y0,z0),(x1,y1,z1)=f,t;c=lambda u:[max(0,min(16,v)) for v in u]
    uv={'north':[16-x1,16-y1,16-x0,16-y0],'south':[x0,16-y1,x1,16-y0],'west':[z0,16-y1,z1,16-y0],'east':[16-z1,16-y1,16-z0,16-y0],'up':[x0,z0,x1,z1],'down':[x0,16-z1,x1,16-z0]}
    e={'from':f,'to':t,'faces':{n:{'uv':c(uv[n]),'texture':'#'+(tex if isinstance(tex,str) else tex[n])} for n in uv if n not in skip}}
    if rot: e['rotation']=rot
    if not rot and y0==0 and 'down' in e['faces']: e['faces']['down']['cullface']='down'
    return e
STRAW={'north':'end','south':'end','west':'side','east':'side','up':'top','down':'side'}
ACROSS={'north':'side','south':'side','west':'end','east':'end','up':'side','down':'side'}
def tuft(x,z,a): return el([x,1.5,z],[x+.7,4.6,z+.7],'top',('down',),{'origin':[x,1.5,z],'axis':'z','angle':a})
# The head lies to the north. Three fat bundles side by side, tied across, with a rolled pillow.
def half(head):
    s='south' if head else 'north';E=[]
    for i,(x0,x1,h) in enumerate(((.4,5.6,2.7),(5.2,10.8,3),(10.4,15.6,2.7))):
        z0,z1=(.6 if head else 0),(16 if head else 15.4);E.append(el([x0,0,z0],[x1,h,z1],STRAW,(s,)))
    for z in((8,) if head else(3,11)):
        E+= [el([.1,0,z],[5.8,3.05,z+1.2],'rope',('down',)),el([5,0,z],[11,3.35,z+1.2],'rope',('down',)),el([10.2,0,z],[15.9,3.05,z+1.2],'rope',('down',))]
    if head: E+=[el([1.2,2.7,1.4],[14.8,4.6,5],ACROSS,('down',)),el([4,2.6,1.1],[5.2,4.95,5.3],'rope',('down',)),el([10.8,2.6,1.1],[12,4.95,5.3],'rope',('down',)),tuft(1.6,.8,22.5),tuft(13.6,1,-22.5)]
    else: E+=[tuft(1.4,14.2,22.5),tuft(8,14.6,22.5),tuft(14,14,-22.5)]
    return E
T={'top':'thatch_top','side':'thatch_side','end':'thatch_end','rope':'thatch_rope'};M={'head':half(True),'foot':half(False)}
def w(p,o): os.makedirs(os.path.dirname(p),exist_ok=True);open(p,'w').write(json.dumps(o,indent=2)+'\n')
for n,e in M.items(): w(A+f'models/block/thatch_bed_{n}.json',{'parent':'minecraft:block/block','textures':{**{k:'arrakis:block/'+v for k,v in T.items()},'particle':'arrakis:block/thatch_top'},'elements':e})
w(A+'blockstates/thatch_bed.json',{'variants':{f'facing={f},part={p}':{'model':'arrakis:block/thatch_bed_'+p,'y':y} for f,y in(('north',0),('east',90),('south',180),('west',270)) for p in('head','foot')}})
w(A+'models/item/thatch_bed.json',{'parent':'minecraft:item/generated','textures':{'layer0':'arrakis:item/thatch_bed'}})
def uri(im): b=io.BytesIO();im.save(b,'PNG');return 'data:image/png;base64,'+base64.b64encode(b.getvalue()).decode()
tex={k:uri(IM[v]) for k,v in T.items()};tex['rock']=uri(Image.open(A+'textures/block/desert_rock.png'));fibre=uri(Image.open(A+'textures/item/desert_fibre.png'))
page='''<!DOCTYPE html>
<html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Thatch bed</title>
<style>*{box-sizing:border-box}body{margin:0;background:#d9a566;color:#2a1812;font:17px/1.5 Barlow,system-ui,sans-serif}.w{max-width:900px;margin:auto;padding:24px 16px}h1,h2{line-height:1.1;margin:0 0 8px}h2{margin-top:32px}p{max-width:62ch;margin:6px 0}canvas{display:block;width:100%;height:min(56vh,460px);background:#dcc49a;cursor:grab;touch-action:pan-y}.c{display:flex;align-items:center;gap:16px}.g{display:grid;grid-template-columns:repeat(2,56px);gap:3px;background:#c6c6c6;padding:6px}.s{width:56px;height:56px;background:#8b8b8b;box-shadow:inset 2px 2px #373737,inset -2px -2px #fff}.s img{width:56px;height:56px;padding:4px;image-rendering:pixelated}</style></head><body><main class="w">
<h1>Thatch bed</h1><p>A thin mat of desert fibre bundles tied together, with a small rolled pillow. It works like any bed: you can sleep through the night, and you come back here when you die. Drag to turn it.</p><canvas id="v"></canvas>
<h2>Recipe</h2><div class="c"><div class="g">'''+f'<div class="s"><img alt="desert fibre" src="{fibre}"></div>'*6+f'''</div><b style="font-size:28px">→</b><div class="s"><img alt="thatch bed" src="{uri(icon())}"></div></div><p>6 desert fibre, in the shape of a door.</p></main>
<script src="https://cdnjs.cloudflare.com/ajax/libs/three.js/r128/three.min.js"></script><script>
const X={json.dumps(tex)},M={json.dumps(M)};'''+'''
const T=THREE,c=document.getElementById('v'),R=new T.WebGLRenderer({canvas:c,antialias:true}),S=new T.Scene(),C=new T.PerspectiveCamera(30,1,.1,100);R.setClearColor('#dcc49a');R.setPixelRatio(Math.min(devicePixelRatio,2));
const sh={up:1,down:.55,north:.84,south:.84,east:.68,west:.68},mt={},tx={};for(const k in X){tx[k]=new T.TextureLoader().load(X[k],()=>draw());tx[k].magFilter=tx[k].minFilter=T.NearestFilter}
const mat=(k,f)=>mt[k+f]??=new T.MeshBasicMaterial({map:tx[k],color:new T.Color(sh[f],sh[f],sh[f]),side:T.DoubleSide});
const K={north:[[1,1,0],[0,1,0],[0,0,0],[1,0,0]],south:[[0,1,1],[1,1,1],[1,0,1],[0,0,1]],west:[[0,1,0],[0,1,1],[0,0,1],[0,0,0]],east:[[1,1,1],[1,1,0],[1,0,0],[1,0,1]],up:[[0,1,0],[1,1,0],[1,1,1],[0,1,1]],down:[[0,0,1],[1,0,1],[1,0,0],[0,0,0]]};
function add(m,x,y,z){for(const e of m){const h=new T.Group();for(const f in e.faces){const F=e.faces[f],g=new T.BufferGeometry(),P=K[f].map(q=>q.map((v,i)=>(v?e.to:e.from)[i]/16-.5)),[a,b,d,k]=F.uv.map(v=>v/16);g.setAttribute('position',new T.Float32BufferAttribute(P.flat(),3));g.setAttribute('uv',new T.Float32BufferAttribute([a,1-b,d,1-b,d,1-k,a,1-k],2));g.setIndex([0,3,2,0,2,1]);h.add(new T.Mesh(g,mat(F.texture.slice(1),f)))}const o=new T.Group();if(e.rotation){const p=e.rotation.origin.map(v=>v/16-.5);h.position.set(-p[0],-p[1],-p[2]);const r=new T.Group();r.position.set(...p);r.rotation[e.rotation.axis]=e.rotation.angle*Math.PI/180;r.add(h);o.add(r)}else o.add(h);o.position.set(x,y,z);S.add(o)}}
add(M.head,0,0,-.5);add(M.foot,0,0,.5);const full=[{from:[0,0,0],to:[16,16,16],faces:Object.fromEntries(Object.keys(K).map(f=>[f,{uv:[0,0,16,16],texture:'#rock'}]))}];for(let x=-1;x<2;x++)for(let z=-1.5;z<2;z++)add(full,x,-1,z);
let yaw=.7,p=.5,d;function draw(){const b=c.getBoundingClientRect();R.setSize(b.width,b.height,false);C.aspect=b.width/b.height;C.updateProjectionMatrix();const D=6*Math.max(1,1.2/C.aspect);C.position.set(Math.sin(yaw)*Math.cos(p)*D,Math.sin(p)*D-.3,Math.cos(yaw)*Math.cos(p)*D);C.lookAt(0,-.3,0);R.render(S,C)}
c.onpointerdown=e=>{d=[e.clientX,e.clientY];c.setPointerCapture(e.pointerId)};c.onpointerup=()=>d=null;c.onpointermove=e=>{if(!d)return;yaw-=(e.clientX-d[0])*.01;p=Math.max(-.2,Math.min(1.4,p+(e.clientY-d[1])*.008));d=[e.clientX,e.clientY];draw()};addEventListener('resize',draw);draw();
</script></body></html>
'''
open('docs/concepts/thatch-bed.html','w').write(page)
