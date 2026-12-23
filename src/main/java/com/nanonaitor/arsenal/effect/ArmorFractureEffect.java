package com.nanonaitor.arsenal.effect;

import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;

public final class ArmorFractureEffect extends MobEffect {
   public ArmorFractureEffect() {
      super(MobEffectCategory.HARMFUL, 10169632);
      this.addAttributeModifier(
         Attributes.ARMOR, Identifier.fromNamespaceAndPath("nanonaitors_arsenal", "armor_fracture"), -0.2, Operation.ADD_MULTIPLIED_TOTAL
      );
   }
}
