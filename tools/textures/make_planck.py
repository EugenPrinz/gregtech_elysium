"""Draws materials and fluids of the PlV tier. Needs Pillow.

    python tools/textures/make_planck.py            writes the textures and models into src/main/resources
    python tools/textures/make_planck.py file.gif   also draws an animated sheet

Both materials are icon sets with colors of their own, so the materials themselves have to be white. Their shapes are the
grey ones of the mod, only what fills them is new: it moves, and differently for each material.
"""
import sys
from math import cos, hypot, log, pi, sin
from random import Random

from PIL import Image, ImageDraw

from make_textures import ASSETS, save, write_json

ITEMS = "item/material_sets"


def rgb(value):
    return tuple(int(value[i:i + 2], 16) for i in (0, 2, 4))


def ramp(colors, value):
    """A color between the given ones, value from 0 to 1."""
    value = max(0.0, min(0.9999, value)) * (len(colors) - 1)
    first, second = colors[int(value)], colors[int(value) + 1]
    return tuple(round(a + (b - a) * (value % 1)) for a, b in zip(first, second))


def mix(first, second, part):
    return tuple(round(a + (b - a) * part) for a, b in zip(first, second))


# -------------------------------------------------------------------------------------------------------------- materials

PASTA_COLD = [rgb(c) for c in ("0c0824", "241868", "4a46c0", "8aa0f4", "dcecff", "ffffff")]
PASTA_WARM = [rgb(c) for c in ("16061e", "4a1254", "9a3a98", "dc7cc8", "ffd4ee", "ffffff")]


def nuclear_pasta(x, y, light, frame, frames):
    """The crust of a neutron star: threads of neutrons and protons that slowly slide along each other."""
    turn = 2 * pi * frame / frames
    thread = sin((x * 0.75 + y * 1.25 + 1.1 * sin(y * 0.7 + x * 0.2)) * 1.25 - turn)
    color = mix(ramp(PASTA_COLD, light), ramp(PASTA_WARM, light), max(0.0, -thread) ** 0.7)
    # the edge between two threads glows
    return mix(color, (214, 236, 255), 0.55) if abs(thread) < 0.22 and light > 0.35 else color


CRYSTAL_DAY = [rgb(c) for c in ("2a1204", "8a420c", "e08c20", "ffd066", "fff4c8", "ffffff")]
CRYSTAL_NIGHT = [rgb(c) for c in ("041a22", "0c5664", "1ca4ac", "62e0dc", "d0fff8", "ffffff")]


def time_crystal(x, y, light, frame, frames):
    """Facets change their color one after another and come back to it only every second time."""
    facet = (x + y) // 4 + (x - y + 16) // 5 * 3
    phase = (frame / frames + facet * 0.37) % 1
    part = 0.5 - 0.5 * cos(2 * pi * phase)
    part = part * part * (3 - 2 * part)
    flash = max(0.0, 1 - abs(part - 0.5) * 7)
    return mix(mix(ramp(CRYSTAL_DAY, light), ramp(CRYSTAL_NIGHT, light), part), (255, 255, 255), flash * 0.45)


# material -> the filling, the mod's icon set with the shapes, the shapes, ticks per frame
METAL = ["ingot", "ingot_double", "plate", "plate_double", "plate_dense", "nugget", "dust", "dust_small", "dust_tiny",
         "rod", "rod_long", "bolt", "screw", "ring", "round", "gear", "gear_small", "foil", "spring", "spring_small",
         "rotor", "turbine_blade", "wire_fine"]
CRYSTAL = ["gem", "gem_chipped", "gem_flawed", "gem_flawless", "gem_exquisite", "lens", "plate", "dust", "dust_small",
           "dust_tiny", "rod", "rod_long", "bolt", "screw", "gear", "gear_small"]
SETS = {"nuclear_pasta": (nuclear_pasta, "dull", METAL, 3), "time_crystal": (time_crystal, "dull", CRYSTAL, 3)}
FRAMES = 12
# Only these shapes move. The game copies every moving texture again and again, even if nobody looks at it
MOVING = {"ingot", "ingot_double", "gem", "gem_flawless", "gem_exquisite", "lens", "plate", "dust", "gear", "rotor"}
# the set with the cut of the crystal
GEMS = "emerald"


def filled(shape, fill, frame):
    image = Image.new("RGBA", (16, 16))
    grey = shape.convert("RGBA")
    # the greys go from 0x38 to 0xe5
    lights = {(x, y): min(1.0, max(0.0, (max(grey.getpixel((x, y))[:3]) - 0x38) / (0xE5 - 0x38)))
              for x in range(16) for y in range(16) if grey.getpixel((x, y))[3]}
    # some shapes of the mod are almost white. All get the same brightness, or the pattern drowns in the light
    average = min(0.9, max(0.1, sum(lights.values()) / len(lights)))
    power = max(1.0, log(0.4) / log(average))
    for (x, y), light in lights.items():
        color = fill(x, y, light ** power * 0.85, frame, FRAMES)
        image.putpixel((x, y), color + (grey.getpixel((x, y))[3],))
    return image


