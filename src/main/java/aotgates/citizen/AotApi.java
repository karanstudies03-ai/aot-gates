package aotgates.citizen;

import java.lang.reflect.Method;

/** Reads village positions from Danny's AoT by reflection (no compile-time dependency on the mod). */
public final class AotApi {
    private static boolean initialised = false;
    private static Method nearestVillageCenter;
    private static int villageRadius = 60;

    private static synchronized void init() {
        if (initialised) {
            return;
        }
        initialised = true;
        try {
            Class<?> gen = Class.forName("daot.world.ParadisChunkGenerator", true, AotApi.class.getClassLoader());
            nearestVillageCenter = gen.getMethod("getNearestVillageCenterStatic", int.class, int.class);
            try {
                villageRadius = (Integer) gen.getMethod("getVillageRadius").invoke(null);
            } catch (Exception ignored) {
                // keep default
            }
        } catch (Throwable t) {
            System.err.println("[aotgates] could not link to Danny's AoT village data: " + t);
        }
    }

    /** @return {x, z} of the village centre nearest to the position, or null. */
    public static int[] villageCenter(int x, int z) {
        init();
        if (nearestVillageCenter == null) {
            return null;
        }
        try {
            Object result = nearestVillageCenter.invoke(null, x, z);
            if (result instanceof int[] a && a.length >= 2) {
                return a;
            }
        } catch (Throwable ignored) {
            // fall through
        }
        return null;
    }

    public static int villageRadius() {
        init();
        return villageRadius;
    }

    private AotApi() {}
}
