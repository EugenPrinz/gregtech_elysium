"""Components of our own: parts that GregTech has no likeness of. Needs Pillow.

    python tools/textures/make_own.py               writes the textures into the mod
    python tools/textures/make_own.py <sheet.png>   only draws them on one sheet

The early ones are real parts of old computers, the high ones start from real physics, as the rule of the fork asks.
Their shapes are their own, the style is the one of the mod: outline, light from the upper left, few colors.
"""
import json
import textwrap
import sys
from math import atan2, cos, hypot, pi, sin

from PIL import Image, ImageDraw, ImageFont

import high_circuits as H
from make_future import GOLD, STEEL, Picture

COPPER = ["ffc58a", "e7a052", "a8662a", "6e3e16"]
DAY = ["fff4c8", "ffd066", "e08c20", "8a420c"]  # the two states of a time crystal, as on its material
NIGHT = ["d0fff8", "62e0dc", "1ca4ac", "0c5664"]


def core_memory(frame):
    """LV: memory on ferrite rings, threaded on a grid of copper wires. A bit flips and runs along."""
    p = Picture()
    p.box(0, 0, 15, 15, ["b08a5a", "8e6a40", "6e5030", "54381e"])  # a frame of wood
    for y in range(2, 14):
        for x in range(2, 14):
            p.dot(x, y, "1c1814")
    for i in (3, 6, 9, 12):
        for j in range(2, 14):
            p.dot(i, j, COPPER[3])
            p.dot(j, i, COPPER[2])
    cores = [(x, y) for y in (3, 6, 9, 12) for x in (3, 6, 9, 12)]
    for n, (x, y) in enumerate(cores):
        flipped = n == frame
        p.dot(x, y, "f4f4ff" if flipped else "8a8694")
        p.dot(x - 1, y - 1, "b8b4c4" if not flipped else "e0e0f0")
        p.dot(x + 1, y + 1, "2e2a34")
    return p.image


def delay_line(frame):
    """MV: a tube of mercury with quartz at both ends, a sound pulse carries the bits along it."""
    p = Picture()
    start, end = (2.5, 12.5), (12.5, 2.5)
    for i in range(0, 101):
        t = i / 100
        x, y = start[0] + (end[0] - start[0]) * t, start[1] + (end[1] - start[1]) * t
        for offset, color in ((-1.4, "29251f"), (-0.7, STEEL[0]), (0, STEEL[1]), (0.7, STEEL[3]), (1.4, "29251f")):
            p.dot(x + offset * 0.7, y + offset * 0.7, color)
    pulse = 0.15 + 0.7 * frame / 7
    for dt in (-0.04, 0, 0.04):
        t = pulse + dt
        p.dot(start[0] + (end[0] - start[0]) * t, start[1] + (end[1] - start[1]) * t, "ffffff" if dt == 0 else "dcdce8")
    for x, y in ((1, 13), (2, 14), (1, 14), (13, 1), (14, 2), (14, 1)):  # the quartz caps
        p.dot(x, y, "f0dce8")
    p.dot(2, 13, "c8a8c0")
    p.dot(13, 2, "c8a8c0")
    p.dot(0, 15, "29251f")
    p.dot(15, 0, "29251f")
    return p.image


def ring_resonator(frame):
    """UV: a ring of light on a glass chip, light runs around it and leaves by the straight guide below."""
    p = Picture()
    p.box(0, 2, 15, 14, ["f4fbff", "d8ecf6", "b4d0e0", "7e9cb0"], "3c5c7c")
    for i in range(160):
        angle = 2 * pi * i / 160
        p.dot(7.5 + 4 * cos(angle), 7.5 + 4 * sin(angle), H.OPTICAL["2"])
    for x in range(1, 15):
        p.dot(x, 12, H.OPTICAL["2"])
    angle = 2 * pi * frame / 8
    for back, light in ((0, "6"), (0.4, "5"), (0.8, "4")):
        a = angle - back
        p.dot(7.5 + 4 * cos(a), 7.5 + 4 * sin(a), H.OPTICAL[light])
    if frame in (1, 2):  # where the ring touches the guide, light leaves
        for x in range(8, 15):
            p.dot(x, 12, H.OPTICAL["4" if x < 12 else "5"])
    return p.image


def majorana(frame):
    """UHV: a topological qubit: a nanowire on a dark chip, its two ends hold one state between them."""
    p = Picture()
    p.box(0, 3, 15, 13, ["5a6070", "40444f", "30333c", "22242a"], "121318")
    for x, y in ((1, 5), (2, 5), (1, 6), (2, 6), (13, 10), (14, 10), (13, 11), (14, 11)):  # gold pads
        p.dot(x, y, GOLD[1] if (x + y) % 2 else GOLD[2])
    for i in range(3, 13):
        y = 6 + (i - 3) * 4 / 9
        p.dot(i, y, "9aa4b8")
    light = ["6", "5", "4", "5"][frame]
    other = ["4", "5", "6", "5"][frame]
    p.dot(3, 6, H.NUCLEONIC[light])
    p.dot(4, 6, H.NUCLEONIC[str(int(light) - 1)])
    p.dot(12, 10, H.NUCLEONIC[other])
    p.dot(11, 10, H.NUCLEONIC[str(int(other) - 1)])
    return p.image


