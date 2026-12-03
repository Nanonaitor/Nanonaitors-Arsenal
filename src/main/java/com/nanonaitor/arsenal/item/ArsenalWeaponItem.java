package com.nanonaitor.arsenal.item;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import java.util.List;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public class ArsenalWeaponItem extends net.minecraft.world.item.SwordItem {
    private final WeaponTier tier;
    private final WeaponKind kind;
    private final float damage, speed;
    private com.google.common.collect.Multimap<net.minecraft.world.entity.ai.attributes.Attribute,net.minecraft.world.entity.ai.attributes.AttributeModifier> combatAttributes;
    private double builtDamage, builtSpeed;

    public ArsenalWeaponItem(WeaponTier tier, WeaponKind kind, Properties properties) {
        super(tier.material, (int)(kind == WeaponKind.CLAWS || kind == WeaponKind.LINKED_CLAWS
            ? tier.clawDamage() - 1.0F - tier.material.getAttackDamageBonus() : kind.damageBaseline),
            kind == WeaponKind.BATTERING_RAM && tier == WeaponTier.GOLD ? -3.0F : kind.speedModifier, properties);
        this.tier = tier;
        this.kind = kind;
        float damage=kind==WeaponKind.CLAWS || kind==WeaponKind.LINKED_CLAWS ? tier.clawDamage()-1
            : kind==WeaponKind.SCIMITAR ? com.nanonaitor.arsenal.registry.ModItems.roundedScimitarDamage(tier)-1
            : tier.material.getAttackDamageBonus()+kind.damageBaseline;
        this.damage=damage;
        this.speed=kind==WeaponKind.BATTERING_RAM && tier==WeaponTier.GOLD?-3:kind.speedModifier;
    }

    @Override public com.google.common.collect.Multimap<net.minecraft.world.entity.ai.attributes.Attribute,net.minecraft.world.entity.ai.attributes.AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot){
        return slot==EquipmentSlot.MAINHAND ? combatAttributes() : super.getDefaultAttributeModifiers(slot);
    }

    /** This weapon's damage and attack speed, with the config's multipliers for its kind. */
    private synchronized com.google.common.collect.Multimap<net.minecraft.world.entity.ai.attributes.Attribute,net.minecraft.world.entity.ai.attributes.AttributeModifier> combatAttributes(){
        double damageBy=com.nanonaitor.arsenal.config.SyncedConfig.damageMultiplier(kind.id), speedBy=com.nanonaitor.arsenal.config.SyncedConfig.speedMultiplier(kind.id);
        if(combatAttributes!=null && damageBy==builtDamage && speedBy==builtSpeed)return combatAttributes;
        builtDamage=damageBy;builtSpeed=speedBy;
        // The multipliers cover the whole value: the player's own 1 damage and 4 attack speed included.
        return combatAttributes=com.google.common.collect.ImmutableMultimap.of(
            net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE,new net.minecraft.world.entity.ai.attributes.AttributeModifier(BASE_ATTACK_DAMAGE_UUID,"Weapon modifier",damageBy==1?damage:(1+damage)*damageBy-1,net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADDITION),
            net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED,new net.minecraft.world.entity.ai.attributes.AttributeModifier(BASE_ATTACK_SPEED_UUID,"Weapon modifier",speedBy==1?speed:(4+speed)*speedBy-4,net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADDITION));
    }

    public WeaponTier tier() { return tier; }

    /** Custom materials have no lang entry: take the iron name and swap in the material. */
    @Override public Component getName(ItemStack stack) {
        if (!tier.custom()) return super.getName(stack);
        String key = "item.nanonaitors_arsenal." + kind.id + "_iron";
        String iron = net.minecraft.locale.Language.getInstance().getOrDefault(key);
        if (!iron.equals(key)) return Component.literal(iron.replace("Iron", tier.displayName()));
        // No lang file (dedicated server): "Amethyst Ball And Chain".
        StringBuilder name = new StringBuilder(tier.displayName());
        for (String word : kind.id.split("_")) name.append(' ').append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        return Component.literal(name.toString());
    }
    public WeaponKind kind() { return kind; }
    @Override public int getMaxDamage(ItemStack stack) {
        return com.nanonaitor.arsenal.compat.ParasiteWeaponCompat.maxDamage(tier, super.getMaxDamage(stack));
    }

    @Override public boolean canAttackBlock(net.minecraft.world.level.block.state.BlockState state,
            Level level,net.minecraft.core.BlockPos pos,Player player) {
        return kind!=WeaponKind.CLAWS && kind!=WeaponKind.LINKED_CLAWS
            && super.canAttackBlock(state,level,pos,player);
    }
    @Override public boolean canPerformAction(ItemStack stack,net.minecraftforge.common.ToolAction action) {
        if(kind==WeaponKind.BLADE_STAFF && action==net.minecraftforge.common.ToolActions.SWORD_SWEEP)return false;
        return super.canPerformAction(stack,action);
    }
    private boolean forbiddenSweep(net.minecraft.world.item.enchantment.Enchantment enchantment) {
        var id=net.minecraftforge.registries.ForgeRegistries.ENCHANTMENTS.getKey(enchantment);
        boolean swifterBlocked = kind==WeaponKind.FLAIL || kind==WeaponKind.BALL_AND_CHAIN
            || kind==WeaponKind.CLAWS || kind==WeaponKind.LINKED_CLAWS;
        return kind==WeaponKind.BLADE_STAFF && (enchantment==net.minecraft.world.item.enchantment.Enchantments.SWEEPING_EDGE
            || id!=null && id.getPath().equals("arc_slash"))
            || swifterBlocked && id!=null && "somanyenchantments".equals(id.getNamespace())
                && ("swifter_slashes".equals(id.getPath()) || "swifterslashes".equals(id.getPath()));
    }
    @Override public boolean canApplyAtEnchantingTable(ItemStack stack,net.minecraft.world.item.enchantment.Enchantment enchantment) {
        return !forbiddenSweep(enchantment) && super.canApplyAtEnchantingTable(stack,enchantment);
    }
    @Override public boolean isBookEnchantable(ItemStack stack,ItemStack book) {
        return net.minecraft.world.item.enchantment.EnchantmentHelper.getEnchantments(book).keySet().stream()
            .noneMatch(this::forbiddenSweep) && super.isBookEnchantable(stack,book);
    }

    @Override public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> consumer) {
        consumer.accept(new com.nanonaitor.arsenal.client.WeaponClientExtensions());
    }

    @Override public net.minecraft.world.InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if(!com.nanonaitor.arsenal.compat.LevelRequirements.canUse(player,player.getItemInHand(hand),true))
            return net.minecraft.world.InteractionResultHolder.fail(player.getItemInHand(hand));
        // Any shield-type off-hand item (vanilla, Tartsy, Bulwark, modded) gets the
        // right-click over a main-hand Arsenal weapon.
        if (hand == InteractionHand.MAIN_HAND && offhandGuard(player))
            return net.minecraft.world.InteractionResultHolder.pass(player.getItemInHand(hand));
        // Holding use spins the ball, with the other hand free to hold the chain.
        if (kind == WeaponKind.BALL_AND_CHAIN && hand == InteractionHand.MAIN_HAND
            && player.getOffhandItem().isEmpty()) {
            player.startUsingItem(hand);
            return net.minecraft.world.InteractionResultHolder.consume(player.getItemInHand(hand));
        }
        if (kind == WeaponKind.SCIMITAR
            && player.getMainHandItem().getItem() instanceof ArsenalWeaponItem main
            && player.getOffhandItem().getItem() instanceof ArsenalWeaponItem off
            && main.kind() == WeaponKind.SCIMITAR && off.kind() == WeaponKind.SCIMITAR) {
            if(!com.nanonaitor.arsenal.compat.LevelRequirements.canUse(player,player.getOffhandItem(),true)
                || !com.nanonaitor.arsenal.compat.LevelRequirements.canUse(player,player.getMainHandItem(),true))
                return net.minecraft.world.InteractionResultHolder.fail(player.getItemInHand(hand));
            if (com.nanonaitor.arsenal.combat.ParityRules.disabled(player))
                return net.minecraft.world.InteractionResultHolder.fail(player.getItemInHand(hand));
            player.getMainHandItem().getOrCreateTag().putBoolean("ArsenalPaired",true);
            player.getOffhandItem().getOrCreateTag().putBoolean("ArsenalPaired",true);
            player.startUsingItem(hand);
            return net.minecraft.world.InteractionResultHolder.consume(player.getItemInHand(hand));
        }
        return net.minecraft.world.InteractionResultHolder.pass(player.getItemInHand(hand));
    }

    /** The off-hand holds something that guards: any shield-type item. */
    public static boolean offhandGuard(Player player) {
        ItemStack off = player.getOffhandItem();
        return !off.isEmpty() && (off.getItem() instanceof net.minecraft.world.item.ShieldItem
            || off.canPerformAction(net.minecraftforge.common.ToolActions.SHIELD_BLOCK));
    }

    @Override public int getUseDuration(ItemStack stack) {
        return kind == WeaponKind.BALL_AND_CHAIN || kind == WeaponKind.BATTERING_RAM
            || kind == WeaponKind.FLAIL || kind == WeaponKind.MORNING_STAR
            || kind == WeaponKind.SCIMITAR || kind == WeaponKind.BLADE_STAFF ? 72000 : 0;
    }
    @Override public UseAnim getUseAnimation(ItemStack stack) {
        // The ram has its own stable two-handed carry/charge poses. BLOCK would
        // layer Minecraft's one-handed shield transform over those poses and make
        // the first-person model fight or snap while the charge is active.
        return kind == WeaponKind.SCIMITAR && stack.hasTag()
            && stack.getTag().getBoolean("ArsenalPaired") ? UseAnim.BLOCK : UseAnim.NONE;
    }

    @Override public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if(kind==WeaponKind.CLAWS && attacker instanceof Player player && !player.level().isClientSide) {
            com.nanonaitor.arsenal.combat.CombatEvents.confirmClawHit(player,target);
            com.nanonaitor.arsenal.combat.ClawSounds.slash(player);
        }
        stack.hurtAndBreak(1, attacker, entity -> entity.broadcastBreakEvent(EquipmentSlot.MAINHAND));
        return true;
    }

    @Override public void appendHoverText(ItemStack stack, Level context,
            List<Component> lines, TooltipFlag flag) {
        boolean expanded=com.nanonaitor.arsenal.client.ClientTooltip.expanded();
        WeaponTooltipLayout.heading(lines,expanded,switch(kind) {
            case MORNING_STAR -> "Charged Strike, Armor Fracture";
            case SCIMITAR -> "Block Counter, Dual Wield, Cross-Guard";
            case CLAWS -> "Paired Claws, I-Frame Piercing";
            case LINKED_CLAWS -> "Linked Equipment";
            case FLAIL -> "Spinning Strike";
            case BATTERING_RAM -> "Two-Handed Charge, Knockback";
            case BALL_AND_CHAIN -> "Charged Throw, Armor Piercing";
            case BLADE_STAFF -> "Sweeping Hits, Timed Reflection";
        });
        if(!expanded)return;
        int detailStart=lines.size();
        lines.add(Component.literal(summary()));
        switch (kind) {
            case MORNING_STAR -> {
                lines.add(Component.literal(com.nanonaitor.arsenal.combat.CombatEvents.aimedSmash()
                    ? "The smash lands where you look: on a foe, the ground or a wall."
                    : "The smash sweeps a wide arc in front of you.").withStyle(ChatFormatting.GOLD));
                lines.add(Component.literal("Charge increases damage and blast size; a full charge doubles damage.").withStyle(ChatFormatting.GOLD));
                lines.add(Component.literal("Full charge: Armor Fracture and 20% Stun chance.").withStyle(ChatFormatting.YELLOW));
                lines.add(Component.literal("Caps at " + tier.fractureCap + " stacks; 30 secs on mobs, 10 secs on players.").withStyle(ChatFormatting.GRAY));
            }
            case SCIMITAR -> {
                lines.add(Component.literal("Blocking an attack empowers your next hit or bash (x"
                    + com.nanonaitor.arsenal.config.SyncedConfig.get("counterMultiplier", com.nanonaitor.arsenal.config.ArsenalConfig.SCIMITAR_COUNTER_MULTIPLIER) + ", "
                    + com.nanonaitor.arsenal.config.SyncedConfig.get("counterSeconds", com.nanonaitor.arsenal.config.ArsenalConfig.SCIMITAR_COUNTER_SECONDS) + " secs).")
                    .withStyle(ChatFormatting.DARK_PURPLE));
                lines.add(Component.literal("Can attack from either hand; dual wield to auto-alternate.")
                    .withStyle(ChatFormatting.GOLD));
                lines.add(Component.literal("Dual wield and use to cross-guard.")
                    .withStyle(ChatFormatting.GRAY));
                lines.add(Component.literal("Attack while cross-guarding to bash with both blades."));
                lines.add(Component.literal("Bash combines both weapons' damage; 1.5 sec cooldown."));
                lines.add(Component.literal("Release Attack before another bash. Shield break disables guard."));
            }
            case CLAWS -> {
                lines.add(Component.literal("Fully charged paired hits pierce invulnerability, at most once per 4 ticks per target.")
                    .withStyle(ChatFormatting.GRAY));
            }
            case LINKED_CLAWS -> lines.add(Component.literal("Linked to the matching main-hand claws.").withStyle(ChatFormatting.DARK_GRAY));
            case FLAIL -> {
            }
            case BATTERING_RAM -> {
                lines.add(Component.literal("Entity damage uses the attack charge present when the ram begins.").withStyle(ChatFormatting.YELLOW));
                if(com.nanonaitor.arsenal.config.SyncedConfig.get("ramBreakBlocks",com.nanonaitor.arsenal.config.ArsenalConfig.RAM_BREAK_BLOCKS))
                lines.add(Component.literal(switch (tier.baseline()) {
                    case WOOD -> "Breaks soft terrain, foliage, wool and glass.";
                    case STONE, COPPER, GOLD -> "Also breaks planks and constructed wooden blocks.";
                    case IRON -> "Also breaks logs, cobble, clay, concrete and brickwork.";
                    case DIAMOND -> "Also breaks common stone, deepslate and masonry.";
                    default -> "Breaks terrain through material tier " + tier.ramBreakLevel + ".";
                }).withStyle(ChatFormatting.GRAY));
            }
            case BALL_AND_CHAIN -> {
                lines.add(Component.literal(com.nanonaitor.arsenal.config.SyncedConfig.get("ballSpinBlocks",
                    com.nanonaitor.arsenal.config.ArsenalConfig.BALL_SPIN_BLOCKS)
                    ? "Hold use to spin it: charges damage, blocks attacks."
                    : "Hold use to spin it: charges damage.").withStyle(ChatFormatting.AQUA));
                lines.add(Component.literal("Spin charges: x1, x1.5, x2 damage and farther throws.").withStyle(ChatFormatting.GRAY));
                lines.add(Component.literal("3 charges: " + tier.armorPiercePercent() + "% armor piercing.")
                    .withStyle(ChatFormatting.GOLD));
                lines.add(Component.literal("Smashes projectiles in its path.").withStyle(ChatFormatting.GRAY));
                lines.add(Component.literal("Spinning needs an empty offhand.").withStyle(ChatFormatting.DARK_RED));
            }
            case BLADE_STAFF -> {
                lines.add(Component.literal("Normal attacks use the game's regular attack controls.").withStyle(ChatFormatting.YELLOW));
                lines.add(Component.literal("Melee hits damage other enemies within "
                    + ("sentient".equals(tier.id) ? "3" : "2")
                    + " blocks of the target.").withStyle(ChatFormatting.GOLD));
                lines.add(Component.literal("Use to spin for 1 sec and reflect incoming damage before armor.").withStyle(ChatFormatting.AQUA));
                lines.add(Component.literal(bladeStaffReflectionDescription()).withStyle(ChatFormatting.AQUA));
                lines.add(Component.literal("Reflection also returns harmful effects delivered by the attack.").withStyle(ChatFormatting.DARK_PURPLE));
                lines.add(Component.literal("Reflected non-melee attacks Stun their attacker for 1 sec.").withStyle(ChatFormatting.DARK_PURPLE));
                lines.add(Component.literal("Missed reflection: 3 sec cooldown; successful reflection: 0.5 sec.").withStyle(ChatFormatting.GRAY));
                lines.add(Component.literal("An occupied offhand disables reflection.").withStyle(ChatFormatting.DARK_RED));
            }
        }
        WeaponTooltipLayout.details(lines,detailStart);
    }
    private String bladeStaffReflectionDescription() {
        return switch (tier) {
            case WOOD -> "Reflects a flat 1 damage per incoming hit.";
            case SILVER -> "Reflects 50% damage, or 200% against undead enemies.";
            case GOLD -> "Reflects 50% damage, or 100% with matching gold armor.";
            default -> "Reflects " + Math.round(tier.reflectionMultiplier() * 100.0F)
                + "% of incoming combat damage.";
        };
    }
    private String summary() {
        return switch (kind) {
            case MORNING_STAR -> "Tap to hit; hold attack to charge a smash.";
            case SCIMITAR -> "Fast blade that counters after a block.";
            case CLAWS -> "Hold left/right click to auto-attack.";
            case LINKED_CLAWS -> "Linked to the matching main-hand claws.";
            case FLAIL -> "Hold attack to strike every target within 4 blocks.";
            case BATTERING_RAM -> "Hold use to charge with an empty offhand; attack for extra knockback.";
            case BALL_AND_CHAIN -> "Hold attack to keep throwing.";
            case BLADE_STAFF -> "Two-ended blade with timed combat-damage reflection.";
        };
    }
}
