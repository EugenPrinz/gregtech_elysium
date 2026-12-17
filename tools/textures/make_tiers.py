"""Two materials and two fluids for every tier from ULV to UV, four from UHV to PlV. Needs Pillow.

    python tools/textures/make_tiers.py            writes the textures and models into src/main/resources
    python tools/textures/make_tiers.py <folder>   draws the sheets into that folder, the mod stays as it is

Up to ZPM the things are real, and they get livelier with the tier: no material moves up to EV. From UV on it's
imagination that starts at real physics. A material is a filling for the grey shapes of the mod, see make_planck.py.
"""
import sys
from math import atan2, cos, hypot, pi, sin
from pathlib import Path
from random import Random

from PIL import Image, ImageDraw, ImageFont

import make_planck
from make_planck import (CRYSTAL, ITEMS, METAL, MOVING, block, block_model, filled, mix, ramp, rgb, save_animated,
                         shape_file, wave)
from make_textures import ASSETS, write_json

TAU = 2 * pi
WHITE = (255, 255, 255)
TIERS = ["ULV", "LV", "MV", "HV", "EV", "IV", "LuV", "ZPM", "UV", "UHV", "UEV", "UIV", "UXV", "OpV", "MAX", "PlV"]


def colors(*values):
    return [rgb(value) for value in values]


def clamp(value):
    return max(0.0, min(1.0, value))


def hashed(*values):
    """The same random number between 0 and 1 for the same integers."""
    n = 7
    for value in values:
        n = (n * 73856093 ^ int(value) * 19349663) & 0xFFFFFFFF
        n = (n ^ n >> 13) * 1274126177 & 0xFFFFFFFF
    return (n ^ n >> 16) % 10007 / 10007


