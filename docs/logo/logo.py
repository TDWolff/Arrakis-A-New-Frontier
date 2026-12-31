"""Renders the logo. Run with Blender 4.5: blender -b -P docs/logo/logo.py -- icon out.png 1024 220 (or: banner out.png 1920 180).

worm.txt.gz holds what the mod's own drawing code draws for the lip, throat, rings and fins, one quad to a line."""
import bpy,sys,math,random,os,gzip
from mathutils import Vector,noise,Matrix
A=sys.argv[sys.argv.index('--')+1:];MODE,OUT,RES,SAM=A[0],A[1],int(A[2]),int(A[3])
HERE=os.path.dirname(os.path.abspath(__file__));ROOT=os.path.join(HERE,'..','..','')
BANNER=MODE=='banner'
bpy.ops.wm.read_factory_settings(use_empty=True);sc=bpy.context.scene;random.seed(4)
lin=lambda c:c/12.92 if c<=.04045 else ((c+.055)/1.055)**2.4
rgb=lambda h:tuple(lin(int(h[i:i+2],16)/255) for i in(1,3,5))+(1,)
def link(o): sc.collection.objects.link(o);return o
def nodes(m): m.use_nodes=True;return m.node_tree.nodes,m.node_tree.links
# ---- the worm, as the game draws it ----
quads={'mouth':[],'body':[]};part=None
for l in gzip.open(os.path.join(HERE,'worm.txt.gz'),'rt'):
    if l[0]=='#': part=l[2:].strip();continue
    v=[float(x) for x in l.split()];quads[part].append([v[i*6:i*6+6] for i in range(4)])
mat=bpy.data.materials.new('plates');n,k=nodes(mat);b=n['Principled BSDF'];t=n.new('ShaderNodeTexImage');t.image=bpy.data.images.load(ROOT+'src/main/resources/assets/arrakis/textures/block/dark_desert_rock.png');t.interpolation='Closest'
c=n.new('ShaderNodeVertexColor');c.layer_name='Col';m=n.new('ShaderNodeMix');m.data_type='RGBA';m.blend_type='MULTIPLY';m.inputs[0].default_value=1
k.new(t.outputs[0],m.inputs[6]);k.new(c.outputs[0],m.inputs[7]);g=n.new('ShaderNodeMix');g.data_type='RGBA';g.blend_type='MULTIPLY';g.inputs[0].default_value=1;g.inputs[7].default_value=(1.9,1.85,2.05,1);k.new(m.outputs[2],g.inputs[6]);cl=n.new('ShaderNodeMix');cl.data_type='RGBA';cl.blend_type='DARKEN';cl.inputs[0].default_value=1;cl.inputs[7].default_value=(.62,.55,.47,1);k.new(g.outputs[2],cl.inputs[6]);k.new(cl.outputs[2],b.inputs['Base Color']);b.inputs['Roughness'].default_value=.62;b.inputs['Specular IOR Level'].default_value=.35
def curve(bend,length=9.7,step=.02):
    """Points and frames from the mouth back. bend(s) is how steeply the body climbs there, in degrees."""
    P=[];x=z=0
    for i in range(int(length/step)+1):
        e=math.radians(bend(i*step));T=(math.cos(e),math.sin(e));P.append((x,z,T));x-=T[0]*step;z-=T[1]*step
    return P,step
