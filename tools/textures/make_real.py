"""Real components and ores from ULV to UV: three of each for every tier. Needs Pillow.

    python tools/textures/make_real.py               writes the textures into the mod
    python tools/textures/make_real.py <sheet.png>   only draws everything from ULV to UV on one sheet

Every part is a real thing that belongs to what the player does on its tier: fuses and a knife switch while the
current is short, relays and a thermocouple when machines take over the work, a catalyst and a bag filter when the
fumes have to go somewhere, membranes and anodes for chlorine, rods and pellets for the reactor and so on. The ores
are real minerals in their real colours, in the rock where they are found: stone near the top, deepslate deeper,
basalt of volcanoes, peridotite of the mantle, the stone of a meteorite.

The style is the one of the mod: dark outline, light from the upper left, few colours.
"""
import sys
import textwrap
from math import atan2, cos, hypot, pi, sin

from PIL import Image, ImageDraw, ImageFont

import make_endgame as E
import make_tiers as M
from make_planck import rgb, save_animated

TAU = 2 * pi
OUT = rgb("1e1c24")


def pal(*values):
    return [rgb(v) for v in values]


STEEL = pal("eeeef2", "c4c4cc", "9a9aa6", "6e6e7c", "46464f")
COPPER = pal("ffd2a0", "e7a052", "b8702e", "7e4618", "4c2a0c")
BRASS = pal("fff4b8", "ecc860", "bc962e", "86661a", "54400c")
PORCELAIN = pal("ffffff", "eceae4", "cfcbc2", "a29e96", "74706a")
BAKELITE = pal("6e5c4c", "4a3c30", "33291f", "231c15", "15100c")
GLASS = pal("ffffff", "e4eef2", "c8d8e0", "a0b4c0", "7890a0")
WHITE = (255, 255, 255)


def mix(a, b, part):
    return tuple(int(round(a[i] + (b[i] - a[i]) * part)) for i in range(3))


