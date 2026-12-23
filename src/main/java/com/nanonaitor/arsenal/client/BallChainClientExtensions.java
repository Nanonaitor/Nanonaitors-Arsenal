package com.nanonaitor.arsenal.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.HumanoidModel.ArmPose;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

public final class BallChainClientExtensions implements IClientItemExtensions {
   private static final ArmPose GUARD = ArmPose.create("NANONAITORS_BALL_CHAIN_GUARD", true, true, BallChainClientExtensions::pose);

   @Override
   public ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
      CustomModelData data = stack.getOrDefault(DataComponents.CUSTOM_MODEL_DATA, CustomModelData.EMPTY);
      boolean active = !data.flags().isEmpty() && data.flags().get(0);
      return entity.isUsingItem() && entity.getUseItem() == stack && entity.getOffhandItem().isEmpty() && !active ? GUARD : null;
   }

   private static void pose(HumanoidModel<? extends HumanoidRenderState> model, HumanoidRenderState state, HumanoidArm arm) {
      model.rightArm.xRot = -1.35F;
      model.rightArm.yRot = -0.3F;
      model.rightArm.zRot = -0.2F;
      model.leftArm.xRot = -1.35F;
      model.leftArm.yRot = 0.3F;
      model.leftArm.zRot = 0.2F;
   }
}