def noise(x, y, size, seed=0):
    """Smooth, between 0 and 1."""
    x, y = x / size, y / size
    cx, cy = int(x // 1), int(y // 1)
    fx, fy = x - cx, y - cy
    fx, fy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
    top = hashed(cx, cy, seed) * (1 - fx) + hashed(cx + 1, cy, seed) * fx
    low = hashed(cx, cy + 1, seed) * (1 - fx) + hashed(cx + 1, cy + 1, seed) * fx
    return top * (1 - fy) + low * fy


def cells(x, y, size, seed=0):
    """A random number of the cell, the distance to its middle, the distance to the next wall."""
    found = []
    for i in range(int(x // size) - 1, int(x // size) + 2):
        for j in range(int(y // size) - 1, int(y // size) + 2):
            px, py = (i + hashed(i, j, seed)) * size, (j + hashed(i, j, seed + 1)) * size
            found.append((hypot(x - px, y - py), hashed(i, j, seed + 2)))
    found.sort()
    return found[0][1], found[0][0], found[1][0] - found[0][0]


# ------------------------------------------------------------------------------------------------- fillings of materials
# Each returns a function of the pixel, its light and the time from 0 to 1.

def grain(first, second, size=3.0, seed=0):
    return lambda x, y, light, t: mix(ramp(first, light), ramp(second, light), noise(x, y, size, seed))


def fibers(first, second, size=1.3, seed=0):
    return lambda x, y, light, t: mix(ramp(first, light), ramp(second, light),
                                      clamp(noise((x + y) / 4, (x - y + 32), size, seed) * 1.6 - 0.35))


def spangle(palette, size=4.5, seed=0, spread=0.35, second=None):
    """Large crystals that reflect the light differently."""
    def fill(x, y, light, t):
        cell, _, wall = cells(x, y, size, seed)
        color = ramp(palette, light + (cell - 0.5) * spread - (0.12 if wall < 0.7 else 0))
        return mix(color, ramp(second, light), 0.7) if second and cell > 0.68 else color
    return fill


def speckled(first, second, part=0.18, seed=0):
    return lambda x, y, light, t: ramp(second if hashed(x, y, seed) < part else first, light)


def layers(first, second, height=3.0, slope=0.35, speed=0):
    return lambda x, y, light, t: mix(ramp(first, light), ramp(second, light),
                                      0.5 + 0.5 * sin((y + slope * x) * TAU / height - TAU * speed * t))


def honeycomb(palette, line):
    def fill(x, y, light, t):
        place = (x + y // 3 % 2 * 2) % 4
        edge = place != 1 if y % 3 == 0 else place == 1
        return mix(ramp(palette, light), line, 0.5 if edge else 0)
    return fill


def filaments(first, second, step=3):
    """Thin wires of one material inside of another one."""
    return lambda x, y, light, t: ramp(second if (x + y) % step == 0 and (x - y) % 4 else first, light)


def sheen(base, tints, amount=0.45, size=13.0, speed=1, steep=1.0):
    """A thin film on top, its color depends on the angle."""
    def fill(x, y, light, t):
        place = ((x + steep * y) / size + speed * t + 0.25 * sin((x - y) / 4)) % 1
        return mix(ramp(base, light), ramp(tints, place), amount * (0.35 + light))
    return fill


def veins(base, glow, size=5.0, seed=0, pulses=1, width=0.9):
    """Light in the cracks between the cells."""
    def fill(x, y, light, t):
        cell, _, wall = cells(x, y, size, seed)
        color = ramp(base, light)
        if wall >= width:
            return color
        beat = 0.5 + 0.5 * sin(TAU * (pulses * t + cell * 0.6 + (x + y) / 30))
        return mix(color, mix(glow, WHITE, beat * 0.6), (0.35 + 0.65 * beat) * clamp(1 - wall / width))
    return fill


def lattice(base, glow, step=4):
    """Atoms that light up one after another."""
    def fill(x, y, light, t):
        color = ramp(base, light)
        if x % step == 1 and y % step == 1:
            beat = max(0.0, sin(TAU * (t + (x // step + y // step * 2) / 6)))
            return mix(color, mix(glow, WHITE, beat * 0.7), 0.5 + 0.5 * beat)
        return mix(color, glow, 0.22 if (x % step == 1 or y % step == 1) and light > 0.2 else 0)
    return fill


def tiles(palettes, size=2, seed=0):
    """Small blocks that swap their places."""
    def fill(x, y, light, t):
        i, j = x // size, (y + (x // size % 2)) // size
        first = palettes[int(hashed(i, j, seed + 1) * len(palettes)) % len(palettes)]
        second = palettes[int(hashed(i, j, seed + 2) * len(palettes)) % len(palettes)]
        return mix(ramp(first, light), ramp(second, light),
                   clamp(sin(TAU * (t + hashed(i, j, seed))) * 2 + 0.5))
    return fill


def heartbeat(base, glow, speed=1):
    """A flash in the middle that runs outwards."""
    def fill(x, y, light, t):
        r = hypot(x - 7.5, y - 7.5)
        ring = max(0.0, 1 - abs((r / 11 - speed * t) % 1 - 0.15) * 6)
        return mix(ramp(base, light), mix(glow, WHITE, ring * 0.5), ring * (0.3 + 0.7 * light))
    return fill


def field_lines(base, glow):
    """Lines of a magnetic field between two poles."""
    def fill(x, y, light, t):
        a, b = atan2(y - 7.5, x - 2.5), atan2(y - 7.5, x - 12.5)
        return mix(ramp(base, light), glow, clamp(sin((a - b) * 6 - TAU * t) * 2.2 - 1.1) * (0.35 + 0.65 * light))
    return fill


def blobs(first, second, rim, seed=0):
    """Two phases of the same matter that flow into each other."""
    def fill(x, y, light, t):
        value = sin(x * 0.62 + 1.3 * sin(TAU * t + seed)) + sin(y * 0.7 + 1.3 * cos(TAU * t)) + \
            sin((x + y) * 0.45 + TAU * t)
        color = mix(ramp(first, light), ramp(second, light), clamp(value * 3 + 0.5))
        return mix(color, rim, 0.6) if abs(value) < 0.28 else color
    return fill


def domains(north, south):
    """Every domain turns over by itself."""
    def fill(x, y, light, t):
        cell, _, wall = cells(x, y, 5, 4)
        color = mix(ramp(north, light), ramp(south, light), clamp(sin(TAU * (t + cell)) * 3 + 0.5))
        return mix(color, WHITE, 0.5) if wall < 0.6 and light > 0.3 else color
    return fill


def strings(base, glow):
    """A few bright threads in the dark, they vibrate."""
    def fill(x, y, light, t):
        color = ramp(base, light)
        for i in range(3):
            middle = 2 + i * 5.5 + 1.6 * sin(x * 0.45 + TAU * t * (1 if i % 2 else -1) + i * 2)
            distance = abs(y + 0.35 * x - 2 - middle)
            if distance < 1.1:
                return mix(color, mix(glow, WHITE, 0.6 if distance < 0.5 else 0), 1 - distance * 0.6)
        return color
    return fill


def code(base, glow):
    """What is inside is written on the surface."""
    def fill(x, y, light, t):
        step = int(t * 6 + hashed(x // 2, y // 2, 9) * 6) % 6
        return mix(ramp(base, light), glow, (0.75 if hashed(x, y, step) > 0.62 else 0.05) * (0.4 + 0.6 * light))
    return fill


def lens(base, glow):
    """Light goes around an empty middle."""
    def fill(x, y, light, t):
        dx, dy = x - 7.5, y - 7.5
        r = hypot(dx, dy)
        spiral = sin(atan2(dy, dx) * 2 + TAU * t * 2 + r * 1.1)
        return mix(mix(ramp(base, light), glow, clamp(spiral) * (0.4 + 0.6 * light)), (0, 0, 0), clamp(2.6 - r) * 0.9)
    return fill


def smoke(palette):
    def fill(x, y, light, t):
        haze = noise(x + 4 * sin(TAU * t), y + 4 * cos(TAU * t), 4, 2)
        return mix(ramp(palette, light * 0.7 + 0.3), WHITE, 0.55 * haze)
    return fill


def primeval(hot, cold):
    """Not yet decided what it wants to be."""
    def fill(x, y, light, t):
        part = clamp(noise(x + 5 * sin(TAU * t), y - 5 * cos(TAU * t), 3.5, 8) * 2.4 - 0.7)
        return mix(ramp(hot, light + 0.12 * sin(TAU * t + (x + y) / 3)), ramp(cold, light), part)
    return fill


# id, Russian name, what it is, is it a crystal, filling
MATERIALS = {
    "ULV": [("babbitt", "Баббит", "мягкий сплав для подшипников", False,
             speckled(colors("24232a", "5c5a64", "97959f", "cfced6", "f4f4f8"),
                      colors("4a474f", "86838c", "c2c0c8", "f2f2f6", "ffffff"), 0.22)),
            ("phosphor_bronze", "Фосфористая бронза", "пружины", False,
             fibers(colors("2c1408", "6e3a18", "b06c34", "e0a262", "ffdca8"),
                    colors("38200c", "84502a", "c88448", "f0bc7c", "ffe8c4")))],
    "LV": [("hadfield_steel", "Сталь Гадфильда", "от ударов твердеет", False,
            grain(colors("14161c", "343a46", "5e6674", "949eac", "ced6de"),
                  colors("1c1616", "443a3a", "746866", "a89c98", "dcd2cc"), 3.2, 3)),
           ("electrical_steel", "Электротехническая сталь", "видны крупные зёрна", False,
            spangle(colors("16202a", "3e505e", "72889a", "aec4d2", "e6f2f8"), 4.6, 5, 0.5))],
    "MV": [("stellite", "Стеллит", "резцы, красностойкий", False,
            spangle(colors("141a24", "384a5e", "64809a", "9cbccc", "e0f0f4"), 3, 8, 0.25,
                    colors("2a1c18", "6a4a3c", "a67c64", "dcb49c", "fff0e0"))),
           ("alnico", "Алнико", "магнит", False,
            layers(colors("1c1c1a", "484844", "7e7e78", "b8b8b0", "ecece4"),
                   colors("16181e", "383e4a", "666e80", "9ea8ba", "dce4f0"), 3.4, 0.0))],
    "HV": [("zircaloy", "Циркалой", "оболочка топлива", False,
            sheen(colors("1a1a20", "46464e", "7e7e88", "b8b8c0", "f0f0f4"),
                  colors("b89a5c", "b07098", "6c80c0", "6cb0a8", "b89a5c"), 0.5, 17, 0)),
           ("silicon_carbide", "Карбид кремния", "абразив и электроника", True,
            sheen(colors("06080c", "16202c", "2c4458", "6090a8", "d0f0f8"),
                  colors("3c5ce0", "8c48d8", "30b0b0", "3c5ce0"), 0.55, 9, 0, -1.2))],
    "EV": [("reactor_graphite", "Реакторный графит", "замедлитель нейтронов", False,
            honeycomb(colors("08080a", "202024", "3e3e46", "6c6c78", "a8a8b4"), (120, 124, 140))),
           ("inconel_718", "Инконель 718", "прочен до 700 °C", False,
            fibers(colors("1c1612", "4e4236", "8a7a68", "c4b4a0", "f4ead8"),
                   colors("14181c", "3c444e", "747e8c", "b0bac6", "eaf2f8"), 1.6, 4))],
    "IV": [("gallium_nitride", "Нитрид галлия", "светится синим", True,
            heartbeat(colors("08082a", "1c2070", "3c50c0", "80a0f0", "e0ecff"), (120, 110, 255))),
           ("niobium_tin", "Ниобий-олово", "нити сверхпроводника в меди", False,
            filaments(colors("2a1008", "78341c", "c06a40", "eaa47c", "ffe0c8"),
                      colors("14182a", "404c70", "7c90b8", "bcd0ec", "f4faff")))],
    "LuV": [("bscco", "BSCCO", "слоистый сверхпроводник", False,
             layers(colors("06060a", "14161e", "282c3a", "505a70", "98a8c0"),
                    colors("0a1428", "183a64", "2c6ca4", "64b0e0", "c8f0ff"), 4.0, 0.2, 1)),
            ("metallic_glass", "Металлическое стекло", "металл без кристаллов", False,
             sheen(colors("141a18", "40504a", "7c948a", "bcd2c8", "f4fffa"),
                   colors("ffffff", "8cb0a8", "d8f0e8", "5c8078", "ffffff"), 0.55, 15, 1, 0.6))],
    "ZPM": [("aerogel", "Аэрогель", "почти воздух, «застывший дым»", True,
             smoke(colors("3c6486", "6c9cc0", "a0c8e4", "d0e8f8", "ffffff"))),
            ("lanthanum_hydride", "Декагидрид лантана", "сверхпроводник под давлением", True,
             lattice(colors("180828", "44206c", "7c48ac", "b894dc", "f0e4ff"), (255, 208, 96)))],
    "UV": [("photonic_crystal", "Фотонный кристалл", "цвет без краски, как у опала", True,
            sheen(colors("20242c", "687080", "a8b0c0", "d8dce8", "ffffff"),
                  colors("ff5c5c", "ffc84c", "64e07c", "4cc8f0", "8c6cf0", "ff5c5c"), 0.75, 14)),
           ("programmable_matter", "Программируемая материя", "сама меняет форму", False,
            tiles([colors("10181c", "2c4850", "508490", "8cc8cc", "e0ffff"),
                   colors("141418", "3c3c48", "70707e", "acacba", "f0f0f8"),
                   colors("1c1410", "58402c", "9c7850", "d8b488", "fff4dc")], 2, 6))],
    "UHV": [("hafnium_isomer", "Изомер гафния", "хранит энергию в ядре", False,
             heartbeat(colors("0a1410", "24443a", "4c7c6c", "8cbcaa", "e0fff0"), (90, 255, 150))),
            ("flerovium_298", "Флеровий-298", "остров стабильности", False,
             veins(colors("140a1c", "3a2450", "64488a", "9c84c4", "e0d4f8"), (255, 170, 60), 5.5, 3)),
            ("carbyne", "Карбин", "цепочки углерода, прочнее всего", False,
             filaments(colors("0a0a0e", "26262e", "4a4a58", "8a8a9c", "dcdcec"),
                       colors("10141c", "2c3848", "50688a", "8cb0d8", "e8f4ff"), 2)),
            ("polymeric_nitrogen", "Полимерный азот", "азот под давлением, держит взрыв", True,
             lattice(colors("06101c", "123050", "24608c", "5ca8d8", "d8f4ff"), (255, 240, 170), 3))],
    "UEV": [("magnetar_iron", "Железо магнетара", "видны силовые линии", False,
             field_lines(colors("08080e", "20222e", "40465c", "7480a0", "c0d0ec"), (120, 190, 255))),
            ("strange_matter", "Странная материя", "две фазы кварков", False,
             blobs(colors("061a10", "10503a", "1c9468", "64dca0", "d8ffe8"),
                   colors("24061e", "681450", "b82c88", "f078c0", "ffd8f0"), (255, 255, 220))),
            ("degenerate_iron", "Вырожденное железо", "кора нейтронной звезды", False,
             grain(colors("0c0c12", "2c2c3a", "56566c", "9090a8", "dcdcec"),
                   colors("140c0c", "3a2424", "6c4848", "a88080", "ecd0d0"), 2.4, 9)),
            ("coulomb_crystal", "Кулоновский кристалл", "голые ядра в решётке", True,
             spangle(colors("10061c", "34145c", "6438a8", "a880e8", "f0e0ff"), 3.4, 11, 0.4))],
    "UIV": [("white_dwarf_diamond", "Алмаз белого карлика", "остывшая звезда", True,
             spangle(colors("203048", "5878a0", "94b8dc", "cce4fc", "ffffff"), 4, 2, 0.45)),
            ("monopolium", "Монополий", "полюса по отдельности", False,
             domains(colors("28060a", "7c1420", "cc3440", "f48480", "ffe0d8"),
                     colors("060c2c", "142c84", "3060d4", "80a8f8", "dce8ff"))),
            ("hypernuclear_metal", "Гиперядерный металл", "в ядрах странные кварки", False,
             veins(colors("0e0e06", "38361a", "6c6838", "aca670", "f0eccc"), (120, 255, 140), 4.8, 21, 2, 0.8)),
            ("accretion_crystal", "Кристалл аккреции", "рос в диске чёрной дыры", True,
             sheen(colors("1a0a04", "5c2a10", "a85a24", "e89c54", "fff0c8"),
                   colors("ff8a3c", "ffd070", "ffffff", "ff8a3c"), 0.5, 11, 1))],
    "UXV": [("cosmic_string", "Космическая струна", "трещина в пространстве", False,
             strings(colors("040408", "0e0e1a", "1c1c30", "343450", "6c6c94"), (150, 220, 255))),
            ("axion_crystal", "Аксионный кристалл", "ловит тёмную материю", True,
             veins(colors("02080a", "081c1e", "123638", "2c6460", "80b8a8"), (60, 255, 190), 4.5, 12, 2, 0.8)),
            ("brane_metal", "Металл браны", "пришёл с соседней браны", False,
             layers(colors("06040e", "1c1438", "3c2c70", "7462b0", "d0c8f4"),
                    colors("04100e", "0c3430", "1c6a60", "50b0a0", "c8f4ec"), 2.6, 0.5, 1)),
            ("mirror_matter", "Зеркальная материя", "видна только по тяжести", False,
             sheen(colors("1c1c22", "56565e", "9a9aa4", "d6d6de", "ffffff"),
                   colors("ffffff", "b0b0c0", "f0f0ff", "9090a0", "ffffff"), 0.7, 9, 1, -0.8))],
    "OpV": [("holographite", "Голографит", "всё записано на поверхности", False,
             code(colors("060a14", "101c3a", "1c3468", "3c64a8", "a8d0ff"), (110, 240, 255))),
            ("vacuum_shard", "Осколок вакуума", "внутри другие законы физики", True,
             blobs(colors("8c84b8", "b4acdc", "d8d0f4", "f0ecff", "ffffff"),
                   colors("04020a", "140a2c", "2c1458", "5c30a0", "b890f8"), (255, 120, 220), 2)),
            ("computronium", "Компьютроний", "вещество, которое считает", False,
             code(colors("04100a", "0c2c1c", "1c5838", "3c9c68", "b0ffd0"), (140, 255, 180))),
            ("exotic_matter", "Экзотическая материя", "отрицательная масса, держит червоточины", True,
             blobs(colors("040410", "10103c", "24247c", "5050c8", "c0c0ff"),
                   colors("1c0410", "4c0c34", "901c64", "e060a8", "ffd0ec"), (255, 255, 255), 5))],
    "MAX": [("ylem", "Илем", "первичная материя", False,
             primeval(colors("1c0604", "8c240c", "f07020", "ffd078", "ffffff"),
                      colors("0a0420", "381c90", "8060e8", "d0c0ff", "ffffff"))),
            ("singularite", "Сингулярит", "свет ходит вокруг пустоты", False,
             lens(colors("020206", "0a0a14", "181828", "3c3858", "908cb4"), (255, 190, 90))),
            ("unified_metal", "Металл единой силы", "все силы ещё одна", False,
             primeval(colors("180c00", "6c3c08", "d08c1c", "ffd878", "ffffff"),
                      colors("001018", "084058", "1c90b0", "80e0f0", "ffffff"))),
            ("primordial_crystal", "Первичный кристалл", "застывшая первая секунда", True,
             spangle(colors("2c0c04", "7c2c0c", "d06c1c", "ffc060", "fff8e0"), 4, 31, 0.5,
                     colors("0c0c2c", "2c2c7c", "6060d0", "b0b0ff", "ffffff")))],
    "PlV": [("planckium", "Планкий", "мельче уже нельзя", False,
             tiles([colors("10101c", "34345c", "64649c", "a8a8dc", "f4f4ff"),
                    colors("1c1010", "5c3434", "9c6464", "dca8a8", "fff4f4")], 1, 41)),
            ("causality_crystal", "Кристалл причинности", "причина всегда раньше следствия", True,
             spangle(colors("0c0c24", "24245c", "4848a0", "9090e0", "f0f0ff"), 3, 53, 0.5,
                     colors("2c1c04", "7c5410", "d0a030", "ffe090", "fffbe8")))],
}


# --------------------------------------------------------------------------------------------------- fluids, 16x16 tiles
# Each returns a function of the pixel and the time from 0 to 1. All fit together at the edges.

def near(a, b):
    distance = abs(a - b) % 16
    return min(distance, 16 - distance)


def drops(count, seed, t, still=False, speed=(0, 0)):
    random = Random(seed)
    for i in range(count):
        x, y, phase = random.random() * 16, random.random() * 16, random.random()
        if not still:
            x += 1.2 * sin(TAU * (t + phase)) + 16 * speed[0] * t
            y += 1.2 * cos(TAU * (t + phase)) + 16 * speed[1] * t
        yield i, x % 16, y % 16, phase


# different ways to move: long slow waves, currents, ripples, swirls
CURRENTS = [[(1, 1, 1, 0), (1, -1, -1, 1.5), (0, 2, 1, 4), (2, 1, -1, 2.6)],
            [(0, 1, 1, 0), (0, 2, -1, 1), (1, 3, 1, 2), (1, -2, 1, 5)],
            [(2, 1, 1, 0), (1, -2, -1, 3), (3, 0, 1, 1), (0, 3, -1, 4)],
            [(1, 0, 1, 2), (0, 1, 1, 0), (1, 1, -1, 4), (2, -2, 1, 1)]]


def liquid(palette, strength=0.5, level=0.5, turns=1, kind=0):
    """Calm waves."""
    return lambda x, y, t: ramp(palette, level + strength * wave(x, y, TAU * turns * t, *CURRENTS[kind]))


def foamy(base, bubble, count=6, seed=0, size=1.6):
    def fluid(x, y, t):
        color = base(x, y, t)
        for _, cx, cy, phase in drops(count, seed, t):
            r = hypot(near(x, cx), near(y, cy))
            limit = size * (0.6 + 0.6 * sin(pi * ((t + phase) % 1)))
            if r < limit:
                return mix(color, bubble, 0.85 if r > limit - 0.9 else 0.3)
        return color
    return fluid


def mirror(palette, seed=0.0):
    """Liquid metal: hard reflections."""
    def fluid(x, y, t):
        value = wave(x + 1.5 * sin(TAU * (y / 16 + t)), y, TAU * t, (0, 2, 1, seed), (1, 1, -1, 1), (1, -2, 1, 2 + seed))
        return ramp(palette, 0.5 + 0.5 * sin(value * 4.2))
    return fluid


def crust(hot, cold, seed=0):
    """A melt that gets solid at the top."""
    def fluid(x, y, t):
        value = wave(x, y, TAU * t, (1, 2, 1, seed), (2, -1, -1, 2), (-1, 1, 1, 4))
        return ramp(hot, 0.55 + value * 0.8) if value > -0.12 else ramp(cold, 0.6 + value * 0.8)
    return fluid


def spikes(palette):
    """A ferrofluid in the field of a magnet, seen from above: shining cones that grow and shrink."""
    def fluid(x, y, t):
        best = 0.0
        for row in range(-1, 5):
            for column in range(-1, 5):
                cx, cy = column * 4 + row % 2 * 2 + 1.5, row * 4 + 1.5
                height = 0.6 + 0.4 * sin(TAU * t + (row % 4) * 1.6 + (column % 4) * 1.6)
                r = hypot(x - cx, y - cy)
                if r < 2.5:
                    best = max(best, height * (1 - r / 2.5) + (0.35 * height if x <= cx and y <= cy else 0))
        return ramp(palette, 0.12 + 0.85 * best)
    return fluid


def rainbow(tints, dark=0.75, brushes=2):
    """A liquid crystal between two filters."""
    def fluid(x, y, t):
        value = wave(x, y, TAU * t, (1, 0, 1, 0), (0, 1, -1, 1), (1, 1, 1, 2), (1, -1, -1, 3))
        brush = abs(sin(value * pi * brushes + TAU * t))
        return mix(ramp(tints, (value + 1 + t) % 1), (16, 10, 30), dark * (1 - brush) ** 2)
    return fluid


def sparks(base, shine, count=8, seed=0, tail=0, speed=(1, 0)):
    def fluid(x, y, t):
        color = base(x, y, t)
        for i, cx, cy, phase in drops(count, seed, t, speed=speed if tail else (0, 0)):
            dx, dy = (cx - x) % 16, near(y, cy)
            if tail:
                if dy < 0.7 and dx < tail:
                    return mix(color, shine[i % len(shine)], (1 - dx / tail) * 0.9)
                continue
            r = near(x, cx) + dy
            if r < 1.6:
                beat = sin(pi * ((t * 2 + phase) % 1))
                return mix(color, mix(shine[i % len(shine)], WHITE, 0.6 if r < 0.8 else 0), beat * (1 if r < 0.8 else 0.5))
        return color
    return fluid


def vortices(palette):
    """A superfluid can only turn in small whirls, they stand in a pattern."""
    def fluid(x, y, t):
        row = y // 8
        dx, dy = (x - 3.5 - row * 4 + 4) % 8 - 4, y - row * 8 - 3.5
        r = hypot(dx, dy)
        arm = sin(atan2(dy, dx) * 2 + r * 1.3 - TAU * t * 2)
        return ramp(palette, 0.05 if r < 0.8 else 0.45 + 0.4 * arm * clamp(1.2 - r / 6))
    return fluid


def pairs(base, first, second):
    """Particles appear in pairs and fly apart."""
    def fluid(x, y, t):
        color = base(x, y, t)
        for _, cx, cy, phase in drops(7, 21, t, still=True):
            part = (t + phase) % 1
            for side, tint in ((1, first), (-1, second)):
                r = near(x, cx + side * part * 4.5) + near(y, cy + side * part * 1.5)
                if r < 1.1:
                    return mix(color, mix(tint, WHITE, 0.5 if r < 0.6 else 0), 1 - part)
        return color
    return fluid


def web(base, glow):
    """Matter gathers in threads between empty spaces."""
    def fluid(x, y, t):
        found = sorted(hypot(near(x, cx), near(y, cy)) for _, cx, cy, _ in drops(6, 4, t))
        color = mix(base[0], base[1], clamp(1 - found[0] / 7))
        color = mix(color, glow, clamp(1 - (found[1] - found[0]) / 1.6) * 0.9)
        return mix(color, (190, 180, 240), clamp(1 - (found[2] - found[0]) / 1.5) * 0.8)
    return fluid


def interference(first, second):
    """Waves between two plates: only some of them fit."""
    def fluid(x, y, t):
        a = sin(TAU * (2 * x / 16) + TAU * t) * sin(TAU * (2 * y / 16))
        b = sin(TAU * (3 * (x + y) / 16) - TAU * t)
        return mix(ramp(first, 0.5 + 0.45 * a), ramp(second, 0.5 + 0.45 * b), 0.5 + 0.5 * sin(TAU * (y / 16 + t)))
    return fluid


def decay(old, new, rim):
    """Bubbles of another vacuum grow until they touch."""
    def fluid(x, y, t):
        best = min(hypot(near(x, cx), near(y, cy)) - 7 * ((t + i / 5) % 1) for i, cx, cy, _ in drops(5, 31, t, still=True))
        if abs(best) < 0.7:
            return rim
        return ramp(new if best < 0 else old, 0.5 + 0.5 * wave(x, y, TAU * t, (1, 1, 1, 0), (1, -1, 1, 2)))
    return fluid


def inward(light_one, dark_one):
    """Rings that run to the middle instead of away from it."""
    def fluid(x, y, t):
        ring = sin(TAU * (hypot(near(x, 8), near(y, 8)) / 8 + t))
        return mix(ramp(light_one, 0.5 + 0.5 * ring), ramp(dark_one, 0.5 + 0.5 * sin(TAU * (x + y) / 8)),
                   clamp(0.5 + 3 * ring))
    return fluid


def relic(tints):
    """The map of the oldest light."""
    return lambda x, y, t: ramp(tints, 0.5 + 0.95 * wave(x, y, TAU * t, (1, 2, 1, 0), (2, -1, -1, 1), (3, 1, 1, 4),
                                                         (-1, 3, -1, 2), (2, 3, 1, 5), (4, -2, -1, 3)))


# id, Russian name, what it is, the fluid
FLUIDS = {
    "ULV": [("blue_vitriol", "Медный купорос", "раствор для первых батарей",
             liquid(colors("0c2c6c", "1c54a8", "3c88dc", "80c0f8", "d8f0ff"), 0.4, 0.45)),
            ("shellac", "Шеллачный лак", "изоляция проводов",
             liquid(colors("4a1c04", "8c400c", "cc7820", "f0b04c", "ffe0a0"), 0.35, kind=1))],
    "LV": [("transformer_oil", "Трансформаторное масло", "изолирует и охлаждает",
            liquid(colors("7c6414", "b89a30", "e4cc5c", "f8ec9c", "fffce0"), 0.35, kind=3)),
           ("water_glass", "Жидкое стекло", "связка и герметик",
            foamy(liquid(colors("7c9c9c", "98bcb8", "bcd8d4", "dceeea", "ffffff"), 0.4, kind=1), WHITE, 4, 3, 1.2))],
    "MV": [("flotation_pulp", "Пульпа флотации", "пузыри поднимают руду",
            foamy(liquid(colors("2c2a24", "48443a", "686254", "8c8472", "b4ac98"), 0.4, kind=3), (214, 222, 214), 9, 5, 1.7)),
           ("oleum", "Олеум", "дымящая кислота",
            liquid(colors("6c4c10", "a88428", "d8bc58", "f4e4a0", "fffbe4"), 0.6, 0.5, 2, kind=2))],
    "HV": [("liquid_sodium", "Жидкий натрий", "теплоноситель реактора",
            mirror(colors("4c4a50", "86848c", "bcbac4", "e8e8f0", "ffffff"))),
           ("molten_cryolite", "Расплав криолита", "в нём растворяют алюминий",
            crust(colors("c03c08", "f07c1c", "ffb84c", "ffe8a8"), colors("3c2824", "6c544c", "a08c80")))],
    "EV": [("lead_bismuth", "Свинец-висмут", "не горит, но застывает",
            mirror(colors("201e2c", "443f58", "746c8c", "b0a4bc", "ecdce4"), 1.4)),
           ("supercritical_water", "Сверхкритическая вода", "уже не вода и ещё не пар",
            liquid(colors("54809c", "80acc4", "acd0e0", "d8ecf4", "ffffff"), 0.6, 0.5, 2, kind=1))],
    "IV": [("helium_ii", "Гелий-II", "сверхтекучий, лезет на стенки",
            liquid(colors("3c5c94", "6c94c8", "a4c8ec", "dcf0ff", "ffffff"), 0.5, 0.6, kind=3)),
           ("ionic_liquid", "Ионная жидкость", "соль, которая не застыла",
            sparks(liquid(colors("3c0c44", "701c78", "a83cac", "dc7cd8", "ffd0fc"), 0.4, kind=2),
                   colors("ffe070", "80f0ff"), 6, 2))],
    "LuV": [("ferrofluid", "Феррожидкость", "встаёт иглами у магнита",
             spikes(colors("08080c", "20202a", "4c4c5e", "9898ac", "ffffff"))),
            ("liquid_crystal", "Жидкий кристалл", "цвета под поляризатором",
             rainbow(colors("f04c8c", "f4a03c", "e8e45c", "4cc87c", "3c8cf0", "a05cf0", "f04c8c")))],
    "ZPM": [("metallic_hydrogen", "Металлический водород", "недра Юпитера",
             sparks(mirror(colors("3c1c14", "8c4c2c", "cc8c5c", "f4cca0", "ffffff"), 0.7), colors("a0d8ff"), 5, 7)),
            ("bose_condensate", "Бозе-конденсат", "все атомы в одной волне",
             interference(colors("040818", "0c2048", "1c4c9c", "5ca0f0", "e0f4ff"),
                          colors("02040c", "081838", "143878", "3c78d0", "a0d0ff")))],
    "UV": [("liquid_light", "Жидкий свет", "свет, который течёт",
            liquid(colors("c88018", "f4b83c", "ffe484", "fffad0", "ffffff"), 0.75, 0.5, 2, kind=1)),
           ("neural_gel", "Нейрогель", "по нему бегут импульсы",
            sparks(liquid(colors("4c1c34", "8c3c5c", "cc6c88", "f0a8b4", "ffe4e4"), 0.4, kind=3),
                   colors("80fff0", "ffffff"), 7, 11, 6))],
    "UHV": [("muonic_hydrogen", "Мюонный водород", "синтез без жара",
             sparks(liquid(colors("04283c", "0c5c78", "28a0b8", "78dce4", "e0ffff"), 0.6, 0.5, 2),
                    colors("ffffff", "ffe890"), 10, 13)),
            ("antiproton_plasma", "Антипротонная плазма", "стенок не касается",
             sparks(liquid(colors("0c0410", "240c34", "481c68", "7838a0", "c080e8"), 0.5, kind=2),
                    colors("ff60d0", "ffffff"), 9, 17)),
            ("ultracold_neutrons", "Ультрахолодные нейтроны", "текут, как газ, живут в бутылке",
             liquid(colors("1c2c3c", "3c5c7c", "6c94b8", "a8cce8", "f0faff"), 0.3, 0.5, kind=3)),
            ("positronium", "Позитроний", "атом из электрона и позитрона",
             pairs(liquid(colors("040a14", "0c1c34", "1c345c", "34588c"), 0.5, kind=1), (255, 120, 90), (90, 170, 255)))],
    "UEV": [("neutron_superfluid", "Нейтронная жидкость", "сверхтекучие вихри рядами",
             vortices(colors("04061c", "14246c", "3c64c8", "94bcf8", "ffffff"))),
            ("pulsar_wind", "Пульсарный ветер", "почти скорость света",
             sparks(liquid(colors("140424", "300c58", "5c2498", "9854d8", "dcb0ff"), 0.5, kind=1),
                    colors("ffffff", "ff9cf0", "a0e0ff"), 9, 19, 9, (2, 0))),
            ("magnetar_flare", "Вспышка магнетара", "плазма гигантской вспышки",
             sparks(liquid(colors("2c0838", "6c1070", "b02c9c", "f070c8", "ffd0f0"), 0.7, 0.5, 2, kind=2),
                    colors("ffffff", "fff0a0"), 10, 23)),
            ("neutrino_fog", "Нейтринный туман", "проходит сквозь всё",
             liquid(colors("8890a0", "a8b0c0", "c8d0dc", "e4e8f0", "ffffff"), 0.25, 0.6, kind=1))],
    "UIV": [("hawking_radiation", "Излучение Хокинга", "чёрная дыра испаряется",
             pairs(liquid(colors("020204", "0a0810", "181020", "281c30"), 0.5, kind=3), (255, 170, 70), (110, 170, 255))),
            ("dark_energy", "Тёмная энергия", "расталкивает всё",
             decay(colors("08041c", "180c3c", "2c1860"), colors("1c0c48", "34187c", "5430b0"), (150, 110, 255))),
            ("accretion_plasma", "Плазма диска", "кружит у чёрной дыры",
             vortices(colors("1c0600", "6c1c04", "c8500c", "ffa040", "fff0c0"))),
            ("spaghettified_matter", "Спагеттифицированная материя", "растянута приливом",
             liquid(colors("3c0c0c", "7c2018", "c04c2c", "f09060", "ffe0c8"), 0.8, 0.5, 3))],
    "UXV": [("dark_matter", "Тёмная материя", "нити, где висят галактики",
             web(colors("020206", "0c0a1a"), (64, 50, 112))),
            ("casimir_vacuum", "Вакуум Казимира", "отрицательная энергия",
             interference(colors("04140c", "0c3c28", "1c7c50", "60d090", "e0fff0"),
                          colors("14041c", "3c0c50", "7c1ca0", "c860e8", "fce0ff"))),
            ("dark_photons", "Тёмные фотоны", "свет тёмного сектора",
             sparks(liquid(colors("06020e", "120626", "220c44", "3c1870", "6c34a8"), 0.4, kind=3),
                    colors("c890ff", "ffffff"), 9, 61, 7, (1, 1))),
            ("inflaton_field", "Поле инфлатона", "раздуло Вселенную",
             foamy(liquid(colors("140828", "38145c", "6c2c98", "b070d8", "f4d8ff"), 0.5),
                   (255, 240, 200), 5, 47, 2.2))],
    "OpV": [("false_vacuum", "Ложный вакуум", "растут пузыри нового мира",
             decay(colors("0c1c3c", "18407c", "2c70c0"), colors("5c1c08", "b84c14", "f8a03c"), (255, 250, 225))),
            ("negentropy", "Негэнтропия", "время течёт назад",
             inward(colors("d8d0bc", "ffffff"), colors("1c1830", "4c4478"))),
            ("tachyon_condensate", "Тахионный конденсат", "быстрее света",
             sparks(liquid(colors("041418", "0c3c44", "1c7c88", "5cc8d0", "d8ffff"), 0.5, kind=1),
                    colors("ffffff"), 12, 29, 12, (-3, 0))),
            ("liquid_information", "Жидкая информация", "чистые биты",
             sparks(liquid(colors("020a04", "062010", "0c4020", "1c7040", "60c890"), 0.4, kind=3),
                    colors("b0ffd0", "ffffff"), 14, 31, 6, (0, 2)))],
    "MAX": [("relic_light", "Реликтовый свет", "самый старый во Вселенной",
             relic(colors("0c1c8c", "1c6cdc", "4cc8c8", "94e07c", "ffd44c", "f07828", "a81c14"))),
            ("dirac_sea", "Море Дирака", "из него рождаются частицы",
             pairs(liquid(colors("020a2c", "082060", "1848a0", "3c80d8", "90c8ff"), 0.7, kind=2),
                   (255, 240, 170), (255, 120, 200))),
            ("higgs_condensate", "Хиггсов конденсат", "даёт всему массу",
             interference(colors("100800", "382000", "7c4c08", "d0961c", "fff0b0"),
                          colors("0c0c0c", "303030", "646464", "a8a8a8", "f0f0f0"))),
            ("primordial_soup", "Первичный бульон", "первые три минуты",
             foamy(liquid(colors("4c0c04", "a02c08", "e8701c", "ffc060", "fff4d8"), 0.6, 0.5, 2, kind=2),
                   (255, 255, 240), 10, 37, 1.4))],
    "PlV": [("liquid_time", "Жидкое время", "течёт только вперёд",
             sparks(liquid(colors("2c1404", "8a420c", "e08c20", "ffd066", "fff4c8"), 0.5, 0.5, 1, kind=1),
                    colors("62e0dc", "d0fff8"), 8, 43, 6, (0, 1))),
            ("zero_point_energy", "Нулевые колебания", "энергия пустоты",
             sparks(liquid(colors("02020a", "06061a", "0c0c30", "181850", "3030a0"), 0.3, kind=3),
                    colors("ffffff", "a0a0ff"), 16, 59))],
}


# ----------------------------------------------------------------------------------------------------------------- output

# on the sheets
SHAPES = {False: ["ingot", "plate", "dust", "gear", "rod"], True: ["gem", "plate", "dust", "gear", "rod"]}
FRAMES, FLUID_FRAMES = 12, 24


def moving(tier):
    return TIERS.index(tier) >= TIERS.index("IV")


def material_frames(tier, fill, shapes):
    """Shape -> its frames. The storage block is called "block"."""
    count = FRAMES if moving(tier) else 1

    def timed(x, y, light, frame, frames):
        return fill(x, y, light, frame / frames)

    make_planck.FRAMES = count
    result = {shape: [filled(shape_file(shape), timed, frame) for frame in range(count if shape in MOVING else 1)]
              for shape in shapes}
    result["block"] = [block(timed, frame) for frame in range(count)]
    return result


def fluid_frames(fluid):
    frames = []
    for frame in range(FLUID_FRAMES):
        image = Image.new("RGBA", (16, 16))
        for x in range(16):
            for y in range(16):
                image.putpixel((x, y), tuple(fluid(x, y, frame / FLUID_FRAMES)) + (255,))
        frames.append(image)
    return frames


def write(materials, fluids):
    for name, frames in materials.items():
        block_model(name)
        for shape, pictures in frames.items():
            path = f"block/material_sets/{name}/block" if shape == "block" else f"{ITEMS}/{name}/{shape}"
            save_animated(pictures, path, 3)
            if shape != "block":
                write_json({"parent": "item/generated", "textures": {"layer0": f"gtceu:{path}"}},
                           ASSETS / f"models/{path}.json")
    for name, frames in fluids.items():
        save_animated(frames, f"block/fluids/fluid.{name}", 3)


def sheet(tiers, materials, fluids, frame):
    from make_ulv import block as cube

    def font(size):
        return ImageFont.truetype("C:/Windows/Fonts/segoeui.ttf", size)

    columns = max(len(MATERIALS[tier]) for tier in tiers)
    fluid_left = 84 + columns * 440
    width = fluid_left + max(len(FLUIDS[tier]) for tier in tiers) * 292
    image = Image.new("RGBA", (width, 12 + 148 * len(tiers)), (198, 198, 198, 255))
    draw = ImageDraw.Draw(image)
    for row, tier in enumerate(tiers):
        y = 10 + row * 148
        draw.text((12, y + 62), tier, font=font(26), fill="black")
        for column, (name, title, what, crystal, _) in enumerate(MATERIALS[tier]):
            x = 84 + column * 440
            frames = materials[name]
            draw.text((x, y), title, font=font(17), fill="black")
            draw.text((x, y + 22), what, font=font(13), fill=(80, 80, 80))
            side = frames["block"][frame % len(frames["block"])]
            image.alpha_composite(cube(side, side, side, 3), (x, y + 40))
            for i, shape in enumerate(SHAPES[crystal]):
                left = x + 104 + i * 62
                draw.rectangle((left, y + 62, left + 57, y + 119), fill=(139, 139, 139, 255))
                picture = frames[shape][frame % len(frames[shape])]
                image.alpha_composite(picture.resize((48, 48), Image.Resampling.NEAREST), (left + 5, y + 67))
        for column, (name, title, what, _) in enumerate(FLUIDS[tier]):
            x = fluid_left + column * 292
            draw.text((x, y), title, font=font(17), fill="black")
            draw.text((x, y + 22), what, font=font(13), fill=(80, 80, 80))
            still = fluids[name][frame % FLUID_FRAMES]
            pool = Image.new("RGBA", (64, 32))
            for i in range(8):
                pool.paste(still, (i % 4 * 16, i // 4 * 16))
            image.alpha_composite(pool.crop((0, 0, 64, 22)).resize((256, 88), Image.Resampling.NEAREST), (x, y + 44))
    return image.convert("RGB")


def main():
    folder = Path(sys.argv[1]) if len(sys.argv) > 1 else None
    all_shapes = {False: METAL, True: CRYSTAL}
    materials = {name: material_frames(tier, fill, (SHAPES if folder else all_shapes)[crystal])
                 for tier, entries in MATERIALS.items() for name, _, _, crystal, fill in entries}
    fluids = {name: fluid_frames(fluid) for entries in FLUIDS.values() for name, _, _, fluid in entries}
    if not folder:
        write(materials, fluids)
        return
    for file, tiers in (("tiers-real", TIERS[:8]), ("tiers-fantasy", TIERS[8:])):
        pictures = [sheet(tiers, materials, fluids, frame) for frame in range(0, FLUID_FRAMES, 2)]
        pictures[2].save(folder / f"{file}.png", optimize=True)
        pictures[0].save(folder / f"{file}.gif", save_all=True, append_images=pictures[1:], duration=220, loop=0)


if __name__ == "__main__":
    main()
