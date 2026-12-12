package aotgates;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Moves the nearest district gate (a connected group of GatePanelBlocks) up or down,
 * one block every STEP_TICKS ticks, until it is blocked (shaft ceiling / floor).
 */
public class ControlPanelBlockEntity extends BlockEntity {
    private static final int STEP_TICKS = 4;
    private static final int SEARCH_XZ = 40;
    private static final int SEARCH_Y = 24;
    private static final int MAX_GATE_BLOCKS = 4096;

    private int moveDir = 0; // 1 = up (open), -1 = down (close), 0 = idle
    private int cooldown = 0;
    private BlockPos anchor = null; // any block of the gate, kept up to date while it moves

    public ControlPanelBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.CONTROL_PANEL_BE, pos, state);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("MoveDir", moveDir);
        if (anchor != null) {
            tag.putLong("Anchor", anchor.asLong());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        moveDir = tag.getInt("MoveDir");
        anchor = tag.contains("Anchor") ? BlockPos.of(tag.getLong("Anchor")) : null;
    }

    /** Right-click: reverse if moving, otherwise close if the gate is raised / open if it is down. */
    public void toggle(Level level, BlockPos pos, Player player) {
        int dir;
        if (moveDir != 0) {
            dir = -moveDir;
        } else {
            dir = canMoveDown(level, pos) ? -1 : 1;
        }
        command(level, pos, dir, player);
    }

    /** True if the gate is raised (something free under its lowest blocks). Works the same from any panel. */
    private boolean canMoveDown(Level level, BlockPos origin) {
        if (!locateGate(level, origin)) {
            return false;
        }
        List<BlockPos> gate = collect(level);
        Set<BlockPos> members = new HashSet<>(gate);
        for (BlockPos p : gate) {
            BlockPos below = p.below();
            if (members.contains(below)) {
                continue;
            }
            if (!level.getBlockState(below).canBeReplaced()) {
                return false;
            }
        }
        return true;
    }

    public void command(Level level, BlockPos pos, int dir, Player player) {
        if (!locateGate(level, pos)) {
            if (player != null) {
                player.displayClientMessage(Component.translatable("message.aotgates.no_gate"), true);
            }
            return;
        }
        stopOtherPanels(level, pos);
        moveDir = dir;
        cooldown = 0;
        if (dir > 0) {
            setAllLit(level, pos, true);
        }
        level.playSound(null, anchor, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1.0f, 0.5f);
        if (player != null) {
            player.displayClientMessage(Component.translatable(dir > 0 ? "message.aotgates.opening" : "message.aotgates.closing"), true);
        }
        setChanged();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ControlPanelBlockEntity be) {
        if (be.moveDir == 0) {
            return;
        }
        if (--be.cooldown > 0) {
            return;
        }
        be.cooldown = STEP_TICKS;
        be.step(level, pos);
    }

    private void step(Level level, BlockPos pos) {
        if (!locateGate(level, pos)) {
            finish(level, pos);
            return;
        }
        Direction dir = moveDir > 0 ? Direction.UP : Direction.DOWN;
        List<BlockPos> gate = collect(level);
        Set<BlockPos> members = new HashSet<>(gate);

        for (BlockPos p : gate) {
            BlockPos target = p.relative(dir);
            if (members.contains(target)) {
                continue;
            }
            if (!level.hasChunkAt(target) || !level.getBlockState(target).canBeReplaced()) {
                finish(level, pos); // reached the end of travel
                return;
            }
            if (dir == Direction.DOWN && !level.getEntitiesOfClass(LivingEntity.class, new AABB(target)).isEmpty()) {
                return; // someone is standing under the gate: wait
            }
        }

        Map<BlockPos, BlockState> states = new HashMap<>();
        for (BlockPos p : gate) {
            states.put(p, level.getBlockState(p));
        }
        for (BlockPos p : gate) {
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 18);
        }
        for (BlockPos p : gate) {
            level.setBlock(p.relative(dir), states.get(p), 18);
        }
        anchor = anchor.relative(dir);
        level.playSound(null, anchor, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1.0f, 0.5f);
        setChanged();
    }

    private void finish(Level level, BlockPos pos) {
        int dir = moveDir;
        moveDir = 0;
        if (dir < 0) {
            setAllLit(level, pos, false);
        }
        BlockPos at = anchor != null ? anchor : pos;
        level.playSound(null, at, dir < 0 ? SoundEvents.ANVIL_LAND : SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1.0f, 0.6f);
        setChanged();
    }

    /** Calls the action for every control panel within the search area (this one included). */
    private void forEachPanel(Level level, BlockPos origin, Consumer<BlockPos> action) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int dx = -SEARCH_XZ; dx <= SEARCH_XZ; dx++) {
            for (int dy = -SEARCH_Y; dy <= SEARCH_Y; dy++) {
                for (int dz = -SEARCH_XZ; dz <= SEARCH_XZ; dz++) {
                    cursor.set(origin.getX() + dx, origin.getY() + dy, origin.getZ() + dz);
                    if (level.hasChunkAt(cursor) && level.getBlockState(cursor).getBlock() instanceof ControlPanelBlock) {
                        action.accept(cursor.immutable());
                    }
                }
            }
        }
    }

    /** Two panels (e.g. in neighbouring rooms) must never drive the same gate at once. */
    private void stopOtherPanels(Level level, BlockPos self) {
        forEachPanel(level, self, p -> {
            if (!p.equals(self) && level.getBlockEntity(p) instanceof ControlPanelBlockEntity other) {
                other.moveDir = 0;
                other.setChanged();
            }
        });
    }

    /** Keeps the status lamp of every panel in sync. */
    private void setAllLit(Level level, BlockPos self, boolean lit) {
        forEachPanel(level, self, p -> {
            BlockState st = level.getBlockState(p);
            if (st.getValue(ControlPanelBlock.LIT) != lit) {
                level.setBlock(p, st.setValue(ControlPanelBlock.LIT, lit), 3);
            }
        });
    }

    /** Finds (and remembers) a block of the nearest gate. */
    private boolean locateGate(Level level, BlockPos origin) {
        if (anchor != null && level.hasChunkAt(anchor) && level.getBlockState(anchor).getBlock() instanceof GatePanelBlock) {
            return true;
        }
        anchor = null;
        double best = Double.MAX_VALUE;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int dx = -SEARCH_XZ; dx <= SEARCH_XZ; dx++) {
            for (int dy = -SEARCH_Y; dy <= SEARCH_Y; dy++) {
                for (int dz = -SEARCH_XZ; dz <= SEARCH_XZ; dz++) {
                    cursor.set(origin.getX() + dx, origin.getY() + dy, origin.getZ() + dz);
                    if (!level.hasChunkAt(cursor)) {
                        continue;
                    }
                    if (level.getBlockState(cursor).getBlock() instanceof GatePanelBlock) {
                        double d = dx * dx + dy * dy + dz * dz;
                        if (d < best) {
                            best = d;
                            anchor = cursor.immutable();
                        }
                    }
                }
            }
        }
        return anchor != null;
    }

    /** Flood-fills all connected gate blocks starting at the anchor. */
    private List<BlockPos> collect(Level level) {
        List<BlockPos> out = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        Deque<BlockPos> queue = new ArrayDeque<>();
        queue.add(anchor);
        seen.add(anchor);
        while (!queue.isEmpty() && out.size() < MAX_GATE_BLOCKS) {
            BlockPos p = queue.poll();
            out.add(p);
            for (Direction d : Direction.values()) {
                BlockPos n = p.relative(d);
                if (seen.add(n) && level.hasChunkAt(n) && level.getBlockState(n).getBlock() instanceof GatePanelBlock) {
                    queue.add(n);
                }
            }
        }
        return out;
    }
}
