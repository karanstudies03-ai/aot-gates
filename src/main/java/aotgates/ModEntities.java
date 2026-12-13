package aotgates;

import aotgates.citizen.CitizenEntity;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.npc.Villager;

public final class ModEntities {
    /** A villager (so Danny's AoT titan powers, trading and beds keep working) that is drawn as a player. */
    public static final EntityType<CitizenEntity> CITIZEN = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(AotGates.MOD_ID, "citizen"),
            EntityType.Builder.<CitizenEntity>of(CitizenEntity::new, MobCategory.MISC)
                    .sized(0.6f, 1.95f)
                    .eyeHeight(1.62f)
                    .clientTrackingRange(10)
                    .build("citizen"));

    public static void init() {
        FabricDefaultAttributeRegistry.register(CITIZEN, Villager.createAttributes());
    }

    private ModEntities() {}
}
