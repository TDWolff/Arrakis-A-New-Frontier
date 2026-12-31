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
# ---- sand in the air: grains pouring off and thrown up ----
gm=[];gf=[]
def grain(p,r,v=None):
    """A sliver of sand, drawn out along the way it is moving."""
    o=len(gm);v=(v or Vector((0,0,-1))).normalized();w=v.orthogonal().normalized()*r;q=v.cross(w).normalized()*r;u=v*r*random.uniform(1.5,5)
    gm.extend([p+u,p-u,p+w,p-w,p+q,p-q]);gf.extend([(o,o+2,o+4),(o+2,o+1,o+4),(o+1,o+3,o+4),(o+3,o,o+4),(o+2,o,o+5),(o+1,o+2,o+5),(o+3,o+1,o+5),(o,o+3,o+5)])
for (w,s_,p) in bases:
    # Thrown up in ragged sheets around the hole.
    jets=[(random.random()*6.283,random.uniform(.05,.2),random.uniform(.6,1.5)) for _ in range(26)]
    for _ in range(int(34000*s_)):
        ja,js,jv=random.choice(jets);a=random.gauss(ja,js);t=random.random();v=jv*random.uniform(.75,1.05);d=(.55+t*v*.8)*s_
        z=(2.6*v*t-3.1*t*t)*s_*random.uniform(.8,1.03);q=p+Vector((math.cos(a)*d,math.sin(a)*d,0));q.z=dune(q.x,q.y)+z
        if z>-.02: grain(q,random.uniform(.0014,.0042)*s_**.5,Vector((math.cos(a)*.8*v,math.sin(a)*.8*v,2.6*v-6.2*t)))
    # Pouring off the ring edges in thin curtains.
    path=[q for q in w[1][5:] if q.z>p.z+.2]
    for _ in range(17 if s_>1.2 else 14):
        q=random.choice(path);a=random.random()*6.283;e=Vector((math.cos(a)*.5*s_,-abs(math.sin(a))*.5*s_,random.uniform(-.3,0)*s_));wd_=random.uniform(.008,.035)
        for _ in range(int(900*s_)):
            f_=random.random()**1.5;z=q.z+e.z-f_*max(.2,q.z);q2=Vector((q.x+e.x*(1+.06*f_)+random.gauss(0,wd_*(1+f_)),q.y+e.y*(1+.06*f_)+random.gauss(0,wd_*(1+f_)),z))
            if z>dune(q2.x,q2.y): grain(q2,random.uniform(.0012,.0032)*s_**.5)
me=bpy.data.meshes.new('grains');me.from_pydata(gm,[],gf);link(bpy.data.objects.new('grains',me));mg=bpy.data.materials.new('grains');n,k=nodes(mg);b=n['Principled BSDF'];b.inputs['Base Color'].default_value=rgb('#e8b06a');b.inputs['Roughness'].default_value=.9;me.materials.append(mg)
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
# ---- dust ----
for i,(w,s_,p) in enumerate(bases):
    R=2.6*s_;bpy.ops.mesh.primitive_cube_add(size=2,location=(p.x,p.y,p.z+R*.42));o=bpy.context.object;o.scale=(R,R,R*.55);md=bpy.data.materials.new('dust%d'%i);n,k=nodes(md);n.remove(n['Principled BSDF']);vo=n.new('ShaderNodeVolumePrincipled');k.new(vo.outputs[0],n['Material Output'].inputs['Volume']);vo.inputs['Color'].default_value=rgb('#ffe3b8');vo.inputs['Anisotropy'].default_value=.55
    tc=n.new('ShaderNodeTexCoord');ns=n.new('ShaderNodeTexNoise');ns.inputs['Scale'].default_value=2.3;ns.inputs['Detail'].default_value=6;ns.inputs['Roughness'].default_value=.62;ns.inputs['Distortion'].default_value=.6;k.new(tc.outputs['Object'],ns.inputs[0])
    sx=n.new('ShaderNodeSeparateXYZ');k.new(tc.outputs['Object'],sx.inputs[0]);ln=n.new('ShaderNodeVectorMath');ln.operation='LENGTH';mu=n.new('ShaderNodeVectorMath');mu.operation='MULTIPLY';mu.inputs[1].default_value=(1,1,.0);k.new(tc.outputs['Object'],mu.inputs[0]);k.new(mu.outputs[0],ln.inputs[0])
    def ma(op,a,b,cl=False):
        q=n.new('ShaderNodeMath');q.operation=op;q.use_clamp=cl
        for j,v in enumerate((a,b)):
            if isinstance(v,(int,float)): q.inputs[j].default_value=v
            else: k.new(v,q.inputs[j])
        return q.outputs[0]
    # Thick low down and near the body, torn at the edges.
    fall=ma('SUBTRACT',1,ma('DIVIDE',ln.outputs['Value'],.95),True);hi=ma('SUBTRACT',.62,ma('MULTIPLY',sx.outputs[2],.62),True);dn=ma('MULTIPLY',ma('SUBTRACT',ns.outputs[0],.44,True),ma('MULTIPLY',ma('POWER',fall,1.2),ma('POWER',hi,2.0)));k.new(ma('MULTIPLY',dn,(13 if i==0 else 5)/s_),vo.inputs['Density']);o.data.materials.append(md)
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
cam=bpy.data.cameras.new('c');co=link(bpy.data.objects.new('c',cam));sc.camera=co;co.location=(1.0,-9.6,1.35) if not BANNER else (.55,-12.6,1.55);tg=Vector((.12,1.0,2.35)) if not BANNER else Vector((.35,1.0,1.95));co.rotation_euler=(tg-co.location).to_track_quat('-Z','Y').to_euler();cam.lens=55 if not BANNER else 40
sc.render.engine='CYCLES';cy=sc.cycles;cy.samples=SAM;cy.use_denoising=True;cy.volume_step_rate=2 if SAM<60 else 1;cy.volume_max_steps=256;cy.max_bounces=6
try:
    pr=bpy.context.preferences.addons['cycles'].preferences;pr.compute_device_type='METAL';pr.get_devices();[setattr(d,'use',d.type=='METAL') for d in pr.devices];cy.device='GPU'
except Exception as x: print('cpu',x)
sc.render.resolution_x=RES if not BANNER else RES;sc.render.resolution_y=RES if not BANNER else RES*9//16;sc.view_settings.view_transform='AgX';sc.view_settings.look='AgX - Medium High Contrast';sc.view_settings.exposure=.15
sc.render.filepath=OUT;bpy.ops.render.render(write_still=True)
