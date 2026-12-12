"""
Patches Danny's AoT gate_sina / gate_maria / gate_rose structures:
  * a sliding gate across the tunnel (2 blocks thick) + a travel shaft above it,
  * 3x3 control rooms inside the side rooms.
Run from the project root:   python3 tools/patch_gates.py /path/to/dannys-aot-2_6_0.jar
Needs: pip install nbtlib
"""
import sys, zipfile, tempfile, os
from collections import Counter
import nbtlib
from nbtlib import Compound, List, String, Int

JAR = sys.argv[1]

# gate: x range, z slices, crest x; arch cap is at y=9 in all three gates, so panel y=1..9, shaft y=10..18
# room: partition x (wx), interior x0..x1, interior z0..z1, build_north wall?, ceiling (build y=4 ceiling?), wall material,
#       mirror (put it on the opposite side of the structure)
CONFIG = {
    "sina": dict(
        width=47, gate_x=(20, 26), gate_z=(11, 12), crest_x=23,
        rooms=[
            dict(wx=41, x0=42, x1=44, z0=5, z1=7, north=False, ceiling=True, h=3,  mat="minecraft:stone_bricks"),  # right outer room
            dict(wx=30, x0=31, x1=33, z0=9, z1=11, north=True,  ceiling=True, h=3,  mat="minecraft:stone_bricks"),  # right inner room (next to it)
        ]),
    "maria": dict(
        width=33, gate_x=(13, 19), gate_z=(8, 9), crest_x=16,
        rooms=[
            dict(wx=26, x0=27, x1=29, z0=6, z1=8, north=True, ceiling=False, h=3, mat="minecraft:bricks"),            # right room
            dict(wx=26, x0=27, x1=29, z0=6, z1=8, north=True, ceiling=False, h=3, mat="minecraft:bricks", mirror=True),  # left room
        ]),
    "rose": dict(
        width=31, gate_x=(10, 20), gate_z=(9, 10), crest_x=15,
        rooms=[
            dict(wx=25, x0=26, x1=28, z0=7, z1=9, north=True, ceiling=False, h=4, mat="minecraft:bricks"),            # right room
            dict(wx=25, x0=26, x1=28, z0=7, z1=9, north=True, ceiling=False, h=4, mat="minecraft:bricks", mirror=True),  # left room
        ]),
}

def patch(name, cfg):
    src = f"data/dannys-aot/structure/gate_{name}.nbt"
    out = f"src/main/resources/{src}"
    tmp = tempfile.mkdtemp()
    with zipfile.ZipFile(JAR) as z:
        z.extract(src, tmp)
    nbt = nbtlib.load(os.path.join(tmp, src))
    palette, blocks = nbt["palette"], nbt["blocks"]
    W = cfg["width"]

    def state(bname, **props):
        c = Compound({"Name": String(bname)})
        if props:
            c["Properties"] = Compound({k: String(str(v).lower() if isinstance(v, bool) else str(v)) for k, v in props.items()})
        for i, p in enumerate(palette):
            if p == c:
                return i
        palette.append(c)
        return len(palette) - 1

    pal_name = lambda i: str(palette[i]["Name"])
    index = {tuple(int(v) for v in b["pos"]): i for i, b in enumerate(blocks)}
    replaced = Counter()

    def put(x, y, z, st):
        pos = (x, y, z)
        if pos in index:
            b = blocks[index[pos]]
            replaced[pal_name(int(b["state"]))] += 1
            b["state"] = Int(st)
            if "nbt" in b:
                del b["nbt"]
        else:
            blocks.append(Compound({"pos": List[Int]([Int(x), Int(y), Int(z)]), "state": Int(st)}))
            index[pos] = len(blocks) - 1

    AIR   = state("minecraft:air")
    PANEL = state("aotgates:gate_panel")
    CREST = state("aotgates:gate_crest")
    CP    = state("aotgates:control_panel", lit=False, powered=False)
    LEVER = state("minecraft:lever", face="wall", facing="north", powered=False)

    # ---- sliding gate + shaft ----
    gx0, gx1 = cfg["gate_x"]
    for z in cfg["gate_z"]:
        for x in range(gx0, gx1 + 1):
            for y in range(1, 10):
                put(x, y, z, CREST if (x, y) == (cfg["crest_x"], 5) else PANEL)
            for y in range(10, 19):
                put(x, y, z, AIR)

    # ---- control rooms ----
    for r in cfg["rooms"]:
        mir = r.get("mirror", False)
        X = (lambda x: W - 1 - x) if mir else (lambda x: x)
        mat = state(r["mat"])
        door_face = "east" if mir else "west"
        DL = state("minecraft:spruce_door", facing=door_face, half="lower", hinge="left", open=False, powered=False)
        DU = state("minecraft:spruce_door", facing=door_face, half="upper", hinge="left", open=False, powered=False)
        x0, x1, z0, z1, wx = r["x0"], r["x1"], r["z0"], r["z1"], r["wx"]
        zm = (z0 + z1) // 2
        xm = (x0 + x1) // 2
        h = r["h"]                                                       # interior height (rooms differ)
        for z in range(z0 - (1 if r["north"] else 0), z1 + 2):          # west partition (door wall)
            for y in range(1, h + 1):
                put(X(wx), y, z, mat)
        for x in range(x0, x1 + 1):
            for y in range(1, h + 1):
                put(X(x), y, z1 + 1, mat)                                # south wall (panel wall)
                if r["north"]:
                    put(X(x), y, z0 - 1, mat)                            # north wall
            for z in range(z0, z1 + 1):
                for y in range(1, h + 1):
                    put(X(x), y, z, AIR)                                 # clear interior
        if r["ceiling"]:                                                 # only where the room has no ceiling of its own
            for x in range(wx, x1 + 1):
                for z in range(z0 - (1 if r["north"] else 0), z1 + 2):
                    put(X(x), h + 1, z, mat)
        put(X(wx), 1, zm, DL); put(X(wx), 2, zm, DU)                     # entrance door
        put(X(xm), 2, z1 + 1, CP)                                        # control panel in the south wall
        put(X(xm), 2, z1, LEVER)                                         # lever attached to the panel
        if r["ceiling"]:
            put(X(xm), 3, zm, state("minecraft:lantern", hanging=True, waterlogged=False))
        else:
            put(X(x1), 1, z0, state("minecraft:lantern", hanging=False, waterlogged=False))

    os.makedirs(os.path.dirname(out), exist_ok=True)
    nbt.save(out, gzipped=True)
    print(f"{name}: patched, {len(blocks)} blocks, palette {len(palette)}; replaced {dict(replaced)}")

for name, cfg in CONFIG.items():
    patch(name, cfg)
