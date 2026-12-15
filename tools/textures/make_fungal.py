"""Circuits grown from fungi: the way from the spores to the mainframe. Needs Pillow.

    python tools/textures/make_fungal.py               writes the textures into the mod
    python tools/textures/make_fungal.py <sheet.png>   only draws the whole way on one sheet

The idea is real: grown mycelium of the shiitake works as a memristor, and the threads of a fungus carry electric
pulses. The boards and the dish are the shapes of the mod with other colors, so they look like their neighbours. The
circuits use the four shapes of the lines of the mod, the core is a net of glowing threads.
"""
import json
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

import make_circuits as C
from make_textures import ASSETS

ITEMS = ASSETS / "textures/item"

# the mycelium: white felt, from light to dark
FELT = ["fbf7ec", "ece4cf", "d6cbb0", "b5a888", "8c7f62", "5e5440"]
# the glow of the threads, as foxfire: 1 dark to 6 light
GLOW = {"1": "0e2a1a", "2": "17482c", "3": "1f7a44", "4": "34b866", "5": "7de8a0", "6": "d4ffe0", "l": "5fe08a"}
# the cap of a shiitake
CAP = {"1": "c48c58", "2": "a06c40", "3": "7a4e2c", "4": "56361e"}


def rgb(value):
    return tuple(int(value[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


def load(name):
    return Image.open(ITEMS / f"{name}.png").convert("RGBA").crop((0, 0, 16, 16))


def felt(image, keep=()):
    """Grey shapes of the mod in the colors of mycelium, with a few fibres in it."""
    out = image.copy()
    for y in range(16):
        for x in range(16):
            r, g, b, a = image.getpixel((x, y))
            if not a or (r, g, b) in keep:
                continue
            light = max(r, g, b) / 255
            step = min(5, max(0, round((1 - light) * 7.2 - 0.6)))
            # fibres: some pixels one step darker in a pattern that is not a grid
            if step < 3 and (x * 5 + y * 3) % 11 == 0:
                step += 1
            out.putpixel((x, y), rgb(FELT[step]))
    return out


def grid(text, colors):
    image = Image.new("RGBA", (16, 16))
    lines = text.strip("\n").split("\n")
    assert len(lines) == 16 and all(len(line) == 16 for line in lines), [(i, len(l)) for i, l in enumerate(lines)]
    for y, line in enumerate(lines):
        for x, char in enumerate(line):
            if char != ".":
                image.putpixel((x, y), rgb(colors[char]))
    return image


# ------------------------------------------------------------------------------------------------------- the steps

SPORES = """
................
......kkkk......
......koOk......
......kooP......
.....kkPPkk.....
....kceffffbk...
....kefffffbk...
....kcf3ffbbk...
....kc433423k...
....kc342334k...
....k3423243k...
....kc232432k...
....k1232321k...
....kk12121kk...
.....kkkkkkk....
................
"""
SPORE_COLORS = {"k": "2c3a48", "c": "d4e5f7", "e": "ffffff", "f": "b3cfec", "b": "8badd0",
                "o": "c48c58", "O": "a06c40", "P": "7a4e2c",
                "1": "2a1a24", "2": "4a3040", "3": "6e4a5a", "4": "9a7484"}


def spores():
    return [grid(SPORES, SPORE_COLORS)]


def culture():
    """The dish of the mod with white mycelium in it. Its tips glow, one after another."""
    dish = load("petri_dish")
    frames = []
    tips = [(5, 7), (10, 6), (8, 10), (12, 9), (4, 9)]
    for frame in range(len(tips)):
        image = dish.copy()
        for y in range(5, 12):
            for x in range(2, 14):
                dx, dy = (x - 7.5) / 5.6, (y - 8.2) / 2.9
                if dx * dx + dy * dy <= 1 and not image.getpixel((x, y))[3]:
                    far = (dx * dx + dy * dy) ** 0.5
                    step = 0 if far < 0.35 else 1 if far < 0.7 else 2
                    if (x * 7 + y * 5) % 9 == 0:
                        step += 1
                    image.putpixel((x, y), rgb(FELT[step]))
        for i, tip in enumerate(tips):
            image.putpixel(tip, rgb(GLOW["6" if i == frame else "4"]))
        frames.append(image)
    return frames


def mat():
    return [felt(load("material_sets/dull/plate"))]


def board():
    return [felt(load("plastic_circuit_board"))]


def printed_board():
    """The threads grew along the traces. A pulse runs over them."""
    source = load("plastic_printed_circuit_board")
    traces = {(0xe7, 0xc3, 0x00), (0xff, 0xde, 0x00)}
    places = sorted((x + y, x, y) for x in range(16) for y in range(16) if source.getpixel((x, y))[:3] in traces)
    base = felt(source, traces)
    frames = []
    for frame in range(6):
        image = base.copy()
        for order, x, y in places:
            near = (order - frame * 4) % 24
            image.putpixel((x, y), rgb(GLOW["6" if near < 2 else "5" if near < 5 else "4"]))
        frames.append(image)
    return frames


MEMRISTOR = """
................
................
................
.....kkkkkk.....
...kk111122kk...
..k1112222223k..
.k112222222333k.
.k222222233334k.
.kkg5g5g5g5g5kk.
......kuvk......
......kuvk......
..kkkkkuvkkkkk..
.GkSSSSuvSSSskG.
.gkzzzzzzzzzzkg.
..kkkkkkkkkkkk..
................
"""


def memristor():
    """A grown shiitake on a ceramic chip, as in the real experiment. Its gills glow while it remembers."""
    colors = {**CAP, "k": "29251f", "u": "fbf7ec", "v": "d6cbb0", "S": "d8d8d8", "s": "a8a8a8", "z": "828282",
              "G": "e7a052", "g": "a8662a"}
    frames = []
    for glow in ("3", "4", "5", "4"):
        frames.append(grid(MEMRISTOR, {**colors, "5": GLOW[glow]}))
    return frames


# ---------------------------------------------------------------------------------------------------- the circuits

C.BOARDS["fungal"] = {"k": "4a3e2c", "a": "fbf7ec", "b": "d6cbb0", "c": "b5a888", "t": "5fe08a"}
C.PACKAGES["fungal"] = {"p": "c48c58", "q": "a06c40", "r": "7a4e2c"}  # the chip is sealed under a cap
C.CASES["fungal"] = {"C": "cdb48c", "D": "a88d64", "E": "7a6344", "F": "5a4832", "d": "142018"}  # mycelium leather
C.CORES["fungal"] = GLOW
C.LIQUIDS["fungal"] = {"x": "1c2a22", "y": "8c7f62", "u": "fbf7ec", "v": "d6cbb0"}


def threads():
    """A net of threads in 6x6, a pulse runs from the middle outwards."""
    net = ["3.3..3", ".3.33.", "3.33.3", ".33.3.", "3.3.33", ".3..3."]
    frames = []
    for frame in range(6):
        rows = []
        for y, line in enumerate(net):
            row = ""
            for x, char in enumerate(line):
                far = round(abs(x - 2.5) + abs(y - 2.5))
                if char == ".":
                    row += "1" if (x + y) % 2 else "2"
                else:
                    near = (far - frame) % 6
                    row += "6" if near == 0 else "5" if near == 1 else "4" if near == 2 else "3"
            rows.append(row)
        frames.append(rows)
    return frames


# a grow tank: mushrooms in the dark, their caps glow
TANK = ["pqqqqqqr", "xx4664xx", "x455554x", "xx3uv3xx", "xxxuv465", "56xuvxvx", "xvxuvxvx", "yyyyyyyy", "pqqqqqqr"]


def tank():
    frames = []
    for shift in (0, 1, 2, 1):
        frames.append(["".join(str(min(6, int(c) + shift)) if c in "3456" else c for c in line) for line in TANK])
    return frames


C.CORE["fungal"] = threads()
C.INSIDE["fungal"] = tank()
C.LINES["fungal"] = 3  # a draft: the chip on HV, the mainframe on LuV, as the nano line
C.SPEED["fungal"] = 4


def circuits():
    lines = C.LINES
    try:
        C.LINES = {"fungal": lines["fungal"]}
        yield from C.processors()
    finally:
        C.LINES = lines


STEPS = [
    ("fungal_spores", spores(), 1, "Споры", "из грибов\nв центрифуге"),
    ("mycelium_culture", culture(), 8, "Культура\nмицелия", "споры и агар\nв чашке Петри"),
    ("mycelium_sheet", mat(), 1, "Лист\nмицелия", "культура\nи опилки"),
    ("mycelium_circuit_board", board(), 1, "Плата\nиз мицелия", "лист,\nпресс и смола"),
    ("mycelium_printed_circuit_board", printed_board(), 3, "Выращенная\nплата", "гифы растут\nпо дорожкам"),
    ("fungal_memristor", memristor(), 6, "Грибной\nмемристор", "шляпка шиитаке\nна керамике"),
]


def all_textures():
    for name, frames, speed, *_ in STEPS:
        yield name, frames, speed
    for name, frames, speed, _ in circuits():
        yield name, frames, speed


def save(folder):
    for name, frames, speed in all_textures():
        strip = Image.new("RGBA", (16, 16 * len(frames)))
        for i, frame in enumerate(frames):
            strip.paste(frame, (0, 16 * i))
        strip.save(folder / f"{name}.png", optimize=True)
        meta = folder / f"{name}.png.mcmeta"
        if len(frames) > 1:
            meta.write_text(json.dumps({"animation": {"frametime": speed}}, indent=2) + "\n", encoding="utf-8",
                            newline="\n")


def slot(frame, scale=5):
    back = Image.new("RGBA", (18 * scale, 18 * scale), (139, 139, 139, 255))
    draw = ImageDraw.Draw(back)
    draw.rectangle((0, 0, 18 * scale - 1, scale - 1), fill=(55, 55, 55, 255))
    draw.rectangle((0, 0, scale - 1, 18 * scale - 1), fill=(55, 55, 55, 255))
    draw.rectangle((scale, 17 * scale, 18 * scale - 1, 18 * scale - 1), fill=(255, 255, 255, 255))
    draw.rectangle((17 * scale, scale, 18 * scale - 1, 18 * scale - 1), fill=(255, 255, 255, 255))
    back.alpha_composite(frame.resize((16 * scale, 16 * scale), Image.Resampling.NEAREST), (scale, scale))
    return back


def sheet(file):
    font = ImageFont.truetype("C:/Windows/Fonts/segoeui.ttf", 15)
    small = ImageFont.truetype("C:/Windows/Fonts/segoeui.ttf", 13)
    image = Image.new("RGBA", (6 * 160 + 20, 470), (198, 198, 198, 255))
    draw = ImageDraw.Draw(image)
    for i, (name, frames, _, title, how) in enumerate(STEPS):
        x = 20 + i * 160
        image.alpha_composite(slot(frames[0]), (x, 20))
        if i:
            draw.polygon([(x - 52, 60), (x - 28, 60), (x - 28, 52), (x - 14, 65), (x - 28, 78), (x - 28, 70),
                          (x - 52, 70)], fill=(90, 90, 90, 255))
        draw.multiline_text((x, 118), title, font=font, fill="black")
        draw.multiline_text((x, 160), how, font=small, fill=(70, 70, 70, 255))
    names = ["Процессор", "Сборка", "Компьютер", "Мейнфрейм"]
    for i, (name, frames, _, _) in enumerate(circuits()):
        x = 20 + (i + 1) * 160
        image.alpha_composite(slot(frames[2]), (x, 250))
        if i:
            draw.polygon([(x - 52, 290), (x - 28, 290), (x - 28, 282), (x - 14, 295), (x - 28, 308), (x - 28, 300),
                          (x - 52, 300)], fill=(90, 90, 90, 255))
        draw.text((x, 348), names[i], font=font, fill="black")
    draw.multiline_text((20, 262), "Схемы:\nплата,\nмемристор\nи гифы", font=font, fill="black")
    draw.text((20, 420), "Метка тира — черновик: процессор HV, мейнфрейм LuV, как у нано-линейки.", font=small,
              fill=(70, 70, 70, 255))
    image.convert("RGB").save(file, optimize=True)


if __name__ == "__main__":
    if len(sys.argv) > 1:
        sheet(sys.argv[1])
    else:
        save(ITEMS)