def worm(name,base,heading,scale,bend,sink,turn=0,taper=True):
    """sink: how far along the body it meets the ground, which is put at base."""
    P,st=curve(bend);sx,sz,_=P[int(sink/st)];h=Vector((math.cos(heading),math.sin(heading),0));up=Vector((0,0,1));side=h.cross(up)
    vs=[];fs=[];uv=[];col=[]
    for q in quads['body']+quads['mouth']:
        for a in q:
            X,Y,Z=a[0],a[1],a[2]
            if turn: X,Z=X*math.cos(turn)-Z*math.sin(turn),X*math.sin(turn)+Z*math.cos(turn)
            s=max(0,-Y);i=min(len(P)-1,int(s/st));px,pz,(tx,tz)=P[i];ahead=max(0,Y)
            f=1
            if taper: f=.15+.85*math.sin(max(0,min(1,(9.6-s)/5.4))*math.pi/2)
            T=h*tx+up*tz;N=h*-tz+up*tx
            vs.append(base+(h*(px-sx)+up*(pz-sz)+T*ahead+side*X*f+N*Z*f)*scale);uv.append((a[3]*scale*1.0*DENS,a[4]*scale*DENS));w=int(a[5]);col.append((lin((w>>16&255)/255),lin((w>>8&255)/255),lin((w&255)/255),1))
        fs.append(tuple(range(len(vs)-4,len(vs))))
    me=bpy.data.meshes.new(name);me.from_pydata(vs,[],fs);me.uv_layers.new(name='UV');me.color_attributes.new('Col','FLOAT_COLOR','CORNER')
    me.uv_layers['UV'].data.foreach_set('uv',[c for q in uv for c in q]);me.color_attributes['Col'].data.foreach_set('color',[c for q in col for c in q]);me.update()
    me.materials.append(mat);return link(bpy.data.objects.new(name,me)),[base+(h*(p[0]-sx)+up*(p[1]-sz))*scale for p in P[::10]]
DENS=2.2
lerp=lambda a,b,t:a+(b-a)*max(0,min(1,t));smooth=lambda t:(lambda x:x*x*(3-2*x))(max(0,min(1,t)))
# Big one rears out of the sand and bends over, mouth to the viewer. Two more arc through the dunes behind it.
hd=lambda d:math.radians(d)
big=worm('grandfather',Vector((-.35,1.2,0)),hd(-64 if not BANNER else -58),1.7,lambda s:lerp(4,98,smooth(s/3.0)),2.75,.35)
left=worm('adult',Vector((-4.3,5.4,0)) if not BANNER else Vector((-9.5,8.5,0)),hd(8),1.05,lambda s:lerp(-62,66,s/4.6),3.95)
right=worm('juvenile',Vector((4.6,4.4,0)) if not BANNER else Vector((8.2,5.5,0)),hd(196),.8,lambda s:lerp(-60,68,s/4.4),3.7)
bases=[(big,1.7,Vector((-.35,1.2,0))),(left,1.05,Vector((-4.3,5.4,0)) if not BANNER else Vector((-9.5,8.5,0))),(right,.8,Vector((4.6,4.4,0)) if not BANNER else Vector((8.2,5.5,0)))]
# ---- smooth sand ----
def dune(x,y):
    v=noise.noise(Vector((x*.09,y*.16,3)))*1.5+noise.noise(Vector((x*.23,y*.33,9)))*.45
    ph=(y*.17+x*.05+noise.noise(Vector((x*.07,y*.07,1)))*1.4)%1;v+=(ph/.72 if ph<.72 else (1-ph)/.28)*.75-.3
    v*=smooth((abs(x)+abs(y-1)*.6-1.2)/5)*.9+.1
    v*=min(1,max(.12,(y+9)/9)) if y<0 else 1
    for (_,sc_,p) in bases:
        d=math.hypot(x-p.x,y-p.y)/sc_
        v+=sc_*(.42*math.exp(-((d-.92)/.34)**2)-.35*math.exp(-(d/.5)**2))*(1+.35*noise.noise(Vector((x*2.1,y*2.1,5))))
    if left: 
        ex=left[1][0];d=math.hypot(x-ex.x,y-ex.y);v+=.4*math.exp(-((d-.9)/.4)**2)
    if BANNER: f_=smooth((abs(x-.45)-3.4)/1.2)+smooth((y+1.6)/1.4);v=lerp(.12,v,f_)
    return v-.12
N=420;W=60;vs=[];fs=[]
for j in range(N+1):
    for i in range(N+1):
        x=(i/N-.5)*W;x=x*(.25+.75*abs(x)/(W/2));y=-10+58*(j/N)**1.7;vs.append((x,y,dune(x,y)))
for j in range(N):
    for i in range(N): a=j*(N+1)+i;fs.append((a,a+1,a+N+2,a+N+1))
