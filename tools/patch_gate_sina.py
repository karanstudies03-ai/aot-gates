"""
Patches Danny's AoT gate_sina.nbt: adds the sliding gate (z=11..12 of the tunnel), the shaft above it,
and a 3x3 control room inside the right-side room. Run from the project root:
    python3 tools/patch_gate_sina.py /path/to/dannys-aot-2_6_0.jar
Needs: pip install nbtlib
"""
import sys, zipfile, tempfile, os
from collections import Counter
import nbtlib
from nbtlib import Compound, List, String, Int

jar = sys.argv[1]
SRC = "data/dannys-aot/structure/gate_sina.nbt"
OUT = "src/main/resources/data/dannys-aot/structure/gate_sina.nbt"

tmp = tempfile.mkdtemp()
with zipfile.ZipFile(jar) as z:
    z.extract(SRC, tmp)
nbt = nbtlib.load(os.path.join(tmp, SRC))
palette, blocks = nbt["palette"], nbt["blocks"]

def state(name, **props):
    c = Compound({"Name": String(name)})
    if props:
        c["Properties"] = Compound({k: String(str(v).lower() if isinstance(v, bool) else str(v)) for k, v in props.items()})
    for i, p in enumerate(palette):
        if p == c:
            return i
    palette.append(c)
    return len(palette) - 1

names = lambda: [str(p["Name"]) for p in palette]
index = {tuple(int(v) for v in b["pos"]): i for i, b in enumerate(blocks)}
overwritten = Counter()

def put(x, y, z, st):
    pos = (x, y, z)
    if pos in index:
        b = blocks[index[pos]]
        overwritten[names()[int(b["state"])]] += 1
        b["state"] = Int(st)
        if "nbt" in b:
            del b["nbt"]
    else:
        blocks.append(Compound({"pos": List[Int]([Int(x), Int(y), Int(z)]), "state": Int(st)}))
        index[pos] = len(blocks) - 1

AIR   = state("minecraft:air")
PANEL = state("aotgates:gate_panel")
CREST = state("aotgates:gate_crest")
SB    = state("minecraft:stone_bricks")
CP    = state("aotgates:control_panel", lit=False, powered=False)
LEVER = state("minecraft:lever", face="wall", facing="north", powered=False)
LANT  = state("minecraft:lantern", hanging=True, waterlogged=False)
DOOR_L = state("minecraft:spruce_door", facing="west", half="lower", hinge="left", open=False, powered=False)
DOOR_U = state("minecraft:spruce_door", facing="west", half="upper", hinge="left", open=False, powered=False)

# ---- sliding gate: tunnel slice z=11..12, x=20..26, y=1..9; travel shaft y=10..18 ----
for z in (11, 12):
    for x in range(20, 27):
        for y in range(1, 10):
            put(x, y, z, CREST if (x, y) == (23, 5) else PANEL)
        for y in range(10, 19):
            put(x, y, z, AIR)

# ---- control room: interior x=42..44, z=5..7, y=1..3 (east/north walls already exist) ----
for x in range(41, 45):
    for z in range(5, 9):
        put(x, 4, z, SB)                                   # ceiling
for z in range(5, 9):
    for y in range(1, 4):
        put(41, y, z, SB)                                  # west partition
for x in range(42, 45):
    for y in range(1, 4):
        put(x, y, 8, SB)                                   # south partition
for x in range(42, 45):
    for z in range(5, 8):
        for y in range(1, 4):
            put(x, y, z, AIR)                              # clear interior
put(41, 1, 6, DOOR_L); put(41, 2, 6, DOOR_U)               # entrance door from the big room
put(43, 2, 8, CP)                                          # control panel in the south wall
put(43, 2, 7, LEVER)                                       # lever attached to the panel
put(43, 3, 6, LANT)                                        # hanging lantern

os.makedirs(os.path.dirname(OUT), exist_ok=True)
nbt.save(OUT, gzipped=True)
print("existing blocks replaced:", dict(overwritten))
print("palette size:", len(palette), " blocks:", len(blocks))
