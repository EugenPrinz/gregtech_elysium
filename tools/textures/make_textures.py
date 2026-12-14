"""Draws the fork's own 16x16 textures. Needs Pillow.

    python tools/textures/make_textures.py            writes the textures and models into src/main/resources
    python tools/textures/make_textures.py sheet.png  also draws an enlarged sheet for a review

Every texture is a pixel map, so a pixel is changed by changing a character. How GregTech icons look, and so how these
should, is described in docs/design/textures.md.
"""
import json
import sys
from math import hypot, sin
from random import Random
from pathlib import Path

from PIL import Image, ImageDraw

ASSETS = Path(__file__).resolve().parents[2] / "src/main/resources/assets/gtceu"

# The greys of the "dull" icon set, dark to light. 0 is the outline in the shadow, 1 and 2 the outline in the light.
GREYS = [0x4C, 0x60, 0x77, 0x8D, 0xA4, 0xBB, 0xD1, 0xE5]
# The darker the grey, the more the secondary color of the material covers it. Same numbers as in tool_head_drill.
SECONDARY_ALPHA = [0xFF, 0xD5, 0xAA, 0x80, 0x55, 0x2A, 0, 0]
GLINT = (255, 255, 255, 0x30)

# Colors that no material changes
COLORS = {
    # bare steel, from the cores of the voltage coils
    "A": "5e5e5e", "B": "353535", "C": "828282", "D": "a8a8a8", "E": "d8d8d8",
    # dark insulation, from the same coils
    "F": "504a50", "G": "3e3a43", "H": "1d1c21", "I": "716a70",
    # wires of the lv components
    "J": "e77c56", "K": "c15a36", "L": "8a4129",
    # body of the portable scanner, light to dark
    "a": "918e8a", "b": "807b76", "c": "716d67", "d": "635f59", "e": "534f4a", "f": "433f3a", "g": "33302b",
    # dial, scale, label and lamp
    "m": "d8d3bd", "n": "b4ae97", "o": "6a9a3c", "p": "d9a21b", "q": "b5331f", "r": "5a2019", "s": "ff5322",
    "y": "ffd800",
    # badges
    "t": "7a3d0c", "u": "e08a1c", "v": "ffc44a", "w": "6b130c", "x": "c9301f", "z": "ff7a5c",
}


