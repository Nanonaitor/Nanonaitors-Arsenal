package com.nanonaitor.arsenal.item;

import com.nanonaitor.arsenal.Text;
import com.nanonaitor.arsenal.client.BulwarkClientExtensions;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

public final class ArsenalShieldItem extends ShieldItem {
   private final ArsenalShieldItem.Type type;

   public ArsenalShieldItem(ArsenalShieldItem.Type type, Properties properties) {
      super(properties);
      this.type = type;
   }

   public ArsenalShieldItem.Type shieldType() {
      return this.type;
   }

   @Override
   public void initializeClient(Consumer<IClientItemExtensions> consumer) {
      if (this.type == ArsenalShieldItem.Type.SUN_WAR) {
         consumer.accept(new BulwarkClientExtensions());
      }
   }

   @Override
   public InteractionResult use(Level level, Player player, InteractionHand hand) {
      ItemStack stack = player.getItemInHand(hand);
      if (player.getCooldowns().isOnCooldown(stack)) {
         return InteractionResult.FAIL;
      } else {
         ItemStack opposite = hand == InteractionHand.MAIN_HAND ? player.getOffhandItem() : player.getMainHandItem();
         if (this.type == ArsenalShieldItem.Type.SUN_WAR && !opposite.isEmpty()) {
            return InteractionResult.FAIL;
         } else {
            player.startUsingItem(hand);
            return InteractionResult.CONSUME;
         }
      }
   }

   @Override
   public ItemUseAnimation getUseAnimation(ItemStack stack) {
      return ItemUseAnimation.BLOCK;
   }

   @Override
   public int getUseDuration(ItemStack stack, LivingEntity user) {
      return 72000;
   }

   @Override
   public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
      if (this.type == ArsenalShieldItem.Type.TARTSY) {
         lines.accept(Text.of("Negates one directed hit, then disables for 4 secs.").withStyle(ChatFormatting.AQUA));
         lines.accept(Text.of("While guarding, attack to dash: 1 sec immunity, 2 damage and Stunned.").withStyle(ChatFormatting.DARK_PURPLE));
         lines.accept(Text.of("A successful dash empowers your next hit to deal 50% more damage.").withStyle(ChatFormatting.RED));
         lines.accept(Text.of("Can be carried in either hand and accepts shield enchantments.").withStyle(ChatFormatting.GRAY));
      } else {
         lines.accept(Text.of("Extremely durable, two-handed bulwark; 15% passive damage reduction.").withStyle(ChatFormatting.GOLD));
         lines.accept(Text.of("Can shield all directed attacks from any direction.").withStyle(ChatFormatting.AQUA));
         lines.accept(
            Text.of("Damage: 1 + armor points, scaled by attack charge. Guard and attack for a 4-block bash.").withStyle(ChatFormatting.RED)
         );
         lines.accept(Text.of("Wait about 4 secs between attacks for full damage.").withStyle(ChatFormatting.YELLOW));
         lines.accept(Text.of("40% slower while carried; 75% slower while guarding.").withStyle(ChatFormatting.GRAY));
         lines.accept(Text.of("Requires an empty offhand for every ability.").withStyle(ChatFormatting.DARK_RED));
         lines.accept(Text.of("Does not stop environmental hazards.").withStyle(ChatFormatting.DARK_GRAY));
      }
   }

   public static enum Type {
      SUN_WAR,
      TARTSY;
   }
}
