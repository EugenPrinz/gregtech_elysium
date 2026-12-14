"""Draws what an ore turns into on its way to the dust. Needs Pillow.

    python tools/textures/make_ores.py            writes the textures and models into src/main/resources
    python tools/textures/make_ores.py sheet.png  also draws a sheet with several materials

Two things change from step to step: there is less and less waste rock, and the shape shows what was done. The raw ore and
the finished dust are the ones of the mod. Dusts have no shape of their own here: every icon set has its own heap, only the
layer on top of it is drawn.
"""
import json
import sys
from math import hypot
from random import Random

from PIL import Image, ImageDraw

from make_textures import ASSETS, GREYS, SECONDARY_ALPHA, save, write_json

COLORS = {
    # waste rock, the browns of the old crushed ore
    "a": "ac9f86", "b": "998873", "c": "867260", "d": "765f50", "e": "52352c",
    # water and foam
    "W": "f2faff", "V": "c4dae4", "U": "8fa9b6", "P": "6f9fc4", "Q": "4d7799",
    # glow of the roasted ore
    "O": "ff9a3c", "N": "d2560f", "M": "7c2c0a",
    # acid
    "Y": "e2f07a", "X": "a9c23a", "Z": "6d8220",
    # steel
    "S": "b4b4b4", "T": "828282", "s": "5e5e5e", "t": "3a3a3a",
    # dark sand
    "k": "35302b", "j": "4a433b",
}
SAND = {"a": "e0d3b4", "b": "cbb994", "c": "b3a07a", "d": "93815f", "e": "66553c"}