me=bpy.data.meshes.new('sand');me.from_pydata(vs,[],fs);me.polygons.foreach_set('use_smooth',[True]*len(fs));sand=link(bpy.data.objects.new('sand',me))
ms=bpy.data.materials.new('sand');n,k=nodes(ms);b=n['Principled BSDF'];b.inputs['Roughness'].default_value=.9;b.inputs['Base Color'].default_value=rgb('#d99a55')
tc=n.new('ShaderNodeTexCoord');mp=n.new('ShaderNodeMapping');mp.inputs['Rotation'].default_value=(0,0,.35);mp.inputs['Scale'].default_value=(1.2,5,1);wv=n.new('ShaderNodeTexWave');wv.inputs['Scale'].default_value=1.1;wv.inputs['Distortion'].default_value=5;wv.inputs['Detail'].default_value=2;wv.inputs['Detail Scale'].default_value=.6
gn=n.new('ShaderNodeTexNoise');gn.inputs['Scale'].default_value=90;ad=n.new('ShaderNodeMath');ad.operation='MULTIPLY_ADD';ad.inputs[1].default_value=.35
bp=n.new('ShaderNodeBump');bp.inputs['Strength'].default_value=.32;bp.inputs['Distance'].default_value=.06
k.new(tc.outputs['Object'],mp.inputs[0]);k.new(mp.outputs[0],wv.inputs[0]);k.new(tc.outputs['Object'],gn.inputs[0]);k.new(gn.outputs[0],ad.inputs[0]);k.new(wv.outputs[1],ad.inputs[2]);k.new(ad.outputs[0],bp.inputs['Height']);k.new(bp.outputs[0],b.inputs['Normal']);me.materials.append(ms)
# ---- sand in the air: blocks of it, as the game throws them up ----
camera=Vector((1.0,-9.6,1.35)) if not BANNER else Vector((.55,-12.6,1.55))
CUBE=[((0,1,3,2),(-1,0,0)),((4,6,7,5),(1,0,0)),((0,4,5,1),(0,-1,0)),((2,3,7,6),(0,1,0)),((0,2,6,4),(0,0,-1)),((1,5,7,3),(0,0,1))]
bv=[];bf=[];bu=[]
def block(p,size,spin=True):
    m=(Matrix.Rotation(random.random()*6.283,3,'X')@Matrix.Rotation(random.random()*6.283,3,'Y')@Matrix.Rotation(random.random()*6.283,3,'Z')) if spin else Matrix.Rotation(random.gauss(0,.5),3,'Z')@Matrix.Rotation(random.gauss(0,.22),3,'X')
    o=len(bv);bv.extend([p+m@(Vector((a-.5,b-.5,c-.5))*size) for a in(0,1) for b in(0,1) for c in(0,1)])
    for q,_ in CUBE: bf.append(tuple(o+k for k in q));bu.extend([(0,0),(1,0),(1,1),(0,1)])
puffs=[]
def puff(p,size,opacity): puffs.append((p,size,opacity,random.randrange(4),random.randrange(4),random.uniform(.86,1)))
for (w,s_,p) in bases:
    jets=[(random.random()*6.283,random.uniform(.08,.25),random.uniform(.6,1.45)) for _ in range(16)]
    for _ in range(int(250*s_)):
        ja,js,jv=random.choice(jets);a=random.gauss(ja,js);t=random.random();v=jv*random.uniform(.7,1.05);d=(.6+t*v*.85)*s_
        q=p+Vector((math.cos(a)*d,math.sin(a)*d,0));q.z=dune(q.x,q.y)+max(0,(2.6*v*t-3.1*t*t)*s_)
        # Mostly crumbs, now and then a whole block.
        block(q,random.choice((.025,.03,.04,.05,.06,.08,.11))*s_**.7)
    # Blocks lying where they fell, half sunk in the rim.
    for _ in range(int(60*s_)):
        a=random.random()*6.283;d=random.uniform(.72,1.7)*s_;q=p+Vector((math.cos(a)*d,math.sin(a)*d,0));e=random.choice((.05,.07,.1,.14))*s_**.7;q.z=dune(q.x,q.y)+e*random.uniform(-.1,.4);block(q,e,False)
    # Sliding off the back and dropping from the rings.
    path=[q for q in w[1][4:] if q.z>p.z+.2]
    for _ in range(int(60*s_)):
        q=random.choice(path);a=random.random()*6.283;e=Vector((math.cos(a)*.6*s_,-abs(math.sin(a))*.6*s_,-random.random()**1.6*q.z*.9));z=q+e
        if z.z>dune(z.x,z.y): block(z,random.choice((.03,.04,.05,.07,.1))*s_**.7)
    # Dust as in the game: soft clouds low around the body, a few thrown high.
    for _ in range(int(92*s_)):
        a=random.random()*6.283;front=math.sin(a)<-.25;high=not front and random.random()<.3;d=random.uniform(.55,1.25 if high else 1.75)*s_;q=p+Vector((math.cos(a)*d,math.sin(a)*d*.8,0));q.z=dune(q.x,q.y)+(random.uniform(.35,1.35) if high else random.random()**1.5*(.16 if front else .5))*s_
        puff(q,(random.uniform(.25,.5) if high else random.uniform(.3,.55) if front else random.uniform(.4,.85))*s_,random.uniform(.25,.5)*(.85 if high else 1))
