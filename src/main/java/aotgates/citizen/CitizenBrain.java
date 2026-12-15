package aotgates.citizen;

import com.google.common.collect.ImmutableList;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.schedule.Activity;

public final class CitizenBrain {
    /** Adds the citizen behaviours on top of the vanilla villager brain. */
    public static void addBehaviors(Brain<Villager> brain) {
        brain.addActivity(Activity.IDLE, 0, ImmutableList.of(new ChatBehavior(), new RoadWalkBehavior()));
    }

    private CitizenBrain() {}
}
