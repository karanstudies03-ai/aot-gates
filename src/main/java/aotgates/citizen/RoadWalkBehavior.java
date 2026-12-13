package aotgates.citizen;

import com.google.common.collect.ImmutableMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.Villager;

/**
 * Daytime free time: walk along the roads. Added to the villager brain's IDLE activity, so it only runs
 * in the daytime (at night the REST activity takes over and the citizen goes to bed, as for any villager).
 * Walking itself is done by the vanilla MoveToTargetSink; we only choose where to go.
 */
public class RoadWalkBehavior extends Behavior<Villager> {
    private static final int MAX_WALK_TICKS = 20 * 60;
    private static final float WALK_SPEED = 0.5f;

    public RoadWalkBehavior() {
        super(ImmutableMap.of(MemoryModuleType.WALK_TARGET, MemoryStatus.VALUE_ABSENT), MAX_WALK_TICKS);
    }

    @Override
    protected boolean checkExtraStartConditions(ServerLevel level, Villager villager) {
        if (!(villager instanceof CitizenEntity citizen)) {
            return false;
        }
        return !villager.isBaby() && !villager.isTrading() && !villager.isSleeping()
                && villager.onGround() && level.getGameTime() >= citizen.nextRoadMoveTime;
    }

    @Override
    protected void start(ServerLevel level, Villager villager, long gameTime) {
        CitizenEntity citizen = (CitizenEntity) villager;
        BlockPos target = RoadPlanner.chooseDestination(level, citizen);
        if (target != null) {
            villager.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(target, WALK_SPEED, 1));
        }
    }

    @Override
    protected boolean canStillUse(ServerLevel level, Villager villager, long gameTime) {
        return villager.getBrain().hasMemoryValue(MemoryModuleType.WALK_TARGET) && !villager.isTrading();
    }

    @Override
    protected void stop(ServerLevel level, Villager villager, long gameTime) {
        villager.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        if (villager instanceof CitizenEntity citizen) {
            // pause 2 to 10 seconds, then decide again
            citizen.nextRoadMoveTime = gameTime + 40 + level.getRandom().nextInt(160);
        }
    }
}
