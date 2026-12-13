package aotgates;

import net.fabricmc.api.ModInitializer;

public class AotGates implements ModInitializer {
    public static final String MOD_ID = "aotgates";

    @Override
    public void onInitialize() {
        ModBlocks.init();
        ModEntities.init();
        aotgates.citizen.CitizenReplacer.init();
    }
}
