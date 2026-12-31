"""Draws the tuber farm: damp sand, its thatch cover and the plants at each stage. Writes them into the mod, and a preview into docs/concepts/tuber-farm.html."""
import base64,io,json,math,os,random
from PIL import Image
A='src/main/resources/assets/arrakis/'
tex=lambda n:Image.open(A+f'textures/block/{n}.png').convert('RGBA')
IM={n:tex(n) for n in('dune_sand','desert_rock','thatch_top','thatch_side','sand_tuber_plant')}
def damp(wet,seed=4):
    """Dune sand gone dark with water. As it dries, pale crumbs spread through it until the last dark spots are gone."""
    r=random.Random(seed);im=IM['dune_sand'].copy();spots=[(r.uniform(0,16),r.uniform(0,16)) for _ in range(5)]
    for y in range(16):
        for x in range(16):
            near=min(math.hypot(min(abs(x-a),16-abs(x-a)),min(abs(y-b),16-abs(y-b))) for a,b in spots)/6+r.uniform(-.22,.22)
            c=im.getpixel((x,y))[:3];k=.6+r.choice((-.05,0,0,0,.04))
            if near>wet: k=1
            elif near>wet-.2: k=.8
            im.putpixel((x,y),tuple(int(p*k*q) for p,q in zip(c,(1,.95,.9) if k<1 else (1,1,1)))+(255,))
    return im
IM['damp']=damp(9);IM['drying']=damp(.62)
Q=[]
def quad(out,t,P,uv,light=1,mid=None):
    a,b,c=P[0],P[1],P[2];u=[b[i]-a[i] for i in range(3)];v=[c[i]-a[i] for i in range(3)];n=[u[1]*v[2]-u[2]*v[1],u[2]*v[0]-u[0]*v[2],u[0]*v[1]-u[1]*v[0]];l=math.sqrt(sum(k*k for k in n)) or 1;n=[k/l for k in n]
    # Light each face by the way it points, away from the middle of its box.
    if mid and sum(n[i]*(sum(p[i] for p in P)/4-mid[i]) for i in range(3))<0: n=[-k for k in n];P=P[::-1];uv=uv[::-1]
    s=(n[0]*n[0]*.68+n[2]*n[2]*.84+n[1]*n[1]*(1 if n[1]>0 else .55))*light
    out.setdefault(t,[]).append([[round(k,4) for p in P for k in p],[round(k,4) for p in uv for k in p],round(s,3)])
FACES={'north':((1,1,0),(0,1,0),(0,0,0),(1,0,0)),'south':((0,1,1),(1,1,1),(1,0,1),(0,0,1)),'west':((0,1,0),(0,1,1),(0,0,1),(0,0,0)),'east':((1,1,1),(1,1,0),(1,0,0),(1,0,1)),'up':((0,1,0),(1,1,0),(1,1,1),(0,1,1)),'down':((0,0,1),(1,0,1),(1,0,0),(0,0,0))}
def turn(p,rot):
    o,ax,a=rot;a=math.radians(a);i,j={'x':(1,2),'y':(2,0),'z':(0,1)}[ax];p=list(p);A_,B=p[i]-o[i],p[j]-o[j]
    p[i]=o[i]+A_*math.cos(a)-B*math.sin(a);p[j]=o[j]+A_*math.sin(a)+B*math.cos(a);return p
def box(out,f,t,texture,at=(0,0,0),light=1,skip=(),uv=None,rot=None):
    M=[(f[i]+t[i])/2 for i in range(3)]
    if rot: M=turn(M,rot)
    M=[M[i]/16-.5+at[i] for i in range(3)]
    for n,cs in FACES.items():
        if n in skip: continue
        P=[[(t if c[i] else f)[i] for i in range(3)] for c in cs]
        if rot: P=[turn(p,rot) for p in P]
        x0,y0,z0=f;x1,y1,z1=t;u=(uv or {}).get(n) or {'north':[16-x1,16-y1,16-x0,16-y0],'south':[x0,16-y1,x1,16-y0],'west':[z0,16-y1,z1,16-y0],'east':[16-z1,16-y1,16-z0,16-y0],'up':[x0,z0,x1,z1],'down':[x0,16-z1,x1,16-z0]}[n]
        quad(out,texture if isinstance(texture,str) else texture[n],[[p[i]/16-.5+at[i] for i in range(3)] for p in P],[(u[0]/16,1-u[1]/16),(u[2]/16,1-u[1]/16),(u[2]/16,1-u[3]/16),(u[0]/16,1-u[3]/16)],light,M)
