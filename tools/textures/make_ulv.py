"""Draws the first machines of the ULV tier and the parts they are made of. Needs Pillow.

    python tools/textures/make_ulv.py            writes the textures into src/main/resources
    python tools/textures/make_ulv.py sheet.png  also draws the machines as blocks, idle and running

ULV is the electricity of the late 19th century: brass, wrought iron, a wooden base, leather belts and bare copper. The
fronts follow the ones of the mod: 12x12 on the hull, dark inside, only what works has a color.
"""
import sys
from math import cos, hypot, pi, sin

from PIL import Image, ImageDraw

from make_textures import ASSETS, save, write_json

COLORS = {
    "k": "2b2622", "K": "1c1917", "d": "211d1b", "e": "312b28",  # outline, inside of a machine
    "Y": "f0cf84", "y": "c99a48", "b": "94692a", "B": "654518",  # brass
    "S": "d4d0cc", "I": "a09a95", "i": "6f6a66", "j": "4a4542",  # wrought iron
    "W": "b08a55", "w": "8a6538", "x": "634423", "X": "452d16",  # wood
    "R": "f2a27c", "r": "d9734a", "L": "a84c28", "l": "74311a",  # copper
    "u": "9c6e4a", "n": "7a5236", "N": "573722", "m": "3c2517",  # leather
    "G": "e2f2fa", "g": "9cc0d2", "h": "668a9e",  # glass
    "A": "b9e07a", "a": "7cb848", "q": "4f8430",  # what boils in the retort
    "F": "ffe9a0", "f": "ffae34", "o": "e0641a", "O": "a83a10",  # flame
    "Z": "ffffff", "z": "a8dcff",  # spark
    "P": "8c8a98", "p": "5e5c6a", "c": "a6c4cc", "C": "86a6b2",  # lead and acid
    "D": "e4dcc2", "t": "b0302a",  # dial of a gauge and its red mark
}
# what still glows in the dark
GLOWING = set("AaFfoOZz")


