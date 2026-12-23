package com.nanonaitor.arsenal.item;

import com.nanonaitor.arsenal.Text;
import com.nanonaitor.arsenal.client.WeaponClientExtensions;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

public class ArsenalWeaponItem extends Item {
   private final WeaponTier tier;
   private final WeaponKind kind;

   public ArsenalWeaponItem(WeaponTier tier, WeaponKind kind, Properties properties) {
      super(properties);
      this.tier = tier;
      this.kind = kind;
   }

   public WeaponTier tier() {
      return this.tier;
   }

   public WeaponKind kind() {
      return this.kind;
   }

   private boolean forbiddenChainEnchant(Holder<Enchantment> enchantment) {
      if (this.kind != WeaponKind.FLAIL && this.kind != WeaponKind.BALL_AND_CHAIN && this.kind != WeaponKind.CLAWS && this.kind != WeaponKind.LINKED_CLAWS) {
         return false;
      } else {
         ResourceKey<Enchantment> key = enchantment.unwrapKey().orElse(null);
         if (key == null) {
            return false;
         } else {
            Identifier id = key.identifier();
            return "somanyenchantments".equals(id.getNamespace()) && ("swifter_slashes".equals(id.getPath()) || "swifterslashes".equals(id.getPath()));
         }
      }
   }

   @Override
   public boolean canApplyAtEnchantingTable(ItemStack stack, Holder<Enchantment> enchantment) {
      return !this.forbiddenChainEnchant(enchantment) && super.canApplyAtEnchantingTable(stack, enchantment);
   }

