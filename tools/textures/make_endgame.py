"""Components and ores from UHV to PlV: three of each for every tier. Needs Pillow.

    python tools/textures/make_endgame.py               writes the textures into the mod
    python tools/textures/make_endgame.py <sheet.png>   only draws everything from UHV to PlV on one sheet

Everything is filled with the materials and fluids of its tier from make_tiers.py and make_planck.py, so a part and
the ore look like what they are made of. Every tier has three kinds of parts: a cell that holds its strangest fluid,
a focus cut from its crystal and a field coil wound of its metal. Its ores lie in a rock of their own: the crust of
a neutron star, the carbon of a white dwarf, stone of the void and so on.
"""
import sys
import textwrap
from math import atan2, cos, hypot, pi, sin

from PIL import Image, ImageDraw, ImageFont

import make_planck as P
import make_tiers as M
from make_planck import ASSETS, filled, mix, ramp, rgb, save_animated, shape_file
from make_textures import write_json

FRAMES = 12
OUTLINE = (30, 28, 36)
STEEL = [rgb(c) for c in ("e8e8ec", "c4c4cc", "9a9aa6", "6e6e7c", "46464f")]
GOLD = [rgb(c) for c in ("fff2b0", "f0c858", "c8962c", "8e6418", "5a3c0c")]


def material(name):
    """The filling of a material as fill(x, y, light, t)."""
    if name in P.SETS:
        fill = P.SETS[name][0]
        return lambda x, y, light, t: fill(x, y, light, round(t * FRAMES) % FRAMES, FRAMES)
    for entries in M.MATERIALS.values():
        for entry in entries:
            if entry[0] == name:
                return entry[4]
    raise KeyError(name)


def fluid(name):
    for entries in M.FLUIDS.values():
        for entry in entries:
            if entry[0] == name:
                return entry[3]
    raise KeyError(name)


def colored(color):
    """A plain palette as a filling, for minerals without a material."""
    return lambda x, y, light, t: ramp(color, light)


# ---------------------------------------------------------------------------------------------------------------- parts

class Picture:
    def __init__(self):
        self.image = Image.new("RGBA", (16, 16))

    def dot(self, x, y, color):
        x, y = int(round(x)), int(round(y))
        if 0 <= x < 16 and 0 <= y < 16 and color:
            self.image.putpixel((x, y), tuple(color[:3]) + (255,))

    def box(self, x0, y0, x1, y1, colors):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                edge = x in (x0, x1) or y in (y0, y1)
                self.dot(x, y, OUTLINE if edge else colors[1] if x == x0 + 1 or y == y0 + 1 else
                         colors[3] if x == x1 - 1 or y == y1 - 1 else colors[2])
        return self


def cell(liquid, t):
    """A capsule of glass between two steel caps, the fluid moves inside."""
    p = Picture()
    p.box(3, 0, 12, 3, STEEL).box(3, 12, 12, 15, STEEL)
    for y in range(3, 13):
        p.dot(4, y, OUTLINE)
        p.dot(11, y, OUTLINE)
    for y in range(4, 12):
        for x in range(5, 11):
            color = liquid(x, y, t)
            p.dot(x, y, mix(color, (255, 255, 255), 0.35) if x == 5 else mix(color, (0, 0, 0), 0.3) if x == 10 else color)
    p.dot(6, 5, (255, 255, 255))
    p.dot(6, 6, (230, 236, 244))
    for x in (6, 9):  # bolts on the caps
        p.dot(x, 1, STEEL[4])
        p.dot(x, 14, STEEL[4])
    return p.image


def focus(fill, t):
    """A cut crystal held by gold claws on a small base."""
    p = Picture()
    cx, top, bottom = 7.5, 1, 11
    for y in range(top, bottom + 1):
        half = (y - top) * 1.1 + 0.6 if y < 5 else (bottom - y) * 0.85 + 0.6
        for x in range(16):
            dx = x - cx
            if abs(dx) <= half:
                edge = abs(dx) > half - 1 or y in (top, bottom)
                if edge:
                    p.dot(x, y, OUTLINE)
                    continue
                facet = 0.95 if y < 5 and dx < 0 else 0.75 if y < 5 else 0.55 if dx < 0 else 0.35
                p.dot(x, y, fill(x, y, facet, t))
    p.box(4, 12, 11, 15, GOLD)
    for x, y in ((4, 9), (4, 10), (11, 9), (11, 10), (3, 11), (12, 11)):  # the claws
        p.dot(x, y, GOLD[1] if x < 8 else GOLD[3])
    p.dot(6, 3, (255, 255, 255))
    return p.image