def color(value):
    return tuple(int(value[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


class Canvas:
    """Digits are the greys that get the color of the material, letters keep their own color."""

    def __init__(self):
        self.pixels = [["."] * 16 for _ in range(16)]

    def put(self, text, left=0, top=0):
        for y, line in enumerate(text.strip("\n").split("\n")):
            for x, char in enumerate(line):
                if char != "." and 0 <= left + x < 16 and 0 <= top + y < 16:
                    self.pixels[top + y][left + x] = char
        return self

    def stone(self, cx, cy, width, height, chars="01234567"):
        """A round stone with an outline, lit from the upper left. The characters go from dark to light."""
        inside = {(x, y) for x in range(16) for y in range(16)
                  if hypot((x - cx) / width, (y - cy) / height) <= 1}
        steps = len(chars) - 1
        for x, y in inside:
            light = -((x - cx) / width + (y - cy) / height)
            if any((x + dx, y + dy) not in inside for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                level = 0 if light < 0.1 else 1 if light < 1 else 2
                level = level * steps / 7
            else:
                level = (4.6 + 2.6 * light) * steps / 7
            self.pixels[y][x] = chars[max(0, min(steps, round(level)))]
        return self

    def layers(self, colors=None):
        colors = {**COLORS, **(colors or {})}
        base, secondary, overlay = (Image.new("RGBA", (16, 16)) for _ in range(3))
        for y, line in enumerate(self.pixels):
            for x, char in enumerate(line):
                if char.isdigit():
                    grey = GREYS[int(char)]
                    base.putpixel((x, y), (grey, grey, grey, 255))
                    if SECONDARY_ALPHA[int(char)]:
                        secondary.putpixel((x, y), (grey, grey, grey, SECONDARY_ALPHA[int(char)]))
                elif char != ".":
                    overlay.putpixel((x, y), color(colors[char]))
        return base, secondary, overlay


ROCK = "eedcbbaa"


def sorted_ore():
    """Good lumps, picked out by hand or by a sensor, in a steel tray."""
    canvas = Canvas().stone(10.6, 5.4, 3.2, 3).stone(4.6, 5.8, 3.4, 3.2).stone(7.8, 7.6, 3.4, 3.2)
    return canvas.put("""
tSSSSSSSSSSSSSt
.tTTTTTTTTTTst.
.tTSTTTTTTsTst.
..tTTTTTTTsst..
..ttttttttttt..
""", 0, 9)


def crushed():
    """Sharp chips, half of them are waste rock."""
    return Canvas().put("""
................
................
........22......
......22762.....
..ee..276541....
.eabe.2654310...
eabbce.1543022..
ecbcde..1102761.
.ecde.222.26541.
..ee.27761.1540.
.222.265540.10..
276512554300eee.
26540.1430.eabbe
15430..10.ebbcde
.110.......ecde.
............ee..
""")


def purified():
    """Washed: no loose waste any more, the edges are worn, the stones are wet."""
    canvas = Canvas().put("""
...QQQQQQQQQ....
.QPPPPPPPPPPPQ..
..QQQPPPPPPQQ...
""", 1, 12)
    for stone in ((10.8, 6.8, 2.9, 2.6), (5.6, 5.6, 3.3, 2.9), (12, 11, 2.6, 2.4), (3.4, 10.4, 2.9, 2.6),
                  (7.9, 10.2, 3.1, 2.8)):
        canvas.stone(*stone)
    return canvas.put("W", 4, 4).put("W", 10, 5).put("W", 7, 9).put("W", 2, 9).put("ee", 11, 13).put("c", 9, 13)


def refined():
    """Sorted by weight and dried: round grains of the same size."""
    canvas = Canvas()
    for x, y in ((7.5, 4.5), (4.5, 6.5), (10.5, 6.5), (7.5, 7.5), (2.5, 9.5), (12.5, 9.5), (5.5, 9.5), (9.5, 9.5),
                 (4.5, 12.5), (7.5, 11.5), (10.5, 12.5), (13.5, 12.5), (1.5, 12.5)):
        canvas.stone(x, y, 2.2, 2.2)
    return canvas


def concentrate():
    """Skimmed off the top of a flotation cell: a dark wet paste, the last bubbles are still on it."""
    return Canvas().put("""
................
................
................
......UVVU......
..UU..VW6VUU....
.UVWU.V66VVWU...
.UV6V2UVVUV6V22.
21UUU2255UUUU432
1343VU43554334W1
134UVWU34UV44331
12332VU33VWV3220
.12233233UV3221.
..011222222110..
....00000000....
................
................
""")


def roasted():
    """Burnt in hot air: a porous cinder that still glows in its cracks."""
    return Canvas().put("""
................
................
.....2222.......
...227655222....
..2765NN54331...
..265NOON43221..
.2654MNM5430021.
.254430.45543NN1
.14N3001553MNON0
.1NON445540.1N20
.13NM43MN443320.
..133300NON3310.
...1112.1N3100..
......000.00....
.4...........3..
...3......2.....
""")


def leached():
    """The metal went into the acid and fell out again: a cake from the filter press with the print of the cloth."""
    return Canvas().put("""
................
................
................
......222222....
...2226767761...
.22767576767651.
2767576757675730
2575767576757530
1235757675753210
1212335553321210
1212121112121210
.11212121212110.
...111212111YY..
......000..YXZ..
...........XXZ..
............Z...
""")


# ----------------------------------------------------------------------------------- side ways, not a step of every ore

def panned():
    """Steam: heavy grains stay in the pan when river sand is washed away."""
    return Canvas().put("""
................
................
................
.....tttttt.....
...ttSSSSSSttt..
..tSSjkkkkkjTTt.
.tSjkkjkkjkPPjTt
.tSkkjkkkkPPPksT
.tSk6kkjkkkPkjst
.tT5765kkjkkkkst
..tT265465kkjst.
..tsT2543553sst.
...ttTTTTTsstt..
.....tttttttt...
................
................
""")


def briquette():
    """Fine ore pressed into lumps, so that the blast of a furnace doesn't blow it away."""
    canvas = Canvas()
    for cx, cy in ((8, 4.8), (4, 10.4), (11.8, 11)):
        canvas.stone(cx, cy, 4, 2.9)
        for x in range(round(cx - 2), round(cx + 3)):
            canvas.put("2", x, round(cy))
            canvas.put("6" if x < cx else "4", x, round(cy) + 1)
    return canvas


def matte():
    """Sulfides melted together, the waste floats off as slag: a dark crust, shiny where it's broken."""
    return Canvas().put("""
................
................
................
....1111111.....
..11332332211...
.1332232223321..
1323322323322211
1223232232232210
1676757657565440
1575666575654530
.156557564544430
.0154465443330..
..00004333000...
......0000......
................
................
""")


def anode():
    """Raw metal with bubbles of gas, cast with two ears to hang it into the acid."""
    return Canvas().put("""
................
2222222222222222
2766666555554430
1655555555444430
1111655544430000
...1657254430...
...1655445430...
...1554572430...
...1655444330...
...1572454430...
...1554445720...
...1545744330...
...1444433220...
...0000000000...
................
................
""")


# what is left over. These don't depend on the ore, so they are single items with their own colors
WASTE = {
    # sand from the flotation, with a little metal in it
    "ore_tailings": ({"a": "c8c2b4", "b": "aaa392", "c": "8c8575", "d": "6c6657", "e": "4a453a"}, """
................
................
................
................
................
................
......eeee......
....eebbacee....
..eebabbbcbcee..
.ebabcbbcbbccde.
ebbcbbcbbcbccdde
eccbccbccdccddde
QPeeecddcddeePPQ
.QPPPPeeeePPPQ..
...QQQQQQQQQ....
................
"""),
    "ore_slag": ({"a": "8a93a6", "b": "5c6272", "c": "41444f", "d": "2c2e37", "e": "17181d", "V": "6f5f9c"}, """
................
................
......eeee......
....eebbbcee....
...eaWbbccdde...
..eaabbccVcdde..
..eabbccVVccde..
.eabbcdcVccdcde.
.ebbcddccdccdde.
ebbcddecccddcdde
ebcdeeaecddddede
eccdeabbedddeabe
.ecdebbcdeeeebce
.eeeeccde...eee.
....eeee........
................
"""),
    # selenium, tellurium and precious metals fall to the bottom of the bath
    "ore_anode_sludge": ({"a": "7a7380", "b": "544e5a", "c": "3c3841", "d": "29262c", "e": "161417", "Y": "e8c04a",
                          "S": "e0e4ea"}, """
................
................
................
................
................
................
.....eeeeee.....
...eeabbbbcee...
..ebabbSbbbcce..
.eabbYbbbcSbccde
eabSbbbcbbbbYcde
ebbbcbYbbcbbccde
eccbbbbbSbccdde.
.eecccccccddee..
...eeeeeeeee....
................
"""),
    # caught by a filter over the furnace
    "ore_flue_dust": ({"a": "efe6cf", "b": "d2c6a6", "c": "b0a282", "d": "867a5e", "e": "504834", "S": "dfe4ea",
                       "T": "aeb6c0", "s": "7c8490"}, """
................
................
.....TSST.......
...eSSTSSTee....
..eabTSTsTbcde..
...eabbbbbcde...
....edddddde....
...eabbbbcbce...
..eabbbbcbbcde..
..eabbcbbbbcde..
.eabbbbbcbbcbde.
.eabbbcbbbbccde.
.ebbcbbbbcbccdST
..ecbbcbccccdSTs
...eeeeeeeeeeTss
................
"""),
}


# what lies in and on the heap of dust
IMPURE = Canvas().put("""
................
................
................
................
........ee......
...ee..eabe.....
..eabe.ebce.....
..ebce..ee......
...ee......ee...
.........ceabe..
.ee..dc...ebcde.
eabed..cd..ecdde
ebcde.eabe.deeee
.eeeecebcdeec...
......eeee......
................
""")
# the last waste has been separated and lies next to it
PURE = Canvas().put("""
................
................
................
................
................
................
................
................
................
................
............e...
...........eae..
..........eabbe.
.........eabbcde
.........ecbcdde
..........eeeee.
""")

SHAPES = {"crushed": crushed(), "crushed_purified": purified(), "crushed_refined": refined(),
          "ore_sorted": sorted_ore(), "ore_concentrate": concentrate(), "ore_roasted": roasted(),
          "ore_leached": leached(), "ore_panned": panned(), "ore_briquette": briquette(), "ore_matte": matte(),
          "ore_anode": anode()}
DUSTS = {"dust_impure": IMPURE, "dust_pure": PURE}
SUFFIXES = ("", "_secondary", "_overlay")


def load(path):
    return Image.open(ASSETS / "textures" / path).convert("RGBA")


def glow(base, name):
    """The faint flicker that radioactive materials have instead of their second color."""
    random = Random(name)
    strip = Image.new("RGBA", (16, 256))
    for frame in range(16):
        for x in range(16):
            for y in range(16):
                if base.getpixel((x, y))[3]:
                    grey = random.randint(150, 220)
                    strip.putpixel((x, 16 * frame + y), (grey, grey, grey, random.randint(4, 34)))
    return strip


def model(path, textures, parent="item/generated"):
    write_json({"parent": parent, "textures": {
        f"layer{i}": f"gtceu:item/material_sets/{texture}" for i, texture in textures.items()}},
        ASSETS / f"models/item/material_sets/{path}.json")


def main():
    sets = "item/material_sets"
    badge = load(f"{sets}/magnetic/magnetic_overlay.png")
    for name, canvas in SHAPES.items():
        layers = canvas.layers()
        for suffix, layer in zip(SUFFIXES, layers):
            save(layer, f"{sets}/dull/{name}{suffix}.png")
        model(f"dull/{name}", {i: f"dull/{name}{suffix}" for i, suffix in enumerate(SUFFIXES)})

        save(glow(layers[0], name), f"{sets}/radioactive/{name}_secondary.png")
        write_json({"animation": {}}, ASSETS / f"textures/{sets}/radioactive/{name}_secondary.png.mcmeta")
        model(f"radioactive/{name}", {1: f"radioactive/{name}_secondary"}, f"gtceu:item/material_sets/dull/{name}")

        layers[2].alpha_composite(badge)
        save(layers[2], f"{sets}/magnetic/{name}_overlay.png")
        model(f"magnetic/{name}", {2: f"magnetic/{name}_overlay"}, f"gtceu:item/material_sets/dull/{name}")

        # sand has lighter waste
        save(canvas.layers(SAND)[2], f"{sets}/sand/{name}_overlay.png")
        model(f"sand/{name}", {0: f"dull/{name}", 1: f"dull/{name}_secondary", 2: f"sand/{name}_overlay"})

    for name, (colors, text) in WASTE.items():
        save(Canvas().put(text).layers(colors)[2], f"item/{name}.png")

    glints = Canvas()
    for x, y in ((7, 4), (4, 6), (10, 6), (5, 9), (12, 9), (7, 11)):
        glints.put("W", x, y)
    save(glints.layers()[2], f"{sets}/shiny/crushed_refined_overlay.png")

    for name, canvas in DUSTS.items():
        overlay = canvas.layers()[2]
        save(overlay, f"{sets}/dull/{name}_overlay.png")
        model(f"dull/{name}", {0: "dull/dust", 1: "dull/dust_secondary", 2: f"dull/{name}_overlay"})
        save(canvas.layers(SAND)[2], f"{sets}/sand/{name}_overlay.png")
        model(f"sand/{name}", {0: "sand/dust", 1: "sand/dust_secondary", 2: f"sand/{name}_overlay"})
        overlay.alpha_composite(badge)
        save(overlay, f"{sets}/magnetic/{name}_overlay.png")


# ------------------------------------------------------------------------------------------------------------- the sheet

PARENTS = {"dull": None, "metallic": "dull", "shiny": "metallic", "bright": "shiny", "fine": "dull", "sand": "fine",
           "rough": "fine", "magnetic": "metallic", "quartz": "rough", "radioactive": "metallic"}
MATERIALS = [("chalcopyrite", "dull", 0x96C185, 0xE3AF1A), ("hematite", "dull", 0xE67A6D, 0x9B1D1D),
             ("galena", "metallic", 0xF3E8FA, 0x331D42), ("pyrite", "rough", 0xFFFEE6, 0xB69F4E),
             ("gold", "shiny", 0xFDF55F, 0xF25833), ("malachite", "dull", 0x33B02F, 0x0A3A14),
             ("magnetite", "magnetic", 0x6D7E8D, 0x131A20), ("uraninite", "radioactive", 0x233323, 0x46FE47),
             ("bentonite", "sand", 0xE3C78A, 0x161E22)]
CHAIN = ["ore_panned", "ore_briquette", "ore_matte", "ore_anode", "raw_ore", "ore_sorted", "crushed", "crushed_purified", "ore_concentrate", "ore_roasted", "ore_leached",
         "crushed_refined", "dust_impure", "dust_pure", "dust"]


def resolve(icon_set, name):
    """The textures of the model that the game would take."""
    folder = ASSETS / "models/item/material_sets"
    while not (folder / icon_set / f"{name}.json").exists():
        icon_set = PARENTS[icon_set]
    textures, parent = {}, f"gtceu:item/material_sets/{icon_set}/{name}"
    while "material_sets" in parent:
        data = json.loads((folder / f"{parent.split('material_sets/')[1]}.json").read_text(encoding="utf-8"))
        textures = {**data.get("textures", {}), **textures}
        parent = data["parent"]
    return [textures[key].split(":")[1] for key in sorted(textures)]


def icon(icon_set, name, first, second):
    result = Image.new("RGBA", (16, 16))
    for i, texture in enumerate(resolve(icon_set, name)):
        tint = (first, second, 0xFFFFFF, 0xFFFFFF)[i]
        bands = list(load(f"{texture}.png").crop((0, 0, 16, 16)).split())
        for band, shift in enumerate((16, 8, 0)):
            bands[band] = bands[band].point(lambda v, part=(tint >> shift) & 255: v * part // 255)
        result.alpha_composite(Image.merge("RGBA", bands))
    return result


def sheet(file):
    scale, cell = 5, 90
    image = Image.new("RGBA", (90 + cell * len(CHAIN), 24 + cell * len(MATERIALS)), (139, 139, 139, 255))
    draw = ImageDraw.Draw(image)
    for column, name in enumerate(CHAIN):
        draw.text((94 + cell * column, 6), name, fill="white")
    for row, (material, icon_set, first, second) in enumerate(MATERIALS):
        draw.text((6, 60 + cell * row), material, fill="white")
        for column, name in enumerate(CHAIN):
            picture = icon(icon_set, name, first, second).resize((16 * scale,) * 2, Image.Resampling.NEAREST)
            image.alpha_composite(picture, (94 + cell * column, 24 + cell * row))
    image.save(file)


if __name__ == "__main__":
    main()
    if len(sys.argv) > 1:
        sheet(sys.argv[1])