me=bpy.data.meshes.new('blocks');me.from_pydata(bv,[],bf);me.uv_layers.new(name='UV');me.uv_layers['UV'].data.foreach_set('uv',[c for q in bu for c in q]);me.update();link(bpy.data.objects.new('blocks',me))
mb=bpy.data.materials.new('blocks');n,k=nodes(mb);b=n['Principled BSDF'];t_=n.new('ShaderNodeTexImage');t_.image=bpy.data.images.load(ROOT+'src/main/resources/assets/arrakis/textures/block/dune_sand.png');t_.interpolation='Closest';k.new(t_.outputs[0],b.inputs['Base Color']);b.inputs['Roughness'].default_value=.9;me.materials.append(mb)
# Four ragged 16 by 16 puffs, drawn for this in the style of the game's smoke.
sheet=bpy.data.images.new('puffs',64,16,alpha=True);px=[0.0]*(64*16*4)
for n_ in range(4):
    lobes=[(random.uniform(4.6,10.4),random.uniform(4.6,10.4),random.uniform(2.4,4.4)) for _ in range(6)]+[(7.5,7.5,4.2)]
    for y in range(16):
        for x in range(16):
            v=max(1-math.hypot(x-a,y-b_)/r_ for a,b_,r_ in lobes);on=v>random.uniform(0,.16);c=.80+.2*min(1,max(0,v)*1.6)+random.uniform(-.05,.05);q=(y*64+n_*16+x)*4;px[q:q+4]=[c,c,c,1.0 if on else 0.0]
sheet.pixels=px;sheet.pack()
pv=[];pf=[];pu=[];pc=[]
for (p,size,op,which,turn,sh) in puffs:
    f_=(camera-p).normalized();r_=f_.cross(Vector((0,0,1))).normalized()*size/2;u_=r_.cross(f_).normalized()*size/2;o=len(pv);pv.extend([p-r_-u_,p+r_-u_,p+r_+u_,p-r_+u_]);pf.append((o,o+3,o+2,o+1))
    c=[(which/4,0),((which+1)/4,0),((which+1)/4,1),(which/4,1)];c=c[turn:]+c[:turn];pu.extend([c[0],c[3],c[2],c[1]]);pc.extend([(sh,sh,sh,op)]*4)
