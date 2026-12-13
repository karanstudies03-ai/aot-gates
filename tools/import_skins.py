"""
Converts a Bedrock .mcpack skin pack (64x64 PNGs) into the citizen skins of this mod.
    python3 tools/import_skins.py /path/to/All-the-Skins-v1_9.mcpack
Vanilla forces the base layer of a skin opaque; we do the same here so no see-through patches appear.
Writes src/main/resources/assets/aotgates/textures/entity/citizen/skin_000.png ... and prints the count
(put that number in CitizenSkins.BUNDLED).
"""
import sys, zipfile, json, io, os
from PIL import Image

OUT = "src/main/resources/assets/aotgates/textures/entity/citizen/"
os.makedirs(OUT, exist_ok=True)
for f in os.listdir(OUT):
    if f.endswith(".png"):
        os.remove(OUT + f)

with zipfile.ZipFile(sys.argv[1]) as z:
    names = [s["texture"] for s in json.loads(z.read("skins.json"))["skins"]]
    n = 0
    for t in names:
        im = Image.open(io.BytesIO(z.read(t))).convert("RGBA")
        if im.size != (64, 64):
            continue
        px = im.load()
        for (x0, y0, x1, y1) in [(0, 0, 32, 16), (0, 16, 64, 32), (16, 48, 48, 64)]:   # same regions vanilla forces opaque
            for x in range(x0, x1):
                for y in range(y0, y1):
                    r, g, b, a = px[x, y]
                    px[x, y] = (r, g, b, 255)
        im.save(OUT + f"skin_{n:03d}.png")
        n += 1
print(n, "skins written")