def block(out,t,at,light=1,skip=()): box(out,(0,0,0),(16,16,16),t,at,light,skip)
def model(out,name,at,light=1):
    m=json.load(open(A+f'models/block/{name}.json'))
    while 'elements' not in m: m={**json.load(open(A+'models/block/'+m['parent'].split('/')[-1]+'.json')),'textures':{}} 
    T={k:v.split('/')[-1] for k,v in m['textures'].items()}
    for v in T.values(): IM.setdefault(v,tex(v))
    for e in m['elements']:
        ro=e.get('rotation');box(out,e['from'],e['to'],{n:T[F['texture'][1:]] for n,F in e['faces'].items()} | {n:None for n in FACES if n not in e['faces']},at,light,[n for n in FACES if n not in e['faces']],{n:F.get('uv') for n,F in e['faces'].items()},(ro['origin'],ro['axis'],ro['angle']) if ro else None)
# ---- the plant ----
def mul(a,b): return [[sum(a[i][k]*b[k][j] for k in range(4)) for j in range(4)] for i in range(4)]
tr=lambda x,y,z:[[1,0,0,x],[0,1,0,y],[0,0,1,z],[0,0,0,1]]
def ry(a): c,s=math.cos(a),math.sin(a);return [[c,0,s,0],[0,1,0,0],[-s,0,c,0],[0,0,0,1]]
def rx(a): c,s=math.cos(a),math.sin(a);return [[1,0,0,0],[0,c,-s,0],[0,s,c,0],[0,0,0,1]]
REG={'leaf':(0,.5),'edge':(.5,.5),'root':(0,0)}
def limb(out,m,w,h,d,y,k,at,light):
    c=[(sx*w/2,y+sy*h/2,sz*d/2,1) for sx in(-1,1) for sy in(-1,1) for sz in(-1,1)];V=[[sum(m[i][j]*p[j] for j in range(4))/16+(at[i]-(.5 if i==1 else 0)) for i in range(3)] for p in c];u,v=REG[k]
    for q in((0,1,3,2),(4,6,7,5),(0,4,5,1),(2,3,7,6),(0,2,6,4),(1,5,7,3)): quad(out,'sand_tuber_plant',[V[i] for i in q],[(u+.03,v+.03),(u+.47,v+.03),(u+.47,v+.47),(u+.03,v+.47)],light,[sum(p[i] for p in V)/8 for i in range(3)])
def ring(out,n,length,lean,turn,at,light,base=.6,w=2.2,tip=True):
    for i in range(n):
        m=mul(mul(tr(0,base,0),ry(i/n*math.tau+turn)),rx(lean));limb(out,m,w,length,.6,length/2,'leaf',at,light)
        if tip: limb(out,mul(mul(m,tr(0,length,0)),rx(.55)),w*.64,1.8,.5,.8,'edge',at,light)
def plant(out,stage,at,light=1):
    """Two leaves, then a small tuft, then a full ring, and at last the root pushing up out of the sand."""
    I=tr(0,0,0)
    if stage==0: ring(out,2,2.0,.5,.4,at,light,.2,1.1,False)
    if stage==1: ring(out,5,3.2,.75,.2,at,light,.2,1.5)
    if stage==2: ring(out,8,4.4,1.1,0,at,light,.6,2);ring(out,4,3.4,.5,.4,at,light,.6,1.8)
    if stage==3:
        limb(out,I,5.4,2.6,5.4,.7,'root',at,light);limb(out,I,3.6,1.3,3.6,2.4,'root',at,light);ring(out,8,5.6,1.12,0,at,light,1.8);ring(out,8,4.4,.62,.4,at,light,1.8)
def cover(out,at,light=1):
    """Straw laid round the plant, held down by its own weight, a little ragged at the edges."""
    for f,t in(((-.3,16,-.2),(16.2,17.1,5.4)),((.1,16,10.6),(16.3,17.2,16.3)),((-.2,16,5.2),(5.3,16.9,10.8)),((10.7,16,5.2),(16.2,17,10.8))): box(out,f,t,{n:'thatch_top' if n in('up','down') else 'thatch_side' for n in FACES},at,light,('down',),{'up':[max(0,f[0]),max(0,f[2]),min(16,t[0]),min(16,t[2])]}|{n:[0,2,min(16,max(t[0]-f[0],t[2]-f[2])),3] for n in('north','south','east','west')})
    for x,z,a in((3,2,25),(12.5,3,-25),(2,13,-20),(13,12.5,20)): box(out,(x,16.4,z),(x+.7,18.6,z+.7),'thatch_top',at,light,('down',),{n:[2,2,3,5] for n in FACES},((x,16.4,z),'z',a))
