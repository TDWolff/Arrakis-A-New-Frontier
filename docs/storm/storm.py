"""Puts the game's textures into page.html and writes the sandstorm sketch to docs/concepts/sandstorm.html."""
import base64
T='src/main/resources/assets/arrakis/textures/block/';t=open('docs/storm/page.html').read()
for n in('dune_sand','desert_rock'): t=t.replace('{{'+n+'}}','data:image/png;base64,'+base64.b64encode(open(T+n+'.png','rb').read()).decode())
assert '{{' not in t;open('docs/concepts/sandstorm.html','w').write(t)
# The puff of dust the game draws the wall with.
import math,random
from PIL import Image
r=random.Random(7);im=Image.new('RGBA',(16,16))
for y in range(16):
    for x in range(16):
        d=math.hypot(x-7.5,y-7.5)/8+(r.random()-.5)*.28
        if d<1: v=200+r.randrange(4)*18;im.putpixel((x,y),(v,v,v,255 if d<.6 else 190 if d<.82 else 100))
im.save('src/main/resources/assets/arrakis/textures/environment/storm_puff.png')
