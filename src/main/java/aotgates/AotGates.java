package aotgates;

import net.fabricmc.api.ModInitializer;

public class AotGates implements ModInitializer {
    public static final String MOD_ID = "aotgates";

    @Override
    public void onInitialize() {
        ModBlocks.init();
        ModEntities.init();
        aotgates.citizen.CitizenReplacer.init();
        aotgates.market.MarketManager.init();
        net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register(aotgates.citizen.RoadCommand::register);
    }
}
