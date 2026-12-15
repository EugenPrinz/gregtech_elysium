"""The parts that the new lines of circuits still lack in their recipes. Needs Pillow.

    python tools/textures/make_parts.py               writes the textures into the mod
    python tools/textures/make_parts.py <sheet.png>   only draws them next to the parts of the mod

In the mod every line is built from its board, its core chip, the SMD of its generation, memory and a system on a chip.
The new lines lacked three things: a board and a core for bioware, SMD after the advanced ones, memory after RAM, NOR
and NAND. All of them are shapes of the mod in other colors, so that they stand next to their neighbours.
"""
import json
import sys
from colorsys import rgb_to_hsv

from PIL import Image, ImageDraw, ImageFont

import high_circuits as H
from make_textures import ASSETS

ITEMS = ASSETS / "textures/item"
KINDS = ["resistor", "transistor", "capacitor", "diode", "inductor"]


def rgb(value):
    return tuple(int(value[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


def load(name, frame=0):
    image = Image.open(ITEMS / f"{name}.png").convert("RGBA")
    return image.crop((0, 16 * frame, 16, 16 * frame + 16))


def frames_of(name):
    return Image.open(ITEMS / f"{name}.png").height // 16


def luminance(color):
    r, g, b = color[:3]
    return 0.3 * r + 0.59 * g + 0.11 * b


def recolor(image, colored, grey=None, keep=()):
    """Colored pixels get the shades of a new ramp by their brightness, light first. Grey ones the same with
    their own ramp, if one is given."""
    def table(pixels, ramp):
        pixels = sorted(set(pixels), key=luminance, reverse=True)
        return {p: rgb(ramp[min(len(ramp) - 1, i * len(ramp) // max(1, len(pixels)))]) for i, p in enumerate(pixels)}

    pixels = [image.getpixel((x, y))[:3] for x in range(16) for y in range(16) if image.getpixel((x, y))[3]]
    is_grey = {p: rgb_to_hsv(*(c / 255 for c in p))[1] < 0.16 for p in pixels}
    colors = table([p for p in pixels if not is_grey[p] and p not in keep], colored)
    greys = table([p for p in pixels if is_grey[p] and p not in keep], grey) if grey else {}
    out = image.copy()
    for y in range(16):
        for x in range(16):
            pixel = image.getpixel((x, y))
            if pixel[3]:
                new = colors.get(pixel[:3]) or greys.get(pixel[:3])
                if new:
                    out.putpixel((x, y), new)
    return out


# ------------------------------------------------------------------------------------------------------------ SMD

# optical, for UV and UHV: clear glass with a light inside. Exotic, for UEV and above: strange matter in gold
OPTICAL_BODY = ["fff4d0", "ffd890", "e8f4fa", "c4dce8", "98b4c4", "6e8ca0", "46607a"]
EXOTIC_BODY = ["f0c8ec", "c88ad0", "8e5cb0", "64408a", "462e6a", "30204e", "1a1030"]
EXOTIC_METAL = ["f4ecc8", "d8c080", "b09450", "7e6634", "54441e", "362a12"]


def smd(kind, generation):
    source = load(f"advanced_smd_{kind}")
    if generation == "optical":
        return recolor(source, OPTICAL_BODY)
    return recolor(source, EXOTIC_BODY, EXOTIC_METAL)


# ---------------------------------------------------------------------------------------------------------- memory

# holographic: the light of the photonic crystal. On monopoles: the red and blue of their two kinds of charge
HOLOGRAPHIC = ["f4fcff", "c8ecff", "a8c8f4", "9490e0", "7860c0", "50388c", "2c1c58"]
MONOPOLE = ["ffd0c8", "f07060", "b02c3c", "6a2a6e", "36307e", "1c2058", "0e1030"]


def memory(ramp, wafer=False):
    return recolor(load("ram_wafer" if wafer else "ram_chip"), ramp, ramp)


# --------------------------------------------------------------------------------------------------------- bioware

BIO = ["c8ffe0", "5ee0a0", "28b87c", "1a8e62", "12684a", "0b4a34", "06281c"]
PINK = ["ffd0dc", "e06a7c", "b03048", "862036"]


def bio_boards():
    """The board of wetware, alive and green: the next one after it."""
    bare = recolor(load("wetware_circuit_board"), BIO)
    printed_source = load("wetware_printed_circuit_board")
    traces = [p for x in range(16) for y in range(16)
              if (p := printed_source.getpixel((x, y)))[3] and p[0] > 150 and p[1] > 120 and p[2] < 90]
    printed = recolor(printed_source, BIO, keep=[t[:3] for t in traces])
    out = printed.copy()
    for y in range(16):
        for x in range(16):
            pixel = printed_source.getpixel((x, y))
            if pixel in traces:
                out.putpixel((x, y), rgb(PINK[1] if luminance(pixel) > 190 else PINK[2]))
    return [bare], [out]


def gene_unit():
    """The core of bioware: a chip of the mod with a strand of DNA in gel, it turns."""
    base = recolor(load("cpu_chip"), BIO[1:], BIO[2:])
    helix = [["P..Q", ".PQ.", ".QP.", "Q..P", ".QP.", ".PQ."],
             ["Q..P", ".QP.", ".PQ.", "P..Q", ".PQ.", ".QP."]]
    frames = []
    for frame in helix:
        image = base.copy()
        for y in range(4, 11):
            for x in range(5, 11):
                image.putpixel((x, y), rgb("0b4a34" if (x + y) % 2 else "12684a"))
        for dy, line in enumerate(frame):
            for dx, char in enumerate(line):
                if char != ".":
                    image.putpixel((6 + dx, 4 + dy), rgb(H.BIOWARE["P"] if char == "P" else H.BIOWARE["W"]))
        frames.append(image)
    return frames


def items():
    """Id, English and Russian name, frames, ticks per frame."""
    bare, printed = bio_boards()
    yield "bioware_circuit_board", "Bioware Circuit Board", "Генная плата", bare, 1
    yield "bioware_printed_circuit_board", "Bioware Printed Circuit Board", "Генная печатная плата", printed, 1
    yield "gene_processing_unit", "Gene Processing Unit", "Генный процессорный блок", gene_unit(), 8
    russian = {"resistor": "резистор", "transistor": "транзистор", "capacitor": "конденсатор", "diode": "диод",
               "inductor": "индуктор"}
    for generation, english, word in (("optical", "Optical", "Оптический"), ("exotic", "Exotic", "Экзотический")):
        for kind in KINDS:
            yield (f"{generation}_smd_{kind}", f"{english} SMD {kind.title()}", f"{word} SMD {russian[kind]}",
                   [smd(kind, generation)], 1)
    yield "holographic_memory_chip", "Holographic Memory Chip", "Чип голографической памяти", [memory(HOLOGRAPHIC)], 1
    yield ("holographic_memory_wafer", "Holographic Memory Wafer", "Пластина голографической памяти",
           [memory(HOLOGRAPHIC, True)], 1)
    yield "monopole_memory_chip", "Monopole Memory Chip", "Чип памяти на монополях", [memory(MONOPOLE)], 1
    yield ("monopole_memory_wafer", "Monopole Memory Wafer", "Пластина памяти на монополях",
           [memory(MONOPOLE, True)], 1)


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


def slot(frame, scale=4):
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
    made = {name: frames[0] for name, _, _, frames, _ in items()}
    rows = [
        ("SMD мода", [load(f"smd_{k}") for k in KINDS]),
        ("Продвинутые SMD мода, IV+", [load(f"advanced_smd_{k}") for k in KINDS]),
        ("Оптические SMD, UV+", [made[f"optical_smd_{k}"] for k in KINDS]),
        ("Экзотические SMD, UEV+", [made[f"exotic_smd_{k}"] for k in KINDS]),
        ("Память мода", [load("ram_chip"), load("ram_wafer"), load("nor_memory_chip"), load("nand_memory_chip")]),
        ("Новая память", [made["holographic_memory_chip"], made["holographic_memory_wafer"],
                          made["monopole_memory_chip"], made["monopole_memory_wafer"]]),
        ("Wetware мода → генная", [load("wetware_circuit_board"), load("wetware_printed_circuit_board"),
                                   load("neuro_processing_unit"), made["bioware_circuit_board"],
                                   made["bioware_printed_circuit_board"], made["gene_processing_unit"]]),
    ]
    image = Image.new("RGBA", (250 + 6 * 80, 20 + len(rows) * 84), (198, 198, 198, 255))
    draw = ImageDraw.Draw(image)
    for row, (title, icons) in enumerate(rows):
        y = 10 + row * 84
        draw.text((14, y + 26), title, font=font, fill="black")
        for column, icon in enumerate(icons):
            image.alpha_composite(slot(icon), (250 + column * 80, y))
    image.convert("RGB").save(file, optimize=True)


if __name__ == "__main__":
    if len(sys.argv) > 1:
        sheet(sys.argv[1])
    else:
        save(ITEMS)
