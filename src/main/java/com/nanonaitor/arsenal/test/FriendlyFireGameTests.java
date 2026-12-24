// Nanonaitor's Arsenal | made by Nanonaitor
package com.nanonaitor.arsenal.test;

import com.mojang.authlib.GameProfile;
import com.nanonaitor.arsenal.ArsenalMod;
import com.nanonaitor.arsenal.combat.*;
import com.nanonaitor.arsenal.item.*;
import com.nanonaitor.arsenal.registry.ModItems;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.gametest.*;

/** Weapons leave the player's pets and villagers alone, except for a hit aimed right at them. */
@GameTestHolder(ArsenalMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FriendlyFireGameTests {
    private static final BlockPos TARGET = new BlockPos(1, 1, 3);

    private static ServerPlayer fighter(GameTestHelper h, ItemStack weapon) {
        ServerPlayer player = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "FriendlyFire"));
        BlockPos at = h.absolutePos(new BlockPos(1, 1, 1));
        player.setPos(at.getX() + .5, at.getY(), at.getZ() + .5);
        player.setOnGround(true);
        player.setItemSlot(EquipmentSlot.MAINHAND, weapon);
        player.getAttribute(Attributes.ATTACK_SPEED).setBaseValue(1000);
        return player;
    }

    private static <T extends Mob> T stand(GameTestHelper h, EntityType<T> type) {
        T mob = h.spawn(type, TARGET);
        mob.setNoAi(true);
        mob.setSilent(true);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        mob.setHealth(200);
        return mob;
    }

    /** A zombie is hit. A stray cow beside it shows that the blow spreads, and the friends beside it stay unhurt. */
    private static void spreads(GameTestHelper h, WeaponKind kind) {
        ServerPlayer player = fighter(h, new ItemStack(ModItems.get(kind, WeaponTier.IRON).get()));
        Mob zombie = stand(h, EntityType.ZOMBIE), cow = stand(h, EntityType.COW), villager = stand(h, EntityType.VILLAGER),
            trader = stand(h, EntityType.WANDERING_TRADER);
        Wolf pet = stand(h, EntityType.WOLF);
        pet.tame(player);
        pet.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        pet.setHealth(200);
        h.runAtTickTime(5, () -> {
            player.attack(zombie);
            h.assertTrue(zombie.getHealth() < 200, kind + " hits what it aims at");
            h.assertTrue(cow.getHealth() < 200, kind + " also hits a stray cow beside it");
            for (Mob friend : List.of(villager, trader, pet))
                h.assertTrue(friend.getHealth() == 200, kind + " leaves alone: " + friend.getType().toShortString() + " " + friend.getHealth());
            player.attack(villager);
            h.assertTrue(villager.getHealth() < 200, "A hit aimed right at a villager still counts");
            h.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = "forge")
    public static void swordSweep(GameTestHelper h) { spreads(h, WeaponKind.CLAWS); }

    @GameTest(template = "empty", templateNamespace = "forge")
    public static void staffSplash(GameTestHelper h) { spreads(h, WeaponKind.BLADE_STAFF); }

    @GameTest(template = "empty", templateNamespace = "forge")
    public static void chainLightning(GameTestHelper h) {
        ServerPlayer player = fighter(h, ItemStack.EMPTY);
        Mob zombie = stand(h, EntityType.ZOMBIE), cow = stand(h, EntityType.COW), villager = stand(h, EntityType.VILLAGER);
        h.runAtTickTime(5, () -> {
            List<LivingEntity> hit = ChainLightning.strike(player, zombie);
            h.assertTrue(hit.contains(zombie) && hit.contains(cow), "The bolt jumps on: " + hit.size());
            h.assertTrue(!hit.contains(villager) && villager.getHealth() == 200, "But not to a villager");
            h.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = "forge")
    public static void dashCriticalEndsWithTheVisit(GameTestHelper h) {
        ServerPlayer player = fighter(h, ItemStack.EMPTY);
        player.getPersistentData().putBoolean("ArsenalTartsyCritical", true);
        CombatEvents.onLoggedOut(new PlayerEvent.PlayerLoggedOutEvent(player));
        h.assertTrue(!player.getPersistentData().contains("ArsenalTartsyCritical"), "Leaving the game ends the critical hit");
        h.succeed();
    }

    private FriendlyFireGameTests() { }
}
