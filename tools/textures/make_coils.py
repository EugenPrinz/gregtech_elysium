"""Draws the coils and the hull that the mod has no tier for. Needs Pillow.

    python tools/textures/make_coils.py            writes the textures into src/main/resources
    python tools/textures/make_coils.py sheet.png  also draws a sheet with all tiers

The eight heating coils of the mod are the ones from LV to UV. New are ULV and everything from UHV to PlV, every one wound
from a material of its tier. The same for the voltage coils, which end at UV, too. The hull is only missing for PlV.
"""
import sys
from colorsys import hsv_to_rgb
from math import pi, sin

from PIL import Image, ImageDraw

import make_planck
from make_planck import mix, nuclear_pasta, ramp, rgb
from make_textures import ASSETS, save, write_json
from make_tiers import MATERIALS, TIERS, colors, fibers

COILS = "block/casings/coils/machine_coil_"


def filling(name):
    """The filling of a material from make_tiers.py, standing still."""
    for entries in MATERIALS.values():
        for entry in entries:
            if entry[0] == name:
                return lambda x, y, light: entry[4](x, y, light, 0)
    raise KeyError(name)


WROUGHT_IRON = fibers(colors("1a1614", "46403c", "7a726c", "aaa29a", "dcd6ce"),
                      colors("24180e", "5c4630", "8c7250", "bca27c", "ece0c8"), 1.4, 2)

# tier -> id, filling, color of the glow
HEATING = {
    "ULV": ("wrought_iron", lambda x, y, light: WROUGHT_IRON(x, y, light, 0), "c8401c"),
    "UHV": ("flerovium_298", filling("flerovium_298"), "ffb04c"),
    "UEV": ("magnetar_iron", filling("magnetar_iron"), "78beff"),
    "UIV": ("monopolium", filling("monopolium"), "ff9cc0"),
    "UXV": ("cosmic_string", filling("cosmic_string"), "96dcff"),
    "OpV": ("holographite", filling("holographite"), "6ef0ff"),
    "MAX": ("ylem", filling("ylem"), "ffd078"),
    "PlV": ("nuclear_pasta", lambda x, y, light: nuclear_pasta(x, y, light, 0, 12), "d8c8ff"),
}
EXISTING = {"LV": "cupronickel", "MV": "kanthal", "HV": "nichrome", "EV": "rtm_alloy", "IV": "hssg", "LuV": "naquadah",
            "ZPM": "trinium", "UV": "tritanium"}


def load(path):
    return Image.open(ASSETS / f"textures/{path}.png").convert("RGBA")


def winding(suffix):
    """Where the wire is: everything that has another color on every coil of the mod. With the light on it."""
    pictures = [load(f"{COILS}{name}{suffix}") for name in ("cupronickel", "kanthal", "trinium")]
    light = load(f"{COILS}superconductor{suffix}")
    places = {}
    for x in range(light.width):
        for y in range(light.height):
            if len({picture.getpixel((x, y)) for picture in pictures}) == 3:
                places[x, y] = sum(light.getpixel((x, y))[:3]) / 3
    low, high = min(places.values()), max(places.values())
    return {place: (value - low) / (high - low) for place, value in places.items()}


def heating_coil(fill, glow, suffix):
    """The coil and what shines on it when it's hot."""
    picture = load(f"{COILS}cupronickel{suffix}")
    hot = Image.new("RGBA", picture.size)
    # iron only gets red hot
    white = 0.3 if glow == HEATING["ULV"][2] else 1
    shine = [mix((20, 8, 8), rgb(glow), 0.35), rgb(glow), mix(rgb(glow), (255, 220, 160), 0.6 * white),
             mix(rgb(glow), (255, 255, 255), white)]
    for (x, y), light in winding(suffix).items():
        picture.putpixel((x, y), tuple(fill(x % 16, y % 16, 0.12 + light * 0.75)) + (255,))
        hot.putpixel((x, y), ramp(shine, 0.15 + light * 0.75) + (255,))
    return picture, hot


def voltage_coil(fill, core):
    """The shape of the mod's voltage coil: the wire gets the filling, the iron core another color."""
    shape = load("item/lv_voltage_coil")
    # the wire is everything that is different on the coil of the next tier
    other = load("item/mv_voltage_coil")
    picture = Image.new("RGBA", (16, 16))
    for x in range(16):
        for y in range(16):
            pixel = shape.getpixel((x, y))
            if pixel[3]:
                light = min(1.0, max(0.0, (sum(pixel[:3]) / 3 - 26) / 190))
                wire = pixel != other.getpixel((x, y))
                picture.putpixel((x, y), (tuple(fill(x, y, light * 0.9)) if wire else ramp(core, light)) + (255,))
    return picture


