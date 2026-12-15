package aotgates.market;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Builds a market square (17x17 paved plaza, a bell in the middle, four stalls with food job blocks and
 * lamp posts) on flat ground near a village centre. The bell is the villagers' meeting point and the stall
 * blocks (composter / smoker / barrel) are job sites, so the normal villager AI fills the stalls with
 * sellers and gathers everyone at the bell in the afternoon.
 */
public final class MarketBuilder {
    public enum Result { BUILT, NO_SITE, NOT_LOADED }

    private static final int HALF = 8;
    private static final int SEARCH_RADIUS = 40;
    private static final int STEP = 3;

    public static Result tryBuild(ServerLevel level, int vx, int vz, MarketData data) {
        List<int[]> offsets = new ArrayList<>();
        for (int dx = -SEARCH_RADIUS; dx <= SEARCH_RADIUS; dx += STEP) {
            for (int dz = -SEARCH_RADIUS; dz <= SEARCH_RADIUS; dz += STEP) {
                offsets.add(new int[] {dx, dz});
            }
        }
        offsets.sort((a, b) -> Integer.compare(a[0] * a[0] + a[1] * a[1], b[0] * b[0] + b[1] * b[1]));

        boolean anyLoaded = false;
        for (int[] o : offsets) {
            int cx = vx + o[0];
            int cz = vz + o[1];
            if (!footprintLoaded(level, cx, cz)) {
                continue;
            }
            anyLoaded = true;
            int ground = flatGround(level, cx, cz);
            if (ground == Integer.MIN_VALUE) {
                continue;
            }
            build(level, cx, ground, cz);
            data.addMarket(new BlockPos(cx, ground + 1, cz));
            return Result.BUILT;
        }
        return anyLoaded ? Result.NO_SITE : Result.NOT_LOADED;
    }

    private static boolean footprintLoaded(ServerLevel level, int cx, int cz) {
        int r = HALF + 1;
        return level.hasChunkAt(new BlockPos(cx - r, 64, cz - r)) && level.hasChunkAt(new BlockPos(cx + r, 64, cz - r))
                && level.hasChunkAt(new BlockPos(cx - r, 64, cz + r)) && level.hasChunkAt(new BlockPos(cx + r, 64, cz + r))
                && level.hasChunkAt(new BlockPos(cx, 64, cz));
    }

