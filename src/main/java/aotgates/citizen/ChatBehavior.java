package aotgates.citizen;

import com.google.common.collect.ImmutableMap;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.npc.Villager;

/**
 * Daytime chatting. A citizen that has nothing to do sometimes walks up to a neighbour (or to a small group that
 * is already talking, up to 4 people), turns to face them and talks for 10-30 seconds: arm gestures and
 * villager murmurs. The neighbour is invited, so it stops and joins (guest role).
 */
public class ChatBehavior extends Behavior<Villager> {
    private static final double SEARCH_RADIUS = 9.0;
    private static final int MAX_GROUP = 4;
    private CitizenEntity candidate;

    public ChatBehavior() {
        super(ImmutableMap.of(MemoryModuleType.WALK_TARGET, MemoryStatus.VALUE_ABSENT), 20 * 40);
    }

    private static boolean free(CitizenEntity c) {
        return !c.isBaby() && !c.isSleeping() && !c.isTrading() && c.isAlive();
    }

    @Override
    protected boolean checkExtraStartConditions(ServerLevel level, Villager villager) {
        candidate = null;
        if (!(villager instanceof CitizenEntity c) || !free(c) || !CitizenEntity.isDaytime(level)) {
            return false;
        }
        long now = level.getGameTime();
        if (c.chatUntil > now && c.chatTarget != null) {
            return true; // invited by a neighbour
        }
        if (now < c.nextChatTime || level.getRandom().nextInt(60) != 0) {
            return false; // not every tick
        }
        candidate = findPartner(level, c, now);
        if (candidate == null) {
            c.nextChatTime = now + 100;
            return false;
        }
        return true;
    }

    private static CitizenEntity findPartner(ServerLevel level, CitizenEntity self, long now) {
        List<CitizenEntity> near = level.getEntitiesOfClass(CitizenEntity.class,
                self.getBoundingBox().inflate(SEARCH_RADIUS, 3, SEARCH_RADIUS), e -> e != self && free(e));
        CitizenEntity best = null;
        double bestDist = Double.MAX_VALUE;
        for (CitizenEntity other : near) {
            if (other.chatUntil > now) {
                int size = 0;
                for (CitizenEntity o : near) {
                    if (o.chatUntil > now && o.distanceToSqr(other) < 16) {
                        size++;
                    }
                }
                if (size >= MAX_GROUP) {
                    continue; // group is full
                }
            }
            double d = self.distanceToSqr(other);
            if (d < bestDist) {
                bestDist = d;
                best = other;
            }
        }
        return best;
    }

    @Override
    protected void start(ServerLevel level, Villager villager, long gameTime) {
        CitizenEntity c = (CitizenEntity) villager;
        if (c.chatUntil > gameTime && c.chatTarget != null) {
            return; // guest: already set up by the one who invited us
        }
        CitizenEntity other = candidate;
        if (other == null) {
            return;
        }
        long until = other.chatUntil > gameTime ? other.chatUntil : gameTime + 200 + level.getRandom().nextInt(400);
        c.chatTarget = other;
        c.chatUntil = until;
        c.nextRoadMoveTime = until;
        if (other.chatUntil <= gameTime) {            // a fresh pair: the neighbour is invited
            other.chatTarget = c;
            other.chatUntil = until;
            other.nextRoadMoveTime = until;
            other.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
            other.getNavigation().stop();
        }
    }

    @Override
    protected boolean canStillUse(ServerLevel level, Villager villager, long gameTime) {
        CitizenEntity c = (CitizenEntity) villager;
        CitizenEntity other = c.chatTarget;
        return other != null && other.isAlive() && c.chatUntil > gameTime && CitizenEntity.isDaytime(level)
                && !villager.isTrading() && villager.distanceToSqr(other) < 20 * 20;
    }

    @Override
    protected void tick(ServerLevel level, Villager villager, long gameTime) {
        CitizenEntity c = (CitizenEntity) villager;
        CitizenEntity other = c.chatTarget;
        if (other == null) {
            return;
        }
        var brain = villager.getBrain();
        if (villager.distanceToSqr(other) > 2.5 * 2.5) {
            if (!brain.hasMemoryValue(MemoryModuleType.WALK_TARGET)) {
                brain.setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(new EntityTracker(other, false), 0.5f, 2));
            }
        } else {
            brain.eraseMemory(MemoryModuleType.WALK_TARGET);
            villager.getNavigation().stop();
        }
        brain.setMemory(MemoryModuleType.LOOK_TARGET, new EntityTracker(other, true));
        if (gameTime % 80 == (villager.getId() & 63)) {       // a gesture and a murmur now and then
            villager.swing(InteractionHand.MAIN_HAND);
            if (level.getRandom().nextBoolean()) {
                villager.playAmbientSound();
            }
        }
    }

    @Override
    protected void stop(ServerLevel level, Villager villager, long gameTime) {
        CitizenEntity c = (CitizenEntity) villager;
        villager.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        c.chatTarget = null;
        c.nextChatTime = gameTime + 400 + level.getRandom().nextInt(600); // 20-50 s before the next chat
        candidate = null;
    }
}
