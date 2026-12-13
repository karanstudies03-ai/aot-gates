# AoT District Gates & Citizens (add-on for Danny's AoT)

Fabric 1.21.1 / Java 21. Adds a sliding wall gate + control rooms to all three wall gates (Maria, Rose, Sina).

## Build
    ./gradlew build          # Windows: gradlew.bat build
The jar is `build/libs/aot-gates-1.2.0.jar`. Put it in your `mods` folder next to
Danny's AoT (and its dependencies: Fabric API, GeckoLib, Player Animation Library).

## Test
* New world / new chunks only: the patched `gate_sina.nbt` replaces the original at generation time.
* Quick test without waiting for generation, as OP in creative:
      /place template dannys-aot:gate_sina ~ ~ ~     (also gate_maria, gate_rose)
* Blocks: `/give @s aotgates:gate_panel`, `aotgates:gate_crest`, `aotgates:control_panel`.

## How the gate works
* Gate = every connected `gate_panel` / `gate_crest` block. The control panel finds the nearest gate (40 blocks),
  then moves it 1 block every 4 ticks until it hits the shaft ceiling (open) or the floor (closed).
* Control panel: right-click toggles (right-click again while moving to reverse).
  A lever on it also works: ON = open, OFF = close. The panel glows while the gate is open.
* Every gate has two control rooms (Sina: right outer + right inner room; Maria/Rose: right + left room).
  Both panels control the same gate and their lamps stay in sync.
* The gate waits while a mob/player stands under it when closing.

## Regenerate the patched structure
    pip install nbtlib pillow
    python3 tools/patch_gates.py /path/to/dannys-aot-2_6_0.jar
    python3 tools/make_textures.py

## Citizens
* Every vanilla villager that appears in the Danny's AoT dimensions (`dannys-aot:paradis`, `dannys-aot:paths`)
  is swapped, with all its data (same UUID, beds, trades, titan powers), for an `aotgates:citizen`.
  A citizen is a villager underneath but is drawn with the (slim-arm) player model and its own skin.
* Skins: 144 bundled (imported from All-the-Skins-v1_9.mcpack with `tools/import_skins.py`).
  Your own: put 64x64 slim-arm `.png` skins in `.minecraft/config/aotgates/skins/` and restart.
  The skins are not mine to publish: keep the GitHub repo private.
* Test: `/summon aotgates:citizen ~ ~ ~`

### Stage 2: daily routine
* Day: a citizen with free time walks along the roads. At every stop it looks left / straight / right
  (rarely back), prefers the directions where the road continues, and picks one by weighted chance.
  Then it pauses 2-10 s and decides again. If it is not on a road it first walks to the nearest road.
  It never goes farther than 80 blocks from its bed (or where it first stood).
* Night: the normal villager REST activity sends it to its bed.
* Which blocks are "road": `.minecraft/config/aotgates/roads.txt`. Stand on a road and run `/aotroad`
  (shows the block and whether it counts), `/aotroad add` (adds it), `/aotroad list`.
* Villagers with a job site keep their vanilla work routine.
* Next stages: chat groups, market stalls + sellers, population by beds.