def coil(fill, glow, t):
    """A ring wound of the metal of the tier, the fluid of the tier glows in the middle."""
    p = Picture()
    for y in range(16):
        for x in range(16):
            dx, dy = x - 7.5, y - 7.5
            far = hypot(dx, dy)
            if far > 7.6:
                continue
            if far > 6.9 or 2.6 < far < 3.3:
                p.dot(x, y, OUTLINE)
            elif far >= 3.3:
                angle = atan2(dy, dx)
                light = 0.55 + 0.4 * -sin(angle + pi / 4) * (1 if far > 5 else 0.6)
                winding = int((angle + pi) / (2 * pi) * 12 + t * 2) % 2 == 0 and abs(far - 5.1) < 1.4
                color = fill(x, y, max(0.05, min(1.0, light)), t)
                p.dot(x, y, mix(color, (0, 0, 0), 0.35) if winding else color)
            else:
                p.dot(x, y, glow(x, y, t))
    return p.image


# ----------------------------------------------------------------------------------------------------------------- ores

def rock(palette, kind):
    """The host rock of a tier."""
    def color(x, y, t):
        value = M.noise(x, y, 3.0, kind) * 0.7 + M.noise(x, y, 1.3, kind + 7) * 0.3
        base = ramp(palette, 0.25 + value * 0.6)
        if kind == 3 and M.hashed(x, y, 3) < 0.05:  # stars in the stone of the void
            return mix(base, (200, 170, 255), 0.7)
        return base
    return color


ORE = Image.open(ASSETS / "textures/block/material_sets/dull/ore.png").convert("RGBA")


def ore_block(host, fill, t):
    image = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            r, g, b, a = ORE.getpixel((x, y))
            if a:
                light = (max(r, g, b) - 0xa1) / (0xff - 0xa1) * 0.6 + 0.35
                image.putpixel((x, y), tuple(fill(x, y, light, t)[:3]) + (255,))
            else:
                image.putpixel((x, y), tuple(host(x, y, t)[:3]) + (255,))
    return image


def raw(fill, t):
    return filled(shape_file("raw_ore"), lambda x, y, light, frame, frames: fill(x, y, light, t), 0)


# ------------------------------------------------------------------------------------------------------------ the list

ROCKS = {
    "UHV": ("Плотный базальт", [rgb(c) for c in ("16161a", "34343c", "56565f", "7c7c86", "a8a8b0")], 1),
    "UEV": ("Кора нейтронной звезды", [rgb(c) for c in ("0c0e18", "1c2236", "34405c", "566684", "8494b4")], 2),
    "UIV": ("Углерод белого карлика", [rgb(c) for c in ("3c4450", "6c7684", "9ca6b4", "c8d0dc", "eef2f8")], 4),
    "UXV": ("Камень пустоты", [rgb(c) for c in ("040308", "0c0a16", "181428", "2a2440", "443c60")], 3),
    "OpV": ("Вакуумное стекло", [rgb(c) for c in ("06081c", "10183a", "1c2c60", "34488c", "607cc0")], 5),
    "MAX": ("Первичная порода", [rgb(c) for c in ("1c0804", "3c140a", "6c2410", "a0401c", "d8743c")], 6),
    "PlV": ("Пенная порода", [rgb(c) for c in ("1c1c24", "3c3c4c", "646478", "9494a8", "c8c8d8")], 8),
}

