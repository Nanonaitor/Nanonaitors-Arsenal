package com.nanonaitor.arsenal.compat;

import com.nanonaitor.arsenal.config.ArsenalConfig;
import com.nanonaitor.arsenal.item.WeaponKind;
import com.nanonaitor.arsenal.item.WeaponTier;
import com.nanonaitor.arsenal.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;

public final class WorldEquipmentCompat {
   private static final Set<String> HUMANOIDS = Set.of(
      "zombie", "husk", "zombie_villager", "zombified_piglin", "skeleton", "stray", "wither_skeleton", "vindicator"
   );
   private static final List<WeaponKind> PRIMARY = List.of(
      WeaponKind.MORNING_STAR,
      WeaponKind.SCIMITAR,
      WeaponKind.BLADE_STAFF,
      WeaponKind.CLAWS,
      WeaponKind.FLAIL,
      WeaponKind.BATTERING_RAM,
      WeaponKind.BALL_AND_CHAIN
   );

   public static void onEntityJoin(EntityJoinLevelEvent event) {
      // Newly spawned mobs only: a mob loaded with its chunk already had its roll.
      if (!event.getLevel().isClientSide() && !event.loadedFromDisk() && ArsenalConfig.MOB_EQUIPMENT.get() && event.getEntity() instanceof Mob mob) {
         Identifier var8 = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
         if ("minecraft".equals(var8.getNamespace()) && HUMANOIDS.contains(var8.getPath())) {
            ItemStack held = mob.getMainHandItem();
            if (!held.isEmpty() && !held.has(DataComponents.CUSTOM_NAME)) {
               WeaponTier tier = tierFor(held);
               if (tier != null && !(mob.getRandom().nextDouble() >= ArsenalConfig.MOB_REPLACEMENT_CHANCE.get())) {
                  List<ItemStack> choices = new ArrayList<>();

                  for (WeaponKind kind : PRIMARY) {
                     choices.add(new ItemStack(ModItems.get(kind, tier).get()));
                  }

                  ItemStack replacement = choices.get(mob.getRandom().nextInt(choices.size()));
                  replacement.applyComponents(held.getComponentsPatch());
                  if (replacement.isDamageableItem() && held.isDamageableItem()) {
                     replacement.setDamageValue(
                        Math.min(
                           replacement.getMaxDamage() - 1,
                           Math.round((float)held.getDamageValue() / Math.max(1, held.getMaxDamage()) * replacement.getMaxDamage())
                        )
                     );
                  }

                  mob.setItemSlot(EquipmentSlot.MAINHAND, replacement);
               }
            }
         }
      }
   }

   private static WeaponTier tierFor(ItemStack stack) {
      String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
      if (!path.endsWith("_sword") && !path.endsWith("_axe")) {
         return null;
      } else {
         for (WeaponTier tier : WeaponTier.values()) {
            if (path.startsWith(tier.id + "_") || path.startsWith((tier == WeaponTier.WOOD ? "wooden" : (tier == WeaponTier.GOLD ? "golden" : tier.id)) + "_")) {
               return tier;
            }
         }

         return null;
      }
   }

   private WorldEquipmentCompat() {
   }
}