def block(fill, frame):
    """The storage block: the filling behind a frame that is lighter at the top left."""
    shape = Image.new("RGBA", (16, 16))
    for x in range(16):
        for y in range(16):
            edge = min(x, y, 15 - x, 15 - y)
            light = 0.62 + (6 - x - y) / 60
            if edge == 0:
                light = 0.75 if x == 0 or y == 0 else 0.12
                light = 0.4 if x + y == 15 else light
            elif edge == 1:
                light = 0.3 if x == 1 or y == 1 else 0.7
            grey = round(0x38 + light * (0xE5 - 0x38))
            shape.putpixel((x, y), (grey, grey, grey, 255))
    return filled(shape, fill, frame)


# ----------------------------------------------------------------------------------------------------------------- fluids

FLUID_FRAMES = 32


def wave(x, y, turn, *parts):
    """Noise that fits together at all edges and in time: every part is x waves, y waves, turns, phase."""
    return sum(sin(2 * pi * (a * x + b * y) / 16 + c * turn + d) for a, b, c, d in parts) / len(parts)


PLASMA = [rgb(c) for c in ("7a1402", "c43408", "ff7a18", "ffb83c", "ffe48c", "fffbe8")]
QUARKS = [rgb(c) for c in ("ff3c50", "3cf07c", "4c8cff")]


def quark_gluon_plasma():
    """White hot, and full of free quarks in their three colors."""
    random = Random(5)
    quarks = [(random.random() * 16, random.random() * 16, random.choice((-1, 1)), random.choice((-1, 0, 1)),
               random.random() * 6, QUARKS[i % 3]) for i in range(9)]
    frames = []
    for frame in range(FLUID_FRAMES):
        turn = 2 * pi * frame / FLUID_FRAMES
        image = Image.new("RGBA", (16, 16))
        for x in range(16):
            for y in range(16):
                bend = 1.6 * wave(x, y, turn, (1, 0, 1, 0.5), (0, 1, -1, 2))
                heat = wave(x + bend, y - bend, turn, (1, 1, 1, 0), (2, -1, -1, 1.3), (-1, 2, 2, 4), (1, -3, 1, 2.2))
                image.putpixel((x, y), ramp(PLASMA, 0.58 + heat * 0.62) + (255,))
        for x, y, step_x, step_y, phase, color in quarks:
            cx = x + 16 * step_x * frame / FLUID_FRAMES + 1.5 * sin(turn + phase)
            cy = y + 16 * step_y * frame / FLUID_FRAMES + 1.5 * cos(turn * 2 + phase)
            for dx, dy, part in ((0, 0, 1), (1, 0, 0.45), (-1, 0, 0.45), (0, 1, 0.45), (0, -1, 0.45)):
                place = (int(cx + dx) % 16, int(cy + dy) % 16)
                image.putpixel(place, mix(image.getpixel(place)[:3], color, part) + (255,))
        frames.append(image)
    return frames


FOAM_DEEP = [rgb(c) for c in ("06040e", "120c26", "241a48")]
FOAM_WALL = [rgb(c) for c in ("7c6cf0", "5cc8f0", "8cf0b4", "f4e48c", "f09cc4", "b48cf8", "7c6cf0")]


def quantum_foam():
    """Space at the Planck length: bubbles appear, press against each other and are gone again."""
    random = Random(11)
    bubbles = [(random.random() * 16, random.random() * 16, random.random() * 2 * pi, random.choice((1, 1, 2)))
               for _ in range(11)]
    frames = []
    for frame in range(FLUID_FRAMES):
        turn = 2 * pi * frame / FLUID_FRAMES
        image = Image.new("RGBA", (16, 16))
        for x in range(16):
            for y in range(16):
                distances = []
                for i, (bx, by, phase, speed) in enumerate(bubbles):
                    cx, cy = bx + 1.2 * sin(turn + phase), by + 1.2 * cos(turn + phase * 2)
                    dx, dy = abs(x - cx) % 16, abs(y - cy) % 16
                    size = 2.2 + 2 * sin(turn * speed + phase)
                    distances.append((hypot(min(dx, 16 - dx), min(dy, 16 - dy)) - size, i))
                distances.sort()
                (first, bubble), second = distances[0], distances[1][0]
                wall = second - first
                depth = 0.5 + 0.5 * wave(x, y, turn, (1, 1, 1, 0), (1, -2, -1, 2))
                color = ramp(FOAM_DEEP, depth)
                if wall < 1.5:
                    shine = ramp(FOAM_WALL, (bubble * 0.37 + frame / FLUID_FRAMES) % 1)
                    color = mix(shine, color, max(0.0, wall - 0.5))
                elif first < -2.2 and int(x * 7 + y * 13 + bubble) % 5 == 0:
                    color = mix(color, (255, 255, 255), 0.6)
                image.putpixel((x, y), color + (255,))
        frames.append(image)
    return frames


