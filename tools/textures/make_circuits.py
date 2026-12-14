"""Draws all circuits from the vacuum tube to the horizon mainframe.

    python tools/textures/make_circuits.py <folder>    writes the textures into that folder

Three things can be read from every icon:
- what is inside (the core) and the color of the board: the line. The board has the colors of the one in the recipe
- the shape: chip, card, computer or cabinet, so the step in the line
- the mark in the lower right corner: the tier, in the color the mod uses for its name in tooltips
"""
import json
import sys
from pathlib import Path

from PIL import Image

import high_circuits

BASE = {
    "k": "29251f", "K": "1d1a17",  # outlines
    "G": "e7a052", "g": "a8662a", "H": "ffc58a",  # copper contacts
    "S": "d8d8d8", "s": "a8a8a8", "z": "828282", "Z": "5e5e5e",  # steel
    "m": "3d3934", "n": "56524d", "M": "2c2925",  # black chips
    "w": "ffffff",
}

# ChatFormatting colors of GTValues.VNF, darker and lighter edge
TIERS = {
    "ULV": ("2c2c2c", "606060", "808080"), "LV": ("555555", "b4b4b4", "e0e0e0"), "MV": ("1f8f8f", "4fdede", "b0ffff"),
    "HV": ("9a5c00", "f0a00c", "ffd468"), "EV": ("5a005a", "a81ca8", "d868d8"), "IV": ("2a2a9a", "5555ff", "9c9cff"),
    "LuV": ("9a2a9a", "f055f0", "ffa8ff"), "ZPM": ("941c1c", "ff5050", "ffa0a0"), "UV": ("005a5a", "0ca8a8", "58dcdc"),
    "UHV": ("5a0000", "aa0c0c", "dc5050"), "UEV": ("1c8a1c", "55ff55", "c0ffc0"), "UIV": ("004a00", "0ca00c", "50d050"),
    "UXV": ("8a7a00", "fff04a", "ffffc8"),
    # the names of these two are bold and have the colors of IV and ZPM, so they get a white rim
    "OpV": ("f4f0e4", "5555ff", "9c9cff"), "MAX": ("f4f0e4", "ff5050", "ffa0a0"),
}


