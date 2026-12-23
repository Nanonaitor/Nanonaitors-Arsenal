package com.nanonaitor.arsenal.client;

import com.nanonaitor.arsenal.item.ArsenalWeaponItem;
import com.nanonaitor.arsenal.item.WeaponKind;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.HumanoidModel.ArmPose;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

public final class MorningStarClientExtensions implements IClientItemExtensions {
   private static final ArmPose RAISED = ArmPose.create("NANONAITORS_MORNING_STAR_RAISED", false, false, MorningStarClientExtensions::pose);

   @Override
   public ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
      if (hand == InteractionHand.MAIN_HAND && stack.getItem() instanceof ArsenalWeaponItem weapon && weapon.kind() == WeaponKind.MORNING_STAR) {
         boolean charging = entity == Minecraft.getInstance().player
            ? ClientControls.morningStarCharging()
            : entity.isUsingItem() && entity.getUseItem() == stack;
         return charging ? RAISED : null;
      } else {
         return null;
      }
   }

   private static void pose(HumanoidModel<? extends HumanoidRenderState> model, HumanoidRenderState state, HumanoidArm arm) {
      ModelPart active = arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
      active.xRot = -2.75F;
      active.yRot = arm == HumanoidArm.RIGHT ? -0.3F : 0.3F;
      active.zRot = arm == HumanoidArm.RIGHT ? 0.28F : -0.28F;
   }
}