me=bpy.data.meshes.new('puffs');me.from_pydata(pv,[],pf);me.uv_layers.new(name='UV');me.color_attributes.new('Col','FLOAT_COLOR','CORNER');me.uv_layers['UV'].data.foreach_set('uv',[c for q in pu for c in q]);me.color_attributes['Col'].data.foreach_set('color',[c for q in pc for c in q]);me.update()
o=link(bpy.data.objects.new('puffs',me));o.visible_shadow=False;mp_=bpy.data.materials.new('puffs');n,k=nodes(mp_);n.remove(n['Principled BSDF']);t_=n.new('ShaderNodeTexImage');t_.image=sheet;t_.interpolation='Closest';c=n.new('ShaderNodeVertexColor');c.layer_name='Col'
hue=n.new('ShaderNodeMix');hue.data_type='RGBA';hue.blend_type='MULTIPLY';hue.inputs[0].default_value=1;hue.inputs[7].default_value=(.98,.53,.27,1);k.new(t_.outputs[0],hue.inputs[6]);sh_=n.new('ShaderNodeMix');sh_.data_type='RGBA';sh_.blend_type='MULTIPLY';sh_.inputs[0].default_value=1;k.new(hue.outputs[2],sh_.inputs[6]);k.new(c.outputs[0],sh_.inputs[7])
em=n.new('ShaderNodeEmission');em.inputs[1].default_value=.95;k.new(sh_.outputs[2],em.inputs[0]);tr=n.new('ShaderNodeBsdfTransparent');al=n.new('ShaderNodeMath');al.operation='MULTIPLY';k.new(t_.outputs[1],al.inputs[0]);k.new(c.outputs[1],al.inputs[1]);mx=n.new('ShaderNodeMixShader');k.new(al.outputs[0],mx.inputs[0]);k.new(tr.outputs[0],mx.inputs[1]);k.new(em.outputs[0],mx.inputs[2]);k.new(mx.outputs[0],n['Material Output'].inputs[0]);me.materials.append(mp_)
# ---- the title, in blocks like everything else in the game ----
BIG={'A':'01110 11011 11011 11111 11011 11011','R':'11110 11011 11011 11110 11011 11011','K':'110011 110110 111100 111100 110110 110011','I':'11 11 11 11 11 11','S':'01111 11000 11110 01111 00011 11110'}
SMALL={'A':'010 101 111 101 101','N':'1001 1101 1011 1001 1001','E':'111 100 110 100 111','W':'10001 10001 10101 11011 10001','F':'111 100 110 100 100','R':'110 101 110 101 101','O':'111 101 101 101 111','T':'111 010 010 010 010','I':'1 1 1 1 1',' ':'00 00 00 00 00'}
def words(text,font,size,centre,deep,m,tilt=0):
    cols=[font[c].split() for c in text];wide=sum(len(c[0]) for c in cols)+len(cols)-1;x=-wide/2;tall=len(cols[0]);V=[];F=[]
    for c in cols:
        for j,row in enumerate(c):
            for i,on in enumerate(row):
                if on=='1':
                    j2=random.uniform(-.06,.06) if deep>1 else 0;X=x+i;Z=tall-1-j;o=len(V);g_=.004
                    V.extend([(X+a*(1-g_)+(1-a)*g_,(b*deep-deep/2)+j2,Z+d*(1-g_)+(1-d)*g_) for a in(0,1) for b in(0,1) for d in(0,1)]);F.extend([tuple(o+q for q in f_) for f_ in((0,1,3,2),(4,6,7,5),(0,4,5,1),(2,3,7,6),(0,2,6,4),(1,5,7,3))])
        x+=len(c[0])+1
    me=bpy.data.meshes.new(text);me.from_pydata([(a*size,b*size,c*size) for a,b,c in V],[],F);me.materials.append(m);o=link(bpy.data.objects.new(text,me));o.location=centre;o.rotation_euler=(tilt,0,0)
    bv=o.modifiers.new('b','BEVEL');bv.width=size*.06;bv.segments=2;return o
if BANNER:
    mt=bpy.data.materials.new('title');n,k=nodes(mt);b=n['Principled BSDF'];b.inputs['Roughness'].default_value=.8;tc=n.new('ShaderNodeTexCoord');ns=n.new('ShaderNodeTexNoise');ns.inputs['Scale'].default_value=9;cr=n.new('ShaderNodeValToRGB');cr.color_ramp.elements[0].color=rgb('#3b2230');cr.color_ramp.elements[1].color=rgb('#5a3542');cr.color_ramp.elements[0].position=.35;cr.color_ramp.elements[1].position=.65;k.new(tc.outputs['Object'],ns.inputs[0]);k.new(ns.outputs[0],cr.inputs[0]);k.new(cr.outputs[0],b.inputs['Base Color']);b.inputs['Emission Color'].default_value=rgb('#f7d49a');b.inputs['Emission Strength'].default_value=0
    words('ARRAKIS',BIG,.16,(.45,-2.6,-.05),2.4,mt,math.radians(-5));words('A  NEW  FRONTIER',SMALL,.058,(.5,-5.0,-.02),.9,mt,math.radians(-14))