def color(char):
    value = COLORS[char]
    return tuple(int(value[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


class Canvas:
    def __init__(self, text=None):
        self.pixels = [list(line) for line in text.strip("\n").split("\n")] if text else [["."] * 16 for _ in range(16)]
        assert len(self.pixels) == 16 and all(len(line) == 16 for line in self.pixels), \
            [(i, len(line)) for i, line in enumerate(self.pixels) if len(line) != 16] or len(self.pixels)

    def dot(self, x, y, char):
        if 0 <= x < 16 and 0 <= y < 16 and char != ".":
            self.pixels[y][x] = char

    def put(self, lines, left, top):
        for y, line in enumerate(lines):
            for x, char in enumerate(line):
                self.dot(left + x, top + y, char)
        return self

    def image(self, only=None):
        image = Image.new("RGBA", (16, 16))
        for y, line in enumerate(self.pixels):
            for x, char in enumerate(line):
                if char != "." and (only is None or char in only):
                    image.putpixel((x, y), color(char))
        return image


def wheel(frame, frames=4, radius=6.6, spokes=5):
    """A cast iron flywheel with a brass hub."""
    canvas = Canvas()
    turn = 2 * pi * frame / frames / spokes
    for y in range(16):
        for x in range(16):
            dx, dy = x - 7.5, y - 7.5
            r, light = hypot(dx, dy), -(dx + dy)
            if r > radius + 0.6:
                continue
            if r > radius - 0.35:
                char = "k"
            elif r > radius - 2.2:
                char = "S" if light > 8 else "I" if light > 2 else "i" if light > -6 else "j"
            elif r > radius - 2.9:
                char = "K"
            else:
                char = "d"
            canvas.dot(x, y, char)
    for i in range(spokes):
        angle = turn + 2 * pi * i / spokes
        for step in range(9):
            r = 1 + step * (radius - 3) / 8
            canvas.dot(round(7.5 + r * cos(angle)), round(7.5 + r * sin(angle)), "I" if sin(angle) + cos(angle) < 0.3 else "i")
    return canvas.put([".yy.", "YybB", "ybbB", ".BB."], 6, 6)


# -------------------------------------------------------------------------------------------------------------- assembler

BENCH = """
................
................
..kkkkkkkkkkkk..
..kYyyyyyyyybk..
..kBBBBBBBBBBk..
..kddddddddddk..
..kddddddddddk..
..kddddddddddk..
..kddddddddddk..
..kddddddddddk..
..kddddddddddk..
..kWWWWWWWWWwk..
..kwXwwwXwwXxk..
..kkkkkkkkkkkk..
................
................
"""


def assembler(frame=None):
    """Two arms on a brass rail and a workbench. Running, they take turns and solder."""
    left, right = {None: (0, 0), 0: (0, 2), 1: (1, 1), 2: (2, 0), 3: (1, 1)}[frame]
    canvas = Canvas(BENCH)
    canvas.put(["Rrrl", "rLLl"] if frame is not None else ["iijj"], 6, 9 if frame is not None else 10)
    for x, down in ((4, left), (10, right)):
        canvas.put(["Ii"] * (1 + down) + ["yb"], x, 4)
        canvas.put(["S..i", "I..j"], x - 1, 6 + down).put(["Ij"], x, 5 + down)
    if frame == 0:
        canvas.put(["z", "Z"], 9, 7)
    if frame == 2:
        canvas.put(["z", "Z"], 6, 7).put(["z"], 7, 6)
    return canvas


def belt(frame=0):
    """The drive on the side: a leather belt between two wheels."""
    canvas = Canvas()
    for cx, cy, radius in ((5, 10, 3.6), (11, 5, 2.6)):
        for y in range(16):
            for x in range(16):
                r = hypot(x - cx, y - cy)
                if r <= radius + 0.5:
                    light = (cx - x) + (cy - y)
                    canvas.dot(x, y, "m" if r > radius - 0.5 else
                               "Y" if light > radius else "y" if light > -0.5 else "b")
        canvas.put(["k"], cx, cy)
    for step in range(17):
        t = step / 16
        char = "n" if (step + frame) % 4 else "N"
        canvas.dot(round(2.6 + 6.6 * t), round(7.4 - 4.4 * t), char)
        canvas.dot(round(7.6 + 5.4 * t), round(12.8 - 5.6 * t), char)
    return canvas


# -------------------------------------------------------------------------------------------------------------- generator

def generator(frame=None):
    """A horseshoe magnet with two copper coils. The mod draws the socket for the cable on the middle 8x8 pixels."""
    canvas = Canvas("""
................
..kkkkkkkkkkkk..
.kSSIIIIIIiiijk.
.kIkkkkkkkkkkjk.
kRrLk......kRrLk
krLlk......krLlk
kRrLk......kRrLk
krLlk......krLlk
kRrLk......kRrLk
krLlk......krLlk
kRrLk......kRrLk
krLlk......krLlk
.kIkkkkkkkkkkjk.
.kWWwwwwwwwwxxk.
.kkkkkkkkkkkkkk.
................
""")
    if frame is not None:
        # the brushes spark above and below the socket
        for x, y in (((4, 3), (10, 12)), ((6, 12),), ((11, 3), (5, 12)), ((8, 3),))[frame]:
            canvas.put(["Zz"], x, y)
    return canvas


# ------------------------------------------------------------------------------------------------------- chemical reactor

def chemical_reactor(frame=None):
    """A retort over a burner, the vapor runs down a brass pipe into a jar."""
    canvas = Canvas("""
................
................
..kkkkkkkkkkkk..
..kddGgYyyyydk..
..kddGhBBBBbdk..
..kddGhddddybk..
..kdGddhdddybk..
..kGddddhddybk..
..kGddddhdGddgk.
..kGddddhdGddhk.
..kdGhhhddGhhhk.
..kdiddiddWwwk..
..kdijjidkxXxk..
..kkkkkkkkkkkk..
................
................
""".replace("gk.\n", "k..\n").replace("hk.\n", "k..\n"))
    if frame is not None:
        canvas.put(["aAaq", "aaaq"], 4, 8).put(["a"], (5, 6, 5, 6)[frame], 7)
        canvas.put([["A", "."], [".", "A"], ["a", "."], [".", "a"]][frame], 6 - frame % 2, 6)
        canvas.put(["aa" if frame > 1 else "Aa"], 11, 9)
        if frame % 2:
            canvas.put(["a"], 11, 8)
        canvas.put([["fFo", "oFf", "fFf", "oFo"][frame]], 5, 11).put([["ofO", "Ofo", "ofo", "OfO"][frame]], 5, 12)
    return canvas


def lid(frame=None):
    """The top: a brass lid with bolts and a pipe."""
    canvas = Canvas()
    for y in range(16):
        for x in range(16):
            r, light = hypot(x - 7.5, y - 7.5), 15 - x - y
            if r <= 6:
                canvas.dot(x, y, "k" if r > 5.2 else "Y" if r > 4.2 and light > 3 else "b" if r > 4.2 and light < -3
                           else "y")
    for x, y in ((7, 3), (12, 7), (8, 12), (3, 8)):
        canvas.put(["B"], x, y)
    return canvas.put([".kk.", "kddk", "kddk", ".kk."] if frame is None else [".kk.", "kOOk", "kOOk", ".kk."], 6, 6)


# --------------------------------------------------------------------------------------------------------------- wiremill

def wiremill(frame=None):
    """Two rollers push a copper rod through a brass die, it leaves as a thin wire onto a spool."""
    canvas = Canvas("""
................
................
..kkkkkkkkkkkk..
..kSIIIiiiijjk..
..kddddddddddk..
..kddddddddddk..
..kdddddkYbddk..
..kdddddkYbddk..
..kdddddkkkddk..
..kdddddkybddk..
..kdddddkybddk..
..kddddddddddk..
..kddddddddddk..
..kkkkkkkkkkkk..
................
................
""")
    for x, y, turn in ((4, 4, 1), (4, 9, -1)):
        canvas.put([".II.", "ISij", "Iijj", ".jj."], x, y)
        mark = [(1, 0), (3, 1), (2, 3), (0, 2)][(0 if frame is None else frame * turn) % 4]
        canvas.put(["k"], x + mark[0], y + mark[1])
    canvas.put(["kkk", "wxx", "wxx", "kkk"], 10, 9)
    if frame is not None:
        rod = "RrrrRrrrR"
        canvas.put([rod[3 - frame:][:5]], 3, 8).put(["L", "r", "L"][frame % 3], 10, 8).put(["rL"], 11, 8)
        canvas.put([["Rrl", "rLl"], ["rRl", "Lrl"], ["rrL", "RLl"], ["Rrl", "rLl"]][frame], 10, 10)
    return canvas


# ------------------------------------------------------------------------------------------------------------ vacuum pump

def vacuum_pump(frame=None):
    """A lamp under a glass bell, the gauge shows how much air is left. Without air the lamp glows."""
    canvas = Canvas("""
................
................
..kkkkkkkkkkkk..
..kdhhhhdddddk..
..khGdddhkkkkk..
..khGdddhkDDDk..
..khddddhkDDDk..
..khddddhkDDDk..
..khddddhkkykk..
..kYyyyyyyyydk..
..kBBBBBBBbydk..
..kddybddddydk..
..kWwybwwwwbxk..
..kkkkkkkkkkkk..
................
................
""")
    wire = "jj" if frame is None else ["Oo", "of", "fF", "Ff"][frame]
    canvas.put([".gg.", "g" + wire + "g", "gjjg", ".bB."], 4, 5)
    needle = [(12, 5)] if frame is None else [[(12, 5)], [(11, 5)], [(10, 5)], [(10, 6)]][frame]
    canvas.put(["t"], 10, 7).put(["k"], 11, 7)
    for x, y in needle:
        canvas.put(["k"], x, y)
    return canvas


def cylinders(frame=0):
    """The side of the pump: two pistons that take turns."""
    canvas = Canvas()
    level = [0, 1, 2, 1][frame]
    for x, down in ((2, level), (9, 2 - level)):
        canvas.put(["kkkkk"] + ["kYdbk"] * 8 + ["kkkkk"], x, 5)
        canvas.put(["I"] * (3 + down), x + 2, 3).put(["yyb", "BBB"], x + 1, 6 + down)
    for x in range(3, 13):
        canvas.dot(x, 2 + round((level - 1) * (x - 7.5) / -5), "i" if x % 3 else "I")
    return canvas.put(["k"], 7, 2).put(["k"], 8, 2).put(["WWwwwwwwwwxx"], 2, 15 - 1)


# ------------------------------------------------------------------------------------------------------- soldering station

def soldering_top(hot=False):
    """The top of a workbench: a leather mat, a board, the iron, a coil of solder and a small burner."""
    canvas = Canvas("""
XXXXXXXXXXXXXXXX
XWWWWWwWWwwwwwxX
XWmmmmmmmmmmwwxX
XWmunnnnnnnmwwxX
XWmnnnnnnnnmwwxX
XWmnnnnnnnnmwwxX
XwmnnnnnnnnmwwxX
XWmnnnnnnnNmwwxX
XWmnnnnnnnNmwwxX
XwmnnnnnnNNmwwxX
XwmmmmmmmmmmwwxX
XWwwwwwwwwwwwxxX
XwWwwwwwwwwwwxxX
XwwwwwwwwwwwxxxX
XxxxxxxxxxxxxxxX
XXXXXXXXXXXXXXXX
""")
    canvas.put(["XXXXX", "XWrwX", "XwxRX", "XrwSX", "XXXXX"], 4, 4)
    canvas.put([".SS.", "SkkI", "SkkI", ".Ij."], 2, 11)
    canvas.put([".kk.", "kybk", "kbBk", ".kk."], 11, 1)
    if hot:
        canvas.put(["Ff", "fo"], 12, 2)
    for x, y, char in ((8, 7, "f" if hot else "R"), (9, 7, "o" if hot else "r"), (9, 8, "S"), (10, 8, "I"), (10, 9, "I"),
                       (11, 9, "i"), (11, 10, "Y"), (12, 10, "y"), (12, 11, "X"), (13, 11, "x"), (13, 12, "X"),
                       (12, 12, "k"), (14, 12, "k")):
        canvas.dot(x, y, char)
    return canvas


SOLDERING_FRONT = Canvas("""
XXXXXXXXXXXXXXXX
WWWWwWWwwwwwwwwx
XXXXXXXXXXXXXXXX
xWWWWWWXWwwwwwwX
xWwwwwwXwwxxxxxX
xWwwYbwXwwxYbxxX
xwwwwwxXwxxxxxxX
XXXXXXXXXXXXXXXX
xwkkkkkkkkkkkkxX
xwkddddddddddkxX
xwkdSddRrdddkkxX
xwkdSddrLdyydkxX
xwkdIddrLdybdkxX
xwkkkkkkkkkkkkxX
xwxxxxxxxxxxxxxX
XXXXXXXXXXXXXXXX
""")
SOLDERING_SIDE = Canvas("""
XXXXXXXXXXXXXXXX
WWWWwWWwwwwwwwwx
XXXXXXXXXXXXXXXX
xWwwwwwwwwwwwxxX
xwwwXwwwwwwxwxxX
xwxwwwwxwwwwwwxX
XXXXXXXXXXXXXXXX
xWwwwwwwwwwwwxxX
xwwwwxwwwwXwwwxX
xwwxwwwwwwwwxwxX
XXXXXXXXXXXXXXXX
xWwwwwwwwwwwwxxX
xwxwwwwwxwwwwxxX
xwwwwXwwwwwxwxxX
xxxxxxxxxxxxxxxX
XXXXXXXXXXXXXXXX
""")


# ------------------------------------------------------------------------------------------------------------------ items

ITEMS = {
    # the outline of the later motors, but the copper winding is bare, the frame is brass and it stands on a board
    "ulv_electric_motor": Canvas("""
................
................
.........BBBBB..
....kkkkkBbbbk..
...kYYRrRrRkBBk.
..kYkkyRrRrkbyk.
.jjjjkyRLrLlkkk.
jZSIIjyrLrLNyBk.
jSIIjkyrLrLnybk.
.kkkkkyrLrLlnNk.
..kBkkyLlLlbbbn.
...kBnNkLlkknBN.
..xWWNWwwwwwwxN.
..xwwNxxxxxXXXX.
.....mm.........
................
"""),
    # wound iron with a brass commutator, the heart of the dynamo
    "dynamo_armature": Canvas("""
.............kk.
............kSIk
...........kIik.
........kkkyik..
.......kRrkyBk..
......krLRrkkk..
.....kRrLrLRk...
....krLRrLRrk...
...kRrLrLRrLk...
..kkkLRrLRrk....
..kYykLrLRk.....
..kybbkRrk......
.kIkbBkkk.......
kSik.kk.........
kik.............
.k..............
"""),
    "flywheel": wheel(0),
    # the bulb is heated, the vapor leaves through the long neck
    "glass_retort": Canvas("""
................
................
................
....hhhhhhh.....
...hGGggggghh...
..hG.hhhhhgggh..
.hG.....hhhhggh.
.hG......h..hggh
hG........h..hgh
hGAaaaaaaqh...hh
hgaaaaaaaqh.....
hgaaAaaaqqh.....
.hgaaaaaqh......
..hgqqqqh.......
...hhhhh........
................
"""),
    # lead plates in acid, the first battery that could be charged
    "lead_acid_battery": Canvas("""
................
...RR......SI...
...rL......Ii...
.kkkkkkkkkkkkkk.
.kWWWWwwwwwxxxk.
.kkkkkkkkkkkkkk.
.hGPpcPpcPpcPgh.
.hGPpcPpcPpcPgh.
.hgPpCPpCPpCPgh.
.hgPpCPpCPpCPgh.
.hgPpCPpCPpCPhh.
.hgPpCPpCPpCPhh.
.hgPpCPpCPpCPhh.
.hgCCCCCCCCCChh.
..hhhhhhhhhhhh..
................
"""),
}

ITEMS["ulv_emitter"] = Canvas("""
................
......hhhh......
.....hGGggh.....
....hGdjjdgh....
....hGdijdgh....
...jhGdijdghj...
...ihgzZZzghk...
...jhgfZZfghk...
...jybBijbBBk...
....kyybbbBk....
....kkkkkkkk....
....Rr....rL....
....Rr....rL....
....Rr....rL....
.....R....L.....
................
""")
# the first thing that electricity was used for
ITEMS["telegraph_key"] = Canvas("""
................
................
................
..kkkk..........
.keijek....kkk..
..kjjk...kkbYk..
..kYyyyyyyyyybk.
..kBbbbbbkbbbBk.
...kk.kyk.kRrLk.
...ky.kyBkkrLlk.
.kkkkkkyBkkRrLkk
kWWWWWWwwwwwwxxk
kwwwwwwwxxxxxxXk
kkkkkkkkkkkkkkkk
................
................
""")

# Parts that keep the shape of the later tiers, so that they are recognized. Color of the lv part -> new color
IRON_AND_LEATHER = {"1d1c21": "k", "3e3a43": "e", "504a50": "j", "716a70": "i", "858284": "I", "a8a5a6": "S",
                    "e77c56": "u", "c15a36": "n", "9c4e31": "N"}
RECOLORED = {
    # iron cylinder, the rod ends in a brass cap
    "ulv_electric_piston": ("lv_electric_piston", {
        **IRON_AND_LEATHER, "e2e0e0": "Y", "fcfcfc": "Y", "d5d5d5": "y", "aaaaaa": "b", "808080": "B"}),
    # a copper barrel between brass valves
    "ulv_electric_pump": ("lv_electric_pump", {
        **IRON_AND_LEATHER, "5d5d5d": "k", "aaaaaa": "y", "d5d5d5": "Y", "808080": "b", "343434": "B",
        "c99665": "R", "ab854c": "r", "93713b": "L", "775b28": "l", "594216": "l"}),
    # a leather belt on brass rollers, pulled by a rope
    "ulv_conveyor_module": ("lv_conveyor_module", {
        "181814": "k", "070706": "K", "404035": "n", "565549": "u", "2c2c22": "N", "22221b": "m",
        "cbc8c9": "Y", "a8a5a6": "y", "504a50": "B", "858284": "b", "e77c56": "W", "c15a36": "w", "9c4e31": "x"}),
    # a brass dish and a crystal at the tip, like in the first radios
    "ulv_sensor": ("lv_sensor", {
        "3e3a43": "B", "504a50": "B", "716a70": "b", "858284": "y", "a8a5a6": "Y", "1d1c21": "k",
        "839381": "h", "d0d6cc": "G", "5e6f5e": "g", "775829": "k", "fce06d": "I", "462a13": "k", "fcf5d9": "S",
        "b99c4a": "i", "c15a36": "n", "e77c56": "u", "9c4e31": "N"}),
}


def recolored(source, colors):
    later = Image.open(ASSETS / f"textures/item/{source}.png").convert("RGBA")
    result = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            pixel = later.getpixel((x, y))
            if pixel[3]:
                result.putpixel((x, y), color(colors["%02x%02x%02x" % pixel[:3]]))
    return result


# the arm has the shape of the later ones, so that it's recognized as one, but is made of iron, brass and leather
ARM_WIRES = {"l": "N", "m": "n", "d": "m"}


def robot_arm():
    later = Image.open(ASSETS / "textures/item/lv_robot_arm.png").convert("RGBA")
    result = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            r, g, b, alpha = later.getpixel((x, y))
            if not alpha:
                continue
            light = .3 * r + .59 * g + .11 * b
            if r > b + 40:
                char = "n" if light > 120 else "N" if light > 80 else "m"
            elif light > 190:
                char = "Y"
            elif light > 150:
                char = "y"
            elif light > 110:
                char = "b"
            elif light > 75:
                char = "i"
            elif light > 45:
                char = "j"
            else:
                char = "k"
            result.putpixel((x, y), color(char))
    return result


# machine -> its sides: what it is, how many frames it has when it runs
MACHINES = {
    "primitive_assembler": {"front": (assembler, 4), "side": (belt, 4)},
    "primitive_generator": {"front": (generator, 4), "side": (wheel, 4)},
    "primitive_chemical_reactor": {"front": (chemical_reactor, 4), "top": (lid, 1)},
    "primitive_wiremill": {"front": (wiremill, 4), "side": (belt, 4)},
    "primitive_vacuum_pump": {"front": (vacuum_pump, 4), "side": (cylinders, 4)},
}
SPEED = {"primitive_assembler": 5, "primitive_generator": 2, "primitive_chemical_reactor": 4, "primitive_wiremill": 3,
         "primitive_vacuum_pump": 6}


def strip(images):
    result = Image.new("RGBA", (16, 16 * len(images)))
    for i, image in enumerate(images):
        result.paste(image, (0, 16 * i))
    return result


def main():
    for name, sides in MACHINES.items():
        for side, (draw, frames) in sides.items():
            path = f"block/machines/{name}/overlay_{side}"
            idle = draw(0) if draw in (belt, wheel, cylinders) else draw(None)
            save(idle.image(), f"{path}.png")
            running = [draw(frame) for frame in range(frames)]
            save(strip([canvas.image() for canvas in running]), f"{path}_active.png")
            written = [f"{path}_active.png"]
            if any(char in GLOWING for canvas in running for line in canvas.pixels for char in line):
                save(strip([canvas.image(GLOWING) for canvas in running]), f"{path}_active_emissive.png")
                written.append(f"{path}_active_emissive.png")
            if frames > 1:
                for file in written:
                    write_json({"animation": {"frametime": SPEED[name]}}, ASSETS / f"textures/{file}.mcmeta")
    # a block of its own, not a machine in the hull
    folder = "block/soldering_station"
    save(soldering_top().image(), f"{folder}/top.png")
    save(soldering_top(True).image(), f"{folder}/top_active.png")
    save(soldering_top(True).image(GLOWING), f"{folder}/top_active_emissive.png")
    save(SOLDERING_FRONT.image(), f"{folder}/front.png")
    save(SOLDERING_SIDE.image(), f"{folder}/side.png")

    for name, canvas in ITEMS.items():
        save(canvas.image(), f"item/{name}.png")
    save(robot_arm(), "item/ulv_robot_arm.png")
    for name, (source, colors) in RECOLORED.items():
        save(recolored(source, colors), f"item/{name}.png")


# -------------------------------------------------------------------------------------------------------------- the sheet

def block(front, side, top, scale=6):
    """The block from the corner, as in the inventory."""
    size = 16 * scale
    result = Image.new("RGBA", (2 * size, int(2.2 * size)))
    for x in range(2 * size):
        for y in range(int(2.2 * size)):
            # upper face
            u, v = (x - size) / size, y / (size / 2)
            a, b = (v + u) / 2, (v - u) / 2
            if 0 <= a < 1 and 0 <= b < 1:
                pixel, light = top.getpixel((int(a * 16), int(b * 16))), 1
            elif x < size:
                a, b = x / size, (y - size / 2 - x / 2) / size / 1.15
                if not 0 <= b < 1:
                    continue
                pixel, light = front.getpixel((int(a * 16), int(b * 16))), 0.8
            else:
                a, b = (x - size) / size, (y - size + (x - size) / 2) / size / 1.15
                if not 0 <= b < 1:
                    continue
                pixel, light = side.getpixel((int(a * 16), int(b * 16))), 0.6
            result.putpixel((x, y), tuple(int(c * light) for c in pixel[:3]) + (pixel[3],))
    return result


def face(name, side, active, frame=0, hull="casings/voltage/ulv"):
    result = Image.open(ASSETS / f"textures/block/{hull}/{'top' if side == 'top' else 'side'}.png").convert("RGBA")
    file = ASSETS / f"textures/block/machines/{name}/overlay_{side}{'_active' if active else ''}.png"
    if file.exists():
        overlay = Image.open(file).convert("RGBA")
        frame %= overlay.height // 16
        result.alpha_composite(overlay.crop((0, 16 * frame, 16, 16 * frame + 16)))
    return result


def sheet(file):
    image = Image.new("RGBA", (1130, 1270), (139, 139, 139, 255))
    draw = ImageDraw.Draw(image)
    for row, name in enumerate(MACHINES):
        y = 10 + row * 210
        for column, (active, frame) in enumerate(((False, 0), (True, 0), (True, 2))):
            front = face(name, "front", active, frame)
            image.alpha_composite(front.resize((160, 160), Image.Resampling.NEAREST), (10 + column * 170, y))
        for column, active in enumerate((False, True)):
            picture = block(*(face(name, side, active, 1) for side in ("front", "side", "top")))
            image.alpha_composite(picture, (530 + column * 200, y))
    sides = [Image.open(ASSETS / f"textures/block/soldering_station/{side}.png").convert("RGBA")
             for side in ("front", "side", "top", "top_active")]
    for column, picture in enumerate((sides[2], sides[3], sides[0])):
        image.alpha_composite(picture.resize((160, 160), Image.Resampling.NEAREST), (10 + column * 170, 1060))
    image.alpha_composite(block(*sides[:3]), (530, 1060))
    image.alpha_composite(block(*sides[:2], sides[3]), (730, 1060))
    for i, name in enumerate([*ITEMS, "ulv_robot_arm", *RECOLORED][:10]):
        icon = Image.open(ASSETS / f"textures/item/{name}.png").convert("RGBA")
        image.alpha_composite(icon.resize((96, 96), Image.Resampling.NEAREST), (925 + i % 2 * 100, 10 + i // 2 * 125))
        draw.text((925 + i % 2 * 100, 108 + i // 2 * 125), name[:17], fill="white")
    image.save(file)


if __name__ == "__main__":
    main()
    if len(sys.argv) > 1:
        sheet(sys.argv[1])
