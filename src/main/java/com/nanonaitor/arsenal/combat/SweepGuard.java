// Nanonaitor's Arsenal | made by Nanonaitor
package com.nanonaitor.arsenal.combat;

import com.nanonaitor.arsenal.item.ArsenalShieldItem;
import com.nanonaitor.arsenal.item.ArsenalWeaponItem;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;

/**
 * The game's own sword sweep hits everybody beside the target. With our weapons it leaves the player's pets and villagers alone:
 * they are only hurt by a hit that was aimed right at them.
 */
public final class SweepGuard {
    private record Aim(int target, long time) { }

    /** Whom each player hit last. Only the server uses it. */
    private static final Map<Player, Aim> LAST_AIM = new WeakHashMap<>();

    public static void register(IEventBus bus) {
        bus.addListener(EventPriority.HIGHEST, SweepGuard::rememberAim);
        bus.addListener(EventPriority.HIGHEST, SweepGuard::spareFriends);
    }

    /** The player's own pets, villagers and traders. */
    static boolean isSpared(Player player, Entity target) {
        return target instanceof AbstractVillager || target instanceof OwnableEntity pet && player.getUUID().equals(pet.getOwnerUUID());
    }

    private static boolean isOurs(ItemStack weapon) {
        return weapon.getItem() instanceof ArsenalWeaponItem || weapon.getItem() instanceof ArsenalShieldItem;
    }

    public static void rememberAim(AttackEntityEvent event) {
        Player player = event.getEntity();
        if (!player.level().isClientSide) LAST_AIM.put(player, new Aim(event.getTarget().getId(), player.level().getGameTime()));
    }

    public static void spareFriends(LivingAttackEvent event) {
        DamageSource source = event.getSource();
        if (!source.is(DamageTypes.PLAYER_ATTACK) || !(source.getDirectEntity() instanceof Player player) || player.level().isClientSide
            || !isOurs(player.getMainHandItem()) || !isSpared(player, event.getEntity())) return;
        Aim aim = LAST_AIM.get(player);
        if (aim == null || aim.target() != event.getEntity().getId() || aim.time() != player.level().getGameTime()) event.setCanceled(true);
    }

    private SweepGuard() { }
}
