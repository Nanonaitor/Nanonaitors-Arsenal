package com.nanonaitor.arsenal.effect;

import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;

public final class StunnedEffect extends MobEffect {
   public StunnedEffect() {
      super(MobEffectCategory.HARMFUL, 16173381);
      this.addAttributeModifier(
         Attributes.MOVEMENT_SPEED, Identifier.fromNamespaceAndPath("nanonaitors_arsenal", "stunned_movement"), -1.0, Operation.ADD_MULTIPLIED_TOTAL
      );
      this.addAttributeModifier(
         Attributes.ATTACK_SPEED, Identifier.fromNamespaceAndPath("nanonaitors_arsenal", "stunned_attack"), -1.0, Operation.ADD_MULTIPLIED_TOTAL
      );
   }
}
