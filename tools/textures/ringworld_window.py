"""A mockup of the window of the ringworld controller, with the textures of the mod and the font of the game.

    python tools/textures/ringworld_window.py <folder with assets/minecraft of the game> <folder for the pictures>

The size and the places are the ones of the design, so the window can be built after it.
"""
import json
import sys
from math import atan2, cos, pi, sin
from pathlib import Path

from PIL import Image

from make_textures import ASSETS

GAME, OUT = Path(sys.argv[1]), Path(sys.argv[2])
WIDTH, HEIGHT = 352, 222

TEXT, DIM, GOOD, WARN, TITLE = "e8e6f0", "9a94b4", "7ee08a", "ffc24a", "404040"


def texture(path):
    return Image.open(ASSETS / "textures" / f"{path}.png").convert("RGBA")


def rgb(value):
    return tuple(int(value[i:i + 2], 16) for i in (0, 2, 4))


class Font:
    def __init__(self):
        self.glyphs = {}
        providers = json.loads((GAME / "assets/minecraft/font/include/default.json").read_text(encoding="utf-8"))
        for provider in reversed(providers["providers"]):
            if provider["type"] != "bitmap":
                continue
            # letters with something on top, like the Russian ones, are 12 pixels high
            height = provider.get("height", 8)
            name = provider["file"].split(":")[1]
            image = Image.open(GAME / "assets/minecraft/textures" / name).convert("RGBA")
            for row, line in enumerate(provider["chars"]):
                for column, char in enumerate(line):
                    glyph = image.crop((column * 8 + column * (image.width // 16 - 8), row * height,
                                        column * (image.width // 16) + image.width // 16, (row + 1) * height))
                    box = glyph.getbbox()
                    if char != "\0" and box:
                        self.glyphs[char] = glyph.crop((0, 0, box[2], height))

    def width(self, text):
        return sum(self.glyphs[char].width + 1 if char in self.glyphs else 4 for char in text) - 1

    def draw(self, image, x, y, text, color, align=0):
        """align: 0 left, 0.5 middle, 1 right"""
        x -= round(self.width(text) * align)
        for char in text:
            glyph = self.glyphs.get(char)
            if glyph:
                tinted = Image.new("RGBA", glyph.size, rgb(color) + (255,))
                image.paste(tinted, (x, y - (glyph.height - 8) * 3 // 4), glyph.getchannel("A"))
                x += glyph.width + 1
            else:
                x += 4


FONT = Font()


def nine(image, source, x, y, width, height, border):
    """A texture that keeps its border, like adaptable() of the library."""
    size = source.width
    for tx in range(width):
        for ty in range(height):
            sx = tx if tx < border else size - (width - tx) if tx >= width - border else border + (tx - border) % (size - 2 * border)
            sy = ty if ty < border else size - (height - ty) if ty >= height - border else border + (ty - border) % (size - 2 * border)
            pixel = source.getpixel((sx, sy))
            if pixel[3]:
                image.putpixel((x + tx, y + ty), pixel)


def screen(image, x, y, width, height):
    """A dark screen, pressed into the panel."""
    image.paste((55, 55, 55, 255), (x, y, x + width, y + height))
    image.paste((255, 255, 255, 255), (x + 1, y + 1, x + width, y + height))
    image.paste((10, 8, 18, 255), (x + 1, y + 1, x + width - 1, y + height - 1))


def bar(image, x, y, width, height, part, color, back="26213a"):
    image.paste(rgb("4a4468") + (255,), (x, y, x + width, y + height))
    image.paste(rgb(back) + (255,), (x + 1, y + 1, x + width - 1, y + height - 1))
    fill = round((width - 2) * part)
    if fill:
        image.paste(rgb(color) + (255,), (x + 1, y + 1, x + 1 + fill, y + height - 1))
        light = tuple(min(255, c + 50) for c in rgb(color)) + (255,)
        image.paste(light, (x + 1, y + 1, x + 1 + fill, y + 2))


def button(image, x, y, width, text, active=True):
    light, middle, dark = ((255, 255, 255), (198, 198, 198), (85, 85, 85)) if active else \
        ((170, 170, 170), (150, 150, 150), (95, 95, 95))
    image.paste((0, 0, 0, 255), (x, y, x + width, y + 16))
    image.paste(dark + (255,), (x + 1, y + 1, x + width - 1, y + 15))
    image.paste(light + (255,), (x + 1, y + 1, x + width - 2, y + 14))
    image.paste(middle + (255,), (x + 2, y + 2, x + width - 2, y + 14))
    FONT.draw(image, x + width // 2, y + 4, text, TITLE if active else "6e6e6e", 0.5)


SYSTEMS = ["frame", "spin", "air", "shade", "water", "soil", "shield", "thruster"]
NAMES = {"frame": "Каркас", "spin": "Вращение", "air": "Воздух", "shade": "Тень", "water": "Вода", "soil": "Почва",
         "shield": "Щит", "thruster": "Двигатели"}


def window(progress, chosen, details, status, energy, cabins, complete):
    image = Image.new("RGBA", (WIDTH, HEIGHT))
    nine(image, texture("gui/base/background"), 0, 0, WIDTH, HEIGHT, 4)
    FONT.draw(image, 8, 6, "Управление кольцом", TITLE)
    total = sum(progress.values()) / len(progress)
    FONT.draw(image, WIDTH - 8, 6, f"Построено {int(total * 100)}%", TITLE, 1)

    # the elevator: the anchor below, the ring above, the cabins on their way
    screen(image, 7, 18, 40, 146)
    image.paste(rgb("b8b3ca") + (255,), (26, 34, 28, 146))
    for x in range(8, 46):
        edge = (x - 26.5) ** 2
        image.putpixel((x, round(24 + edge / 60)), rgb("f1eff7") + (255,))
        for i in range(1, 5):
            image.putpixel((x, round(24 + edge / 60) + i), rgb("6cc070" if (x // 5) % 3 else "3f86d8") + (255,))
        for y in range(round(144 + edge / 45), 163):
            image.putpixel((x, y), rgb("7ab8f0" if y < 146 + edge / 45 else "4f9c58" if (x + y) % 7 else "3f86d8") + (255,))
    cabin = texture("gui/ringworld/cabin")
    for y in cabins:
        image.alpha_composite(cabin, (20, y))

    # the ring: a sector for every system
    screen(image, 51, 18, 146, 146)
    plan, built = texture("gui/ringworld/ring_plan"), texture("gui/ringworld/ring_built")
    image.alpha_composite(plan, (60, 27))
    for x in range(128):
        for y in range(128):
            turn = (atan2(x - 63.5, 63.5 - y) / 2 / pi) % 1 * len(SYSTEMS)
            if turn % 1 <= progress[SYSTEMS[int(turn)]] and built.getpixel((x, y))[3]:
                image.putpixel((60 + x, 27 + y), built.getpixel((x, y)))
    image.alpha_composite(texture("gui/ringworld/star" if complete else "gui/ringworld/star_dim"), (104, 71))
    for i, name in enumerate(SYSTEMS):
        angle = 2 * pi * (i + 0.5) / len(SYSTEMS)
        x, y = round(124 + 35 * sin(angle)) - 8, round(91 - 35 * cos(angle)) - 8
        icon = texture(f"gui/ringworld/system_{name}")
        if not progress[name]:
            icon = Image.merge("RGBA", [band.point(lambda v: v * 2 // 5) for band in icon.split()[:3]] + [icon.getchannel("A")])
        if name == chosen:
            for a in range(-2, 18):
                for b in (-2, 17):
                    image.putpixel((x + a, y + b), rgb(WARN) + (255,))
                    image.putpixel((x + b, y + a), rgb(WARN) + (255,))
        image.alpha_composite(icon, (x, y))

    # what the chosen system needs and what it gives
    screen(image, 201, 18, 144, 146)
    details(image, 207, 24)

    # what is going on, in words
    bar(image, 7, 168, 338, 10, energy[0], "e0b83c")
    FONT.draw(image, WIDTH // 2 + 1, 170, energy[1], "3f3a20", 0.5)
    FONT.draw(image, WIDTH // 2, 169, energy[1], "ffffff", 0.5)
    for i, (text, color) in enumerate(status):
        FONT.draw(image, 8, 184 + i * 11, text, color)
    return image


def item(image, x, y, path, tint):
    """Cells and plates have the color of what they are made of or filled with."""
    def tinted(icon, color):
        bands = [band.point(lambda v, t=t: v * t // 255) for band, t in zip(icon.split(), rgb(color))]
        return Image.merge("RGBA", bands + [icon.getchannel("A")])

    if path.endswith("cell"):
        image.alpha_composite(texture(f"{path}/base").crop((0, 0, 16, 16)), (x, y))
        image.alpha_composite(tinted(texture(f"{path}/overlay").crop((0, 0, 16, 16)), tint), (x, y))
    else:
        icon = texture(path).crop((0, 0, 16, 16))
        image.alpha_composite(tinted(icon, tint) if "material_sets" in path else icon, (x, y))


def building(image, x, y):
    image.alpha_composite(texture("gui/ringworld/system_air"), (x, y))
    FONT.draw(image, x + 20, y, "Воздух", TEXT)
    FONT.draw(image, x + 20, y + 10, "62%", WARN)
    FONT.draw(image, x + 132, y + 10, "ещё 3 ч 10 мин", DIM, 1)
    FONT.draw(image, x, y + 24, "Даст:", DIM)
    FONT.draw(image, x + 32, y + 24, "дышать без", GOOD)
    FONT.draw(image, x + 32, y + 34, "скафандра", GOOD)
    rows = [("item/universal_fluid_cell", "Азот", "480К / 620К", 0.77, "5a9cf0"),
            ("item/universal_fluid_cell", "Кислород", "96К / 165К", 0.58, "5ad0e8"),
            ("item/material_sets/dull/plate", "Нейтроний", "4,1К / 8,2К", 0.5, "c8ccd8"),
            ("item/optical_processor_mainframe", "Мейнфрейм", "40 / 64", 0.625, "ff8a1e")]
    for i, (icon, name, amount, part, color) in enumerate(rows):
        top = y + 48 + i * 22
        item(image, x, top, icon, color)
        FONT.draw(image, x + 20, top, name, TEXT)
        FONT.draw(image, x + 132, top, amount, DIM, 1) if FONT.width(name) + FONT.width(amount) < 108 else \
            FONT.draw(image, x + 132, top, amount.split(" / ")[0], DIM, 1)
        bar(image, x + 20, top + 10, 112, 5, part, color)


def finished(image, x, y):
    FONT.draw(image, x + 66, y + 2, "Кольцо построено", GOOD, 0.5)
    for i, name in enumerate(SYSTEMS):
        top = y + 18 + i * 14
        icon = texture(f"gui/ringworld/system_{name}").resize((12, 12), Image.Resampling.BOX)
        image.alpha_composite(icon, (x, top - 2))
        FONT.draw(image, x + 18, top, NAMES[name], TEXT)
        FONT.draw(image, x + 132, top, "работает", GOOD, 1)


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    first = window({"frame": 1, "spin": 1, "air": 0.62, "shade": 0.2, "water": 0, "soil": 0, "shield": 0, "thruster": 0},
                   "air", building,
                   [("Груз идёт: 12 рейсов в минуту", TITLE), ("Не хватает: нейтроний", "a03020")],
                   (0.43, "8,6 млрд EU/т из 20 млрд"), (58, 112), False)
    button(first, 196, 199, 72, "Что везти")
    button(first, 273, 199, 72, "Подняться")
    last = window(dict.fromkeys(SYSTEMS, 1), None, finished,
                  [("Лифт свободен", TITLE), ("На кольце: 2 игрока", TITLE)],
                  (0.12, "2,4 млрд EU/т из 20 млрд"), (120,), True)
    button(last, 196, 199, 72, "Что везти", False)
    button(last, 273, 199, 72, "Подняться")
    for name, picture in (("ringworld-window-1", first), ("ringworld-window-2", last)):
        picture.resize((WIDTH * 3, HEIGHT * 3), Image.Resampling.NEAREST).save(OUT / f"{name}.png", optimize=True)


if __name__ == "__main__":
    main()
