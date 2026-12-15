package aotgates.citizen;

import aotgates.market.MarketManager;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The citizen's "decision": at each stop it looks left, straight, right (and rarely back),
 * prefers the directions where the road continues, and picks one by weighted chance.
 * If it is not standing on a road it first walks to the nearest road.
 */
public final class RoadPlanner {
    /** Citizens never pick a target farther than this from their anchor (their bed, or where they first stood). */
    public static final int LEASH = 80;
    private static final int LEASH_SQ = LEASH * LEASH;
    private static final int[] DY = {0, -1, 1, -2, 2, -3, 3, -4};

    /** @return a block to walk to, or null if nothing suitable (the citizen then turns around and waits). */
    public static BlockPos chooseDestination(ServerLevel level, CitizenEntity c) {
        BlockPos here = c.blockPosition();
        BlockPos anchor = c.getAnchor();
        RandomSource rnd = c.getRandom();

        BlockPos feetHere = standableNear(level, here);
        boolean onRoad = feetHere != null && isRoad(level, feetHere);

        // the market draws people: now and then a shopping trip, and walks drift towards it
        BlockPos market = MarketManager.nearestMarket(level, here, 110);
        if (market != null && horizontal(here, market) > 10 && rnd.nextFloat() < 0.3f) {
            BlockPos spot = standableNear(level, market.offset(rnd.nextInt(11) - 5, 0, rnd.nextInt(11) - 5));
            if (spot != null && spot.distSqr(anchor) <= LEASH_SQ && reachable(c, spot)) {
                c.setHeading(directionToward(here, spot, c.getHeading()));
                return spot;
            }
        }
        if (!onRoad) {
            BlockPos road = findNearestRoad(level, here, 20);
            if (road != null && road.distSqr(anchor) <= LEASH_SQ && reachable(c, road)) {
                c.setHeading(directionToward(here, road, c.getHeading()));
                return road;
            }
        }

        Direction heading = c.getHeading();
        Direction[] dirs = {heading, heading.getClockWise(), heading.getCounterClockWise(), heading.getOpposite()};
        double[] base = {3.0, 1.5, 1.5, 0.4}; // straight, right, left, back
        List<BlockPos> targets = new ArrayList<>();
        List<Direction> chosenDirs = new ArrayList<>();
        List<Double> weights = new ArrayList<>();
        double total = 0;
        for (int i = 0; i < dirs.length; i++) {
            int dist = 6 + rnd.nextInt(9);
            BlockPos target = standableNear(level, here.relative(dirs[i], dist));
            if (target == null || target.distSqr(anchor) > LEASH_SQ) {
                continue;
            }
            double road = roadFraction(level, here, dirs[i], dist);
            double w = base[i] * (0.3 + 3.0 * road);
            if (onRoad && road < 0.4) {
                w *= 0.1; // on a road: stay on roads
            }
            if (market != null) {
                double d0 = horizontal(here, market);
                double d1 = horizontal(target, market);
                if (d0 > 14) {
                    double gain = (d0 - d1) / Math.max(1, dist);              // -1 .. 1
                    w *= Math.max(0.1, 1.0 + 1.2 * gain);                      // far away: drift towards the market
                } else if (d1 > 16) {
                    w *= 0.35;                                                 // at the market: stay around it
                }
            }
            if (!reachable(c, target)) {
                continue;
            }
            targets.add(target);
            chosenDirs.add(dirs[i]);
            weights.add(w);
            total += w;
        }
        if (targets.isEmpty()) {
            c.setHeading(heading.getOpposite());
            return null;
        }
        double pick = rnd.nextDouble() * total;
        for (int i = 0; i < targets.size(); i++) {
            pick -= weights.get(i);
            if (pick <= 0 || i == targets.size() - 1) {
                c.setHeading(chosenDirs.get(i));
                return targets.get(i);
            }
        }
        return null;
    }

    private static double horizontal(BlockPos a, BlockPos b) {
        double dx = a.getX() - b.getX();
        double dz = a.getZ() - b.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    private static boolean reachable(CitizenEntity c, BlockPos target) {
        Path path = c.getNavigation().createPath(target, 2);
        return path != null && path.canReach();
    }

    /** Fraction (0..1) of the blocks along a straight line that are road. */
    private static double roadFraction(ServerLevel level, BlockPos from, Direction dir, int dist) {
        int roads = 0;
        int samples = 0;
        for (int k = 1; k <= dist; k++) {
            samples++;
            BlockPos feet = standableNear(level, from.relative(dir, k));
            if (feet != null && isRoad(level, feet)) {
                roads++;
            }
        }
        return samples == 0 ? 0 : (double) roads / samples;
    }

    private static BlockPos findNearestRoad(ServerLevel level, BlockPos from, int maxRadius) {
        for (int r = 1; r <= maxRadius; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.abs(dx) != r && Math.abs(dz) != r) {
                        continue; // only the ring at distance r
                    }
                    BlockPos feet = standableNear(level, from.offset(dx, 0, dz));
                    if (feet != null && isRoad(level, feet)) {
                        return feet;
                    }
                }
            }
        }
        return null;
    }

    private static Direction directionToward(BlockPos from, BlockPos to, Direction fallback) {
        int dx = to.getX() - from.getX();
        int dz = to.getZ() - from.getZ();
        if (dx == 0 && dz == 0) {
            return fallback;
        }
        return Math.abs(dx) >= Math.abs(dz)
                ? (dx > 0 ? Direction.EAST : Direction.WEST)
                : (dz > 0 ? Direction.SOUTH : Direction.NORTH);
    }

    private static boolean isRoad(ServerLevel level, BlockPos feet) {
        return RoadConfig.isRoad(level.getBlockState(feet.below()));
    }

    /** A free spot to stand in the column of pos (within a few blocks of its height), or null. */
    private static BlockPos standableNear(ServerLevel level, BlockPos pos) {
        for (int dy : DY) {
            BlockPos feet = pos.offset(0, dy, 0);
            if (!level.hasChunkAt(feet)) {
                return null;
            }
            if (isStandable(level, feet)) {
                return feet;
            }
        }
        return null;
    }

    private static boolean isStandable(ServerLevel level, BlockPos feet) {
        BlockPos below = feet.below();
        BlockState ground = level.getBlockState(below);
        VoxelShape groundShape = ground.getCollisionShape(level, below);
        if (groundShape.isEmpty() || groundShape.max(Direction.Axis.Y) > 1.0
                || !ground.getFluidState().isEmpty()
                || ground.is(BlockTags.LEAVES) || ground.is(Blocks.MAGMA_BLOCK) || ground.is(Blocks.CACTUS)) {
            return false;
        }
        BlockState body = level.getBlockState(feet);
        BlockState head = level.getBlockState(feet.above());
        return body.getCollisionShape(level, feet).isEmpty() && head.getCollisionShape(level, feet.above()).isEmpty()
                && body.getFluidState().isEmpty() && !body.is(BlockTags.FIRE);
    }

    private RoadPlanner() {}
}
