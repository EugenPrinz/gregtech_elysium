"""Draws the controller of the ringworld and the parts of its window. Needs Pillow.

    python tools/textures/make_ringworld.py    writes the textures into src/main/resources

The ringworld is the goal of the PlV tier, see docs/design/ringworld.md.
"""
from math import atan2, hypot, pi
from random import Random

from PIL import Image

from high_circuits import Canvas
from make_textures import ASSETS, save, write_json

# ------------------------------------------------------------------------------------------------------------- the block

METAL = {"A": "f1eff7", "B": "d4d0e0", "C": "b8b3ca", "D": "938cab", "E": "625b7a", "F": "3b354d"}
SPACE = {"k": "2a2538", "o": "07060e", "n": "12101f", "s": "6f6a92",
         "1": "4c4668", "2": "7d779c", "3": "b8b3ca", "4": "e6e2f2",  # the ring
         "q": "6b3414", "w": "a85a1c", "y": "ffb53c", "Y": "ffe08a", "W": "fffbe6",  # the star
         "g": "58b868", "b": "4a94e0", "z": "a8f0ff"}  # land, sea, the light that runs around


def rgba(value):
    return tuple(int(value[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


def paint(pixels, colors, only=None):
    image = Image.new("RGBA", (16, 16))
    for y, line in enumerate(pixels):
        for x, char in enumerate(line):
            if char != "." and (only is None or char in only):
                image.putpixel((x, y), rgba(colors[char]))
    return image


def casing():
    """Pale plates, the only bright casing of the mod."""
    canvas = Canvas("""
ABBBBBBBBBBBBBBD
BFEEEEEEEEEEEEFE
BEAABBBBBBBBBCDE
BEABBBBBBBBBCCDE
BEBBCCCCCCCCCCDE
BEBBCCCCCCCCCCDE
BEBBCCCCCCCCCDDE
BEDDDDDDDDDDDDDE
BEEEEEEEEEEEEEEE
BEABBBBBBBBBBCDE
BEBBCCCCCCCCCCDE
BEBCCCCCCCCCCDDE
BEBCCCCCCCCCDDDE
BECDDDDDDDDDDDDE
BFEEEEEEEEEEEEFE
DEEEEEEEEEEEEEEF
""")
    random = Random(8)
    image = paint(canvas.pixels, METAL)
    for x in range(1, 15):
        for y in range(1, 15):
            shift = random.choice((-5, -2, 0, 0, 2, 4))
            image.putpixel((x, y), tuple(min(255, c + shift) for c in image.getpixel((x, y))[:3]) + (255,))
    return image


def front(frame=None):
    """A round window: the star and the ring around it, seen at an angle."""
    canvas = Canvas().disc(7.5, 7.5, 7, "n", "o", "o").outline("k")
    for x, y in ((4, 3), (11, 4), (12, 10), (5, 12), (9, 13)):
        canvas.dot(x, y, "s")
    far, near = ("1", "2") if frame is None else ("2", "3")
    canvas.ring(7.5, 7.5, 6, 2.6, far, 0.5, 1, -0.35)
    if frame is None:
        canvas.put([".qq.", "qwwq", "qwwq", ".qq."], 6, 6)
    else:
        canvas.put([".yy.", "yYWy", "yWYy", ".yy."], 6, 6)
        canvas.ring(7.5, 7.5, 6, 2.6, "3gb3bg", 0.5, 1, -0.35)
    canvas.ring(7.5, 7.5, 6, 2.6, near if frame is None else "4", 0, 0.5, -0.35)
    if frame is not None:
        place = frame / 8
        canvas.ring(7.5, 7.5, 6, 2.6, "z", place, place + 0.08, -0.35)
        # what is behind the star stays behind it
        canvas.put([".yy.", "yYWy"], 6, 6)
    return canvas.pixels


# ------------------------------------------------------------------------------------------------------------ the window

SECTORS = 8
OUTER, INNER = 60, 47


def ring(built):
    """128x128, seen from above. Built: land and sea inside, the hull outside. Otherwise only the outline of the plan."""
    image = Image.new("RGBA", (128, 128))
    random = Random(3)
    noise = [random.random() for _ in range(48)]
    for y in range(128):
        for x in range(128):
            dx, dy = x - 63.5, y - 63.5
            r, turn = hypot(dx, dy), (atan2(dx, -dy) / 2 / pi) % 1
            if not INNER - 2 <= r <= OUTER + 1:
                continue
            place = turn * SECTORS % 1
            seam = min(place, 1 - place) * 2 * pi * r / SECTORS < 1.2
            if not built:
                edge = r < INNER or r > OUTER - 1
                if seam or (edge and int(turn * 160) % 2) or (not edge and (x + y) % 6 == 0):
                    image.putpixel((x, y), (104, 98, 146, 255 if edge or seam else 110))
                continue
            light = -(dx + dy) / r
            if r > OUTER - 4:
                value = "f1eff7" if light > 0.8 else "b8b3ca" if light > -0.6 else "7d779c"
                if int(turn * 200) % 5 == 0 and r < OUTER - 1:
                    value = "625b7a"
            elif r < INNER:
                value = "d4d0e0" if light > -0.6 else "938cab"
            else:
                wave = turn * 48
                a, b = noise[int(wave) % 48], noise[(int(wave) + 1) % 48]
                height = a + (b - a) * (wave % 1)
                shore = (r - INNER) / (OUTER - 4 - INNER)
                land = height > 0.35 + abs(shore - 0.5) * 0.7
                value = ("6cc070" if (x * 7 + y * 3) % 5 else "4f9c58") if land else \
                    ("3f86d8" if (x + y) % 7 else "62a6ec")
                if land and height > 0.85 and abs(shore - 0.5) < 0.2:
                    value = "e8eef4"
            if seam:
                value = "3b354d"
            image.putpixel((x, y), rgba(value))
    return image


def star(alive):
    """40x40 with a soft glow."""
    image = Image.new("RGBA", (40, 40))
    for y in range(40):
        for x in range(40):
            r = hypot(x - 19.5, y - 19.5)
            light = (19.5 - x) + (19.5 - y)
            if r < 11:
                value = ("fffbe6" if r < 5 and light > -4 else "ffe08a" if r < 8 else "ffb53c") if alive else \
                    ("c87028" if r < 5 and light > -4 else "a85a1c" if r < 8 else "7c3c14")
                image.putpixel((x, y), rgba(value))
            elif r < 19 and alive:
                image.putpixel((x, y), (255, 170, 60, int(110 * (19 - r) / 8) // 14 * 14))
    return image


# the systems of the ring, 16x16: light and dark grey are the sign, letters its color
ICONS = {
    "frame": """
................
................
................
4444444444444443
3333333333333332
.43..443..443..4
..43.4.43.4.43.4
...434..434..434
....43...43...43
...4.43.4.43.4.4
..43..443..443..
.43...43...43...
4444444444444443
2222222222222222
................
................
""",
    "spin": """
................
.....444444.....
...4433333322...
..443......332..
.443........332.
.43..........32.
.43....YY....32.
44443.YWWy..4444
.443..yWYy...44.
..4....yy.....4.
.43..........32.
.433........322.
..433......322..
...3333333222...
.....222222.....
................
""",
    "air": """
................
........444.....
......44...43...
.....4......43..
............43..
.zzzzzzzzzz432..
...........32...
.44444444444444.
..............43
.zzzzzzzz......3
........z3....43
.........3..443.
.444444.z3......
......43zz......
......43........
....443.........
""",
    "shade": """
................
......4444......
....44222244....
...4WW222.224...
..4WWWW222..24..
..4WYYWW222.24..
.4WYyyYWW222.24.
.4WYyyYWW222.24.
.4WYyyYWW222.24.
.4WYyyYWW222.24.
..4WYYWW222.24..
..4WWWW222..24..
...4WW222.224...
....44222244....
......4444......
................
""",
    "water": """
................
.......zz.......
.......zb.......
......zbbb......
......zbbb......
.....zWbbbb.....
.....zWbbbb.....
....zWbbbbbb....
...zWbbbbbbbb...
...zWbbbbbbbb...
...zbbbbbbbbb...
...zbbbbbbbbs...
....bbbbbbbs....
.....bbbbss.....
.......ss.......
................
""",
    "soil": """
................
...........ggg..
.ggg......gGGg..
.gGGg....gGGg...
..gGGg..gGGg....
...gGGggGgg.....
....ggGGg.......
......gg........
......gg........
..4443gg43444...
.wwwwwggwwwwwww.
wywwwwwwwwwywwww
wwwwqwwwwwwwwqww
qwwwwwwwqwwwwwwq
.qqwwwqqwwwwqqq.
...qqqqqqqqq....
""",
    "shield": """
................
..44444444444...
..4zzzzzzzzb2...
..4zzzzzzzbb2.y.
..4zzWzzzzbb2yY.
..4zWzzzzzbbyYy.
..4zzzzzzbbb2y..
..4zzzzzzbbb2...
..4zzzzzbbbb2...
...4zzzzbbb2....
...4zzzbbbb2....
....4zbbbb2.....
.....4bbb2......
......4b2.......
.......2........
................
""",
    "thruster": """
................
.....444443.....
.....433332.....
.....4oooo2.....
....43333332....
....43333332....
...4333333332...
...4444444432...
....zzzzzzzz....
....zWWWWWWz....
.....zWWWWz.....
.....zWWWWz.....
......zWWz......
......zWWz......
.......zz.......
................
""",
}


def elevator():
    """The cabin of the space elevator, 14x18. The cable runs through it."""
    image = Image.new("RGBA", (14, 18))
    rows = """
......33......
.....4332.....
...44333322...
..4433333332..
.443333333332.
.43zzbzzbzb32.
.43zbbzbbbb32.
.433333333332.
.43YY33YY3332.
.43YY33YY3332.
.433333333332.
.43zzbzzbzb32.
.43zbbzbbbb32.
.433333333322.
..3333333322..
...22222222...
.....2221.....
......33......
""".strip("\n").split("\n")
    for y, line in enumerate(rows):
        for x, char in enumerate(line):
            if char != ".":
                image.putpixel((x, y), rgba(SPACE[char]))
    return image


def main():
    save(casing(), "block/casings/solid/machine_casing_ringworld.png")
    folder = "block/multiblock/ringworld"
    glowing = set("yYWzgb")
    save(paint(front(), SPACE), f"{folder}/overlay_front.png")
    frames = [front(frame) for frame in range(8)]
    for suffix, only in (("", None), ("_emissive", glowing)):
        strip = Image.new("RGBA", (16, 128))
        for i, frame in enumerate(frames):
            strip.paste(paint(frame, SPACE, only), (0, 16 * i))
        save(strip, f"{folder}/overlay_front_active{suffix}.png")
        write_json({"animation": {"frametime": 4}},
                   ASSETS / f"textures/{folder}/overlay_front_active{suffix}.png.mcmeta")

    save(ring(False), "gui/ringworld/ring_plan.png")
    save(ring(True), "gui/ringworld/ring_built.png")
    save(star(False), "gui/ringworld/star_dim.png")
    save(star(True), "gui/ringworld/star.png")
    save(elevator(), "gui/ringworld/cabin.png")
    for name, text in ICONS.items():
        save(paint(Canvas(text).pixels, {**SPACE, "G": "8ce094"}), f"gui/ringworld/system_{name}.png")


if __name__ == "__main__":
    main()
