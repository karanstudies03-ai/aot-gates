package aotgates.citizen;

import com.mojang.serialization.Dynamic;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.Level;

/**
 * A villager (beds, trading, titan powers from Danny's AoT all keep working) that is drawn as a player and
 * has its own daytime routine: walk the roads (choosing left / straight / right at every stop), chat in groups,
 * and visit the market. Villagers with a job site (the market stalls) work there as usual.
 * Night: the vanilla REST activity sends it to its bed.
 */
public class CitizenEntity extends Villager {
    /** Game time before which the citizen will not start a new walk (short pause between walks). */
    public long nextRoadMoveTime = 0;
    /** Chatting: until when, with whom, and when the next chat may start. */
    public long chatUntil = 0;
    public long nextChatTime = 0;
    public CitizenEntity chatTarget;
    private Direction heading;
    private BlockPos anchor;

    public CitizenEntity(EntityType<? extends Villager> type, Level level) {
        super(type, level);
        this.heading = Direction.Plane.HORIZONTAL.getRandomDirection(this.random);
    }

    @Override
    protected Brain<?> makeBrain(Dynamic<?> dynamic) {
        Brain<?> brain = super.makeBrain(dynamic);
        @SuppressWarnings("unchecked")
        Brain<Villager> villagerBrain = (Brain<Villager>) brain;
        CitizenBrain.addBehaviors(villagerBrain);
        return brain;
    }

    /** Vanilla rebuilds the brain when the profession changes; keep our behaviours. */
    @Override
    public void refreshBrain(ServerLevel level) {
        super.refreshBrain(level);
        CitizenBrain.addBehaviors(this.getBrain());
    }

    /** Vanilla villagers go to bed at 12000, so "day" for the daily routine is the first half of the cycle. */
    public static boolean isDaytime(Level level) {
        return level.getDayTime() % 24000L < 12000L;
    }

    public Direction getHeading() {
        return heading == null ? Direction.NORTH : heading;
    }

    public void setHeading(Direction heading) {
        this.heading = heading;
    }

    /** Centre of this citizen's area: its bed if it has one, otherwise where it first stood. */
    public BlockPos getAnchor() {
        if (anchor == null) {
            Optional<GlobalPos> home = this.getBrain().getMemory(MemoryModuleType.HOME);
            anchor = home.map(GlobalPos::pos).orElse(this.blockPosition());
        }
        return anchor;
    }
}
