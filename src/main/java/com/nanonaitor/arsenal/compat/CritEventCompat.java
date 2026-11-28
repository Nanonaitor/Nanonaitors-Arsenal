package com.nanonaitor.arsenal.compat;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.CriticalHitEvent;
import net.minecraftforge.fml.common.eventhandler.Event;

/**
 * Lets other mods see Arsenal's own hits the way they see a vanilla swing.
 *
 * Arsenal's flail whirl, ball throws, Morning Star smash, ram charge, bashes
 * and linked claw deal damage directly, so the events vanilla posts before a
 * melee hit never fired, and gear that reacts to them did nothing: Bountiful
 * Baubles' Pendant of Wrath (Sinful), SoManyEnchantments' Critical Strike,
 * Charm's curses, Simple Difficulty thirst, quest attack tasks, Ice and Fire.
 * Each Arsenal hit now posts AttackEntityEvent (a mod cancelling it, such as a
 * claim protection, stops the hit) and then CriticalHitEvent (a mod turning it
 * into a crit applies its damage multiplier, as vanilla does).
 */
public final class CritEventCompat {
    private static final ThreadLocal<Boolean> POSTING = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private CritEventCompat() {}

    /** True while Arsenal posts its own attack event: Arsenal's handlers must not cancel it. */
    public static boolean postingArsenalHit() {
        return POSTING.get();
    }

    /**
     * Call right before an Arsenal hit deals its damage.
     *
     * @return the damage multiplier (1, or the crit multiplier when a mod makes
     *         it a crit), or a negative number when another mod cancelled the attack
     */
    public static float beginHit(EntityPlayer player, Entity target) {
        if (player == null || target == null || player.world.isRemote) return 1.0F;
        POSTING.set(Boolean.TRUE);
        try {
            if (MinecraftForge.EVENT_BUS.post(new AttackEntityEvent(player, target))) return -1.0F;
        } finally {
            POSTING.set(Boolean.FALSE);
        }
        CriticalHitEvent crit = new CriticalHitEvent(player, target, 1.5F, false);
        MinecraftForge.EVENT_BUS.post(crit);
        if (crit.getResult() == Event.Result.ALLOW) {
            player.onCriticalHit(target);
            return crit.getDamageModifier();
        }
        return 1.0F;
    }
}
