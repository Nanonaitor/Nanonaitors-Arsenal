package com.nanonaitor.arsenal.config;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraftforge.common.ForgeConfigSpec;

/**
 * Combat settings the client must agree on with the server (reach, charge time,
 * enchantment switches and caps, the scimitar counter). The server sends its
 * values when a player joins and whenever the config reloads; while connected,
 * the client uses them instead of its own file, so players no longer have to
 * copy the server's config to see and predict attacks correctly.
 */
public final class SyncedConfig {
    /** Server values received over the network; null while not connected to one. */
    private static volatile Map<String, Double> overrides;

    /** Every synced value, read from this side's own config file. */
    public static Map<String, Double> snapshot() {
        Map<String, Double> values = new LinkedHashMap<>();
        values.put("flailReach", ArsenalConfig.FLAIL_REACH.get());
        values.put("ballWindupReach", ArsenalConfig.BALL_WINDUP_REACH.get());
        values.put("ballThrowReach", ArsenalConfig.BALL_THROW_REACH.get());
        values.put("morningStarSeconds", ArsenalConfig.MORNING_STAR_CHARGE_SECONDS.get());
        values.put("morningStarAimedSmash", ArsenalConfig.MORNING_STAR_AIMED_SMASH.get() ? 1.0D : 0.0D);
        values.put("longChainMax", (double)ArsenalConfig.LONG_CHAIN_MAX_LEVEL.get());
        values.put("rotationForceMax", (double)ArsenalConfig.ROTATION_FORCE_MAX_LEVEL.get());
        values.put("counterMultiplier", ArsenalConfig.SCIMITAR_COUNTER_MULTIPLIER.get());
        values.put("counterSeconds", (double)ArsenalConfig.SCIMITAR_COUNTER_SECONDS.get());
        values.put("shieldEnchantments", ArsenalConfig.SHIELD_ENCHANTMENTS.get() ? 1.0D : 0.0D);
        values.put("ballSpinBlocks", ArsenalConfig.BALL_SPIN_BLOCKS.get() ? 1.0D : 0.0D);
        values.put("ramBreakBlocks", ArsenalConfig.RAM_BREAK_BLOCKS.get() ? 1.0D : 0.0D);
        ArsenalConfig.DAMAGE.forEach((id, value) -> values.put("damage." + id, value.get()));
        ArsenalConfig.SPEED.forEach((id, value) -> values.put("speed." + id, value.get()));
        values.put("enchantments", ArsenalConfig.ENABLE_CUSTOM_ENCHANTMENTS.get() ? 1.0D : 0.0D);
        ArsenalConfig.ENCHANTMENTS.forEach((id, value) -> values.put("enchantment." + id, value.get() ? 1.0D : 0.0D));
        return values;
    }

    /** Client: the connected server's values (null clears them on disconnect). */
    public static void receive(Map<String, Double> values) {
        overrides = values == null ? null : Map.copyOf(values);
    }

    public static boolean active() {
        return overrides != null;
    }

    private static double value(String key, double local) {
        Map<String, Double> map = overrides;
        Double synced = map == null ? null : map.get(key);
        return synced == null ? local : synced;
    }

    public static double get(String key, ForgeConfigSpec.DoubleValue local) { return value(key, local.get()); }

    public static int get(String key, ForgeConfigSpec.IntValue local) { return (int)Math.round(value(key, local.get())); }

    public static boolean get(String key, ForgeConfigSpec.BooleanValue local) { return value(key, local.get() ? 1.0D : 0.0D) >= 0.5D; }

    /** A weapon's damage multiplier (1 while the config has not loaded yet). */
    public static double damageMultiplier(String weapon) { return multiplier("damage.", weapon, ArsenalConfig.DAMAGE); }

    /** A weapon's attack speed multiplier (1 while the config has not loaded yet). */
    public static double speedMultiplier(String weapon) { return multiplier("speed.", weapon, ArsenalConfig.SPEED); }

    private static double multiplier(String key, String weapon, Map<String, ForgeConfigSpec.DoubleValue> values) {
        ForgeConfigSpec.DoubleValue local = values.get(weapon.equals("linked_claws") ? "claws" : weapon);
        return local == null || !ArsenalConfig.SPEC.isLoaded() ? 1.0D : get(key + weapon.replace("linked_", ""), local);
    }

    private SyncedConfig() {}
}
