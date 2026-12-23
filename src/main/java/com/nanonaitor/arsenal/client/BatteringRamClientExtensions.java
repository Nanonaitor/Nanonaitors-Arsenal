package com.nanonaitor.arsenal.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.HumanoidModel.ArmPose;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

public final class BatteringRamClientExtensions implements IClientItemExtensions {
   private static final ArmPose LOW_CARRY = ArmPose.create("NANONAITORS_BATTERING_RAM_LOW_CARRY", true, true, BatteringRamClientExtensions::poseLowCarry);
   private static final ArmPose BRACED_CHARGE = ArmPose.create(
      "NANONAITORS_BATTERING_RAM_BRACED_CHARGE", true, true, BatteringRamClientExtensions::poseBracedCharge
   );

   @Override
   public ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
      if (!entity.getOffhandItem().isEmpty()) {
         return null;
      } else {
         boolean charging = entity == Minecraft.getInstance().player ? ClientControls.ramActive() : entity.isUsingItem() && entity.getUseItem() == stack;
         return charging ? BRACED_CHARGE : LOW_CARRY;
      }
   }

   private static void poseLowCarry(HumanoidModel<? extends HumanoidRenderState> model, HumanoidRenderState state, HumanoidArm arm) {
      model.rightArm.xRot = -1.02F;
      model.rightArm.yRot = -0.18F;
      model.rightArm.zRot = -0.06F;
      model.leftArm.xRot = -1.52F;
      model.leftArm.yRot = 0.22F;
      model.leftArm.zRot = 0.06F;
   }

   private static void poseBracedCharge(HumanoidModel<? extends HumanoidRenderState> model, HumanoidRenderState state, HumanoidArm arm) {
      model.body.xRot = 0.24F;
      model.body.yRot = 0.0F;
      model.body.zRot = 0.0F;
      model.rightArm.xRot = -1.52F;
      model.rightArm.yRot = -0.25F;
      model.rightArm.zRot = -0.08F;
      model.leftArm.xRot = -1.52F;
      model.leftArm.yRot = 0.25F;
      model.leftArm.zRot = 0.08F;
      float stride = Mth.cos(state.ageInTicks * 0.45F) * 0.85F;
      model.rightLeg.xRot = stride;
      model.leftLeg.xRot = -stride;
      model.rightLeg.yRot = 0.0F;
      model.leftLeg.yRot = 0.0F;
      model.rightLeg.zRot = 0.025F;
      model.leftLeg.zRot = -0.025F;
   }
}
