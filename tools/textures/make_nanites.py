"""An animation of nanites, only as a GIF: a swarm builds one part after another. Needs Pillow.

    python tools/textures/make_nanites.py nanites.gif

The parts are the grey shapes of the mod. Every pixel of a part is held by a nanite, the light of the shape decides how
bright it is. Between two parts the swarm turns into a cloud that whirls around.
"""
import sys
from math import atan2, cos, hypot, pi, sin
from random import Random

from PIL import Image, ImageDraw

from make_textures import ASSETS

SHAPES = ["gear", "ingot", "rotor", "screw", "plate", "spring"]
HOLD, MOVE = 14, 18  # frames to show a part and to go to the next one
SILVER = [(28, 30, 40), (70, 76, 92), (122, 130, 150), (176, 186, 204), (226, 234, 246), (255, 255, 255)]
GLOW = (110, 230, 255)


def ramp(value):
    value = max(0.0, min(0.9999, value)) * (len(SILVER) - 1)
    a, b = SILVER[int(value)], SILVER[int(value) + 1]
    return tuple(round(x + (y - x) * (value % 1)) for x, y in zip(a, b))


def targets(shape, count, random):
    """Places of the nanites in a part, with their light. Pixels that are left over get a second nanite."""
    image = Image.open(ASSETS / f"textures/item/material_sets/dull/{shape}.png").convert("RGBA").crop((0, 0, 16, 16))
    pixels = [((x, y), (max(image.getpixel((x, y))[:3]) - 0x38) / (0xE5 - 0x38))
              for x in range(16) for y in range(16) if image.getpixel((x, y))[3]]
    random.shuffle(pixels)
    # sorted by the angle around the middle, so that neighbours in the swarm stay neighbours in the part
    pixels.sort(key=lambda item: atan2(item[0][1] - 7.5, item[0][0] - 7.5))
    return [pixels[i * len(pixels) // count] for i in range(count)]


def ease(t):
    return t * t * (3 - 2 * t)


def frames():
    random = Random(42)
    count = 120
    places = [targets(shape, count, random) for shape in SHAPES]
    phases = [random.random() for _ in range(count)]
    result = []
    for step, shape in enumerate(SHAPES):
        start, end = places[step], places[(step + 1) % len(SHAPES)]
        for frame in range(HOLD + MOVE):
            image = Image.new("RGBA", (16, 16))
            light = {}
            for i in range(count):
                (x0, y0), l0 = start[i]
                (x1, y1), l1 = end[i]
                if frame < HOLD:
                    # a part: still, but a light runs over it now and then
                    scan = max(0.0, 1 - abs((x0 + y0) / 30 - frame / HOLD * 1.6 + 0.3) * 10)
                    twinkle = 0.5 if (i * 7 + frame) % 23 == 0 else 0
                    x, y, value, glow = x0, y0, l0 * 0.85 + 0.05, max(scan * 0.4, twinkle)
                else:
                    t = (frame - HOLD) / MOVE
                    # leave the shape, whirl around the middle, find the place in the next one
                    late = ease(min(1.0, max(0.0, (t - phases[i] * 0.35) / 0.65)))
                    lift = sin(pi * late)
                    x, y = x0 + (x1 - x0) * late, y0 + (y1 - y0) * late
                    angle = atan2(y - 7.5, x - 7.5) + lift * (1.4 + phases[i])
                    radius = hypot(x - 7.5, y - 7.5) * (1 - 0.35 * lift) + lift * 2.2 * sin(phases[i] * 9 + t * 6)
                    x, y = 7.5 + radius * cos(angle), 7.5 + radius * sin(angle)
                    # most of them are silver in flight, only some carry a light
                    value = (l0 + (l1 - l0) * late) * (1 - 0.3 * lift) + 0.1 * lift
                    glow = lift * (0.85 if phases[i] < 0.22 else 0.12)
                place = (int(round(x)) % 16, int(round(y)) % 16)
                if place not in light or light[place][0] < value:
                    light[place] = (value, glow)
            for place, (value, glow) in light.items():
                color = ramp(value)
                color = tuple(round(c + (g - c) * glow) for c, g in zip(color, GLOW))
                image.putpixel(place, color + (255,))
            result.append(image)
    return result


def slot(picture, scale):
    size = 16 * scale
    back = Image.new("RGBA", (size + 2 * scale, size + 2 * scale), (139, 139, 139, 255))
    draw = ImageDraw.Draw(back)
    draw.rectangle((0, 0, size + 2 * scale - 1, scale - 1), fill=(55, 55, 55, 255))
    draw.rectangle((0, 0, scale - 1, size + 2 * scale - 1), fill=(55, 55, 55, 255))
    draw.rectangle((scale, size + scale, size + 2 * scale - 1, size + 2 * scale - 1), fill=(255, 255, 255, 255))
    draw.rectangle((size + scale, scale, size + 2 * scale - 1, size + 2 * scale - 1), fill=(255, 255, 255, 255))
    back.alpha_composite(picture.resize((size, size), Image.Resampling.NEAREST), (scale, scale))
    return back


def main(file):
    pictures = []
    for picture in frames():
        sheet = Image.new("RGBA", (440, 300), (198, 198, 198, 255))
        sheet.alpha_composite(slot(picture, 16), (10, 10))
        # as large as in the inventory with the interface scale 2 and 4
        sheet.alpha_composite(slot(picture, 2), (330, 40))
        sheet.alpha_composite(slot(picture, 4), (330, 110))
        pictures.append(sheet.convert("RGB"))
    pictures[0].save(file, save_all=True, append_images=pictures[1:], duration=50, loop=0)


if __name__ == "__main__":
    main(sys.argv[1])