    /** y of the block to pave if the 17x17 area is flat, free of buildings, trees and water; else MIN_VALUE. */
    private static int flatGround(ServerLevel level, int cx, int cz) {
        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -HALF; dx <= HALF; dx++) {
            for (int dz = -HALF; dz <= HALF; dz++) {
                int x = cx + dx;
                int z = cz + dz;
                int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                p.set(x, h - 1, z);
                BlockState s = level.getBlockState(p);
                if (!s.getFluidState().isEmpty() || s.isAir()
                        || s.is(BlockTags.LOGS) || s.is(BlockTags.LEAVES) || s.is(BlockTags.PLANKS)
                        || s.is(BlockTags.SLABS) || s.is(BlockTags.STAIRS) || s.is(BlockTags.WOOL) || s.is(BlockTags.ICE)) {
                    return Integer.MIN_VALUE;
                }
                min = Math.min(min, h);
                max = Math.max(max, h);
                if (max - min > 2) {
                    return Integer.MIN_VALUE;
                }
            }
        }
        return max - 1;
    }

    private static void set(ServerLevel level, int x, int y, int z, BlockState state) {
        level.setBlock(new BlockPos(x, y, z), state, 3);
    }

    private static void build(ServerLevel level, int cx, int g, int cz) {
        BlockState air = Blocks.AIR.defaultBlockState();
        // ---- ground: pave, fill holes below, clear everything above ----
        for (int dx = -HALF; dx <= HALF; dx++) {
            for (int dz = -HALF; dz <= HALF; dz++) {
                int x = cx + dx;
                int z = cz + dz;
                for (int y = g - 1; y >= g - 3; y--) {
                    BlockPos below = new BlockPos(x, y, z);
                    BlockState s = level.getBlockState(below);
                    if (s.isAir() || s.canBeReplaced()) {
                        level.setBlock(below, Blocks.DIRT.defaultBlockState(), 2);
                    } else {
                        break;
                    }
                }
                for (int y = g + 1; y <= g + 7; y++) {
                    BlockPos above = new BlockPos(x, y, z);
                    if (!level.getBlockState(above).isAir()) {
                        level.setBlock(above, air, 2);
                    }
                }
                boolean border = Math.abs(dx) == HALF || Math.abs(dz) == HALF;
                BlockState pave = border ? Blocks.STONE_BRICKS.defaultBlockState()
                        : (((dx + dz) & 1) == 0 ? Blocks.COBBLESTONE.defaultBlockState() : Blocks.ANDESITE.defaultBlockState());
                set(level, x, g, z, pave);
            }
        }

        // ---- bell in the middle (villagers' meeting point) ----
        set(level, cx, g + 1, cz, Blocks.BELL.defaultBlockState());

        // ---- lamp posts in the corners ----
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                int x = cx + sx * (HALF - 1);
                int z = cz + sz * (HALF - 1);
                set(level, x, g + 1, z, Blocks.COBBLESTONE_WALL.defaultBlockState());
                set(level, x, g + 2, z, Blocks.COBBLESTONE_WALL.defaultBlockState());
                set(level, x, g + 3, z, Blocks.LANTERN.defaultBlockState());
            }
        }

        // ---- four stalls: composter (farmer), smoker (butcher), barrel (fisherman), composter ----
        stall(level, cx - 5, g, cz - 5, +1, Blocks.COMPOSTER.defaultBlockState(), 0);
        stall(level, cx + 5, g, cz - 5, +1, Blocks.SMOKER.defaultBlockState().setValue(net.minecraft.world.level.block.AbstractFurnaceBlock.FACING, Direction.SOUTH), 1);
        stall(level, cx - 5, g, cz + 5, -1, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP), 2);
        stall(level, cx + 5, g, cz + 5, -1, Blocks.COMPOSTER.defaultBlockState(), 3);
    }

    /** frontDir: +1 if the customers (market centre) are towards +z of the stall, -1 if towards -z. */
    private static void stall(ServerLevel level, int bx, int g, int bz, int frontDir, BlockState job, int variant) {
        int front = bz + frontDir;
        int back = bz - frontDir;
        BlockState fence = Blocks.SPRUCE_FENCE.defaultBlockState();
        // posts
        for (int px : new int[] {bx - 2, bx + 2}) {
            for (int pz : new int[] {front, back}) {
                for (int y = g + 1; y <= g + 3; y++) {
                    set(level, px, y, pz, fence);
                }
            }
        }
        // striped roof
        for (int x = bx - 2; x <= bx + 2; x++) {
            Block wool = (((x - bx) & 1) == 0) ? Blocks.RED_WOOL : Blocks.WHITE_WOOL;
            for (int z = Math.min(front, back); z <= Math.max(front, back); z++) {
                set(level, x, g + 4, z, wool.defaultBlockState());
            }
        }
        // counter with the job block in the middle (the seller works here)
        BlockState slab = Blocks.SPRUCE_SLAB.defaultBlockState();
        set(level, bx - 1, g + 1, front, slab);
        set(level, bx, g + 1, front, job);
        set(level, bx + 1, g + 1, front, slab);
        // goods on the counter
        Block[] goods = {Blocks.PUMPKIN, Blocks.MELON, Blocks.HAY_BLOCK, Blocks.PUMPKIN};
        set(level, bx - 1, g + 2, front, goods[variant % goods.length].defaultBlockState());
        set(level, bx + 1, g + 2, front, goods[(variant + 1) % goods.length].defaultBlockState());
        // lantern over the seller
        set(level, bx, g + 3, bz, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }

    private MarketBuilder() {}
}
