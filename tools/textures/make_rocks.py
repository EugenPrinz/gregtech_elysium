"""Draws the rocks of the deep world: limestone, shale, gneiss, peridotite (16x16, tileable).

    python tools/textures/make_rocks.py            # write the textures
    python tools/textures/make_rocks.py sheet.png  # the same and a sheet to look at

Like vanilla stone a texture has 5 colors, about 12-20 units of contrast and no outline. The pattern follows
the real rock: thin beds in limestone, leaves in shale, light and dark bands in gneiss, grains in peridotite.
"""
import math
import random
import sys
from pathlib import Path

from PIL import Image

OUT = Path(__file__).resolve().parents[2] / 'src/main/resources/assets/gtceu/textures/block/stones'
SIZE = 16


def tileable_noise(seed, cells_x, cells_y):
    """Value noise that repeats after 16 pixels."""
    rnd = random.Random(seed)
    grid = [[rnd.random() for _ in range(cells_x)] for _ in range(cells_y)]

    def smooth(t):
        return t * t * (3 - 2 * t)

    def at(x, y):
        gx, gy = x / SIZE * cells_x, y / SIZE * cells_y
        x0, y0 = int(gx), int(gy)
        tx, ty = smooth(gx - x0), smooth(gy - y0)
        a, b = grid[y0 % cells_y][x0 % cells_x], grid[y0 % cells_y][(x0 + 1) % cells_x]
        c, d = grid[(y0 + 1) % cells_y][x0 % cells_x], grid[(y0 + 1) % cells_y][(x0 + 1) % cells_x]
        return (a * (1 - tx) + b * tx) * (1 - ty) + (c * (1 - tx) + d * tx) * ty

    return at


def draw(value, palette, shares):
    """Sorts the pixels by value and gives each color its share, darkest first."""
    cells = sorted(((value(x, y), x, y) for x in range(SIZE) for y in range(SIZE)))
    image = Image.new('RGB', (SIZE, SIZE))
    index, limit = 0, shares[0]
    for i, (_, x, y) in enumerate(cells):
        while i >= limit * SIZE * SIZE and index + 1 < len(palette):
            index += 1
            limit += shares[index]
        image.putpixel((x, y), tuple(int(palette[index][c:c + 2], 16) for c in (0, 2, 4)))
    return image


def limestone():
    wide, fine, speck = tileable_noise(3, 3, 5), tileable_noise(4, 8, 16), random.Random(5)
    spots = {(speck.randrange(16), speck.randrange(16)) for _ in range(9)}
    return draw(lambda x, y: wide(x, y) + 0.7 * fine(x, y) - (0.9 if (x, y) in spots else 0),
                ['a0957a', 'b9ae90', 'c8bd9f', 'd4caae', 'e0d8c0'], [.06, .22, .34, .28, .10])


def shale():
    leaf, wave = tileable_noise(11, 4, 16), tileable_noise(12, 2, 2)
    return draw(lambda x, y: leaf(x, (y + 2 * wave(x, 0)) % 16) + 0.25 * tileable_noise(13, 16, 16)(x, y),
                ['3f3d3a', '4d4b48', '5b5955', '696762', '787670'], [.12, .26, .30, .22, .10])


def gneiss():
    wave, band, grain = tileable_noise(21, 2, 1), tileable_noise(25, 1, 6), tileable_noise(22, 16, 16)
    return draw(lambda x, y: band(0, (y + 3 * wave(x, 0)) % 16) + 0.9 * grain(x, y),
                ['5f5b61', '787479', '8f8b8c', 'a39f9d', 'b8b3ad'], [.10, .22, .32, .26, .10])


def peridotite():
    grain, fine = tileable_noise(31, 8, 8), tileable_noise(33, 16, 16)
    return draw(lambda x, y: grain(x, y) + 1.1 * fine(x, y),
                ['39402f', '474f3b', '555e47', '646d54', '788165'], [.10, .26, .34, .22, .08])


ROCKS = {'limestone': limestone, 'shale': shale, 'gneiss': gneiss, 'peridotite': peridotite}

if __name__ == '__main__':
    images = {name: function() for name, function in ROCKS.items()}
    for name, image in images.items():
        path = OUT / name / 'stone.png'
        path.parent.mkdir(parents=True, exist_ok=True)
        image.save(path)
    if len(sys.argv) > 1:
        sheet = Image.new('RGB', (len(images) * 200, 192), (255, 255, 255))
        for i, image in enumerate(images.values()):
            tiled = Image.new('RGB', (48, 48))
            for k in range(9):
                tiled.paste(image, (k % 3 * 16, k // 3 * 16))
            sheet.paste(tiled.resize((192, 192), Image.NEAREST), (i * 200, 0))
        sheet.save(sys.argv[1])
