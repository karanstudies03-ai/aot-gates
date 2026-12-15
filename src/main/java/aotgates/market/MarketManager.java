package aotgates.market;

import aotgates.citizen.AotApi;
import aotgates.citizen.CitizenEntity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/**
 * When a citizen shows up in a village that has no market yet, a market is built next to the village centre
 * as soon as the surrounding chunks are loaded and a flat spot exists.
 */
public final class MarketManager {
    private static final int RETRY_INTERVAL = 100;      // ticks
    private static final int MAX_TRIES = 240;           // ~20 minutes of trying, then forget until the next load
    private static final int MAX_FAILED_SITES = 5;      // flat spot searched 5 times without luck: give up for good

    private static final class Pending {
        final ResourceKey<Level> dimension;
        final int vx;
        final int vz;
        int tries = 0;
        int failedSites = 0;

        Pending(ResourceKey<Level> dimension, int vx, int vz) {
            this.dimension = dimension;
            this.vx = vx;
            this.vz = vz;
        }
    }

    private static final Map<Long, Pending> PENDING = new HashMap<>();

    public static void init() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof CitizenEntity) {
                noteVillage(level, entity.blockPosition());
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(MarketManager::tick);
    }

    private static long key(int vx, int vz) {
        return ((long) vx << 32) ^ (vz & 0xFFFFFFFFL);
    }

    private static void noteVillage(ServerLevel level, BlockPos pos) {
        if (!level.dimension().location().getPath().equals("paradis")) {
            return; // the village data of Danny's AoT belongs to the paradis dimension
        }
        int[] c = AotApi.villageCenter(pos.getX(), pos.getZ());
        if (c == null) {
            return;
        }
        long dx = c[0] - pos.getX();
        long dz = c[1] - pos.getZ();
        long reach = AotApi.villageRadius() + 60L;
        if (dx * dx + dz * dz > reach * reach) {
            return; // not really inside a village
        }
        long k = key(c[0], c[1]);
        if (PENDING.containsKey(k) || MarketData.get(level).isHandled(k)) {
            return;
        }
        PENDING.put(k, new Pending(level.dimension(), c[0], c[1]));
    }

    private static void tick(MinecraftServer server) {
        if (PENDING.isEmpty() || server.getTickCount() % RETRY_INTERVAL != 0) {
            return;
        }
        List<Long> done = new ArrayList<>();
        for (Map.Entry<Long, Pending> e : PENDING.entrySet()) {
            Pending p = e.getValue();
            ServerLevel level = server.getLevel(p.dimension);
            if (level == null) {
                done.add(e.getKey());
                continue;
            }
            MarketData data = MarketData.get(level);
            p.tries++;
            MarketBuilder.Result r = MarketBuilder.tryBuild(level, p.vx, p.vz, data);
            if (r == MarketBuilder.Result.BUILT) {
                data.markHandled(e.getKey());
                done.add(e.getKey());
            } else if (r == MarketBuilder.Result.NO_SITE && ++p.failedSites >= MAX_FAILED_SITES) {
                data.markHandled(e.getKey()); // no flat ground near this village: no market
                done.add(e.getKey());
            } else if (p.tries >= MAX_TRIES) {
                done.add(e.getKey());
            }
        }
        done.forEach(PENDING::remove);
    }

    /** Centre of the nearest market within maxDist blocks of pos, or null. */
    public static BlockPos nearestMarket(ServerLevel level, BlockPos pos, double maxDist) {
        return MarketData.get(level).nearest(pos, maxDist);
    }

    private MarketManager() {}
}
