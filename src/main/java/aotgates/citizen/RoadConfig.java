package aotgates.citizen;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Which blocks count as "road". Editable file: .minecraft/config/aotgates/roads.txt (one block id per line). */
public final class RoadConfig {
    private static final String[] DEFAULTS = {
            "minecraft:dirt_path", "minecraft:gravel", "minecraft:coarse_dirt", "minecraft:andesite",
            "minecraft:polished_andesite", "minecraft:cobblestone", "minecraft:stone_bricks", "minecraft:smooth_stone"
    };
    private static final Set<Block> ROADS = new HashSet<>();
    private static boolean loaded = false;

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("aotgates").resolve("roads.txt");
    }

    private static synchronized void ensureLoaded() {
        if (loaded) {
            return;
        }
        loaded = true;
        Path f = file();
        try {
            if (!Files.exists(f)) {
                Files.createDirectories(f.getParent());
                List<String> lines = new ArrayList<>();
                lines.add("# Blocks citizens treat as road (one id per line). Use /aotroad add while standing on a road block.");
                for (String d : DEFAULTS) {
                    lines.add(d);
                }
                Files.write(f, lines);
            }
            for (String line : Files.readAllLines(f)) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                ResourceLocation id = ResourceLocation.tryParse(line);
                if (id != null) {
                    BuiltInRegistries.BLOCK.getOptional(id).ifPresent(ROADS::add);
                }
            }
        } catch (IOException e) {
            System.err.println("[aotgates] could not read roads.txt: " + e);
        }
    }

    public static synchronized boolean isRoad(BlockState state) {
        ensureLoaded();
        return ROADS.contains(state.getBlock());
    }

    public static synchronized boolean add(Block block) {
        ensureLoaded();
        if (!ROADS.add(block)) {
            return false;
        }
        List<String> lines = new ArrayList<>();
        lines.add("# Blocks citizens treat as road (one id per line). Use /aotroad add while standing on a road block.");
        for (String id : list()) {
            lines.add(id);
        }
        try {
            Files.createDirectories(file().getParent());
            Files.write(file(), lines);
        } catch (IOException e) {
            System.err.println("[aotgates] could not save roads.txt: " + e);
        }
        return true;
    }

    public static synchronized List<String> list() {
        ensureLoaded();
        List<String> ids = new ArrayList<>();
        for (Block b : ROADS) {
            ids.add(BuiltInRegistries.BLOCK.getKey(b).toString());
        }
        ids.sort(null);
        return ids;
    }

    private RoadConfig() {}
}
