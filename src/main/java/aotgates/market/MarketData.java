package aotgates.market;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Per dimension: which villages already have (or will never get) a market, and where the markets are. */
public class MarketData extends SavedData {
    private final Set<Long> handled = new HashSet<>();
    private final List<BlockPos> markets = new ArrayList<>();

    public static SavedData.Factory<MarketData> factory() {
        return new SavedData.Factory<>(MarketData::new, MarketData::load, null);
    }

    public static MarketData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(factory(), "aotgates_markets");
    }

    public static MarketData load(CompoundTag tag, HolderLookup.Provider registries) {
        MarketData data = new MarketData();
        for (long l : tag.getLongArray("Handled")) {
            data.handled.add(l);
        }
        for (long l : tag.getLongArray("Markets")) {
            data.markets.add(BlockPos.of(l));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLongArray("Handled", handled.stream().mapToLong(Long::longValue).toArray());
        tag.putLongArray("Markets", markets.stream().mapToLong(BlockPos::asLong).toArray());
        return tag;
    }

    public boolean isHandled(long villageKey) {
        return handled.contains(villageKey);
    }

    public void markHandled(long villageKey) {
        handled.add(villageKey);
        setDirty();
    }

    public void addMarket(BlockPos centre) {
        markets.add(centre);
        setDirty();
    }

    /** Nearest market centre within maxDist blocks (horizontal), or null. */
    public BlockPos nearest(BlockPos from, double maxDist) {
        BlockPos best = null;
        double bestSq = maxDist * maxDist;
        for (BlockPos m : markets) {
            double dx = m.getX() - from.getX();
            double dz = m.getZ() - from.getZ();
            double d = dx * dx + dz * dz;
            if (d <= bestSq) {
                bestSq = d;
                best = m;
            }
        }
        return best;
    }
}
