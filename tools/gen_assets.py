#!/usr/bin/env python3
"""Generates Iron Vault's textures, models, blockstates, recipes, loot tables, tags,
advancements and English lang file into src/main/resources.

Run from the repository root:  python3 tools/gen_assets.py
Requires Pillow (pip install pillow).
"""
import json
import random
import os
from PIL import Image, ImageDraw

MOD = "ironvault"
ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources")
ASSETS = os.path.join(ROOT, "assets", MOD)
DATA = os.path.join(ROOT, "data", MOD)


def write_json(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def rgb(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


# --------------------------------------------------------------------------- textures

def new(color=None):
    return Image.new("RGBA", (16, 16), rgb(color) if color else (0, 0, 0, 0))


def save(img, kind, name):
    path = os.path.join(ASSETS, "textures", kind, name + ".png")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)


# --------------------------------------------------------------------------- platinum casing
# Devices look like a 90s desktop Macintosh: a warm light-grey ("platinum") case with a soft bevel, a seam
# and vents on the sides, dark recessed screens and windows, and copper ports where cables plug in.

PLAT = "#DFD1C6"
PLAT_TOP = "#E8DDD7"
PLAT_HI = "#FDF5EF"
PLAT_LIGHT = "#EBDFD6"
PLAT_SHADE = "#CDC0B5"
PLAT_DARK = "#AEA298"
INSET_EDGE = "#B5A99E"
SEAM = "#998D83"
VENT = "#7E736C"
INK = "#383836"
INSET = "#343532"
SCREEN = "#393939"
BEZEL = "#2B2C2B"
PHOSPHOR = "#B0C29A"
PHOSPHOR_DIM = "#4F5A49"
LED_ON = "#71F144"
LED_OFF = "#6F7A68"
LED_RED = "#E23833"
LED_SOFT_GREEN = "#CEE7A1"
LED_SOFT_CYAN = "#B8E4DE"
AMBER = "#F7B253"
YELLOW = "#FECE51"
PAPER = "#F1EADB"
PAPER_MARK = "#7FC4D4"
GREY_BLOCK = "#8C8782"
PORT_RIM = "#5D3B20"
PORT = "#714A30"
PORT_ORANGE = "#F99E54"
PORT_HI = "#FFB972"
PORT_LO = "#D9803F"
COPPER = "#E89050"
COPPER_HI = "#F4AA6A"
COPPER_LO = "#B86A38"


def case(img, top=False):
    """A platinum case face: light top-left edges, shaded bottom-right edges."""
    d = ImageDraw.Draw(img)
    d.rectangle([0, 0, 15, 15], fill=rgb(PLAT_TOP if top else PLAT))
    d.line([0, 0, 15, 0], fill=rgb(PLAT_HI))
    d.line([0, 1, 0, 15], fill=rgb(PLAT_LIGHT))
    d.line([15, 1, 15, 15], fill=rgb(PLAT_SHADE))
    if top:
        d.line([1, 15, 15, 15], fill=rgb(PLAT_SHADE))
    else:
        d.line([1, 14, 14, 14], fill=rgb(PLAT_SHADE))
        d.line([0, 15, 15, 15], fill=rgb(PLAT_DARK))
    return d


def inset(d, x0, y0, x1, y1, fill=INSET):
    """A dark window set into the case: shadowed above and left, lit below and right."""
    d.line([x0 - 1, y0 - 1, x1, y0 - 1], fill=rgb(INSET_EDGE))
    d.line([x0 - 1, y0, x0 - 1, y1], fill=rgb(INSET_EDGE))
    d.line([x0, y1 + 1, x1 + 1, y1 + 1], fill=rgb(PLAT_HI))
    d.line([x1 + 1, y0, x1 + 1, y1 + 1], fill=rgb(PLAT_HI))
    d.rectangle([x0, y0, x1, y1], fill=rgb(fill))


def crt(img, d, x0, y0, x1, y1):
    """A small rounded CRT screen in a dark bezel."""
    d.rectangle([x0, y0, x1, y1], fill=rgb(BEZEL))
    for x, y in ((x0, y0), (x1, y0), (x0, y1), (x1, y1)):
        img.putpixel((x, y), rgb(PLAT_SHADE))
    d.rectangle([x0 + 1, y0 + 1, x1 - 1, y1 - 1], fill=rgb(SCREEN))
    for x, y in ((x0 + 1, y0 + 1), (x1 - 1, y0 + 1), (x0 + 1, y1 - 1), (x1 - 1, y1 - 1)):
        img.putpixel((x, y), rgb(BEZEL))
    d.line([x0 + 1, y1 + 1, x1 - 1, y1 + 1], fill=rgb(PLAT_HI))


def drive_slot(img, d, y=12):
    """The power light and floppy slot under a screen."""
    img.putpixel((3, y), rgb(LED_ON))
    d.line([9, y, 12, y], fill=rgb(INK))
    d.line([9, y + 1, 12, y + 1], fill=rgb(PLAT_HI))


def port(d, x0, y0, size=6):
    """A copper cable port: a brown socket with an orange contact."""
    x1, y1 = x0 + size - 1, y0 + size - 1
    d.rectangle([x0, y0, x1, y1], fill=rgb(PORT), outline=rgb(PORT_RIM))
    d.rectangle([x0 + 1, y0 + 1, x1 - 1, y1 - 1], fill=rgb(PORT_ORANGE))
    d.line([x0 + 1, y0 + 1, x1 - 1, y0 + 1], fill=rgb(PORT_HI))
    d.line([x0 + 1, y0 + 1, x0 + 1, y1 - 1], fill=rgb(PORT_HI))
    d.line([x0 + 2, y1 - 1, x1 - 1, y1 - 1], fill=rgb(PORT_LO))
    d.line([x1 - 1, y0 + 2, x1 - 1, y1 - 1], fill=rgb(PORT_LO))


def seam(d, y=7):
    d.line([0, y, 15, y], fill=rgb(SEAM))
    d.line([0, y + 1, 15, y + 1], fill=rgb(PLAT_LIGHT))


def pattern_window(d, x0=4):
    """A pattern behind glass: a paper sheet with its marks."""
    x1 = 15 - x0
    inset(d, x0, x0, x1, x1)
    d.rectangle([x0 + 1, x0 + 1, x1 - 1, x1 - 1], fill=rgb(PAPER))
    for y in (x0 + 2, x0 + 4):
        for x in (x0 + 2, x0 + 4):
            d.rectangle([x, y, x + 1, y], fill=rgb(PAPER_MARK))


def edge_ports(d, sides):
    """Small copper ports at the middle of the given edges ("top", "bottom", "left", "right")."""
    spots = {"top": (6, 1, 9, 2, 7, 1, 8, 1), "bottom": (6, 13, 9, 14, 7, 14, 8, 14),
             "left": (1, 6, 2, 9, 1, 7, 1, 8), "right": (13, 6, 14, 9, 14, 7, 14, 8)}
    for side in sides:
        a, b, c, e, f, g, h, i = spots[side]
        d.rectangle([a, b, c, e], fill=rgb(PORT))
        d.rectangle([f, g, h, i], fill=rgb(PORT_ORANGE))


def tex_machine_side():
    img = new()
    d = case(img)
    for y in (2, 4):
        d.line([9, y, 13, y], fill=rgb(VENT))
        d.line([9, y + 1, 13, y + 1], fill=rgb(PLAT_LIGHT))
    seam(d)
    save(img, "block", "machine_side")


def tex_machine_top():
    img = new()
    case(img, top=True)
    save(img, "block", "machine_top")


def tex_machine_back():
    """Where cables plug in: the case with a copper port."""
    img = new()
    d = case(img)
    seam(d)
    port(d, 5, 5)
    save(img, "block", "machine_back")


def tex_terminal_front():
    img = new()
    d = case(img)
    crt(img, d, 2, 2, 13, 10)
    d.line([4, 5, 9, 5], fill=rgb(PHOSPHOR))
    d.line([4, 7, 7, 7], fill=rgb(PHOSPHOR))
    drive_slot(img, d)
    save(img, "block", "terminal_front")


def tex_monitor_fronts():
    """Storage and Conversion Monitors: one big screen (what they show is drawn on it in the world); the Conversion
    Monitor's bezel is copper, for the way in and out of storage."""
    img = new()
    d = case(img)
    crt(img, d, 2, 2, 13, 12)
    save(img, "block", "storage_monitor_front")
    img = new()
    d = case(img)
    crt(img, d, 2, 2, 13, 12)
    d.rectangle([2, 2, 13, 12], outline=rgb(COPPER))
    for x, y in ((2, 2), (13, 2), (2, 12), (13, 12)):
        img.putpixel((x, y), rgb(PLAT_SHADE))
    save(img, "block", "conversion_monitor_front")


def tex_crafting_terminal_front():
    img = new()
    d = case(img)
    inset(d, 3, 3, 12, 12)
    for y in (4, 7, 10):
        for x in (4, 7, 10):
            d.rectangle([x, y, x + 1, y + 1], fill=rgb(AMBER))
    save(img, "block", "crafting_terminal_front")


def tex_pattern_terminal_front():
    img = new()
    d = case(img)
    inset(d, 3, 3, 12, 12)
    # A pattern sheet with its grid marks and a line half drawn, and a pencil writing on it: a straight
    # 45-degree pencil, two pixels wide (lit side, shaded side), from the eraser at the top right to the tip.
    d.rectangle([4, 5, 9, 11], fill=rgb(PAPER))
    for (x, y) in [(5, 6), (7, 6), (5, 8), (5, 10), (6, 10)]:
        img.putpixel((x, y), rgb(PAPER_MARK))
    parts = [("#EE9AA6", "#C76F7E"),   # eraser
             ("#D7D9DE", "#8E929C"),   # metal band
             ("#F5C431", "#C98F17"),   # yellow body
             ("#F5C431", "#C98F17"),
             ("#EBCB9B", "#BE9663")]   # sharpened wood
    for i, (lit, shade) in enumerate(parts):
        y = 4 + i
        img.putpixel((14 - y, y), rgb(lit))
        img.putpixel((15 - y, y), rgb(shade))
    img.putpixel((5, 9), rgb("#3A3B44"))                                # graphite tip
    save(img, "block", "pattern_terminal_front")


def tex_crafting_status_terminal_front():
    img = new()
    d = case(img)
    crt(img, d, 2, 2, 13, 10)
    # A job list: an icon and a progress bar per row, the top job furthest along
    for (y, icon, done) in [(4, AMBER, 5), (6, LED_SOFT_CYAN, 3), (8, PAPER, 1)]:
        img.putpixel((4, y), rgb(icon))
        d.line([6, y, 11, y], fill=rgb(PHOSPHOR_DIM))
        d.line([6, y, 5 + done, y], fill=rgb(PHOSPHOR))
    drive_slot(img, d)
    save(img, "block", "crafting_status_terminal_front")


def tex_pattern_access_terminal_front():
    img = new()
    d = case(img)
    inset(d, 3, 3, 12, 12)
    # Two providers, each with a row of pattern slots; three of the slots hold a pattern
    for row, filled in [(4, (7, 10)), (9, (7,))]:
        d.rectangle([4, row, 5, row + 2], fill=rgb(GREY_BLOCK))
        img.putpixel((4, row), rgb("#B8B2AC"))
        for x in (7, 10):
            if x in filled:
                d.rectangle([x, row, x + 1, row + 2], fill=rgb(PAPER))
                img.putpixel((x, row + 1), rgb(PAPER_MARK))
            else:
                d.rectangle([x, row, x + 1, row + 2], fill=rgb("#4A4B48"))
    save(img, "block", "pattern_access_terminal_front")


def tex_universal_terminal_front():
    img = new()
    d = case(img)
    crt(img, d, 2, 2, 13, 10)
    # Tabs down the left edge (the top one lit), and the four modes beside them
    for i, col in enumerate([AMBER, PAPER, GREY_BLOCK, PHOSPHOR]):
        img.putpixel((4, 4 + i), rgb(col))
    img.putpixel((5, 4), rgb(AMBER))
    for x in (7, 9):
        for y in (4, 6):
            img.putpixel((x, y), rgb(AMBER))                            # crafting grid
    d.rectangle([11, 4, 11, 6], fill=rgb(PAPER))                        # a pattern
    d.line([7, 8, 11, 8], fill=rgb(PHOSPHOR_DIM))                       # a job's progress
    d.line([7, 8, 9, 8], fill=rgb(PHOSPHOR))
    drive_slot(img, d)
    save(img, "block", "universal_terminal_front")


def tex_pattern_provider():
    img = new()
    d = case(img)
    # A pattern in the middle, with copper ports on every edge (it feeds machines on any side)
    pattern_window(d)
    edge_ports(d, ("top", "bottom", "left", "right"))
    save(img, "block", "pattern_provider")
    # Advanced: the stellar case, a dark window with a glowing pattern, and a port lit on every side
    img = new()
    d = case(img, top=True)
    advanced_pattern_window(img, d)
    edge_ports(d, ("top", "bottom", "left", "right"))
    save(img, "block", "advanced_pattern_provider")


def advanced_pattern_window(img, d):
    """Four patterns behind dark glass, one lit (it holds 36 and picks a face for each input)."""
    inset(d, 4, 4, 11, 11, fill="#1E1A2E")
    for x0, y0 in ((5, 5), (9, 5), (5, 9), (9, 9)):
        d.rectangle([x0, y0, x0 + 1, y0 + 1], fill=rgb(PAPER))
    d.rectangle([9, 9, 10, 10], fill=rgb(STELLAR_GLOW))


def interface_face(img, d, window, arrow_in, arrow_out, ports=("top", "bottom", "left", "right")):
    """Copper ports on every edge (pipes connect on any side) round a window with an arrow in and an arrow out."""
    edge_ports(d, ports)
    inset(d, 4, 4, 11, 11, fill=window)
    for x in range(5, 10):                       # in: pointing right, along the top
        img.putpixel((x, 6), rgb(arrow_in))
    for x, y in ((10, 6), (9, 5), (9, 7)):
        img.putpixel((x, y), rgb(arrow_in))
    for x in range(6, 11):                       # out: pointing left, along the bottom
        img.putpixel((x, 9), rgb(arrow_out))
    for x, y in ((5, 9), (6, 8), (6, 10)):
        img.putpixel((x, y), rgb(arrow_out))


def tex_interface():
    img = new()
    d = case(img)
    interface_face(img, d, INSET, LED_ON, AMBER)
    save(img, "block", "interface")
    img = new()
    d = case(img, top=True)
    interface_face(img, d, "#1E1A2E", STELLAR_GLOW, "#FFF3B0")
    save(img, "block", "advanced_interface")


def tex_slim_interface_fronts():
    """The slim Interfaces' faces: the block's window, with a port at the top and bottom like the slim provider."""
    img = new()
    d = case(img)
    interface_face(img, d, INSET, LED_ON, AMBER, ports=("top", "bottom"))
    save(img, "block", "slim_interface_front")
    img = new()
    d = case(img, top=True)
    interface_face(img, d, "#1E1A2E", STELLAR_GLOW, "#FFF3B0", ports=("top", "bottom"))
    save(img, "block", "slim_advanced_interface_front")


def tex_network_lock():
    """A brass padlock in a dark window, the same on every side."""
    img = new()
    d = case(img)
    inset(d, 3, 3, 12, 12)
    steel, steel_lo = "#C9CBCD", "#8C9096"
    for x in range(6, 10):                       # the shackle's arch
        img.putpixel((x, 4), rgb(steel))
    for y in range(5, 7):
        img.putpixel((5, y), rgb(steel))
        img.putpixel((10, y), rgb(steel_lo))
    d.rectangle([4, 7, 11, 11], fill=rgb(YELLOW))  # the body
    d.line([4, 7, 11, 7], fill=rgb("#FFE9A0"))
    d.line([4, 11, 11, 11], fill=rgb("#C98A2E"))
    d.line([11, 8, 11, 10], fill=rgb("#C98A2E"))
    for x, y in ((7, 8), (8, 8), (7, 9), (8, 9)):   # keyhole: a round hole and a slot below
        img.putpixel((x, y), rgb(INK))
    for x in (7, 8):
        img.putpixel((x, 10), rgb("#7A5A28"))
    save(img, "block", "network_lock")


def tex_slim_pattern_provider_front():
    """The slim provider's cable-side face: the provider's pattern, with a port at the top and bottom."""
    img = new()
    d = case(img)
    pattern_window(d)
    edge_ports(d, ("top", "bottom"))
    save(img, "block", "slim_pattern_provider_front")
    img = new()
    d = case(img, top=True)
    advanced_pattern_window(img, d)
    edge_ports(d, ("top", "bottom"))
    save(img, "block", "slim_advanced_pattern_provider_front")


def tex_disk_drive_front():
    """Ten bays in two columns of five: a dark slot for the disk with its light window, and a lit lip below.
    The Advanced Disk Drive's front is the dark, violet-lit version."""
    for name, advanced in (("disk_drive_front", False), ("advanced_disk_drive_front", True)):
        img = new()
        d = case(img, top=advanced)
        if advanced:
            d.rectangle([1, 1, 14, 14], fill=rgb("#4A4452"))
        bay, window, lip = ("#1E1A2E", "#6B55A8", "#5E566A") if advanced else (INK, "#55524E", PLAT_LIGHT)
        for x0 in DRIVE_COLS:
            for y0 in DRIVE_ROWS:
                d.rectangle([x0, y0, x0 + 3, y0 + 1], fill=rgb(bay))
                d.line([x0 + 4, y0, x0 + 4, y0 + 1], fill=rgb(window))
                if y0 + 2 < 14:
                    d.line([x0, y0 + 2, x0 + 4, y0 + 2], fill=rgb(lip))
        save(img, "block", name)


def tex_part_front(name, color, ring=3):
    """A part's face: a ring in its colour (where the face shows around the part's body) round a dark window."""
    img = new()
    d = case(img)
    r0, r1 = ring, 15 - ring
    d.rectangle([r0, r0, r1, r1], outline=rgb(PORT_RIM))
    d.rectangle([r0 + 1, r0 + 1, r1 - 1, r1 - 1], outline=rgb(color))
    d.rectangle([r0 + 2, r0 + 2, r1 - 2, r1 - 2], fill=rgb(INSET))
    d.rectangle([7, 7, 8, 8], fill=rgb(color))
    save(img, "block", name)


def tex_world_part_front(name, color, art, colors):
    """A Block Breaker or Placer face: a ring in its colour round a dark window holding an 8x8 picture."""
    img = new()
    d = case(img)
    d.rectangle([2, 2, 13, 13], outline=rgb(PORT_RIM))
    d.rectangle([3, 3, 12, 12], outline=rgb(color))
    d.rectangle([4, 4, 11, 11], fill=rgb(INSET))
    for y, row in enumerate(art):
        for x, c in enumerate(row):
            if c in colors:
                img.putpixel((4 + x, 4 + y), rgb(colors[c]))
    save(img, "block", name)


def tex_block_breaker_front():
    # A saw blade: a steel ring with four teeth
    tex_world_part_front("block_breaker_front", LED_RED, [
        "...hh...",
        ".hssss#.",
        ".ss..s#.",
        "hs....sh",
        "hs....s#",
        ".s#..##.",
        ".s####..",
        "...##...",
    ], {"h": "#EDEEF0", "s": "#C9CBD0", "#": "#7C7E84"})


def tex_block_placer_front():
    # A block, lit from the top left
    tex_world_part_front("block_placer_front", "#5AA0E6", [
        "........",
        ".hhhhhh.",
        ".hssssd.",
        ".hssssd.",
        ".hssssd.",
        ".hssssd.",
        ".dddddd.",
        "........",
    ], {"h": "#C8C4BE", "s": "#9C9892", "d": "#6E6A66"})


def tex_vacuum_front():
    # An intake: rings narrowing to a dark throat, lit from the top left
    tex_world_part_front("vacuum_front", "#3FBFB0", [
        "..hhhh..",
        ".h....d.",
        "h..ss..d",
        "h.s##t.d",
        "h.s##t.d",
        "h..tt..d",
        ".d....d.",
        "..dddd..",
    ], {"h": "#C9CBD0", "d": "#7C7E84", "s": "#8FE3D8", "t": "#2F8F85", "#": "#0E1414"})


def tex_ferrite_bead():
    # Sintered ferrite: a dark blue-grey with a fine grain, lighter rims where the collar's faces meet
    import random
    rnd = random.Random(7)
    base, lo, hi = rgb("#4A525E"), rgb("#363C45"), rgb("#6C7684")
    img = new("#4A525E")
    for x in range(16):
        for y in range(16):
            r = rnd.random()
            if r < 0.18:
                img.putpixel((x, y), lo)
            elif r > 0.90:
                img.putpixel((x, y), hi)
    d = ImageDraw.Draw(img)
    d.rectangle([0, 0, 15, 15], outline=rgb("#2A2F36"))
    d.line([1, 1, 14, 1], fill=rgb("#7E8896"))
    d.line([1, 1, 1, 14], fill=rgb("#7E8896"))
    save(img, "block", "ferrite_bead")


def tex_cable():
    # Smooth copper; darker rims where an arm's faces meet, a highlight just inside them
    img = new(COPPER)
    d = ImageDraw.Draw(img)
    for v in (5, 10):
        d.line([0, v, 15, v], fill=rgb(COPPER_LO))
        d.line([v, 0, v, 15], fill=rgb(COPPER_LO))
    d.line([0, 6, 15, 6], fill=rgb(COPPER_HI))
    d.line([6, 0, 6, 15], fill=rgb(COPPER_HI))
    for v in (5, 10):
        for w in (5, 10):
            img.putpixel((v, w), rgb(COPPER_LO))
    save(img, "block", "cable")
    # The junction: a copper core in a brown collar
    core = new(PORT)
    dc = ImageDraw.Draw(core)
    dc.rectangle([5, 5, 10, 10], fill=rgb(PORT), outline=rgb(PORT_RIM))
    dc.rectangle([6, 6, 9, 9], fill=rgb(COPPER))
    dc.line([6, 6, 9, 6], fill=rgb(COPPER_HI))
    dc.line([6, 6, 6, 9], fill=rgb(COPPER_HI))
    dc.line([7, 9, 9, 9], fill=rgb(COPPER_LO))
    dc.line([9, 7, 9, 9], fill=rgb(COPPER_LO))
    save(core, "block", "cable_core")


def handheld(img, d):
    """A platinum handheld with a copper antenna; returns its screen box."""
    d.line([11, 1, 11, 3], fill=rgb(COPPER))
    img.putpixel((11, 0), rgb(PORT_HI))
    d.rectangle([3, 3, 12, 15], fill=rgb(PLAT), outline=rgb("#8C8077"))
    d.line([4, 4, 11, 4], fill=rgb(PLAT_HI))
    d.line([4, 4, 4, 14], fill=rgb(PLAT_LIGHT))
    d.line([5, 14, 11, 14], fill=rgb(PLAT_SHADE))
    d.rectangle([5, 5, 10, 10], fill=rgb(SCREEN), outline=rgb(BEZEL))
    img.putpixel((5, 12), rgb(LED_ON))
    d.line([8, 12, 10, 12], fill=rgb(INK))


def tex_network_visualizer():
    """A platinum scanner on a grip: a wide dark screen showing a little network, cyan cables between coloured devices."""
    img = new()
    d = ImageDraw.Draw(img)
    d.rectangle([6, 12, 9, 15], fill=rgb(PLAT_SHADE), outline=rgb("#8C8077"))
    d.rectangle([1, 2, 14, 12], fill=rgb(PLAT), outline=rgb("#8C8077"))
    d.line([2, 3, 13, 3], fill=rgb(PLAT_HI))
    d.line([2, 3, 2, 11], fill=rgb(PLAT_LIGHT))
    d.line([3, 11, 13, 11], fill=rgb(PLAT_SHADE))
    d.rectangle([3, 4, 12, 10], fill=rgb(SCREEN), outline=rgb(BEZEL))
    cable = "#4FD8FF"
    d.line([5, 6, 10, 6], fill=rgb(cable))
    d.line([7, 6, 7, 9], fill=rgb(cable))
    d.line([7, 8, 10, 8], fill=rgb(cable))
    img.putpixel((4, 6), rgb("#4F8BFF"))
    img.putpixel((11, 6), rgb("#FF9A3C"))
    img.putpixel((11, 8), rgb("#FFE04A"))
    img.putpixel((7, 5), rgb("#5CE07A"))
    save(img, "item", "network_visualizer")


def tex_pattern_editor():
    """A platinum clipboard with a copper clip, holding a pattern sheet."""
    img = new()
    d = ImageDraw.Draw(img)
    d.rectangle([2, 2, 13, 15], fill=rgb(PLAT), outline=rgb("#8C8077"))
    d.line([3, 3, 12, 3], fill=rgb(PLAT_HI))
    d.line([3, 3, 3, 14], fill=rgb(PLAT_LIGHT))
    d.line([4, 14, 12, 14], fill=rgb(PLAT_SHADE))
    d.rectangle([4, 4, 11, 13], fill=rgb("#E8E2CF"), outline=rgb("#8A8270"))
    for y in (6, 9):
        for x in (5, 8):
            d.rectangle([x, y, x + 1, y + 1], fill=rgb("#4FD1E8"))
    d.line([5, 12, 9, 12], fill=rgb("#CFC8B2"))
    d.rectangle([5, 1, 10, 3], fill=rgb(COPPER), outline=rgb(COPPER_LO))
    d.line([6, 1, 9, 1], fill=rgb(COPPER_HI))
    save(img, "item", "pattern_editor")


def tex_portable_vault():
    """A Portable Vault: a platinum case with a carrying handle, a small terminal screen, and a disk slot below it."""
    img = new()
    d = ImageDraw.Draw(img)
    d.line([5, 0, 10, 0], fill=rgb("#8C8077"))
    d.line([5, 0, 5, 2], fill=rgb("#8C8077"))
    d.line([10, 0, 10, 2], fill=rgb("#8C8077"))
    d.rectangle([2, 2, 13, 14], fill=rgb(PLAT), outline=rgb("#8C8077"))
    d.line([3, 3, 12, 3], fill=rgb(PLAT_HI))
    d.line([3, 3, 3, 13], fill=rgb(PLAT_LIGHT))
    d.line([4, 13, 12, 13], fill=rgb(PLAT_SHADE))
    d.rectangle([4, 4, 11, 8], fill=rgb(SCREEN), outline=rgb(BEZEL))
    d.line([5, 6, 8, 6], fill=rgb(PHOSPHOR))
    d.line([4, 11, 11, 11], fill=rgb(INK))
    d.line([5, 10, 10, 10], fill=rgb(PLAT_SHADE))
    img.putpixel((11, 10), rgb(LED_ON))
    save(img, "item", "portable_vault")


def tex_wireless():
    img = new()
    d = ImageDraw.Draw(img)
    handheld(img, d)
    d.line([6, 7, 9, 7], fill=rgb(PHOSPHOR))
    d.line([6, 8, 8, 8], fill=rgb(PHOSPHOR))
    save(img, "item", "wireless_terminal")


def tex_wireless_crafting():
    img = new()
    d = ImageDraw.Draw(img)
    handheld(img, d)
    for y in (6, 8):
        for x in (6, 8):
            d.rectangle([x, y, x + 1, y + 1], fill=rgb(AMBER))
    save(img, "item", "wireless_crafting_terminal")


def tex_wireless_more():
    """The other wireless terminals: the same handheld, its screen showing what its block terminal's front shows."""
    # Pattern Encoding: a pattern sheet with a pencil beside it
    img = new()
    d = ImageDraw.Draw(img)
    handheld(img, d)
    d.rectangle([6, 6, 8, 9], fill=rgb(PAPER))
    for (x, y) in [(7, 7), (7, 8)]:
        img.putpixel((x, y), rgb(PAPER_MARK))
    img.putpixel((9, 6), rgb("#EE9AA6"))
    img.putpixel((9, 7), rgb("#F5C431"))
    img.putpixel((9, 8), rgb("#F5C431"))
    img.putpixel((9, 9), rgb("#3A3B44"))
    save(img, "item", "wireless_pattern_terminal")
    # Pattern Access: two holders, each with a row of patterns
    img = new()
    d = ImageDraw.Draw(img)
    handheld(img, d)
    for y in (6, 8):
        d.rectangle([6, y, 6, y + 1], fill=rgb(GREY_BLOCK))
        d.rectangle([8, y, 9, y + 1], fill=rgb(PAPER))
        img.putpixel((8, y + 1), rgb(PAPER_MARK))
    save(img, "item", "wireless_pattern_access_terminal")
    # Crafting Status: jobs with their progress bars
    img = new()
    d = ImageDraw.Draw(img)
    handheld(img, d)
    for (y, done) in [(6, 3), (8, 1)]:
        d.line([6, y, 9, y], fill=rgb(PHOSPHOR_DIM))
        d.line([6, y, 5 + done, y], fill=rgb(PHOSPHOR))
    img.putpixel((6, 9), rgb(AMBER))
    save(img, "item", "wireless_crafting_status_terminal")
    # Universal: the four modes, one in each corner
    img = new()
    d = ImageDraw.Draw(img)
    handheld(img, d)
    for (x, y, col) in [(6, 6, AMBER), (8, 6, PAPER), (6, 8, GREY_BLOCK), (8, 8, PHOSPHOR)]:
        d.rectangle([x, y, x + 1, y + 1], fill=rgb(col))
    save(img, "item", "wireless_universal_terminal")


def tex_power_cell():
    # Side: a tall gauge of 4 yellow bars lit from the bottom, and the red power light under them
    for charge in range(5):
        side = new()
        d = case(side)
        inset(d, 5, 1, 10, 13)
        for i in range(4):
            y = 10 - i * 3
            d.rectangle([6, y, 9, y + 1], fill=rgb(YELLOW if i < charge else "#4A4740"))
        d.line([8, 12, 9, 12], fill=rgb(LED_RED))
        save(side, "block", f"power_cell_side_{charge}")
    top = new()
    d = case(top, top=True)
    port(d, 5, 5)
    save(top, "block", "power_cell_top")


CREATIVE_BARS = ["#7A2FC4", "#9A45E0", "#BC62F2", "#E08CFF"]
CREATIVE_TRIM = "#8E3FD6"


def tex_creative_power_cell():
    # The Power Cell's case with a violet gauge that is always full, a violet light, and violet corner marks
    side = new()
    d = case(side)
    inset(d, 5, 1, 10, 13)
    for i in range(4):
        y = 10 - i * 3
        d.rectangle([6, y, 9, y + 1], fill=rgb(CREATIVE_BARS[i]))
    d.line([8, 12, 9, 12], fill=rgb(STELLAR_GLOW))
    for x in (1, 13):
        d.line([x, 2, x + 1, 2], fill=rgb(CREATIVE_TRIM))
        d.line([x, 11, x + 1, 11], fill=rgb(CREATIVE_TRIM))
    save(side, "block", "creative_power_cell_side")
    top = new()
    d = case(top, top=True)
    port(d, 5, 5)
    for x, y in ((1, 1), (13, 1), (1, 13), (13, 13)):
        d.rectangle([x, y, x + 1, y + 1], fill=rgb(CREATIVE_TRIM))
    save(top, "block", "creative_power_cell_top")


def tex_generator():
    side = new()
    d = case(side)
    for y in (4, 6, 8, 10):
        d.line([3, y, 12, y], fill=rgb(INK))
        d.line([3, y + 1, 12, y + 1], fill=rgb(PLAT_LIGHT))
    save(side, "block", "generator_side")
    for lit in (False, True):
        img = new()
        d = case(img)
        img.putpixel((3, 2), rgb(LED_ON if lit else LED_OFF))
        for y in (2, 4):
            d.line([8, y, 12, y], fill=rgb(VENT))
        inset(d, 3, 7, 12, 12)
        bars = "#6A3A1A" if lit else "#55524E"
        if lit:
            d.rectangle([4, 9, 11, 12], fill=rgb("#FF9A2E"))
            d.rectangle([5, 10, 10, 12], fill=rgb("#FFE07A"))
        for x in range(4, 12, 2):
            d.line([x, 8, x, 12], fill=rgb(bars))
        save(img, "block", "coal_generator_front_on" if lit else "coal_generator_front")


def tex_solar():
    top = new(PLAT_TOP)
    d = ImageDraw.Draw(top)
    d.rectangle([0, 0, 15, 15], outline=rgb(PLAT_SHADE))
    d.line([0, 0, 15, 0], fill=rgb(PLAT_HI))
    d.line([0, 0, 0, 15], fill=rgb(PLAT_HI))
    d.rectangle([1, 1, 14, 14], fill=rgb("#24345A"))
    for i in range(1, 15):
        for j in range(1, 15):
            if i % 5 == 0 or j % 5 == 0:
                top.putpixel((i, j), rgb("#8FA2C4"))
    for (x, y) in [(2, 2), (6, 2), (10, 2), (2, 6), (6, 6), (10, 6), (2, 10), (6, 10), (10, 10)]:
        top.putpixel((x, y), rgb("#4C6FA8"))
    save(top, "block", "solar_panel_top")
    side = new()
    d = case(side)
    d.line([0, 10, 15, 10], fill=rgb(PLAT_HI))   # the slab's top edge (only rows 10-15 are used)
    save(side, "block", "solar_panel_side")


def tex_potato_battery():
    # Potato skin: a warm tan with darker freckles and a few eyes, seeded so it never changes between runs.
    rnd = random.Random(26)
    skin = new("#C79A5B")
    for y in range(16):
        for x in range(16):
            v = rnd.random()
            if v < 0.18:
                skin.putpixel((x, y), rgb("#B5874A"))
            elif v < 0.26:
                skin.putpixel((x, y), rgb("#D6AD70"))
            elif v < 0.30:
                skin.putpixel((x, y), rgb("#9E7440"))
    for (x, y) in [(3, 4), (11, 2), (7, 9), (13, 12), (2, 13)]:
        skin.putpixel((x, y), rgb("#6E4E2A"))
        skin.putpixel((x + 1, y), rgb("#8A6436"))
    save(skin, "block", "potato_battery")


def tex_vault_chest():
    # A compact all-in-one: a small screen and a big disk slot
    front = new()
    d = case(front)
    crt(front, d, 3, 2, 12, 8)
    d.line([5, 4, 9, 4], fill=rgb(PHOSPHOR))
    d.line([5, 6, 7, 6], fill=rgb(PHOSPHOR))
    front.putpixel((3, 12), rgb(LED_ON))
    d.rectangle([6, 11, 12, 12], fill=rgb(INK))
    d.line([6, 13, 12, 13], fill=rgb(PLAT_HI))
    d.line([7, 11, 9, 11], fill=rgb("#55524E"))
    save(front, "block", "vault_chest_front")
    side = new()
    d = case(side)
    seam(d)
    save(side, "block", "vault_chest_side")
    top = new()
    d = case(top, top=True)
    d.line([5, 7, 10, 7], fill=rgb(SEAM))          # a recessed handle
    d.line([5, 8, 10, 8], fill=rgb(PLAT_HI))
    save(top, "block", "vault_chest_top")


def tex_autocrafter():
    img = new()
    d = case(img, top=True)
    inset(d, 3, 3, 12, 12)
    for y in (4, 7, 10):
        for x in (4, 7, 10):
            d.rectangle([x, y, x + 1, y + 1], fill=rgb("#6A6662"))
    d.rectangle([7, 7, 8, 8], fill=rgb(AMBER))
    save(img, "block", "autocrafter_front")


STELLAR_GLOW = "#B58CFF"


def tex_job_requester():
    """A clipboard with a checklist: three jobs ticked off in green, one still waiting."""
    img = new()
    d = case(img, top=True)
    d.rectangle([3, 2, 12, 13], fill=rgb("#8A5A34"))          # the board
    d.line([3, 13, 12, 13], fill=rgb("#6A4224"))
    d.rectangle([4, 4, 11, 12], fill=rgb(PAPER))             # the sheet
    d.rectangle([6, 1, 9, 3], fill=rgb(GREY_BLOCK))          # the clip
    d.line([6, 1, 9, 1], fill=rgb("#B8B2AC"))
    for y, ticked in [(5, True), (7, True), (9, False), (11, True)]:
        img.putpixel((5, y), rgb(LED_ON if ticked else "#B5AA98"))
        d.line([7, y, 10, y], fill=rgb("#9C948A"))
    save(img, "block", "job_requester_front")


def tex_disk_workbench():
    """Two disk slots with an arrow between them (contents move across), under a filter funnel."""
    img = new()
    d = case(img, top=True)
    for x0 in (2, 11):
        inset(d, x0, 7, x0 + 2, 10)
    body, dark, light = DISK_COLORS["copper"]
    for x in range(2, 5):
        img.putpixel((x, 8), rgb(light))
        img.putpixel((x, 9), rgb(body))
    img.putpixel((3, 9), rgb("#F4F1E6"))
    body, dark, light = DISK_COLORS["iron"]
    for x in range(11, 14):
        img.putpixel((x, 8), rgb(light))
        img.putpixel((x, 9), rgb(body))
    img.putpixel((12, 9), rgb("#F4F1E6"))
    for x in range(6, 9):                                   # the arrow
        img.putpixel((x, 8), rgb(SEAM))
    for x, y in ((8, 7), (9, 8), (8, 9)):
        img.putpixel((x, y), rgb(SEAM))
    d.line([5, 2, 10, 2], fill=rgb(AMBER))                  # the filter funnel
    d.line([6, 3, 9, 3], fill=rgb(AMBER))
    d.line([7, 4, 8, 4], fill=rgb(AMBER))
    img.putpixel((7, 5), rgb(AMBER))
    img.putpixel((8, 5), rgb("#C88A30"))
    img.putpixel((2, 13), rgb(LED_ON))
    save(img, "block", "disk_workbench_front")


def tex_advanced_autocrafter():
    """The Autocrafter's grid on a dark case, its cells lit violet, with a star in the middle."""
    img = new()
    d = case(img, top=True)
    inset(d, 2, 2, 13, 13, fill="#1E1A2E")
    for y in (4, 7, 10):
        for x in (4, 7, 10):
            d.rectangle([x, y, x + 1, y + 1], fill=rgb(STELLAR_GLOW))
    d.rectangle([7, 7, 8, 8], fill=rgb("#FFF3B0"))
    save(img, "block", "advanced_autocrafter_front")
    side = new()
    d = case(side)
    for y in (2, 4):
        d.line([9, y, 13, y], fill=rgb(VENT))
        d.line([9, y + 1, 13, y + 1], fill=rgb(PLAT_LIGHT))
    d.rectangle([2, 10, 13, 11], fill=rgb("#3A2E6E"))
    d.line([2, 10, 13, 10], fill=rgb(STELLAR_GLOW))
    seam(d)
    save(side, "block", "advanced_autocrafter_side")


def wireless_face(name, arcs, dark=False):
    """A Wireless Hub ((o)) or Client (o) side: a lamp on a mast with radio arcs either side."""
    img = new()
    d = case(img)
    glow = STELLAR_GLOW if dark else PHOSPHOR
    inset(d, 2, 2, 13, 13, fill="#1E1A2E" if dark else INSET)
    pts = [(6, 5), (5, 6), (5, 7), (6, 8)]
    if arcs > 1:
        pts += [(5, 3), (4, 4), (3, 5), (3, 6), (3, 7), (3, 8), (4, 9), (5, 10)]
    for x, y in pts:
        img.putpixel((x, y), rgb(glow))
        img.putpixel((15 - x, y), rgb(glow))
    d.rectangle([7, 6, 8, 7], fill=rgb("#FFF3B0" if dark else LED_ON))
    d.rectangle([7, 8, 8, 11], fill=rgb(PLAT_DARK))
    d.line([6, 12, 9, 12], fill=rgb(PLAT_DARK))
    save(img, "block", name)


def tex_wireless_blocks():
    wireless_face("wireless_hub_side", 2)
    wireless_face("advanced_wireless_hub_side", 2, dark=True)
    wireless_face("wireless_client_side", 1)
    wireless_face("advanced_wireless_client_side", 1, dark=True)


# Disk Drive bays: 2 columns x 5 rows on the front, each 5 px wide (4 px disk + 1 px light) and 2 px tall.
# Pixel x of each column's left edge and pixel y of each row's top edge, in front-texture space.
DRIVE_COLS = [2, 9]
DRIVE_ROWS = [1, 4, 7, 10, 13]
DRIVE_BAYS = len(DRIVE_COLS) * len(DRIVE_ROWS)
# drive_disks.png palette: a 4x2 disk face per kind at ((k % 4) * 4, (k // 4) * 2); lights on row 14; casing at (15, 15).
# "cell": another mod's storage cell (Applied Energistics 2), drawn as a grey cell with a teal label.
DRIVE_TIERS = ["copper", "iron", "gold", "diamond", "netherite", "stellar", "galactic", "cosmic", "quantum", "singularity"]
# drive_disks.png is 32x32 (UVs in models are half its pixels): 8 kinds a row, lights on row 30, casing in the corner.
DRIVE_KINDS = [f"{t}{f}" for t in DRIVE_TIERS for f in ("", "_fluid", "_energy")] + ["cell", "infinite", "infinite_fluid"]
# Chemical disks have their own palette, drive_disks_chemical.png, laid out the same way
DRIVE_CHEMICAL_KINDS = [f"{t}_chemical" for t in DRIVE_TIERS]
DRIVE_LIGHT_ROW = 30
DRIVE_PER_ROW = 8
DRIVE_LIGHTS = {"green": "#3FD14A", "amber": "#F0B030", "red": "#E8402F"}


def tex_drive_disks():
    img = Image.new("RGBA", (32, 32), rgb(BEZEL))
    for k, kind in enumerate(DRIVE_KINDS):
        x0, y0 = (k % DRIVE_PER_ROW) * 4, (k // DRIVE_PER_ROW) * 2
        if kind == "cell":
            for x in range(4):
                img.putpixel((x0 + x, y0), rgb("#6E737C"))
                img.putpixel((x0 + x, y0 + 1), rgb("#41454C"))
            img.putpixel((x0 + 1, y0 + 1), rgb("#4FC9D9"))
            img.putpixel((x0 + 2, y0 + 1), rgb("#4FC9D9"))
            continue
        if kind.startswith("infinite"):
            # Infinite Disks: a dark violet disk with a grey (cobblestone) or blue (water) label
            body, dark, light = INFINITE_COLORS
            label = FLUID_LABEL if kind.endswith("_fluid") else INFINITE_ITEM_LABEL
            for x in range(4):
                img.putpixel((x0 + x, y0), rgb(light))
                img.putpixel((x0 + x, y0 + 1), rgb(body))
            img.putpixel((x0 + 1, y0 + 1), rgb(label))
            img.putpixel((x0 + 2, y0 + 1), rgb(label))
            continue
        tier = kind.split("_")[0]
        body, dark, light = DISK_COLORS[tier]
        for x in range(4):
            img.putpixel((x0 + x, y0), rgb(light))
            img.putpixel((x0 + x, y0 + 1), rgb(body))
        if kind.endswith("_fluid"):
            # Fluid disks carry their blue label
            img.putpixel((x0 + 1, y0 + 1), rgb(FLUID_LABEL))
            img.putpixel((x0 + 2, y0 + 1), rgb(FLUID_LABEL))
        elif kind.endswith("_energy"):
            # FE disks: a red label with a spark of yellow
            img.putpixel((x0 + 1, y0 + 1), rgb(ENERGY_LABEL))
            img.putpixel((x0 + 2, y0 + 1), rgb(ENERGY_BOLT))
        else:
            img.putpixel((x0 + 1, y0 + 1), rgb("#F4F1E6"))
            img.putpixel((x0 + 2, y0 + 1), rgb("#F4F1E6"))
    for i, color in enumerate(DRIVE_LIGHTS.values()):
        img.putpixel((i, DRIVE_LIGHT_ROW), rgb(color))
    save(img, "block", "drive_disks")
    img = new(BEZEL)
    for k, kind in enumerate(DRIVE_CHEMICAL_KINDS):
        x0, y0 = (k % 4) * 4, (k // 4) * 2
        body, dark, light = DISK_COLORS[kind.split("_")[0]]
        for x in range(4):
            img.putpixel((x0 + x, y0), rgb(light))
            img.putpixel((x0 + x, y0 + 1), rgb(body))
        img.putpixel((x0 + 1, y0 + 1), rgb(CHEMICAL_LABEL))
        img.putpixel((x0 + 2, y0 + 1), rgb(CHEMICAL_BUBBLE))
    img.putpixel((15, 15), rgb(BEZEL))
    save(img, "block", "drive_disks_chemical")


def tex_circuit(name="vault_circuit", board="#2F7D3A", edge="#1C4D24", trace="#E8C04A", chip="#26282C", led="#E04040",
                pins="#C0C0C0", crystal=None):
    """A circuit board: traces, a chip with a status light, and pins top and bottom. The better circuits add a crystal."""
    img = new()
    d = ImageDraw.Draw(img)
    d.rectangle([2, 3, 13, 12], fill=rgb(board), outline=rgb(edge))
    d.line([3, 6, 12, 6], fill=rgb(trace))
    d.line([3, 9, 12, 9], fill=rgb(trace))
    d.line([6, 4, 6, 11], fill=rgb(trace))
    d.rectangle([8, 5, 11, 10], fill=rgb(chip))
    img.putpixel((9, 7), rgb(led))
    if crystal:
        # A small crystal on the left of the board: a quartz oscillator, or a shard of echo
        d.rectangle([3, 4, 4, 5], fill=rgb(crystal[0]))
        img.putpixel((3, 4), rgb(crystal[1]))
        d.rectangle([3, 10, 4, 11], fill=rgb(crystal[0]))
        img.putpixel((3, 10), rgb(crystal[1]))
    for x in (3, 5, 10, 12):
        img.putpixel((x, 2), rgb(pins))
        img.putpixel((x, 13), rgb(pins))
    save(img, "item", name)


FLUID_LABEL = "#2E62C9"
FLUID_DROP = "#A8DCFF"


CHEMICAL_LABEL = "#2F8F4E"
CHEMICAL_BUBBLE = "#C4F5B0"


def chemical_bubbles(img, x, y):
    """Three gas bubbles in a 5x5 box whose top-left is (x, y): Mekanism's chemicals."""
    for px, py in ((x + 1, y), (x + 3, y + 2), (x, y + 3), (x + 1, y + 4), (x + 4, y + 4)):
        img.putpixel((px, py), rgb(CHEMICAL_BUBBLE))
    img.putpixel((x + 3, y + 1), rgb("#FFFFFF"))


def fluid_drop(img, x, y):
    """A 4x5 droplet whose top-left column is x, with its tip on row y."""
    rows = [(1, 2), (1, 2), (0, 3), (0, 3), (1, 2)]
    for dy, (a, b) in enumerate(rows):
        for dx in range(a, b + 1):
            img.putpixel((x + dx, y + dy), rgb(FLUID_DROP))
    img.putpixel((x + 1, y + 2), rgb("#FFFFFF"))


ENERGY_LABEL = "#B8261C"
ENERGY_BOLT = "#FFD84A"


def energy_bolt(img, x, y):
    """A 4x6 lightning bolt whose top-left column is x, top row y."""
    for (dx, dy) in ((2, 0), (3, 0), (1, 1), (2, 1), (0, 2), (1, 2), (2, 2), (3, 2), (2, 3), (1, 4), (2, 4), (1, 5)):
        img.putpixel((x + dx, y + dy), rgb(ENERGY_BOLT))


INFINITE_COLORS = ("#2B2540", "#120E1E", "#8C7BD1")
INFINITE_ITEM_LABEL = "#7C7C80"


def infinity_sign(img, x, y, color):
    """An 8x3 infinity sign whose top-left is (x, y)."""
    for dx, dy in ((1, 0), (2, 0), (5, 0), (6, 0), (0, 1), (3, 1), (4, 1), (7, 1), (1, 2), (2, 2), (5, 2), (6, 2)):
        img.putpixel((x + dx, y + dy), rgb(color))


def tex_infinite_disk(name, label, sign):
    """An Infinite Disk: a dark violet disk whose label carries an infinity sign."""
    body, dark, light = INFINITE_COLORS
    img = new()
    d = ImageDraw.Draw(img)
    d.rectangle([2, 2, 13, 13], fill=rgb(body), outline=rgb(dark))
    d.line([3, 3, 12, 3], fill=rgb(light))
    d.rectangle([5, 2, 10, 6], fill=rgb("#B9BCC2"), outline=rgb("#6A6D73"))
    d.rectangle([8, 3, 9, 5], fill=rgb("#3B3D43"))
    d.rectangle([3, 7, 12, 13], fill=rgb(label), outline=rgb(dark))
    infinity_sign(img, 4, 9, sign)
    save(img, "item", name)


def tex_disk(name, body, dark, light, fluid=False, energy=False, chemical=False):
    img = new()
    d = ImageDraw.Draw(img)
    d.rectangle([2, 2, 13, 13], fill=rgb(body), outline=rgb(dark))
    d.line([3, 3, 12, 3], fill=rgb(light))
    d.rectangle([5, 2, 10, 6], fill=rgb("#B9BCC2"), outline=rgb("#6A6D73"))
    d.rectangle([8, 3, 9, 5], fill=rgb("#3B3D43"))
    if chemical:
        # Chemical disks: a green label with gas bubbles
        d.rectangle([4, 7, 11, 13], fill=rgb(CHEMICAL_LABEL), outline=rgb(dark))
        chemical_bubbles(img, 5, 8)
    elif fluid:
        # Fluid disks: a blue label with a droplet
        d.rectangle([4, 7, 11, 13], fill=rgb(FLUID_LABEL), outline=rgb(dark))
        fluid_drop(img, 6, 8)
    elif energy:
        # FE disks: a red label with a lightning bolt
        d.rectangle([4, 7, 11, 13], fill=rgb(ENERGY_LABEL), outline=rgb(dark))
        energy_bolt(img, 6, 7)
    else:
        d.rectangle([4, 8, 11, 12], fill=rgb("#F4F1E6"), outline=rgb(dark))
        d.line([5, 10, 10, 10], fill=rgb("#9A9A9A"))
    save(img, "item", name)


def tex_housing():
    img = new()
    d = ImageDraw.Draw(img)
    d.rectangle([2, 2, 13, 13], outline=rgb("#5C5E64"), fill=rgb("#3B3D43"))
    d.line([3, 3, 12, 3], fill=rgb("#A3A6AD"))
    d.rectangle([5, 2, 10, 6], fill=rgb("#B9BCC2"), outline=rgb("#6A6D73"))
    d.rectangle([5, 8, 10, 12], outline=rgb("#6A6D73"))
    save(img, "item", "disk_housing")


def tex_chemical_housing():
    img = new()
    d = ImageDraw.Draw(img)
    d.rectangle([2, 2, 13, 13], outline=rgb("#5C5E64"), fill=rgb("#3B3D43"))
    d.line([3, 3, 12, 3], fill=rgb("#A3A6AD"))
    d.rectangle([5, 2, 10, 6], fill=rgb("#B9BCC2"), outline=rgb("#6A6D73"))
    d.rectangle([4, 7, 11, 13], outline=rgb(CHEMICAL_LABEL))
    chemical_bubbles(img, 5, 8)
    save(img, "item", "chemical_disk_housing")


def tex_fluid_housing():
    img = new()
    d = ImageDraw.Draw(img)
    d.rectangle([2, 2, 13, 13], outline=rgb("#5C5E64"), fill=rgb("#3B3D43"))
    d.line([3, 3, 12, 3], fill=rgb("#A3A6AD"))
    d.rectangle([5, 2, 10, 6], fill=rgb("#B9BCC2"), outline=rgb("#6A6D73"))
    d.rectangle([4, 7, 11, 13], outline=rgb(FLUID_LABEL))
    fluid_drop(img, 6, 8)
    save(img, "item", "fluid_disk_housing")


def tex_energy_housing():
    img = new()
    d = ImageDraw.Draw(img)
    d.rectangle([2, 2, 13, 13], outline=rgb("#5C5E64"), fill=rgb("#3B3D43"))
    d.line([3, 3, 12, 3], fill=rgb("#A3A6AD"))
    d.rectangle([5, 2, 10, 6], fill=rgb("#B9BCC2"), outline=rgb("#6A6D73"))
    d.rectangle([4, 7, 11, 13], outline=rgb(ENERGY_LABEL))
    energy_bolt(img, 6, 7)
    save(img, "item", "energy_disk_housing")


def tex_chip(name, body, light):
    img = new()
    d = ImageDraw.Draw(img)
    for x in (4, 7, 10):
        d.line([x, 2, x, 3], fill=rgb("#C0C0C0"))
        d.line([x, 12, x, 13], fill=rgb("#C0C0C0"))
        d.line([2, x, 3, x], fill=rgb("#C0C0C0"))
        d.line([12, x, 13, x], fill=rgb("#C0C0C0"))
    d.rectangle([4, 4, 11, 11], fill=rgb(body), outline=rgb("#1E1A1B"))
    d.line([5, 5, 10, 5], fill=rgb(light))
    d.rectangle([6, 7, 9, 9], fill=rgb("#26282C"))
    save(img, "item", name)


def tex_card(name, accent, symbol):
    img = new()
    d = ImageDraw.Draw(img)
    d.rectangle([2, 3, 13, 12], fill=rgb("#2F7D3A"), outline=rgb("#1C4D24"))
    d.line([3, 4, 12, 4], fill=rgb("#3E9A4A"))
    for x in range(4, 12, 2):
        img.putpixel((x, 12), rgb("#E8C04A"))
    d.rectangle([3, 6, 7, 10], fill=rgb(accent), outline=rgb("#1C4D24"))
    if symbol == "range":
        for r in (2, 4):
            d.arc([10 - r, 8 - r, 10 + r, 8 + r], 300, 60, fill=rgb("#F4F1E6"))
    elif symbol == "dim":
        d.ellipse([8, 5, 12, 10], outline=rgb("#C77DFF"))
        img.putpixel((10, 7), rgb("#F4F1E6"))
    elif symbol == "speed":
        d.polygon([(9, 6), (12, 8), (9, 10)], fill=rgb("#F4F1E6"))
        d.line([8, 6, 8, 10], fill=rgb("#F4F1E6"))
    elif symbol == "link":
        d.rectangle([8, 5, 10, 8], outline=rgb("#F4F1E6"))
        d.rectangle([10, 8, 12, 11], outline=rgb("#F4F1E6"))
    elif symbol == "stack":
        for y in (6, 8, 10):
            d.line([9, y, 12, y], fill=rgb("#F4F1E6"))
    elif symbol == "redstone":
        # A small redstone torch: a stick with a glowing head
        d.line([10, 8, 10, 11], fill=rgb("#A97B4F"))
        d.rectangle([9, 5, 11, 7], fill=rgb("#FF3B2A"))
        img.putpixel((10, 6), rgb("#FFD7C4"))
    elif symbol == "magnet":
        # A red horseshoe magnet with silver poles, opening upward
        for y in range(5, 10):
            img.putpixel((8, y), rgb("#D7372B"))
            img.putpixel((12, y), rgb("#D7372B"))
        d.line([9, 10, 11, 10], fill=rgb("#D7372B"))
        img.putpixel((8, 10), rgb("#A3241B"))
        img.putpixel((12, 10), rgb("#A3241B"))
        for x in (8, 12):
            img.putpixel((x, 5), rgb("#F4F1E6"))
    elif symbol == "restock":
        # Two stacked bars and an up arrow: topping a stack up
        d.line([8, 10, 10, 10], fill=rgb("#F4F1E6"))
        d.line([8, 8, 10, 8], fill=rgb("#F4F1E6"))
        d.line([12, 6, 12, 10], fill=rgb("#F4F1E6"))
        img.putpixel((11, 7), rgb("#F4F1E6"))
        img.putpixel((13, 7), rgb("#F4F1E6"))
    elif symbol == "autostock":
        # An arrow down into a tray: items arrive where they're wanted
        d.line([10, 5, 10, 8], fill=rgb("#F4F1E6"))
        d.line([9, 7, 11, 7], fill=rgb("#F4F1E6"))
        d.line([8, 10, 12, 10], fill=rgb("#F4F1E6"))
        img.putpixel((8, 9), rgb("#F4F1E6"))
        img.putpixel((12, 9), rgb("#F4F1E6"))
    elif symbol == "pick":
        # A crosshair over a small block
        d.rectangle([9, 6, 11, 8], fill=rgb("#8B6A3E"), outline=rgb("#F4F1E6"))
        img.putpixel((10, 5), rgb("#F4F1E6"))
        img.putpixel((10, 10), rgb("#F4F1E6"))
        img.putpixel((8, 7), rgb("#F4F1E6"))
        img.putpixel((12, 7), rgb("#F4F1E6"))
    elif symbol == "autocraft":
        # A 2x2 crafting grid and a small arrow out of it: crafts on its own
        for (x, y) in ((8, 6), (10, 6), (8, 8), (10, 8)):
            img.putpixel((x, y), rgb("#F4F1E6"))
        d.line([12, 7, 13, 7], fill=rgb("#F4F1E6"))
        img.putpixel((12, 6), rgb("#F4F1E6"))
        img.putpixel((12, 8), rgb("#F4F1E6"))
        d.line([8, 10, 11, 10], fill=rgb("#8B6A3E"))
    elif symbol == "accelerator":
        # Fast-forward: two chevrons, the machine runs faster
        for x0 in (8, 11):
            for (dx, dy) in ((0, 6), (0, 7), (0, 8), (0, 9), (0, 10), (1, 7), (1, 8), (1, 9)):
                img.putpixel((x0 + dx, dy), rgb("#F4F1E6"))
    elif symbol == "energy":
        # A lightning bolt: powers machines
        for (x, y) in ((11, 5), (12, 5), (10, 6), (11, 6), (9, 7), (10, 7), (11, 7), (12, 7), (11, 8), (10, 9), (11, 9), (10, 10)):
            img.putpixel((x, y), rgb("#FFD84A"))
    elif symbol == "charging":
        # A small battery with a plus: charges what you carry
        d.rectangle([8, 6, 12, 10], outline=rgb("#F4F1E6"))
        img.putpixel((13, 7), rgb("#F4F1E6"))
        img.putpixel((13, 8), rgb("#F4F1E6"))
        img.putpixel((10, 7), rgb("#FFD84A"))
        img.putpixel((9, 8), rgb("#FFD84A"))
        img.putpixel((10, 8), rgb("#FFD84A"))
        img.putpixel((11, 8), rgb("#FFD84A"))
        img.putpixel((10, 9), rgb("#FFD84A"))
    elif symbol == "universal":
        # Four tab squares in a 2x2 grid, like the Universal Terminal's tabs
        for (x, y, c) in ((8, 5, "#4FD1E8"), (11, 5, "#E8C04A"), (8, 8, "#E87FB0"), (11, 8, "#F4F1E6")):
            d.rectangle([x, y, x + 1, y + 1], fill=rgb(c))
    save(img, "item", name)


def tex_upgrade_kit():
    """A thin netherite plate seen from above at an angle, a gold 3x3 crafting grid on it and an end-crystal gem."""
    img = new()
    d = ImageDraw.Draw(img)
    top = [(1, 8), (9, 4), (15, 7), (7, 11)]
    d.polygon([(1, 8), (7, 11), (7, 13), (1, 10)], fill=rgb("#2B272A"))
    d.polygon([(7, 11), (15, 7), (15, 9), (7, 13)], fill=rgb("#38333A"))
    d.polygon(top, fill=rgb("#4E484F"), outline=rgb("#2B272A"))
    d.line([2, 8, 9, 5], fill=rgb("#6A626B"))
    # Gold grid: three rows of three dots along the plate's slant
    for row in range(3):
        for col in range(3):
            x = 5 + col * 2 + row * 1
            y = 7 - col + row
            img.putpixel((x, y + 1), rgb("#E8C04A"))
    # End-crystal gem at the near corner
    img.putpixel((11, 8), rgb("#E07BFF"))
    img.putpixel((12, 8), rgb("#B04FD9"))
    img.putpixel((11, 9), rgb("#B04FD9"))
    save(img, "item", "autocrafter_upgrade_kit")


def tex_facade():
    img = new()
    d = ImageDraw.Draw(img)
    d.polygon([(2, 5), (10, 2), (14, 4), (6, 7)], fill=rgb("#A3A6AD"), outline=rgb("#5C5E64"))
    d.polygon([(2, 5), (6, 7), (6, 13), (2, 11)], fill=rgb("#7A7C82"), outline=rgb("#5C5E64"))
    d.polygon([(6, 7), (14, 4), (14, 10), (6, 13)], fill=rgb("#8E9097"), outline=rgb("#5C5E64"))
    save(img, "item", "facade")


def tex_patterns():
    for name, mark in (("blank_pattern", None), ("encoded_pattern", "#4FD1E8")):
        img = new()
        d = ImageDraw.Draw(img)
        d.rectangle([3, 2, 12, 13], fill=rgb("#E8E2CF"), outline=rgb("#8A8270"))
        d.line([4, 3, 11, 3], fill=rgb("#FFFFFF"))
        for y in (5, 8, 11):
            for x in (5, 8):
                d.rectangle([x, y - 1, x + 1, y], fill=rgb(mark) if mark else rgb("#CFC8B2"))
        if mark:
            d.line([10, 5, 10, 11], fill=rgb("#2F7D3A"))
        save(img, "item", name)


DISK_COLORS = {
    "copper": ("#D88A55", "#8E4A25", "#F4C29A"),
    "iron": ("#C9CBD0", "#5C5E64", "#EDEEF0"),
    "gold": ("#F2C94C", "#8A6420", "#FFF0A8"),
    "diamond": ("#4EE6D6", "#1C7F78", "#B8FFF6"),
    "netherite": ("#4A3F42", "#1E1A1B", "#7A6A6E"),
    "stellar": ("#3A2E6E", "#171233", "#C9B8FF"),
    "galactic": ("#24407A", "#0D1733", "#8FC0FF"),
    "cosmic": ("#38102F", "#12040F", "#FF8AD8"),
    "quantum": ("#0E4A48", "#04201F", "#5CF2E0"),
    "singularity": ("#1A181F", "#000000", "#FFB347"),
}
TIERS = list(DISK_COLORS)


def textures():
    tex_machine_side()
    tex_machine_top()
    tex_terminal_front()
    tex_monitor_fronts()
    tex_crafting_terminal_front()
    tex_pattern_terminal_front()
    tex_crafting_status_terminal_front()
    tex_pattern_access_terminal_front()
    tex_universal_terminal_front()
    tex_pattern_provider()
    tex_slim_pattern_provider_front()
    tex_interface()
    tex_slim_interface_fronts()
    tex_network_lock()
    tex_disk_drive_front()
    tex_drive_disks()
    # Each ring sits where the part's face shows around its body
    tex_part_front("chest_link_front", AMBER)
    tex_part_front("storage_bus_front", "#6FB7C9", ring=2)
    tex_facade()
    tex_part_front("importer_front", "#6CCB5A")
    tex_part_front("exporter_front", PORT_ORANGE)
    tex_block_breaker_front()
    tex_block_placer_front()
    tex_vacuum_front()
    tex_machine_back()
    tex_cable()
    tex_ferrite_bead()
    tex_network_visualizer()
    tex_pattern_editor()
    tex_portable_vault()
    tex_circuit()
    # Advanced: a blue board with gold traces and quartz crystals; Stellar: a violet board that glows, with echo shards
    tex_circuit("advanced_vault_circuit", board="#2A4D8F", edge="#16295A", trace="#F2C94C", chip="#1E1F24", led="#4FC9D9",
                pins="#F2C94C", crystal=("#E8E2D6", "#FFFFFF"))
    tex_circuit("stellar_vault_circuit", board="#3A2E6E", edge="#171233", trace="#C9B8FF", chip="#100C1E", led="#FF7AD9",
                pins="#C9B8FF", crystal=("#0F5B66", "#3FE0D0"))
    tex_disk("iron_storage_disk", "#C9CBD0", "#5C5E64", "#EDEEF0")
    tex_disk("gold_storage_disk", "#F2C94C", "#8A6420", "#FFF0A8")
    tex_disk("diamond_storage_disk", "#4EE6D6", "#1C7F78", "#B8FFF6")
    tex_disk("netherite_storage_disk", "#4A3F42", "#1E1A1B", "#7A6A6E")
    tex_disk("stellar_storage_disk", *DISK_COLORS["stellar"])
    tex_disk("galactic_storage_disk", *DISK_COLORS["galactic"])
    tex_disk("cosmic_storage_disk", *DISK_COLORS["cosmic"])
    tex_disk("quantum_storage_disk", *DISK_COLORS["quantum"])
    tex_disk("singularity_storage_disk", *DISK_COLORS["singularity"])
    tex_wireless()
    tex_power_cell()
    tex_creative_power_cell()
    tex_vault_chest()
    tex_autocrafter()
    tex_job_requester()
    tex_disk_workbench()
    tex_advanced_autocrafter()
    tex_patterns()
    tex_chip("copper_storage_chip", "#C8743F", "#F0B07A")
    tex_disk("copper_storage_disk", "#D88A55", "#8E4A25", "#F4C29A")
    tex_housing()
    tex_fluid_housing()
    for tier, colors in DISK_COLORS.items():
        tex_disk(f"{tier}_fluid_disk", *colors, fluid=True)
    tex_chemical_housing()
    for tier, colors in DISK_COLORS.items():
        tex_disk(f"{tier}_chemical_disk", *colors, chemical=True)
    tex_energy_housing()
    for tier, colors in DISK_COLORS.items():
        tex_disk(f"{tier}_energy_disk", *colors, energy=True)
    tex_infinite_disk("infinite_cobblestone_disk", INFINITE_ITEM_LABEL, "#F4F1E6")
    tex_infinite_disk("infinite_water_disk", FLUID_LABEL, FLUID_DROP)
    tex_chip("iron_storage_chip", "#C9CBD0", "#EDEEF0")
    tex_chip("gold_storage_chip", "#F2C94C", "#FFF0A8")
    tex_chip("diamond_storage_chip", "#4EE6D6", "#B8FFF6")
    tex_chip("netherite_storage_chip", "#4A3F42", "#7A6A6E")
    tex_chip("stellar_storage_chip", "#3A2E6E", "#C9B8FF")
    tex_chip("galactic_storage_chip", "#24407A", "#8FC0FF")
    tex_chip("cosmic_storage_chip", "#38102F", "#FF8AD8")
    tex_chip("quantum_storage_chip", "#0E4A48", "#5CF2E0")
    tex_chip("singularity_storage_chip", "#1A181F", "#FFB347")
    tex_card("range_upgrade", "#4FD1E8", "range")
    tex_card("dimensional_upgrade", "#7A3FB0", "dim")
    tex_card("speed_upgrade", "#E8C04A", "speed")
    tex_upgrade_kit()
    tex_card("stack_upgrade", "#C8743F", "stack")
    tex_card("link_upgrade", "#E87FB0", "link")
    tex_card("redstone_card", "#8E1B12", "redstone")
    tex_card("autocrafting_card", "#D9A066", "autocraft")
    tex_card("energy_card", "#E6B32A", "energy")
    tex_card("accelerator_card", "#E8603A", "accelerator")
    tex_card("magnet_card", "#C9CBD0", "magnet")
    tex_card("restock_card", "#E8C04A", "restock")
    tex_card("auto_stock_card", "#7FB3FF", "autostock")
    tex_card("pick_block_card", "#4FD1E8", "pick")
    tex_card("universal_card", "#7A3FB0", "universal")
    tex_card("charging_card", "#3FD18A", "charging")
    tex_wireless_blocks()
    tex_wireless_crafting()
    tex_wireless_more()
    tex_generator()
    tex_solar()
    tex_potato_battery()


# --------------------------------------------------------------------------- models & blockstates

def m(path):
    return f"{MOD}:{path}"


HORIZONTAL = {"north": 0, "east": 90, "south": 180, "west": 270}


def horizontal_block(name, front, side="machine_side", top="machine_top", back="machine_back"):
    """A block facing the player when placed: its front, a cable port on the back, case sides and top."""
    write_json(os.path.join(ASSETS, "models", "block", name + ".json"), {
        "parent": "minecraft:block/cube",
        "textures": {"particle": m("block/" + side), "north": m("block/" + front), "south": m("block/" + back),
                     "east": m("block/" + side), "west": m("block/" + side), "up": m("block/" + top), "down": m("block/" + top)},
    })
    write_json(os.path.join(ASSETS, "blockstates", name + ".json"), {
        "variants": {f"facing={f}": ({"model": m("block/" + name), "y": y} if y else {"model": m("block/" + name)})
                     for f, y in HORIZONTAL.items()}
    })
    block_item(name)


def disk_drive():
    """The drive's front shows each inserted disk and a fill light (client DiskDriveModel picks the parts)."""
    horizontal_block("disk_drive", "disk_drive_front")
    horizontal_block("advanced_disk_drive", "advanced_disk_drive_front")
    tex = m("block/drive_disks")

    def bay(slot):
        # Bays run down the left column, then the right (as in the drive's window)
        rows = len(DRIVE_ROWS)
        x0, y0 = DRIVE_COLS[slot // rows], DRIVE_ROWS[slot % rows]
        # Front texture pixel (x, y) maps to model x = 16 - x (the north face is seen mirrored) and y = 16 - y.
        return x0, y0

    def box(x_from_px, x_to_px, y0, face_uv, light=False):
        side = {"texture": "#t", "uv": [15, 15, 16, 16]}
        el = {
            "from": [16 - x_to_px, 16 - (y0 + 2), -0.5],
            "to": [16 - x_from_px, 16 - y0, 0],
            "faces": {"north": {"texture": "#t", "uv": face_uv}, "east": side, "west": side, "up": side, "down": side},
        }
        if light:
            el["shade"] = False
            el["light_emission"] = 15
        return el

    for slot in range(DRIVE_BAYS):
        x0, y0 = bay(slot)
        for k, kind in enumerate(DRIVE_KINDS):
            ux, uy = (k % DRIVE_PER_ROW) * 2, (k // DRIVE_PER_ROW)
            write_json(os.path.join(ASSETS, "models", "block", "drive", f"disk_{kind}_{slot}.json"), {
                "textures": {"t": tex, "particle": tex},
                "elements": [box(x0, x0 + 4, y0, [ux, uy, ux + 2, uy + 1])],
            })
        for k, kind in enumerate(DRIVE_CHEMICAL_KINDS):
            ux, uy = (k % 4) * 4, (k // 4) * 2
            ctex = m("block/drive_disks_chemical")
            write_json(os.path.join(ASSETS, "models", "block", "drive", f"disk_{kind}_{slot}.json"), {
                "textures": {"t": ctex, "particle": ctex},
                "elements": [box(x0, x0 + 4, y0, [ux, uy, ux + 4, uy + 2])],
            })
        for i, light in enumerate(DRIVE_LIGHTS):
            write_json(os.path.join(ASSETS, "models", "block", "drive", f"light_{light}_{slot}.json"), {
                "textures": {"t": tex, "particle": tex},
                "elements": [box(x0 + 4, x0 + 5, y0, [i / 2, DRIVE_LIGHT_ROW / 2, (i + 1) / 2, (DRIVE_LIGHT_ROW + 1) / 2], light=True)],
            })

    def variant(model, y):
        return {"model": model, "y": y} if y else {"model": model}

    for name in ("disk_drive", "advanced_disk_drive"):
        write_json(os.path.join(ASSETS, "blockstates", f"{name}.json"), {"variants": {
            f"facing={f}": {
                "type": m("disk_drive"),
                "base": variant(m(f"block/{name}"), y),
                "disks": {kind: [variant(m(f"block/drive/disk_{kind}_{slot}"), y) for slot in range(DRIVE_BAYS)] for kind in DRIVE_KINDS + DRIVE_CHEMICAL_KINDS},
                "lights": {light: [variant(m(f"block/drive/light_{light}_{slot}"), y) for slot in range(DRIVE_BAYS)] for light in DRIVE_LIGHTS},
            } for f, y in HORIZONTAL.items()
        }})


# The model's "top" texture is the front; rotations as for the vanilla barrel.
FACING_ROT = {
    "up": {}, "down": {"x": 180}, "north": {"x": 90}, "south": {"x": 90, "y": 180},
    "east": {"x": 90, "y": 90}, "west": {"x": 90, "y": 270},
}


def facing_block(name, front):
    write_json(os.path.join(ASSETS, "models", "block", name + ".json"), {
        "parent": "minecraft:block/cube_bottom_top",
        "textures": {"top": m("block/" + front), "side": m("block/machine_side"), "bottom": m("block/machine_back")},
    })
    write_json(os.path.join(ASSETS, "blockstates", name + ".json"), {
        "variants": {f"facing={f}": dict({"model": m("block/" + name)}, **r) for f, r in FACING_ROT.items()}
    })
    block_item(name)


def block_item(name, model=None):
    write_json(os.path.join(ASSETS, "items", name + ".json"),
               {"model": {"type": "minecraft:model", "model": model or m("block/" + name)}})


def flat_item(name):
    write_json(os.path.join(ASSETS, "models", "item", name + ".json"),
               {"parent": "minecraft:item/generated", "textures": {"layer0": m("item/" + name)}})
    write_json(os.path.join(ASSETS, "items", name + ".json"),
               {"model": {"type": "minecraft:model", "model": m("item/" + name)}})


def facade_item():
    """Facades draw as a thin plate of their block (client FacadeItemModel); the flat icon is the fallback."""
    write_json(os.path.join(ASSETS, "models", "item", "facade_display.json"), {
        "parent": "minecraft:block/block",
        "textures": {"particle": m("item/facade")},
        "display": {
            "gui": {"rotation": [25, 200, 0], "translation": [0, 0, 0], "scale": [0.7, 0.7, 0.7]},
            "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [0.5, 0.5, 0.5]},
        },
    })
    write_json(os.path.join(ASSETS, "items", "facade.json"), {"model": {
        "type": m("facade"),
        "display": m("item/facade_display"),
        "fallback": {"type": "minecraft:model", "model": m("item/facade")},
    }})


CABLE_ARMS = {
    "north": ([5, 5, 0], [11, 11, 5]),
    "south": ([5, 5, 11], [11, 11, 16]),
    "west": ([0, 5, 5], [5, 11, 11]),
    "east": ([11, 5, 5], [16, 11, 11]),
    "down": ([5, 0, 5], [11, 5, 11]),
    "up": ([5, 11, 5], [11, 16, 11]),
}


# Arms that stop 2 px short of the block edge, used behind a facade so the two never overlap.
SHORT_ARMS = {
    "north": ([5, 5, 2], [11, 11, 5]),
    "south": ([5, 5, 11], [11, 11, 14]),
    "west": ([2, 5, 5], [5, 11, 11]),
    "east": ([11, 5, 5], [14, 11, 11]),
    "down": ([5, 2, 5], [11, 5, 11]),
    "up": ([5, 11, 5], [11, 14, 11]),
}


def cube_element(frm, to, texture, cull=None):
    faces = {}
    for face in ["north", "south", "east", "west", "up", "down"]:
        f = {"texture": texture}
        if cull and face == cull:
            f["cullface"] = cull
        faces[face] = f
    return {"from": frm, "to": to, "faces": faces}


# Parts are modelled facing north (mounted on the z = 0 side) and rotated like the vanilla observer.
NORTH_ROT = {"north": {}, "south": {"y": 180}, "east": {"y": 90}, "west": {"y": 270}, "up": {"x": 270}, "down": {"x": 90}}
PART_BOXES = {
    "chest_link": [([3, 3, 0], [13, 13, 2]), ([5, 5, 2], [11, 11, 5])],
    "storage_bus": [([1, 1, 0], [15, 15, 2]), ([5, 5, 2], [11, 11, 5])],
    "slim_pattern_provider": [([2, 2, 0], [14, 14, 3]), ([5, 5, 3], [11, 11, 5])],
    "slim_advanced_pattern_provider": [([2, 2, 0], [14, 14, 3]), ([5, 5, 3], [11, 11, 5])],
    "slim_interface": [([2, 2, 0], [14, 14, 3]), ([5, 5, 3], [11, 11, 5])],
    "slim_advanced_interface": [([2, 2, 0], [14, 14, 3]), ([5, 5, 3], [11, 11, 5])],
    "importer": [([3, 3, 0], [13, 13, 2]), ([5, 5, 2], [11, 11, 4]), ([6, 6, 4], [10, 10, 5])],
    "exporter": [([5, 5, 0], [11, 11, 2]), ([4, 4, 2], [12, 12, 4]), ([3, 3, 4], [13, 13, 5])],
    "block_breaker": [([2, 2, 0], [14, 14, 2]), ([4, 4, 2], [12, 12, 3]), ([5, 5, 3], [11, 11, 5])],
    "block_placer": [([2, 2, 0], [14, 14, 2]), ([4, 4, 2], [12, 12, 3]), ([5, 5, 3], [11, 11, 5])],
    "vacuum": [([2, 2, 0], [14, 14, 2]), ([4, 4, 2], [12, 12, 3]), ([5, 5, 3], [11, 11, 5])],
}


# Parts whose plate also shows the icon on its outer face (seen when nothing is in front, and as an item).
OUTER_FRONT_PARTS = {"slim_pattern_provider", "slim_advanced_pattern_provider", "slim_interface", "slim_advanced_interface", "block_breaker", "block_placer",
                     "vacuum"}


def part_model(part, boxes):
    """The plate's inner face shows the part's icon; the rest is machine casing."""
    elements = []
    for i, (frm, to) in enumerate(boxes):
        faces = {}
        for face in ["north", "south", "east", "west", "up", "down"]:
            if face == "north" and i == 0 and part in OUTER_FRONT_PARTS:
                faces[face] = {"texture": "#front", "uv": [frm[0], 16 - to[1], to[0], 16 - frm[1]]}
            elif face == "south" and i == 0:
                faces[face] = {"texture": "#front"}
            elif face == "south":
                faces[face] = {"texture": "#back"}
            else:
                faces[face] = {"texture": "#side"}
        elements.append({"from": frm, "to": to, "faces": faces})
    return {
        "parent": "minecraft:block/block",
        "textures": {"particle": m("block/machine_side"), "front": m(f"block/{part}_front"),
                     "back": m("block/machine_back"), "side": m("block/machine_side")},
        "elements": elements,
    }


# How part items sit in the inventory, in hand, on the ground and in item frames.
PART_ITEM_DISPLAY = {"gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.9, 0.9, 0.9]},
                     "fixed": {"rotation": [0, 180, 0], "scale": [0.8, 0.8, 0.8]},
                     "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.4, 0.4, 0.4]},
                     "firstperson_righthand": {"rotation": [0, 135, 0], "scale": [0.5, 0.5, 0.5]},
                     "thirdperson_righthand": {"rotation": [75, 135, 0], "translation": [0, 2.5, 0], "scale": [0.4, 0.4, 0.4]}}
# Terminal panels turn their screen towards the viewer in the inventory so the face stays readable.
TERMINAL_ITEM_DISPLAY = dict(PART_ITEM_DISPLAY, gui={"rotation": [20, 200, 0], "translation": [0, 0, 0], "scale": [0.85, 0.85, 0.85]})

# Terminals mounted on a cable: a screen panel facing out (north in the model) and a stem to the core.
# Stems are no wider than the cable core (5..11), so parts on neighbouring faces of one cable never overlap
# (overlapping faces flicker).
TERMINAL_PARTS = {"terminal": "terminal_front", "crafting_terminal": "crafting_terminal_front",
                  "pattern_terminal": "pattern_terminal_front", "crafting_status_terminal": "crafting_status_terminal_front",
                  "pattern_access_terminal": "pattern_access_terminal_front", "universal_terminal": "universal_terminal_front",
                  # Monitors: the same screen panel, their item and amount drawn on it in the world
                  "storage_monitor": "storage_monitor_front", "conversion_monitor": "conversion_monitor_front"}
TERMINAL_PART_BOXES = [([2, 2, 0], [14, 14, 2]), ([5, 5, 2], [11, 11, 5])]


def terminal_part_model(front):
    side = {"texture": "#side"}
    plate = {"from": [2, 2, 0], "to": [14, 14, 2], "faces": {
        "north": {"texture": "#front", "uv": [2, 2, 14, 14]},
        "south": {"texture": "#back"},
        "east": side, "west": side, "up": side, "down": side,
    }}
    stem = {"from": [5, 5, 2], "to": [11, 11, 5], "faces": {
        "east": side, "west": side, "up": side, "down": side, "south": side,
    }}
    return {
        "parent": "minecraft:block/block",
        "textures": {"particle": m("block/machine_side"), "front": m(f"block/{front}"),
                     "back": m("block/machine_back"), "side": m("block/machine_side")},
        "elements": [plate, stem],
    }


def level_emitter_model(lit):
    """A redstone torch on a cable: a casing collar on the core, a stick, and the torch head facing out."""
    torch = "minecraft:block/redstone_torch" if lit else "minecraft:block/redstone_torch_off"
    side = {"texture": "#side"}
    collar = {"from": [6, 6, 4], "to": [10, 10, 5], "faces": {
        "north": side, "east": side, "west": side, "up": side, "down": side, "south": {"texture": "#back"}}}
    stick_uv = {"uv": [7, 8, 9, 14], "texture": "#torch"}
    stick = {"from": [7, 7, 1.5], "to": [9, 9, 4], "faces": {
        "east": dict(stick_uv, rotation=90), "west": dict(stick_uv, rotation=90),
        "up": stick_uv, "down": stick_uv}}
    head_uv = {"uv": [7, 6, 9, 8], "texture": "#torch"}
    head = {"from": [6.5, 6.5, 0], "to": [9.5, 9.5, 1.5], "faces": {f: dict(head_uv) for f in ["north", "east", "west", "up", "down", "south"]}}
    if lit:
        head["light_emission"] = 15
    return {
        "parent": "minecraft:block/block",
        "textures": {"particle": m("block/machine_side"), "side": m("block/machine_side"), "back": m("block/machine_back"), "torch": torch},
        "elements": [collar, stick, head],
    }


def ferrite_bead_model():
    """A ferrite collar clamped round the cable's end; the cable runs through it to the edge of the block."""
    bead = {"texture": "#bead"}
    collar = {"from": [3.5, 3.5, 0.5], "to": [12.5, 12.5, 4], "faces": {f: dict(bead) for f in ["north", "south", "east", "west", "up", "down"]}}
    wire = {"texture": "#cable"}
    stub = {"from": [5, 5, 0], "to": [11, 11, 5], "faces": {f: dict(wire) for f in ["north", "east", "west", "up", "down"]}}
    return {
        "parent": "minecraft:block/block",
        "textures": {"particle": m("block/ferrite_bead"), "bead": m("block/ferrite_bead"), "cable": m("block/cable")},
        "elements": [stub, collar],
    }


def auto_uv(face, frm, to):
    """The UV a face gets from its element's position when it has none (as vanilla works it out)."""
    x1, y1, z1 = frm
    x2, y2, z2 = to
    return {"down": [x1, 16 - z2, x2, 16 - z1], "up": [x1, z1, x2, z2],
            "north": [16 - x2, 16 - y2, 16 - x1, 16 - y1], "south": [x1, 16 - y2, x2, 16 - y1],
            "west": [z1, 16 - y2, z2, 16 - y1], "east": [16 - z2, 16 - y2, 16 - z1, 16 - y1]}[face]


def centred_item_model(model, display):
    """A part's model moved to the middle of the block, for its item.

    Parts are modelled against one face of the block, so used as they are the item sits in a corner of
    its inventory slot. UVs are pinned first so moving the boxes doesn't change which texels show."""
    elements = model["elements"]
    z0 = min(e["from"][2] for e in elements)
    z1 = max(e["to"][2] for e in elements)
    dz = 8 - (z0 + z1) / 2
    moved = []
    for e in elements:
        faces = {f: dict(face, uv=face.get("uv", auto_uv(f, e["from"], e["to"]))) for f, face in e["faces"].items()}
        moved.append({"from": [e["from"][0], e["from"][1], e["from"][2] + dz],
                      "to": [e["to"][0], e["to"][1], e["to"][2] + dz], "faces": faces})
    return dict(model, elements=moved, display=display)


def cable():
    base = os.path.join(ASSETS, "models", "block")
    write_json(os.path.join(base, "cable_core.json"), {
        "textures": {"particle": m("block/cable"), "core": m("block/cable_core")},
        "elements": [cube_element([5, 5, 5], [11, 11, 11], "#core")],
    })
    for d, (frm, to) in SHORT_ARMS.items():
        write_json(os.path.join(base, f"cable_short_{d}.json"), {
            "textures": {"particle": m("block/cable"), "cable": m("block/cable")},
            "elements": [cube_element(frm, to, "#cable")],
        })
    for d, (frm, to) in CABLE_ARMS.items():
        write_json(os.path.join(base, f"cable_{d}.json"), {
            "textures": {"particle": m("block/cable"), "cable": m("block/cable")},
            "elements": [cube_element(frm, to, "#cable", d)],
        })
    # The cable block is a "cable bus" drawn by a custom model (CableBusModel): core, arms, parts, facades.
    part_models = {}
    for part, boxes in PART_BOXES.items():
        write_json(os.path.join(base, f"part_{part}.json"), part_model(part, boxes))
        part_models[part] = {d: dict({"model": m(f"block/part_{part}")}, **r) for d, r in NORTH_ROT.items()}
        write_json(os.path.join(ASSETS, "items", part + ".json"),
                   {"model": {"type": "minecraft:model", "model": m(f"item/part_{part}")}})
        write_json(os.path.join(ASSETS, "models", "item", f"part_{part}.json"),
                   centred_item_model(part_model(part, boxes),
                                      TERMINAL_ITEM_DISPLAY if part in OUTER_FRONT_PARTS else PART_ITEM_DISPLAY))
    for lit in (False, True):
        name = "level_emitter_on" if lit else "level_emitter"
        write_json(os.path.join(base, f"part_{name}.json"), level_emitter_model(lit))
        part_models[name] = {d: dict({"model": m(f"block/part_{name}")}, **r) for d, r in NORTH_ROT.items()}
    write_json(os.path.join(ASSETS, "items", "level_emitter.json"),
               {"model": {"type": "minecraft:model", "model": m("item/part_level_emitter")}})
    write_json(os.path.join(base, "part_ferrite_bead.json"), ferrite_bead_model())
    part_models["ferrite_bead"] = {d: dict({"model": m("block/part_ferrite_bead")}, **r) for d, r in NORTH_ROT.items()}
    write_json(os.path.join(ASSETS, "items", "ferrite_bead.json"),
               {"model": {"type": "minecraft:model", "model": m("item/part_ferrite_bead")}})
    write_json(os.path.join(ASSETS, "models", "item", "part_ferrite_bead.json"),
               centred_item_model(ferrite_bead_model(), PART_ITEM_DISPLAY))
    write_json(os.path.join(ASSETS, "models", "item", "part_level_emitter.json"),
               centred_item_model(level_emitter_model(True), PART_ITEM_DISPLAY))
    for part, front in TERMINAL_PARTS.items():
        write_json(os.path.join(base, f"part_{part}.json"), terminal_part_model(front))
        part_models[part] = {d: dict({"model": m(f"block/part_{part}")}, **r) for d, r in NORTH_ROT.items()}
        # Terminal items look like the panel they mount as (they still place a full block off a cable).
        write_json(os.path.join(ASSETS, "items", part + ".json"),
                   {"model": {"type": "minecraft:model", "model": m(f"item/part_{part}")}})
        write_json(os.path.join(ASSETS, "models", "item", f"part_{part}.json"),
                   centred_item_model(terminal_part_model(front), TERMINAL_ITEM_DISPLAY))
    write_json(os.path.join(ASSETS, "blockstates", "cable.json"), {"variants": {"": {
        "type": m("cable_bus"),
        "core": {"model": m("block/cable_core")},
        "arms": {d: {"model": m(f"block/cable_{d}")} for d in CABLE_ARMS},
        "short_arms": {d: {"model": m(f"block/cable_short_{d}")} for d in SHORT_ARMS},
        "parts": part_models,
    }}})
    write_json(os.path.join(ASSETS, "models", "item", "cable.json"), {
        "parent": "minecraft:block/block",
        "textures": {"particle": m("block/cable"), "core": m("block/cable_core"), "cable": m("block/cable")},
        "elements": [
            cube_element([5, 5, 5], [11, 11, 11], "#core"),
            cube_element([0, 5, 5], [5, 11, 11], "#cable"),
            cube_element([11, 5, 5], [16, 11, 11], "#cable"),
        ],
    })
    block_item("cable", m("item/cable"))


def power_models():
    base = os.path.join(ASSETS, "models", "block")
    for charge in range(5):
        write_json(os.path.join(base, f"power_cell_{charge}.json"), {
            "parent": "minecraft:block/cube_bottom_top",
            "textures": {"top": m("block/power_cell_top"), "bottom": m("block/power_cell_top"),
                         "side": m(f"block/power_cell_side_{charge}")},
        })
    write_json(os.path.join(ASSETS, "blockstates", "power_cell.json"),
               {"variants": {f"charge={c}": {"model": m(f"block/power_cell_{c}")} for c in range(5)}})
    block_item("power_cell", m("block/power_cell_4"))
    # The creative cell is always full: every gauge state uses the same model.
    write_json(os.path.join(base, "creative_power_cell.json"), {
        "parent": "minecraft:block/cube_bottom_top",
        "textures": {"top": m("block/creative_power_cell_top"), "bottom": m("block/creative_power_cell_top"),
                     "side": m("block/creative_power_cell_side")},
    })
    write_json(os.path.join(ASSETS, "blockstates", "creative_power_cell.json"),
               {"variants": {f"charge={c}": {"model": m("block/creative_power_cell")} for c in range(5)}})
    block_item("creative_power_cell")

    for suffix, front in (("", "coal_generator_front"), ("_on", "coal_generator_front_on")):
        write_json(os.path.join(base, f"coal_generator{suffix}.json"), {
            "parent": "minecraft:block/orientable",
            "textures": {"front": m("block/" + front), "side": m("block/generator_side"), "top": m("block/machine_top")},
        })
    variants = {}
    for f, y in HORIZONTAL.items():
        for lit in ("false", "true"):
            v = {"model": m("block/coal_generator" + ("_on" if lit == "true" else ""))}
            if y:
                v["y"] = y
            variants[f"facing={f},lit={lit}"] = v
    write_json(os.path.join(ASSETS, "blockstates", "coal_generator.json"), {"variants": variants})
    block_item("coal_generator")

    write_json(os.path.join(base, "solar_panel.json"), {
        "parent": "minecraft:block/block",
        "textures": {"particle": m("block/solar_panel_side"), "top": m("block/solar_panel_top"),
                     "side": m("block/solar_panel_side"), "bottom": m("block/machine_side")},
        "elements": [{
            "from": [0, 0, 0], "to": [16, 6, 16],
            "faces": {
                "up": {"texture": "#top"},
                "down": {"texture": "#bottom", "cullface": "down"},
                "north": {"texture": "#side", "uv": [0, 10, 16, 16], "cullface": "north"},
                "south": {"texture": "#side", "uv": [0, 10, 16, 16], "cullface": "south"},
                "west": {"texture": "#side", "uv": [0, 10, 16, 16], "cullface": "west"},
                "east": {"texture": "#side", "uv": [0, 10, 16, 16], "cullface": "east"},
            },
        }],
    })
    write_json(os.path.join(ASSETS, "blockstates", "solar_panel.json"), {"variants": {"": {"model": m("block/solar_panel")}}})
    block_item("solar_panel")

    # A potato lying flat with a copper and an iron nugget pushed into its top.
    def electrode(x, tex):
        return {"from": [x, 5, 7], "to": [x + 2, 10, 9],
                "faces": {f: {"texture": tex, "uv": [7, 5, 9, 10] if f != "up" else [7, 7, 9, 9]}
                          for f in ("north", "south", "east", "west", "up")}}
    potato_faces = lambda w, d, h: {
        "up": {"texture": "#skin", "uv": [0, 0, w, d]},
        "down": {"texture": "#skin", "uv": [0, 0, w, d], "cullface": "down"},
        "north": {"texture": "#skin", "uv": [0, 16 - h, w, 16]},
        "south": {"texture": "#skin", "uv": [2, 16 - h, 2 + w, 16]},
        "east": {"texture": "#skin", "uv": [4, 16 - h, 4 + d, 16]},
        "west": {"texture": "#skin", "uv": [1, 16 - h, 1 + d, 16]},
    }
    write_json(os.path.join(base, "potato_battery.json"), {
        "parent": "minecraft:block/block",
        "textures": {"particle": m("block/potato_battery"), "skin": m("block/potato_battery"),
                     "copper": "minecraft:block/copper_block", "iron": "minecraft:block/iron_block"},
        # A core with its edges pulled in (sides, ends and a smaller top), so it reads as a lumpy oval
        "elements": [
            {"from": [4, 0, 5], "to": [12, 5, 11], "faces": potato_faces(8, 6, 5)},
            {"from": [4, 1, 4], "to": [12, 4, 5], "faces": {k: v for k, v in potato_faces(8, 1, 3).items() if k != "south"}},
            {"from": [4, 1, 11], "to": [12, 4, 12], "faces": {k: v for k, v in potato_faces(8, 1, 3).items() if k != "north"}},
            {"from": [3, 1, 5], "to": [4, 4, 11], "faces": {k: v for k, v in potato_faces(1, 6, 3).items() if k != "east"}},
            {"from": [12, 1, 5], "to": [13, 4, 11], "faces": {k: v for k, v in potato_faces(1, 6, 3).items() if k != "west"}},
            {"from": [5, 5, 6], "to": [11, 6, 10], "faces": {k: v for k, v in potato_faces(6, 4, 1).items() if k != "down"}},
            electrode(5, "#copper"),
            electrode(9, "#iron"),
        ],
        "display": {
            "gui": {"rotation": [30, 225, 0], "translation": [0, 3, 0], "scale": [1.0, 1.0, 1.0]},
            "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.5, 0.5, 0.5]},
            "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.8, 0.8, 0.8]},
        },
    })
    write_json(os.path.join(ASSETS, "blockstates", "potato_battery.json"), {"variants": {"": {"model": m("block/potato_battery")}}})
    block_item("potato_battery")


def models():
    horizontal_block("terminal", "terminal_front")
    horizontal_block("vault_chest", "vault_chest_front", side="vault_chest_side", top="vault_chest_top")
    write_json(os.path.join(ASSETS, "models", "block", "autocrafter.json"), {
        "parent": "minecraft:block/cube_bottom_top",
        "textures": {"top": m("block/autocrafter_front"), "side": m("block/machine_side"), "bottom": m("block/machine_back")},
    })
    write_json(os.path.join(ASSETS, "blockstates", "autocrafter.json"), {"variants": {"": {"model": m("block/autocrafter")}}})
    block_item("autocrafter")
    horizontal_block("job_requester", "job_requester_front")
    horizontal_block("disk_workbench", "disk_workbench_front")
    write_json(os.path.join(ASSETS, "models", "block", "advanced_autocrafter.json"), {
        "parent": "minecraft:block/cube_bottom_top",
        "textures": {"top": m("block/advanced_autocrafter_front"), "side": m("block/advanced_autocrafter_side"),
                     "bottom": m("block/machine_back")},
    })
    write_json(os.path.join(ASSETS, "blockstates", "advanced_autocrafter.json"),
               {"variants": {"": {"model": m("block/advanced_autocrafter")}}})
    block_item("advanced_autocrafter")
    write_json(os.path.join(ASSETS, "models", "block", "wireless_antenna.json"), {
        "parent": "minecraft:block/block",
        "textures": {"particle": m("block/machine_side"), "base": m("block/machine_top"), "side": m("block/machine_side"),
                     "mast": m("block/machine_back"), "tip": m("block/cable_core")},
        "elements": [
            {"from": [2, 0, 2], "to": [14, 4, 14], "faces": {
                "up": {"texture": "#base"}, "down": {"texture": "#side", "cullface": "down"},
                "north": {"texture": "#side", "uv": [2, 12, 14, 16]}, "south": {"texture": "#side", "uv": [2, 12, 14, 16]},
                "west": {"texture": "#side", "uv": [2, 12, 14, 16]}, "east": {"texture": "#side", "uv": [2, 12, 14, 16]}}},
            cube_element([7, 4, 7], [9, 13, 9], "#mast"),
            cube_element([6, 12, 6], [10, 16, 10], "#tip"),
        ],
    })
    write_json(os.path.join(ASSETS, "blockstates", "wireless_antenna.json"), {"variants": {"": {"model": m("block/wireless_antenna")}}})
    block_item("wireless_antenna")
    for name in ["wireless_hub", "advanced_wireless_hub", "wireless_client", "advanced_wireless_client"]:
        write_json(os.path.join(ASSETS, "models", "block", name + ".json"), {
            "parent": "minecraft:block/cube_column",
            "textures": {"end": m("block/machine_top"), "side": m("block/" + name + "_side")},
        })
        write_json(os.path.join(ASSETS, "blockstates", name + ".json"), {"variants": {"": {"model": m("block/" + name)}}})
        block_item(name)
    horizontal_block("crafting_terminal", "crafting_terminal_front")
    horizontal_block("pattern_terminal", "pattern_terminal_front")
    for t in ["crafting_status_terminal", "pattern_access_terminal", "universal_terminal"]:
        horizontal_block(t, t + "_front")
    for name in ["interface", "advanced_interface", "network_lock"]:
        write_json(os.path.join(ASSETS, "models", "block", name + ".json"), {
            "parent": "minecraft:block/cube_all", "textures": {"all": m("block/" + name)}})
        write_json(os.path.join(ASSETS, "blockstates", name + ".json"), {"variants": {"": {"model": m("block/" + name)}}})
        block_item(name)
    for name in ["pattern_provider", "advanced_pattern_provider"]:
        write_json(os.path.join(ASSETS, "models", "block", name + ".json"), {
            "parent": "minecraft:block/cube_all", "textures": {"all": m("block/" + name)}})
        write_json(os.path.join(ASSETS, "blockstates", name + ".json"), {"variants": {"": {"model": m("block/" + name)}}})
        block_item(name)
    disk_drive()
    cable()
    for item in ["vault_circuit", "copper_storage_disk", "copper_storage_chip", "iron_storage_disk", "gold_storage_disk", "diamond_storage_disk",
                 "netherite_storage_disk", "stellar_storage_disk", "galactic_storage_disk", "cosmic_storage_disk", "quantum_storage_disk",
                 "singularity_storage_disk", "wireless_terminal",
                 "advanced_vault_circuit", "stellar_vault_circuit"]:
        flat_item(item)
    power_models()
    for item in ["disk_housing", "iron_storage_chip", "gold_storage_chip", "diamond_storage_chip", "netherite_storage_chip",
                 "stellar_storage_chip", "galactic_storage_chip", "cosmic_storage_chip", "quantum_storage_chip", "singularity_storage_chip",
                 "range_upgrade", "dimensional_upgrade", "speed_upgrade", "stack_upgrade", "link_upgrade", "redstone_card", "wireless_crafting_terminal",
                 "wireless_pattern_terminal", "wireless_pattern_access_terminal", "wireless_crafting_status_terminal", "wireless_universal_terminal",
                 "magnet_card", "restock_card", "auto_stock_card", "pick_block_card", "universal_card", "autocrafting_card", "charging_card",
                 "facade", "blank_pattern", "encoded_pattern", "fluid_disk_housing", "chemical_disk_housing", "autocrafter_upgrade_kit",
                 "energy_disk_housing", "energy_card", "accelerator_card", "network_visualizer", "pattern_editor",
                 "portable_vault"]:
        flat_item(item)
    facade_item()
    # An encoded pattern draws as what it makes while Shift is held (client EncodedPatternItemModel)
    write_json(os.path.join(ASSETS, "items", "encoded_pattern.json"),
               {"model": {"type": m("encoded_pattern"), "sheet": {"type": "minecraft:model", "model": m("item/encoded_pattern")}}})
    block_item("fluid_ghost", "minecraft:item/bucket")
    block_item("chemical_ghost", m("item/chemical_disk_housing"))
    for tier in TIERS:
        flat_item(f"{tier}_fluid_disk")
        flat_item(f"{tier}_chemical_disk")
        flat_item(f"{tier}_energy_disk")
    flat_item("infinite_cobblestone_disk")
    flat_item("infinite_water_disk")



# --------------------------------------------------------------------------- ferrite

FERRITE_DARK = "#2E3138"
FERRITE_MID = "#4B515B"
FERRITE_SHEEN = "#6E7C92"
FERRITE_HI = "#9AA5B4"
FERRITE_RUST = "#6B4A3C"
# Multiplied over the game's iron ingot and nugget for Ferrite's; white in those textures becomes this.
FERRITE_TINT = "#8A95A6"


def argb(h):
    """An opaque colour as the signed 32-bit ARGB int item model tints take."""
    v = 0xFF000000 | int(h.lstrip("#"), 16)
    return v - (1 << 32)
FERRITE_ORES = ["ferrite_ore", "deepslate_ferrite_ore"]
FERRITE_BLOCKS = FERRITE_ORES + ["raw_ferrite_block", "ferrite_block"]


def tex_ferrite():
    # Ore: only the specks, drawn over the game's own stone or deepslate by the model.
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    clusters = [[(3, 3), (4, 3), (3, 4), (4, 4), (5, 5)], [(10, 2), (11, 2), (11, 3), (12, 3)],
                [(7, 7), (8, 7), (7, 8), (8, 8), (9, 8), (8, 9)], [(2, 10), (3, 10), (3, 11), (4, 12)],
                [(11, 10), (12, 10), (12, 11), (13, 11), (12, 12)], [(6, 13), (7, 13), (7, 14)]]
    for cluster in clusters:
        for i, xy in enumerate(cluster):
            img.putpixel(xy, rgb(FERRITE_HI if i == 0 else FERRITE_DARK if i == len(cluster) - 1 else
                                 FERRITE_SHEEN if i == 1 else FERRITE_MID))
    save(img, "block", "ferrite_ore_overlay")

    # The ingot and nugget have no textures of their own: their models tint the game's iron ingot and
    # nugget (see ferrite_models), so they keep the vanilla shapes, and follow any resource pack.

    # Raw ferrite: a rough chunk with a little rust.
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.polygon([(3, 7), (6, 3), (11, 3), (13, 6), (13, 11), (9, 13), (4, 12)], fill=rgb("#4A4E55"), outline=rgb("#222429"))
    for xy in [(6, 5), (7, 5), (5, 6)]:
        img.putpixel(xy, rgb("#7C8590"))
    for xy in [(9, 7), (10, 8), (7, 10), (11, 10), (5, 9)]:
        img.putpixel(xy, rgb("#33363B"))
    for xy in [(10, 5), (8, 11), (12, 8)]:
        img.putpixel(xy, rgb(FERRITE_RUST))
    save(img, "item", "raw_ferrite")

    # Block of Ferrite: a riveted plate.
    img = new(FERRITE_MID)
    d = ImageDraw.Draw(img)
    d.rectangle([0, 0, 15, 15], outline=rgb(FERRITE_DARK))
    d.line([1, 1, 14, 1], fill=rgb("#7F8999"))
    d.line([1, 1, 1, 14], fill=rgb("#6A7280"))
    d.line([2, 14, 14, 14], fill=rgb("#3A3F47"))
    d.line([14, 2, 14, 14], fill=rgb("#3A3F47"))
    d.rectangle([4, 4, 11, 11], outline=rgb("#41464F"))
    d.line([5, 5, 10, 5], fill=rgb(FERRITE_SHEEN))
    for x, y in [(3, 3), (12, 3), (3, 12), (12, 12)]:
        img.putpixel((x, y), rgb(FERRITE_HI))
    save(img, "block", "ferrite_block")

    # Block of Raw Ferrite: packed chunks.
    rnd = random.Random(7)
    img = new("#454950")
    for y in range(16):
        for x in range(16):
            v = rnd.random()
            if v < 0.18:
                img.putpixel((x, y), rgb("#33363B"))
            elif v < 0.30:
                img.putpixel((x, y), rgb("#5C626B"))
            elif v < 0.33:
                img.putpixel((x, y), rgb(FERRITE_RUST))
    d = ImageDraw.Draw(img)
    for x0, y0 in [(1, 1), (8, 2), (3, 8), (10, 9)]:
        d.line([x0, y0, x0 + 3, y0], fill=rgb("#7C8590"))
    save(img, "block", "raw_ferrite_block")


def ferrite_models():
    faces = ["down", "up", "north", "south", "west", "east"]
    for ore, base in (("ferrite_ore", "minecraft:block/stone"), ("deepslate_ferrite_ore", "minecraft:block/deepslate")):
        # Two layers: the game's stone (or deepslate) and Ironvault's specks on top.
        write_json(os.path.join(ASSETS, "models", "block", ore + ".json"), {
            "parent": "minecraft:block/block",
            "textures": {"particle": base, "base": base, "overlay": m("block/ferrite_ore_overlay")},
            "elements": [
                {"from": [0, 0, 0], "to": [16, 16, 16], "faces": {f: {"texture": "#base", "cullface": f} for f in faces}},
                {"from": [0, 0, 0], "to": [16, 16, 16], "faces": {f: {"texture": "#overlay", "cullface": f} for f in faces}},
            ],
        })
    for b in ("raw_ferrite_block", "ferrite_block"):
        write_json(os.path.join(ASSETS, "models", "block", b + ".json"),
                   {"parent": "minecraft:block/cube_all", "textures": {"all": m("block/" + b)}})
    for b in FERRITE_BLOCKS:
        write_json(os.path.join(ASSETS, "blockstates", b + ".json"), {"variants": {"": {"model": m("block/" + b)}}})
        block_item(b)
    flat_item("raw_ferrite")
    # Ingot and nugget: the vanilla iron ones, tinted Ferrite's blue-grey (the tint multiplies the texture).
    for item, base in (("ferrite_ingot", "minecraft:item/iron_ingot"), ("ferrite_nugget", "minecraft:item/iron_nugget")):
        write_json(os.path.join(ASSETS, "models", "item", item + ".json"),
                   {"parent": "minecraft:item/generated", "textures": {"layer0": base}})
        write_json(os.path.join(ASSETS, "items", item + ".json"), {"model": {
            "type": "minecraft:model", "model": m("item/" + item),
            "tints": [{"type": "minecraft:constant", "value": argb(FERRITE_TINT)}]}})


def ferrite_data():
    # Loot: ores drop raw ferrite (Fortune adds more; Silk Touch keeps the ore), storage blocks drop themselves.
    for ore in FERRITE_ORES:
        write_json(os.path.join(DATA, "loot_table", "blocks", ore + ".json"), {
            "type": "minecraft:block",
            "pools": [{"bonus_rolls": 0.0, "rolls": 1.0, "entries": [{"type": "minecraft:alternatives", "children": [
                {"type": "minecraft:item", "name": m(ore), "conditions": [{"condition": "minecraft:match_tool", "predicate": {
                    "predicates": {"minecraft:enchantments": [{"enchantments": "minecraft:silk_touch", "levels": {"min": 1}}]}}}]},
                {"type": "minecraft:item", "name": m("raw_ferrite"), "functions": [
                    {"enchantment": "minecraft:fortune", "formula": "minecraft:ore_drops", "function": "minecraft:apply_bonus"},
                    {"function": "minecraft:explosion_decay"}]},
            ]}]}],
            "random_sequence": m("blocks/" + ore),
        })
    for b in ("raw_ferrite_block", "ferrite_block"):
        write_json(os.path.join(DATA, "loot_table", "blocks", b + ".json"), {
            "type": "minecraft:block",
            "pools": [{"bonus_rolls": 0.0, "rolls": 1.0, "conditions": [{"condition": "minecraft:survives_explosion"}],
                       "entries": [{"type": "minecraft:item", "name": m(b)}]}],
            "random_sequence": m("blocks/" + b),
        })

    # Tags: the shared c: names, so recipes take ferrite from any mod and other mods can use Ironvault's.
    def tag(kind, name, values, namespace="c"):
        write_json(os.path.join(ROOT, "data", namespace, "tags", kind, name + ".json"), {"replace": False, "values": values})
    ores = [m(o) for o in FERRITE_ORES]
    for kind in ("block", "item"):
        tag(kind, "ores", ores)
        tag(kind, "ores/ferrite", ores)
        tag(kind, "ores_in_ground/stone", [m("ferrite_ore")])
        tag(kind, "ores_in_ground/deepslate", [m("deepslate_ferrite_ore")])
        tag(kind, "storage_blocks", [m("ferrite_block"), m("raw_ferrite_block")])
        tag(kind, "storage_blocks/ferrite", [m("ferrite_block")])
        tag(kind, "storage_blocks/raw_ferrite", [m("raw_ferrite_block")])
    tag("block", "ore_rates/singular", ores)
    tag("item", "raw_materials", [m("raw_ferrite")])
    tag("item", "raw_materials/ferrite", [m("raw_ferrite")])
    tag("item", "ingots", [m("ferrite_ingot")])
    tag("item", "ingots/ferrite", [m("ferrite_ingot")])
    tag("item", "nuggets", [m("ferrite_nugget")])
    tag("item", "nuggets/ferrite", [m("ferrite_nugget")])
    tag("block", "needs_stone_tool", [m(b) for b in FERRITE_BLOCKS], namespace="minecraft")
    # Blocks a Pattern Provider fills by position (pattern input i into slot i). Empty here: other mods add their machines.
    tag("block", "keeps_pattern_layout", [], namespace="ironvault")
    # Blocks Accelerator Cards never speed up: pack makers add machines that misbehave when sped up
    tag("block", "not_accelerated", ["minecraft:spawner", "minecraft:trial_spawner"], namespace="ironvault")
    # What the Pattern Encoding Terminal's tree counts as raw materials: no pattern is made for them unless ticked.
    # Packs can add to it (or take from it with their own datapack).
    write_json(os.path.join(DATA, "tags", "item", "tree_raw_materials.json"), {"replace": False, "values": [
        {"id": t, "required": False} for t in ("#c:ingots", "#c:gems", "#c:dusts", "#c:nuggets", "#c:ores", "#c:raw_materials",
                                               "#minecraft:logs", "#c:crops", "#c:seeds", "#c:rods/blaze", "#c:rods/breeze", "#c:slime_balls",
                                               "#c:ender_pearls", "#c:feathers", "#c:leathers", "#c:strings", "#c:eggs",
                                               "#c:cobblestones", "#c:stones", "#c:sands", "#c:gravels", "#c:netherracks",
                                               "#c:obsidians", "#c:end_stones", "#minecraft:wool")]})

    # Recipes: smelt any mod's ferrite ore or raw ferrite; pack and unpack ingots, nuggets and raw ferrite.
    for kind, time in (("smelting", 200), ("blasting", 100)):
        for source, tag_name in (("ore", "#c:ores/ferrite"), ("raw", "#c:raw_materials/ferrite")):
            write_json(os.path.join(DATA, "recipe", f"ferrite_ingot_from_{kind}_{source}.json"), {
                "type": "minecraft:" + kind, "category": "misc", "cookingtime": time, "experience": 0.7,
                "group": "ferrite_ingot", "ingredient": tag_name, "result": {"id": m("ferrite_ingot")},
            })
    shaped("ferrite_block", ["###", "###", "###"], {"#": "#c:ingots/ferrite"}, category="building")

    # Mystical Agriculture (optional): its Ferrite Essence crafts into ingots, the way its Iron
    # Essence does. The crop itself comes from compat/mysticalagriculture/IronvaultMysticalPlugin.
    # Only the mod_loaded condition is used: NeoForge reads every condition in the list, so a
    # Mystical Agriculture condition type would log an error when that mod is not installed.
    write_json(os.path.join(DATA, "recipe", "compat", "mysticalagriculture", "ferrite_ingot.json"), {
        "type": "minecraft:crafting_shaped",
        "neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": "mysticalagriculture"}],
        "category": "misc",
        "key": {"E": "mysticalagriculture:ferrite_essence"},
        "pattern": ["EEE", "E E", "EEE"],
        "result": {"id": m("ferrite_ingot"), "count": 4},
    })
    shapeless("ferrite_ingot_from_block", [m("ferrite_block")], count=9, category="misc", result_id="ferrite_ingot")
    write_json(os.path.join(DATA, "recipe", "ferrite_ingot_from_nuggets.json"), {
        "type": "minecraft:crafting_shaped", "category": "misc", "group": "ferrite_ingot",
        "key": {"#": "#c:nuggets/ferrite"}, "pattern": ["###", "###", "###"], "result": {"id": m("ferrite_ingot")},
    })
    shapeless("ferrite_nugget", [m("ferrite_ingot")], count=9, category="misc")
    shaped("raw_ferrite_block", ["###", "###", "###"], {"#": "#c:raw_materials/ferrite"}, category="building")
    shapeless("raw_ferrite", [m("raw_ferrite_block")], count=9, category="misc")
    RECIPES.extend(["ferrite_block", "ferrite_ingot_from_block", "ferrite_ingot_from_nuggets", "ferrite_nugget", "raw_ferrite_block",
                    "raw_ferrite"] + [f"ferrite_ingot_from_{k}_{s}" for k in ("smelting", "blasting") for s in ("ore", "raw")])

    # World generation: the main veins match vanilla copper's (16 veins of 10 a chunk, peaking at y=48), and small
    # veins carry on down into the deepslate, where copper stops.
    for name, size in (("ore_ferrite", 10), ("ore_ferrite_small", 4)):
        write_json(os.path.join(DATA, "worldgen", "configured_feature", name + ".json"), {
            "type": "minecraft:ore",
            "config": {"discard_chance_on_air_exposure": 0.0, "size": size, "targets": [
                {"state": {"Name": m("ferrite_ore")},
                 "target": {"predicate_type": "minecraft:tag_match", "tag": "minecraft:stone_ore_replaceables"}},
                {"state": {"Name": m("deepslate_ferrite_ore")},
                 "target": {"predicate_type": "minecraft:tag_match", "tag": "minecraft:deepslate_ore_replaceables"}},
            ]},
        })
    placed = {
        "ore_ferrite": (16, {"type": "minecraft:trapezoid", "min_inclusive": {"absolute": -16}, "max_inclusive": {"absolute": 112}}),
        "ore_ferrite_small": (6, {"type": "minecraft:uniform", "min_inclusive": {"above_bottom": 0}, "max_inclusive": {"absolute": 72}}),
    }
    for name, (count, height) in placed.items():
        write_json(os.path.join(DATA, "worldgen", "placed_feature", name + ".json"), {
            "feature": m(name),
            "placement": [{"type": "minecraft:count", "count": count}, {"type": "minecraft:in_square"},
                          {"type": "minecraft:height_range", "height": height}, {"type": "minecraft:biome"}],
        })
    write_json(os.path.join(DATA, "neoforge", "biome_modifier", "ore_ferrite.json"), {
        "type": "neoforge:add_features", "biomes": "#minecraft:is_overworld",
        "features": [m("ore_ferrite"), m("ore_ferrite_small")], "step": "underground_ores",
    })

# --------------------------------------------------------------------------- data

# Blocks that drop themselves (the cable bus drops its pieces from code instead).
BLOCKS = ["vault_chest", "wireless_antenna", "autocrafter", "advanced_autocrafter", "job_requester", "terminal", "crafting_terminal", "pattern_terminal", "pattern_provider", "advanced_pattern_provider",
          "interface", "advanced_interface", "network_lock", "crafting_status_terminal", "pattern_access_terminal", "universal_terminal",
          "disk_drive", "advanced_disk_drive", "disk_workbench", "power_cell", "creative_power_cell", "coal_generator", "solar_panel", "potato_battery",
          "wireless_hub", "advanced_wireless_hub", "wireless_client", "advanced_wireless_client"]
# Blocks whose drop keeps data from the block: Wireless Clients keep their link.
# Disk Drives keep their disks, and Pattern Providers their patterns and cards, as a shulker box keeps its contents; and
# both keep their settings.
KEEPS_COMPONENTS = {"wireless_client": [m("wireless_link")], "advanced_wireless_client": [m("wireless_link")],
                    **{b: ["minecraft:container", m("device_settings")] for b in
                       ("disk_drive", "advanced_disk_drive", "pattern_provider", "advanced_pattern_provider")}}
MINEABLE = BLOCKS + ["cable"]


def loot_tables():
    for b in BLOCKS:
        write_json(os.path.join(DATA, "loot_table", "blocks", b + ".json"), {
            "type": "minecraft:block",
            "pools": [{
                "bonus_rolls": 0.0,
                "conditions": [{"condition": "minecraft:survives_explosion"}],
                "entries": [{"type": "minecraft:item", "name": m(b), **({"functions": [{
                    "function": "minecraft:copy_components", "source": "block_entity", "include": KEEPS_COMPONENTS[b]}]}
                    if b in KEEPS_COMPONENTS else {})}],
                "rolls": 1.0,
            }],
            "random_sequence": m("blocks/" + b),
        })


def tags():
    path = os.path.join(ROOT, "data", "minecraft", "tags", "block", "mineable", "pickaxe.json")
    write_json(path, {"replace": False, "values": [m(b) for b in MINEABLE + FERRITE_BLOCKS]})


def shaped(name, pattern, key, count=1, category="redstone", conditions=None, keep_contents=False):
    """keep_contents: the result keeps what the device it's made from holds (a Disk Drive's disks)."""
    result = {"id": m(name)}
    if count > 1:
        result["count"] = count
    recipe = {"type": m("keep_contents_shaped") if keep_contents else "minecraft:crafting_shaped", "category": category, "key": key, "pattern": pattern, "result": result}
    if conditions:
        recipe = {"neoforge:conditions": conditions, **recipe}
    write_json(os.path.join(DATA, "recipe", name + ".json"), recipe)


def shapeless(name, ingredients, count=1, category="redstone", result_id=None, conditions=None, keep_contents=False):
    result = {"id": m(result_id or name)}
    if count > 1:
        result["count"] = count
    recipe = {"type": m("keep_contents_shapeless") if keep_contents else "minecraft:crafting_shapeless", "category": category, "ingredients": ingredients, "result": result}
    if conditions:
        recipe = {"neoforge:conditions": conditions, **recipe}
    write_json(os.path.join(DATA, "recipe", name + ".json"), recipe)


RECIPES = []


def recipes():
    I, G, R = "minecraft:iron_ingot", "minecraft:gold_ingot", "minecraft:redstone"
    C = m("vault_circuit")
    # Ferrite from any mod (the c:ingots/ferrite tag) works.
    shaped("vault_circuit", [" R ", "IFI", " R "], {"R": R, "I": I, "F": "#c:ingots/ferrite"}, count=2, category="misc")
    # The better circuits: quartz (the oscillator), gold (the contacts) and a diamond (the processor) on two Vault
    # Circuits; then Echo Shards and Netherite Scrap on two of those for the largest disks.
    A = m("advanced_vault_circuit")
    SC = m("stellar_vault_circuit")
    shaped("advanced_vault_circuit", ["QGQ", "CDC", "QGQ"], {"Q": "#c:gems/quartz", "G": "#c:ingots/gold", "C": C,
                                                            "D": "#c:gems/diamond"}, count=2, category="misc")
    shaped("stellar_vault_circuit", [" E ", "ANA", " E "], {"E": "minecraft:echo_shard", "A": A, "N": "minecraft:netherite_scrap"},
           category="misc")
    RECIPES.extend(["advanced_vault_circuit", "stellar_vault_circuit"])
    # Copper only, so Vault Chests can be linked before the player has found redstone.
    # Copper either side of a Ferrite Ingot (any mod's, via c:ingots/ferrite).
    shaped("cable", ["CFC"], {"C": "minecraft:copper_ingot", "F": "#c:ingots/ferrite"}, count=8)
    shaped("terminal", ["IGI", "ICI", "IRI"], {"I": I, "G": "#c:glass_panes", "C": C, "R": R})
    shapeless("crafting_terminal", [m("terminal"), "minecraft:crafting_table", C])
    shaped("disk_drive", ["III", "CHC", "III"], {"I": I, "C": C, "H": "#c:chests"})
    # Twice the bays, and settings: two drives joined with diamonds and a comparator to sort what goes where
    shaped("advanced_disk_drive", ["GXG", "ARA", "DGD"], {"D": "minecraft:diamond", "G": G, "X": m("disk_drive"), "A": A,
                                                          "R": "minecraft:comparator"}, keep_contents=True)
    shapeless("chest_link", [m("cable"), C, "#c:chests"])
    shapeless("storage_bus", [m("chest_link"), C, G, G])
    write_json(os.path.join(DATA, "recipe", "facade.json"), {"type": m("facade")})
    shapeless("importer", [m("cable"), C, "minecraft:hopper"])
    shapeless("exporter", [m("cable"), C, "minecraft:dropper"])
    shapeless("level_emitter", [m("cable"), C, "minecraft:comparator", "minecraft:redstone_torch"])
    # Monitors: a screen (glass pane and glowstone) on a circuit; the Conversion Monitor adds a hopper
    shapeless("storage_monitor", ["#c:glass_panes", C, "#c:ingots/ferrite", "minecraft:glowstone_dust"])
    shapeless("conversion_monitor", [m("storage_monitor"), "minecraft:hopper"])
    RECIPES.extend(["storage_monitor", "conversion_monitor"])
    shapeless("block_breaker", [m("cable"), C, "minecraft:iron_pickaxe"])
    shapeless("block_placer", [m("cable"), C, "minecraft:dispenser"])
    # Vacuum: an Importer that reaches out, with an ender pearl
    shapeless("vacuum", [m("importer"), "minecraft:ender_pearl"])
    RECIPES.extend(["vacuum"])
    shaped("ferrite_bead", [" N ", "N N", " N "], {"N": "#c:nuggets/ferrite"}, count=2)
    shaped("network_visualizer", ["FGF", "FCF", " K "], {"F": "#c:ingots/ferrite", "G": "#c:glass_panes", "C": m("vault_circuit"),
                                                         "K": m("cable")}, category="misc")
    # Interfaces: where other mods' pipes meet the network. The advanced one costs diamonds, gold and an ender pearl.
    shaped("interface", ["IHI", "CXC", "IHI"], {"I": I, "H": "minecraft:hopper", "C": C, "X": "#c:chests"})
    shaped("advanced_interface", ["GDG", "AXA", "GEG"], {"D": "minecraft:diamond", "G": G, "A": A, "X": m("interface"),
                                                         "E": "minecraft:ender_pearl"})
    # The slim (cable part) Interfaces and the blocks convert into each other.
    shapeless("slim_interface", [m("interface")])
    shapeless("interface_from_slim", [m("slim_interface")], result_id="interface")
    shapeless("slim_advanced_interface", [m("advanced_interface")])
    shapeless("advanced_interface_from_slim", [m("slim_advanced_interface")], result_id="advanced_interface")
    # A lock: iron round a tripwire hook (the latch), on a cable.
    shaped("network_lock", ["IGI", "ITI", "ICI"], {"I": I, "G": G, "T": "minecraft:tripwire_hook", "C": m("cable")})
    # Disks: a housing plus a storage chip. Each chip tier needs three of the tier below.
    D, N = "minecraft:diamond", "minecraft:netherite_ingot"
    Cu = "minecraft:copper_ingot"
    shaped("disk_housing", ["CPC", "C C", "CCC"], {"C": Cu, "P": "#c:glass_panes"}, category="misc")
    shaped("copper_storage_chip", [" C ", "CGC", " C "], {"C": Cu, "G": "#c:glass_blocks"}, category="misc")
    shaped("iron_storage_chip", ["IRI", "XCX", "IXI"], {"R": R, "I": I, "C": C, "X": m("copper_storage_chip")}, category="misc")
    # Day-one storage: a chest of planks around a Copper Storage Chip, with two Cables where it joins a network.
    # The chest is the chip's housing, so it comes with a working Copper Disk installed.
    write_json(os.path.join(DATA, "recipe", "vault_chest.json"), {
        "type": "minecraft:crafting_shaped", "category": "misc",
        "key": {"P": "#minecraft:planks", "D": m("copper_storage_chip"), "G": "#c:glass_panes", "C": m("cable")},
        "pattern": ["PGP", "CDC", "PPP"],
        "result": {"id": m("vault_chest"), "components": {
            "minecraft:container": [{"slot": 0, "item": {"id": m("copper_storage_disk")}}]}},
    })
    # From gold up the chips take an Advanced Vault Circuit; from Stellar up, a Stellar Vault Circuit
    shaped("gold_storage_chip", ["GRG", "XAX", "GXG"], {"G": G, "R": R, "A": A, "X": m("iron_storage_chip")}, category="misc")
    shaped("diamond_storage_chip", ["DRD", "XAX", "DXD"], {"D": D, "R": R, "A": A, "X": m("gold_storage_chip")}, category="misc")
    shaped("netherite_storage_chip", ["DND", "XAX", "DXD"], {"D": D, "N": N, "A": A, "X": m("diamond_storage_chip")}, category="misc")
    # End game: three Netherite chips around a Nether Star, with four End Crystals
    shaped("stellar_storage_chip", ["EXE", "XSX", "ECE"], {"E": "minecraft:end_crystal", "S": "minecraft:nether_star", "C": SC,
                                                         "X": m("netherite_storage_chip")}, category="misc")
    # Past it: three Stellar chips around an Echo Shard with Shulker Shells, then three Galactic chips around a Heavy
    # Core with Dragon's Breath
    shaped("galactic_storage_chip", ["SXS", "XEX", "SCS"], {"S": "minecraft:shulker_shell", "E": "minecraft:echo_shard", "C": SC,
                                                          "X": m("stellar_storage_chip")}, category="misc")
    shaped("cosmic_storage_chip", ["BXB", "XHX", "BCB"], {"B": "minecraft:dragon_breath", "H": "minecraft:heavy_core", "C": SC,
                                                        "X": m("galactic_storage_chip")}, category="misc")
    # Past Cosmic: three Cosmic chips round a Nether Star with Netherite Ingots, then three Quantum chips round a Heavy
    # Core with Nether Stars (each tier four times the size for three times the chips)
    shaped("quantum_storage_chip", ["NXN", "XSX", "NCN"], {"N": "#c:ingots/netherite", "S": "minecraft:nether_star", "C": SC,
                                                         "X": m("cosmic_storage_chip")}, category="misc")
    shaped("singularity_storage_chip", ["SXS", "XHX", "SCS"], {"S": "minecraft:nether_star", "H": "minecraft:heavy_core", "C": SC,
                                                             "X": m("quantum_storage_chip")}, category="misc")
    for tier in TIERS:
        shapeless(f"{tier}_storage_disk", [m("disk_housing"), m(f"{tier}_storage_chip")], category="misc")
    # Fluid disks: the same chips in a housing built around a bucket.
    shaped("fluid_disk_housing", ["CPC", "CBC", "CCC"], {"C": Cu, "P": "#c:glass_panes", "B": "minecraft:bucket"}, category="misc")
    for tier in TIERS:
        shapeless(f"{tier}_fluid_disk", [m("fluid_disk_housing"), m(f"{tier}_storage_chip")], category="misc")
    RECIPES.extend(["fluid_disk_housing"] + [f"{tier}_fluid_disk" for tier in TIERS])
    # Chemical disks (Mekanism): a housing of copper and Mekanism's HDPE Sheets round a glass pane; the same chips.
    # Their recipes only load with Mekanism installed.
    mek = [{"type": "neoforge:mod_loaded", "modid": "mekanism"}]
    shaped("chemical_disk_housing", ["CHC", "HPH", "CCC"], {"C": Cu, "H": "mekanism:hdpe_sheet", "P": "#c:glass_panes"},
           category="misc", conditions=mek)
    for tier in TIERS:
        shapeless(f"{tier}_chemical_disk", [m("chemical_disk_housing"), m(f"{tier}_storage_chip")], category="misc", conditions=mek)
    # FE disks: an FE Disk Housing (a block of redstone where the fluid housing has a bucket) and the same chips
    shaped("energy_disk_housing", ["CPC", "CRC", "CCC"], {"C": Cu, "P": "#c:glass_panes", "R": "minecraft:redstone_block"}, category="misc")
    for tier in TIERS:
        shapeless(f"{tier}_energy_disk", [m("energy_disk_housing"), m(f"{tier}_storage_chip")], category="misc")
    RECIPES.extend(["energy_disk_housing"] + [f"{tier}_energy_disk" for tier in TIERS])
    # Infinite Disks: two water buckets in a fluid housing (an infinite water source); lava over water in an item
    # housing (a cobblestone generator). The buckets come back.
    shaped("infinite_water_disk", [" W ", "AHA", " W "], {"W": "minecraft:water_bucket", "A": A, "H": m("fluid_disk_housing")}, category="misc")
    shaped("infinite_cobblestone_disk", [" L ", "AHA", " W "], {"L": "minecraft:lava_bucket", "W": "minecraft:water_bucket", "A": A,
                                                               "H": m("disk_housing")}, category="misc")
    RECIPES.extend(["infinite_water_disk", "infinite_cobblestone_disk"])
    RECIPES.extend(["vault_chest", "copper_storage_chip", "copper_storage_disk", "disk_housing", "iron_storage_chip", "gold_storage_chip", "diamond_storage_chip", "netherite_storage_chip",
                    "stellar_storage_chip", "stellar_storage_disk", "galactic_storage_chip", "galactic_storage_disk",
                    "cosmic_storage_chip", "cosmic_storage_disk", "quantum_storage_chip", "quantum_storage_disk",
                    "singularity_storage_chip", "singularity_storage_disk"])
    shaped("wireless_terminal", [" E ", "GTG", " G "], {"E": "minecraft:ender_pearl", "G": G, "T": m("terminal")})
    Cu = "minecraft:copper_ingot"
    shaped("coal_generator", ["CCC", "CFC", "SSS"], {"C": Cu, "F": "minecraft:furnace", "S": "#minecraft:stone_crafting_materials"})
    shaped("solar_panel", ["GGG", "CCC"], {"G": "#c:glass_blocks", "C": Cu})
    shaped("power_cell", ["ICI", "CBC", "ICI"], {"I": I, "C": Cu, "B": "minecraft:copper_block"})
    shapeless("potato_battery", ["minecraft:potato", "minecraft:copper_nugget", "minecraft:iron_nugget"])
    RECIPES.extend(["coal_generator", "solar_panel", "potato_battery", "power_cell"])
    shaped("wireless_antenna", [" E ", "ICI", "IGI"], {"E": "minecraft:ender_pearl", "I": I, "C": C, "G": G})
    RECIPES.extend(["wireless_antenna"])
    # Wireless Hub and Client: the main network's end and the remote end of a cable-less link.
    E, EYE = "minecraft:ender_pearl", "minecraft:ender_eye"
    shaped("wireless_hub", ["EAE", "CRC", "III"], {"E": E, "A": m("wireless_antenna"), "C": C, "R": "minecraft:redstone_block", "I": I})
    shaped("wireless_client", ["IEI", "CRC", "III"], {"E": E, "C": C, "R": R, "I": I})
    # The Dimensional Upgrades (and Ender Eyes) are what earn the advanced tier its reach; gold rounds it out
    GI = "minecraft:gold_ingot"
    shaped("advanced_wireless_hub", ["GXG", "YHY", "GXG"], {"G": GI, "X": m("dimensional_upgrade"), "Y": EYE, "H": m("wireless_hub")})
    shaped("advanced_wireless_client", [" X ", "GWG", " Y "], {"G": GI, "X": m("dimensional_upgrade"), "Y": EYE, "W": m("wireless_client")})
    shaped("link_upgrade", ["IEI", "CRC", "IEI"], {"I": I, "E": E, "C": C, "R": R}, category="misc")
    RECIPES.extend(["wireless_hub", "wireless_client", "advanced_wireless_hub", "advanced_wireless_client", "link_upgrade"])
    shaped("autocrafter", ["ICI", "RTR", "ICI"], {"I": I, "C": C, "R": R, "T": "minecraft:crafting_table"})
    # The kit turns an Autocrafter into an Advanced one: crafted together, or sneak-used on one already placed
    # Within reach once diamonds and Advanced Vault Circuits are: no Nether Star, End Crystals or netherite
    shaped("autocrafter_upgrade_kit", ["DGD", "VAV", "DGD"], {"D": "#c:gems/diamond", "G": "#c:storage_blocks/gold",
                                                            "A": m("autocrafter"), "V": m("advanced_vault_circuit")})
    shapeless("advanced_autocrafter", [m("autocrafter"), m("autocrafter_upgrade_kit")])
    shaped("blank_pattern", [" P ", "PCP", " P "], {"P": "minecraft:paper", "C": C}, count=4, category="misc")
    shapeless("pattern_terminal", [m("terminal"), m("blank_pattern"), C])
    shaped("pattern_provider", ["ICI", "PHP", "ICI"], {"I": I, "C": C, "P": m("blank_pattern"), "H": "minecraft:hopper"})
    # The slim (cable part) provider and the block convert into each other.
    shapeless("slim_pattern_provider", [m("pattern_provider")], keep_contents=True)
    shapeless("pattern_provider_from_slim", [m("slim_pattern_provider")], result_id="pattern_provider", keep_contents=True)
    # Advanced Pattern Provider: a provider with gold, diamonds and Advanced Vault Circuits; and its slim form
    shaped("advanced_pattern_provider", ["GDG", "AXA", "GDG"], {"D": "minecraft:diamond", "G": "minecraft:gold_ingot",
                                                               "A": m("advanced_vault_circuit"), "X": m("pattern_provider")}, keep_contents=True)
    shapeless("slim_advanced_pattern_provider", [m("advanced_pattern_provider")], keep_contents=True)
    shapeless("advanced_pattern_provider_from_slim", [m("slim_advanced_pattern_provider")], result_id="advanced_pattern_provider", keep_contents=True)
    shapeless("crafting_status_terminal", [m("terminal"), m("vault_circuit"), "minecraft:clock"])
    shaped("job_requester", ["FKF", "CTC", "FWF"], {"F": "#c:ingots/ferrite", "K": "minecraft:comparator", "C": C,
                                                    "T": m("terminal"), "W": "minecraft:clock"})
    shapeless("pattern_access_terminal", [m("terminal"), m("blank_pattern"), "minecraft:ender_pearl"])
    shapeless("pattern_editor", [m("blank_pattern"), C, "#c:ingots/ferrite"], category="misc")
    shaped("disk_workbench", ["ICI", "HWH", "III"], {"I": I, "C": C, "H": m("disk_housing"), "W": "minecraft:crafting_table"})
    RECIPES.append("disk_workbench")
    # One terminal for every crafting job: the four job terminals combined
    shapeless("universal_terminal", [m("crafting_terminal"), m("pattern_terminal"), m("pattern_access_terminal"),
                                     m("crafting_status_terminal")])
    RECIPES.extend(["pattern_editor"])
    # Portable Vault: a Terminal over a Vault Circuit in an iron case
    shaped("portable_vault", [" T ", "ICI", " I "], {"T": m("terminal"), "C": C, "I": I}, category="misc")
    RECIPES.extend(["portable_vault"])
    RECIPES.extend(["autocrafter", "advanced_autocrafter", "autocrafter_upgrade_kit", "blank_pattern", "pattern_terminal", "pattern_provider", "slim_pattern_provider",
                    "pattern_provider_from_slim", "advanced_pattern_provider", "slim_advanced_pattern_provider", "advanced_pattern_provider_from_slim", "crafting_status_terminal", "pattern_access_terminal", "universal_terminal", "job_requester"])
    shapeless("wireless_crafting_terminal", [m("wireless_terminal"), "minecraft:crafting_table", C])
    # The other wireless terminals: a Wireless Terminal and the block terminal it carries
    for kind in ["pattern_terminal", "pattern_access_terminal", "crafting_status_terminal", "universal_terminal"]:
        shapeless("wireless_" + kind, [m("wireless_terminal"), m(kind)])
        RECIPES.append("wireless_" + kind)
    shaped("range_upgrade", [" E ", "GCG", " R "], {"E": "minecraft:ender_pearl", "G": G, "C": C, "R": R}, category="misc")
    shaped("dimensional_upgrade", ["EDE", "AXA", "EDE"],
           {"E": "minecraft:ender_eye", "D": "minecraft:diamond", "A": m("advanced_vault_circuit"), "X": m("range_upgrade")}, category="misc")
    shaped("speed_upgrade", ["RSR", "SCS", "RSR"], {"R": R, "S": "minecraft:sugar", "C": C}, category="misc")
    shaped("stack_upgrade", ["RHR", "ICI", "RHR"], {"R": R, "H": "#c:chests", "I": I, "C": C}, category="misc")
    shaped("redstone_card", ["RTR", "QCQ", "RTR"], {"R": R, "T": "minecraft:redstone_torch", "Q": "minecraft:quartz", "C": C}, category="misc")
    RECIPES.extend(["wireless_crafting_terminal", "range_upgrade", "dimensional_upgrade", "speed_upgrade", "stack_upgrade", "redstone_card"])
    # Wireless terminal expansion cards
    E = "minecraft:ender_pearl"
    shaped("magnet_card", ["IRI", "ECE", "IRI"], {"I": I, "R": R, "E": E, "C": C}, category="misc")
    shaped("restock_card", ["IHI", "RCR", "IHI"], {"I": I, "H": "minecraft:hopper", "R": R, "C": C}, category="misc")
    # Auto-stock Card: a Restock Card that counts (a comparator) and reaches the whole inventory (a chest)
    shapeless("auto_stock_card", [m("restock_card"), "minecraft:comparator", "#c:chests"], category="misc")
    RECIPES.extend(["auto_stock_card"])
    shaped("pick_block_card", [" S ", "RCR", " E "], {"S": "minecraft:spyglass", "R": R, "C": C, "E": E}, category="misc")
    shaped("universal_card", [" U ", "ECE", " R "], {"U": m("universal_terminal"), "E": E, "C": C, "R": R}, category="misc")
    # Autocrafting Card: within reach once there's a network: paper, redstone, a circuit and a crafting table
    shaped("autocrafting_card", [" P ", "RCR", " W "], {"P": "minecraft:paper", "R": R, "C": C, "W": "minecraft:crafting_table"},
           category="misc")
    # FE Card: cheap, mostly redstone and copper, so every machine can have one
    shaped("energy_card", ["RCR", "KVK", "RCR"], {"R": R, "C": "minecraft:copper_ingot", "K": "minecraft:redstone_torch", "V": C},
           category="misc")
    # Charging Card: gold and a lightning rod around a circuit
    shaped("charging_card", ["GLG", "RCR", "GLG"], {"G": "minecraft:gold_ingot", "L": "minecraft:lightning_rod", "R": R, "C": C}, category="misc")
    RECIPES.extend(["magnet_card", "restock_card", "pick_block_card", "universal_card", "autocrafting_card", "energy_card", "charging_card"])
    # Accelerator Card: two clocks and two Speed Upgrades round an Advanced Vault Circuit, in gold
    shaped("accelerator_card", ["GKG", "SAS", "GKG"], {"G": "minecraft:gold_ingot", "K": "minecraft:clock", "S": m("speed_upgrade"),
                                                      "A": m("advanced_vault_circuit")}, category="misc")
    RECIPES.extend(["accelerator_card"])
    RECIPES.extend(["storage_bus", "level_emitter", "interface", "advanced_interface", "slim_interface", "interface_from_slim",
                    "slim_advanced_interface", "advanced_interface_from_slim", "network_lock", "block_breaker", "block_placer", "ferrite_bead", "network_visualizer"])
    RECIPES.extend(["vault_circuit", "cable", "terminal", "crafting_terminal", "disk_drive", "advanced_disk_drive", "chest_link", "importer",
                    "exporter", "iron_storage_disk", "gold_storage_disk", "diamond_storage_disk",
                    "netherite_storage_disk", "wireless_terminal"])
    # Unlock every recipe in the recipe book as soon as the player has iron or copper.
    write_json(os.path.join(DATA, "advancement", "recipes", "unlock_all.json"), {
        "parent": "minecraft:recipes/root",
        "criteria": {
            "has_iron": {"trigger": "minecraft:inventory_changed",
                         "conditions": {"items": [{"items": "minecraft:iron_ingot"}]}},
            "has_copper": {"trigger": "minecraft:inventory_changed",
                           "conditions": {"items": [{"items": "minecraft:copper_ingot"}]}},
        },
        "requirements": [["has_iron", "has_copper"]],
        "rewards": {"recipes": [m(r) for r in RECIPES]},
    })


GUIDE = [
    # id, parent, icon, criterion item(s), title, description
    ("root", None, "terminal", ["minecraft:copper_ingot"], "Iron Vault",
     "It all starts with copper. Pick some up to unlock every Iron Vault recipe."),
    ("ferrite", "root", "ferrite_ingot", [m("ferrite_ingot")], "Magnetic Personality",
     "Smelt Ferrite ore into a Ferrite Ingot. Vault Circuits are made with it."),
    ("vault_chest", "root", "vault_chest", [m("vault_chest")], "Day One Storage",
     "Craft a Vault Chest: planks, a glass pane on top and a Copper Storage Chip inside. Searchable, no power needed."),
    ("generator", "vault_chest", "coal_generator", [m("coal_generator"), m("solar_panel"), m("potato_battery")], "Power Up",
     "Craft a Coal Generator, a Solar Panel or a Potato Battery. No redstone needed."),
    ("power_cell", "generator", "power_cell", [m("power_cell")], "Charged Up",
     "Craft a Power Cell and put your generator next to it. Every network needs one to run."),
    ("circuit", "power_cell", "vault_circuit", [m("vault_circuit")], "The Brains",
     "Craft Vault Circuits from iron, a Ferrite Ingot and redstone. Every Iron Vault device uses one."),
    ("cable", "vault_chest", "cable", [m("cable")], "Wired Up",
     "Craft Cable from copper and a Ferrite Ingot and link your Vault Chests: each one shows them all. No channels, no limits."),
    ("chest_link", "circuit", "chest_link", [m("chest_link")], "Chests, Assemble!",
     "Craft a Chest Link and place it against a chest. That chest is now network storage."),
    ("terminal", "chest_link", "terminal", [m("terminal")], "Everything at a Glance",
     "Craft a Terminal and connect it. Search, sort, and take any item from every linked chest."),
    ("crafting_terminal", "terminal", "crafting_terminal", [m("crafting_terminal")], "Craft from the Cloud",
     "Upgrade to a Crafting Terminal. Its grid refills from storage, so shift-click to craft in bulk."),
    ("disk_drive", "terminal", "disk_drive", [m("disk_drive")], "Dense Storage",
     "Craft a Disk Drive and some Storage Disks to hold thousands of items in one block."),
    ("diamond_disk", "disk_drive", "diamond_storage_disk", [m("diamond_storage_disk"), m("netherite_storage_disk")],
     "Bigger on the Inside", "Craft a Diamond or Netherite Storage Disk."),
    ("stellar_disk", "diamond_disk", "stellar_storage_disk", [m("stellar_storage_disk"), m("stellar_fluid_disk")],
     "A Million Little Things", "Craft a Stellar Storage Disk: over a million items in one disk."),
    ("cosmic_disk", "stellar_disk", "cosmic_storage_disk", [m("cosmic_storage_disk"), m("cosmic_fluid_disk")],
     "Bigger Than Big", "Craft a Cosmic Storage Disk: almost 17 million items in one disk."),
    ("singularity_disk", "cosmic_disk", "singularity_storage_disk", [m("singularity_storage_disk"), m("singularity_fluid_disk")],
     "Event Horizon", "Craft a Singularity Storage Disk: over 268 million items in one disk."),
    ("automation", "terminal", "importer", [m("importer"), m("exporter")], "Hands Off",
     "Craft an Importer or Exporter to move items between the network and machines automatically."),
    ("interface", "automation", "interface", [m("interface"), m("advanced_interface"), m("slim_interface"), m("slim_advanced_interface")], "Open Door Policy",
     "Craft an Interface. Pipes, hoppers and any other block next to it can put items and fluids into the network through it, and take out what it keeps ready."),
    ("disk_workbench", "disk_drive", "disk_workbench", [m("disk_workbench")], "A Place for Everything",
     "Craft a Disk Workbench: give a disk its own filter, or move its contents to another disk."),
    ("network_lock", "terminal", "network_lock", [m("network_lock")], "Members Only",
     "Craft a Network Lock: only you and the players you trust can use, build onto or break the network it is part of."),
    ("level_emitter", "automation", "level_emitter", [m("level_emitter")], "A Watched Pot",
     "Craft a Level Emitter: a redstone signal when the network holds enough of something, or too little."),
    ("world_parts", "automation", "block_breaker", [m("block_breaker"), m("block_placer"), m("vacuum")], "Heavy Machinery",
     "Craft a Block Breaker, a Block Placer or a Vacuum: the network mines, builds and gathers right in front of a cable."),
    ("pattern_terminal", "crafting_terminal", "pattern_terminal", [m("pattern_terminal")], "Write It Down",
     "Craft a Pattern Encoding Terminal and encode a recipe onto a Blank Pattern. No ingredients needed."),
    ("autocrafting", "pattern_terminal", "autocrafter", [m("autocrafter")], "Let It Craft Itself",
     "Put a crafting pattern in an Autocrafter, then request its result from any Terminal."),
    ("advanced_autocrafter", "autocrafting", "advanced_autocrafter", [m("advanced_autocrafter")], "Many Hands",
     "Craft an Advanced Autocrafter. It works on several steps of a job at once."),
    ("pattern_provider", "autocrafting", "pattern_provider", [m("pattern_provider"), m("advanced_pattern_provider")], "Machine Learning",
     "Put a processing pattern in a Pattern Provider next to a furnace or machine. Jobs feed it for you."),
    ("crafting_status", "autocrafting", "crafting_status_terminal", [m("crafting_status_terminal"), m("universal_terminal")],
     "Progress Report", "Craft a Crafting Status Terminal to watch every crafting job, and cancel the ones you don't need."),
    ("job_requester", "autocrafting", "job_requester", [m("job_requester")], "Stocked Up",
     "Craft a Job Requester. It asks your Autocrafters for jobs to keep items in stock."),
    ("universal_terminal", "crafting_status", "universal_terminal", [m("universal_terminal")], "One Screen to Rule Them All",
     "Combine the Crafting, Pattern Encoding, Pattern Access and Crafting Status Terminals into a Universal Terminal."),
    ("wireless", "terminal", "wireless_terminal", [m("wireless_terminal")], "Pocket Vault",
     "Craft a Wireless Terminal and a Wireless Antenna. Sneak-use the terminal on the network to bind it."),
    ("wireless_cards", "wireless", "magnet_card", [m("magnet_card"), m("restock_card"), m("auto_stock_card"), m("pick_block_card"), m("universal_card")],
     "Feature Creep", "Craft an expansion card for your Wireless Terminal: Magnet, Restock, Auto-stock, Pick Block or Universal."),
    ("wireless_hub", "wireless", "wireless_hub", [m("wireless_hub"), m("advanced_wireless_hub")], "No Strings Attached",
     "Craft a Wireless Hub, then link Wireless Clients to it to join other networks to yours without cable."),
]


def advancements(lang):
    for adv_id, parent, icon, items, title, desc in GUIDE:
        key = f"advancements.{MOD}.{adv_id}"
        lang[key + ".title"] = title
        lang[key + ".description"] = desc
        display = {
            "icon": {"id": m(icon)},
            "title": {"translate": key + ".title"},
            "description": {"translate": key + ".description"},
        }
        if parent is None:
            display["background"] = "minecraft:gui/advancements/backgrounds/stone"
            display["show_toast"] = False
            display["announce_to_chat"] = False
        criteria = {f"has_{i}": {"trigger": "minecraft:inventory_changed",
                                 "conditions": {"items": [{"items": item}]}}
                    for i, item in enumerate(items)}
        adv = {"display": display, "criteria": criteria, "requirements": [list(criteria.keys())]}
        if parent:
            adv["parent"] = m("guide/" + parent)
        write_json(os.path.join(DATA, "advancement", "guide", adv_id + ".json"), adv)


# --------------------------------------------------------------------------- lang

def build_lang():
    lang = {
        "itemGroup.ironvault": "Iron Vault",
        "block.ironvault.cable": "Cable",
        "block.ironvault.terminal": "Terminal",
        "block.ironvault.crafting_terminal": "Crafting Terminal",
        "block.ironvault.pattern_terminal": "Pattern Encoding Terminal",
        "block.ironvault.pattern_provider": "Pattern Provider",
        "block.ironvault.advanced_pattern_provider": "Advanced Pattern Provider",
        "block.ironvault.crafting_status_terminal": "Crafting Status Terminal",
        "block.ironvault.pattern_access_terminal": "Pattern Access Terminal",
        "block.ironvault.universal_terminal": "Universal Terminal",
        "gui.ironvault.tab.crafting": "Crafting",
        "gui.ironvault.tab.pattern": "Pattern Encoding",
        "gui.ironvault.tab.access": "Pattern Access",
        "gui.ironvault.tab.status": "Crafting Status",
        "gui.ironvault.status.none": "No crafting jobs",
        "gui.ironvault.status.job": "%s",
        "gui.ironvault.status.queued": "Queued (#%s)",
        "gui.ironvault.status.step_helped": "Step %s of %s, +%s helping",
        "gui.ironvault.status.helpers": "Spare Autocrafters helping: %s",
        "gui.ironvault.status.waiting_for": "Waiting for %s",
        "gui.ironvault.status.awaiting": "Waiting for machines to return:",
        "gui.ironvault.status.machine": "Machine",
        "gui.ironvault.status.machine.more": "%s +%s",
        "gui.ironvault.status.machine.times": "%s ×%s",
        "gui.ironvault.status.machine.eta": "%s: %s left",
        "gui.ironvault.status.machine.low_fuel": "%s is low on fuel",
        "gui.ironvault.status.machine.to_go": "%s: %s to go",
        "gui.ironvault.status.machine.waiting_on": "Waiting on %s",
        "gui.ironvault.status.machine.no_fuel": "%s is out of fuel",
        "gui.ironvault.status.machine.output_full": "%s is full",
        "gui.ironvault.status.machine.unloaded": "Machine at %s isn't loaded",
        "gui.ironvault.status.machine.missing": "Machine at %s is gone",
        "gui.ironvault.status.machine.at": "%s at %s, %s, %s",
        "gui.ironvault.status.machine.at_dim": "%s at %s, %s, %s (%s)",
        "gui.ironvault.status.machine.cooking": "Cooking %s (%s%%)",
        "gui.ironvault.status.machine.holds": "Holds %s",
        "gui.ironvault.status.machine.working": "Working",
        "gui.ironvault.status.machine.done": "Done",
        "gui.ironvault.status.machine.ready": "%s ready to collect",
        "gui.ironvault.status.machine.fuel": "Fuel: %s",
        "gui.ironvault.status.machine.no_fuel.hint": "Out of fuel: put fuel in its side",
        "gui.ironvault.status.machine.fuel_short": "Not enough fuel to finish",
        "gui.ironvault.status.machine.output_full.hint": "Its output slot is full: empty it",
        "gui.ironvault.status.machine.unloaded.hint": "Its chunk isn't loaded, so it's paused",
        "gui.ironvault.status.machine.missing.hint": "It was broken or replaced",
        "gui.ironvault.status.machine.left": "About %s left",
        "gui.ironvault.status.machine.others": "...and %s more",
        "gui.ironvault.status.cancel": "Cancel job",
        "gui.ironvault.status.cancel.tooltip": "Its items go back into storage.",
        "gui.ironvault.access.none": "No Autocrafters or Pattern Providers",
        "gui.ironvault.access.at": "At %s, %s, %s",
        "gui.ironvault.access.crafting": "Takes crafting patterns",
        "gui.ironvault.access.processing": "Takes processing patterns",
        "gui.ironvault.access.locate": "Click to outline it in the world",
        "gui.ironvault.access.provider_by": "%s by the %s",
        "gui.ironvault.access.search": "Search patterns...",
        "gui.ironvault.access.search.tooltip": "Shows the machines with a pattern that makes or uses what you type, or named that. @mod for a mod, #tag for a tag.",
        "gui.ironvault.access.no_match": "No pattern makes or uses that",
        "block.ironvault.disk_drive": "Disk Drive",
        "block.ironvault.advanced_disk_drive": "Advanced Disk Drive",
        "item.ironvault.chest_link": "Chest Link",
        "item.ironvault.storage_bus": "Storage Bus",
        "item.ironvault.slim_pattern_provider": "Slim Pattern Provider",
        "item.ironvault.slim_advanced_pattern_provider": "Slim Advanced Pattern Provider",
        "item.ironvault.slim_interface": "Slim Interface",
        "item.ironvault.slim_advanced_interface": "Slim Advanced Interface",
        "item.ironvault.level_emitter": "Level Emitter",
        "item.ironvault.storage_monitor": "Storage Monitor",
        "item.ironvault.conversion_monitor": "Conversion Monitor",
        "message.ironvault.monitor.locked": "Monitor locked",
        "message.ironvault.monitor.unlocked": "Monitor unlocked",
        "message.ironvault.monitor.is_locked": "Locked: sneak-use it empty-handed to unlock it",
        "gui.ironvault.level_emitter.at_least": "On at least",
        "gui.ironvault.level_emitter.below": "On below",
        "gui.ironvault.level_emitter.mode.tooltip": "On at least / On below: by how much the network holds. Latched: on once it holds less than the first amount, off once it holds the second (a farm fills up, then stops). While crafting: while a job is making it. To craft: it becomes craftable, and a job that needs it turns the signal on until it has come in. Shift-click goes back a mode.",
        "gui.ironvault.level_emitter.latched": "Latched: low to full",
        "gui.ironvault.level_emitter.while_crafting": "On while crafting it",
        "gui.ironvault.level_emitter.to_craft": "On to craft it",
        "gui.ironvault.level_emitter.off_at": "Off at",
        "gui.ironvault.level_emitter.until.tooltip": "Once on, the signal stays on until the network holds this many (buckets for a fluid or chemical).",
        "gui.ironvault.level_emitter.while_crafting.hint": "On while a crafting job is making it, or waits for it to come back from a machine.",
        "gui.ironvault.level_emitter.to_craft.hint": "Terminals list it as craftable. A job that needs it turns the signal on until it arrives.",
        "gui.ironvault.level_emitter.threshold": "Amount",
        "gui.ironvault.level_emitter.threshold.tooltip": "How many items (buckets for a fluid) switch the signal.",
        "gui.ironvault.level_emitter.items": "items",
        "gui.ironvault.level_emitter.buckets": "buckets",
        "gui.ironvault.level_emitter.stored": "In the network: %s",
        "gui.ironvault.level_emitter.empty": "Click with an item to watch it",
        "gui.ironvault.level_emitter.slot": "Left-click: the item, or the fluid in a bucket. Right-click: the item itself. Empty hand: clear.",
        "gui.ironvault.level_emitter.nothing": "Watching nothing: no signal",
        "gui.ironvault.level_emitter.on": "Signal on",
        "gui.ironvault.level_emitter.off": "Signal off",
        "item.ironvault.importer": "Importer",
        "config.jade.plugin_ironvault.device": "Iron Vault devices",
        "jade.ironvault.locked": "Locked to %s",
        "jade.ironvault.disks": "Disks: %s / %s",
        "jade.ironvault.filter.allow": "Filter: allow list",
        "jade.ironvault.filter.block": "Filter: block list",
        "jade.ironvault.filter.exact": ", exact",
        "jade.ironvault.filter.voids": ", voids excess",
        "jade.ironvault.priority": "Priority: %s",
        "jade.ironvault.helping": "Helping: making %s",
        "item.ironvault.block_breaker": "Block Breaker",
        "item.ironvault.block_placer": "Block Placer",
        "item.ironvault.vacuum": "Vacuum",
        "item.ironvault.ferrite_bead": "Ferrite Bead",
        "item.ironvault.network_visualizer": "Network Visualizer",
        "item.ironvault.pattern_editor": "Pattern Editor",
        "item.ironvault.portable_vault": "Portable Vault",
        "tooltip.ironvault.device_settings": "Keeps the settings it had",
        "tooltip.ironvault.portable_vault.empty": "No disk: use it and put one in the slot at the right",
        "tooltip.ironvault.portable_vault.disk": "Disk: %s",
        "gui.ironvault.no_storage.portable_hint": "Put a disk in the slot at the right",
        "gui.ironvault.empty.portable": "The disk is empty",
        "gui.ironvault.pattern_editor.by": "By",
        "gui.ironvault.pattern_editor.factor.tooltip": "The factor to multiply or divide by. Shift-click to change it by 10.",
        "gui.ironvault.pattern_editor.multiply": "Multiply",
        "gui.ironvault.pattern_editor.multiply.tooltip": "Multiplies every amount in the processing patterns above, inputs and outputs, by the factor. A pattern stays as it was if an amount would pass 99 items or 99 buckets. Crafting patterns keep the amounts their recipe sets.",
        "gui.ironvault.pattern_editor.divide": "Divide",
        "gui.ironvault.pattern_editor.divide.tooltip": "Divides every amount in the processing patterns above by the factor. A pattern stays as it was unless all its amounts divide evenly.",
        "gui.ironvault.pattern_editor.swap": "Swap the two (to undo a replace)",
        "gui.ironvault.pattern_editor.replace": "Replace",
        "gui.ironvault.pattern_editor.replace.tooltip": "Puts the right-hand item, fluid or chemical in place of the left-hand one in every pattern above, in the same amounts. A crafting or smithing pattern changes only if a recipe takes the new ingredients, and then makes what that recipe makes; a stonecutting pattern only if its result stays the same.",
        "gui.ironvault.pattern_editor.from": "What to replace",
        "gui.ironvault.pattern_editor.to": "What takes its place",
        "gui.ironvault.pattern_editor.ghost.tooltip": "Click with an item, or with a bucket or tank for the fluid or chemical in it (right-click for the bucket or tank itself). Click with an empty hand to clear.",
        "gui.ironvault.pattern_editor.needs_patterns": "Put encoded patterns in the slots above first.",
        "gui.ironvault.pattern_editor.needs_pair": "Set both slots: what to replace, then what replaces it, of one kind.",
        "gui.ironvault.pattern_editor.changed": "Changed: %s",
        "gui.ironvault.pattern_editor.unchanged": "Unchanged: %s",
        "gui.ironvault.pattern_editor.why.multiply": "Red: crafting patterns, or over 99 (items or buckets).",
        "gui.ironvault.pattern_editor.why.divide": "Red: crafting patterns, or not evenly divisible.",
        "gui.ironvault.pattern_editor.why.replace": "Red: not used there, or no recipe fits.",
        "gui.ironvault.pattern_editor.hint": "Put patterns in, then multiply, divide or replace. Closing gives them back.",
        "gui.ironvault.visualizer.link.connected": "Connected",
        "gui.ironvault.visualizer.link.waiting": "Waiting for a place (add a Link Upgrade)",
        "gui.ironvault.visualizer.link.out_of_range": "Out of range",
        "gui.ironvault.visualizer.link.too_far": "Out of range: %s blocks away, the hub reaches %s",
        "gui.ironvault.visualizer.link.unloaded": "Not loaded",
        "gui.ironvault.visualizer.link.client_at": "Client in %s: %s",
        "gui.ironvault.visualizer.link.hub_at": "Hub in %s: %s",
        "message.ironvault.visualizer.picked": "Showing the network at %s, %s, %s",
        "message.ironvault.visualizer.cleared": "No longer showing a network",
        "message.ironvault.visualizer.hint": "Right-click a cable or device to show its network",
        "message.ironvault.visualizer.gone": "The network it showed is gone, or not loaded",
        "message.ironvault.visualizer.locked": "That network is locked",
        "message.ironvault.visualizer.summary": "%s devices, %s cables, %s parts, %s wireless links",
        "item.ironvault.guide": "Iron Vault Guide",
        "item.ironvault.guide.tooltip": "Everything about Iron Vault, in a book",
        "gui.ironvault.block_breaker.label": "Tool",
        "gui.ironvault.block_breaker.tool_hint": "Breaks what this tool is made for and wears it out.",
        "gui.ironvault.block_breaker.pattern_hint": "Out of tools: gets the pattern's tool.",
        "gui.ironvault.block_breaker.tool_slot": "The tool to break blocks with. It only breaks blocks this tool is made for (a pickaxe: stone, not dirt), its enchantments apply, and it wears out as in your hand.",
        "gui.ironvault.block_breaker.pattern_slot": "A pattern for its tool. When the tool breaks, it takes an unused one from storage, or has the Autocrafters craft one.",
        "gui.ironvault.block_breaker.no_tool": "Needs a tool to break with",
        "gui.ironvault.block_breaker.crafting_tool": "Out of tools: crafting one",
        "gui.ironvault.block_breaker.cant_craft": "Out of tools; can't craft one",
        "gui.ironvault.block_breaker.working": "Breaks the block in front of it",
        "gui.ironvault.block_breaker.idle": "Waiting for a block to break",
        "gui.ironvault.block_breaker.needs_tool": "Wrong tool for this block",
        "gui.ironvault.block_breaker.full": "No room for the drops",
        "gui.ironvault.block_breaker.refused": "Can't break this block",
        "gui.ironvault.block_placer.label": "Blocks to place:",
        "gui.ironvault.block_placer.working": "Places blocks in front of it",
        "gui.ironvault.block_placer.idle": "Waiting for the space to clear",
        "gui.ironvault.block_placer.refused": "Can't place a block here",
        "gui.ironvault.block_placer.nothing_listed": "List the blocks to place",
        "gui.ironvault.block_placer.none_stored": "No listed block is stored",
        "gui.ironvault.block_placer.slot": "Click with a block to list it, or shift-click one in your inventory. The placer uses the first listed block the network holds.",
        "gui.ironvault.vacuum.working": "Pulling in items",
        "gui.ironvault.vacuum.idle": "No items in range",
        "gui.ironvault.vacuum.full": "Storage is full: items stay where they lie",
        "gui.ironvault.vacuum.slot": "Click with an item to list it, or shift-click one in your inventory. Items match by kind, whatever their damage, enchantments or name.",
        "gui.ironvault.vacuum.mode.tooltip": "Only listed items: pulls in only what's listed. All but listed: pulls in everything else (with an empty list, everything).",
        "gui.ironvault.vacuum.range": "Range: %s (%s)",
        "gui.ironvault.vacuum.range.tooltip": "It takes items lying within this many blocks of the block in front of it, in every direction: 0 is just that block. Items a player throws wait two seconds first, as for picking them up. Every 2 blocks of range cost 1 FE/t more.",
        "gui.ironvault.vacuum.range_down": "Reach less far",
        "gui.ironvault.vacuum.range_up": "Reach further",
        "item.ironvault.exporter": "Exporter",
        "item.ironvault.facade": "Facade",
        "item.ironvault.facade.of": "%s Facade",
        "message.ironvault.linked_to": "Linked to: %s",
        "gui.ironvault.priority": "Priority",
        "gui.ironvault.access.both": "In & Out",
        "gui.ironvault.access.insert_only": "In Only",
        "gui.ironvault.access.extract_only": "Out Only",
        "gui.ironvault.storage_bus.allow": "Allow listed",
        "gui.ironvault.storage_bus.block": "Block listed",
        "gui.ironvault.storage_bus.hint": "Empty filter = accept all",
        "gui.ironvault.storage_bus.filter_tooltip": "The filter limits what the network may store here. Everything stored is still visible.",
        "gui.ironvault.storage_bus.access_tooltip": "In Only: the network can store here but not see or take items. Out Only: the network never adds items.",
        "gui.ironvault.storage_bus.limit": "Limit",
        "gui.ironvault.storage_bus.limit.each": "of each",
        "gui.ironvault.storage_bus.limit.tooltip": "The network puts at most this many of each item here (this many buckets of each fluid or chemical); the rest goes to other storage. What's already here stays. Empty: no limit.",
        "item.ironvault.vault_circuit": "Vault Circuit",
        "item.ironvault.advanced_vault_circuit": "Advanced Vault Circuit",
        "item.ironvault.stellar_vault_circuit": "Stellar Vault Circuit",
        "block.ironvault.vault_chest": "Vault Chest",
        "block.ironvault.ferrite_ore": "Ferrite Ore",
        "block.ironvault.deepslate_ferrite_ore": "Deepslate Ferrite Ore",
        "block.ironvault.raw_ferrite_block": "Block of Raw Ferrite",
        "block.ironvault.ferrite_block": "Block of Ferrite",
        "item.ironvault.raw_ferrite": "Raw Ferrite",
        "item.ironvault.ferrite_ingot": "Ferrite Ingot",
        "item.ironvault.ferrite_nugget": "Ferrite Nugget",
        "crop.ironvault.ferrite": "Ferrite",
        "tag.item.c.ores.ferrite": "Ferrite Ores",
        "tag.item.c.raw_materials.ferrite": "Raw Ferrite",
        "tag.item.c.ingots.ferrite": "Ferrite Ingots",
        "tag.item.c.nuggets.ferrite": "Ferrite Nuggets",
        "tag.item.c.storage_blocks.ferrite": "Ferrite Storage Blocks",
        "tag.item.c.storage_blocks.raw_ferrite": "Raw Ferrite Storage Blocks",
        "block.ironvault.autocrafter": "Autocrafter",
        "block.ironvault.advanced_autocrafter": "Advanced Autocrafter",
        "block.ironvault.job_requester": "Job Requester",
        "block.ironvault.interface": "Interface",
        "block.ironvault.advanced_interface": "Advanced Interface",
        "block.ironvault.network_lock": "Network Lock",
        "block.ironvault.disk_workbench": "Disk Workbench",
        "gui.ironvault.workbench.io.move": "Moves disk to disk",
        "gui.ironvault.workbench.io.move.tooltip": "The arrow moves the top disk's contents into the disk beside it, as much as fits.",
        "gui.ironvault.workbench.io.empty": "IO Port: empties disks into the network",
        "gui.ironvault.workbench.io.empty.tooltip": "On a network, it empties the top disk into the network, then moves it to the slot beside it. Pipes can put disks in the top slot and take emptied ones from the other.",
        "gui.ironvault.workbench.io.fill": "IO Port: fills disks from the network",
        "gui.ironvault.workbench.io.fill.tooltip": "On a network, it fills the top disk with whatever its filter lets in, then moves it to the slot beside it once nothing more fits. Pipes can put disks in the top slot and take filled ones from the other.",
        "gui.ironvault.workbench.io.next": "Click to switch",
        "gui.ironvault.workbench.hint.empty": "Put a disk in the top-left slot: it's emptied into the network, then moves to the top-right slot. Its filter can still be set here.",
        "gui.ironvault.workbench.hint.fill": "Put a disk in the top-left slot: it's filled from the network with whatever its filter lets in, then moves to the top-right slot.",
        "gui.ironvault.workbench.io.status.waiting": "Put a disk in the top slot",
        "gui.ironvault.workbench.io.status.emptying": "Emptying into the network",
        "gui.ironvault.workbench.io.status.filling": "Filling from the network",
        "gui.ironvault.workbench.io.status.no_network": "Needs a powered network: give it a cable",
        "gui.ironvault.workbench.io.status.no_room": "Waiting: the network has no room for it",
        "gui.ironvault.workbench.io.status.done_waiting": "Done: take the disk out of the other slot",
        "gui.ironvault.workbench.move.tooltip": "Move everything on the disk at left into the disk at right, as much as it takes",
        "gui.ironvault.workbench.mode_tooltip": "Allow: the disk only takes what's listed. Block: it takes anything else.",
        "gui.ironvault.workbench.ae2_modes": "An AE2 cell's partition is an allow list. AE2's Inverter and Fuzzy Cards change how it matches.",
        "gui.ironvault.workbench.from_contents": "From contents",
        "gui.ironvault.workbench.from_contents.tooltip": "List what the disk holds now, as an allow list",
        "gui.ironvault.workbench.insert": "No disk in yet",
        "gui.ironvault.workbench.hint": "Put a disk in the top-left slot to give it its own filter. Put a second disk at top right to move contents into it.",
        "gui.ironvault.workbench.no_filter": "This cell has no filter to set. Its contents can still move to another disk.",
        "gui.ironvault.workbench.ae2_note": "AE2 partition (an allow list)",
        "gui.ironvault.workbench.hidden": "+%s more in the partition (see AE2's Cell Workbench)",
        "gui.ironvault.workbench.disk_slot": "Disk to set up, or move from",
        "gui.ironvault.workbench.target_slot": "Disk to move into",
        "gui.ironvault.workbench.move.no_disk": "Put a disk in both slots",
        "gui.ironvault.workbench.move.same": "That's the same disk",
        "gui.ironvault.workbench.move.kinds": "Item and fluid disks can't share contents",
        "gui.ironvault.workbench.move.empty": "The disk at left is empty",
        "gui.ironvault.workbench.move.nothing_fit": "Nothing fit: full, or its filter refuses them",
        "gui.ironvault.workbench.move.done": "Moved %s",
        "gui.ironvault.workbench.move.partly": "Moved %s; %s didn't fit",
        "gui.ironvault.workbench.items": "%s items",
        "gui.ironvault.workbench.buckets": "%s buckets",
        "gui.ironvault.workbench.both": "%s and %s",
        "tooltip.ironvault.disk.filter.allow": "Filter: allow list (%s)",
        "tooltip.ironvault.disk.filter.block": "Filter: block list (%s)",
        "tooltip.ironvault.disk.filter.entries": "%s",
        "tooltip.ironvault.disk.filter.entries_tags": "%s + %s",
        "key.category.ironvault.keys": "Iron Vault",
        "key.ironvault.open_terminal": "Open Wireless Terminal",
        "message.ironvault.wireless.none": "No Wireless Terminal in your inventory",
        "gui.ironvault.lock.owner": "Owner: %s",
        "gui.ironvault.lock.no_owner": "No owner",
        "gui.ironvault.lock.no_owner.hint": "Nobody placed this lock (a machine did), so it locks nothing.",
        "gui.ironvault.lock.hint": "Only %s and the players they trust can use this network. Users get its terminals; admins get everything.",
        "gui.ironvault.lock.disabled": "Access control is turned off on this server, so this lock does nothing.",
        "gui.ironvault.lock.trusted": "Trusted players",
        "gui.ironvault.lock.nobody": "Nobody yet",
        "gui.ironvault.lock.add": "Trust this player",
        "gui.ironvault.lock.add.hint": "Player name",
        "gui.ironvault.ae2.cell": "Applied Energistics 2 cell",
        "gui.ironvault.ae2.bytes": "Bytes: %s / %s",
        "gui.ironvault.ae2.types": "Types: %s / %s",
        "gui.ironvault.ae2.state.absent": "No cell",
        "gui.ironvault.ae2.state.empty": "Empty",
        "gui.ironvault.ae2.state.not_empty": "Has room",
        "gui.ironvault.ae2.state.types_full": "No room for new types",
        "gui.ironvault.ae2.state.full": "Full",
        "gui.ironvault.lock.add.tooltip": "Trust this player as a user. Or type /ironvault trust <player> [admin]",
        "gui.ironvault.lock.remove": "Stop trusting %s",
        "gui.ironvault.lock.role.user": "User",
        "gui.ironvault.lock.role.admin": "Admin",
        "gui.ironvault.lock.role.user.tooltip": "User: can use this network's terminals and wireless terminals, putting items in and taking them out, and craft with them.",
        "gui.ironvault.lock.role.admin.tooltip": "Admin: can also open its other devices, change them, build onto the network and break it.",
        "gui.ironvault.lock.role.make_admin": "Click to make them an admin.",
        "gui.ironvault.lock.role.make_user": "Click to make them a user.",
        "gui.ironvault.lock.not_yours": "Only the owner can change this list.",
        "message.ironvault.lock.locked": "Locked by %s",
        "message.ironvault.lock.locked_many": "Locked by %s and %s more",
        "message.ironvault.lock.would_lock_out": "That would lock %s out of their own devices",
        "message.ironvault.lock.terminals_only": "You can only use this network's terminals",
        "message.ironvault.lock.unknown_player": "No player called %s has been on this server",
        "message.ironvault.lock.full": "You can trust at most %s players",
        "commands.ironvault.trust.added_user": "%s can now use your locked networks' terminals (user)",
        "commands.ironvault.trust.added_admin": "%s can now use and change your locked networks (admin)",
        "commands.ironvault.trust.as_user": "%s (user)",
        "commands.ironvault.trust.as_admin": "%s (admin)",
        "commands.ironvault.trust.removed": "You no longer trust %s",
        "commands.ironvault.trust.nothing_added": "Nobody new to trust",
        "commands.ironvault.trust.nothing_removed": "You didn't trust any of them",
        "commands.ironvault.trust.none": "You don't trust anyone yet. /ironvault trust <player> adds someone as a user; add admin for more.",
        "commands.ironvault.trust.list": "You trust %s player(s): %s",
        "gui.ironvault.provider.blocking": "Blocking mode",
        "gui.ironvault.provider.blocking.tooltip": "Waits until a machine has used up the last batch before sending it another: nothing is sent while it still holds an ingredient of one of these patterns. Use it for machines that would mix two recipes' inputs.",
        "gui.ironvault.provider.pulse": "Redstone pulse",
        "gui.ironvault.provider.pulse.tooltip": "After each batch it sends, gives the machine it went to one short redstone pulse, for machines that start working on a signal.",
        "gui.ironvault.requester.batch": "Batch",
        "gui.ironvault.requester.max": "Stop at",
        "gui.ironvault.requester.keep": "Keep each",
        "gui.ironvault.requester.batch.tooltip": "How many to ask for in one job.",
        "gui.ironvault.requester.max.tooltip": "Ask for no more once storage holds this many. Below it, ask again (a batch, or what's left to reach this).",
        "gui.ironvault.requester.keep.tooltip": "Only ask while every ingredient the job takes from storage stays at or above this many afterwards (buckets for fluids). 0 lets a job use them all.",
        "gui.ironvault.requester.stock": "In storage: %s",
        "gui.ironvault.requester.upgrades": "Stack Upgrades",
        "gui.ironvault.requester.rows": "Rows: %s of %s",
        "gui.ironvault.requester.empty": "Pick an item for this job: click its slot with the item, shift-click it in your inventory, or drag it in from JEI or REI. A bucket picks its fluid. Then tick the box under it.",
        "gui.ironvault.requester.locked": "Add a Stack Upgrade for another row of jobs.",
        "gui.ironvault.requester.slot": "Empty job",
        "gui.ironvault.requester.slot.hint": "Click with an item to keep it in stock. Left-click with a bucket for its fluid, right-click for the bucket itself.",
        "gui.ironvault.requester.slot.levels": "%s in storage, stops at %s, batches of %s",
        "gui.ironvault.requester.slot.keep": "Keeps %s of each ingredient",
        "gui.ironvault.requester.slot.clear": "Right-click to clear",
        "gui.ironvault.interface.stock": "Kept ready to be taken out",
        "gui.ironvault.interface.basic_hint": "Whatever a pipe, hopper or any other block next to it puts in goes into storage.",
        "gui.ironvault.interface.empty": "Click a slot with an item to add an entry (or shift-click it in your inventory, or drag it in from JEI). A bucket adds its fluid.",
        "gui.ironvault.interface.locked": "A Stack Upgrade opens this row.",
        "gui.ironvault.interface.slot": "Empty entry",
        "gui.ironvault.interface.slot.hint": "Click with an item to add it. With a bucket: left-click for its fluid, right-click for the bucket.",
        "gui.ironvault.interface.slot.min": "Leaves %s in the network",
        "gui.ironvault.interface.mode.keep": "Keep ready",
        "gui.ironvault.interface.mode.keep.tooltip": "Holds some ready for pipes and machines next to it to take out.",
        "gui.ironvault.interface.mode.push": "Push into machine",
        "gui.ironvault.interface.mode.push.tooltip": "Pushes it from the network into the blocks it's attached to.",
        "gui.ironvault.interface.mode.pull": "Pull from machine",
        "gui.ironvault.interface.mode.pull.tooltip": "Pulls it out of the blocks it's attached to, into the network.",
        "gui.ironvault.interface.mode.click": "Click to change",
        "gui.ironvault.interface.keep.keep": "Hold up to",
        "gui.ironvault.interface.keep.keep.tooltip": "The most it holds ready. It tops up from the network.",
        "gui.ironvault.interface.keep.push": "Keep in machine",
        "gui.ironvault.interface.keep.push.tooltip": "Pushes until the machine has this many. 0: as many as fit.",
        "gui.ironvault.interface.keep.pull": "Leave in machine",
        "gui.ironvault.interface.keep.pull.tooltip": "Pulls all but this many. 0: pulls everything.",
        "gui.ironvault.interface.min.keep": "Leave in network",
        "gui.ironvault.interface.min.keep.tooltip": "Never takes the network below this many.",
        "gui.ironvault.interface.min.push": "Leave in network",
        "gui.ironvault.interface.min.push.tooltip": "Never takes the network below this many.",
        "gui.ironvault.interface.limit.keep": "Take in below",
        "gui.ironvault.interface.limit.keep.tooltip": "Pipes can put it in only while the network has fewer than this. 0: no limit.",
        "gui.ironvault.interface.limit.pull": "Stop at",
        "gui.ironvault.interface.limit.pull.tooltip": "Stops pulling once the network has this many. 0: no limit.",
        "gui.ironvault.interface.in_machine": "In machine: %s",
        "gui.ironvault.interface.slot.limit.keep": "Takes in only below %s",
        "gui.ironvault.interface.slot.limit.pull": "Stops at %s in the network",
        "gui.ironvault.interface.held": "Holding %s of %s",
        "gui.ironvault.interface.stored": "In network: %s",
        "gui.ironvault.interface.upgrades": "Upgrades",
        "gui.ironvault.interface.crafts.on": "Autocraft: on",
        "gui.ironvault.interface.crafts.off": "Autocraft: off",
        "gui.ironvault.interface.exact": "Exact",
        "gui.ironvault.interface.exact.tooltip": "Entries must match exactly: damage, enchantments, all data. Off: any of that item.",
        "gui.ironvault.interface.tags.tooltip": "More to list, separated by spaces: #c:ingots for every ingot, @create for all of Create. Tags list fluids too.",
        "gui.ironvault.interface.accept.anything": "Accepts: anything",
        "gui.ironvault.interface.accept.anything.tooltip": "Blocks next to it can put anything in.",
        "gui.ironvault.interface.accept.listed": "Accepts: listed only",
        "gui.ironvault.interface.accept.listed.tooltip": "Only the entries, and the tags and mods below, can be put in.",
        "gui.ironvault.interface.accept.not_listed": "Accepts: all but listed",
        "gui.ironvault.interface.accept.not_listed.tooltip": "Anything but the entries and the tags and mods below can be put in.",
        "gui.ironvault.interface.accept.stored": "Accepts: stored only",
        "gui.ironvault.interface.accept.stored.tooltip": "Only what the network already has can be put in.",
        "gui.ironvault.requester.tick": "Tick to start asking for this",
        "gui.ironvault.requester.untick": "Untick to stop asking for this",
        "gui.ironvault.requester.status.off": "Off",
        "gui.ironvault.requester.status.waiting": "Checking...",
        "gui.ironvault.requester.status.stocked": "Stocked",
        "gui.ironvault.requester.status.crafting": "Crafting %s",
        "gui.ironvault.requester.status.no_pattern": "No pattern",
        "gui.ironvault.requester.status.keeping": "Keeping ingredients",
        "gui.ironvault.requester.status.missing": "Missing ingredients",
        "gui.ironvault.requester.short": "Short of:",
        "gui.ironvault.requester.short.keep": "Would leave less than %s of:",
        "gui.ironvault.requester.short.more": "...and %s more",
        "gui.ironvault.requester.status.busy": "Autocrafters busy",
        "gui.ironvault.requester.status.no_memory": "Not enough memory",
        "gui.ironvault.requester.status.no_autocrafter": "No Autocrafter",
        "gui.ironvault.requester.status.offline": "Network offline",
        "gui.ironvault.requester.help.off": "Tick the box under this job to start keeping it in stock.",
        "gui.ironvault.requester.help.waiting": "Checking storage...",
        "gui.ironvault.requester.help.stocked": "Storage has %s or more. It asks again when it drops below.",
        "gui.ironvault.requester.help.crafting": "Waiting for this batch before asking for another.",
        "gui.ironvault.requester.help.no_pattern": "No pattern on the network makes this. Put one in an Autocrafter.",
        "gui.ironvault.requester.help.keeping": "A batch would leave fewer than %2$s of an ingredient. Waiting for more.",
        "gui.ironvault.requester.help.missing": "Storage is short of an ingredient for a batch, and nothing can craft more of it.",
        "gui.ironvault.requester.help.busy": "Every Autocrafter that could take the job has a full queue.",
        "gui.ironvault.requester.help.no_memory": "No Autocrafter has the crafting memory a batch needs. Try a smaller batch.",
        "gui.ironvault.requester.help.no_autocrafter": "The network has no Autocrafter to run the job.",
        "gui.ironvault.requester.help.offline": "The network is out of power, or this isn't on one.",
        "item.ironvault.autocrafter_upgrade_kit": "Autocrafter Upgrade Kit",
        "item.ironvault.blank_pattern": "Blank Pattern",
        "item.ironvault.encoded_pattern": "Encoded Pattern",
        "item.ironvault.encoded_pattern.of": "Pattern: %s",
        "tooltip.ironvault.pattern.output": "Makes %s x %s",
        "tooltip.ironvault.pattern.inputs": "Uses:",
        "gui.ironvault.craft_short": "Craft",
        "gui.ironvault.craftable.click": "Craftable: click to request",
        "gui.ironvault.craftable.ctrl": "Craftable: Ctrl-click to request more",
        "gui.ironvault.craft.title": "Request Crafting",
        "gui.ironvault.craft.amount": "Amount",
        "gui.ironvault.craft.preview": "Preview",
        "gui.ironvault.craft.preview.tooltip": "Every item and fluid the job takes, makes and is short of, itemized",
        "gui.ironvault.craft.preview.title": "Crafting Preview",
        "gui.ironvault.craft.preview.item": "Item",
        "gui.ironvault.craft.preview.tree": "Tree",
        "gui.ironvault.craft.preview.list": "List",
        "gui.ironvault.craft.preview.tree.tooltip": "Switch between every ingredient listed once, with totals, and the plan as a tree: what each crafted thing is made from. Click a row in the tree to open or shut its branch.",
        "gui.ironvault.craft.preview.needed": "Needed",
        "gui.ironvault.craft.preview.from": "From",
        "gui.ironvault.craft.preview.from.crafted": "Crafted",
        "gui.ironvault.craft.preview.from.storage": "Storage",
        "gui.ironvault.craft.preview.from.missing": "Missing",
        "gui.ironvault.craft.preview.from.above": "See above",
        "gui.ironvault.craft.preview.from.cut": "Too big",
        "gui.ironvault.craft.preview.storage": "Storage",
        "gui.ironvault.craft.preview.crafted": "Craft",
        "gui.ironvault.craft.preview.missing": "Missing",
        "gui.ironvault.craft.preview.total": "Total (%s kinds)",
        "gui.ironvault.craft.preview.total_fluid": "Fluids",
        "gui.ironvault.craft.preview.nothing": "Nothing else is needed",
        "gui.ironvault.craft.preview.ready": "Ready to start",
        "gui.ironvault.craft.preview.short": "Short of the items in red",
        "gui.ironvault.craft.preview.no_autocrafter": "No Autocrafter on the network",
        "gui.ironvault.craft.start": "Start",
        "gui.ironvault.craft.calculating": "Calculating...",
        "gui.ironvault.craft.missing": "Missing:",
        "gui.ironvault.craft.crafts": "Will craft:",
        "gui.ironvault.craft.uses": "Uses from storage:",
        "gui.ironvault.craft.more": "... and %s more",
        "gui.ironvault.craft.no_network": "No powered network",
        "gui.ironvault.craft.no_crafter": "Every Autocrafter is busy (8 jobs each)",
        "gui.ironvault.craft.no_autocrafter": "No Autocrafter found: the network needs at least one to run crafting jobs",
        "gui.ironvault.craft.changed": "Storage changed; preview again",
        "gui.ironvault.craft.no_memory": "Not enough crafting memory",
        "gui.ironvault.craft.memory_needs": "  This job holds up to %s items at once",
        "gui.ironvault.craft.memory_best": "  Largest memory: %s items",
        "gui.ironvault.craft.memory_kinds": "  and %s kinds of item (room for %s)",
        "gui.ironvault.craft.memory_hint": "  Add empty disks to an Autocrafter",
        "gui.ironvault.craft.memory_fluid_hint": "  Add empty Fluid Disks to an Autocrafter",
        "gui.ironvault.craft.memory_fluid_needs": "  This job holds up to %s of fluid at once",
        "gui.ironvault.craft.memory_fluid_best": "  Largest fluid memory: %s",
        "gui.ironvault.craft.memory_fluid_kinds": "  and %s fluids (room for %s)",
        "gui.ironvault.craft.memory_fluid": "Fluid memory needed: %s",
        "gui.ironvault.craft.memory": "Crafting memory needed: %s items",
        "gui.ironvault.autocrafter.crafting": "Crafting %s",
        "gui.ironvault.autocrafter.step": "Step %s of %s",
        "gui.ironvault.autocrafter.waiting": "Needs ingredients",
        "gui.ironvault.autocrafter.blocked": "Storage full",
        "gui.ironvault.autocrafter.queued": "+%s queued",
        "gui.ironvault.autocrafter.idle": "Idle",
        "gui.ironvault.autocrafter.helping": "Helping",
        "gui.ironvault.autocrafter.helping.hint": "No job of its own, so it works on steps of a busy Autocrafter's job.",
        "gui.ironvault.autocrafter.helping.for": "For another Autocrafter's job: %s",
        "gui.ironvault.autocrafter.hint": "Insert patterns",
        "gui.ironvault.autocrafter.ready": "Request what its patterns make from any Terminal",
        "gui.ironvault.autocrafter.cancel": "Cancel",
        "message.ironvault.craft.started": "Crafting %s",
        "message.ironvault.craft.done": "Finished crafting %s",
        "block.ironvault.wireless_antenna": "Wireless Antenna",
        "block.ironvault.wireless_hub": "Wireless Hub",
        "block.ironvault.advanced_wireless_hub": "Advanced Wireless Hub",
        "block.ironvault.wireless_client": "Wireless Client",
        "block.ironvault.advanced_wireless_client": "Advanced Wireless Client",
        "item.ironvault.link_upgrade": "Link Upgrade",
        "status.ironvault.wireless.not_linked": "Not linked",
        "status.ironvault.wireless.hub_not_loaded": "Hub's area not loaded",
        "status.ironvault.wireless.no_hub": "No Wireless Hub there",
        "status.ironvault.wireless.hub_full": "Hub full: it needs a Link Upgrade",
        "status.ironvault.wireless.other_dimension": "Other dimension: needs an Advanced Hub and Client",
        "status.ironvault.wireless.out_of_range": "Out of range",
        "status.ironvault.wireless.connected": "Connected",
        "message.ironvault.wireless_client.status": "Hub at %s: %s",
        "message.ironvault.wireless_client.status_chunks": "Hub at %s: %s (keeping %s chunks loaded)",
        "message.ironvault.wireless_client.status_chunk": "Hub at %s: %s (keeping 1 chunk loaded)",
        "message.ironvault.wireless_client.linked": "Linked to the hub at %s",
        "message.ironvault.wireless_client.unlinked": "Wireless Client unlinked",
        "tooltip.ironvault.wireless_client.unlinked": "Not linked: sneak-use on a Wireless Hub",
        "tooltip.ironvault.wireless_client.linked": "Linked to the hub at %s",
        "gui.ironvault.wireless.where": "%s, %s, %s in %s",
        "dimension.minecraft.overworld": "the Overworld",
        "dimension.minecraft.the_nether": "the Nether",
        "dimension.minecraft.the_end": "the End",
        "gui.ironvault.wireless_hub.range": "Range: %s blocks",
        "gui.ironvault.wireless_hub.range_advanced": "Range: %s; Advanced Clients: any",
        "gui.ironvault.wireless_hub.clients": "%s connected, %s of %s places used",
        "gui.ironvault.wireless_hub.same_dimension": "Clients in this dimension only",
        "gui.ironvault.wireless_hub.chunks": "Keeping %s chunks loaded",
        "gui.ironvault.wireless_hub.chunks.one": "Keeping 1 chunk loaded",
        "gui.ironvault.wireless_hub.no_chunks": "Loads chunks once a client links",
        "gui.ironvault.wireless_hub.near": "%s, %s, %s (%s blocks)",
        "gui.ironvault.wireless_hub.upgrades": "Upgrade slot",
        "gui.ironvault.wireless_hub.upgrades.tooltip": "Range Upgrade: +64 blocks. Link Upgrade: +8 clients.",
        "gui.ironvault.wireless_hub.none": "Sneak-use a Wireless Client on this hub, then place it on another network",
        "gui.ironvault.wireless_hub.waiting": "Waiting for a place",
        "gui.ironvault.wireless_hub.not_loaded": "Area not loaded",
        "gui.ironvault.wireless_hub.needs_advanced": "Other dimension: needs advanced",
        "gui.ironvault.wireless_hub.unlink": "Unlink",
        "gui.ironvault.wireless_hub.unlink.tooltip": "The client forgets this hub",
        "message.ironvault.wireless.no_antenna": "The linked network has no Wireless Antenna",
        "tooltip.ironvault.wireless.range_bonus": "Range bonus: +%s blocks",
        "gui.ironvault.antenna.range": "Wireless range: %s blocks",
        "gui.ironvault.antenna.unlimited": "Range: unlimited, any dimension",
        "gui.ironvault.antenna.hint": "Range and Dimensional cards",
        "item.ironvault.copper_storage_chip": "Copper Storage Chip",
        "item.ironvault.copper_storage_disk": "Copper Storage Disk",
        "block.ironvault.power_cell": "Power Cell",
        "block.ironvault.creative_power_cell": "Creative Power Cell",
        "block.ironvault.coal_generator": "Coal Generator",
        "block.ironvault.solar_panel": "Solar Panel",
        "block.ironvault.potato_battery": "Potato Battery",
        "item.ironvault.iron_storage_disk": "Iron Storage Disk",
        "item.ironvault.gold_storage_disk": "Gold Storage Disk",
        "item.ironvault.diamond_storage_disk": "Diamond Storage Disk",
        "item.ironvault.netherite_storage_disk": "Netherite Storage Disk",
        "item.ironvault.stellar_storage_disk": "Stellar Storage Disk",
        "item.ironvault.galactic_storage_disk": "Galactic Storage Disk",
        "item.ironvault.cosmic_storage_disk": "Cosmic Storage Disk",
        "item.ironvault.quantum_storage_disk": "Quantum Storage Disk",
        "item.ironvault.singularity_storage_disk": "Singularity Storage Disk",
        "item.ironvault.wireless_terminal": "Wireless Terminal",
        "curios.identifier.terminal": "Terminal",
        "item.ironvault.wireless_crafting_terminal": "Wireless Crafting Terminal",
        "item.ironvault.wireless_pattern_terminal": "Wireless Pattern Encoding Terminal",
        "item.ironvault.wireless_pattern_access_terminal": "Wireless Pattern Access Terminal",
        "item.ironvault.wireless_crafting_status_terminal": "Wireless Crafting Status Terminal",
        "item.ironvault.wireless_universal_terminal": "Wireless Universal Terminal",
        "gui.ironvault.wireless_cards": "Terminal Cards",
        "gui.ironvault.wireless_cards.antenna": "The antenna's range",
        "gui.ironvault.wireless_cards.range": "Antenna range + %s blocks",
        "gui.ironvault.wireless_cards.unlimited": "Unlimited range",
        "gui.ironvault.wireless_cards.hint": "Range and expansion cards",
        "item.ironvault.disk_housing": "Disk Housing",
        "item.ironvault.fluid_disk_housing": "Fluid Disk Housing",
        "item.ironvault.chemical_disk_housing": "Chemical Disk Housing",
        "item.ironvault.chemical_ghost": "Chemical",
        "item.ironvault.copper_chemical_disk": "Copper Chemical Disk",
        "item.ironvault.iron_chemical_disk": "Iron Chemical Disk",
        "item.ironvault.gold_chemical_disk": "Gold Chemical Disk",
        "item.ironvault.diamond_chemical_disk": "Diamond Chemical Disk",
        "item.ironvault.netherite_chemical_disk": "Netherite Chemical Disk",
        "item.ironvault.stellar_chemical_disk": "Stellar Chemical Disk",
        "item.ironvault.galactic_chemical_disk": "Galactic Chemical Disk",
        "item.ironvault.cosmic_chemical_disk": "Cosmic Chemical Disk",
        "item.ironvault.quantum_chemical_disk": "Quantum Chemical Disk",
        "item.ironvault.singularity_chemical_disk": "Singularity Chemical Disk",
        "item.ironvault.copper_fluid_disk": "Copper Fluid Disk",
        "item.ironvault.iron_fluid_disk": "Iron Fluid Disk",
        "item.ironvault.gold_fluid_disk": "Gold Fluid Disk",
        "item.ironvault.diamond_fluid_disk": "Diamond Fluid Disk",
        "item.ironvault.netherite_fluid_disk": "Netherite Fluid Disk",
        "item.ironvault.stellar_fluid_disk": "Stellar Fluid Disk",
        "item.ironvault.galactic_fluid_disk": "Galactic Fluid Disk",
        "item.ironvault.cosmic_fluid_disk": "Cosmic Fluid Disk",
        "item.ironvault.quantum_fluid_disk": "Quantum Fluid Disk",
        "item.ironvault.singularity_fluid_disk": "Singularity Fluid Disk",
        "item.ironvault.energy_disk_housing": "FE Disk Housing",
        "item.ironvault.copper_energy_disk": "Copper FE Disk",
        "item.ironvault.iron_energy_disk": "Iron FE Disk",
        "item.ironvault.gold_energy_disk": "Gold FE Disk",
        "item.ironvault.diamond_energy_disk": "Diamond FE Disk",
        "item.ironvault.netherite_energy_disk": "Netherite FE Disk",
        "item.ironvault.stellar_energy_disk": "Stellar FE Disk",
        "item.ironvault.galactic_energy_disk": "Galactic FE Disk",
        "item.ironvault.cosmic_energy_disk": "Cosmic FE Disk",
        "item.ironvault.quantum_energy_disk": "Quantum FE Disk",
        "item.ironvault.singularity_energy_disk": "Singularity FE Disk",
        "item.ironvault.infinite_cobblestone_disk": "Infinite Cobblestone Disk",
        "item.ironvault.infinite_water_disk": "Infinite Water Disk",
        "tooltip.ironvault.infinite_disk.supply": "Endless %s",
        "item.ironvault.iron_storage_chip": "Iron Storage Chip",
        "item.ironvault.gold_storage_chip": "Gold Storage Chip",
        "item.ironvault.diamond_storage_chip": "Diamond Storage Chip",
        "item.ironvault.netherite_storage_chip": "Netherite Storage Chip",
        "item.ironvault.stellar_storage_chip": "Stellar Storage Chip",
        "item.ironvault.galactic_storage_chip": "Galactic Storage Chip",
        "item.ironvault.cosmic_storage_chip": "Cosmic Storage Chip",
        "item.ironvault.quantum_storage_chip": "Quantum Storage Chip",
        "item.ironvault.singularity_storage_chip": "Singularity Storage Chip",
        "item.ironvault.range_upgrade": "Range Upgrade",
        "item.ironvault.dimensional_upgrade": "Dimensional Upgrade",
        "item.ironvault.speed_upgrade": "Speed Upgrade",
        "item.ironvault.stack_upgrade": "Stack Upgrade",
        "item.ironvault.redstone_card": "Redstone Card",
        "item.ironvault.autocrafting_card": "Autocrafting Card",
        "item.ironvault.energy_card": "FE Card",
        "item.ironvault.accelerator_card": "Accelerator Card",
        "gui.ironvault.accelerator.speed": "Speed: %sx",
        "gui.ironvault.upgrade_slot.takes": "Takes: %s",
        "item.ironvault.magnet_card": "Magnet Card",
        "item.ironvault.restock_card": "Restock Card",
        "item.ironvault.auto_stock_card": "Auto-stock Card",
        "item.ironvault.pick_block_card": "Pick Block Card",
        "item.ironvault.universal_card": "Universal Card",
        "item.ironvault.charging_card": "Charging Card",
        "gui.ironvault.magnet.off": "Magnet: off",
        "gui.ironvault.magnet.off.tooltip": "Click to pull items into your inventory.",
        "gui.ironvault.magnet.inventory": "Magnet: into the inventory",
        "gui.ironvault.magnet.inventory.tooltip": "Items within 8 blocks fly to you. Click to send them to the network.",
        "gui.ironvault.magnet.network": "Magnet: into the network",
        "gui.ironvault.auto_stock": "Auto-stock",
        "gui.ironvault.auto_stock.label": "Keep in your inventory:",
        "gui.ironvault.auto_stock.keep": "Keep",
        "gui.ironvault.auto_stock.amount.tooltip": "How many to keep, from 0 to %s. The mouse wheel on an item changes it by 1, or by a stack with Shift.",
        "gui.ironvault.auto_stock.hint": "Click an item to set its amount.",
        "gui.ironvault.auto_stock.slot": "Click with an item to list it (to keep as many as you hold, or a stack for one), or shift-click one in your inventory. Right-click an item to take it off the list.",
        "gui.ironvault.auto_stock.extras.off": "Extras: kept",
        "gui.ironvault.auto_stock.extras.on": "Extras: sent to the network",
        "gui.ironvault.auto_stock.extras.tooltip": "Kept: it only tops up what runs short. Sent to the network: what you carry over an item's amount goes back too; an amount of 0 sends all of it, to clear junk as you pick it up.",
        "gui.ironvault.auto_stock.open": "Auto-stock list",
        "gui.ironvault.auto_stock.open.tooltip": "Which items the Auto-stock Card keeps in your inventory, and how many.",
        "gui.ironvault.magnet.network.tooltip": "Items within 8 blocks go straight into storage while you're in range (into your inventory when you're not). Click to turn the magnet off.",
        "message.ironvault.pick_block.full": "No room in your inventory",
        "tooltip.ironvault.wireless.range": "Range: %s blocks",
        "tooltip.ironvault.wireless.range_unlimited": "Range: unlimited, any dimension",
        "message.ironvault.disk.not_empty": "Empty the disk before taking it apart",
        "gui.ironvault.drive.total": "Used: %s / %s (%s%%)",
        "gui.ironvault.drive.no_disks": "Insert Storage Disks",
        "gui.ironvault.drive.show_settings": "Settings",
        "gui.ironvault.drive.show_disks": "Disks",
        "gui.ironvault.drive.filter_tooltip": "The filter limits what the network stores on this drive's disks. An empty filter lets everything in. Items already stored stay, and can still be taken out.",
        "gui.ironvault.drive.match_any": "Match: Any",
        "gui.ironvault.drive.match_exact": "Match: Exact",
        "gui.ironvault.drive.exact_tooltip": "Any: a listed item matches whatever its enchantments, damage or other data. Exact: only items identical to the listed one match. Tags and mods always match any.",
        "gui.ironvault.drive.void_off": "Void excess: Off",
        "gui.ironvault.drive.void_on": "Void excess: On",
        "gui.ironvault.drive.void_tooltip": "With an allow list: once this drive's disks are full, listed items that keep coming in are destroyed instead of filling other storage. Handy for farm overflow. Does nothing with a block list or an empty filter.",
        "gui.ironvault.drive.priority_tooltip": "Drives with a higher priority fill first and are emptied last. Disks start at 10, Storage Buses at 0. Items that are already stored somewhere go there first.",

        "tooltip.ironvault.hold_shift": "Hold Shift for info",
        "tooltip.ironvault.pattern_picture": "Hold Shift for a picture of the pattern",
        "message.ironvault.quick_insert.full": "%s has no free slot for it",
        "message.ironvault.quick_insert.refused": "%s doesn't take %s",
        "tooltip.ironvault.disk.items": "Items: %s / %s",
        "tooltip.ironvault.disk.types": "Types: %s / %s",
        "tooltip.ironvault.disk.buckets": "Buckets: %s / %s",
        "tooltip.ironvault.disk.fluid_types": "Fluids: %s / %s",
        "tooltip.ironvault.disk.chemical_types": "Chemicals: %s / %s",
        "tooltip.ironvault.disk.needs_mekanism": "Needs Mekanism",
        "tooltip.ironvault.disk.energy": "Energy: %s / %s FE",
        "gui.ironvault.drive.energy": "FE: %s / %s",
        "gui.ironvault.drive.total_short": "%s / %s (%s%%)",
        "gui.ironvault.drive.no_item_disks": "No item disks",
        "gui.ironvault.energy.priority.tooltip": "With FE in short supply, devices with a higher priority power their machines first (-99 to 99). Shift-click + or - to change it by 10.",
        "gui.ironvault.energy.off": "Power: off",
        "gui.ironvault.energy.on": "Power: priority %s",
        "gui.ironvault.energy.priority.value": "Power priority: %s",
        "tooltip.ironvault.wireless.unlinked": "Not linked: sneak-use on any network block",
        "tooltip.ironvault.wireless.linked": "Linked to %s, %s, %s",

        "message.ironvault.wireless.linked": "Wireless Terminal linked to this network",
        "message.ironvault.wireless.unlinked": "Sneak-use on any network block to link this terminal first",
        "message.ironvault.wireless.out_of_range": "Out of range of the linked network",
        "message.ironvault.wireless.no_network": "The linked network is gone or not loaded",

        "gui.ironvault.search": "Search...",
        "gui.ironvault.stored": "Stored: %s",
        "gui.ironvault.fluid.fill": "Click with a bucket to fill it",
        "gui.ironvault.chemical.fill": "Left-click with a Mekanism tank to fill it",
        "gui.ironvault.chemical.no_mekanism": "Mekanism isn't installed",
        "gui.ironvault.no_network": "No network connected",
        "gui.ironvault.no_network.hint": "Run a cable to it, or mount it on a network device",
        "gui.ironvault.empty": "Network storage is empty",
        "gui.ironvault.no_results": "No matching items",
        "gui.ironvault.sort.count": "Count",
        "gui.ironvault.sort.name": "Name",
        "gui.ironvault.sort.mod": "Mod",
        "gui.ironvault.sort.descending": "Descending",
        "gui.ironvault.sort.ascending": "Ascending",
        "gui.ironvault.sort.by": "Sort by %s",
        "gui.ironvault.sort.tooltip": "Search with @name to filter by mod. Right-click the search box to clear it.",
        "gui.ironvault.search.clear": "Clear search",
        "gui.ironvault.show": "Show: %s",
        "gui.ironvault.show.all": "everything",
        "gui.ironvault.show.craftable": "craftable only",
        "gui.ironvault.show.not_craftable": "not craftable",
        "gui.ironvault.show.tooltip": "Click to change. Craftable means a pattern on the network makes it.",
        "gui.ironvault.search.tooltip": "Search by name. @mod for a mod's items (@create), #tag for a tag (#logs, #c:ingots), ~text for what the tooltip says, enchantments included (~sharpness). Combine words: #ingots iron. Quotes keep words together: ~\"sharpness v\"",
        "gui.ironvault.storage": "Storage",
        "gui.ironvault.section.crafting": "Crafting",
        "gui.ironvault.section.crafting_pattern": "Crafting Pattern",
        "gui.ironvault.section.processing": "Processing Pattern",
        "gui.ironvault.pattern.mode.crafting": "Crafting pattern",
        "gui.ironvault.pattern.mode.crafting.tooltip": "A 3x3 recipe, made by an Autocrafter",
        "gui.ironvault.pattern.mode.processing": "Processing pattern",
        "gui.ironvault.pattern.mode.processing.tooltip": "Inputs and outputs with amounts, made by a machine next to a Pattern Provider",
        "gui.ironvault.section.stonecutting_pattern": "Stonecutting Pattern",
        "gui.ironvault.section.smithing_pattern": "Smithing Pattern",
        "gui.ironvault.pattern.mode.stonecutting": "Stonecutting pattern",
        "gui.ironvault.pattern.mode.stonecutting.tooltip": "One item cut into another, made by an Autocrafter",
        "gui.ironvault.pattern.mode.smithing": "Smithing pattern",
        "gui.ironvault.pattern.mode.smithing.tooltip": "Template, base and addition, made by an Autocrafter",
        "gui.ironvault.tree.title": "Pattern Tree",
        "gui.ironvault.tree.button": "Encode a pattern tree",
        "gui.ironvault.tree.button.tooltip": "This pattern, plus patterns for the parts it needs that have none yet, and for their parts. A list shows first, to check. Raw materials, furnace recipes and things the network can already craft are left out unless you tick them.",
        "gui.ironvault.tree.heading": "%s: %s new patterns",
        "gui.ironvault.tree.heading.one": "%s: 1 new pattern",
        "gui.ironvault.tree.calculating": "Working it out...",
        "gui.ironvault.tree.empty": "Put a recipe in the grid first.",
        "gui.ironvault.tree.encode": "Encode %s",
        "gui.ironvault.tree.upload.tooltip": "On: the patterns go straight into Autocrafters (crafting) and Pattern Providers by a furnace (smelting); what doesn't fit goes to your inventory",
        "gui.ironvault.tree.upload_all": "Upload is on: all of them go straight into the network",
        "gui.ironvault.tree.upload_short": "Upload is on: %s of %s fit; the rest go to your inventory",
        "gui.ironvault.tree.short_crafting": "Short of free slots: %s in Autocrafters",
        "gui.ironvault.tree.short_furnace": "Short of free slots: %s by a furnace",
        "gui.ironvault.tree.short_both": "Short of free slots: %s in Autocrafters, %s by a furnace",
        "gui.ironvault.pattern.upload.on": "Encode and upload: on",
        "gui.ironvault.pattern.upload.off": "Encode and upload: off",
        "gui.ironvault.pattern.upload.tooltip": "On: encoding puts the pattern straight into the network: crafting patterns into an Autocrafter with a free slot, processing patterns into a Pattern Provider by the recipe's machine (you pick one when it can't tell). With nowhere free it stays here.",
        "gui.ironvault.upload.title": "Upload Pattern",
        "gui.ironvault.upload.which": "Which Pattern Provider is it for?",
        "gui.ironvault.upload.free": "%s free",
        "gui.ironvault.upload.match": " (its machine)",
        "gui.ironvault.upload.keep": "Keep it in the terminal",
        "gui.ironvault.upload.scroll": "%s to %s of %s: scroll for more",
        "gui.ironvault.tree.nothing": "Nothing ticked to encode",
        "gui.ironvault.tree.blanks": "Uses %s of your %s Blank Patterns (counting storage)",
        "gui.ironvault.tree.into_inventory": "The new patterns go into your inventory.",
        "gui.ironvault.tree.blanks_short": "Needs %s Blank Patterns; you have %s",
        "gui.ironvault.tree.truncated": "More parts than fit: encode these, then make a tree from a part.",
        "gui.ironvault.tree.status.encode": "New pattern",
        "gui.ironvault.tree.status.encode.tooltip": "A pattern will be encoded for it.",
        "gui.ironvault.tree.status.has_pattern": "Has a pattern",
        "gui.ironvault.tree.status.has_pattern.tooltip": "The network already has a pattern for it.",
        "gui.ironvault.tree.status.raw": "Raw material",
        "gui.ironvault.tree.status.raw.tooltip": "Ingots, gems, dusts, ores, logs, crops and the like get no pattern unless you tick them (even if a mod adds a recipe, like an iron ingot from essence). Packs can change the list: the item tag ironvault:tree_raw_materials.",
        "gui.ironvault.tree.status.furnace": "Furnace recipe",
        "gui.ironvault.tree.status.furnace.tooltip": "Only a furnace makes it. Tick it for a processing pattern; it needs a furnace by a Pattern Provider.",
        "gui.ironvault.tree.status.excluded": "Left out",
        "gui.ironvault.tree.status.excluded.tooltip": "You left it out: no pattern for it or its parts.",
        "gui.ironvault.tree.status.no_recipe": "No recipe",
        "gui.ironvault.tree.status.no_recipe.tooltip": "No crafting table, stonecutter, smithing table or furnace recipe makes it.",
        "gui.ironvault.tree.status.loop": "Loops back",
        "gui.ironvault.tree.status.loop.tooltip": "Every recipe for it needs something higher up the tree.",
        "gui.ironvault.tree.kind.0": "Crafting table",
        "gui.ironvault.tree.kind.1": "Furnace (processing pattern)",
        "gui.ironvault.tree.kind.2": "Stonecutter",
        "gui.ironvault.tree.kind.3": "Smithing table",
        "gui.ironvault.tree.recipe": "%s, recipe %s of %s",
        "gui.ironvault.tree.takes": "Takes:",
        "gui.ironvault.tree.stored": "In storage: %s",
        "gui.ironvault.tree.toggle_hint": "Click the box to put it in or leave it out.",
        "gui.ironvault.tree.recipe_hint": "Click the arrows for another recipe.",
        "message.ironvault.tree.encoded": "Encoded %s new patterns into your inventory",
        "message.ironvault.tree.uploaded": "Encoded and uploaded %s new patterns",
        "message.ironvault.tree.uploaded_some": "Encoded %s new patterns: %s uploaded, %s in your inventory (no free slots)",
        "message.ironvault.upload.done": "Pattern uploaded to %s",
        "message.ironvault.access.located": "%s is at %s, %s, %s, %s blocks away: outlined for %s seconds",
        "message.ironvault.access.elsewhere": "%s is at %s, %s, %s in %s",
        "message.ironvault.upload.no_autocrafter": "No Autocrafter has a free pattern slot: the pattern stayed in the terminal",
        "message.ironvault.upload.no_provider": "No Pattern Provider has a free slot: the pattern stayed in the terminal",
        "message.ironvault.upload.gone": "That Pattern Provider is full or gone: the pattern stayed in the terminal",
        "gui.ironvault.pattern.faces.on": "Faces: click an input to pick its face",
        "gui.ironvault.pattern.faces.off": "Faces",
        "gui.ironvault.pattern.faces.tooltip": "Pick the face of the machine each input goes into. An Advanced Pattern Provider follows it; others put inputs wherever they fit.",
        "gui.ironvault.pattern.face": "Goes into: %s",
        "gui.ironvault.pattern.face.any": "any face",
        "gui.ironvault.pattern.face.down": "the bottom",
        "gui.ironvault.pattern.face.up": "the top",
        "gui.ironvault.pattern.face.north": "the north face",
        "gui.ironvault.pattern.face.south": "the south face",
        "gui.ironvault.pattern.face.west": "the west face",
        "gui.ironvault.pattern.face.east": "the east face",
        "gui.ironvault.pattern.face.letter.down": "D",
        "gui.ironvault.pattern.face.letter.up": "U",
        "gui.ironvault.pattern.face.letter.north": "N",
        "gui.ironvault.pattern.face.letter.south": "S",
        "gui.ironvault.pattern.face.letter.west": "W",
        "gui.ironvault.pattern.face.letter.east": "E",
        "gui.ironvault.pattern.face_hint": "Click: next face. Right-click: the one before.",
        "gui.ironvault.pattern.stone_choice": "Result %s of %s",
        "gui.ironvault.pattern.stone_hint": "Click or scroll for another result",
        "gui.ironvault.pattern.ghost_slot_stonecutting": "Item to cut",
        "gui.ironvault.pattern.ghost_slot_stonecutting.tooltip": "Click with an item, or use the + button on a stonecutter recipe in JEI or REI. Then pick the result.",
        "gui.ironvault.pattern.smithing_slot.0": "Template",
        "gui.ironvault.pattern.smithing_slot.0.tooltip": "The smithing template. Click with an item, or use the + button on a smithing recipe in JEI or REI.",
        "gui.ironvault.pattern.smithing_slot.1": "Base",
        "gui.ironvault.pattern.smithing_slot.1.tooltip": "The item being upgraded or trimmed.",
        "gui.ironvault.pattern.smithing_slot.2": "Addition",
        "gui.ironvault.pattern.smithing_slot.2.tooltip": "The material added: an ingot, a gem, ...",
        "gui.ironvault.pattern.substitutes.on": "Substitutes: allowed",
        "gui.ironvault.pattern.substitutes.off": "Substitutes: exact items only",
        "gui.ironvault.pattern.substitutes.tooltip": "When allowed, a job short of an ingredient may use another item the recipe accepts in that slot (any planks for oak planks, ...)",
        "gui.ironvault.pattern.encode": "Encode",
        "gui.ironvault.pattern.times": "Multiply amounts",
        "gui.ironvault.pattern.times.tooltip": "Every amount in the grid, inputs and outputs, times 2 (with Shift, 3). Not past 99 items or 99 buckets.",
        "gui.ironvault.pattern.divide": "Divide amounts",
        "gui.ironvault.pattern.divide.tooltip": "Every amount in the grid divided by 2 (with Shift, 3), when they all divide evenly.",
        "gui.ironvault.pattern.encode.tooltip": "Writes the grid onto a Blank Pattern, or rewrites the pattern below. With an empty grid, wipes the pattern below back to a Blank Pattern.",
        "message.ironvault.pattern.cleared": "Pattern wiped: it is a Blank Pattern again",
        "tooltip.ironvault.pattern.wipe_hint": "Sneak-use in the air to wipe it back to a Blank Pattern",
        "gui.ironvault.pattern.amount_hint": "Scroll or right-click to change the amount (shift: 8)",
        "gui.ironvault.pattern.fluid_amount_hint": "Scroll to change by a bucket (shift: 100 mB); right-click takes a bucket off",
        "gui.ironvault.pattern.craftable": "The network already has a pattern for this",
        "gui.ironvault.pattern.clear_hint": "Click with an empty hand to clear",
        "gui.ironvault.pattern.result_hint": "The recipe's result",
        "gui.ironvault.pattern.ghost_slot": "Pattern slot",
        "gui.ironvault.pattern.ghost_slot.tooltip": "Click with an item, drag from JEI or REI, or use their + button. Your items stay with you.",
        "gui.ironvault.pattern.ghost_slot_processing": "Pattern slot",
        "gui.ironvault.pattern.ghost_slot_processing.tooltip": "Click with an item, or with a bucket or tank for its fluid (right-click puts the container itself). Drag from JEI or REI, or use their + button. Your items stay with you.",
        "item.ironvault.fluid_ghost": "Fluid",
        "tooltip.ironvault.pattern.output_fluid": "Makes %s %s",
        "tooltip.ironvault.pattern.byproduct_fluid": "Also %s %s",
        "gui.ironvault.pattern.blank_slot": "Blank Patterns",
        "gui.ironvault.pattern.blank_slot.tooltip": "Encoding uses one",
        "gui.ironvault.pattern.encoded_slot": "Encoded pattern",
        "gui.ironvault.pattern.encoded_slot.tooltip": "Put a pattern here to load it into the grid and edit it",
        "jei.ironvault.pattern.no_items": "This recipe has no item inputs or outputs",
        "jei.ironvault.pattern.too_many_inputs": "More than %s different inputs",
        "tooltip.ironvault.pattern.crafting": "Crafting pattern",
        "tooltip.ironvault.pattern.substitutes": "Substitutes allowed",
        "tooltip.ironvault.pattern.processing": "Processing pattern",
        "tooltip.ironvault.pattern.stonecutting": "Stonecutting pattern",
        "tooltip.ironvault.pattern.smithing": "Smithing pattern",
        "tooltip.ironvault.pattern.faces": "Inputs go into chosen faces (Advanced Pattern Provider)",
        "tooltip.ironvault.pattern.byproduct": "Also %s x %s",
        "gui.ironvault.autocrafter.no_machine": "No free machine",
        "gui.ironvault.autocrafter.waiting_results": "Waiting for machines",
        "gui.ironvault.autocrafter.input": "Input",
        "gui.ironvault.autocrafter.input.tooltip": "Ingredients for its patterns, put in by hand, by pipes or by its network, into any free slot; nothing its patterns don't use goes in. Reserve slots (the padlock) so a flood of one ingredient can't leave another without room.",
        "gui.ironvault.autocrafter.mode.network": "Works for the network's jobs",
        "gui.ironvault.autocrafter.mode.standalone": "Works on its own",
        "gui.ironvault.autocrafter.mode.to_standalone": "Click to have it work on its own: pipes or its network feed it, it crafts the first pattern it can, with FE, and its results go out through an Interface facing it. Its memory disks come out into your inventory.",
        "gui.ironvault.autocrafter.mode.to_network": "Click to have it work for the network's jobs again. What's in its Input, Output and Keep slots comes out into your inventory.",
        "gui.ironvault.autocrafter.mode.busy": "Finish or cancel its jobs first, then it can be switched to work on its own.",
        "gui.ironvault.autocrafter.keep": "Keep",
        "gui.ironvault.autocrafter.keep.tooltip": "Things every craft uses and gets back, such as an infusion crystal: a craft takes from here only what its recipe gives back, and it comes back here. Yours alone: pipes can't put in or take out.",
        "gui.ironvault.autocrafter.reserve": "Reserve input slots",
        "gui.ironvault.autocrafter.reserve.on": "Reserving input slots",
        "gui.ironvault.autocrafter.reserve.tooltip": "Then click an input slot with an item to keep that slot for it (or click an empty-handed slot to reserve it for what's in it, or to clear it). A reserved slot takes nothing else, so a flood of one ingredient can't leave another without room. Click this again when done.",
        "gui.ironvault.autocrafter.reserve.hint": "Click: reserve for the item you hold, or clear",
        "gui.ironvault.autocrafter.reserved": "Reserved for %s",
        "gui.ironvault.autocrafter.output": "Output",
        "gui.ironvault.autocrafter.output.tooltip": "What it makes, until something takes it: it pushes results into an Interface facing it, then into storage on its own network (another Autocrafter working on its own counts, if a pattern there uses them). Pipes, other mods' included, can take from here too. A pattern with its corner box checked sends its result back into the input instead.",
        "gui.ironvault.autocrafter.patterns": "Patterns",
        "gui.ironvault.autocrafter.loop.back": "Result goes back into the input",
        "gui.ironvault.autocrafter.loop.out": "Result goes to the output",
        "gui.ironvault.autocrafter.loop.check": "Check to send what it makes back into the input, for another of its patterns (like the next tier of an essence). It then crafts only when the input has room for the result. If no pattern here uses the result, it still goes to the output.",
        "gui.ironvault.autocrafter.loop.uncheck": "Uncheck to send what it makes to the output again.",
        "gui.ironvault.autocrafter.loop.unused": "No pattern here uses %s, so it still goes to the output",
        "gui.ironvault.autocrafter.standalone": "Working on its own",
        "gui.ironvault.autocrafter.standalone.tooltip": "Switched to work on its own: it makes the first of its patterns it has everything for, from the input, into the output, and takes no jobs. Its network (through cables, not through an Interface facing it) brings it what its patterns use, before any other storage there; what no pattern uses passes on through an Interface facing it. Results go into an Interface facing it, then into storage on its network; pipes (other mods' too) can take them from the output. Something a recipe gives back as itself (an infusion crystal, worn or not) goes back where it came from. Each craft costs FE: an Interface facing it with an FE Card, a generator or another mod's cable beside it, or its network's FE Disks and Power Cells, power it, and the more FE comes in, the faster it crafts, up to its full speed. It also keeps its network running, and shares its FE with Autocrafters there working on their own. The switch in the corner sends it back to work for jobs.",
        "gui.ironvault.autocrafter.no_power": "Needs power",
        "gui.ironvault.autocrafter.no_power.short": "Give it FE: an Interface with an FE Card, a generator or cable beside it, or a Power Cell.",
        "gui.ironvault.autocrafter.energy": "FE: %s / %s (%s a craft)",
        "gui.ironvault.autocrafter.last_made": "Last made: %s",
        "gui.ironvault.autocrafter.standalone.short": "Pipes or its network fill the input; results go out through an Interface or pipes.",
        "gui.ironvault.autocrafter.memory": "Memory",
        "gui.ironvault.autocrafter.memory.usage": "%s / %s items",
        "gui.ironvault.autocrafter.memory.empty": "Empty",
        "gui.ironvault.autocrafter.memory.title": "Crafting memory",
        "gui.ironvault.autocrafter.memory.items": "Items: %s / %s",
        "gui.ironvault.autocrafter.memory.kinds": "Kinds: %s / %s",
        "gui.ironvault.autocrafter.memory.job": "This job needs up to %s items",
        "gui.ironvault.autocrafter.memory.about": "Holds the parts (and fluids) a job makes until it uses them.",
        "gui.ironvault.autocrafter.memory.take": "Click: take a stack. Right-click: half. Shift: to inventory",
        "gui.ironvault.autocrafter.memory.fluid_hint": "Goes back to storage when the job is done",
        "gui.ironvault.autocrafter.memory.fluid": "Fluid: %s / %s",
        "gui.ironvault.autocrafter.memory.fluid_kinds": "Fluid kinds: %s / %s",
        "gui.ironvault.autocrafter.memory.job_fluid": "This job needs up to %s of fluid",
        "gui.ironvault.autocrafter.disk_slot": "Memory disk slot",
        "gui.ironvault.autocrafter.disk_slot.hint": "An empty item or fluid disk adds its space to the memory",
        "gui.ironvault.autocrafter.disk_locked": "In use: the jobs here need this disk",
        "gui.ironvault.autocrafter.disk_stack": "Memory disks (%s of %s)",
        "gui.ironvault.autocrafter.disk_stack.take": "Click to take the last one out (Shift: to inventory)",
        "gui.ironvault.autocrafter.row_locked": "Locked pattern row",
        "gui.ironvault.autocrafter.row_locked.hint": "Each Stack Upgrade opens another row of 9",
        "gui.ironvault.autocrafter.pattern_locked": "Not used: its row is locked. Add a Stack Upgrade or take it out.",
        "gui.ironvault.autocrafter.stack_slot.now": "Pattern rows in use: %s of %s",
        "gui.ironvault.autocrafter.speed_slot.now": "Speed: x%s (+%s FE/t while crafting)",
        "message.ironvault.autocrafter.disk_not_empty": "Only empty disks go in an Autocrafter's memory",
        "message.ironvault.autocrafter.upgrades_advanced": "Only an Advanced Autocrafter takes Stack Upgrades: use an Autocrafter Upgrade Kit on it",
        "message.ironvault.autocrafter.speed_full": "It already holds the most Speed Upgrades it takes (%s)",
        "message.ironvault.upgrade_kit.already": "This is already an Advanced Autocrafter",
        "message.ironvault.upgrade_kit.done": "Upgraded to an Advanced Autocrafter",
        "gui.ironvault.height": "Height: %s",
        "gui.ironvault.height.small": "Small",
        "gui.ironvault.height.medium": "Medium",
        "gui.ironvault.height.tall": "Tall",
        "gui.ironvault.height.auto": "Fill screen",
        "gui.ironvault.width": "Width: %s",
        "gui.ironvault.width.columns": "%s columns",

        "ironvault.configuration.title": "Iron Vault Settings",
        "ironvault.configuration.section.ironvault.client.toml": "Client Settings",
        "ironvault.configuration.section.ironvault.client.toml.title": "Iron Vault Client Settings",
        "ironvault.configuration.theme": "Window style",
        "ironvault.configuration.theme.tooltip": "How every Iron Vault screen is drawn.",
        "ironvault.configuration.theme.system7": "System 7",
        "ironvault.configuration.theme.vanilla": "Minecraft",
        "ironvault.configuration.terminalSort": "Terminal sort order",
        "ironvault.configuration.terminalSort.tooltip": "Also changed with the sort button in any terminal.",
        "ironvault.configuration.terminalSortDescending": "Largest first",
        "ironvault.configuration.terminalSortDescending.tooltip": "Also changed with the direction button in any terminal.",
        "ironvault.configuration.terminalShow": "Terminal shows",
        "ironvault.configuration.terminalShow.tooltip": "Also changed with the show button in any terminal.",
        "ironvault.configuration.terminalShow.all": "All items",
        "ironvault.configuration.terminalShow.craftable": "Only craftable items",
        "ironvault.configuration.terminalShow.not_craftable": "Only items not craftable",
        "ironvault.configuration.terminalHeight": "Terminal height",
        "ironvault.configuration.terminalHeight.tooltip": "Also changed with the height button or the zoom box in any terminal.",
        "ironvault.configuration.terminalWidth": "Terminal width",
        "ironvault.configuration.terminalWidth.tooltip": "Also changed with the width button or the zoom box in any terminal.",
        "ironvault.configuration.jeiSearchSync": "Recipe viewer search sync",
        "ironvault.configuration.jeiSearchSync.tooltip": "Keep the terminal search box and JEI's or REI's search bar in sync.",
        "ironvault.configuration.section.ironvault.common.toml": "Game Rules",
        "ironvault.configuration.section.ironvault.common.toml.title": "Iron Vault Game Rules",
        "ironvault.configuration.requirePower": "Networks need power",
        "ironvault.configuration.requirePower.tooltip": "If on, a network needs a Power Cell with energy to work. Turn it off to run every network for free.",
        "ironvault.configuration.coalGeneratorOutput": "Coal Generator output",
        "ironvault.configuration.coalGeneratorOutput.tooltip": "FE per tick made by a burning Coal Generator.",
        "ironvault.configuration.solarPanelOutput": "Solar Panel output",
        "ironvault.configuration.solarPanelOutput.tooltip": "FE per tick made by a Solar Panel in clear daylight (half that in rain).",
        "ironvault.configuration.potatoBatteryOutput": "Potato Battery output",
        "ironvault.configuration.potatoBatteryOutput.tooltip": "FE per tick made by a Potato Battery, day and night, forever.",
        "ironvault.configuration.advancedWirelessChunks": "Advanced wireless chunk loading",
        "ironvault.configuration.advancedWirelessChunks.tooltip": "Most chunks one Advanced Wireless Hub or Client keeps loaded while linked: its own chunk, then the chunks of the network cabled to it, nearest first. 0 turns chunk loading off.",
        "ironvault.configuration.accessControl": "Network Locks",
        "ironvault.configuration.accessControl.tooltip": "If on, a Network Lock keeps its network to its owner and the players they trust. Turn it off to make every lock do nothing.",
        "gui.ironvault.clear_grid": "Return the crafting grid to storage",
        "gui.ironvault.mode.whitelist": "Only listed items",
        "gui.ironvault.mode.blacklist": "All but listed",
        "gui.ironvault.mode.tooltip": "Only listed items: moves what the filter slots and the tag field list. All but listed: moves everything else (with an empty filter, everything).",
        "gui.ironvault.clear_filter": "Clear",
        "gui.ironvault.transfer.hint": "Click with an item to list it",
        "gui.ironvault.tags": "Tags and mods",
        "gui.ironvault.tags.hint": "#tag or @mod, e.g. #c:ingots",
        "gui.ironvault.tags.tooltip": "Lists whole groups of items besides the slots, separated by spaces: #c:ingots lists every ingot, #minecraft:logs every log, @create everything from Create. Tags list fluids too (#c:water).",
        "gui.ironvault.exporter.keep": "Keep",
        "gui.ironvault.exporter.keep.any": "no limit",
        "gui.ironvault.exporter.keep.tooltip": "Stops once the target holds this many of each item (this many buckets of each fluid). Empty: no limit.",
        "gui.ironvault.exporter.craft": "Craft if missing",
        "gui.ironvault.exporter.craft.tooltip": "When the network runs out of an item in the filter slots and the target has room, asks the Autocrafters for more: enough to reach the keep amount, or one transfer's worth. One job at a time.",
        "gui.ironvault.exporter.crafting": "Crafting a missing item",
        "gui.ironvault.status.redstone": "Waiting for redstone",
        "gui.ironvault.status.pulse": "Moves once per redstone pulse",
        "gui.ironvault.redstone.ignore": "Redstone: ignored",
        "gui.ironvault.redstone.ignore.tooltip": "Always works.",
        "gui.ironvault.redstone.high": "Redstone: with a signal",
        "gui.ironvault.redstone.high.tooltip": "Works only while the cable is powered.",
        "gui.ironvault.redstone.low": "Redstone: without a signal",
        "gui.ironvault.redstone.low.tooltip": "Works only while the cable is not powered.",
        "gui.ironvault.redstone.pulse": "Redstone: once per pulse",
        "gui.ironvault.redstone.pulse.tooltip": "Makes one transfer each time the signal turns on.",
        "gui.ironvault.no_power": "No power",
        "gui.ironvault.jei_sync.on": "Recipe viewer search sync: on",
        "gui.ironvault.jei_sync.off": "Recipe viewer search sync: off",
        "gui.ironvault.jei_sync.tooltip": "Keep this search box and JEI's or REI's search bar in sync",
        "gui.ironvault.status.no_inventory": "Not facing an inventory (sneak-use to turn)",
        "gui.ironvault.status.no_network": "Not connected to a network",
        "gui.ironvault.status.no_power": "Network has no power",
        "message.ironvault.facing": "Now facing: %s",
        "message.ironvault.facing_nothing": "No inventory on any side",
        "jei.ironvault.no_network": "The terminal has no powered network",
        "jei.ironvault.missing_items": "Missing items",
        "jei.ironvault.craftable_items": "Blue: missing, but the network can craft them",
        "jei.ironvault.fill_rest": "Click to fill the rest of the grid",
        "jei.ironvault.craft_missing": "Ctrl-click to also request the blue ones",
        "gui.ironvault.no_power.hint": "Connect a charged Power Cell",
        "gui.ironvault.no_storage": "No storage found",
        "gui.ironvault.no_storage.hint": "Connect a Disk Drive or Vault Chest with a disk in it",
        "gui.ironvault.generator.burning": "Burning",
        "gui.ironvault.generator.idle": "Needs fuel",
        "gui.ironvault.energy": "%s / %s FE",
        "message.ironvault.power.status": "Power: %s / %s FE \u00b7 network uses %s FE/t",
        "message.ironvault.power.disabled": "Power is disabled in the config: this network runs for free",
        "message.ironvault.power.creative": "Power: unlimited (Creative Power Cell) \u00b7 network uses %s FE/t",
        "message.ironvault.solar.generating": "Generating %s FE/t",
        "message.ironvault.solar.idle": "Not generating: needs daylight and open sky above",
        "message.ironvault.potato_battery.generating": "Generating %s FE/t, day and night",
    }
    info = {
        "ferrite_ore": ["About as common as copper, from the surface",
                        "down into the deepslate. Mine it with a",
                        "stone pickaxe or better; smelt the raw ferrite."],
        "deepslate_ferrite_ore": ["Mine it with a stone pickaxe or better,",
                                  "then smelt the raw ferrite."],
        "ferrite_ingot": ["Vault Circuits are made with it.",
                          "Ferrite from other mods works too."],
        "vault_circuit": ["Crafting component used by every Iron Vault device."],
        "advanced_vault_circuit": ["For the advanced devices and the Gold,", "Diamond and Netherite Storage Chips."],
        "stellar_vault_circuit": ["For the largest Storage Chips:", "Stellar, Galactic and Cosmic."],
        "terminal": ["Shows every item and fluid in the network.",
                     "Use it on a cable to mount it as a thin panel.",
                     "Click to take, right-click for half,",
                     "shift-click to send to your inventory.",
                     "Click with an item to store it.",
                     "Buckets: click a fluid to fill,",
                     "right-click to empty into storage."],
        "crafting_terminal": ["A Terminal with a crafting grid. After each",
                              "craft the grid refills from storage, so",
                              "shift-clicking the result crafts in bulk.",
                              "Use it on a cable to mount it as a thin panel."],
        "disk_drive": ["Holds up to 10 Storage Disks.",
                       "Disks are filled before linked chests.",
                       "FE Disks in it store power for machines."],
        "advanced_disk_drive": ["Holds up to 20 Storage Disks. Settings:",
                                "a filter, a priority, exact matching",
                                "and voiding overflow. Its front shows",
                                "one bay for each pair of disks."],
        "chest_link": ["Adds the inventory it faces to the network.",
                       "Sneak-use on a chest to mount it as a thin plate,",
                       "or use it on the side of a cable."],
        "storage_bus": ["A Chest Link with settings: a filter,",
                        "a priority (higher fills first), insert/extract",
                        "modes and a limit of each item it stores.",
                        "Sneak-use on a chest.",
                        "On a tank it stores fluids; a bucket in",
                        "the filter lists that fluid."],
        "interface": ["Where pipes, hoppers and other blocks meet the",
                      "network: anything put in goes into storage, and",
                      "each of its 9 entries keeps a stack (or 16",
                      "buckets) of something ready to take out.",
                      "With an FE Card it powers the blocks beside it.",
                      "Craft it alone for a Slim Interface."],
        "disk_workbench": ["Gives a disk its own filter: it then only",
                           "takes what that allows, in any drive.",
                           "Moves a disk's contents to another disk.",
                           "On a cable it's also an IO Port: it empties",
                           "disks into the network or fills them from it.",
                           "Works with AE2 cells too."],
        "network_lock": ["Locks the network it is part of to you and the",
                         "players you trust: users can use its terminals,",
                         "admins can also change, extend and break it.",
                         "Trust players in its window or with",
                         "/ironvault trust <player> [admin]."],
        "advanced_interface": ["An Interface whose entries each keep an item",
                               "ready, push it into the machine beside it, or",
                               "pull it out, with amounts to keep and leave.",
                               "It filters what goes in. Stack Upgrades add",
                               "rows; an Autocrafting Card crafts what runs out.",
                               "Craft it alone for a Slim Advanced Interface."],
        "storage_monitor": ["Mount it on a cable. Use it with an item (a",
                            "bucket: its fluid) to show how much of it the",
                            "network holds. Empty-handed: clear it.",
                            "Sneak-use it empty-handed to lock it."],
        "conversion_monitor": ["A Storage Monitor that's a way in and out:",
                               "use it with the item to put the stack in",
                               "(twice quickly: every one you carry), and",
                               "empty-handed to take a stack out.",
                               "Sneak-use it empty-handed to lock it."],
        "level_emitter": ["Gives a redstone signal by how much of one",
                          "item, fluid or chemical the network holds",
                          "(above, below, or latched from low to full),",
                          "while a job crafts it, or to have it crafted",
                          "by a farm. Powers the block it faces. Use it",
                          "on the side of a cable."],
        "block_breaker": ["Breaks the block in front of it with the tool",
                          "in its slot and stores the drops. It breaks",
                          "only what the tool is made for, and wears it",
                          "out. With an Autocrafting Card it restocks",
                          "its tool from a pattern. Leaves containers",
                          "and network devices alone. Use it on the",
                          "side of a cable."],
        "portable_vault": ["A Vault Chest to carry: use it to open a",
                           "terminal over the disk inside, anywhere,",
                           "with no network and no power. Any Storage,",
                           "Fluid or Chemical Disk fits; it goes in the",
                           "slot at the right of the window."],
        "pattern_editor": ["Use it to change encoded patterns in bulk:",
                           "multiply or divide processing patterns'",
                           "amounts, or replace an ingredient in every",
                           "pattern at once."],
        "network_visualizer": ["Right-click a cable or device, then hold it:",
                               "that network's cables, devices, cable parts",
                               "and wireless links show through walls.",
                               "Blue storage, orange crafting, white terminals,",
                               "purple Interfaces, yellow power, green wireless,",
                               "teal import and export, red Ferrite Beads.",
                               "Sneak-use in the air to stop."],
        "ferrite_bead": ["Use it on the side of a cable: that side no",
                         "longer joins the cable or device next to it,",
                         "so two networks can run side by side. Power",
                         "still crosses it: each network's upkeep can",
                         "come from the other's Power Cells and FE Disks."],
        "vacuum": ["Pulls dropped items near the block in front",
                   "of it into the network: a mob farm's drops,",
                   "a Block Breaker's, anything lying around.",
                   "Reaches up to 8 blocks from that block; list",
                   "items to take only those, or all but those.",
                   "Use it on the side of a cable."],
        "block_placer": ["Places blocks from the network in front of it,",
                         "as a player would. List up to 9 blocks; it",
                         "places the first one stored.",
                         "Use it on the side of a cable."],
        "importer": ["Pulls items and fluids from the block it faces into",
                     "the network. Sneak-use on a chest or machine,",
                     "or use it on the side of a cable.",
                     "Speed and Stack Upgrades make it faster."],
        "exporter": ["Pushes the items in its filter from the network",
                     "into the inventory it faces. Sneak-use on",
                     "a furnace or machine, or on the side of a cable.",
                     "A bucket in the filter exports its fluid to a tank.",
                     "Can keep a set amount in the target, and craft",
                     "what runs out."],
        "facade": ["Use it on a cable to cover that side with",
                   "the block's look; a part there shows through",
                   "the middle. Four Cables around any full block",
                   "make 4. Break it to take it off."],
        "cable": ["Connects network devices. Devices that touch",
                  "each other connect without cable, too.",
                  "No channels: connect as many devices as you like.",
                  "Break a part or facade to remove just that piece."],
        "iron_storage_disk": ["Stores 4,096 items of up to 64 types.", "Put it in a Disk Drive (or sneak-use it on one).",
                                   "Sneak-use in the air while empty to take it apart."],
        "gold_storage_disk": ["Stores 16,384 items of up to 64 types.", "Put it in a Disk Drive (or sneak-use it on one).",
                                   "Sneak-use in the air while empty to take it apart."],
        "diamond_storage_disk": ["Stores 65,536 items of up to 128 types.", "Put it in a Disk Drive (or sneak-use it on one).",
                                   "Sneak-use in the air while empty to take it apart."],
        "netherite_storage_disk": ["Stores 262,144 items of up to 256 types.", "Put it in a Disk Drive (or sneak-use it on one).",
                                   "Sneak-use in the air while empty to take it apart."],
        "stellar_storage_disk": ["Stores 1,048,576 items of up to 512 types.", "Put it in a Disk Drive (or sneak-use it on one).",
                                 "Sneak-use in the air while empty to take it apart."],
        "galactic_storage_disk": ["Stores 4,194,304 items of up to 1,024 types.", "Put it in a Disk Drive (or sneak-use it on one).",
                                  "Sneak-use in the air while empty to take it apart."],
        "cosmic_storage_disk": ["Stores 16,777,216 items of up to 2,048 types.", "Put it in a Disk Drive (or sneak-use it on one).",
                                "Sneak-use in the air while empty to take it apart."],
        "quantum_storage_disk": ["Stores 67,108,864 items of up to 4,096 types.", "Put it in a Disk Drive (or sneak-use it on one).",
                                 "Sneak-use in the air while empty to take it apart."],
        "singularity_storage_disk": ["Stores 268,435,456 items of up to 8,192 types.", "Put it in a Disk Drive (or sneak-use it on one).",
                                     "Sneak-use in the air while empty to take it apart."],
        "power_cell": ["Stores 100,000 FE for the network it touches.",
                       "Every network needs one. Feed it from a",
                       "generator or any mod's FE source, next to",
                       "it or next to any cable on the network.",
                       "Right-click to see the network's power use."],
        "coal_generator": ["Burns any furnace fuel for 20 FE/t.",
                           "Pushes power into a Power Cell or cable next",
                           "to it (a cable charges its network's Power",
                           "Cells). Hoppers can feed it."],
        "solar_panel": ["Makes 8 FE/t in daylight with open sky",
                        "(half in rain). Place it on or beside a Power",
                        "Cell, or on a cable on the network.",
                        "One panel runs a small network day and night."],
        "creative_power_cell": ["Creative only: no recipe.",
                                "Powers the network it touches for free,",
                                "however much it uses, and never runs down.",
                                "Generators can't charge it."],
        "potato_battery": ["Makes 2 FE/t, day and night, forever.",
                           "Place it on or beside a Power Cell, or on",
                           "a cable on the network. Enough to keep a",
                           "terminal and a few drives running."],
        "wireless_antenna": ["Wireless terminals linked to this network work",
                             "within 64 blocks of it. Range Upgrades add 64",
                             "each; a Dimensional Upgrade removes the limit."],
        "wireless_terminal": ["Sneak-use on any network block to link it,",
                              "then use it near a Wireless Antenna.",
                              "Range Upgrades in its side panel add range;",
                              "Magnet, Restock, Pick Block and Universal",
                              "Cards add features. Bind Open Wireless",
                              "Terminal in Controls to open it from",
                              "anywhere in your inventory."],
        "wireless_crafting_terminal": ["A Wireless Terminal with a crafting grid",
                                       "that refills from storage.",
                                       "Sneak-use on a network block to link it.",
                                       "Open Wireless Terminal (in Controls) opens",
                                       "it from anywhere in your inventory."],
        "wireless_pattern_terminal": ["A Pattern Encoding Terminal in your pocket.",
                                      "Sneak-use on a network block to link it;",
                                      "its cards are in its side panel. For the",
                                      "network's admins (with a Network Lock)."],
        "wireless_pattern_access_terminal": ["A Pattern Access Terminal in your pocket:",
                                             "every pattern holder on the network.",
                                             "Sneak-use on a network block to link it,",
                                             "anywhere else to change its cards.",
                                             "For the network's admins."],
        "wireless_crafting_status_terminal": ["A Crafting Status Terminal in your pocket:",
                                              "the network's jobs, their progress, and",
                                              "Cancel. Sneak-use on a network block to",
                                              "link it, anywhere else to change its cards.",
                                              "For the network's admins."],
        "wireless_universal_terminal": ["A Universal Terminal in your pocket:",
                                        "Crafting, Pattern Encoding, Pattern Access",
                                        "and Crafting Status tabs. Sneak-use on a",
                                        "network block to link it; its cards are in",
                                        "the Crafting tab. Players who may only use",
                                        "the network get the Crafting tab."],
        "disk_housing": ["Combine with a Storage Chip to make a disk.",
                         "Sneak-use an empty disk to get both back."],
        "fluid_disk_housing": ["Combine with a Storage Chip to make a",
                               "Fluid Disk: one bucket per item the chip holds.",
                               "Sneak-use an empty disk to get both back."],
        "energy_disk_housing": ["Combine with a Storage Chip to make an",
                                "FE Disk, which stores power for machines.",
                                "Sneak-use an empty disk to get both back."],
        "copper_fluid_disk": ["Stores 1,024 buckets of up to 8 fluids.", "Put it in a Vault Chest or Disk Drive, or sneak-",
                                "use it on one to insert it.",
                              "Sneak-use in the air while empty to take it apart."],
        "iron_fluid_disk": ["Stores 4,096 buckets of up to 16 fluids.", "Put it in a Disk Drive (or sneak-use it on one).",
                            "Sneak-use in the air while empty to take it apart."],
        "gold_fluid_disk": ["Stores 16,384 buckets of up to 16 fluids.", "Put it in a Disk Drive (or sneak-use it on one).",
                            "Sneak-use in the air while empty to take it apart."],
        "diamond_fluid_disk": ["Stores 65,536 buckets of up to 32 fluids.", "Put it in a Disk Drive (or sneak-use it on one).",
                               "Sneak-use in the air while empty to take it apart."],
        "netherite_fluid_disk": ["Stores 262,144 buckets of up to 64 fluids.", "Put it in a Disk Drive (or sneak-use it on one).",
                                 "Sneak-use in the air while empty to take it apart."],
        "stellar_fluid_disk": ["Stores 1,048,576 buckets of up to 128 fluids.", "Put it in a Disk Drive (or sneak-use it on one).",
                               "Sneak-use in the air while empty to take it apart."],
        "galactic_fluid_disk": ["Stores 4,194,304 buckets of up to 256 fluids.", "Put it in a Disk Drive (or sneak-use it on one).",
                                "Sneak-use in the air while empty to take it apart."],
        "cosmic_fluid_disk": ["Stores 16,777,216 buckets of up to 512 fluids.", "Put it in a Disk Drive (or sneak-use it on one).",
                              "Sneak-use in the air while empty to take it apart."],
        "quantum_fluid_disk": ["Stores 67,108,864 buckets of up to 1,024 fluids.", "Put it in a Disk Drive (or sneak-use it on one).",
                               "Sneak-use in the air while empty to take it apart."],
        "singularity_fluid_disk": ["Stores 268,435,456 buckets of up to 2,048 fluids.", "Put it in a Disk Drive (or sneak-use it on one).",
                                   "Sneak-use in the air while empty to take it apart."],
        "chemical_disk_housing": ["Combine with a Storage Chip to make a Chemical",
                                  "Disk for Mekanism's gases, infusions, pigments",
                                  "and slurries. Sneak-use an empty disk to get both back."],
        "copper_chemical_disk": ["Stores 1,024 buckets of up to 8 Mekanism chemicals.", "Put it in a Vault Chest or Disk Drive (or sneak-use it on one).",
                              "Sneak-use in the air while empty to take it apart."],
        "iron_chemical_disk": ["Stores 4,096 buckets of up to 16 Mekanism chemicals.", "Put it in a Disk Drive (or sneak-use it on one).",
                              "Sneak-use in the air while empty to take it apart."],
        "gold_chemical_disk": ["Stores 16,384 buckets of up to 16 Mekanism chemicals.", "Put it in a Disk Drive (or sneak-use it on one).",
                              "Sneak-use in the air while empty to take it apart."],
        "diamond_chemical_disk": ["Stores 65,536 buckets of up to 32 Mekanism chemicals.", "Put it in a Disk Drive (or sneak-use it on one).",
                              "Sneak-use in the air while empty to take it apart."],
        "netherite_chemical_disk": ["Stores 262,144 buckets of up to 64 Mekanism chemicals.", "Put it in a Disk Drive (or sneak-use it on one).",
                              "Sneak-use in the air while empty to take it apart."],
        "stellar_chemical_disk": ["Stores 1,048,576 buckets of up to 128 Mekanism chemicals.", "Put it in a Disk Drive (or sneak-use it on one).",
                              "Sneak-use in the air while empty to take it apart."],
        "galactic_chemical_disk": ["Stores 4,194,304 buckets of up to 256 Mekanism chemicals.", "Put it in a Disk Drive (or sneak-use it on one).",
                              "Sneak-use in the air while empty to take it apart."],
        "cosmic_chemical_disk": ["Stores 16,777,216 buckets of up to 512 Mekanism chemicals.", "Put it in a Disk Drive (or sneak-use it on one).",
                              "Sneak-use in the air while empty to take it apart."],
        "quantum_chemical_disk": ["Stores 67,108,864 buckets of up to 1,024 Mekanism chemicals.", "Put it in a Disk Drive (or sneak-use it on one).",
                                  "Sneak-use in the air while empty to take it apart."],
        "singularity_chemical_disk": ["Stores 268,435,456 buckets of up to 2,048 Mekanism chemicals.",
                                      "Put it in a Disk Drive (or sneak-use it on one).", "Sneak-use in the air while empty to take it apart."],
        "copper_storage_chip": ["Combine with a Disk Housing: 1,024 items,", "or a Fluid Disk Housing: 1,024 buckets."],
        "copper_storage_disk": ["Stores 1,024 items of up to 32 types.", "Put it in a Vault Chest or Disk Drive, or sneak-",
                                "use it on one to insert it.",
                                "Sneak-use in the air while empty to take it apart."],
        "advanced_autocrafter": ["An Autocrafter for big jobs: 4x as fast,",
                                 "works on up to 4 steps of a job at once,",
                                 "and has 8,192 items and 256 buckets of",
                                 "memory built in. Queues up to 32 jobs.",
                                 "Stack Upgrades add rows of 9 pattern slots",
                                 "and Speed Upgrades make it 8x faster each.",
                                 "Can be switched to work on its own, fed by",
                                 "pipes or its network, results out through",
                                 "an Interface, powered by FE (40 FE a craft)."],
        "autocrafter_upgrade_kit": ["Sneak-use it on an Autocrafter to make it",
                                    "an Advanced Autocrafter. Its patterns, disks",
                                    "and jobs stay where they are. Or craft it",
                                    "together with an Autocrafter."],
        "job_requester": ["Keeps items in stock: asks the Autocrafters",
                          "for a batch whenever one runs low, as long as",
                          "the ingredients stay above what you keep.",
                          "8 jobs; Stack Upgrades add 8 more each."],
        "autocrafter": ["Holds 9 crafting patterns. Items they make",
                        "show up in every Terminal: click to request.",
                        "Sub-ingredients are crafted automatically,",
                        "and it runs the jobs for Pattern Providers too.",
                        "Empty disks inside add crafting memory.",
                        "Switched to work on its own (the button in",
                        "its window), pipes or its network feed its",
                        "input, it crafts the first pattern it can, and",
                        "the results go out through an Interface",
                        "facing it (which can power it with an FE",
                        "Card). Each craft costs 40 FE: the more",
                        "power it gets, the faster it crafts."],
        "blank_pattern": ["Encode a recipe onto it in a",
                          "Pattern Encoding Terminal."],
        "pattern_terminal": ["A Terminal with a pattern grid. Set slots by",
                             "clicking with items, dragging from JEI or REI,",
                             "or with their + button; nothing is used up.",
                             "Crafting mode for Autocrafters, processing",
                             "mode (with amounts) for machines.",
                             "Use it on a cable to mount it as a thin panel."],
        "pattern_provider": ["Holds 9 processing patterns. A job's inputs are",
                             "pushed into a machine next to it, and it takes",
                             "the results back. A furnace works from any side:",
                             "what cooks goes in the top, fuel (add it to the",
                             "pattern) in the side. Needs an Autocrafter on the",
                             "network. Craft it alone for a Slim Pattern Provider.",
                             "With an FE Card it also powers that machine."],
        "crafting_status_terminal": ["Lists every crafting job on the network:",
                                     "what it makes, what it is waiting for and",
                                     "how far along it is. Click X to cancel a",
                                     "job; its items go back into storage."],
        "pattern_access_terminal": ["Shows the pattern slots of every Autocrafter",
                                    "and Pattern Provider on the network, so you",
                                    "can add or swap patterns from one place.",
                                    "Providers are named after their machine."],
        "universal_terminal": ["Crafting, Pattern Encoding, Pattern Access",
                               "and Crafting Status in one Terminal. Switch",
                               "with the tabs on the left of its window.",
                               "Use it on a cable to mount it as a thin panel."],
        "advanced_pattern_provider": ["A Pattern Provider with 9 pattern slots,",
                                      "and a row of 9 more per Stack Upgrade (45).",
                                      "A processing pattern can name the face of",
                                      "the machine each input goes into (set with",
                                      "Faces in the Pattern Encoding Terminal);",
                                      "this provider follows it. Craft it alone",
                                      "for a Slim Advanced Pattern Provider."],
        "slim_advanced_pattern_provider": ["An Advanced Pattern Provider that mounts",
                                           "on a cable facing one machine. Craft it",
                                           "on its own to get the full block back."],
        "slim_pattern_provider": ["A Pattern Provider that mounts on a cable",
                                  "facing one machine, so a cable and a",
                                  "provider share one block. Craft it on its",
                                  "own to get the full block back."],
        "slim_interface": ["An Interface that mounts on a cable: other",
                           "blocks reach it only through its face, so a",
                           "cable and an Interface share one block. Craft",
                           "it on its own to get the full block back."],
        "slim_advanced_interface": ["An Advanced Interface that mounts on a cable:",
                                    "other blocks reach it only through its",
                                    "face, so a cable and an Interface share one",
                                    "block. Craft it on its own to get the block back."],
        "vault_chest": ["One-block storage with a built-in terminal.",
                        "Holds one Storage Disk of any tier and",
                        "needs no power on its own. Connect it to",
                        "a network later and its disk joins in."],
        "iron_storage_chip": ["Combine with a Disk Housing: 4,096 items,", "or a Fluid Disk Housing: 4,096 buckets."],
        "gold_storage_chip": ["Combine with a Disk Housing: 16,384 items,", "or a Fluid Disk Housing: 16,384 buckets."],
        "diamond_storage_chip": ["Combine with a Disk Housing: 65,536 items,", "or a Fluid Disk Housing: 65,536 buckets."],
        "netherite_storage_chip": ["Combine with a Disk Housing: 262,144 items,", "or a Fluid Disk Housing: 262,144 buckets."],
        "stellar_storage_chip": ["Combine with a Disk Housing: 1,048,576 items,", "or a Fluid Disk Housing: 1,048,576 buckets."],
        "galactic_storage_chip": ["Combine with a Disk Housing: 4,194,304 items,", "or a Fluid Disk Housing: 4,194,304 buckets."],
        "cosmic_storage_chip": ["Combine with a Disk Housing: 16,777,216 items,", "or a Fluid Disk Housing: 16,777,216 buckets."],
        "quantum_storage_chip": ["Combine with a Disk Housing: 67,108,864 items,", "or a Fluid Disk Housing: 67,108,864 buckets."],
        "singularity_storage_chip": ["Combine with a Disk Housing: 268,435,456 items,", "or a Fluid Disk Housing: 268,435,456 buckets."],
        "range_upgrade": ["+64 blocks wireless range each, up to 4.",
                          "Goes in a Wireless Antenna or Hub (or a",
                          "wireless terminal for a personal bonus).",
                          "Sneak-use it on a device to insert it."],
        "link_upgrade": ["Wireless Hub: 8 more clients each, up to 4.",
                         "Each adds 1 FE/t upkeep.",
                          "Sneak-use it on a device to insert it."],
        "wireless_hub": ["Joins Wireless Clients' networks to this one,",
                         "as if by cable. Reaches 64 blocks (+64 per",
                         "Range Upgrade); serves 8 (+8 per Link Upgrade)."],
        "advanced_wireless_hub": ["A Wireless Hub that reaches Advanced Clients",
                                  "at any distance, in any dimension.",
                                  "Both ends' areas must be loaded."],
        "wireless_client": ["Sneak-use on a Wireless Hub to link it, then",
                            "place it on another network to join the two.",
                            "Use it to see its link; sneak-use to unlink."],
        "advanced_wireless_client": ["Joins an Advanced Wireless Hub from any",
                                     "distance or dimension. Sneak-use on a hub",
                                     "to link it. Both areas must be loaded."],
        "dimensional_upgrade": ["Antenna or wireless terminal: unlimited range,",
                                "even from other dimensions.",
                                "The network's area must stay loaded.",
                          "Sneak-use it on a device to insert it."],
        "speed_upgrade": ["Importer/Exporter: transfers more often.",
                          "Block Breaker/Placer: works more often.",
                          "Up to 4. Each adds 1 FE/t upkeep.",
                          "Autocrafter: up to 2, each adding its speed",
                          "again. Advanced Autocrafter: each makes it",
                          "8 times as fast; all 4, thousands a tick.",
                          "Sneak-use it on a device to insert it."],
        "magnet_card": ["Wireless terminal: pulls dropped items within",
                        "8 blocks into your inventory, or into the",
                        "network. Pick which, or off, with the button",
                        "under the terminal's card slots. Works while",
                        "the terminal is anywhere in your inventory."],
        "restock_card": ["Wireless terminal: keeps the stacks in your",
                         "hotbar full from the network while you're in",
                         "range. Works while the terminal is anywhere",
                         "in your inventory."],
        "auto_stock_card": ["Wireless terminal: keeps set amounts of up to",
                            "18 items anywhere in your inventory, from the",
                            "network while you're in range, and can send",
                            "what's over them back. Set the list with the",
                            "button under the terminal's card slots."],
        "pick_block_card": ["Wireless terminal: pick block (middle click)",
                            "takes a stack of the block from the network",
                            "when you have none. Works while the terminal",
                            "is anywhere in your inventory."],
        "charging_card": ["Wireless terminal: charges everything in",
                          "your inventory that stores FE (armor, tools,",
                          "a jetpack) from the network's FE Disks, while",
                          "you're in range. Works while the terminal is",
                          "anywhere in your inventory."],
        "universal_card": ["Wireless terminal: opens as a Universal",
                           "Terminal, with Crafting, Pattern Encoding,",
                           "Pattern Access and Crafting Status tabs.",
                           "Change cards in its Crafting tab."],
        "autocrafting_card": ["Block Breaker: give it a pattern for its tool;",
                              "when the tool breaks it takes an unused one",
                              "from storage or has one crafted.",
                              "Interface: has what it keeps",
                              "crafted when the network runs out.",
                              "Sneak-use it on a device to insert it."],
        "infinite_cobblestone_disk": ["In a Disk Drive, the network never runs out",
                                      "of cobblestone. Cobblestone put away goes",
                                      "into it, so it never fills your other disks."],
        "infinite_water_disk": ["In a Disk Drive, the network never runs out",
                                "of water. Water put away goes into it, so",
                                "it never fills your other disks."],
        "copper_energy_disk": ["Stores 1,000,000 FE in a Disk Drive. FE the",
                             "Power Cells can't hold charges it; devices",
                             "with an FE Card power machines from it.",
                             "Sneak-use in the air while empty to take it apart."],
        "iron_energy_disk": ["Stores 4,000,000 FE in a Disk Drive. FE the",
                             "Power Cells can't hold charges it; devices",
                             "with an FE Card power machines from it.",
                             "Sneak-use in the air while empty to take it apart."],
        "gold_energy_disk": ["Stores 16,000,000 FE in a Disk Drive. FE the",
                             "Power Cells can't hold charges it; devices",
                             "with an FE Card power machines from it.",
                             "Sneak-use in the air while empty to take it apart."],
        "diamond_energy_disk": ["Stores 64,000,000 FE in a Disk Drive. FE the",
                             "Power Cells can't hold charges it; devices",
                             "with an FE Card power machines from it.",
                             "Sneak-use in the air while empty to take it apart."],
        "netherite_energy_disk": ["Stores 256,000,000 FE in a Disk Drive. FE the",
                             "Power Cells can't hold charges it; devices",
                             "with an FE Card power machines from it.",
                             "Sneak-use in the air while empty to take it apart."],
        "stellar_energy_disk": ["Stores 1,024,000,000 FE in a Disk Drive. FE the",
                             "Power Cells can't hold charges it; devices",
                             "with an FE Card power machines from it.",
                             "Sneak-use in the air while empty to take it apart."],
        "galactic_energy_disk": ["Stores 4,096,000,000 FE in a Disk Drive. FE the",
                             "Power Cells can't hold charges it; devices",
                             "with an FE Card power machines from it.",
                             "Sneak-use in the air while empty to take it apart."],
        "cosmic_energy_disk": ["Stores 16,384,000,000 FE in a Disk Drive. FE the",
                             "Power Cells can't hold charges it; devices",
                             "with an FE Card power machines from it.",
                             "Sneak-use in the air while empty to take it apart."],
        "quantum_energy_disk": ["Stores 65,536,000,000 FE in a Disk Drive. FE the",
                                "Power Cells can't hold charges it; devices",
                                "with an FE Card power machines from it.",
                                "Sneak-use in the air while empty to take it apart."],
        "singularity_energy_disk": ["Stores 262,144,000,000 FE in a Disk Drive. FE",
                                    "the Power Cells can't hold charges it; devices",
                                    "with an FE Card power machines from it.",
                                    "Sneak-use in the air while empty to take it apart."],
        "accelerator_card": ["Pattern Provider or Interface: the machines",
                             "it's attached to run twice as fast for each",
                             "card, up to 3 (8x). The network pays FE for",
                             "every extra tick. Sneak-use it on a device",
                             "to insert it."],
        "energy_card": ["Pattern Provider or Interface: powers the",
                        "machines it's attached to from the network's",
                        "FE Disks, as fast as they take it. Set a power",
                        "priority for when FE runs short.",
                        "Sneak-use it on a device to insert it."],
        "redstone_card": ["Importer/Exporter, Block Breaker/Placer:",
                          "lets a redstone signal control it. A button",
                          "below the card slots picks: always on, with",
                          "a signal, without one, or once per pulse.",
                          "Sneak-use it on a device to insert it."],
        "stack_upgrade": ["Importer/Exporter: doubles the items moved",
                          "per transfer. Up to 4. Each adds 1 FE/t upkeep.",
                          "Advanced Autocrafter, Advanced Pattern",
                          "Provider: another row of 9 pattern slots each.",
                          "Sneak-use it on a device to insert it."],
    }
    for item, lines in info.items():
        for i, line in enumerate(lines):
            lang[f"tooltip.ironvault.{item}.{i}"] = line
    return lang


def curios():
    """Curios (optional): a "terminal" slot for players that takes both Wireless Terminals, with its own icon.
    Nothing here does anything without Curios installed."""
    write_json(os.path.join(DATA, "curios", "slots", "terminal.json"),
               {"size": 1, "order": 150, "icon": m("slot/terminal"), "add_cosmetic": False, "render_toggle": False})
    write_json(os.path.join(DATA, "curios", "entities", "terminal.json"), {"entities": ["player"], "slots": ["terminal"]})
    write_json(os.path.join(ROOT, "data", "curios", "tags", "item", "terminal.json"),
               {"replace": False, "values": [m("wireless_terminal"), m("wireless_crafting_terminal"), m("wireless_pattern_terminal"),
                                             m("wireless_pattern_access_terminal"), m("wireless_crafting_status_terminal"),
                                             m("wireless_universal_terminal")]})
    # The empty slot's icon, drawn like Curios' own: a one-pixel grey outline of a handheld terminal
    rows = [
        "................",
        ".....######.....",
        "....#......#....",
        "....#.####.#....",
        "....#.#..#.#....",
        "....#.#..#.#....",
        "....#.#..#.#....",
        "....#.####.#....",
        "....#......#....",
        "....#.#..#.#....",
        "....#......#....",
        "....#.#..#.#....",
        "....#......#....",
        "....#......#....",
        ".....######.....",
        "................",
    ]
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c == "#":
                img.putpixel((x, y), (85, 85, 85, 255))
    path = os.path.join(ASSETS, "textures", "slot", "terminal.png")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)


def main():
    textures()
    curios()
    tex_ferrite()
    models()
    ferrite_models()
    loot_tables()
    tags()
    recipes()
    ferrite_data()
    lang = build_lang()
    advancements(lang)
    write_json(os.path.join(ASSETS, "lang", "en_us.json"), lang)
    print("Generated Iron Vault assets in", os.path.normpath(ROOT))


if __name__ == "__main__":
    main()
