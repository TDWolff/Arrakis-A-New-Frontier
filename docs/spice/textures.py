"""Paints the spice textures. Run from the repo top: python3 docs/spice/textures.py"""
import random

from PIL import Image

TEXTURES = 'src/main/resources/assets/arrakis/textures/'
RUST = [(146, 70, 30), (162, 82, 36), (178, 96, 44), (128, 58, 28)]
GLINT = [(214, 132, 62), (118, 62, 84)]


def sand():
    """Dune sand with its own ripples, dyed rust, with a few bright and violet grains."""
    dune = Image.open(TEXTURES + 'block/dune_sand.png').convert('RGB')
    shades = sorted(dune.getcolors(), key=lambda entry: sum(entry[1]))
    order = [colour for _, colour in shades]
    dye = dict(zip(order, [RUST[3], RUST[0], RUST[1], RUST[2]]))
    rng = random.Random(4)
    image = Image.new('RGB', (16, 16))
    for x in range(16):
        for y in range(16):
            colour = dye[dune.getpixel((x, y))]
            if rng.random() < 0.13:
                colour = rng.choice(RUST)
            if rng.random() < 0.07:
                colour = rng.choice(GLINT)
            image.putpixel((x, y), colour)
    image.save(TEXTURES + 'block/spice_sand.png')


def pile():
    """A small heap of loose spice."""
    rows = {5: (7, 9), 6: (6, 10), 7: (5, 11), 8: (4, 11), 9: (3, 12), 10: (2, 13), 11: (1, 14), 12: (2, 13)}
    rng = random.Random(11)
    image = Image.new('RGBA', (16, 16))
    for y, (left, right) in rows.items():
        for x in range(left, right + 1):
            edge = y == 12 or x in (left, right) and y > 6
            light = x < 8 - (y - 5) // 3
            colour = (92, 40, 24) if edge else rng.choice(RUST[1:3] if light else RUST[:2])
            if not edge and rng.random() < 0.12:
                colour = rng.choice(GLINT)
            image.putpixel((x, y), (*colour, 255))
    image.putpixel((1, 13), (*RUST[0], 255))
    image.putpixel((13, 4), (*GLINT[0], 255))
    image.save(TEXTURES + 'item/spice.png')


sand()
pile()