def time_oscillator(frame):
    """UEV: an oscillator on a time crystal: it ticks without being fed. The crystal flips between its two states."""
    p = Picture()
    for x in (5, 10):  # the leads
        for y in range(13, 16):
            p.dot(x, y, STEEL[2])
    p.cylinder(2, 2, 13, 13, STEEL)
    for y in range(4, 12):  # the window
        for x in range(4, 12):
            p.dot(x, y, "141820")
    state = DAY if frame % 2 == 0 else NIGHT
    crystal = ["..aa..", ".abbc.", "abbbcd", "bbbccd", ".bccd.", "..cd.."]
    for dy, line in enumerate(crystal):
        for dx, char in enumerate(line):
            if char != ".":
                p.dot(5 + dx, 5 + dy, state["abcd".index(char)])
    return p.image


def entanglement(frame):
    """UIV: two crystals in separate holders, whatever one does the other does at the same time."""
    p = Picture()
    lit = frame % 4 in (0, 1)
    for left in (0, 9):
        p.box(left, 9, left + 6, 14, STEEL)
        light = H.PULSAR["6"] if lit else H.PULSAR["4"]
        for dy, line in enumerate(["..a..", ".aab.", "aabbc", ".bcc."]):
            for dx, char in enumerate(line):
                if char != ".":
                    value = {"a": light, "b": H.PULSAR["4"] if lit else H.PULSAR["3"], "c": H.PULSAR["2"]}[char]
                    p.dot(left + 1 + dx, 5 + dy, value)
    for x in range(6, 10):  # the link between them, seen only as it flashes
        if lit and (x + frame) % 2 == 0:
            p.dot(x, 6, H.PULSAR["5"])
    return p.image


def metric_coil(frame):
    """UXV: a coil that bends space: a gold ring, the grid inside it is pulled to the middle."""
    p = Picture()
    for y in range(16):
        for x in range(16):
            dx, dy = x - 7.5, y - 7.5
            far = hypot(dx, dy)
            if far <= 7.4:
                if far >= 5.6:
                    angle = atan2(dy, dx)
                    p.dot(x, y, GOLD[0] if angle < -2 else GOLD[1] if angle < 0 else GOLD[2] if angle < 2 else GOLD[3])
                    continue
                # rings fall into the middle and crowd there, as in a well
                depth = (far ** 0.6) * 2.2 + frame * 0.55
                on_ring = abs(depth - round(depth / 2.2) * 2.2) < 0.45
                p.dot(x, y, H.HORIZON["4" if far > 3 else "3"] if on_ring and far > 1.2 else "07060c")
    for y in range(16):  # the outline, just outside the ring
        for x in range(16):
            if 7.4 < hypot(x - 7.5, y - 7.5) <= 8.1:
                p.dot(x, y, "1a120a")
    return p.image


# id, English, Russian, tier, how it works, draw, frames, ticks per frame
PARTS = [
    ("core_memory_plane", "Core Memory Plane", "Плата ферритовой памяти", "LV", "кольца на проводах", core_memory,
     16, 2),
    ("mercury_delay_line", "Mercury Delay Line", "Ртутная линия задержки", "MV", "звук бежит по ртути",
     delay_line, 8, 2),
    ("ring_resonator", "Ring Resonator", "Кольцевой резонатор", "UV", "свет бежит по кольцу", ring_resonator, 8, 2),
    ("majorana_wire", "Majorana Nanowire", "Нанопровод Майораны", "UHV", "кубит на концах провода", majorana, 4, 6),
    ("time_crystal_oscillator", "Time Crystal Oscillator", "Генератор на кристалле времени", "UEV",
     "тикает без питания", time_oscillator, 2, 10),
    ("entanglement_pair", "Entangled Pair", "Запутанная пара", "UIV", "два кристалла в такт", entanglement, 4, 4),
    ("metric_coil", "Metric Coil", "Метрическая катушка", "UXV", "гнёт пространство", metric_coil, 4, 3),
]


def items():
    for name, english, russian, _, _, draw, count, speed in PARTS:
        yield name, english, russian, [draw(frame) for frame in range(count)], speed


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
    font = ImageFont.truetype("C:/Windows/Fonts/segoeui.ttf", 14)
    small = ImageFont.truetype("C:/Windows/Fonts/segoeui.ttf", 12)
    image = Image.new("RGBA", (20 + len(PARTS) * 150, 240), (198, 198, 198, 255))
    draw = ImageDraw.Draw(image)
    for i, (name, _, russian, tier, how, draw_part, count, _) in enumerate(PARTS):
        x = 20 + i * 150
        image.alpha_composite(slot(draw_part(count // 4)), (x, 16))
        title = "\n".join(textwrap.wrap(russian, 15))
        draw.multiline_text((x, 112), title, font=font, fill="black")
        draw.multiline_text((x, 172), f"{tier}\n{how}", font=small, fill=(70, 70, 70, 255))
    image.convert("RGB").save(file, optimize=True)


if __name__ == "__main__":
    if len(sys.argv) > 1:
        sheet(sys.argv[1])
    else:
        from make_textures import ASSETS
        save(ASSETS / "textures/item")
