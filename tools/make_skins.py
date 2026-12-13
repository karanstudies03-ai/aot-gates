"""Generates 40 citizen skins (64x64, classic 4px arms). Run: python3 tools/make_skins.py"""
from PIL import Image
import random, os

OUT = "src/main/resources/assets/aotgates/textures/entity/citizen/"
os.makedirs(OUT, exist_ok=True)

SKIN_TONES = [(247, 214, 187), (234, 190, 154), (214, 160, 120), (190, 135, 98), (150, 100, 70), (112, 72, 50)]
HAIR = [(30, 22, 18), (58, 38, 24), (92, 60, 34), (140, 98, 52), (196, 150, 80), (214, 190, 120), (120, 40, 28), (150, 150, 150), (24, 24, 30)]
CLOTH = [(112, 82, 54), (82, 98, 62), (140, 60, 52), (70, 86, 120), (176, 160, 120), (96, 70, 100), (60, 90, 90), (184, 120, 60), (200, 196, 184), (86, 86, 92), (128, 100, 40)]
PANTS = [(70, 56, 44), (50, 50, 60), (88, 74, 56), (60, 70, 54), (110, 96, 76), (40, 40, 44)]
SHOES = [(40, 28, 20), (60, 44, 30), (30, 30, 34)]

def shade(c, d):
    return tuple(max(0, min(255, v + d)) for v in c)

def fill(px, box, color, rng, noise=5):
    x0, y0, x1, y1 = box
    for x in range(x0, x1):
        for y in range(y0, y1):
            px[x, y] = shade(color, rng.randint(-noise, noise)) + (255,)