def farm(stage):
    o={};SH=.62;plots={(-2,-1):'damp',(-1,-1):'damp',(0,-1):'damp',(-2,1):'cover',(-1,1):'cover',(2,0):'damp',(4,0):'damp',(3,1):'damp'}
    for x in range(-4,6):
        for z in range(-3,4):
            shade=SH if -3<=x<=1 and z<=-1 else 1;p=plots.get((x,z));edge=[n for n,c in(('west',x==-4),('east',x==5),('north',z==-3),('south',z==3)) if not c]
            block(o,'damp' if p else 'desert_rock',(x,-1,z),shade,edge+['down'])
            if p=='cover': cover(o,(x,-1,z),shade)
            if p: plant(o,stage,(x,0,z),shade)
    # A ledge of rock over the back row.
    for x in range(-3,2):
        for y in range(0,3): block(o,'desert_rock',(x,y,-3),.8 if y<2 else 1)
        for z in(-2,-1): block(o,'desert_rock',(x,2,z),1)
    model(o,'dew_collector',(3,0,0));model(o,'dew_collector_water_'+('16' if stage!=1 else '8'),(3,0,0))
    return o
def close(t,stage=None,covered=False):
    o={};block(o,t,(0,-1,0))
    if covered: cover(o,(0,-1,0))
    if stage is not None: plant(o,stage,(0,0,0))
    return o
