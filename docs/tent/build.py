"""Exports the stilltent from sketch.py into the mod: its shape, its textures and its icon. Run from the repo top."""
import json
import os
import runpy

from PIL import Image

MOD = 'src/main/resources/assets/arrakis/'
sketch = runpy.run_path('docs/tent/sketch.py')
# The ash grey skin.
SKIN = {'hide': 'hide2', 'fold': 'fold2', 'panel': 'panel2'}
NAMES = {'win': 'window', 'panel': 'door'}


def faces(box):
    """A box as six plates."""
    (x0, y0, z0), (x1, y1, z1) = box['f'], box['t']
    a, b, c = (x1 - x0) / 16, (y1 - y0) / 16, (z1 - z0) / 16
    for points, w, h in (([(x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1)], a, b), ([(x0, y0, z0), (x1, y0, z0), (x1, y1, z0), (x0, y1, z0)], a, b),
                         ([(x0, y0, z0), (x0, y0, z1), (x0, y1, z1), (x0, y1, z0)], c, b), ([(x1, y0, z0), (x1, y0, z1), (x1, y1, z1), (x1, y1, z0)], c, b),
                         ([(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)], a, c)):
        yield points, [[0, 0], [w, 0], [w, h], [0, h]]


plates = {}
for part in map(sketch['grow'], sketch['shell']()):
    for points, uv in ([(part['q'], part['u'])] if 'q' in part else faces(part)):
        # In blocks, around the middle of the floor: x, y, z, u, v for each corner.
        flat = [round(v, 4) for (x, y, z), (u, w) in zip(points, uv) for v in ((x - 8) / 16, y / 16, z / 16, u, w)]
        plates.setdefault(NAMES.get(part['x'], part['x']), []).append(flat)
os.makedirs(MOD + 'stilltent', exist_ok=True)
with open(MOD + 'stilltent/shape.json', 'w') as file:
    json.dump(plates, file, separators=(',', ':'))
os.makedirs(MOD + 'textures/entity/stilltent', exist_ok=True)
for name in {part['x'] for part in sketch['shell']()}:
    sketch['T'][SKIN.get(name, name)].save(f'{MOD}textures/entity/stilltent/{NAMES.get(name, name)}.png')

ICON = '''
................
................
................
.....ooo........
...oolssoo......
..olflsslloo....
..olflassllloo..
.olflffassllllo.
.olflfflawwllllo
.olflfflaswwlllm
.olflfflassllsmm
.oooooooooooommm
................
................
................
................
'''.split()
COLOURS = {'o': '#2b2a2a', 'l': '#8b8680', 'f': '#6a6662', 's': '#1d1c1d', 'a': '#a5552b', 'w': '#39b9c4', 'm': '#b8ae9a'}
icon = Image.new('RGBA', (16, 16))
for y, row in enumerate(ICON):
    for x, cell in enumerate(row):
        if cell in COLOURS:
            icon.putpixel((x, y), tuple(int(COLOURS[cell][i:i + 2], 16) for i in (1, 3, 5)) + (255,))
icon.save(MOD + 'textures/item/stilltent.png')
