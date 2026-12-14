"""The circuits above wetware: bioware and optical, known from other packs, and three lines of our own up to MAX.

They are not in the mod yet. Unlike the lines below they don't share their shapes: every line has its own, and the steps
grow from a single core to a large machine. Used by make_circuits.py.
"""
from colorsys import hsv_to_rgb
from math import cos, pi, sin

SUFFIXES = ["", "_assembly", "_computer", "_mainframe"]


class Canvas:
    """16x16 characters, the same ones as in the pixel maps of make_circuits.py."""

    def __init__(self, text=None):
        self.pixels = [list(line) for line in text.strip("\n").split("\n")] if text else [["."] * 16 for _ in range(16)]
        assert len(self.pixels) == 16 and all(len(line) == 16 for line in self.pixels), \
            [(i, len(line)) for i, line in enumerate(self.pixels)]

    def dot(self, x, y, char):
        if 0 <= x < 16 and 0 <= y < 16 and char != ".":
            self.pixels[y][x] = char

    def put(self, part, left, top):
        for y, line in enumerate(part):
            for x, char in enumerate(line):
                self.dot(left + x, top + y, char)
        return self

    def disc(self, cx, cy, radius, light, middle, dark, height=None):
        """A filled circle or ellipse, lit from the upper left."""
        height = height or radius
        for y in range(16):
            for x in range(16):
                dx, dy = (x - cx) / radius, (y - cy) / height
                if dx * dx + dy * dy <= 1:
                    side = dx + dy
                    self.dot(x, y, light if side < -0.55 else dark if side > 0.55 else middle)
        return self

    def outline(self, char):
        """Turns the edge pixels of what is drawn so far into an outline."""
        def is_empty(x, y):
            return not (0 <= x < 16 and 0 <= y < 16) or self.pixels[y][x] == "."

        edge = [(x, y) for x in range(16) for y in range(16) if self.pixels[y][x] != "." and
                any(is_empty(x + dx, y + dy) for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))]
        for x, y in edge:
            self.pixels[y][x] = char
        return self

    def ring(self, cx, cy, width, height, chars, start=0.0, end=1.0, tilt=0.0):
        """An ellipse one pixel wide. The characters are spread along it, starting on the right, clockwise."""
        for i in range(int(start * 160), int(end * 160)):
            angle = 2 * pi * i / 160
            x, y = width * cos(angle), height * sin(angle)
            x, y = x * cos(tilt) - y * sin(tilt), x * sin(tilt) + y * cos(tilt)
            self.dot(int(cx + x + 0.5), int(cy + y + 0.5), chars[i * len(chars) // 160 % len(chars)])
        return self


# ---------------------------------------------------------------------------------------------------- bioware, ZPM to UEV
# DNA in an ampoule, a rack of them, a living neuron in a flask, a huge strand without any glass

BIOWARE = {"1": "0b4a34", "2": "12684a", "3": "1a8e62", "4": "28b87c", "5": "5ee0a0", "6": "c8ffe0", "x": "14382c",
           "P": "d07890", "Q": "8e3e5c", "V": "6fae9a", "W": "dcfff2", "v": "3f7a68",
           "a": "e06a7c", "b": "b03048", "c": "862036", "e": "4a0a1c"}

HELIX = ["5PPQQ3", ".5..3.", "..53..", "..35..", ".3..5.", "3QQPP5", ".3..5.", "..35..", "..53..", ".5..3."]

AMPOULE = """
......kkkk......
.....kSszzk.....
.....kszzZk.....
....VVVVVVVv....
....WxxxxxxV....
....WxxxxxxV....
....WxxxxxxV....
....WxxxxxxV....
....WxxxxxxV....
....WxxxxxxV....
....VxxxxxxV....
....VxxxxxxV....
....VxxxxxxV....
.....vVVVvv.....
................
................
"""

RACK = """
..kk...kk...kk..
.kSzk.kSzk.kSzk.
.VVVV.VVVV.VVVV.
.W..V.W..V.W..V.
eaaaaaaaaaaaaabe
ebbbbbbbbbbbbbce
eeeeeeeeeeeeeeee
.W..V.W..V.W..V.
.W..V.W..V.W..V.
.V..V.V..V.V..V.
.V..V.V..V.V..V.
eaaaaaaaaaaaaabe
ebbbbbbbbbbbbbce
eccccccccccccccc
eeeeeeeeeeeeeeee
................
"""

NEURON = [
    ["5....4.5", ".4..4..4", "..454.4.", ".45PP53.", "..4PQ4..", ".3.43.3.", "5..4...4", "...3...."],
    ["4....3.4", ".5..5..3", "..565.5.", ".56PP64.", "..5PP5..", ".4.54.4.", "4..5...3", "...4...."],
    ["4....4.4", ".4..4..5", "..464.5.", ".56PP54.", "..5PQ5..", ".5.45.4.", "4..5...5", "...5...."],
]


def bioware():
    def ampoule(frame):
        return Canvas(AMPOULE).put([HELIX[(y - frame) % 10] for y in range(8)], 5, 4).pixels

    def rack(frame):
        canvas = Canvas(RACK)
        for vial, left in enumerate((2, 7, 12)):
            for y in (3, 7, 8, 9, 10):
                wave = (y + frame + vial * 2) % 5
                canvas.put([["53", "P4", "35", "4P", "x3"][wave]], left, y)
        return canvas.pixels

    def flask(frame):
        canvas = Canvas().disc(7.5, 6.5, 7.2, "W", "V", "v").disc(7.5, 6.5, 6.2, "x", "x", "x")
        canvas.put(NEURON[frame], 4, 3).put(["W", "W"], 3, 4).put(["W"], 4, 3)
        return canvas.put(["eaaaaaaaabce", "ebbbbbbbbcce", "eeeeeeeeeeee"], 2, 12).pixels

    def strand(frame):
        canvas = Canvas()
        for y in range(1, 14):
            angle = 2 * pi * (y + frame) / 12
            a, b = 7.5 + 5 * cos(angle), 7.5 - 5 * cos(angle)
            if abs(a - b) > 5 and (y + frame) % 2 == 0:
                for x in range(int(min(a, b)), int(max(a, b)) + 1):
                    canvas.dot(x, y, "P" if x < 7.5 else "Q")
            front, back = (a, b) if sin(angle) > 0 else (b, a)
            canvas.put(["232"], int(back - 0.5), y).put(["1564"], int(front - 1), y)
        for y in (0, 13):
            canvas.put(["eaaaaaaaaabe", "ebbbbbbbbbce"], 2, y)
        return canvas.pixels

    return [[ampoule(frame) for frame in range(10)], [rack(frame) for frame in range(5)],
            [flask(frame) for frame in (0, 1, 2)], [strand(frame) for frame in range(12)]], [5, 6, 7, 3]


# ----------------------------------------------------------------------------------------------------- optical, UV to UIV
# a lens, a prism on an optical bench, light between mirrors, a laser tower

OPTICAL = {"1": "5a1c06", "2": "96380a", "3": "d2600e", "4": "ff8a1e", "5": "ffc860", "6": "fff4d0",
           "C": "8a8692", "D": "5a5762", "E": "3c3944", "F": "28262d", "d": "140f16",
           "g": "eef6fa", "h": "b4c8d4", "i": "3c5c7c", "j": "28425c",
           "R": "f04a3c", "Y": "ffd83c", "U": "4cc84a", "B": "3c82f0", "V": "9a50ec"}

LENS = [[".2332.", "246532", "365543", "355443", "234432", ".1221."],
        [".2332.", "256542", "366554", "356553", "245542", ".2332."],
        [".3443.", "366553", "466665", "466654", "356553", ".2442."],
        [".2332.", "256542", "366554", "356553", "245542", ".2332."]]

BENCH = """
................
.......g........
.......gh.......
......gih.....kk
......gjih...kCk
kkkk.gjjih...kDk
kCDEkgjjiih..kDk
kDDEwwjiiiihBkDk
kDEEkgiiiiihVkDk
kkkkgiiiiiiihkEk
.kEkghhhhhhhhkEk
kkkkkkkkkkkkkkkk
kCCCCCCCCCCCCCEk
kEFEFEFEFEFEFEFk
kkkkkkkkkkkkkkkk
................
"""

TOWER = """
.......65.......
.......65.......
......4654......
....kkkkkkkk....
...kCCDDDDEEk...
....kkkkkkkk....
....kD....Ek....
....kC....Ek....
....kD....Ek....
....kD....Ek....
...kkkkkkkkkk...
..kCCCDDDDEEEk..
..kkkkkkkkkkkk..
.kCCDDDDDDDEEEk.
.kDlDDlDDlDDEFk.
.kkkkkkkkkkkkkk.
"""


def optical():
    def lens(frame):
        canvas = Canvas().disc(7.5, 7.5, 7.6, "C", "D", "E").outline("k")
        canvas.disc(7.5, 7.5, 5.2, "5", "3", "2").disc(7.5, 7.5, 4.2, "d", "d", "d")
        return canvas.put(LENS[frame], 5, 5).pixels

    def bench(frame):
        canvas = Canvas(BENCH)
        fan = ["RYUB", "YUBV", "UBVR", "BVRY"][frame]
        canvas.put([fan[0] + fan[0]], 11, 4).put([fan[0] + fan[1]], 11, 5).put([fan[1] * 2], 11, 6)
        return canvas.put([fan[2]], 12, 7).put([fan[3]], 12, 8).pixels

    def mirrors(frame):
        canvas = Canvas().disc(7.5, 7.5, 7.6, "C", "D", "E").outline("k")
        canvas.disc(7.5, 7.5, 5.4, "d", "d", "d")
        # the light runs along a star with five points
        points = [(7.5 + 5 * sin(2 * pi * 2 * i / 5), 7.5 - 5 * cos(2 * pi * 2 * i / 5)) for i in range(6)]
        for i in range(5):
            (x1, y1), (x2, y2) = points[i], points[i + 1]
            char = {0: "6", 1: "4"}.get((frame - i) % 5, "2")
            for step in range(21):
                canvas.dot(int(x1 + (x2 - x1) * step / 20 + 0.5), int(y1 + (y2 - y1) * step / 20 + 0.5), char)
        for i in range(5):
            canvas.dot(int(points[i][0] + 0.5), int(points[i][1] + 0.5), "g")
        return canvas.pixels

    def tower(frame):
        canvas = Canvas(TOWER.replace("l", "4"))
        pulse = ["356653", "245542", "235532", "134431"]
        canvas.put([pulse[(y + frame) % 4] for y in range(4)], 5, 6)
        return canvas.put([["4554", "3663", "4664", "3553"][frame]], 6, 2).pixels

    return [[lens(frame) for frame in range(4)], [bench(frame) for frame in range(4)],
            [mirrors(frame) for frame in range(5)], [tower(frame) for frame in range(4)]], [6, 6, 4, 4]


# -------------------------------------------------------------------------------------------------- nucleonic, UHV to UXV
# an atom, a nucleus in an ion trap, an accelerator ring, a sphere with a glowing pool

NUCLEONIC = {"1": "0e2c62", "2": "1a4c9c", "3": "2c78d0", "4": "58b0f4", "5": "9ce0ff", "6": "ecffff",
             "R": "f0604c", "Q": "b03428", "N": "dfe4f0", "U": "98a2bc",
             "C": "c8ccd8", "D": "969bac", "E": "6a6f82", "F": "474b5c", "Y": "ffd83c", "y": "a8800c"}

NUCLEUS = ["..RN..", ".NRUR.", "RNURQU", "NRQNUQ", ".UNRQ.", "..QU.."]
SMALL_NUCLEUS = [".RN.", "NRUQ", "RNQU", ".QU."]


def nucleonic():
    def atom(frame):
        canvas = Canvas()
        orbits = [(7.4, 2.6, 0), (2.6, 7, 0.5)]
        for width, height, _ in orbits:
            canvas.ring(7.5, 7, width, height, "2")
        canvas.put(NUCLEUS, 5, 4)
        for width, height, shift in orbits:
            place = frame / 8 + shift
            for char, behind in (("3", 0.16), ("4", 0.1), ("6", 0.04)):
                canvas.ring(7.5, 7, width, height, char, place + 1 - behind, place + 1.02 - behind)
        return canvas.pixels

    def trap(frame):
        canvas = Canvas("""
.kkkkkkkkkkkkkk.
.kCCCCCCCCCCDEk.
.kkDDDDDDDDDEkk.
.kCkkDDDDDEkkEk.
.kDk.kkkkkk.kEk.
.kDk........kEk.
.kYk........kYk.
.kDk........kEk.
.kDk........kEk.
.kYk........kYk.
.kDk.kkkkkk.kEk.
.kDkkCDDDDEkkEk.
.kkCCDDDDDDEEkk.
.kCDDDDDDDDEEEk.
.kkkkkkkkkkkkkk.
................
""")
        jump = [0, 0, 1, 1][frame]
        for y in range(5, 10):
            canvas.put([["2..34..2", ".2.43.2.", "..2442..", ".2.34.2."][(y + frame) % 4]], 4, y)
        return canvas.put(SMALL_NUCLEUS, 6, 5 + jump).pixels

    def accelerator(frame):
        canvas = Canvas().disc(7.5, 7.5, 8, "C", "D", "E").outline("k")
        canvas.disc(7.5, 7.5, 5.5, "1", "1", "1").disc(7.5, 7.5, 4.1, "C", "D", "E")
        canvas.disc(7.5, 7.5, 3, "1", "1", "1")
        for x, y in ((7, 1), (8, 1), (7, 14), (8, 14), (1, 7), (1, 8), (14, 7), (14, 8)):
            canvas.dot(x, y, "Y")
        for char, behind in (("2", 0.3), ("3", 0.2), ("4", 0.12), ("6", 0.05)):
            place = frame / 8 + 1 - behind
            canvas.ring(7.5, 7.5, 4.9, 4.9, char, place, place + 0.09)
        return canvas.put(SMALL_NUCLEUS, 6, 6).pixels

    def sphere(frame):
        canvas = Canvas().disc(7.5, 7, 7.5, "C", "D", "E").outline("k")
        canvas.disc(7.5, 7, 5.4, "F", "F", "F")
        glow = [("2", "3"), ("3", "3"), ("3", "4"), ("3", "3")][frame]
        canvas.disc(7.5, 7, 4.9, "2", "2", "1").disc(7.5, 7, 4.1, *[glow[0]] * 3).disc(7.5, 7, 3.4, *[glow[1]] * 3)
        canvas.put(NUCLEUS, 5, 4)
        for i in range(8):
            angle = 2 * pi * (i + 0.5) / 8
            canvas.dot(int(8 + 6 * cos(angle)), int(7.5 + 6 * sin(angle)), "Y" if (i + frame) % 2 else "y")
        return canvas.put([".kEk......kEk.", "kkkkk....kkkkk"], 1, 13).pixels

    return [[atom(frame) for frame in range(8)], [trap(frame) for frame in range(4)],
            [accelerator(frame) for frame in range(8)], [sphere(frame) for frame in range(4)]], [3, 4, 2, 6]


# ----------------------------------------------------------------------------------------------------- pulsar, UEV to OpV
# a neutron star in a holder, two of them around each other, a star in a gyroscope, a lighthouse

PULSAR = {"1": "2a1256", "2": "5a2494", "3": "9a3cc4", "4": "e05ae0", "5": "ffa4f0", "6": "ffffff",
          "C": "a67ae0", "D": "6a42a8", "E": "482c7c", "F": "2c1c4e", "e": "160a30"}


def beam(canvas, x, y, direction, length):
    """Two beams from a star of 2x2 pixels with its upper left corner here."""
    step_x, step_y = [(1, -1), (1, 0), (1, 1), (0, 1)][direction]
    for i in range(length, 0, -1):
        char = "6" if i < 2 else "5" if i < 3 else "4" if i < 5 else "3"
        if step_x and step_y:
            canvas.dot(x + 1 + i, y + (0 if step_y < 0 else 1) + i * step_y, char)
            canvas.dot(x - i, y + (1 if step_y < 0 else 0) - i * step_y, char)
        else:
            for side in (0, 1):
                canvas.dot(x + (1 + i if step_x else side), y + (side if step_x else 1 + i), char)
                canvas.dot(x - (i if step_x else -side), y - (-side if step_x else i), char)


def star(canvas, x, y):
    return canvas.put([".33.", "3563", "3663", ".33."], x - 1, y - 1).put(["66", "66"], x, y)


def pulsar():
    def holder(frame):
        canvas = Canvas("""
eeeeee....eeeeee
eCCCDe....eDDDEe
eCDeee....eeeDEe
eCe..........eEe
eDe..........eEe
eee..........eee
................
................
................
................
eee..........eee
eDe..........eEe
eDe..........eEe
eDDeee....eeeEEe
eDDDEe....eEEEEe
eeeeee....eeeeee
""")
        beam(canvas, 7, 7, frame, 5)
        return star(canvas, 7, 7).pixels

    def binary(frame):
        canvas = Canvas().ring(7.5, 7, 7.4, 6.4, "e").ring(7.5, 7, 6.6, 5.6, "EEDDCCCCDE")
        canvas.ring(7.5, 7, 4, 3, "2")
        angle = 2 * pi * frame / 8
        for half in (0, pi):
            for char, behind in (("2", 1.1), ("3", 0.75), ("4", 0.4)):
                canvas.dot(int(8 + 4 * cos(angle + half - behind)), int(7.5 + 3 * sin(angle + half - behind)), char)
            x, y = int(7.5 + 4 * cos(angle + half)), int(7 + 3 * sin(angle + half))
            canvas.put([".44.", "4664", "4664", ".44."], x - 1, y - 1)
        return canvas.pixels

    def gyroscope(frame):
        canvas = Canvas().disc(7.5, 7.5, 7.6, "C", "D", "E").outline("F").disc(7.5, 7.5, 5.6, "e", "e", "e")
        width = [5.4, 4, 1.5, 4][frame]
        height = [1.5, 4, 5.4, 4][frame]
        canvas.ring(7.5, 7.5, width, 5.4, "D", 0.5, 1).ring(7.5, 7.5, 5.4, height, "E", 0.5, 1)
        beam(canvas, 7, 7, 3 if frame % 2 else 0, 4)
        star(canvas, 7, 7)
        return canvas.ring(7.5, 7.5, width, 5.4, "C", 0, 0.5).ring(7.5, 7.5, 5.4, height, "C", 0, 0.5).pixels

    def lighthouse(frame):
        canvas = Canvas("""
......eeee......
.....eCCDEe.....
....eeeeeeee....
................
................
................
....eeeeeeee....
.....eCDDEe.....
.....eCDDEe.....
....eCCDDEEe....
....eCD45DEe....
...eCCD45DEEe...
...eCCDDDDEEe...
..eCCCDDDDEEEe..
..eeeeeeeeeeee..
................
""")
        # seen from the side the beam is long, towards us it only blinds
        length = [7, 4, 0, 4][frame]
        for i in range(length):
            char = "6" if i < 2 else "5" if i < 4 else "4" if i < 6 else "3"
            for y in (3, 4, 5) if i > 3 else (4,):
                canvas.dot(9 + i, y, char if y == 4 else "2")
                canvas.dot(6 - i, y, char if y == 4 else "2")
        glow = ["5665", "6666", "5665"] if frame == 2 else [".45.", "4664", ".44."]
        return canvas.put(glow, 6, 3).put(["E", "D", "E"], 5, 3).put(["E", "E", "E"], 10, 3).pixels

    return [[holder(frame) for frame in range(4)], [binary(frame) for frame in range(8)],
            [gyroscope(frame) for frame in range(4)], [lighthouse(frame) for frame in range(4)]], [3, 3, 5, 4]


# ---------------------------------------------------------------------------------------------------- horizon, UIV to MAX
# a small black hole in a claw, an hourglass around one, one inside a tesseract, a big one with its disk

HORIZON = {"0": "000000", "1": "3a1a08", "2": "7c3c10", "3": "c06c1c", "4": "f09c38", "5": "ffd08a", "6": "fffbec",
           "C": "f4d078", "D": "c8963c", "E": "8a6020", "F": "4e3612", "e": "1a120a", "o": "07060c", "t": "6a6488", "g": "b8b4cc"}


def disk(canvas, y, left, right, frame, frames, height=1):
    """The glowing disk in front of the hole, with a hot spot that runs around."""
    width = right - left + 1
    for x in range(left, right + 1):
        edge = min(x - left, right - x)
        char = "2" if edge == 0 else "3" if edge == 1 else "4" if edge < 4 else "5"
        canvas.dot(x, y, char)
        if height > 1 and edge > 1:
            canvas.dot(x, y + 1, "3" if edge < 4 else "4")
    spot = left + 1 + frame * (width - 2) // frames
    canvas.dot(spot, y, "6")
    canvas.dot(spot + 1, y, "6")


def horizon():
    def claw(frame):
        canvas = Canvas("""
....eeeeeeee....
...eCCDDDDEEe...
...eeeCDDEeee...
....e.eeee.e....
................
................
................
................
................
................
................
....e.eeee.e....
...eeeCDDEeee...
...eCDDDDEEEe...
....eeeeeeee....
................
""")
        canvas.disc(7.5, 7, 3.9, "4", "3", "2").disc(7.5, 7, 3, "0", "0", "0")
        disk(canvas, 7, 1, 14, frame, 8)
        return canvas.pixels

    def hourglass(frame):
        # time almost stands still at the edge of a black hole
        canvas = Canvas("""
..eeeeeeeeeeee..
..eCCCDDDDDEEe..
..eeeeeeeeeeee..
...g445444543g..
...g.3454443g...
....g.34443g....
.....gg33gg.....
.....g0000g.....
.....g0000g.....
.....gg33gg.....
....g..3...g....
...g...3....g...
...g.334433..g..
..eeeeeeeeeeee..
..eCDDDDDDEEEe..
..eeeeeeeeeeee..
""")
        canvas.put([["0440", "0000"], ["4004", "0000"], ["0000", "4004"], ["0000", "0440"]][frame], 6, 7)
        for y in (10, 11):
            canvas.dot(7, y, "5" if (y - frame) % 2 else "2")
        return canvas.pixels

    def tesseract(frame):
        canvas = Canvas()
        canvas.put(["o" * 14] * 14, 1, 1)
        near, far = (1, 14), [(4, 11), (4, 11), (5, 10), (4, 11)][frame]
        for corner_x, inner_x in zip(near, far):
            for corner_y, inner_y in zip(near, far):
                for step in range(8):
                    x = corner_x + (inner_x - corner_x) * step / 7
                    y = corner_y + (inner_y - corner_y) * step / 7
                    canvas.dot(int(x + 0.5), int(y + 0.5), "E")
        for (a, b), chars in ((far, "DE"), (near, "CD")):
            for i in range(a, b + 1):
                canvas.dot(i, a, chars[0])
                canvas.dot(a, i, chars[0])
                canvas.dot(i, b, chars[1])
                canvas.dot(b, i, chars[1])
        for corner in ((1, 1), (14, 1), (1, 14), (14, 14)):
            canvas.dot(*corner, "6")
        canvas.disc(7.5, 7.5, 2.4, "5", "4", "3").disc(7.5, 7.5, 1.5, "0", "0", "0")
        return canvas.pixels

    def gargantua(frame):
        canvas = Canvas().disc(7.5, 6.5, 6.6, "o", "o", "o")
        # the light from behind the hole is bent around it
        canvas.disc(7.5, 6.5, 5.9, "3", "2", "1").disc(7.5, 6.5, 5.1, "5", "4", "3").disc(7.5, 6.5, 4.1, "0", "0", "0")
        disk(canvas, 7, 0, 15, frame, 8, 2)
        for i, (x, y) in enumerate(((1, 1), (14, 2), (2, 13), (6, 15), (13, 0))):
            canvas.dot(x, y, "6" if (i + frame) % 4 == 0 else "t")
        return canvas.pixels

    return [[claw(frame) for frame in range(8)], [hourglass(frame) for frame in range(4)],
            [tesseract(frame) for frame in range(4)], [gargantua(frame) for frame in range(8)]], [2, 3, 6, 2]


# ------------------------------------------------------------------------------------------------------------ Planck, PlV
# the mesh that space itself consists of at the Planck length, its knots change their color

MESH = [
    "......uAAv......",
    ".....u.uv.v.....",
    "....B..uv..C....",
    "...u.u.uv.v.v...",
    "..u...uGGv...v..",
    "..DwwwGIIGxxxE..",
    "..DwwwGIIGxxxE..",
    "..w...yGGz...x..",
    "...w.y.yz.z.x...",
    "....F..yz..H....",
    ".....y.yz.z.....",
    "......yJJz......",
]


def planck(count=12):
    def shade(hue, saturation, value):
        return "".join(f"{round(channel * 255):02x}" for channel in hsv_to_rgb(hue % 1, saturation, value))

    canvas = Canvas().disc(7.5, 7.5, 8, "g", "g", "h").outline("k").disc(7.5, 7.5, 6.2, "o", "o", "o").put(MESH, 0, 2)

    colors, marks = [], []
    for frame in range(count):
        # the colors run around the mesh
        turn = frame / count
        palette = {"g": "e8e6f0", "h": "a8a4b8", "o": "08060e", "I": "ffffff", "G": shade(turn, 0.25, 1)}
        for place, char in enumerate("ACEHJFDB"):
            palette[char] = shade(turn + place / 8, 0.35, 1)
        for place, char in ((1, "v"), (3, "x"), (4, "z"), (5, "y"), (6, "w"), (7, "u")):
            palette[char] = shade(turn + place / 8, 0.6, 0.72)
        colors.append(palette)
        marks.append(("f4f0e4", shade(turn, 0.55, 0.98), shade(turn + 0.2, 0.3, 1)))
    return [canvas.pixels] * count, colors, marks


# name, tiers of the four steps, colors, drawings
LINES = [
    ("bioware", ("ZPM", "UV", "UHV", "UEV"), BIOWARE, bioware),
    ("optical", ("UV", "UHV", "UEV", "UIV"), OPTICAL, optical),
    ("nucleonic", ("UHV", "UEV", "UIV", "UXV"), NUCLEONIC, nucleonic),
    ("pulsar", ("UEV", "UIV", "UXV", "OpV"), PULSAR, pulsar),
    ("horizon", ("UIV", "UXV", "OpV", "MAX"), HORIZON, horizon),
]


def all_circuits():
    for line, tiers, colors, draw in LINES:
        steps, speeds = draw()
        for suffix, tier, frames, speed in zip(SUFFIXES, tiers, steps, speeds):
            yield f"{line}_processor{suffix}", tier, colors, frames, speed