CORES = {"UHV": colors("1c1c20", "5c5c66", "a0a0ac", "f0f0f6"), "UEV": colors("04140e", "12503a", "2c9c74", "a0f0d0"),
         "UIV": colors("241404", "7c4c08", "dc9c20", "fff0a0"), "UXV": colors("14040a", "501020", "98283c", "f09ca8"),
         "OpV": colors("14041c", "4c1064", "a028b8", "f0a0ff"), "MAX": colors("0c0a14", "2c2640", "5c5480", "bcb4dc"),
         "PlV": colors("28242e", "78748a", "c4c0d4", "ffffff")}


# ------------------------------------------------------------------------------------------------------------ the PlV hull

HULL = """
ABBBBBBBBBBBBBBC
BDeeeeeeeeeeeeDC
BeAooooooooooBeC
BeoooooppoooooeC
BeooooppppooooeC
BeoooppoopqoooeC
BeooppoppoqqooeC
BeoppopWWpoqqoeC
BeoppopWWpoqqoeC
BeooppoppoqqooeC
BeoooppoopqoooeC
BeooooppqqooooeC
BeoooooqqoooooeC
BeBooooooooooCeC
BDeeeeeeeeeeeeDC
CCCCCCCCCCCCCCCD
""".strip("\n").split("\n")
LID = """
ABBBBBBBBBBBBBBC
BDeeeeeeeeeeeeDC
BeABBBBBBBBBBCeC
BeBooooooooooCeC
BeBoppppppppoCeC
BeBopoooooopoCeC
BeBopoqqqqopoCeC
BeBopoqWWqopoCeC
BeBopoqWWqopoCeC
BeBopoqqqqopoCeC
BeBopoooooopoCeC
BeBoppppppppoCeC
BeBooooooooooCeC
BeCCCCCCCCCCCDeC
BDeeeeeeeeeeeeDC
CCCCCCCCCCCCCCCD
""".strip("\n").split("\n")


def hull(rows, frame, frames=12):
    """Pale like the rim of the Planck circuit, with the same mesh behind black glass."""
    def shade(hue, saturation, value):
        return tuple(round(channel * 255) for channel in hsv_to_rgb(hue % 1, saturation, value))

    plain = {"A": rgb("f6f4fb"), "B": rgb("d8d4e4"), "C": rgb("9c97b0"), "D": rgb("6a6580"), "e": rgb("3c384c"),
             "o": rgb("0c0a14"), "W": (255, 255, 255)}
    picture = Image.new("RGBA", (16, 16))
    for y, line in enumerate(rows):
        for x, char in enumerate(line):
            if char in "pq":
                turn = frame / frames + (x + y) / 30
                beat = 0.62 + 0.18 * sin(2 * pi * (frame / frames + (x - y) / 12))
                color = shade(turn + (0.5 if char == "q" else 0), 0.45, beat)
            else:
                color = plain[char]
            picture.putpixel((x, y), color + (255,))
    return picture


def main():
    for tier, (name, fill, glow) in HEATING.items():
        for suffix in ("", "_ctm"):
            cold, hot = heating_coil(fill, glow, suffix)
            save(cold, f"{COILS}{name}{suffix}.png")
            save(hot, f"{COILS}{name}_bloom{suffix}.png")
        base = f"gtceu:{COILS}{name}"
        for suffix, data in (("", {"connection_texture": f"{base}_ctm"}),
                             ("_bloom", {"connection_texture": f"{base}_bloom_ctm", "bloom": True}),
                             ("_bloom_ctm", {"bloom": True})):
            write_json({"gtceu": data}, ASSETS / f"textures/{COILS}{name}{suffix}.png.mcmeta")
        if tier != "ULV":
            save(voltage_coil(fill, CORES[tier]), f"item/{tier.lower()}_voltage_coil.png")

    for side, rows in (("side", HULL), ("top", LID), ("bottom", LID)):
        make_planck.save_animated([hull(rows, frame) for frame in range(12)], f"block/casings/voltage/plv/{side}", 4)


def sheet(file):
    from make_ulv import block

    tiers = [*TIERS, "PlV"]
    image = Image.new("RGBA", (16 * 106 + 12, 560), (198, 198, 198, 255))
    draw = ImageDraw.Draw(image)
    for column, tier in enumerate(tiers):
        x = 8 + column * 106
        name = HEATING[tier][0] if tier in HEATING else EXISTING[tier]
        cold, hot = load(COILS + name), load(COILS + name)
        hot.alpha_composite(load(f"{COILS}{name}_bloom"))
        draw.text((x, 6), f"{tier} {'new' if tier in HEATING else ''}", fill="black")
        image.alpha_composite(block(cold, cold, cold, 3), (x, 20))
        image.alpha_composite(block(hot, hot, hot, 3), (x, 130))
        image.alpha_composite(load(f"item/{tier.lower()}_voltage_coil").resize((80, 80), Image.Resampling.NEAREST), (x + 8, 250))
        side, top = (load(f"block/casings/voltage/{tier.lower()}/{part}").crop((0, 0, 16, 16)) for part in ("side", "top"))
        image.alpha_composite(block(side, side, top, 3), (x, 350))
    image.save(file)


if __name__ == "__main__":
    main()
    if len(sys.argv) > 1:
        sheet(sys.argv[1])