# tier: (cell: id, English, Russian, fluid), (focus: crystal, English, Russian), (coil: metal, English, Russian, glow)
PARTS = {
    "UHV": (("antiproton_trap", "Antiproton Trap", "Ловушка антипротонов", "antiproton_plasma"),
            ("polymeric_nitrogen", "Polymeric Nitrogen Focus", "Полиазотный фокус"),
            ("carbyne", "Carbyne Field Coil", "Карбиновая катушка поля", "muonic_hydrogen")),
    "UEV": (("neutron_flask", "Neutron Superfluid Flask", "Колба нейтронной жидкости", "neutron_superfluid"),
            ("coulomb_crystal", "Coulomb Crystal Focus", "Кулоновский фокус"),
            ("magnetar_iron", "Magnetar Field Coil", "Магнетарная катушка поля", "magnetar_flare")),
    "UIV": (("accretion_trap", "Accretion Plasma Trap", "Ловушка плазмы диска", "accretion_plasma"),
            ("white_dwarf_diamond", "White Dwarf Focus", "Фокус белого карлика"),
            ("monopolium", "Monopole Field Coil", "Монопольная катушка поля", "hawking_radiation")),
    "UXV": (("dark_matter_jar", "Dark Matter Jar", "Банка тёмной материи", "dark_matter"),
            ("axion_crystal", "Axion Focus", "Аксионный фокус"),
            ("cosmic_string", "String Field Coil", "Струнная катушка поля", "dark_photons")),
    "OpV": (("false_vacuum_bubble", "False Vacuum Bubble", "Пузырь ложного вакуума", "false_vacuum"),
            ("exotic_matter", "Exotic Matter Focus", "Фокус экзотической материи"),
            ("computronium", "Computronium Field Coil", "Компьютрониевая катушка поля", "liquid_information")),
    "MAX": (("dirac_sea_cell", "Dirac Sea Cell", "Ячейка моря Дирака", "dirac_sea"),
            ("primordial_crystal", "Primordial Focus", "Первичный фокус"),
            ("unified_metal", "Unified Field Coil", "Катушка единой силы", "higgs_condensate")),
    "PlV": (("liquid_time_capsule", "Liquid Time Capsule", "Капсула жидкого времени", "liquid_time"),
            ("causality_crystal", "Causality Focus", "Фокус причинности"),
            ("planckium", "Planckium Field Coil", "Планкиевая катушка поля", "zero_point_energy")),
}

HAFNON = [rgb(c) for c in ("2c1c0c", "6c4c24", "b08c54", "e4c88c", "fff4d8")]
OGANESSITE = [rgb(c) for c in ("101418", "2c3c48", "5c7c90", "a0c0d4", "f0fcff")]

# tier: three ores: id of the mineral, the ore and its raw piece in English and Russian, filling
ORES = {
    "UHV": [("hafnon", "Hafnon Ore", "Raw Hafnon", "Руда (Хафнон)", "Сырьё (Хафнон)", colored(HAFNON)),
            ("flerovite", "Flerovite Ore", "Raw Flerovite", "Руда (Флеровит)", "Сырьё (Флеровит)",
             material("flerovium_298")),
            ("oganessite", "Oganessite Ore", "Raw Oganessite", "Руда (Оганессит)", "Сырьё (Оганессит)",
             colored(OGANESSITE))],
    "UEV": [("star_magnetite", "Star Magnetite Ore", "Raw Star Magnetite", "Руда (Звёздный магнетит)",
             "Сырьё (Звёздный магнетит)", material("magnetar_iron")),
            ("strangelet", "Strangelet Ore", "Raw Strangelets", "Странлетовая руда", "Сырьё (Странлеты)",
             material("strange_matter")),
            ("coulomb_vein", "Coulomb Vein", "Raw Coulomb Crystal", "Кулоновская жила",
             "Сырьё (Кулоновский кристалл)", material("coulomb_crystal"))],
    "UIV": [("dwarf_kimberlite", "Dwarf Kimberlite", "Raw Dwarf Kimberlite", "Кимберлит белого карлика",
             "Сырьё (Кимберлит белого карлика)", material("white_dwarf_diamond")),
            ("monopole", "Monopole Ore", "Raw Monopoles", "Монопольная руда", "Сырьё (Монополи)",
             material("monopolium")),
            ("hypernuclear", "Hypernuclear Ore", "Raw Hypernuclei", "Гиперядерная руда", "Сырьё (Гиперядра)",
             material("hypernuclear_metal"))],
    "UXV": [("axionite", "Axionite Ore", "Raw Axionite", "Руда (Аксионит)", "Сырьё (Аксионит)",
             material("axion_crystal")),
            ("string_vein", "String Vein", "Raw String", "Струнная жила", "Сырьё (Струна)", material("cosmic_string")),
            ("brane", "Brane Ore", "Raw Brane", "Руда браны", "Сырьё (Брана)", material("brane_metal"))],
    "OpV": [("holographite_vein", "Holographite Vein", "Raw Holographite", "Голографитовая жила",
             "Сырьё (Голографит)", material("holographite")),
            ("vacuum_shard", "Vacuum Shard Ore", "Raw Vacuum Shards", "Осколочная руда", "Сырьё (Осколки вакуума)",
             material("vacuum_shard")),
            ("computronium", "Computronium Ore", "Raw Computronium", "Компьютрониевая руда", "Сырьё (Компьютроний)",
             material("computronium"))],
    "MAX": [("ylem_vein", "Ylem Vein", "Raw Ylem", "Илемовая жила", "Сырьё (Илем)", material("ylem")),
            ("singularite", "Singularite Ore", "Raw Singularite", "Сингуляритовая руда", "Сырьё (Сингулярит)",
             material("singularite")),
            ("primordial", "Primordial Ore", "Raw Primordial Crystal", "Первичная руда",
             "Сырьё (Первичный кристалл)", material("primordial_crystal"))],
    "PlV": [("pasta_vein", "Nuclear Pasta Vein", "Raw Nuclear Pasta", "Жила ядерной пасты", "Сырьё (Ядерная паста)",
             material("nuclear_pasta")),
            ("chronite", "Chronite Ore", "Raw Chronite", "Руда (Хронит)", "Сырьё (Хронит)", material("time_crystal")),
            ("planckium", "Planckium Ore", "Raw Planckium", "Планкиевая руда", "Сырьё (Планкий)",
             material("planckium"))],
}