def rgba(char):
    value = COLORS[char]
    return tuple(int(value[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


def rows(text):
    lines = text.strip("\n").split("\n")
    assert len(lines) == 16 and all(len(line) == 16 for line in lines), [(i, len(l)) for i, l in enumerate(lines)]
    return [list(line) for line in lines]


def paint(pixels):
    image = Image.new("RGBA", (16, 16))
    for y, line in enumerate(pixels):
        for x, char in enumerate(line):
            if char != ".":
                image.putpixel((x, y), rgba(char))
    return image


def part_layers(pixels, glints):
    """Digits are tinted with the color of the material, letters keep their own color in the overlay."""
    base, secondary, overlay = (Image.new("RGBA", (16, 16)) for _ in range(3))
    for y, line in enumerate(pixels):
        for x, char in enumerate(line):
            if char.isdigit():
                grey = GREYS[int(char)]
                base.putpixel((x, y), (grey, grey, grey, 255))
                if SECONDARY_ALPHA[int(char)]:
                    secondary.putpixel((x, y), (grey, grey, grey, SECONDARY_ALPHA[int(char)]))
            elif char != ".":
                overlay.putpixel((x, y), rgba(char))
    for x, y in glints:
        overlay.putpixel((x, y), GLINT)
    return base, secondary, overlay


# ---------------------------------------------------------------------------------------------------------- parts

STRIKER = rows("""
................
.....222221.....
.....276541.....
.....265431.....
.....265430.....
..222265430111..
..2777666655540.
..2766555544430.
..2655555444330.
..1111111100000.
...1665544330...
...1655443320...
...1554433220...
...1443322210...
....00000000....
................
""")

CUTTER_BIT = rows("""
................
............22..
...........270..
..........2760..
.........27650..
........276540..
.......AE65430..
......AEDB430...
.....AEDCCB0....
....AEDCCB......
...AEDCCB.......
..AEDCCB........
.AEDCCB.........
.ACCCB..........
..BBB...........
................
""")

SIFTER_MESH = rows("""
................
.AAAAAAAAAAAAAA.
.AEDDDDDDDDDDCB.
.ADBBBBBBBBBBCB.
.ADB7.6.6.5.BCB.
.ADB.6.5.5.5BCB.
.ADB6.5.5.4.BCB.
.ADB.5.5.4.4BCB.
.ADB5.5.4.4.BCB.
.ADB.5.4.4.3BCB.
.ADB5.4.4.3.BCB.
.ADB.4.4.3.3BCB.
.ADBBBBBBBBBBCB.
.ACCCCCCCCCCCCB.
.BBBBBBBBBBBBBB.
................
""")


def wire_die():
    """A steel ring with a hard cone in it, the wire is pulled through the hole."""
    pixels = [["."] * 16 for _ in range(16)]
    for y in range(16):
        for x in range(16):
            dx, dy = x - 7.5, y - 7.5
            r, light = hypot(dx, dy), -(dx + dy)
            if r < 1.2:
                char = "H"
            elif r < 2.3:
                char = "1" if light > 1 else "5" if light < -1 else "3"
            elif r < 3.7:
                char = "3" if light > 2 else "7" if light < -2 else "5"
            elif r < 4.4:
                char = "B"
            elif r < 6.1:
                char = "E" if light > 5 else "D" if light > 0 else "C"
            elif r < 7.1:
                char = "A" if light > 0 else "B"
            else:
                continue
            pixels[y][x] = char
    return pixels


def electrodes():
    """Two rods in insulated holders."""
    pixels = [["."] * 16 for _ in range(16)]

    def rod(top, left, length, holder):
        for i in range(length):
            y, x = top + i, left - i
            chars = "1640" if i < length - holder else "GIFH"
            if i == length - holder:
                chars = "LJKL"
            if i == 0:
                chars = ".11."
            if i == length - 1:
                chars = ".HH."
            for j, char in enumerate(chars):
                if char != "." and 0 <= x + j < 16:
                    pixels[y][x + j] = char

    rod(1, 8, 11, 4)
    rod(4, 12, 11, 4)
    return pixels


WINDING_COIL = rows("""
................
..........222...
.AAA......2.AAA.
.AEDB.2.2.2AEDB.
.AEDB71616161DB.
.ADDB72726262DB.
.ADDB62626161CB.
.ADCB61616151CB.
.ADCB51515141CB.
.ADCB41414131CB.
.ACCB31313121CB.
.ACCB20202020CB.
.BBB1.0.0.0BBB..
...04...........
...200..........
................
""")

HEATING_ELEMENT = rows("""
................
..JL........JL..
..IG........IG..
.AAAAAAAAAAAAAA.
.AEDDDDDDDDDCCB.
.BBBBBBBBBBBBBB.
..72.72..72.72..
..71.71..71.71..
..61.61..61.61..
..61.61..61.61..
..61.655561.61..
..61..1111..60..
..61........60..
..655555555550..
...1111100000...
................
""")

# ---------------------------------------------------------------------------------------------------------- marks

BADGE = """
..222..
.21112.
2311112
2111112
2111112
.21112.
..222..
""".split()


def badge(pixels, colors, symbol):
    """A round badge in the lower right corner, colors are: fill, outline, glint."""
    for y, line in enumerate(BADGE):
        for x, char in enumerate(line):
            if char != ".":
                pixels[9 + y][9 + x] = colors[int(char) - 1]
    for x, y, char in symbol:
        pixels[9 + y][9 + x] = char
    return pixels


# a gear with a crack, two teeth are gone
PART_WORN = badge(rows("""
.....AAAA.......
..AA.AEDA.AA....
.AEDACEDCAED....
.ADEDEEEDHD.....
..BDEDDDHD......
AACEDCBHHDC.....
AEEEDB.HADCDDA..
ADDEDB..HHHCCA..
BBCDDCAA.HHCBB..
..ADCDCCCHCA....
.ADCBCBBBCDCA...
.ACBBBCBBBBDB...
..BB.BCBB.BB....
.....BBBB.......
................
................
"""), "utv", [(3, 1, "H"), (3, 2, "H"), (3, 3, "H"), (3, 5, "H")])

# a drop with nothing in it
NO_CONSUMABLE = badge(rows("""
......A.........
.....AEB........
.....AEB........
....AEHDB.......
....AEHDB.......
...AEHHGDB......
...AEHHGDB......
..AEHHHGGDB.....
..AEHHHGGCB.....
.AEHHHGGGGCB....
.ADHHHGGGGCB....
.ADHHGGGGICB....
.ADHHGGGIICB....
..ADCGGICCB.....
...BCCCCBB......
....BBBB........
"""), "xwz", [(x, 3, "m") for x in range(1, 6)])


# ---------------------------------------------------------------------------------------------------------- counter

# The body has the same shape as the portable scanner, the probe is held by the handle on top like on a real one.
COUNTER = rows("""
.......AAA......
.......AEDAAA...
....eee.BCDEDAA.
...fccceeBBCDDA.
...fgggcceeeBBB.
..fgopppggbbbee.
..fgmmmmqqgbbbcf
.fgmmmmmmmgyybaf
.fgmmmmmmngyybaf
fbggmmmmngbddbag
fbabggmngbbbbac.
fbbbaaggbrbbbad.
fddbbbbbbbbbacg.
.ggdddbbbbbbad..
...gggdddbbacg..
......gggdddg...
""")
# the end is on the scale, the start in the middle of the lower edge of the dial
NEEDLES = [
    [(3, 7), (4, 7), (5, 8)],
    [(4, 6), (4, 7), (5, 8)],
    [(5, 6), (5, 7), (5, 8)],
    [(7, 6), (6, 7), (5, 8)],
    [(8, 7), (7, 7), (6, 8), (5, 8)],
]
# needle, is the lamp on
COUNTER_FRAMES = [(0, False), (1, False), (2, False), (3, False), (2, True), (3, True), (4, True)]
COUNTER_ORDER = [(1, 6), (4, 2), (2, 2), (1, 5), (0, 3), (1, 4), (5, 2), (3, 2), (2, 3), (1, 7), (4, 2), (2, 1), (6, 2),
                 (3, 2), (2, 2), (1, 5), (0, 2), (1, 4), (4, 2), (1, 3)]


def counter_frame(needle, lamp):
    pixels = [line[:] for line in COUNTER]
    for x, y in NEEDLES[needle]:
        pixels[y][x] = "H"
    pixels[11][9] = "s" if lamp else "r"
    return paint(pixels)


def auto():
    """The information button of the mod with an A for "chosen automatically"."""
    image = Image.open(ASSETS / "textures/gui/widget/information.png").convert("RGBA")
    pixels = image.load()
    for y in range(16):
        for x in range(16):
            if min(pixels[x, y][:3]) > 200:
                pixels[x, y] = pixels[4, y] if y < 8 else pixels[11, y]
    letter = ["..##..", ".####.", "##..##", "##..##", "######", "##..##", "##..##", "##..##"]
    for y, line in enumerate(letter):
        for x, char in enumerate(line):
            if char == "#":
                pixels[5 + x, 4 + y] = (255, 255, 255, 255)
    return image


# ----------------------------------------------------------------------------------------------------------- blocks

def radiation_sign():
    """The round sign of the mod's radioactive hazard casing with a dark rim, without the casing around it."""
    casing = Image.open(ASSETS / "textures/block/casings/signs/machine_casing_radioactivehazard.png").convert("RGBA")
    sign = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            r = hypot(x - 7.5, y - 7.5)
            if r < 4.8:
                sign.putpixel((x, y), casing.getpixel((x, y)))
            elif r < 5.8:
                sign.putpixel((x, y), rgba("f") if x + y < 15 else rgba("g"))
    return sign


# the upper edge of every rock in the cut, and its colors. Same order as in GTDeepWorld
STRATA = [
    (0, ["82904a", "677935", "748539"]),  # grass
    (2, ["868686", "7a7a7a", "727272"]),  # stone
    (4, ["5a5a5e", "505053", "454548"]),  # deepslate
    (7, ["75786b", "686b5e", "5c6053"]),  # tuff
    (9, ["b4b4b6", "a2a2a5", "929295"]),  # diorite
    (11, ["a8604f", "96503f", "874536"]),  # red granite
    (13, ["3a3238", "2e272d", "241e24"]),  # blackstone
]
# columns on the four sides together, row, color
STRATA_ORES = [(5, 3, "e77c56"), (6, 3, "c15a36"), (23, 3, "fff8b1"), (39, 3, "bfa98a"), (12, 5, "e3af1a"),
               (30, 6, "d9a521"), (31, 6, "e3af1a"), (50, 5, "96c185"), (58, 6, "e3af1a"), (20, 8, "ffd75a"),
               (44, 8, "3fb6a8"), (3, 10, "4a4353"), (35, 10, "3a3547"), (36, 10, "4a4353"), (60, 10, "4a4353"),
               (10, 12, "5fbf3f"), (26, 12, "5fbf3f"), (48, 12, "d8cf9a"), (17, 14, "b8f3f0"), (41, 14, "b8f3f0"),
               (55, 14, "e7e2b4")]


def hexa(value):
    return tuple(int(value[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


def deep_world_marker():
    """The overworld from above, the rocks of the deep world on the sides, lava at the bottom."""
    random = Random(1024)
    band = Image.new("RGBA", (64, 16))
    for x in range(64):
        for y in range(16):
            rock = 0
            for i, (top, _) in enumerate(STRATA):
                # the waves have to meet at the corners of the block
                wave = round(0.9 * sin(x * 6.2832 / 64 * (3 + i % 3) + i * 2)) if i > 1 else 0
                if y >= top + wave:
                    rock = i
            band.putpixel((x, y), hexa(random.choice(STRATA[rock][1])))
    for x, y, color in STRATA_ORES:
        band.putpixel((x, y), hexa(color))
    for x in range(64):
        band.putpixel((x, 15), hexa(random.choice(["d4600f", "b8480c", "e88a1c"])))
    sides = {name: band.crop((16 * i, 0, 16 * i + 16, 16)) for i, name in enumerate(["north", "west", "south", "east"])}
    sides["up"] = Image.open(ASSETS / "textures/block/dim_markers/overworld/up.png").convert("RGBA")
    sides["down"] = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            lava = sin(x / 2.3) + sin(y / 1.9 + x / 5) > 0.3
            sides["down"].putpixel((x, y), hexa(random.choice(["d4600f", "c9560e", "e88a1c"] if lava else STRATA[-1][1])))
    return sides


# ---------------------------------------------------------------------------------------------------------- hints

def slot_hint(icon, bright=False):
    """What belongs into an empty slot, flat and in the two greys of mold_overlay. 18x18, as large as the slot.

    Dark parts of the icon stay dark, with "bright" it's the bright ones."""
    hint = Image.new("RGBA", (18, 18))
    visible = {(x, y) for x in range(16) for y in range(16) if icon.getpixel((x, y))[3] > 0}
    for x, y in visible:
        edge = any((x + dx, y + dy) not in visible for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        r, g, b, _ = icon.getpixel((x, y))
        light = .3 * r + .59 * g + .11 * b
        dark = edge or (light > 150 if bright else light < 80)
        hint.putpixel((x + 1, y + 1), (0x5C, 0x5C, 0x5C, 255) if dark else (0x7A, 0x7A, 0x7A, 255))
    return hint


# the parts of the single-block machines that are items of the mod already. Saws and filters have a hint in the mod
HINT_ITEMS = {"electric_motor": "lv_electric_motor", "electric_piston": "lv_electric_piston",
              "electric_pump": "lv_electric_pump", "conveyor_module": "lv_conveyor_module", "robot_arm": "lv_robot_arm",
              "emitter": "lv_emitter", "grinding_head": "diamond_grinding_head"}

# ----------------------------------------------------------------------------------------------------------- output

PARTS = {
    "striker": (STRIKER, [(6, 2), (3, 6), (4, 6), (3, 7)]),
    "cutter_bit": (CUTTER_BIT, [(11, 3), (10, 4)]),
    "wire_die": (wire_die(), []),
    "sifter_mesh": (SIFTER_MESH, []),
    "electrode": (electrodes(), [(8, 2), (7, 3), (12, 5), (11, 6)]),
    "winding_coil": (WINDING_COIL, [(5, 4), (7, 5)]),
    "heating_element": (HEATING_ELEMENT, [(3, 6), (6, 6), (9, 6), (12, 6)]),
}
MARKS = {"part_worn": PART_WORN, "no_consumable": NO_CONSUMABLE}


def save(image, path):
    path = ASSETS / "textures" / path
    path.parent.mkdir(parents=True, exist_ok=True)
    image.save(path, optimize=True)


def write_json(data, path):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8", newline="\n")


def main():
    for name, (pixels, glints) in PARTS.items():
        textures = {}
        for layer, (suffix, image) in enumerate(zip(("", "_secondary", "_overlay"), part_layers(pixels, glints))):
            save(image, f"item/material_sets/dull/{name}{suffix}.png")
            textures[f"layer{layer}"] = f"gtceu:item/material_sets/dull/{name}{suffix}"
        write_json({"parent": "item/generated", "textures": textures},
                   ASSETS / f"models/item/material_sets/dull/{name}.json")

    for name, pixels in MARKS.items():
        save(paint(pixels), f"gui/overlay/{name}.png")

    strip = Image.new("RGBA", (16, 16 * len(COUNTER_FRAMES)))
    for i, frame in enumerate(COUNTER_FRAMES):
        strip.paste(counter_frame(*frame), (0, 16 * i))
    save(strip, "item/geiger_counter.png")
    write_json({"animation": {"frametime": 2, "frames": [{"index": i, "time": t} for i, t in COUNTER_ORDER]}},
               ASSETS / "textures/item/geiger_counter.png.mcmeta")

    save(auto(), "gui/overlay/auto.png")

    sign = radiation_sign()
    save(sign, "block/overlay/machine/overlay_lead_crate.png")
    taped = Image.open(ASSETS / "textures/block/overlay/machine/overlay_crate_taped.png").convert("RGBA")
    taped.alpha_composite(sign)
    save(taped, "block/overlay/machine/overlay_lead_crate_taped.png")
    for suffix in ("", "_taped"):
        write_json({"parent": "gtceu:block/cube_2_layer/tinted_bot/all",
                    "textures": {"bot_all": "gtceu:block/storage/crates/metal_crate",
                                 "top_all": f"gtceu:block/overlay/machine/overlay_lead_crate{suffix}"}},
                   ASSETS / f"models/block/machine/template/crate/lead_crate{suffix}.json")

    for side, image in deep_world_marker().items():
        save(image, f"block/dim_markers/deep_overworld/{side}.png")

    for name in PARTS:
        save(slot_hint(tinted(name, 0xFFFFFF)), f"gui/overlay/part_{name}_overlay.png")
    save(slot_hint(tinted("rotor", 0xFFFFFF)), "gui/overlay/part_rotor_overlay.png")
    for name, item in HINT_ITEMS.items():
        icon = Image.open(ASSETS / f"textures/item/{item}.png").convert("RGBA")
        save(slot_hint(icon, bright=name == "grinding_head"), f"gui/overlay/part_{name}_overlay.png")


def tinted(name, color, second=None):
    """What the game shows for a material with these colors."""
    result = Image.new("RGBA", (16, 16))
    for suffix, tint in (("", color), ("_secondary", second or color), ("_overlay", 0xFFFFFF)):
        file = ASSETS / f"textures/item/material_sets/dull/{name}{suffix}.png"
        if not file.exists():
            continue
        layer = Image.open(file).convert("RGBA")
        bands = list(layer.split())
        for i, shift in enumerate((16, 8, 0)):
            part = (tint >> shift) & 255
            bands[i] = bands[i].point(lambda v, part=part: v * part // 255)
        result.alpha_composite(Image.merge("RGBA", bands))
    return result


MATERIALS = [("steel", 0xA7A7A7, 0x121C37), ("bronze", 0xFFC370, 0x806752), ("copper", 0xE77C56, 0xE4673E),
             ("tungsten carbide", 0x635480, 0x392E44), ("titanium", 0xED8EEA, 0xFF64BC)]


def sheet(file):
    scale, gap = 6, 14
    cell = 16 * scale + gap
    neighbours = ["gear", "rotor", "tool_head_drill", "spring"]
    names = list(PARTS) + neighbours
    image = Image.new("RGBA", (130 + cell * len(names), 60 + cell * (len(MATERIALS) + 2)), (198, 198, 198, 255))
    draw = ImageDraw.Draw(image)

    def put(icon, column, row):
        x, y = 130 + cell * column, 40 + cell * row
        draw.rectangle((x - 5, y - 5, x + 16 * scale + 4, y + 16 * scale + 4), fill=(139, 139, 139, 255))
        image.alpha_composite(icon.resize((16 * scale,) * 2, Image.Resampling.NEAREST), (x, y))

    for column, name in enumerate(names):
        draw.text((130 + cell * column, 14), name + (" (GT)" if name in neighbours else ""), fill="black")
    for row, (material, color, second) in enumerate(MATERIALS):
        draw.text((10, 80 + cell * row), material, fill="black")
        for column, name in enumerate(names):
            put(tinted(name, color, second), column, row)
    row = len(MATERIALS)
    draw.text((10, 80 + cell * row), "marks, counter", fill="black")
    for column, name in enumerate(MARKS):
        put(paint(MARKS[name]), column, row)
    for column, frame in enumerate(COUNTER_FRAMES):
        put(counter_frame(*frame), column + 2, row)
    draw.text((10, 80 + cell * (row + 1)), "GT items", fill="black")
    for column, name in enumerate(["portable_scanner", "lv_prospector", "terminal", "lv_voltage_coil", "item_filter",
                                   "tungsten_grinding_head", "lv_electric_motor", "lv_electric_piston",
                                   "neutron_reflector", "lv_item_magnet"]):
        icon = Image.open(ASSETS / f"textures/item/{name}.png").convert("RGBA").crop((0, 0, 16, 16))
        put(icon, column, row + 1)
    image.save(file)


if __name__ == "__main__":
    main()
    if len(sys.argv) > 1:
        sheet(sys.argv[1])