def color(value):
    return tuple(int(value[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


def grid(text):
    lines = text.strip("\n").split("\n")
    assert len(lines) == 16 and all(len(line) == 16 for line in lines), [(i, len(l)) for i, l in enumerate(lines)]
    return [list(line) for line in lines]


def put(pixels, part, left, top):
    for y, line in enumerate(part):
        for x, char in enumerate(line):
            if char != ".":
                pixels[top + y][left + x] = char
    return pixels


def paint(pixels, colors, tier, mark_colors=None):
    colors = {**BASE, **colors}
    image = Image.new("RGBA", (16, 16))
    for y, line in enumerate(pixels):
        for x, char in enumerate(line):
            if char != ".":
                image.putpixel((x, y), color(colors[char]))
    # the mark of the tier: the same place on all circuits
    dark, middle, light = mark_colors or TIERS[tier]
    mark = ["ddddd", "dlmmd", "dmmmd", "ddddd"]
    names = {"d": dark, "m": middle, "l": light}
    for y, line in enumerate(mark):
        for x, char in enumerate(line):
            image.putpixel((11 + x, 12 + y), color(names[char]))
    return image


# -------------------------------------------------------------------------------------------- the lines of processors of the mod

# a: light edge, b: surface, c: shade, t: traces
BOARDS = {
    "micro": {"k": "1f4c16", "a": "9ecb95", "b": "6b9862", "c": "4f7f48", "t": "e7c300"},
    "nano": {"k": "58271e", "a": "f1e0a2", "b": "cc9e62", "c": "a87745", "t": "925e41"},
    "quantum": {"k": "064f06", "a": "6ae56a", "b": "37b237", "c": "228a22", "t": "e7d600"},
    "crystal": {"k": "322d23", "a": "96865c", "b": "736847", "c": "5a5036", "t": "d3c37f"},
    "wetware": {"k": "04106a", "a": "6a7ee5", "b": "4356b8", "c": "303f94", "t": "d2bf33"},
}
# p: light edge, q: surface, r: shade of the package of the chip
PACKAGES = {
    "micro": {"p": "9a8f8c", "q": "776c6b", "r": "574e4e"},  # grey ceramics with a golden lid
    "nano": {"p": "5d6a72", "q": "434e56", "r": "2f383e"},
    "quantum": {"p": "e8c068", "q": "b98a35", "r": "835d20"},  # gilded copper, as in a cryostat
    "crystal": {"p": "e4e4ea", "q": "bcbcc8", "r": "8e8e9e"},  # white ceramics
    "wetware": {"p": "b9d8dc", "q": "86aab2", "r": "5b7d88"},  # a glass dish
}
# C: light edge, D: front, E: shade of the case. d: inside of it
CASES = {
    "micro": {"C": "cfc5a6", "D": "b0a685", "E": "857c60", "F": "665e48", "d": "38342c"},  # beige plastic
    "nano": {"C": "7c848a", "D": "565e64", "E": "3b4247", "F": "2b3034", "d": "171c20"},
    "quantum": {"C": "b4b8b4", "D": "868c88", "E": "5d6460", "F": "454a47", "d": "141a16"},
    "crystal": {"C": "e2e4ee", "D": "b4b8c8", "E": "82869a", "F": "626679", "d": "161a30"},
    "wetware": {"C": "a99a98", "D": "7f6f6e", "E": "584a4a", "F": "423535", "d": "16323a"},
}
# 1 to 6: dark to light, l: lamps
CORES = {
    "micro": {"1": "6b4a05", "2": "94690c", "3": "c08d14", "4": "e0ae22", "5": "f5cc48", "6": "ffe88c", "l": "ffb81e"},
    "nano": {"1": "0d3a4a", "2": "17596e", "3": "2583a0", "4": "3fb0cc", "5": "6fdcec", "6": "c8fbff", "l": "52e4ee"},
    "quantum": {"1": "07300c", "2": "0c5516", "3": "16871f", "4": "22b92a", "5": "5bea4e", "6": "d2ffb4",
                "l": "45e03c"},
    "crystal": {"1": "0b2470", "2": "123fa8", "3": "1f66dc", "4": "3c94ff", "5": "86c6ff", "6": "e6f6ff",
                "l": "49a4ff"},
    "wetware": {"1": "6a1420", "2": "97222c", "3": "c23c3e", "4": "de6058", "5": "f08e7e", "6": "ffc4b0",
                "l": "ff4a3c"},
}

CHIP = """
................
...S.S.S.S.S....
..kkkkkkkkkkkk..
..kppppppppppk..
.SkpqqqqqqqqrkS.
..kpqqqqqqqqrk..
.SkpqqqqqqqqrkS.
..kpqqqqqqqqrk..
.SkpqqqqqqqqrkS.
..kpqqqqqqqqrk..
.SkpqqqqqqqqrkS.
..kpqqqqqqqqrk..
..krrrrrrrrrrk..
..kkkkkkkkkkkk..
...z.z.z.z.z....
................
"""

CARD = """
................
................
kkkkkkkkkkkkkkkk
kaaaaaaaaaaaaabk
kabbbbbbbbnnnMck
kabbbbbbbtmmmMck
kabbbbbbbbbbbbck
kabbbbbbbbnnnMck
kabbbbbbbtmmmMck
kabbbbbbbbbbbbck
kabtbtbtbtbtbbck
kbcccccccccccckk
kkkkkkkkkkkkkkkk
..HGHGHGHGHG....
..GgGgGgGgGg....
................
"""

COMPUTER = """
................
..kkkkkkkkkkkkk.
.kCCCCCCCCCCCCFk
kCCCCCCCCCCCCFFk
kCDDDDDDDDDDEFFk
kDmmmmmmmmDlEFFk
kDmddddddsDDEFFk
kDmddddddsDlEFFk
kDmddddddsDDEFFk
kDmddddddsDmEFFk
kDmddddddsDDEFFk
kDmddddddsDmEFFk
kDsssssssssDEFk.
kDEEEEEEEEEEEk..
kkkkkkkkkkkkk...
................
"""

CABINET = """
..kkkkkkkkkkkk..
.kCCCCCCCCCCCFk.
.kCCCCCCCCCCFFk.
.kCmmmmmmmmDEFk.
.kDddddddddDEFk.
.kDddddddddDEFk.
.kDddddddddDEFk.
.kDddddddddDEFk.
.kDddddddddDEFk.
.kDddddddddDEFk.
.kDddddddddDEFk.
.kDddddddddDEFk.
.kDddddddddDEFk.
.kDEEEEEEEEEEFk.
.kkkkkkkkkkkkk..
..Zk......kZ....
"""

# 6x6, the same one in the chip, on the card and in the computer. Several frames: animated
CORE = {
    "micro": [["655554", "544443", "543343", "543343", "544443", "433332"]],
    "nano": [["651541", "541431", "111111", "541541", "431431", "111111"],
             ["541651", "431541", "111111", "541541", "431431", "111111"],
             ["541541", "431431", "111111", "541651", "431541", "111111"],
             ["541541", "431431", "111111", "651541", "541431", "111111"]],
    # a superconducting loop, the current runs around
    "quantum": [[".2346.", "2....5", "2.45.4", "2.34.3", "2....2", ".2222."],
                [".2222.", "2....4", "2.45.6", "2.34.5", "3....4", ".2233."],
                [".2222.", "2....2", "3.45.2", "4.34.3", "5....3", ".6432."],
                [".4322.", "5....2", "6.45.2", "4.34.2", "3....2", ".2222."]],
    "crystal": [["..65..", ".6554.", "655443", "444332", ".4332.", "..32.."],
                ["..65..", ".6655.", "556543", "444332", ".4332.", "..32.."],
                ["..55..", ".5566.", "554663", "444362", ".4332.", "..32.."],
                ["..55..", ".5554.", "554443", "444336", ".4336.", "..36.."]],
    # two halves of a brain
    "wetware": [[".5524.", "564254", "655243", "546243", "454232", ".4313."],
                [".6635.", "665365", "666354", "656354", "565343", ".5424."]],
}

# 8x9, what stands in the cabinet
INSIDE = {
    # a tape reel, as on the first mainframes
    "micro": [
        ["ddSSSSdd", "dSzzzzSd", "SzmzzmzS", "SzzwszzS", "SzzszzzS", "SzmzzmzS", "dSzzzzsd", "ddSsssdd", "l4l5l4l2"],
        ["ddSSSSdd", "dSzmmzSd", "SzzzzzzS", "SmzwszmS", "SmzszzmS", "SzzzzzzS", "dSzmmzsd", "ddSsssdd", "l2l4l5l4"],
    ],
    # blades in a rack
    "nano": [
        ["EEEEEEEE", "dl4d5d3d", "EEEEEEEE", "dl5d2d4d", "EEEEEEEE", "dl2d5d4d", "EEEEEEEE", "dl4d3d5d", "EEEEEEEE"],
        ["EEEEEEEE", "dl2d4d5d", "EEEEEEEE", "dl4d5d2d", "EEEEEEEE", "dl5d3d4d", "EEEEEEEE", "dl3d5d4d", "EEEEEEEE"],
        ["EEEEEEEE", "dl5d3d4d", "EEEEEEEE", "dl3d4d5d", "EEEEEEEE", "dl4d2d5d", "EEEEEEEE", "dl5d4d2d", "EEEEEEEE"],
    ],
    # the plates of a cryostat, the chip hangs at the lower end
    "quantum": [
        ["ppppppqr", "dqdqdqdr", "dppppqrd", "ddqddqdd", "ddppqrdd", "dddqrddd", "d2pqqr2d", "24566542", "d243342d"],
        ["ppppppqr", "dqdqdqdr", "dppppqrd", "ddqddqdd", "ddppqrdd", "dddqrddd", "d1pqqr1d", "13455431", "d132231d"],
    ],
    "crystal": [
        ["qqdddqqr", "ddd65ddd", "dd6554dd", "d165431d", "d265432d", "d254432d", "d154321d", "dd4321dd", "pqqqqqrr"],
        ["qqdddqqr", "ddd56ddd", "dd5665dd", "d156541d", "d255442d", "d254432d", "d154321d", "dd4321dd", "pqqqqqrr"],
        ["qqdddqqr", "ddd55ddd", "dd5544dd", "d155561d", "d256642d", "d264442d", "d154321d", "dd4321dd", "pqqqqqrr"],
        ["qqdddqqr", "ddd55ddd", "dd5544dd", "d155431d", "d255432d", "d254462d", "d156621d", "dd6321dd", "pqqqqqrr"],
    ],
    # a brain in a tank
    "wetware": [
        ["pqqqqqqr", "xx5524xx", "x564254x", "x655243x", "x546243x", "xx4332xx", "xxxx32xx", "xxxy2xyx", "pqqqqqqr"],
        ["pqqqqqqr", "xx6635xx", "x665365x", "x666354x", "x656354x", "xx5443xx", "xyxx43xx", "xxxx3xxx", "pqqqqqqr"],
    ],
}

# line -> tier of the chip; every further step is one tier higher
LINES = {"micro": 2, "nano": 3, "quantum": 4, "crystal": 5, "wetware": 6}
STEPS = [("", CHIP, (5, 5)), ("_assembly", CARD, (2, 4)), ("_computer", COMPUTER, (3, 6)),
         ("_mainframe", CABINET, (3, 4))]
# ticks per frame
SPEED = {"micro": 6, "nano": 5, "quantum": 5, "crystal": 3, "wetware": 12}
# a crystal glitters, then rests for a while
REST = {"crystal": 24}
# liquid and bubbles of the tanks
LIQUIDS = {"wetware": {"x": "1d4a54", "y": "8fd0d6"}}



def processors():
    names = list(TIERS)
    for line, tier in LINES.items():
        colors = {**PACKAGES[line], **CASES[line], **CORES[line], **LIQUIDS.get(line, {})}
        for step, (suffix, shape, place) in enumerate(STEPS):
            palette = {**colors, **(BOARDS[line] if suffix == "_assembly" else {})}
            frames = INSIDE[line] if suffix == "_mainframe" else CORE[line]
            images = []
            for frame in frames:
                pixels = grid(shape)
                if suffix == "_assembly":
                    put(pixels, ["rrrrrr"] * 6, *place)
                if suffix == "":
                    put(pixels, ["rrrrrr"] * 6, *place)
                images.append(paint(put(pixels, frame, *place), palette, names[tier + step]))
            yield f"{line}_processor{suffix}", images, SPEED[line], REST.get(line)


# ------------------------------------------------------------------------------------------------------- the early circuits

EARLY = {
    # the filament flickers
    "vacuum_tube": ("ULV", {"1": "8fb4dc", "2": "c9def5", "3": "5f8ec4", "4": "9a9088", "5": "6e655e", "6": "c9c2b8",
                            "7": "ff9a2e", "8": "ffd27a", "9": "c65a14"}, ["""
.....3333.......
....3w1113......
...3w2..113.....
...3w.44.13.....
...32.45.13.....
...3w4645513....
...324785513....
...3.4785513....
...324795513....
...3.4645513....
...31.45.13.....
...kkkkkkkk.....
...knmmmmMk.....
...kmmmmmMk.....
....S.S.S.......
....z.z.z.......
""", """
.....3333.......
....3w1113......
...3w2..113.....
...3w.44.13.....
...32.45.13.....
...3w4645513....
...324875513....
...3.4885513....
...324785513....
...3.4645513....
...31.45.13.....
...kkkkkkkk.....
...knmmmmMk.....
...kmmmmmMk.....
....S.S.S.......
....z.z.z.......
"""]),
    "nand_chip": ("ULV", {}, ["""
................
................
................
....S.S.S.S.....
...kkkkkkkkkk...
...knnnnnnnMk...
...knmmmmmmMk...
...kkmsmssmMk...
...kkmmmmmmMk...
...knmmmmmmMk...
...kMMMMMMMMk...
...kkkkkkkkkk...
....S.S.S.S.....
....z.z.z.z.....
................
................
"""]),
    "microchip_processor": ("LV", {"4": "e0ae22", "5": "f5cc48", "3": "a87a12"}, ["""
................
................
...S.S.S.S.S....
..kkkkkkkkkkk...
.SknnnnnnnnMkS..
..knmmmmmmmMk...
.SknmM555MmMkS..
..knmM544MmMk...
.SknmM443MmMkS..
..knmmmmmmmMk...
.SknMMMMMMMMkS..
..kkkkkkkkkkk...
...S.S.S.S.S....
...z.z.z.z.z....
................
................
"""]),
    # soldered by hand: a resistor, a capacitor and a diode on a board of resin
    "basic_electronic_circuit": ("LV", {"k": "39241b", "a": "c5a678", "b": "9f844d", "c": "836c3d", "e": "e2c9a0",
                                        "f": "b98e5c", "1": "b0302a", "2": "d8a01c", "3": "3f6fb0", "4": "8cc4e0",
                                        "5": "d4eef8", "6": "568ca8"}, ["""
................
................
.kkkkkkkkkkkkkk.
.kaaaaaaaaaaabk.
.kab1ee1ebb45bk.
.kasf2ff1sb54ck.
.kacbbbbbcb66ck.
.kacbnnmbcb66ck.
.kasnmmMscbsbck.
.kabbccbbbccbck.
.kabbbcccccbbck.
.kbbbbbbbbbbcck.
.kcccccccccccck.
.kkkkkkkkkkkkkk.
................
................
"""]),
    "good_electronic_circuit": ("MV", {"k": "29170f", "a": "9b6f3b", "b": "76572d", "c": "54402c", "e": "e2c9a0",
                                       "f": "b98e5c", "1": "b0302a", "2": "d8a01c", "3": "3a7a38", "4": "8cc4e0",
                                       "5": "d4eef8", "6": "568ca8", "7": "b0662c", "8": "e09a58", "9": "6e3a14"}, ["""
................
kkkkkkkkkkkkkkkk
kaaaaaaaaaaaaabk
kab1ee2ebb45bbck
kasf1ff2scb54bck
kacbbbbbccb66bck
kab3ee1ebcb66bck
kasf3ff1scbsbbck
kacccbbcbbccbbck
kacnnnbcb8877bck
kacnmmbcc8779bck
kabmmMbbc7799bck
kabsbsbbcsbbsbck
kbcccccccccccckk
kkkkkkkkkkkkkkkk
................
"""]),
    # one, two and four chips on the boards of the recipes
    "basic_integrated_circuit": ("LV", {"k": "39241b", "a": "c5a678", "b": "9f844d", "c": "836c3d"}, ["""
................
................
.kkkkkkkkkkkkkk.
.kaaaaaaaaaaabk.
.kabsbsbsbsbbck.
.kaMMMMMMMMMbck.
.kaMnnnnnnMMbck.
.kaMMmsssmMMbck.
.kaMnmmmmmMMbck.
.kaMMMMMMMMMbck.
.kabsbsbsbsbbck.
.kbccccccccccck.
.kkkkkkkkkkkkkk.
...HGHGHGHG.....
...GgGgGgGg.....
................
"""]),
    "good_integrated_circuit": ("MV", {"k": "29170f", "a": "9b6f3b", "b": "76572d", "c": "54402c", "t": "c5a678"}, ["""
................
kkkkkkkkkkkkkkkk
kaaaaaaaaaaaaabk
kaMMMMbttbMMMMck
ksMnmMsbbsMnmMck
kaMsmMbttbMsmMck
ksMsmMsbbsMsmMck
kaMsmMbttbMsmMck
ksMmMMsbbsMmMMck
kaMMMMbttbMMMMck
kabtbtbbbbtbtbck
kbcccccccccccckk
kkkkkkkkkkkkkkkk
..HGHGHGHGHG....
..GgGgGgGgGg....
................
"""]),
    "advanced_integrated_circuit": ("HV", {"k": "29170f", "a": "9b6f3b", "b": "76572d", "c": "54402c", "t": "c5a678",
                                           "e": "f0f0f0", "f": "c4c4c4"}, ["""
kkkkkkkkkkkkkkkk
kaaaaaaaaaaaaabk
kMMMMMsttsMMMMMk
kMnnnMbbbbMnnnMk
kMsssMsttsMsssMk
kMmMMMbbbbMmMMMk
kMMMMMseesMMMMMk
kabtbbeeffbbtbck
kMMMMMsffsMMMMMk
kMnnnMbbbbMnnnMk
kMsssMsttsMsssMk
kMmMMMbbbbMmMMMk
kMMMMMsccsMMMMMk
kkkkkkkkkkkkkkkk
..HGHGHGHGHG....
..GgGgGgGgGg....
"""]),
}


def early():
    for name, (tier, colors, frames) in EARLY.items():
        yield name, [paint(grid(frame), colors, tier) for frame in frames], 4, None


def all_circuits():
    yield from early()
    yield from processors()
    for name, tier, colors, frames, speed in high_circuits.all_circuits():
        yield name, [paint(frame, colors, tier) for frame in frames], speed, None
    # the tier above MAX: a single circuit, its mark has all colors in turn
    frames, colors, marks = high_circuits.planck()
    yield "planck_circuit", [paint(*frame[:2], None, frame[2]) for frame in zip(frames, colors, marks)], 3, None


def main(folder):
    folder = Path(folder)
    for name, images, speed, rest in all_circuits():
        strip = Image.new("RGBA", (16, 16 * len(images)))
        for i, image in enumerate(images):
            strip.paste(image, (0, 16 * i))
        strip.save(folder / f"{name}.png", optimize=True)
        meta = folder / f"{name}.png.mcmeta"
        if len(images) > 1:
            animation = {"frametime": speed}
            if rest:
                animation["frames"] = [{"index": len(images) - 1, "time": rest}, *range(len(images))]
            meta.write_text(json.dumps({"animation": animation}, indent=2) + "\n", encoding="utf-8", newline="\n")
        elif meta.exists():
            meta.unlink()


if __name__ == "__main__":
    main(sys.argv[1])
