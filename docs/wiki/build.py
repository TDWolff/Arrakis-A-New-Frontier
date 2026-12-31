"""Builds the wiki. Run from the top of the repository: python3 docs/wiki/build.py. Recipes, names and icons are read from the mod itself."""
import base64,glob,html,io,json,os,re,sys
sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
from PIL import Image,ImageDraw
from render import draw,ship
A='src/main/resources/assets/arrakis/';D='src/main/resources/data/arrakis/';HERE=os.path.dirname(os.path.abspath(__file__))+'/'
LANG=json.load(open(A+'lang/en_us.json'));VERSION=re.search(r'^mod_version=(\S+)',open('gradle.properties').read(),re.M).group(1)
NAMES={'minecraft:stick':'Stick','minecraft:leather':'Leather','minecraft:crafting_table':'Crafting Table','#arrakis:tool_stones':'Loose Stone or any desert rock'}
def name(i): return NAMES.get(i) or LANG.get('item.'+i.replace(':','.')) or LANG['block.'+i.replace(':','.')]
def uri(im,fmt='PNG',**k): b=io.BytesIO();im.save(b,fmt,**k);return f'data:image/{fmt.lower()};base64,'+base64.b64encode(b.getvalue()).decode()
# ---- icons ----
def rows(text,pal):
    im=Image.new('RGBA',(16,16));L=text.split()
    for y,l in enumerate(L):
        for x,c in enumerate(l):
            if c in pal: im.putpixel((x,y),tuple(int(pal[c][i:i+2],16) for i in(1,3,5))+(255,))
    return im
def stick():
    im=Image.new('RGBA',(16,16))
    for i in range(11):
        x,y=3+i,13-i
        for dx,dy,c in((0,0,'#8a6236'),(1,0,'#5c3d1f'),(0,-1,'#a97c49')): im.putpixel((x+dx,y+dy-0),tuple(int(c[k:k+2],16) for k in(1,3,5))+(255,))
    return im
LEATHER=rows('''................ ................ ....oo....oo.... ...olloooollo... ...olllllllmo... ....ollllllmo... ....olllllmmo... ...ollllllmmo... ..olllllllmmmo.. ..ollllllmmmmo.. ...oollllmmoo... ....olllmmmo.... ...ollmoommmo... ...ooo....ooo... ................ ................''',{'o':'#5a2f17','l':'#b8683a','m':'#94502a'})
TABLE=rows('''................ .oooooooooooooo. .otttgttttgttto. .ogggggggggggoo. .otttgttttgttto. .otttgttttgttto. .ogggggggggggoo. .oooooooooooooo. ..oddddddddddo.. ..odsddddddsdo.. ..odsddddddsdo.. ..oddddddddddo.. ..odo......odo.. ..odo......odo.. ..ooo......ooo.. ................''',{'o':'#3f2612','t':'#c39254','g':'#7d5529','d':'#8f6233','s':'#d9d4c8'})
ICON={'minecraft:stick':stick(),'minecraft:leather':LEATHER,'minecraft:crafting_table':TABLE}
MODEL={'dew_collector':[('dew_collector',)],'ship_locker':[('ship_locker',)],'loose_plating':[('loose_plating',)],'dune_sand':[('dune_sand',)],'damp_sand':[('damp_sand',)],'desert_rock':[('desert_rock',)]}
for f in glob.glob(A+'textures/item/*.png'):
    n=os.path.basename(f)[:-4]
    if not re.match(r'water_jug_[0-3]$',n): ICON['arrakis:'+n.replace('_jug_4','_jug')]=Image.open(f).convert('RGBA')
for n,p in MODEL.items(): ICON['arrakis:'+n]=draw(p,44,225 if n=='ship_locker' else 45)
ICON['#arrakis:tool_stones']=ICON['arrakis:loose_stone']
cls=lambda i:'i-'+re.sub(r'\W+','-',i).strip('-')
ICONS=''.join(f'.{cls(i)}{{background-image:url({uri(im)})}}' for i,im in ICON.items())
def icon(i,big=''): return f'<i class="ic {cls(i)} {big}" aria-hidden="true"></i>'
def item(i,text=None):
    """An item named in the text, with its picture. Links to how it is made."""
    if ':' not in i: i='arrakis:'+i
    t=html.escape(text or name(i));r=i.split(':')[1]
    return f'<a class="it" href="#items/{r}">{icon(i)}{t}</a>' if r in MADE else f'<span class="it">{icon(i)}{t}</span>'
