package com.nanonaitor.arsenal.client;

import com.nanonaitor.arsenal.item.ArsenalWeaponItem;
import net.minecraft.client.model.HumanoidModel.ArmPose;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

public final class WeaponClientExtensions implements IClientItemExtensions {
   private static final IClientItemExtensions BATTERING_RAM = new BatteringRamClientExtensions();
   private static final IClientItemExtensions SCIMITAR = new ScimitarClientExtensions();
   private static final IClientItemExtensions MORNING_STAR = new MorningStarClientExtensions();
   private static final IClientItemExtensions BALL_AND_CHAIN = new BallChainClientExtensions();

   @Override
   public ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
      if (stack.getItem() instanceof ArsenalWeaponItem weapon) {
         IClientItemExtensions extension = switch (weapon.kind()) {
            case BATTERING_RAM -> BATTERING_RAM;
            case SCIMITAR -> SCIMITAR;
            case MORNING_STAR -> MORNING_STAR;
            case BALL_AND_CHAIN -> BALL_AND_CHAIN;
            default -> null;
         };
         return extension == null ? null : extension.getArmPose(entity, hand, stack);
      } else {
         return null;
      }
   }
}