SAND=[('Dune sand','Nothing grows in it.',close('dune_sand')),('Damp sand','Sneak and pour one drink on dune sand. It goes dark straight away.',close('damp')),('Drying out','Pale patches spread while the sun is on it. Pour again to save it.',close('drying')),('Thatch cover','1 desert fibre keeps the sun off. It wears out with the harvest.',close('damp',None,True))]
GROW=[('Just planted','A sand tuber pushed into the sand.',close('damp',0)),('After the first night','A small tuft of leaves.',close('damp',1)),('Second day','A full ring of leaves, but no root yet.',close('damp',2)),('Ripe','The root pushes up out of the sand. Break it for 3 or 4 tubers.',close('damp',3))]
STAGE=['Planted','First night','Second day','Ripe']
def uri(im): b=io.BytesIO();im.save(b,'PNG');return 'data:image/png;base64,'+base64.b64encode(b.getvalue()).decode()
D={'farm':[farm(i) for i in range(4)],'sand':[c for *_,c in SAND],'grow':[c for *_,c in GROW]}
D['tex']={k:uri(v) for k,v in IM.items()}  # Last, since models bring their own textures along.
cards=lambda k,L:''.join(f'<div><canvas class="one" data-k="{k}" data-i="{i}"></canvas><h3>{t}</h3><p>{d}</p></div>' for i,(t,d,_) in enumerate(L))
open('docs/concepts/tuber-farm.html','w').write('''<!DOCTYPE html>
<html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Growing sand tubers, rough sketch</title>
<style>:root{--ink:#2a1812;--pale:#f3dcb4}*{box-sizing:border-box;min-width:0}body{margin:0;background:#d9a566;color:var(--ink);font:17px/1.5 Barlow,system-ui,sans-serif}.w{max-width:1100px;margin:auto;padding:24px 16px}h1,h2,h3{line-height:1.1;margin:0}h2{margin-top:36px}h3{font-size:19px;margin-top:10px}p{margin:6px 0;max-width:68ch}canvas{display:block;width:100%;background:#dcc49a;cursor:grab;touch-action:pan-y}#farm{height:min(62vh,560px)}.one{height:210px}.g{display:grid;grid-template-columns:repeat(auto-fill,minmax(230px,1fr));gap:24px;margin-top:16px}.row{display:flex;flex-wrap:wrap;gap:8px;margin:16px 0 12px}button{font:inherit;font-weight:700;min-height:44px;padding:6px 16px;border:2px solid var(--ink);background:var(--pale);color:var(--ink);cursor:pointer}button[aria-pressed=true]{background:var(--ink);color:var(--pale)}:focus-visible{outline:3px solid #1f6fd6;outline-offset:2px}li{margin:6px 0;max-width:68ch}</style></head><body><main class="w">
<h1>Growing sand tubers</h1><p>How growing works in the game. Drag to turn.</p>
<div class="row" id="t"></div><canvas id="farm"></canvas>
<p>Three ways to keep the sand damp: in the shade of a rock (back), under a thatch cover in the open (front), and beside a dew collector, which waters the four blocks around it every night (right).</p>
<h2>The sand</h2><div class="g">'''+cards('sand',SAND)+'''</div>
<h2>The plant</h2><div class="g">'''+cards('grow',GROW)+'''</div>
<h2>The rules</h2><ul><li>One drink from a jug makes one block of dune sand damp, and lasts one harvest if it stays out of the sun.</li><li>Full sun dries it in about 4 minutes. The plant stops growing but does not die.</li><li>It ripens after 2 nights and gives 3 or 4 tubers.</li><li>Scrub bushes grow the same way from a stick, so fibre and sticks never run out.</li><li>Worms smash farms on open sand. Carry sand up to your rock to be safe.</li></ul></main>
<script src="https://cdnjs.cloudflare.com/ajax/libs/three.js/r128/three.min.js"></script><script>
const D='''+json.dumps(D,separators=(',',':'))+''',STAGE='''+json.dumps(STAGE)+''';
const T=THREE,R=new T.WebGLRenderer({antialias:true,preserveDrawingBuffer:true}),tx={},V=[];R.setClearColor('#dcc49a');
for(const k in D.tex){const t=tx[k]=new T.TextureLoader().load(D.tex[k]);t.magFilter=T.NearestFilter;t.minFilter=T.NearestMipmapLinearFilter}
function scene(m){const s=new T.Scene();for(const k in m){const p=[],u=[],c=[],i=[];for(const[P,U,l]of m[k]){const n=p.length/3;p.push(...P);u.push(...U);for(let q=0;q<4;q++)c.push(l,l,l);i.push(n,n+1,n+2,n,n+2,n+3)}const g=new T.BufferGeometry();g.setAttribute('position',new T.Float32BufferAttribute(p,3));g.setAttribute('uv',new T.Float32BufferAttribute(u,2));g.setAttribute('color',new T.Float32BufferAttribute(c,3));g.setIndex(i);s.add(new T.Mesh(g,new T.MeshBasicMaterial({map:tx[k],vertexColors:true,side:T.DoubleSide,alphaTest:.4})))}return s}
function view(c,s,dist,mid,yaw,pitch){const v={c,s,dist,mid,yaw,pitch,cam:new T.PerspectiveCamera(30,1,.1,200),x:c.getContext('2d')};let d;c.onpointerdown=e=>{d=[e.clientX,e.clientY];c.setPointerCapture(e.pointerId)};c.onpointerup=c.onpointercancel=()=>d=null;c.onpointermove=e=>{if(!d)return;v.yaw-=(e.clientX-d[0])*.01;v.pitch=Math.max(.05,Math.min(1.4,v.pitch+(e.clientY-d[1])*.008));d=[e.clientX,e.clientY];draw(v)};V.push(v);return v}
function draw(v){const b=v.c.getBoundingClientRect(),q=Math.min(devicePixelRatio,2),w=Math.round(b.width*q),h=Math.round(b.height*q);if(!w)return;v.c.width=w;v.c.height=h;R.setSize(w,h,false);v.cam.aspect=w/h;v.cam.updateProjectionMatrix();const d=v.dist*Math.max(1,1.3/v.cam.aspect),[a,y,z]=v.mid;v.cam.position.set(a+Math.sin(v.yaw)*Math.cos(v.pitch)*d,y+Math.sin(v.pitch)*d,z+Math.cos(v.yaw)*Math.cos(v.pitch)*d);v.cam.lookAt(a,y,z);R.render(v.s,v.cam);v.x.drawImage(R.domElement,0,0)}
const F=D.farm.map(scene),main=view(document.getElementById('farm'),F[3],17,[.6,-.4,0],.45,.55);
STAGE.forEach((n,i)=>{const b=document.createElement('button');b.textContent=n;b.setAttribute('aria-pressed',i===3);b.onclick=()=>{main.s=F[i];[...document.getElementById('t').children].forEach((o,k)=>o.setAttribute('aria-pressed',k===i));draw(main)};document.getElementById('t').append(b)});
document.querySelectorAll('.one').forEach(c=>view(c,scene(D[c.dataset.k][c.dataset.i]),4.2,[0,-.72,0],.6,.6));
const all=()=>V.forEach(draw);addEventListener('resize',all);Promise.all(Object.values(D.tex).map(u=>{const i=new Image();i.src=u;return i.decode()})).then(()=>setTimeout(all,80));
</script></body></html>
''')

