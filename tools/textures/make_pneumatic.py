"""Logic driven by steam and air, before electricity: the way to the circuits of the steam age. Needs Pillow.

    python tools/textures/make_pneumatic.py               writes the textures into the mod
    python tools/textures/make_pneumatic.py <sheet.png>   only draws the whole way on one sheet

The idea is real: in the sixties logic was built from channels milled into a plate, a jet of air switched another one.
Programs were punched cards, as in the looms and in the analytical engine of Babbage.
"""
import json
import sys

from PIL import Image, ImageDraw, ImageFont

import make_circuits as C
from make_textures import ASSETS

ITEMS = ASSETS / "textures/item"

BRASS = ["fff0b0", "f0c860", "c89a3c", "966c24", "644414"]
IRON = ["c8c8c8", "a8a8a8", "828282", "5e5e5e", "3c3c3c"]
OUTLINE = "3a2810"
STEAM = ["ffffff", "e4ecf0", "b8c4cc"]
PAPER = ["f4ead0", "e0d2b0", "c4b088", "8a7450"]


def rgb(value):
    return tuple(int(value[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


class Picture:
    def __init__(self):
        self.image = Image.new("RGBA", (16, 16))

    def dot(self, x, y, value):
        if 0 <= x < 16 and 0 <= y < 16:
            self.image.putpixel((x, y), rgb(value))

    def box(self, x0, y0, x1, y1, ramp=BRASS, outline=OUTLINE):
        """A block lit from the upper left, with an outline."""
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                if x in (x0, x1) or y in (y0, y1):
                    value = outline
                elif x == x0 + 1 or y == y0 + 1:
                    value = ramp[1]
                elif x == x1 - 1 or y == y1 - 1:
                    value = ramp[3]
                else:
                    value = ramp[2]
                self.dot(x, y, value)
        return self

    def mark(self, tier):
        """The mark of the tier in the lower right corner, as on all circuits."""
        dark, middle, light = C.TIERS[tier]
        for y, line in enumerate(["ddddd", "dlmmd", "dmmmd", "ddddd"]):
            for x, char in enumerate(line):
                self.dot(11 + x, 12 + y, {"d": dark, "m": middle, "l": light}[char])
        return self


def valve():
    """A logic element: a jet in on the left, out on the right and below, a membrane under the wide cap."""
    p = Picture()
    p.box(0, 8, 4, 12).box(11, 8, 15, 12)  # pipes left and right
    p.box(4, 6, 11, 13)  # body
    p.box(2, 3, 13, 6)  # the housing of the membrane
    p.box(6, 0, 9, 3)  # its stem
    p.box(6, 13, 9, 15)  # the way out below
    for x in range(3, 13):
        p.dot(x, 5, BRASS[3])
    for x in (1, 2, 12, 13):
        p.dot(x, 9, BRASS[0])
    p.dot(3, 4, BRASS[0])
    p.dot(7, 1, BRASS[0])
    return [p.image]


def plate():
    """The board of the mod, of brass, with channels milled along its traces."""
    source = Image.open(ITEMS / "plastic_printed_circuit_board.png").convert("RGBA").crop((0, 0, 16, 16))
    traces = {(0xe7, 0xc3, 0x00), (0xff, 0xde, 0x00)}
    image = source.copy()
    for y in range(16):
        for x in range(16):
            r, g, b, a = source.getpixel((x, y))
            if not a:
                continue
            if (r, g, b) in traces:
                value = BRASS[4] if (r, g, b) == (0xe7, 0xc3, 0x00) else "4a3010"
            else:
                light = max(r, g, b) / 255
                value = BRASS[min(4, max(0, round((1 - light) * 6.5 - 0.6)))]
            image.putpixel((x, y), rgb(value))
    return [image]


def card():
    """A punched card: the program of a steam computer."""
    p = Picture()
    for y in range(3, 13):
        for x in range(1, 15):
            edge = x in (1, 14) or y in (3, 12)
            p.dot(x, y, PAPER[3] if edge else PAPER[2] if y == 11 or x == 13 else PAPER[0])
    for x, y in ((1, 3), (2, 3), (1, 4)):  # the cut corner
        p.image.putpixel((x, y), (0, 0, 0, 0))
    p.dot(2, 4, PAPER[3])
    holes = ["1011", "0110", "1101", "0011", "1010", "0101", "1100", "0110", "1001", "0111", "1010"]
    for i, column in enumerate(holes):
        for j, bit in enumerate(column):
            if bit == "1":
                p.dot(2 + i, 5 + j * 2, "4a3a26")
    return [p.image]


def circuit(frame):
    """The circuit of the steam age: a plate with two elements and a gauge. Steam escapes from it now and then."""
    p = Picture()
    p.box(0, 2, 15, 12)  # the plate
    for x in range(2, 14):  # a channel across
        p.dot(x, 7, BRASS[4])
    for y in range(4, 11):
        p.dot(5, y, BRASS[4])
        p.dot(10, y, BRASS[4])
    p.box(3, 3, 7, 6).box(8, 8, 12, 11)  # two elements
    for x, y in ((11, 3), (12, 3), (13, 3), (10, 4), (14, 4), (10, 5), (14, 5), (11, 6), (12, 6), (13, 6)):
        p.dot(x, y, OUTLINE)  # a gauge
    for x, y in ((11, 4), (12, 4), (13, 4), (11, 5), (13, 5)):
        p.dot(x, y, "f4f4f0")
    p.dot(12, 5, "c02818")
    p.dot(13 if frame else 11, 4, "c02818")
    for x in (2, 4, 6, 8, 10):  # the pipes to plug it in, as the contacts of the mod
        p.dot(x, 13, OUTLINE)
        p.dot(x, 14, BRASS[2])
    if frame:
        for x, y, i in ((1, 1, 2), (2, 0, 1), (0, 0, 0), (3, 1, 2)):
            p.dot(x, y, STEAM[i])
    return p.mark("ULV").image


def engine(frame):
    """A difference engine of Babbage: columns of flat number wheels on shafts, in an iron frame. The wheels turn."""
    p = Picture()
    p.box(0, 1, 15, 15, IRON, "29251f")
    for x in range(2, 14):
        for y in range(3, 14):
            p.dot(x, y, "1c1814")
    p.box(5, 0, 10, 2, IRON, "29251f")
    for column, x in enumerate((3, 7, 11)):
        for y in range(3, 14):  # the shaft
            p.dot(x + 1, y, IRON[2])
        for row, y in enumerate((4, 7, 10)):
            turn = (frame + column + row) % 2
            for dx, value in enumerate((BRASS[0], BRASS[1], BRASS[2])):
                p.dot(x + dx, y, value)
            for dx in range(3):  # the teeth below move along
                p.dot(x + dx, y + 1, BRASS[3] if (dx + turn) % 2 else BRASS[4])
            p.dot(x + 2 * turn, y, "4a3010")  # a figure on the wheel
    return p.mark("LV").image


STEPS = [
    ("pneumatic_valve", valve(), 1, "Логический\nклапан", "струя пара\nпереключает другую"),
    ("fluidic_plate", plate(), 1, "Плата\nс каналами", "латунь,\nфрезеровка"),
    ("punched_card", card(), 1, "Перфокарта", "программа:\nбумага и пробойник"),
    ("pneumatic_circuit", [circuit(0), circuit(0), circuit(0), circuit(1)], 6, "Паровая\nсхема",
     "плата, клапаны\nи манометр, ULV"),
    ("difference_engine", [engine(0), engine(1)], 5, "Разностная\nмашина", "колёса и карты,\nLV"),
]


def save(folder):
    for name, frames, speed, *_ in STEPS:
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
    mod = ["vacuum_tube", "nand_chip", "basic_electronic_circuit"]
    image = Image.new("RGBA", (5 * 170 + 20, 400), (198, 198, 198, 255))
    draw = ImageDraw.Draw(image)
    for i, (name, frames, _, title, how) in enumerate(STEPS):
        x = 20 + i * 170
        image.alpha_composite(slot(frames[-1]), (x, 20))
        draw.multiline_text((x, 118), title, font=font, fill="black")
        draw.multiline_text((x, 160), how, font=small, fill=(70, 70, 70, 255))
    draw.text((20, 230), "Рядом со схемами мода тех же тиров:", font=font, fill="black")
    for i, name in enumerate(mod):
        icon = Image.open(ITEMS / f"{name}.png").convert("RGBA").crop((0, 0, 16, 16))
        image.alpha_composite(slot(icon), (20 + i * 120, 260))
    image.convert("RGB").save(file, optimize=True)


if __name__ == "__main__":
    if len(sys.argv) > 1:
        sheet(sys.argv[1])
    else:
        save(ITEMS)
