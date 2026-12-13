package aotgates.citizen;

import aotgates.ModEntities;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;

/**
 * Swaps every vanilla villager that appears in Danny's AoT dimensions for a CitizenEntity carrying
 * the exact same data (same UUID, brain, beds, trades, tags), so the mod's titan powers
 * (which are stored per UUID) carry over unchanged.
 */
public final class CitizenReplacer {
    private static final String AOT_NAMESPACE = "dannys-aot";
    private static final Queue<Villager> PENDING = new ConcurrentLinkedQueue<>();

    public static void init() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity.getType() == EntityType.VILLAGER
                    && level.dimension().location().getNamespace().equals(AOT_NAMESPACE)) {
                PENDING.add((Villager) entity);
            }
        });
        // swap at the end of the tick, never inside the load callback
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            Villager villager;
            while ((villager = PENDING.poll()) != null) {
                swap(villager);
            }
        });
    }

    private static void swap(Villager villager) {
        if (villager.isRemoved() || !(villager.level() instanceof ServerLevel level)) {
            return;
        }
        CitizenEntity citizen = ModEntities.CITIZEN.create(level);
        if (citizen == null) {
            return;
        }
        CompoundTag data = villager.saveWithoutId(new CompoundTag());
        villager.discard();
        citizen.load(data);
        level.addFreshEntity(citizen);
    }

    private CitizenReplacer() {}
}
