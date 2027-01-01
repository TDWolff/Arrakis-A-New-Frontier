"""Paints drum sand, as picked from the sketch. Run from the repo top: python3 docs/drum_sand/texture.py"""
import math
import random

from PIL import Image

BLOCK = 'src/main/resources/assets/arrakis/textures/block/'
BRICK = [(152, 79, 56), (176, 101, 74), (183, 108, 80), (194, 122, 92)]

sand = Image.open(BLOCK + 'dune_sand.png').convert('RGB')
shades = sorted({sand.getpixel((x, y)) for x in range(16) for y in range(16)})
rng = random.Random(4)
image = Image.new('RGB', (16, 16))
for x in range(16):
    for y in range(16):
        shade = shades.index(sand.getpixel((x, y)))
        # Soft broken ripples that run on from block to block.
        low = int(y + 1.5 * math.sin(x * math.pi / 8)) % 8 == 2 and rng.random() < 0.7
        colour = tuple((a + b) // 2 for a, b in zip(BRICK[0], BRICK[1])) if low else BRICK[(1, 1, 2, 3)[shade]]
        image.putpixel((x, y), colour)
image.save(BLOCK + 'drum_sand.png')