FLUIDS = {"quark_gluon_plasma": (quark_gluon_plasma, 2), "quantum_foam": (quantum_foam, 3)}


# ----------------------------------------------------------------------------------------------------------------- output

def save_animated(frames, path, time):
    if len(frames) == 1:
        (ASSETS / f"textures/{path}.png.mcmeta").unlink(missing_ok=True)
        return save(frames[0], f"{path}.png")
    strip = Image.new("RGBA", (16, 16 * len(frames)))
    for i, frame in enumerate(frames):
        strip.paste(frame, (0, 16 * i))
    save(strip, f"{path}.png")
    write_json({"animation": {"frametime": time}}, ASSETS / f"textures/{path}.png.mcmeta")


def shape_file(shape, source="dull"):
    """The grey shape of the mod."""
    file = ASSETS / f"textures/{ITEMS}/{GEMS if shape.startswith('gem') else source}/{shape}.png"
    if not file.exists():
        file = ASSETS / f"textures/{ITEMS}/{source}/{shape}.png"
    return Image.open(file).convert("RGBA").crop((0, 0, 16, 16))


def block_model(name):
    path = f"block/material_sets/{name}/block"
    write_json({"parent": "minecraft:block/cube_all", "textures": {"all": f"gtceu:{path}"}}, ASSETS / f"models/{path}.json")


def main():
    for name, (fill, source, shapes, time) in SETS.items():
        for shape in shapes:
            grey = shape_file(shape, source)
            save_animated([filled(grey, fill, frame) for frame in range(FRAMES if shape in MOVING else 1)],
                          f"{ITEMS}/{name}/{shape}", time)
            write_json({"parent": "item/generated", "textures": {"layer0": f"gtceu:{ITEMS}/{name}/{shape}"}},
                       ASSETS / f"models/{ITEMS}/{name}/{shape}.json")
        save_animated([block(fill, frame) for frame in range(FRAMES)], f"block/material_sets/{name}/block", time)
        block_model(name)
    for name, (draw, time) in FLUIDS.items():
        save_animated(draw(), f"block/fluids/fluid.{name}", time)


# ------------------------------------------------------------------------------------------------------------- the sheet

def at(path, tick):
    strip = Image.open(ASSETS / f"textures/{path}.png").convert("RGBA")
    count = strip.height // 16
    time = SETS.get(path.split("/")[-2], (0, 0, 0, 2))[3] if "fluid" not in path else FLUIDS[path.split("fluid.")[1]][1]
    frame = tick // time % count
    return strip.crop((0, 16 * frame, 16, 16 * frame + 16))


def sheet(file):
    from make_ulv import block as cube

    pictures = []
    for tick in range(0, 72, 2):
        image = Image.new("RGBA", (1090, 640), (198, 198, 198, 255))
        draw = ImageDraw.Draw(image)
        for row, (name, (_, _, shapes, _)) in enumerate(SETS.items()):
            y = 10 + row * 200
            side = at(f"block/material_sets/{name}/block", tick)
            image.alpha_composite(cube(side, side, side, 5), (10, y + 4))
            for i, shape in enumerate(shapes[:22]):
                x, top = 190 + i % 11 * 81, y + i // 11 * 92
                draw.rectangle((x, top, x + 75, top + 75), fill=(139, 139, 139, 255))
                picture = at(f"{ITEMS}/{name}/{shape}", tick).resize((64, 64), Image.Resampling.NEAREST)
                image.alpha_composite(picture, (x + 6, top + 6))
        for column, name in enumerate(FLUIDS):
            x = 10 + column * 540
            still = at(f"block/fluids/fluid.{name}", tick)
            pool = Image.new("RGBA", (48, 32))
            for i in range(6):
                pool.paste(still, (i % 3 * 16, i // 3 * 16))
            image.alpha_composite(pool.resize((288, 192), Image.Resampling.NEAREST), (x, 420))
            image.alpha_composite(cube(still, still, still, 5), (x + 305, 428))
        pictures.append(image.convert("RGB"))
    pictures[0].save(file, save_all=True, append_images=pictures[1:], duration=100, loop=0)


if __name__ == "__main__":
    main()
    if len(sys.argv) > 1:
        sheet(sys.argv[1])