   @Override
   public boolean isBookEnchantable(ItemStack stack, ItemStack book) {
      ItemEnchantments stored = book.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY);
      return stored.keySet().stream().noneMatch(this::forbiddenChainEnchant) && super.isBookEnchantable(stack, book);
   }

   @Override
   public void initializeClient(Consumer<IClientItemExtensions> consumer) {
      consumer.accept(new WeaponClientExtensions());
   }

   @Override
   public int getUseDuration(ItemStack stack, LivingEntity user) {
      return this.kind != WeaponKind.BALL_AND_CHAIN
            && this.kind != WeaponKind.BATTERING_RAM
            && this.kind != WeaponKind.FLAIL
            && this.kind != WeaponKind.SCIMITAR
            && this.kind != WeaponKind.MORNING_STAR
            && this.kind != WeaponKind.BLADE_STAFF
         ? 0
         : 72000;
   }

   @Override
   public ItemUseAnimation getUseAnimation(ItemStack stack) {
      if (this.kind == WeaponKind.SCIMITAR) {
         return ItemUseAnimation.BLOCK;
      } else if (this.kind != WeaponKind.BALL_AND_CHAIN) {
         return ItemUseAnimation.NONE;
      } else {
         CustomModelData data = stack.getOrDefault(DataComponents.CUSTOM_MODEL_DATA, CustomModelData.EMPTY);
         return !data.flags().isEmpty() && data.flags().get(0) ? ItemUseAnimation.NONE : ItemUseAnimation.BLOCK;
      }
   }

   @Override
   public InteractionResult use(Level level, Player player, InteractionHand hand) {
      if (this.kind == WeaponKind.BALL_AND_CHAIN
         && hand == InteractionHand.MAIN_HAND
         && player.getOffhandItem().isEmpty()
         && !player.getCooldowns().isOnCooldown(player.getMainHandItem())) {
         player.startUsingItem(hand);
         return InteractionResult.CONSUME;
      } else if (this.kind == WeaponKind.SCIMITAR
         && player.getMainHandItem().getItem() instanceof ArsenalWeaponItem main
         && main.kind() == WeaponKind.SCIMITAR
         && player.getOffhandItem().getItem() instanceof ArsenalWeaponItem off
         && off.kind() == WeaponKind.SCIMITAR) {
         player.startUsingItem(hand);
         return InteractionResult.CONSUME;
      } else {
         return super.use(level, player, hand);
      }
   }

   @Override
   public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
      stack.hurtAndBreak(1, attacker, EquipmentSlot.MAINHAND);
   }

   @Override
   public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
      lines.accept(Text.of(switch (this.kind) {
         case MORNING_STAR -> "Hold attack to charge a sweeping strike.";
         case SCIMITAR -> "Fast blade that weakens enemies and supports dual wielding.";
         case CLAWS -> "Paired claws with alternating attacks and i-frame piercing.";
         case LINKED_CLAWS -> "Linked to the matching main-hand claws.";
         case FLAIL -> "Hold attack to strike every target within 4 blocks.";
         case BATTERING_RAM -> "Hold attack with an empty offhand to charge forward.";
         case BALL_AND_CHAIN -> "Hold attack to swing, then release to throw.";
         case BLADE_STAFF -> "Two-ended blade with sweeping hits and timed reflection.";
      }).withStyle(ChatFormatting.GRAY));
      switch (this.kind) {
         case MORNING_STAR:
            lines.accept(Text.of("Each charge quarter adds +10% damage.").withStyle(ChatFormatting.GOLD));
            lines.accept(Text.of("Full charge: wide strike, Armor Fracture and 20% Stun chance.").withStyle(ChatFormatting.YELLOW));
            lines.accept(Text.of("Fully charged hits fracture 20% armor per stack.").withStyle(ChatFormatting.GOLD));
            lines.accept(Text.of("Caps at %s stacks; 30 secs on mobs, 10 secs on players.", this.tier.fractureCap).withStyle(ChatFormatting.GRAY));
            break;
         case SCIMITAR:
            lines.accept(Text.of("Hits inflict Weakness II for 10 secs.").withStyle(ChatFormatting.DARK_PURPLE));
            lines.accept(Text.of("Can attack from either hand; dual wield to auto-alternate.").withStyle(ChatFormatting.GOLD));
            lines.accept(Text.of("Dual wield and use to cross-guard.").withStyle(ChatFormatting.GRAY));
            lines.accept(Text.of("Attack while cross-guarding to bash with both blades."));
            lines.accept(Text.of("Bash combines both weapons' damage; shield break disables guard."));
            break;
         case CLAWS:
            lines.accept(Text.of("Left click: main claw. Right click: linked claw.").withStyle(ChatFormatting.GOLD));
            lines.accept(Text.of("Alternate fully charged hits to pierce invulnerability frames.").withStyle(ChatFormatting.GRAY));
            lines.accept(Text.of("Both hands share a 4-tick minimum between i-frame-piercing hits.").withStyle(ChatFormatting.YELLOW));
            lines.accept(
               Text.of("Other offhand items disable pairing; both claws share durability and enchantments.").withStyle(ChatFormatting.DARK_GRAY)
            );
            break;
         case LINKED_CLAWS:
            lines.accept(Text.of("Linked to the matching main-hand claws.").withStyle(ChatFormatting.DARK_GRAY));
            break;
         case FLAIL:
            lines.accept(Text.of("Hold attack to strike every target within 4 blocks.").withStyle(ChatFormatting.GOLD));
            lines.accept(Text.of("Cannot mine blocks while spinning.").withStyle(ChatFormatting.DARK_GRAY));
            lines.accept(Text.of("Cannot spin while blocking with a conventional shield.").withStyle(ChatFormatting.DARK_GRAY));
            break;
         case BATTERING_RAM:
            lines.accept(Text.of("Two-Handed: hold attack to charge and smash a forward 3x3 path.").withStyle(ChatFormatting.RED));
            lines.accept(Text.of("Entity damage uses the attack charge present when the ram begins.").withStyle(ChatFormatting.YELLOW));

            lines.accept(Text.of(switch (this.tier) {
               case WOOD -> "Breaks soft terrain, foliage, wool and glass.";
               case STONE, COPPER, GOLD -> "Also breaks planks and constructed wooden blocks.";
               case IRON -> "Also breaks logs, cobble, clay, concrete and brickwork.";
               case DIAMOND -> "Also breaks common stone, deepslate and masonry.";
               case NETHERITE -> "Breaks every Battering Ram material tier.";
            }).withStyle(ChatFormatting.GRAY));
            lines.accept(Text.of("Costs 1 durability per block or enemy hit; requires an empty offhand.").withStyle(ChatFormatting.DARK_RED));
            break;
         case BALL_AND_CHAIN:
            int charges = this.tier == WeaponTier.GOLD ? 2 : 3;
            int reach = 4;
            lines.accept(Text.of("Two-Handed: hold attack for up to %s charges, then release.", charges).withStyle(ChatFormatting.RED));
            if (this.tier == WeaponTier.GOLD) {
               lines.accept(Text.of("Second charge jumps to full 12-block reach.").withStyle(ChatFormatting.GOLD));
            } else {
               lines.accept(Text.of("Throws %s blocks per charge and hits both outward and returning.", reach).withStyle(ChatFormatting.GOLD));
            }

            lines.accept(Text.of("Full charge pierces %s%% armor.", this.tier.armorPiercePercent()).withStyle(ChatFormatting.DARK_RED));
            lines.accept(Text.of("Full charge fractures armor once per throw; requires an empty offhand.").withStyle(ChatFormatting.DARK_GRAY));
            break;
         case BLADE_STAFF:
            lines.accept(Text.of("Normal attacks use the game's regular attack controls.").withStyle(ChatFormatting.YELLOW));
            lines.accept(Text.of("Melee hits damage other enemies within 2 blocks of the target.").withStyle(ChatFormatting.GOLD));
            lines.accept(Text.of("Use to spin for 1 sec and reflect combat damage before armor.").withStyle(ChatFormatting.AQUA));
            lines.accept(
               (this.tier == WeaponTier.WOOD
                     ? Text.of("Reflects a flat 1 damage per hit.")
                     : Text.of("Reflects %s%% of incoming damage.", Math.round(this.tier.reflectionMultiplier() * 100.0F)))
                  .withStyle(ChatFormatting.AQUA)
            );
            lines.accept(Text.of("Reflection returns harmful effects delivered by the attack.").withStyle(ChatFormatting.DARK_PURPLE));
            lines.accept(Text.of("Reflected non-melee attacks Stun their attacker for 1 sec.").withStyle(ChatFormatting.DARK_PURPLE));
            lines.accept(Text.of("Missed reflection: 3 sec cooldown; successful reflection: 0.5 sec.").withStyle(ChatFormatting.GRAY));
            lines.accept(Text.of("An occupied offhand disables reflection and halves attack speed.").withStyle(ChatFormatting.DARK_RED));
            lines.accept(Text.of("The staff loses durability equal to incoming damage, rounded down.").withStyle(ChatFormatting.GRAY));
      }
   }
}
