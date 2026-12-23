package com.nanonaitor.arsenal.client;

import com.nanonaitor.arsenal.item.ArsenalWeaponItem;
import com.nanonaitor.arsenal.item.WeaponKind;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.HumanoidModel.ArmPose;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

public final class ScimitarClientExtensions implements IClientItemExtensions {
   private static final ArmPose CROSSED = ArmPose.create("NANONAITORS_SCIMITAR_CROSSED", true, true, ScimitarClientExtensions::pose);

   @Override
   public ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
      if (entity.isUsingItem() && entity.getUseItem().getItem() instanceof ArsenalWeaponItem used && used.kind() == WeaponKind.SCIMITAR) {
         return entity.getMainHandItem().getItem() instanceof ArsenalWeaponItem main
               && main.kind() == WeaponKind.SCIMITAR
               && entity.getOffhandItem().getItem() instanceof ArsenalWeaponItem off
               && off.kind() == WeaponKind.SCIMITAR
            ? CROSSED
            : null;
      } else {
         return null;
      }
   }

   private static void pose(HumanoidModel<? extends HumanoidRenderState> model, HumanoidRenderState state, HumanoidArm arm) {
      model.rightArm.xRot = -1.42F;
      model.rightArm.yRot = -0.62F;
      model.rightArm.zRot = -0.24F;
      model.leftArm.xRot = -1.42F;
      model.leftArm.yRot = 0.62F;
      model.leftArm.zRot = 0.24F;
   }
}