# ---- recipes ----
RECIPES={os.path.basename(f)[:-5]:json.load(open(f)) for f in sorted(glob.glob(D+'recipe/*.json'))}
MADE={k for k in RECIPES if '_from_' not in k}
def slot(i,count=1): return '<span class="sl"></span>' if not i else f'<span class="sl" role="img" aria-label="{html.escape(name(i))}" title="{html.escape(name(i))}">{icon(i,"big")}'+(f'<b>{count}</b>' if count>1 else '')+'</span>'
def grid(r):
    R=RECIPES[r];out=R['result'];made=f'<span class="mk" aria-hidden="true"></span>{slot(out["id"],out.get("count",1))}'
    if 'pattern' in R:
        key={k:v.get('item') or '#'+v['tag'] for k,v in R['key'].items()};P=[l.ljust(3) for l in R['pattern']]+['   ']*(3-len(R['pattern']))
        need={}
        for l in P:
            for c in l:
                if c!=' ': need[key[c]]=need.get(key[c],0)+1
        return f'<div class="gr"><div class="g3">{"".join(slot(key.get(c)) for l in P for c in l)}</div>{made}</div><p class="need">'+', '.join(f'{n} {html.escape(name(i))}' for i,n in need.items())+'</p>'
    how={'smelting':'Furnace','smoking':'Smoker','blasting':'Blast furnace','campfire_cooking':'Campfire'};ways=[how[RECIPES[k]['type'].split(':')[1]] for k in RECIPES if k==r or k.startswith(r+'_from_')]
    return f'<div class="gr">{slot(R["ingredient"]["item"])}{made}</div><p class="need">{" or ".join(ways).capitalize()}</p>'
def recipe(*ids):
    if len(ids)==1: return f'<figure class="rc"><figcaption>{html.escape(name("arrakis:"+ids[0]) if "arrakis:"+ids[0] in ICON else name(RECIPES[ids[0]]["result"]["id"]))}</figcaption>{grid(ids[0])}</figure>'
    tabs=''.join(f'<button role="tab" aria-selected="{"true" if k==0 else "false"}" title="{html.escape(name("arrakis:"+i))}" aria-label="{html.escape(name("arrakis:"+i))}">{icon("arrakis:"+i,"big")}</button>' for k,i in enumerate(ids))
    return f'<div class="tabs"><div role="tablist" class="tl">{tabs}</div>'+''.join(f'<figure class="rc" role="tabpanel"{" hidden" if k else ""}><figcaption>{html.escape(name("arrakis:"+i))}</figcaption>{grid(i)}</figure>' for k,i in enumerate(ids))+'</div>'
# ---- pictures ----
def photo(path,alt,cap='',w=1000,crop=None,kind='ph'):
    im=Image.open(path).convert('RGB')
    if crop: im=im.crop([int(v*s) for v,s in zip(crop,im.size*2)])
    im.thumbnail((w,w));u=uri(im,'JPEG',quality=74,optimize=True);return u if kind=='raw' else f'<figure class="{kind}"><img src="{u}" alt="{html.escape(alt)}" loading="lazy">'+(f'<figcaption>{cap}</figcaption>' if cap else '')+'</figure>'
def block(parts,alt,cap='',size=300,turn=45): return f'<figure class="bl"><img src="{uri(draw(parts,size,turn))}" alt="{html.escape(alt)}">'+(f'<figcaption>{cap}</figcaption>' if cap else '')+'</figure>'
def cost(*ids):
    """What a list of things takes, all the way down to what is found or melted."""
    n={}
    for r in ids:
        for l in RECIPES[r]['pattern']:
            for c in l:
                if c!=' ': k=RECIPES[r]['key'][c];k=k.get('item') or '#'+k['tag'];n[k]=n.get(k,0)+1
    return n
