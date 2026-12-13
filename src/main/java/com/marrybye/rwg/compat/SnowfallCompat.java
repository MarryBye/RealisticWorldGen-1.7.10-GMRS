package com.marrybye.rwg.compat;

import java.lang.reflect.Method;

import net.minecraft.world.World;

import rwg.config.ConfigRWG;

/**
 * Soft Snowfall bridge. When Snowfall's absolute winter is active it already covers every column, freezes water and
 * quenches lava during chunk generation. Running the old RWG snow pass on top of it would add a second, differently
 * seeded layer, so the RWG pass is skipped in that case.
 */
public final class SnowfallCompat {

    private static boolean initialized;
    private static Method isAbsoluteWinter;

    private SnowfallCompat() {}

    public static boolean isAbsoluteWinter(World world) {
        if (!ConfigRWG.snowfallCompat) {
            return false;
        }
        if (!initialized) {
            initialized = true;
            try {
                Class<?> support = Class.forName("com.marrybye.snowfall.common.world.SnowSupport");
                isAbsoluteWinter = support.getMethod("isAbsoluteWinter", World.class);
            } catch (Throwable ignored) {
                isAbsoluteWinter = null;
            }
        }
        if (isAbsoluteWinter == null) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(isAbsoluteWinter.invoke(null, world));
        } catch (Throwable ignored) {
            return false;
        }
    }
}