# ---- the game's own files ----
def w(p,o): os.makedirs(os.path.dirname(p),exist_ok=True);open(p,'w').write(json.dumps(o,indent=2)+'\n')
for n,k in(('damp_sand','damp'),('drying_sand','drying')):
    IM[k].save(A+f'textures/block/{n}.png');w(A+f'models/block/{n}.json',{'parent':'minecraft:block/cube_all','textures':{'all':'arrakis:block/'+n}})
E=[]
def element(f,t,texture,skip=(),uv=None,rot=None):
    # Neighbours must not overlap, or their straw would flicker.
    if not rot: f,t=[[v if i==1 else max(0,min(16,v)) for i,v in enumerate(p)] for p in(f,t)]
    e={'from':f,'to':t,'faces':{n:{'uv':[max(0,min(16,round(v,2))) for v in uv[n]],'texture':'#'+(texture if isinstance(texture,str) else texture[n]).split('_')[-1]} for n in FACES if n not in skip and n in uv}}
    if rot: e['rotation']={'origin':rot[0],'axis':rot[1],'angle':22.5 if rot[2]>0 else -22.5}
    E.append(e)
drawn=box;box=lambda out,f,t,texture,at,light,skip,uv,rot=None:element(f,t,texture,skip,uv,rot)
cover(None,None);box=drawn
w(A+'models/block/thatch_cover.json',{'parent':'minecraft:block/block','textures':{'top':'arrakis:block/thatch_top','side':'arrakis:block/thatch_side','particle':'arrakis:block/thatch_top'},'elements':E})
turns=lambda m:[{'model':'arrakis:block/'+m,'y':y} for y in(0,90,180,270)]
w(A+'blockstates/damp_sand.json',{'multipart':[{'when':{'wetness':str(i)},'apply':turns(m)} for i,m in enumerate(('dune_sand','drying_sand','damp_sand'))]+[{'when':{'covered':'true'},'apply':turns('thatch_cover')}]})
def obj(name,body,tex): 
    open(A+f'models/block/{name}.obj','w').write(body);m=json.load(open(A+f'models/block/{tex[0]}.json'));m['model']=f'arrakis:models/block/{name}.obj';w(A+f'models/block/{name}.json',m)
for s in range(3):
    o={};plant(o,s,(0,0,0));V=[];U=[];F=[]
    for P,uv,_ in o['sand_tuber_plant']:
        n=len(V);V+=[P[i:i+3] for i in range(0,12,3)];U+=[uv[i:i+2] for i in range(0,8,2)];F.append('f '+' '.join(f'{n+i}/{n+i}' for i in range(1,5)))
    obj(f'sand_tuber_crop_{s}','# Made by docs/farm/farm.py\nmtllib sand_tuber_plant.mtl\no plant\nusemtl plant\n'+'\n'.join(['v '+' '.join(f'{k+.5:.4f}' for k in v) for v in V]+[f'vt {a:.4f} {1-b:.4f}' for a,b in U]+F)+'\n',('sand_tuber_plant',))
for s,k in enumerate((.35,.55,.78)):
    L=[]
    for l in open(A+f'models/block/scrub_bush_{s}.obj').read().splitlines():
        if l.startswith('v '): x,y,z=map(float,l.split()[1:4]);l=f'v {.5+(x-.5)*k:.4f} {y*k:.4f} {.5+(z-.5)*k:.4f}'
        L.append(l)
    obj(f'scrub_cutting_{s}','\n'.join(L)+'\n',(f'scrub_bush_{s}',))
w(A+'blockstates/sand_tuber_crop.json',{'variants':{f'age={i}':turns(m) for i,m in enumerate(('sand_tuber_crop_0','sand_tuber_crop_1','sand_tuber_crop_2','sand_tuber_plant'))}})
w(A+'blockstates/scrub_cutting.json',{'variants':{f'age={i}':turns(f'scrub_cutting_{min(i,2)}') for i in range(4)}})
