package com.nanonaitor.arsenal.client;

import net.minecraft.client.model.HumanoidModel.ArmPose;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

public final class BulwarkClientExtensions implements IClientItemExtensions {
   @Override
   public ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
      return entity.isUsingItem() && entity.getUseItem() == stack ? ArmPose.BLOCK : null;
   }
}
