"""Generates the 16x16 block textures. Run from the project root: python3 tools/make_textures.py"""
from PIL import Image
import random
random.seed(7)
OUT = "src/main/resources/assets/aotgates/textures/block/"

WOOD  = [(107, 74, 47), (95, 65, 41), (118, 83, 53)]
SEAM  = (62, 41, 25)
IRON  = (70, 74, 80)
IRON_D= (44, 47, 52)
RIVET = (150, 154, 160)

def gate_base():
    im = Image.new("RGB", (16, 16))
    px = im.load()
    for x in range(16):
        plank = WOOD[(x // 4) % 3]
        for y in range(16):
            c = plank
            if x % 4 == 0:
                c = SEAM
            elif random.random() < 0.12:
                c = tuple(max(0, v - 12) for v in plank)
            px[x, y] = c
    for band in (2, 3, 12, 13):          # iron straps
        for x in range(16):
            px[x, band] = IRON if band in (2, 12) else IRON_D
    for x in (1, 5, 9, 13):              # rivets
        px[x, 2] = RIVET
        px[x, 12] = RIVET
    return im

def save(im, name):
    im.save(OUT + name + ".png")

panel = gate_base()
save(panel, "gate_panel")

# crest: a shield on the panel
crest = gate_base()
px = crest.load()
GOLD, GOLD_D, NAVY, NAVY_L, WHITE = (201, 162, 62), (150, 112, 36), (26, 38, 72), (48, 66, 118), (225, 225, 235)
shield = {  # row -> (x0, x1)
    3: (4, 11), 4: (4, 11), 5: (4, 11), 6: (4, 11), 7: (4, 11),
    8: (4, 11), 9: (5, 10), 10: (5, 10), 11: (6, 9), 12: (7, 8),
}
for y, (x0, x1) in shield.items():
    for x in range(x0, x1 + 1):
        edge = x in (x0, x1) or y == 3 or y == 12 or (y, x) in ()
        px[x, y] = GOLD if edge else NAVY
for y in range(4, 11):                   # inner light field
    for x in range(6, 10):
        if shield[y][0] < x < shield[y][1]:
            px[x, y] = NAVY_L
for (x, y) in [(7, 5), (8, 5), (7, 6), (8, 6), (6, 7), (9, 7), (7, 8), (8, 8), (7, 9), (8, 9)]:
    px[x, y] = WHITE                      # simple winged-crest glyph
px[4, 3] = px[11, 3] = GOLD_D
save(crest, "gate_crest")

def control(lit):
    im = Image.new("RGB", (16, 16), IRON)
    px = im.load()
    for i in range(16):
        px[i, 0] = px[i, 15] = px[0, i] = px[15, i] = IRON_D
    for (x, y) in [(2, 2), (13, 2), (2, 13), (13, 13)]:
        px[x, y] = RIVET
    for y in range(4, 8):                 # gauge window
        for x in range(3, 13):
            px[x, y] = (20, 24, 28)
    for x in range(4, 12):
        px[x, 6] = (90, 200, 120) if lit else (110, 40, 40)
    for y in range(10, 13):               # lamp
        for x in range(6, 10):
            px[x, y] = (110, 255, 140) if lit else (70, 28, 28)
    if lit:
        for (x, y) in [(5, 11), (10, 11), (7, 9), (8, 9), (7, 13), (8, 13)]:
            px[x, y] = (60, 150, 80)
    return im

save(control(False), "control_panel")
save(control(True), "control_panel_lit")
print("textures written")
