"""Systems on a chip for the lines that have none: the cheap way to their processors. Needs Pillow.

    python tools/textures/make_soc.py               writes the textures into the mod
    python tools/textures/make_soc.py <sheet.png>   only draws them next to the ones of the mod

In the mod every chip and wafer is the same drawing in seven shades, colored as its wafer. These are the same drawing
in the colors of the lines. Grown lines get no wafer, as the crystal chip of the mod.
"""
import sys
from colorsys import hsv_to_rgb

from PIL import Image, ImageDraw, ImageFont

from make_textures import ASSETS

ITEMS = ASSETS / "textures/item"
# the seven shades of the drawings of the mod, from dark to light
SHADES = ["5d3f21", "795236", "96614b", "b27b60", "ce9575", "ebc08a", "ffe699"]


def ramp(hue, saturation, light=1.0, top=None):
    """Seven shades as bright as those of the mod, in one hue. Muted, so that they look like a material."""
    shades = []
    for i, old in enumerate(SHADES):
        value = max(int(old[j:j + 2], 16) for j in (0, 2, 4)) / 255 * light
        r, g, b = hsv_to_rgb(hue / 360, saturation * (1 - 0.08 * i), min(1.0, value))
        shades.append("%02x%02x%02x" % (round(r * 255), round(g * 255), round(b * 255)))
    if top:
        shades[-len(top):] = top
    return shades


# line: tier of its processor, seven shades, whether it is engraved on a wafer
LINES = {
    "fungal": ("HV", ramp(42, 0.26), False),  # pressed mycelium
    "bioware": ("ZPM", ramp(155, 0.5, 0.92), False),
    "optical": ("UV", ramp(205, 0.16, 1.0, ["e8fbff"]), True),  # glass, as clear as possible
    "nucleonic": ("UHV", ramp(218, 0.48, 0.95), True),
    "pulsar": ("UEV", ramp(285, 0.42, 0.95), True),
    "horizon": ("UIV", ramp(30, 0.5, 0.45, ["c06c1c", "ffd08a"]), True),  # nearly black, a rim of gold
}

TITLES = {"fungal": "Грибной", "bioware": "Генный", "optical": "Оптический", "nucleonic": "Нуклонный",
          "pulsar": "Пульсарный", "horizon": "Горизонт"}


def rgb(value):
    return tuple(int(value[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


def recolor(source, shades):
    image = Image.open(ITEMS / f"{source}.png").convert("RGBA").crop((0, 0, 16, 16))
    table = {rgb(old)[:3]: rgb(new) for old, new in zip(SHADES, shades)}
    for y in range(16):
        for x in range(16):
            pixel = image.getpixel((x, y))
            if pixel[3]:
                image.putpixel((x, y), table[pixel[:3]])
    return image


def textures():
    for line, (_, shades, wafer) in LINES.items():
        yield f"{line}_soc", recolor("soc", shades)
        if wafer:
            yield f"{line}_soc_wafer", recolor("soc_wafer", shades)


def sheet(file):
    font = ImageFont.truetype("C:/Windows/Fonts/segoeui.ttf", 14)
    mod = ["simple_soc", "soc", "advanced_soc", "crystal_soc", "highly_advanced_soc"]
    made = dict(textures())
    image = Image.new("RGBA", (40 + 6 * 110, 400), (198, 198, 198, 255))
    draw = ImageDraw.Draw(image)
    draw.text((20, 8), "В моде:", font=font, fill="black")
    for i, name in enumerate(mod):
        icon = Image.open(ITEMS / f"{name}.png").convert("RGBA").crop((0, 0, 16, 16))
        image.alpha_composite(icon.resize((80, 80), Image.Resampling.NEAREST), (20 + i * 110, 32))
    draw.text((20, 130), "Новые, кристалл и пластина:", font=font, fill="black")
    for i, (line, (tier, _, wafer)) in enumerate(LINES.items()):
        x = 20 + i * 110
        image.alpha_composite(made[f"{line}_soc"].resize((80, 80), Image.Resampling.NEAREST), (x, 154))
        if wafer:
            image.alpha_composite(made[f"{line}_soc_wafer"].resize((80, 80), Image.Resampling.NEAREST), (x, 244))
        draw.multiline_text((x, 334), f"{TITLES[line]}\nпроцессор {tier}", font=font, fill="black")
    image.convert("RGB").save(file, optimize=True)


if __name__ == "__main__":
    if len(sys.argv) > 1:
        sheet(sys.argv[1])
    else:
        for name, image in textures():
            image.save(ITEMS / f"{name}.png", optimize=True)