class Canvas:
    """Fills first, then outline() puts the dark edge around everything, then the details on top."""

    def __init__(self):
        self.image = Image.new("RGBA", (16, 16))

    def px(self, x, y, color):
        x, y = int(round(x)), int(round(y))
        if 0 <= x < 16 and 0 <= y < 16 and color is not None:
            self.image.putpixel((x, y), tuple(color[:3]) + (255,))

    def get(self, x, y):
        if 0 <= x < 16 and 0 <= y < 16:
            pixel = self.image.getpixel((x, y))
            return pixel[:3] if pixel[3] else None
        return None

    def rect(self, x0, y0, x1, y1, colors):
        """Lit from the upper left: light top and left edge, dark bottom and right edge."""
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                if y == y0 or x == x0:
                    value = colors[0] if y == y0 and x == x0 else colors[1]
                elif y == y1 or x == x1:
                    value = colors[3]
                else:
                    value = colors[2]
                self.px(x, y, value)
        return self

    def column(self, x0, y0, x1, y1, colors):
        """An upright cylinder: light on the left, dark on the right."""
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                part = (x - x0) / max(1, x1 - x0)
                self.px(x, y, colors[0] if part < 0.18 else colors[1] if part < 0.45 else colors[2]
                        if part < 0.78 else colors[3])
        return self

    def disc(self, cx, cy, radius, colors, hole=0.0, hole_color=None):
        for y in range(16):
            for x in range(16):
                dx, dy = x - cx, y - cy
                far = hypot(dx, dy)
                if far <= radius:
                    if far < hole:
                        self.px(x, y, hole_color)
                        continue
                    side = (dx + dy) / max(radius, 0.1)
                    self.px(x, y, colors[0] if side < -0.8 else colors[1] if side < -0.1 else colors[2]
                            if side < 0.6 else colors[3])
        return self

    def rod(self, x0, y0, x1, y1, radius, bands, radius_of=None):
        """A round bar from one point to another, lit on its upper left side.
        bands: [(from, to, palette)] along the bar, from 0 to 1."""
        length = hypot(x1 - x0, y1 - y0)
        ux, uy = (x1 - x0) / length, (y1 - y0) / length
        for y in range(16):
            for x in range(16):
                along = ((x - x0) * ux + (y - y0) * uy) / length
                if along < -0.05 or along > 1.05:
                    continue
                t = min(1.0, max(0.0, along))
                across = (x - x0) * -uy + (y - y0) * ux  # negative is the upper left side for bars going up right
                r = radius_of(t) if radius_of else radius
                if abs(across) > r or hypot(x - (x0 + ux * t * length), y - (y0 + uy * t * length)) > r + 0.01:
                    continue
                colors = next(p for a, b, p in bands if a <= t <= b)
                side = across / max(r, 0.1)
                if (uy > 0) == (ux > 0):
                    side = -side
                self.px(x, y, colors[0] if side < -0.55 else colors[1] if side < -0.05 else colors[2]
                        if side < 0.5 else colors[3])
        return self

    def line(self, x0, y0, x1, y1, color):
        steps = int(max(abs(x1 - x0), abs(y1 - y0)) * 2) + 1
        for i in range(steps + 1):
            t = i / steps
            self.px(x0 + (x1 - x0) * t, y0 + (y1 - y0) * t, color)
        return self

    def outline(self, color=OUT):
        filled = {(x, y) for y in range(16) for x in range(16) if self.get(x, y)}
        for y in range(16):
            for x in range(16):
                if (x, y) not in filled and any((x + dx, y + dy) in filled
                                                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                    self.px(x, y, color)
        return self


# ----------------------------------------------------------------------------------------------------------- ULV parts

SLATE = pal("90a098", "6c7c74", "56645c", "3e4a44", "28302c")


def knife_switch(frame):
    """A knife switch on a slab of slate: a copper blade, open, with a black handle."""
    c = Canvas()
    c.rect(1, 11, 14, 14, SLATE)
    c.rect(2, 8, 4, 10, BRASS)
    c.rect(11, 8, 13, 10, BRASS)
    for k in range(8):
        c.px(4 + k, 8 - k, COPPER[1])
        c.px(5 + k, 8 - k, COPPER[3])
    c.disc(12.6, 2.4, 1.7, BAKELITE)
    c.outline()
    c.px(12, 9, OUT)  # the slot of the contact jaw
    c.px(12, 8, OUT)
    c.px(3, 9, BRASS[4])  # the hinge pin
    c.px(2, 13, STEEL[1])
    c.px(13, 13, STEEL[1])
    c.px(12, 2, BAKELITE[0])
    return c.image


def cartridge_fuse(frame):
    """A porcelain fuse cartridge with brass caps; a little red window shows that it is whole."""
    c = Canvas()
    c.rod(3, 12, 12, 3, 2.6, [(0, 0.24, BRASS), (0.24, 0.76, PORCELAIN), (0.76, 1, BRASS)])
    c.outline()
    c.px(8, 7, rgb("c83c2c"))
    c.px(7, 8, rgb("8c2018"))
    for x, y in ((5, 9), (10, 4)):  # where the caps meet the porcelain
        c.px(x, y, BRASS[3])
    return c.image


def filament_lamp(frame):
    """An early lamp: a glass bulb on a screw base, a loop of carbon glows orange inside."""
    c = Canvas()
    glow = [0.85, 1.0, 0.9, 0.95][frame]
    for y in range(16):
        for x in range(16):
            dx, dy = x - 7.5, y - 6.2
            if hypot(dx, dy) <= 5.4:
                side = (dx + dy) / 5.4
                c.px(x, y, GLASS[1] if side < -0.6 else GLASS[2] if side < 0.4 else GLASS[3])
    c.rect(5, 11, 10, 13, BRASS)
    c.outline()
    for x in range(5, 11):  # the thread of the screw base
        c.px(x, 12, BRASS[3])
    c.px(7, 14, BAKELITE[2])
    c.px(8, 14, BAKELITE[2])
    c.px(7, 15, OUT)
    c.px(8, 15, OUT)
    hot = mix(rgb("e86c10"), rgb("fff0b0"), glow - 0.4)
    warm = mix(GLASS[2], rgb("ffd27c"), 0.55 * glow)
    loop = [(6, 10), (6, 9), (6, 8), (6, 7), (6, 6), (6, 5), (7, 4), (8, 4), (9, 5), (9, 6), (9, 7), (9, 8), (9, 9),
            (9, 10)]
    for x, y in loop:
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            if c.get(x + dx, y + dy) in (GLASS[1], GLASS[2], GLASS[3]) and (x + dx, y + dy) not in loop:
                c.px(x + dx, y + dy, warm)
    for x, y in loop:
        c.px(x, y, hot)
    c.px(4, 3, WHITE)
    c.px(4, 4, GLASS[0])
    return c.image


# ------------------------------------------------------------------------------------------------------------ LV parts

def relay(frame):
    """An electromagnetic relay: a copper coil on a black base pulls a steel armature, brass springs carry the
    contacts. It clicks: the armature goes down and the contacts close."""
    c = Canvas()
    closed = frame % 2 == 1
    c.rect(1, 12, 14, 14, BAKELITE)
    c.column(3, 5, 8, 11, COPPER)
    c.rect(3, 4, 8, 4, STEEL)
    c.rect(2, 3 if closed else 2, 11, 3 if closed else 2, STEEL)
    c.rect(11, 4, 11, 11, BRASS)
    c.rect(13, 6, 13, 11, BRASS)
    c.outline()
    for y in range(6, 11, 2):  # the windings
        for x in range(4, 8):
            c.px(x, y, COPPER[3])
    c.px(12, 5 if closed else 6, STEEL[0])
    c.px(12, 6 if closed else 7, STEEL[0] if closed else None)
    c.px(2, 13, BRASS[1])
    c.px(13, 13, BRASS[1])
    return c.image


CHROMEL = pal("fff4d0", "e0d090", "b4a464", "807444", "504828")
ALUMEL = pal("e4eae8", "b0bab6", "86908c", "5c6662", "3a4240")
ALUMINIUM = pal("f4f6fa", "d4d8e0", "b0b6c2", "848c9a", "5a6070")


def thermocouple(frame):
    """A thermocouple: a yellow plug of type K, its cable, and at the end two bare wires of chromel and alumel
    welded into a bead: the hot junction."""
    c = Canvas()
    c.rect(5, 1, 10, 6, TYPE_K)
    for x in (11, 12, 13):  # the two flat pins
        c.px(x, 2, STEEL[1])
        c.px(x, 5, STEEL[2])
    cable = [(7, 7), (7, 8), (6, 9), (5, 10), (5, 11), (6, 12), (7, 12), (8, 12)]
    for x, y in cable:
        c.px(x, y, TYPE_K[1])
    c.px(10, 13, STEEL[1])
    c.outline()
    for x, y in cable[1::2]:
        c.px(x, y, TYPE_K[2])
    c.px(9, 12, rgb("c83c30"))  # the two bare wires and the bead where they meet
    c.px(9, 13, CHROMEL[1])
    c.px(10, 12, ALUMEL[1])
    c.px(10, 13, WHITE)
    c.px(7, 3, TYPE_K[3])
    c.px(8, 3, TYPE_K[3])
    c.px(7, 4, TYPE_K[2])
    return c.image


TYPE_K = pal("fff4a0", "f0d040", "c8a418", "8c700c", "584404")


MERCURY = pal("ffffff", "d8dce4", "a8aeba", "6c7280", "3c404a")


def mercury_switch(frame):
    """A mercury tilt switch: a glass capsule with two wires; the drop of mercury rolls over them and closes it."""
    c = Canvas()
    c.rod(4, 10, 12, 4, 2.4, [(0, 1, GLASS)])
    c.outline()
    for y in range(11, 15):  # two straight leads out of the glass
        c.px(3, y, COPPER[1])
        c.px(5, y + 1 if y < 14 else 14, COPPER[2])
    c.px(5, 11, COPPER[2])
    c.px(5, 9, STEEL[3])
    c.px(6, 10, STEEL[3])
    for x, y, value in ((5, 8, MERCURY[1]), (6, 8, MERCURY[0]), (6, 9, MERCURY[2]), (7, 9, MERCURY[3]),
                        (5, 9, MERCURY[2])):
        c.px(x, y, value)
    c.px(10, 4, WHITE)
    return c.image


# ------------------------------------------------------------------------------------------------------------ MV parts

VANADIA = pal("ffe48c", "f0b848", "c8862a", "8c5416", "54300a")


def catalyst(frame):
    """Rings of the catalyst for sulfuric acid: vanadium pentoxide on silica, yellow and orange."""
    c = Canvas()
    for cx, cy in ((10.5, 4.5), (4.5, 5.5), (10, 10.5), (5, 11)):
        c.disc(cx, cy, 3.1, VANADIA, 1.05, VANADIA[4])
    c.outline()
    return c.image


FELT = pal("fbf4e0", "e4d8b8", "c8b894", "9a8a68", "6a5c44")


def bag_filter(frame):
    """A bag filter: a long felt sleeve on a steel collar, the dust it caught at the bottom."""
    c = Canvas()
    c.rect(3, 1, 12, 2, STEEL)
    c.column(4, 3, 11, 13, FELT)
    c.outline()
    for y in range(4, 13):
        c.px(6, y, FELT[2])
        c.px(9, y, FELT[3])
    for x, y in ((5, 12), (7, 12), (8, 11), (10, 12), (6, 13), (9, 13), (4, 11), (11, 12)):
        c.px(x, y, rgb("8a8476"))
    c.px(4, 14, None)
    c.px(11, 14, None)
    return c.image


def gas_sensor(frame):
    """An electrochemical gas sensor: a can with a mesh on top and pins below. A small light says it smells gas."""
    c = Canvas()
    c.column(3, 4, 12, 11, STEEL)
    c.rect(5, 12, 5, 13, BRASS)
    c.rect(8, 12, 8, 13, BRASS)
    c.rect(10, 12, 10, 13, BRASS)
    c.outline()
    for x in range(3, 13):
        c.px(x, 4, OUT if x % 2 else STEEL[3])
        c.px(x, 5, STEEL[3] if x % 2 else OUT)
    for x in range(3, 13):
        c.px(x, 8, rgb("3c64a0") if x < 11 else rgb("243c64"))
    c.px(4, 8, rgb("6c94d0"))
    c.px(10, 10, rgb("78e060") if frame % 2 else rgb("2c5c24"))
    return c.image


# ------------------------------------------------------------------------------------------------------------ HV parts

NAFION = pal("fff8d8", "f4e4a8", "dcc47c", "b09c58", "7c6c38")


def membrane(frame):
    """An ion-exchange membrane for chlorine and lye: a thin pale sheet in a frame, its corner is peeling off."""
    c = Canvas()
    c.rect(1, 1, 14, 14, pal("a8b0bc", "8a92a0", "6c7482", "4e5462"))
    c.rect(3, 3, 12, 12, NAFION)
    c.outline()
    for k in range(4):  # the corner that lifts
        for j in range(4 - k):
            c.px(9 + k + j, 12 - j, NAFION[0] if j == 0 else NAFION[1])
    c.px(12, 12, pal("6c7482")[0])
    for x, y in ((5, 5), (8, 6), (6, 9)):
        c.px(x, y, NAFION[1])
    return c.image


RUTHENIUM = pal("6c6878", "4a4656", "343040", "242030", "16121e")
TITANIUM = pal("eceef6", "c8ccdc", "a0a6ba", "767c92", "4e5468")


def anode(frame):
    """A dimensionally stable anode: a mesh of titanium with a black coat of ruthenium oxide, on a conductor bar."""
    c = Canvas()
    c.rect(1, 1, 14, 3, TITANIUM)
    for y in range(4, 15):
        for x in range(2, 14):
            on = (x + y) % 4 == 0 or (x - y) % 4 == 0
            c.px(x, y, RUTHENIUM[1] if on and (x + y) % 8 < 4 else RUTHENIUM[2] if on else RUTHENIUM[4])
    c.outline()
    c.px(4, 2, TITANIUM[3])
    c.px(11, 2, TITANIUM[3])
    return c.image


CLAY = pal("fff2dc", "ecd8b4", "cfb48c", "a08460", "6c5438")


def raschig(frame):
    """Raschig rings: short ceramic tubes poured into a column, the gas and the liquid meet on them."""
    c = Canvas()
    for left, top in ((1, 7), (8, 8)):
        c.column(left, top + 2, left + 6, top + 6, CLAY)
        for x in range(left, left + 7):
            for y in (top, top + 1, top + 2):
                if hypot((x - left - 3) / 3.4, (y - top - 1) / 1.6) <= 1:
                    c.px(x, y, CLAY[1])
    c.disc(7.5, 4.6, 3.6, CLAY, 1.3, CLAY[4])
    c.outline()
    for left, top in ((1, 7), (8, 8)):
        c.px(left + 3, top + 1, CLAY[4])
        c.px(left + 2, top + 1, CLAY[3])
        c.px(left + 4, top + 1, CLAY[4])
    return c.image


# ------------------------------------------------------------------------------------------------------------ EV parts

BORON = pal("60606c", "44444e", "30303a", "202028", "121218")


def absorber_rod(frame):
    """An absorber rod: a steel tube with boron carbide inside, seen through a cut; the gripper head on top."""
    c = Canvas()
    c.rod(2, 13, 12, 3, 1.6, [(0, 0.3, STEEL), (0.3, 0.75, BORON), (0.75, 1, STEEL)])
    c.disc(12.8, 2.2, 1.8, STEEL)
    c.outline()
    for x, y in ((5, 10), (7, 8), (9, 6)):  # the edges of the cut
        c.px(x, y, STEEL[3])
    c.px(12, 2, STEEL[3])
    return c.image


URANIA = pal("6e6a70", "504c54", "3a363e", "28242c", "18161c")


def fuel_pellet(frame):
    """Pellets of uranium dioxide: small black ceramic cylinders, sintered."""
    c = Canvas()
    for left, top in ((1, 6), (8, 3), (6, 9)):
        c.column(left, top + 2, left + 6, top + 6, URANIA)
        for x in range(left, left + 7):
            for y in (top, top + 1, top + 2):
                if hypot((x - left - 3) / 3.4, (y - top - 1) / 1.6) <= 1:
                    c.px(x, y, URANIA[0] if y == top else URANIA[1])
    c.outline()
    for left, top in ((1, 6), (8, 3)):
        c.px(left + 2, top + 1, rgb("8a8590"))
    return c.image


def ion_chamber(frame):
    """An ionization chamber: a steel cylinder with a thin window on top and a cable below, marked as dangerous."""
    c = Canvas()
    c.column(4, 2, 11, 11, STEEL)
    c.rect(6, 12, 9, 13, BRASS)
    c.outline()
    for x in range(5, 11):
        c.px(x, 2, rgb("d0b060") if x < 9 else rgb("a08440"))
    for y in (6, 7, 8):
        for x in range(4, 12):
            c.px(x, y, rgb("f0cc30") if x < 10 else rgb("c09c18"))
    c.px(7, 7, OUT)
    c.px(8, 7, OUT)
    for x in range(10, 15):
        c.px(x, 13, BAKELITE[3])
    c.px(14, 14, BAKELITE[3])
    return c.image


# ------------------------------------------------------------------------------------------------------------ IV parts

SUBSTRATE = pal("6aa06c", "4c8450", "3a6c3e", "2a522e", "1c3a20")


def fpga(frame):
    """An FPGA: a grid of logic blocks on the die, any of them can be made into anything. One gets rewritten."""
    c = Canvas()
    c.rect(1, 1, 14, 14, SUBSTRATE)
    c.rect(3, 3, 12, 12, pal("4c5466", "343a48", "262b36", "1a1e26"))
    c.outline()
    cells = [(x, y) for y in (4, 6, 8, 10) for x in (4, 6, 8, 10)]
    lit = cells[(frame * 5) % 16]
    for x, y in cells:
        color = rgb("e0f0ff") if (x, y) == lit else rgb("7c90b4")
        c.px(x, y, color)
        c.px(x + 1, y, rgb("50607c"))
        c.px(x, y + 1, rgb("3c4860"))
    for i in range(2, 14, 2):
        for x, y in ((i, 1), (1, i), (14, i), (i, 14)):
            c.px(x, y, BRASS[1] if x < 8 and y < 8 else BRASS[2])
    return c.image


def encoder(frame):
    """An optical encoder: a glass disc with slots on a steel hub; a read head counts them as it turns."""
    c = Canvas()
    for y in range(16):
        for x in range(16):
            dx, dy = x - 7, y - 8
            far = hypot(dx, dy)
            if far <= 6.4:
                if far >= 4.3:
                    slot = int((atan2(dy, dx) + pi) / TAU * 16 + frame * 0.5) % 2
                    c.px(x, y, rgb("d8e4ec") if slot else rgb("3c4656"))
                else:
                    side = (dx + dy) / 4.3
                    c.px(x, y, STEEL[1] if side < -0.3 else STEEL[2] if side < 0.4 else STEEL[3])
    c.rect(11, 1, 14, 6, BAKELITE)
    c.outline()
    c.disc(7, 8, 1.4, STEEL[1:5])
    c.px(7, 8, OUT)
    c.px(12, 5, rgb("ff5040"))
    return c.image


def harmonic_drive(frame):
    """A harmonic drive: an elliptic wave generator bends a thin flexspline inside a toothed ring. It turns slowly."""
    c = Canvas()
    angle = frame / 8 * pi
    for y in range(16):
        for x in range(16):
            dx, dy = x - 7.5, y - 7.5
            far = hypot(dx, dy)
            if far > 7.2:
                continue
            u = dx * cos(angle) + dy * sin(angle)
            v = -dx * sin(angle) + dy * cos(angle)
            e = hypot(u / 5.1, v / 4.0)
            side = (dx + dy) / max(far, 0.1)
            if far >= 5.6:
                c.px(x, y, STEEL[1] if side < -0.4 else STEEL[2] if side < 0.5 else STEEL[3])
            elif e >= 0.86 and e <= 1.08:
                c.px(x, y, rgb("e4e6ee") if side < 0 else STEEL[1])
            elif e < 0.86:
                if far < 1.4:
                    c.px(x, y, OUT)
                elif e > 0.68:
                    c.px(x, y, rgb("2c2c34") if int((atan2(v, u) + pi) * 3) % 2 else rgb("8c8c98"))
                else:
                    c.px(x, y, STEEL[2] if side < 0 else STEEL[3])
            else:
                teeth = int((atan2(dy, dx) + pi) / TAU * 20) % 2
                c.px(x, y, STEEL[2] if teeth else rgb("26262c"))
    c.outline()
    return c.image


# ----------------------------------------------------------------------------------------------------------- LuV parts

SLEEVE = pal("8ca8e8", "5c7cd0", "3c5cb0", "28408a", "182a5c")


def supercapacitor(frame):
    """A supercapacitor: a big can in a blue sleeve with two thick terminals on top."""
    c = Canvas()
    c.column(3, 4, 12, 14, SLEEVE)
    c.column(3, 3, 12, 4, ALUMINIUM)
    c.rect(4, 1, 5, 2, STEEL)
    c.rect(10, 1, 11, 2, STEEL)
    c.outline()
    for y in range(6, 14):
        c.px(10, y, rgb("c8d4f0"))
    c.px(10, 8, SLEEVE[2])
    c.px(10, 11, SLEEVE[2])
    return c.image


def ignitron(frame):
    """An ignitron: a steel tank with a pool of mercury, a copper pipe of water around it, a porcelain bushing on
    top. Thousands of amperes go through it in one flash."""
    c = Canvas()
    flash = frame == 1
    c.column(4, 4, 11, 14, STEEL)
    c.column(6, 1, 9, 3, PORCELAIN)
    c.outline()
    for y in (5, 8, 11):
        for x in range(4, 12):
            c.px(x, y + (1 if x > 7 else 0), COPPER[1] if x < 7 else COPPER[2] if x < 10 else COPPER[3])
    c.px(6, 2, PORCELAIN[3])
    c.px(9, 2, PORCELAIN[3])
    for x in range(6, 10):  # a sight glass on the mercury
        c.px(x, 13, rgb("f0f8ff") if flash else MERCURY[2])
    c.px(7, 12, rgb("b0d8ff") if flash else STEEL[2])
    c.px(8, 12, rgb("ffffff") if flash else STEEL[2])
    return c.image


TUNGSTEN = pal("d8d4cc", "b0aca4", "8c8880", "66625c", "403e3a")


def divertor_tile(frame):
    """Tungsten monoblocks of a divertor with a copper pipe of water through them. The top faces the plasma."""
    c = Canvas()
    for left in (1, 8):
        for top in (1, 8):
            c.rect(left, top, left + 6, top + 6, TUNGSTEN)
    for left in (1, 8):
        for top in (1, 8):
            c.disc(left + 3, top + 3, 1.9, COPPER, 0.9, rgb("24305c"))
    c.outline()
    heat = 0.35 + 0.25 * sin(TAU * frame / 4)
    for x in list(range(1, 8)) + list(range(8, 15)):
        c.px(x, 1, mix(TUNGSTEN[0], rgb("ff9c40"), heat + 0.2))
        c.px(x, 2, mix(TUNGSTEN[1], rgb("ff7c20"), heat))
    for i in range(16):
        c.px(7, i, OUT) if c.get(7, i) else None
        c.px(i, 7, OUT) if c.get(i, 7) else None
    return c.image


# ----------------------------------------------------------------------------------------------------------- ZPM parts

NIOBIUM = pal("eeeaf8", "ccc6e0", "a49cc0", "787094", "4e4866")


def srf_cavity(frame):
    """A superconducting cavity of niobium: a chain of round cells that holds the field speeding the particles."""
    c = Canvas()

    def radius(t):
        if t < 0.12 or t > 0.88:
            return 1.1
        return 1.5 + 1.5 * sin(pi * 3 * (t - 0.12) / 0.76) ** 2

    c.rod(2, 13, 13, 2, 3, [(0, 0.1, STEEL), (0.1, 0.9, NIOBIUM), (0.9, 1, STEEL)], radius)
    c.outline()
    return c.image


def squid(frame):
    """A SQUID: a superconducting ring with two weak links on a chip. It feels the smallest magnetic field."""
    c = Canvas()
    c.rect(1, 1, 14, 14, pal("5c6070", "44485a", "343846", "262834"))
    c.outline()
    for y in range(16):
        for x in range(16):
            far = hypot(x - 7.5, y - 7.5)
            if 3.4 <= far <= 4.6 and abs(y - 7.5) > 0.6:
                c.px(x, y, NIOBIUM[1] if y < 8 else NIOBIUM[2])
    flash = frame % 2
    for x in (3, 12):
        c.px(x, 7, rgb("fff4a0") if flash else rgb("c8a040"))
        c.px(x, 8, rgb("fff4a0") if flash else rgb("c8a040"))
    for x, y in ((7, 1), (8, 1), (7, 2), (8, 2), (7, 13), (8, 13), (7, 14), (8, 14)):
        c.px(x, y, BRASS[1] if y < 8 else BRASS[2])
    for y in (3, 12):
        c.px(7, y, NIOBIUM[2])
        c.px(8, y, NIOBIUM[2])
    return c.image


def photomultiplier(frame):
    """A photomultiplier: light hits the cathode on top, the electrons multiply down a staircase of dynodes."""
    c = Canvas()
    c.column(4, 1, 11, 12, GLASS)
    c.rect(4, 13, 11, 14, BAKELITE)
    c.outline()
    for x in range(5, 11):
        c.px(x, 2, rgb("b08050") if x < 9 else rgb("8a5c34"))
    for i, y in enumerate((4, 6, 8, 10)):
        x = 5 if i % 2 == 0 else 8
        c.px(x, y, STEEL[2])
        c.px(x + 1, y + (1 if i % 2 == 0 else -0), STEEL[3])
        c.px(x + 2, y + (1 if i % 2 == 0 else 1), STEEL[3])
    step = frame % 4
    spot = [(6, 3), (6, 5), (9, 7), (6, 9)][step]
    c.px(*spot, rgb("a0e0ff"))
    for x in (5, 7, 8, 10):
        c.px(x, 15, STEEL[2])
    return c.image


# ------------------------------------------------------------------------------------------------------------ UV parts

def snspd(frame):
    """A superconducting single-photon detector: a meander of nanowire on a chip, light comes by the fibre on top."""
    c = Canvas()
    c.rect(1, 4, 14, 14, pal("5c6070", "44485a", "343846", "262834"))
    c.rect(7, 1, 8, 3, pal("fff0a0", "f0c840", "c89c20", "8c6810"))
    c.outline()
    rows = (6, 8, 10, 12)
    hit = frame % 4
    for i, y in enumerate(rows):
        color = rgb("ffffff") if i == hit else NIOBIUM[1]
        for x in range(4, 12):
            c.px(x, y, color)
        end = 11 if i % 2 == 0 else 4
        if i < 3:
            c.px(end, y + 1, NIOBIUM[2])
    for y in range(6, 13):
        c.px(2, y, BRASS[1])
        c.px(13, y, BRASS[2])
    c.px(3, 6, NIOBIUM[2])
    c.px(12, 12, NIOBIUM[2])
    return c.image


AIN = pal("fbfbf8", "e4e4de", "c8c8c0", "9c9c94", "6c6c66")


def cascade_laser(frame):
    """A quantum cascade laser: a tiny bar on a white submount on a copper heat sink, a gold wire bonded to it.
    Its light is infrared; here it is shown red."""
    c = Canvas()
    c.rect(1, 8, 12, 14, COPPER)
    c.rect(3, 6, 9, 7, AIN)
    c.rect(4, 5, 8, 5, pal("c8a868", "a08448", "806430", "5c4420"))
    c.outline()
    for x, y in ((4, 4), (3, 4), (2, 5), (2, 6), (2, 7)):  # the bond wire to a pad on the sink
        c.px(x, y, BRASS[1])
    c.px(2, 8, BRASS[2])
    c.px(3, 12, COPPER[4])  # a screw hole
    c.px(10, 12, COPPER[4])
    on = frame % 2 == 0
    for x in range(10, 16):
        c.px(x, 5, (rgb("ff5c3c") if (x + frame) % 2 else rgb("c83c30")) if on else rgb("6c2420") if x < 12 else None)
    return c.image


def atomic_clock(frame):
    """An optical atomic clock: a vacuum chamber with windows; laser beams cross in the middle, a cloud of
    strontium atoms glows there in a lattice of light."""
    c = Canvas()
    c.disc(7.5, 7.5, 6.6, STEEL)
    for cx, cy in ((7.5, 1.5), (1.5, 7.5), (13.5, 7.5), (7.5, 13.5)):
        c.disc(cx, cy, 1.4, pal("dce8f4", "b4c8dc", "8ca4bc", "607c98"))
    c.outline()
    c.disc(7.5, 7.5, 3.4, pal("1c2030", "141826", "0e111c", "0a0c14"))
    beat = [0.55, 0.8, 1.0, 0.8][frame]
    for i in range(4, 12):
        c.px(i, 7, rgb("8c2c2c") if i % 2 else rgb("c04040"))
        c.px(7, i, rgb("8c2c2c") if i % 2 else rgb("c04040"))
    for x, y in ((7, 7), (8, 7), (7, 8), (8, 8)):
        c.px(x, y, mix(rgb("6c5cff"), WHITE, beat * 0.6))
    for x, y in ((6, 7), (9, 8), (7, 6), (8, 9)):
        c.px(x, y, mix(rgb("3c34a0"), rgb("8c80ff"), beat))
    return c.image


# id, English, Russian, tier, what it is, draw, frames, ticks per frame
PARTS = [
    ("knife_switch", "Knife Switch", "Рубильник", "ULV", "разомкнуть сеть рукой", knife_switch, 1, 1),
    ("cartridge_fuse", "Cartridge Fuse", "Плавкий предохранитель", "ULV", "сгорает раньше машины", cartridge_fuse,
     1, 1),
    ("carbon_filament_lamp", "Carbon Filament Lamp", "Лампа с угольной нитью", "ULV", "первый свет от тока",
     filament_lamp, 4, 3),
    ("electromagnetic_relay", "Electromagnetic Relay", "Электромагнитное реле", "LV", "ток включает ток", relay, 2,
     10),
    ("thermocouple", "Thermocouple", "Термопара", "LV", "чувствует жар", thermocouple, 1, 1),
    ("mercury_switch", "Mercury Tilt Switch", "Ртутный выключатель", "LV", "срабатывает от наклона",
     mercury_switch, 1, 1),
    ("vanadium_catalyst", "Vanadium Pentoxide Catalyst", "Катализатор V₂O₅", "MV", "серная кислота из газа",
     catalyst, 1, 1),
    ("bag_filter", "Bag Filter", "Рукавный фильтр", "MV", "ловит пыль из дыма", bag_filter, 1, 1),
    ("gas_sensor", "Electrochemical Gas Sensor", "Датчик газа", "MV", "чует яд в воздухе", gas_sensor, 2, 10),
    ("ion_exchange_membrane", "Ion-Exchange Membrane", "Ионообменная мембрана", "HV", "делит хлор и щёлочь",
     membrane, 1, 1),
    ("dimensionally_stable_anode", "Dimensionally Stable Anode", "Титановый анод", "HV", "не растворяется в хлоре",
     anode, 1, 1),
    ("raschig_rings", "Raschig Rings", "Кольца Рашига", "HV", "насадка колонны", raschig, 1, 1),
    ("absorber_rod", "Absorber Rod", "Поглощающий стержень", "EV", "глушит реактор", absorber_rod, 1, 1),
    ("uranium_fuel_pellet", "Uranium Dioxide Pellet", "Топливная таблетка UO₂", "EV", "топливо реактора",
     fuel_pellet, 1, 1),
    ("ionization_chamber", "Ionization Chamber", "Ионизационная камера", "EV", "меряет излучение", ion_chamber, 1,
     1),
    ("fpga", "FPGA", "ПЛИС", "IV", "схема, которую перепрошивают", fpga, 4, 6),
    ("optical_encoder", "Optical Encoder", "Оптический энкодер", "IV", "знает угол вала", encoder, 4, 3),
    ("harmonic_drive", "Harmonic Drive", "Волновой редуктор", "IV", "точный поворот руки робота", harmonic_drive,
     8, 3),
    ("supercapacitor", "Supercapacitor", "Ионистор", "LuV", "отдаёт заряд разом", supercapacitor, 1, 1),
    ("ignitron", "Ignitron", "Игнитрон", "LuV", "ключ на тысячи ампер", ignitron, 4, 5),
    ("divertor_tile", "Divertor Tile", "Плитка дивертора", "LuV", "держит плазму на себе", divertor_tile, 4, 5),
    ("srf_cavity", "Superconducting Cavity", "Сверхпроводящий резонатор", "ZPM", "разгоняет частицы", srf_cavity,
     1, 1),
    ("squid", "SQUID", "СКВИД", "ZPM", "чует слабейшее поле", squid, 2, 8),
    ("photomultiplier_tube", "Photomultiplier Tube", "Фотоумножитель", "ZPM", "видит один фотон",
     photomultiplier, 4, 3),
    ("snspd", "Single-Photon Detector", "Однофотонный детектор", "UV", "сверхпроводящая змейка", snspd, 4, 4),
    ("quantum_cascade_laser", "Quantum Cascade Laser", "Квантовый каскадный лазер", "UV", "свет из лестницы слоёв",
     cascade_laser, 2, 4),
    ("optical_clock", "Optical Atomic Clock", "Оптические атомные часы", "UV", "точнее всех часов", atomic_clock, 4,
     5),
]


# ----------------------------------------------------------------------------------------------------------------- ores

def chondrite(palette):
    """The stone of a meteorite: grey with small round chondrules and specks of metal."""
    def color(x, y, t):
        base = ramp(palette, 0.3 + M.noise(x, y, 2.5, 21) * 0.5)
        cell, middle, _ = M.cells(x, y, 4.0, 22)
        if middle < 1.1 and cell > 0.4:
            return ramp(palette, 0.85)
        return mix(base, rgb("d8d8e0"), 0.7) if M.hashed(x, y, 23) < 0.05 else base
    return color


def ramp(palette, light):
    return M.ramp(palette, light)


ROCKS = {
    "stone": ("Камень", E.rock(pal("3c3c3c", "585858", "727272", "8a8a8a", "a2a2a2"), 11)),
    "deepslate": ("Глубинный сланец", E.rock(pal("1a1a1e", "28282e", "38383e", "4a4a52", "606068"), 12)),
    "basalt": ("Базальт вулкана", E.rock(pal("161616", "242426", "343436", "46464a", "5c5c60"), 13)),
    "peridotite": ("Перидотит мантии", E.rock(pal("182014", "263420", "36482c", "4e623a", "6e8250"), 14)),
    "chondrite": ("Камень метеорита", chondrite(pal("2c2824", "443e38", "5e564c", "7a7064", "9c9284"))),
}


def mineral(palette, seed, spread=0.35):
    return M.spangle(palette, 2.4, seed, spread)


def widmanstatten(palette):
    """Kamacite: the crossing bands of an iron meteorite."""
    def fill(x, y, light, t):
        band = (x + 2 * y) % 5 == 0 or (2 * x - y) % 6 == 0
        return ramp(palette, light + (0.18 if band else -0.04))
    return fill


FLUORITE = M.layers(pal("1c0c34", "40206c", "7048a8", "a888d8", "ece0ff"),
                    pal("0c2418", "1c4c34", "347c58", "6cb490", "d4fce8"), 3.0, 0.5)

# tier, host rock, three ores: mineral id, English, Russian, filling
ORES = [
    ("ULV", "stone", [
        ("kaolinite", "Kaolinite", "Каолинит", mineral(pal("6c6250", "a89c84", "cfc4ae", "ece4d4", "fffcf4"), 31, 0.2)),
        ("siderite", "Siderite", "Сидерит", mineral(pal("3c2616", "6c4c2c", "9c7848", "c8a470", "eccfa0"), 32)),
        ("cuprite", "Cuprite", "Куприт", mineral(pal("300404", "64100c", "9c1c1c", "d0443c", "ff9c8c"), 33, 0.5))]),
    ("LV", "stone", [
        ("sylvite", "Sylvite", "Сильвин", mineral(pal("6c3a36", "a86860", "d8988c", "f0c8c0", "fff4f0"), 34)),
        ("rhodochrosite", "Rhodochrosite", "Родохрозит",
         mineral(pal("581a34", "98345a", "d05c80", "f090a8", "ffd8e2"), 35)),
        ("azurite", "Azurite", "Азурит", mineral(pal("061240", "10287c", "2048b0", "4c7ce0", "a8ccff"), 36, 0.45))]),
    ("MV", "stone", [
        ("fluorite", "Fluorite", "Флюорит", FLUORITE),
        ("carnallite", "Carnallite", "Карналлит", mineral(pal("582010", "9c4424", "d06c40", "f0a070", "ffdcb8"), 37)),
        ("colemanite", "Colemanite", "Колеманит", mineral(pal("646c7a", "a0a8b4", "cdd2da", "eef0f4", "ffffff"), 38))]),
    ("HV", "stone", [
        ("zircon", "Zircon", "Циркон", mineral(pal("44200a", "7c4418", "b06c30", "e0a060", "ffdca8"), 39, 0.5)),
        ("cryolite", "Cryolite", "Криолит", mineral(pal("566676", "8c9cac", "b8c8d4", "dce8f0", "f8fcff"), 40, 0.2)),
        ("calaverite", "Calaverite", "Калаверит",
         mineral(pal("4c4630", "8c805c", "c0b080", "e8dca8", "fffbe0"), 41, 0.5))]),
    ("EV", "deepslate", [
        ("carnotite", "Carnotite", "Карнотит", mineral(pal("5c4806", "a08410", "d8b820", "f8e050", "fff8a8"), 42, 0.2)),
        ("thorite", "Thorite", "Торит", mineral(pal("2a1206", "4c2810", "7c4420", "b06c38", "e0a070"), 43)),
        ("wolframite", "Wolframite", "Вольфрамит",
         mineral(pal("101014", "24242a", "3c3c44", "5c5c66", "9696a0"), 44, 0.5))]),
    ("IV", "deepslate", [
        ("xenotime", "Xenotime", "Ксенотим", mineral(pal("483010", "7c5828", "b08444", "d8b06c", "f8dca4"), 45)),
        ("columbite", "Columbite", "Колумбит", mineral(pal("0e1016", "20242e", "343a48", "505868", "8890a4"), 46, 0.5)),
        ("argyrodite", "Argyrodite", "Аргиродит",
         mineral(pal("3a2e3a", "6c5c68", "988894", "c4b0bc", "f0e2ea"), 47, 0.5))]),
    ("LuV", "basalt", [
        ("laurite", "Laurite", "Лаурит", mineral(pal("16181c", "30343a", "4c5058", "70747c", "acb0bc"), 48, 0.5)),
        ("bertrandite", "Bertrandite", "Бертрандит",
         mineral(pal("6c6438", "aca068", "d8cc94", "f4ecc0", "fffcec"), 49)),
        ("rheniite", "Rheniite", "Рениит", mineral(pal("4c4e58", "80828e", "acaeb8", "d4d6de", "fcfcff"), 50, 0.55))]),
    ("ZPM", "peridotite", [
        ("ringwoodite", "Ringwoodite", "Рингвудит",
         mineral(pal("140a44", "2c2080", "4c3cb8", "7c70e8", "c8c0ff"), 51, 0.45)),
        ("bridgmanite", "Bridgmanite", "Бриджманит",
         mineral(pal("38240e", "644624", "946c40", "c09868", "ecd0a8"), 52)),
        ("davemaoite", "Davemaoite", "Давемаоит", mineral(pal("646884", "9ca0b8", "c8ccdc", "eceef8", "ffffff"), 53))]),
    ("UV", "chondrite", [
        ("kamacite", "Kamacite", "Камасит", widmanstatten(pal("3c3e46", "6a6e78", "989ca8", "c4c8d2", "eef0f6"))),
        ("tetrataenite", "Tetrataenite", "Тетратэнит",
         mineral(pal("5c6070", "9498a4", "c0c4cc", "e4e6ec", "ffffff"), 54, 0.5)),
        ("schreibersite", "Schreibersite", "Шрейберзит",
         mineral(pal("504018", "88703c", "b89c60", "e0c890", "fff2cc"), 55, 0.45))]),
]


def items():
    """Id, English, Russian, frames, ticks per frame, kind: item or block."""
    for name, english, russian, _, _, draw, count, speed in PARTS:
        yield name, english, russian, [draw(frame) for frame in range(count)], speed, "item"
    for _, rock, ores in ORES:
        host = ROCKS[rock][1]
        for name, english, russian, fill in ores:
            yield (f"{name}_ore", f"{english} Ore", f"Руда ({russian})", [E.ore_block(host, fill, 0)], 1, "block")
            yield f"raw_{name}", f"Raw {english}", f"Сырьё ({russian})", [E.raw(fill, 0)], 1, "item"


def save():
    for name, _, _, frames, speed, kind in items():
        path = f"block/ores/{name}" if kind == "block" else f"item/{name}"
        save_animated(frames, path, speed)


def sheet(file, frame=None):
    from make_ulv import block as cube

    small = ImageFont.truetype("C:/Windows/Fonts/segoeui.ttf", 12)
    big = ImageFont.truetype("C:/Windows/Fonts/segoeui.ttf", 24)
    made = list(items())
    tiers = [tier for tier, _, _ in ORES]
    image = Image.new("RGBA", (90 + 3 * 124 + 3 * 220, 20 + len(tiers) * 150), (198, 198, 198, 255))
    draw = ImageDraw.Draw(image)
    for row, (tier, rock, _) in enumerate(ORES):
        y = 18 + row * 150
        draw.text((14, y + 30), tier, font=big, fill="black")
        parts = made[row * 3:row * 3 + 3]
        ores = made[27 + row * 6:27 + row * 6 + 6]
        for column, (_, _, russian, frames, _, _) in enumerate(parts):
            x = 90 + column * 124
            draw.rectangle((x, y, x + 71, y + 71), fill=(139, 139, 139, 255))
            picture = frames[(frame or 0) % len(frames)]
            image.alpha_composite(picture.resize((64, 64), Image.Resampling.NEAREST), (x + 4, y + 4))
            draw.multiline_text((x, y + 76), "\n".join(textwrap.wrap(russian, 15)), font=small, fill=(60, 60, 60))
        for column in range(3):
            block_entry, raw_entry = ores[column * 2], ores[column * 2 + 1]
            x = 90 + 3 * 124 + column * 220
            side = block_entry[3][0]
            image.alpha_composite(cube(side, side, side, 3), (x, y - 4))
            draw.rectangle((x + 104, y, x + 175, y + 71), fill=(139, 139, 139, 255))
            image.alpha_composite(raw_entry[3][0].resize((64, 64), Image.Resampling.NEAREST), (x + 108, y + 4))
            draw.text((x, y + 104), block_entry[2], font=small, fill=(60, 60, 60))
        draw.text((90 + 3 * 124, y - 16), "Порода: " + ROCKS[rock][0], font=small, fill=(110, 110, 110))
    image.convert("RGB").save(file, optimize=True)


if __name__ == "__main__":
    if len(sys.argv) > 1:
        sheet(sys.argv[1])
    else:
        save()