def make(i):
    rng = random.Random(1000 + i * 31)
    skin = rng.choice(SKIN_TONES); hair = rng.choice(HAIR)
    shirt = rng.choice(CLOTH); pants = rng.choice(PANTS); shoes = rng.choice(SHOES)
    long_hair = rng.random() < 0.4
    sleeves_long = rng.random() < 0.6
    vest = rng.random() < 0.35
    vest_c = shade(rng.choice(CLOTH), -30)
    hat = rng.random() < 0.15
    hat_c = shade(rng.choice(CLOTH), -20)

    im = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    px = im.load()

    # ---- head (all faces skin first) ----
    for box in [(8, 0, 16, 8), (16, 0, 24, 8), (0, 8, 8, 16), (8, 8, 16, 16), (16, 8, 24, 16), (24, 8, 32, 16)]:
        fill(px, box, skin, rng, 3)
    fill(px, (8, 0, 16, 8), hair, rng, 6)                      # top = hair
    fill(px, (24, 8, 32, 16), hair, rng, 6)                    # back of head
    fill(px, (0, 8, 8, 12), hair, rng, 6); fill(px, (16, 8, 24, 12), hair, rng, 6)   # sides, upper
    fill(px, (8, 8, 16, 10), hair, rng, 6)                     # fringe
    if rng.random() < 0.5:
        for x in (8, 15): px[x, 10] = hair + (255,)           # side-burn pixels
    if long_hair:
        fill(px, (0, 12, 8, 16), hair, rng, 6); fill(px, (16, 12, 24, 16), hair, rng, 6)
        fill(px, (8, 10, 9, 15), hair, rng, 6); fill(px, (15, 10, 16, 15), hair, rng, 6)
    # face: eyes and mouth on the front (x 8..15, y 8..15)
    iris = rng.choice([(60, 90, 140), (70, 110, 70), (90, 60, 40), (40, 40, 50)])
    for ex in (10, 13):
        px[ex, 12] = (240, 240, 240, 255); px[ex + (1 if ex == 10 else -1), 12] = iris + (255,)
    for mx in (11, 12):
        px[mx, 14] = shade(skin, -45) + (255,)
    if hat:
        fill(px, (8, 0, 16, 8), hat_c, rng, 4); fill(px, (8, 8, 16, 10), hat_c, rng, 4)
        fill(px, (0, 8, 8, 10), hat_c, rng, 4); fill(px, (16, 8, 24, 10), hat_c, rng, 4); fill(px, (24, 8, 32, 10), hat_c, rng, 4)

    # ---- body ----
    for box in [(20, 20, 28, 32), (32, 20, 40, 32), (16, 20, 20, 32), (28, 20, 32, 32), (20, 16, 28, 20), (28, 16, 36, 20)]:
        fill(px, box, shirt, rng)
    if vest:
        fill(px, (20, 20, 22, 32), vest_c, rng); fill(px, (26, 20, 28, 32), vest_c, rng)
        fill(px, (32, 20, 40, 32), vest_c, rng)
    fill(px, (20, 31, 28, 32), shade(pants, 0), rng, 3)        # belt line
    if long_hair:
        fill(px, (32, 20, 40, 24), hair, rng, 6)               # hair over the back

    # ---- arms (right: 40,16  left: 32,48) ----
    for ox, oy in ((40, 16), (32, 48)):
        faces = [(ox + 4, oy, ox + 8, oy + 4), (ox + 8, oy, ox + 12, oy + 4),
                 (ox, oy + 4, ox + 4, oy + 16), (ox + 4, oy + 4, ox + 8, oy + 16),
                 (ox + 8, oy + 4, ox + 12, oy + 16), (ox + 12, oy + 4, ox + 16, oy + 16)]
        for f in faces:
            fill(px, f, shirt if sleeves_long else skin, rng)
        # bottom (hand end) is skin
        fill(px, (ox + 8, oy, ox + 12, oy + 4), skin, rng, 3)
        # hands: last 3 rows of each side face are skin
        for f in faces[2:]:
            fill(px, (f[0], f[3] - 3, f[2], f[3]), skin, rng, 3)
        if not sleeves_long:
            for f in faces[2:]:
                fill(px, (f[0], f[1], f[2], f[1] + 4), shirt, rng)
            fill(px, faces[0], shirt, rng)

    # ---- legs (right: 0,16  left: 16,48) ----
    for ox, oy in ((0, 16), (16, 48)):
        faces = [(ox + 4, oy, ox + 8, oy + 4), (ox + 8, oy, ox + 12, oy + 4),
                 (ox, oy + 4, ox + 4, oy + 16), (ox + 4, oy + 4, ox + 8, oy + 16),
                 (ox + 8, oy + 4, ox + 12, oy + 16), (ox + 12, oy + 4, ox + 16, oy + 16)]
        for f in faces:
            fill(px, f, pants, rng)
        for f in faces[2:]:
            fill(px, (f[0], f[3] - 3, f[2], f[3]), shoes, rng, 3)
        fill(px, faces[1], shoes, rng, 3)                      # sole
    return im

for i in range(40):
    make(i).save(OUT + f"skin_{i:02d}.png")

# contact sheet for a quick look (not shipped): front-of-head+body preview
sheet = Image.new("RGBA", (8 * 56, 5 * 96), (60, 70, 80, 255))
for i in range(40):
    sk = make(i)
    tile = Image.new("RGBA", (16, 32), (0, 0, 0, 0))
    tile.paste(sk.crop((8, 8, 16, 16)), (4, 0))              # head front
    tile.paste(sk.crop((20, 20, 28, 32)), (4, 8))            # body front
    tile.paste(sk.crop((44, 20, 48, 32)), (0, 8))            # right arm front
    tile.paste(sk.crop((36, 52, 40, 64)), (12, 8))           # left arm front
    tile.paste(sk.crop((4, 20, 8, 32)), (4, 20))             # right leg front
    tile.paste(sk.crop((20, 52, 24, 64)), (8, 20))           # left leg front
    tile = tile.resize((48, 96), Image.NEAREST)
    sheet.alpha_composite(tile, ((i % 8) * 56 + 4, (i // 8) * 96))
sheet.save("/home/claude/skin_preview.png")
print("40 skins written")
