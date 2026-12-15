"""The parts of the four lines of circuits above UV: their boards and one special part each. Needs Pillow.

    python tools/textures/make_future.py               writes the textures into the mod
    python tools/textures/make_future.py <sheet.png>   only draws them on one sheet

Every board is the board of the mod made of a material of the tier of its line, the traces glow in the color of the
line. The parts start from real physics, as the rule of the fork asks: a laser diode, a trap holding single ions, a drop
of strange matter in a magnetic bottle, a small black hole that shines.
"""
import json
import sys
from colorsys import hsv_to_rgb
from math import cos, pi, sin

from PIL import Image, ImageDraw, ImageFont

import high_circuits as H
from make_textures import ASSETS

ITEMS = ASSETS / "textures/item"
STEEL = ["e8e8ec", "c4c4cc", "9a9aa6", "6e6e7c", "46464f"]
GOLD = ["fff2b0", "f0c858", "c8962c", "8e6418", "5a3c0c"]
OUTLINE = "1e1c24"


def rgb(value):
    return tuple(int(value[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


def ramp(hue, saturation, light=1.0):
    """Five shades of a material, from light to dark."""
    shades = []
    for value in (1.0, 0.86, 0.7, 0.54, 0.38):
        r, g, b = hsv_to_rgb(hue / 360, saturation, min(1.0, value * light))
        shades.append("%02x%02x%02x" % (round(r * 255), round(g * 255), round(b * 255)))
    return shades


def shade(image, colors, keep=()):
    """Grey shapes of the mod in the shades of a material."""
    out = image.copy()
    for y in range(16):
        for x in range(16):
            r, g, b, a = image.getpixel((x, y))
            if a and (r, g, b) not in keep:
                step = min(4, max(0, round((1 - max(r, g, b) / 255) * 6 - 0.4)))
                out.putpixel((x, y), rgb(colors[step]))
    return out


def load(name):
    return Image.open(ITEMS / f"{name}.png").convert("RGBA").crop((0, 0, 16, 16))


def boards(colors, glow):
    """The bare board and the printed one, a pulse runs over its traces."""
    bare = shade(load("plastic_circuit_board"), colors)
    source = load("plastic_printed_circuit_board")
    traces = {(0xe7, 0xc3, 0x00), (0xff, 0xde, 0x00)}
    places = sorted((x + y, x, y) for x in range(16) for y in range(16) if source.getpixel((x, y))[:3] in traces)
    base = shade(source, colors, traces)
    frames = []
    for frame in range(6):
        image = base.copy()
        for order, x, y in places:
            near = (order - frame * 4) % 24
            image.putpixel((x, y), rgb(glow["6" if near < 2 else "5" if near < 5 else "4"]))
        frames.append(image)
    return [bare], frames


class Picture:
    def __init__(self):
        self.image = Image.new("RGBA", (16, 16))

    def dot(self, x, y, value):
        x, y = int(round(x)), int(round(y))
        if 0 <= x < 16 and 0 <= y < 16 and value:
            self.image.putpixel((x, y), rgb(value))

    def box(self, x0, y0, x1, y1, colors, outline=OUTLINE, round_corners=False):
        """A block lit from the upper left."""
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                corner = x in (x0, x1) and y in (y0, y1)
                if corner and round_corners:
                    continue
                if x in (x0, x1) or y in (y0, y1):
                    value = outline
                elif x == x0 + 1 or y == y0 + 1:
                    value = colors[1]
                elif x == x1 - 1 or y == y1 - 1:
                    value = colors[3]
                else:
                    value = colors[2]
                self.dot(x, y, value)
        return self

    def cylinder(self, x0, y0, x1, y1, colors, outline=OUTLINE):
        """Upright, lit from the left: light, middle, dark from left to right."""
        width = x1 - x0 - 1
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                if x in (x0, x1) or y in (y0, y1):
                    self.dot(x, y, outline)
                else:
                    part = (x - x0 - 1) / max(1, width - 1)
                    self.dot(x, y, colors[0] if part < 0.2 else colors[1] if part < 0.45 else colors[2]
                             if part < 0.75 else colors[3])
        return self

    def disc(self, cx, cy, radius, colors):
        for y in range(16):
            for x in range(16):
                dx, dy = (x - cx) / radius, (y - cy) / radius
                far = dx * dx + dy * dy
                if far <= 1:
                    side = dx + dy
                    self.dot(x, y, colors[0] if side < -0.7 else colors[1] if side < 0 else colors[2]
                             if side < 0.7 else colors[3])
        return self


def laser_diode():
    """Optical: a laser diode in a metal can. Its beam flickers."""
    frames = []
    for frame in range(4):
        p = Picture()
        for x in (5, 8, 11):  # the leads
            for y in range(12, 16):
                p.dot(x, y, STEEL[2] if y < 15 else STEEL[3])
        p.cylinder(3, 9, 13, 12, STEEL)  # the flange
        p.cylinder(4, 4, 12, 10, STEEL)  # the can
        for x in range(5, 12):  # the window
            p.dot(x, 4, H.OPTICAL["h"] if x < 9 else H.OPTICAL["i"])
        p.dot(6, 5, "ffffff")
        light = ["4", "5", "6", "5"][frame]
        for y in range(0, 4):
            p.dot(8, y, H.OPTICAL[str(min(6, int(light) + (1 if y == 3 else 0)))])
        if frame == 2:
            p.dot(7, 1, H.OPTICAL["4"])
            p.dot(9, 1, H.OPTICAL["4"])
        p.dot(8, 5, H.OPTICAL["5"])
        frames.append(p.image)
    return frames


def ion_trap():
    """Nucleonic: a gilded chip with a slot, single ions hang in it and glow in turn."""
    frames = []
    for frame in range(6):
        p = Picture()
        p.box(1, 5, 14, 13, GOLD)
        for x in range(2, 14):  # the electrodes along the slot
            p.dot(x, 7, GOLD[0] if x % 2 else GOLD[2])
            p.dot(x, 11, GOLD[1] if x % 2 else GOLD[3])
        for x in range(2, 14):  # the slot
            p.dot(x, 8, "0a0e1c")
            p.dot(x, 9, "060814")
            p.dot(x, 10, "0a0e1c")
        for i, x in enumerate((4, 7, 10, 13)):
            if x > 12:
                continue
            bright = i == frame % 3
            p.dot(x, 9, H.NUCLEONIC["6" if bright else "2"])
            if bright:
                p.dot(x, 8, H.NUCLEONIC["3"])
                p.dot(x, 10, H.NUCLEONIC["3"])
        for x in range(3, 13, 2):  # the contacts below
            p.dot(x, 14, GOLD[2])
            p.dot(x, 15, GOLD[3])
        # the laser that reads them, across the top
        for x in range(0, 16):
            if (x + frame) % 3 == 0:
                p.dot(x, 3, H.NUCLEONIC["4"])
        frames.append(p.image)
    return frames


def strangelet():
    """Pulsar: a drop of strange matter held by fields in a glass capsule. A spark runs around it."""
    frames = []
    for frame in range(8):
        p = Picture()
        p.cylinder(4, 3, 11, 12, ["3a2a5a", "2a1c48", "1e1438", "160a30"])  # the glass
        p.box(3, 1, 12, 3, STEEL).box(3, 12, 12, 14, STEEL)  # the caps
        p.disc(7.5, 7.5, 2.3, [H.PULSAR["6"], H.PULSAR["5"], H.PULSAR["4"], H.PULSAR["3"]])
        angle = 2 * pi * frame / 8
        p.dot(7.5 + 3.2 * cos(angle), 7.5 + 1.2 * sin(angle), H.PULSAR["5"])
        p.dot(7.5 + 3.2 * cos(angle + pi), 7.5 + 1.2 * sin(angle + pi), H.PULSAR["3"])
        p.dot(5, 4, "b8a8e0")  # a glint on the glass
        p.dot(5, 5, "8a78c0")
        frames.append(p.image)
    return frames


def hawking():
    """Horizon: a tiny black hole in a ring of white dwarf diamond, it shines with Hawking radiation."""
    diamond = ["ffffff", "e8eef4", "c4ccd8", "8e98a8"]
    frames = []
    sparks = [(3, 3), (12, 4), (13, 11), (2, 12), (8, 1), (14, 7), (1, 7), (8, 14)]
    for frame in range(8):
        p = Picture()
        p.disc(7.5, 7.5, 6.6, diamond)
        p.disc(7.5, 7.5, 4.8, ["f09c38", "c06c1c", "7c3c10", "3a1a08"])  # the glowing rim
        p.disc(7.5, 7.5, 3.2, ["000000", "000000", "07060c", "07060c"])  # the hole
        for i in range(16):  # the outline of the ring
            angle = 2 * pi * i / 16
            p.dot(7.5 + 7.2 * cos(angle), 7.5 + 7.2 * sin(angle), None)
        p.dot(4, 4, "ffffff")
        for i, (x, y) in enumerate(sparks):
            if (i + frame) % 4 == 0:
                p.dot(x, y, H.HORIZON["6"])
            elif (i + frame) % 4 == 1:
                p.dot(x, y, H.HORIZON["4"])
        frames.append(p.image)
    return frames


# the traces of the horizon are dark, only the pulse shines
DARK_TRACES = {"4": "2a1608", "5": "c06c1c", "6": "ffd08a"}

# line: board material (English, Russian), its shades, the glow of the line, the part
LINES = [
    ("optical", "photonic_crystal", "Photonic Crystal", "фотонного кристалла", ramp(205, 0.14), H.OPTICAL,
     ("laser_diode", "Laser Diode", "Лазерный диод", laser_diode)),
    ("nucleonic", "hafnium_isomer", "Hafnium Isomer", "изомера гафния", ramp(220, 0.22, 0.95), H.NUCLEONIC,
     ("ion_trap_chip", "Ion Trap Chip", "Чип ионной ловушки", ion_trap)),
    ("pulsar", "magnetar_iron", "Magnetar Iron", "железа магнетара", ramp(280, 0.24, 0.62), H.PULSAR,
     ("strangelet_capsule", "Strangelet Capsule", "Капсула со странлетом", strangelet)),
    ("horizon", "white_dwarf_diamond", "White Dwarf Diamond", "алмаза белого карлика", ramp(40, 0.06), DARK_TRACES,
     ("hawking_emitter", "Hawking Emitter", "Излучатель Хокинга", hawking)),
]


def items():
    """Id, English and Russian name, frames, ticks per frame."""
    for line, material, english, russian, colors, glow, part in LINES:
        bare, printed = boards(colors, glow)
        yield f"{material}_circuit_board", f"{english} Circuit Board", f"Плата из {russian}", bare, 1
        yield (f"{material}_printed_circuit_board", f"{english} Printed Circuit Board",
               f"Печатная плата из {russian}", printed, 3)
        name, english_part, russian_part, draw = part
        yield name, english_part, russian_part, draw(), 3


def save(folder):
    for name, _, _, frames, speed in items():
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
    titles = {"optical": "Оптическая, UV", "nucleonic": "Нуклонная, UHV", "pulsar": "Пульсарная, UEV",
              "horizon": "Горизонт событий, UIV"}
    rows = list(items())
    image = Image.new("RGBA", (220 + 4 * 130, 4 * 130 + 20), (198, 198, 198, 255))
    draw = ImageDraw.Draw(image)
    for row, (line, *_) in enumerate(LINES):
        y = 20 + row * 130
        draw.text((20, y + 34), titles[line], font=font, fill="black")
        soc = Image.open(ITEMS / f"{line}_soc.png").convert("RGBA")
        picks = [rows[row * 3][3][0], rows[row * 3 + 1][3][2], rows[row * 3 + 2][3][1], soc]
        for column, icon in enumerate(picks):
            image.alpha_composite(slot(icon), (220 + column * 130, y))
        for column, label in enumerate(["плата", "печатная", "деталь", "SoC"]):
            draw.text((220 + column * 130, y + 92), label, font=small, fill=(70, 70, 70, 255))
    image.convert("RGB").save(file, optimize=True)


if __name__ == "__main__":
    if len(sys.argv) > 1:
        sheet(sys.argv[1])
    else:
        save(ITEMS)
