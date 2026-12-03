package com.nanonaitor.arsenal.client;

import com.nanonaitor.arsenal.combat.ChainWeaponStats;
import com.nanonaitor.arsenal.combat.CombatEvents;
import com.nanonaitor.arsenal.item.ArsenalWeaponItem;
import com.nanonaitor.arsenal.item.WeaponKind;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * What a player's chain weapon is doing right now, for the local player (from
 * its own input) and other players (from the synced item data), so the pose and
 * the drawn ball or flail always agree.
 */
public final class WeaponVisualState {
    /** Capture tool only: forces states for the local player. */
    public static double debugSpinAngle = Double.NaN, debugThrowProgress = -1.0D, debugFlailAngle = Double.NaN;
    public static int debugThrowCharge = 2;
    public static double debugThrowDistance = 5.0D;

    private static boolean local(Player player) { return player == Minecraft.getInstance().player; }

    private static boolean is(ItemStack stack, WeaponKind kind) {
        return stack.getItem() instanceof ArsenalWeaponItem weapon && weapon.kind() == kind;
    }

    /** A throw as the server announced it. */
    private record BallThrow(long started, int charge, double distance, Vec3 direction, int duration) {}
    private static final java.util.Map<Player, BallThrow> THROWS = new java.util.WeakHashMap<>();

    /** The server started a player's throw. */
    public static void ballThrown(int entityId, int charge, double distance, Vec3 direction, int duration, int ready) {
        var level = Minecraft.getInstance().level;
        if (level == null || !(level.getEntity(entityId) instanceof Player player)) return;
        THROWS.put(player, new BallThrow(level.getGameTime(), charge, distance, direction, duration));
        if (local(player)) ClientControls.ballThrown(level.getGameTime(), ready);
    }

    /**
     * The spin angle in radians, matching the drawn ball (0 = level in
     * front, PI/2 = top), or NaN when this player is not spinning it.
     */
    public static double ballSpinAngle(Player player, float partial) {
        if (!is(player.getMainHandItem(), WeaponKind.BALL_AND_CHAIN)) return Double.NaN;
        if (local(player) && !Double.isNaN(debugSpinAngle)) return debugSpinAngle;
        if (!CombatEvents.holdsBallSpin(player) || ballThrowProgress(player, partial) >= 0.0D) return Double.NaN;
        return rotations(player, ChainWeaponStats.ballSpinTicks(player, player.getMainHandItem()),
            player.level().getGameTime(), partial) * Math.PI * 2.0D;
    }

    /** Per player: {spin interval, tick the interval last changed, turns done by then, tick last seen spinning}. */
    private static final java.util.Map<Player, double[]> SPINS = new java.util.WeakHashMap<>();

    /**
     * Turns since the spin began. When it speeds up or slows down, the turns
     * already done are kept and only the rest runs at the new speed, so the ball
     * never jumps to another point of its circle.
     */
    private static double rotations(Player player, int interval, long now, float partial) {
        double[] s = SPINS.get(player);
        if (s == null || now < s[3] || now - s[3] > 2.0D) {
            s = new double[] {interval, now, 0.0D, now};
            SPINS.put(player, s);
        } else if (interval != (int)s[0]) {
            s[2] += (now - s[1]) / s[0];
            s[1] = now;
            s[0] = interval;
        }
        s[3] = now;
        return s[2] + (now - s[1] + partial) / s[0];
    }

    private static BallThrow ballThrow(Player player) {
        if (local(player) && debugThrowProgress >= 0.0D) {
            double yaw = Math.toRadians(player.getYRot());
            return new BallThrow(0L, debugThrowCharge, debugThrowDistance, new Vec3(-Math.sin(yaw), 0.0D, Math.cos(yaw)), 16);
        }
        return THROWS.get(player);
    }

    /** Throw progress 0..1 (out until 0.5, back after), or -1 when no throw is playing. */
    public static double ballThrowProgress(Player player, float partial) {
        if (!is(player.getMainHandItem(), WeaponKind.BALL_AND_CHAIN)) return -1.0D;
        if (local(player) && debugThrowProgress >= 0.0D) return debugThrowProgress;
        BallThrow thrown = THROWS.get(player);
        if (thrown == null) return -1.0D;
        long now = player.level().getGameTime(), age = now - thrown.started;
        if (age < 0L || CombatEvents.conventionalShieldOwnsInput(player)
            || age >= thrown.duration && !(local(player) && ClientControls.awaitingBallThrow(now))) {
            THROWS.remove(player);
            return -1.0D;
        }
        return Math.max(0.0D, Math.min(1.0D, (age + partial) / Math.max(1, thrown.duration)));
    }

    public static int throwCharge(Player player) { return ballThrow(player).charge; }

    public static int throwTicks(Player player) { return Math.max(1, ballThrow(player).duration); }

    public static double throwDistance(Player player) { return ballThrow(player).distance; }

    public static Vec3 throwDirection(Player player) { return ballThrow(player).direction; }

    public static boolean flailSpinning(Player player) {
        if (!is(player.getMainHandItem(), WeaponKind.FLAIL)) return false;
        if (local(player) && !Double.isNaN(debugFlailAngle)) return true;
        return local(player) ? ClientControls.flailActive()
            : player.isUsingItem() && is(player.getUseItem(), WeaponKind.FLAIL);
    }

    /** The flail ball's orbit angle in radians (world-fixed), or NaN when not spinning. */
    public static double flailAngle(Player player, float partial) {
        if (!flailSpinning(player)) return Double.NaN;
        if (local(player) && !Double.isNaN(debugFlailAngle)) return debugFlailAngle;
        int ticks = ChainWeaponStats.swingIntervalTicks(player, player.getMainHandItem());
        return -(player.level().getGameTime() + partial) / ticks * Math.PI * 2.0D;
    }

    private WeaponVisualState() {}
}