def items():
    """Id, English, Russian, frames, kind: item or block."""
    times = [i / FRAMES for i in range(FRAMES)]
    for tier in PARTS:
        (cell_id, cell_en, cell_ru, liquid), (crystal, focus_en, focus_ru), (metal, coil_en, coil_ru, glow) = PARTS[tier]
        yield cell_id, cell_en, cell_ru, [cell(fluid(liquid), t) for t in times], "item"
        yield f"{crystal}_focus", focus_en, focus_ru, [focus(material(crystal), t) for t in times], "item"
        yield (f"{metal}_field_coil", coil_en, coil_ru, [coil(material(metal), fluid(glow), t) for t in times],
               "item")
    for tier, ores in ORES.items():
        _, palette, kind = ROCKS[tier]
        host = rock(palette, kind)
        for mineral, ore_en, raw_en, ore_ru, raw_ru, fill in ores:
            yield f"{mineral}_ore", ore_en, ore_ru, [ore_block(host, fill, t) for t in times], "block"
            yield f"raw_{mineral}", raw_en, raw_ru, [raw(fill, t) for t in times], "item"


def still(frames):
    """A filling that does not move gets one frame, as the materials of the low tiers."""
    first = frames[0].tobytes()
    return frames[:1] if all(frame.tobytes() == first for frame in frames) else frames


def save():
    for name, _, _, frames, kind in items():
        path = f"block/ores/{name}" if kind == "block" else f"item/{name}"
        save_animated(still(frames), path, 3)


def sheet(file):
    from make_ulv import block as cube

    font = ImageFont.truetype("C:/Windows/Fonts/segoeui.ttf", 15)
    small = ImageFont.truetype("C:/Windows/Fonts/segoeui.ttf", 12)
    made = list(items())
    image = Image.new("RGBA", (90 + 3 * 124 + 3 * 220, 20 + len(PARTS) * 140), (198, 198, 198, 255))
    draw = ImageDraw.Draw(image)
    for row, tier in enumerate(PARTS):
        y = 18 + row * 140
        draw.text((14, y + 30), tier, font=ImageFont.truetype("C:/Windows/Fonts/segoeui.ttf", 24), fill="black")
        parts = made[row * 3:row * 3 + 3]
        ores = made[21 + row * 6:21 + row * 6 + 6]
        for column, (_, _, russian, frames, _) in enumerate(parts):
            x = 90 + column * 124
            draw.rectangle((x, y, x + 71, y + 71), fill=(139, 139, 139, 255))
            image.alpha_composite(frames[3].resize((64, 64), Image.Resampling.NEAREST), (x + 4, y + 4))
            draw.multiline_text((x, y + 76), "\n".join(textwrap.wrap(russian, 15)), font=small, fill=(60, 60, 60))
        for column in range(3):
            block_entry, raw_entry = ores[column * 2], ores[column * 2 + 1]
            x = 90 + 3 * 124 + column * 220
            side = block_entry[3][3]
            image.alpha_composite(cube(side, side, side, 3), (x, y - 4))
            draw.rectangle((x + 104, y, x + 175, y + 71), fill=(139, 139, 139, 255))
            image.alpha_composite(raw_entry[3][3].resize((64, 64), Image.Resampling.NEAREST), (x + 108, y + 4))
            draw.text((x, y + 104), block_entry[2], font=small, fill=(60, 60, 60))
        draw.text((90 + 3 * 124, y - 16), "Порода: " + ROCKS[tier][0], font=small, fill=(110, 110, 110))
    image.convert("RGB").save(file, optimize=True)


if __name__ == "__main__":
    if len(sys.argv) > 1:
        sheet(sys.argv[1])
    else:
        save()