def wreck(tier,cap,turn,w=900): return f'<figure class="ph ship"><img src="{uri(ship(tier,w,turn),"WEBP",quality=82)}" alt="A {tier} wreck lying in the sand" loading="lazy"><figcaption>{cap}</figcaption></figure>'
def config():
    """Every setting, read from the code that defines it."""
    out=[];sect=''
    src=open('src/main/java/io/github/tdwolff/arrakis/ArrakisConfig.java').read()
    for m in re.finditer(r'push\("(\w+)"\)|comment\("([^"]*)"\)\s*\.defineInRange\("(\w+)", ([\d._]+)',src):
        if m[1]: sect=m[1].replace('_',' ').capitalize();continue
        out.append([sect,f'<code>{m[3]}</code>',m[4],html.escape(m[2])])
    return out
wanted=lambda what:f'<div class="want"><b>Screenshot wanted</b><span>{what}</span></div>'
SHOT='docs/wiki/photos/'
box=lambda title,pic,facts:f'<section class="info" aria-label="{title} at a glance"><h2>{title}</h2>{pic}<dl>'+''.join(f'<div><dt>{a}</dt><dd>{b}</dd></div>' for a,b in facts)+'</dl></section>'
table=lambda head,body:'<div class="tb"><table><thead><tr>'+''.join(f'<th>{h}</th>' for h in head)+'</tr></thead><tbody>'+''.join('<tr>'+''.join(f'<td>{c}</td>' for c in r)+'</tr>' for r in body)+'</tbody></table></div>'
note=lambda t,b,k='':f'<aside class="nt {k}"><b>{t}</b><p>{b}</p></aside>'
g=dict(globals());src=open(HERE+'pages.py').read();exec(compile(src,'pages.py','exec'),g)
SECTIONS,PAGES=g['SECTIONS'],g['PAGES']
# ---- putting it together ----
def finish(id,p):
    toc=[];body=p['body']
    def h(m): s=re.sub(r'\W+','-',re.sub('<[^>]+>','',m[1]).lower()).strip('-');toc.append((s,re.sub('<[^>]+>','',m[1])));return f'<h2 id="{id}/{s}">{m[1]}</h2>'
    body=re.sub(r'<h2>(.*?)</h2>',h,body)
    if p.get('wide'): return f'<article id="p-{id}" class="wide" data-title="{p["title"]}" hidden>{body}</article>',toc
    side=p.get('box','')+('<nav class="toc" aria-label="On this page"><h2>On this page</h2>'+''.join(f'<a href="#{id}/{s}">{t}</a>' for s,t in toc)+'</nav>' if len(toc)>1 else '')
    return f'<article id="p-{id}" data-title="{p["title"]}" hidden><header><h1>{p["title"]}</h1><p class="lead">{p["lead"]}</p></header><div class="side">{side}</div><div class="body">{body}</div></article>',toc
arts=[];search=[]
for id,p in PAGES.items():
    a,toc=finish(id,p);arts.append(a);search.append([p['title'],'#'+id,'Page','' if 'icon' not in p else cls(p['icon'])]);search+=[[t,f'#{id}/{s}',p['title'],''] for s,t in toc]
search+=[[name('arrakis:'+r) if r!='crafting_table' else 'Crafting Table',f'#items/{r}','Recipe',cls('arrakis:'+r if r!='crafting_table' else 'minecraft:crafting_table')] for r in sorted(MADE)]
nav='<a href="#home">Home</a>'
for t,ps in SECTIONS: nav+=f'<h2>{t}</h2>'+''.join(f'<a href="#{i}">{icon(ic)}{n}</a>' if i in PAGES else f'<span title="Not written yet">{icon(ic)}{n}</span>' for i,n,ic in ps)
font=lambda n:'data:font/woff2;base64,'+base64.b64encode(open(HERE+f'fonts/{n}.woff2','rb').read()).decode()
t=open(HERE+'template.html').read()
for k,v in {'ICONS':ICONS,'JERSEY':font('jersey'),'B4':font('barlow-400'),'B6':font('barlow-600'),'LOGO':photo('docs/logo/icon-400.png','',w=80,kind='raw'),'NAV':nav,'PAGES':''.join(arts),'SEARCH':json.dumps(search),'VERSION':VERSION}.items(): t=t.replace('{{'+k+'}}',v)
assert '{{' not in t,re.search(r'\{\{.*?\}\}',t)
OUT=sys.argv[1] if len(sys.argv)>1 else 'docs/wiki/index.html';open(OUT,'w').write(t);print(OUT,len(t)//1024,'KB')