# ---- sky and sun ----
wd=bpy.data.worlds.new('w');sc.world=wd;n,k=nodes(wd);bg=n['Background'];tc=n.new('ShaderNodeTexCoord');sp=n.new('ShaderNodeSeparateXYZ');cr=n.new('ShaderNodeValToRGB');k.new(tc.outputs['Generated'],sp.inputs[0]);k.new(sp.outputs[2],cr.inputs[0]);k.new(cr.outputs[0],bg.inputs[0]);bg.inputs[1].default_value=.85
e=cr.color_ramp.elements;e[0].position=0;e[0].color=rgb('#f7b35c');e[1].position=.62;e[1].color=rgb('#3a2036')
for ps,cc in((.10,'#ef8f45'),(.24,'#c4543a'),(.40,'#7a3140')): q=e.new(ps);q.color=rgb(cc)
def sunlight(rot,en,col,ang): l=bpy.data.lights.new('s','SUN');l.energy=en;l.color=col;l.angle=ang;o=link(bpy.data.objects.new('s',l));o.rotation_euler=rot;return o
sunlight((math.radians(-66),0,math.radians(28)),6.5,(1,.7,.38),.03)      # low behind, a rim along every plate
sunlight((math.radians(66),0,math.radians(-22)),3.4,(.86,.88,1),.2)      # soft from the front, so the mouth reads
bpy.ops.mesh.primitive_circle_add(vertices=160,radius=5.9 if not BANNER else 6.6,fill_type='NGON',location=(-1.2 if not BANNER else 1.2,46,9.2 if not BANNER else 7.4),rotation=(math.radians(90),0,0));o=bpy.context.object;o.visible_diffuse=o.visible_glossy=o.visible_volume_scatter=False;o.scale=(1.55,1.55,1.55)
mu=bpy.data.materials.new('sun');n,k=nodes(mu);n.remove(n['Principled BSDF']);em=n.new('ShaderNodeEmission');tc=n.new('ShaderNodeTexCoord');sp=n.new('ShaderNodeSeparateXYZ');cr=n.new('ShaderNodeValToRGB');k.new(tc.outputs['Generated'],sp.inputs[0]);k.new(sp.outputs[1],cr.inputs[0]);k.new(cr.outputs[0],em.inputs[0]);k.new(em.outputs[0],n['Material Output'].inputs[0]);em.inputs[1].default_value=1.9;cr.color_ramp.elements[0].color=rgb('#ff7a2a');cr.color_ramp.elements[1].color=rgb('#ffd873');o.data.materials.append(mu)
# ---- camera ----
cam=bpy.data.cameras.new('c');co=link(bpy.data.objects.new('c',cam));sc.camera=co;co.location=camera;tg=Vector((.12,1.0,2.35)) if not BANNER else Vector((.35,1.0,1.95));co.rotation_euler=(tg-co.location).to_track_quat('-Z','Y').to_euler();cam.lens=55 if not BANNER else 40
sc.render.engine='CYCLES';cy=sc.cycles;cy.samples=SAM;cy.use_denoising=True;cy.volume_step_rate=2 if SAM<60 else 1;cy.volume_max_steps=256;cy.max_bounces=6;cy.transparent_max_bounces=64
try:
    pr=bpy.context.preferences.addons['cycles'].preferences;pr.compute_device_type='METAL';pr.get_devices();[setattr(d,'use',d.type=='METAL') for d in pr.devices];cy.device='GPU'
except Exception as x: print('cpu',x)
sc.render.resolution_x=RES if not BANNER else RES;sc.render.resolution_y=RES if not BANNER else RES*9//16;sc.view_settings.view_transform='AgX';sc.view_settings.look='AgX - Medium High Contrast';sc.view_settings.exposure=.15
sc.render.filepath=OUT;bpy.ops.render.render(write_still=True)
