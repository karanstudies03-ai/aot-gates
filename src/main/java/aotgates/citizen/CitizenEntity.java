package aotgates.citizen;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.Level;

/**
 * Stage 1: identical to a villager in behaviour (beds, trading, titan powers from Danny's AoT),
 * but registered as its own type so the client can draw it with the player model and a skin.
 * Later stages add the day/night routine, road walking and market behaviour here.
 */
public class CitizenEntity extends Villager {
    public CitizenEntity(EntityType<? extends Villager> type, Level level) {
        super(type, level);
    }
}
