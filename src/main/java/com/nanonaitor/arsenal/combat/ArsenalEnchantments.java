package com.nanonaitor.arsenal.combat;

import com.nanonaitor.arsenal.config.ArsenalConfig;
import net.minecraft.core.Registry;
import net.minecraft.core.Holder.Reference;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

public final class ArsenalEnchantments {
   public static int level(LivingEntity owner, ItemStack stack, String id) {
      if (!ArsenalConfig.enabled(id)) {
         return 0;
      } else {
         Registry<Enchantment> registry = owner.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
         Reference<Enchantment> holder = registry.get(ResourceKey.create(Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath("nanonaitors_arsenal", id)))
            .orElse(null);
         int value = holder == null ? 0 : stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY).getLevel(holder);
         return "rotation_force".equals(id) ? Math.min(value, ArsenalConfig.ROTATION_FORCE_MAX_LEVEL.get()) : value;
      }
   }

   public static int rotationTicks(LivingEntity owner, ItemStack stack) {
      return Math.max(1, (int)Math.round(20.0 / (0.8 + 0.2 * level(owner, stack, "rotation_force"))));
   }

   private ArsenalEnchantments() {
   }
}
