package com.nanonaitor.arsenal.item;

import com.nanonaitor.arsenal.NanonaitorsArsenal;
import com.nanonaitor.arsenal.client.ArsenalTooltip;
import java.util.List;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;

public final class ItemBallAndChain extends ItemArsenalWeapon {
    public ItemBallAndChain(WeaponTier tier) {
        super(tier, "ball_and_chain", 3.0D + tier.getMaterial().getAttackDamage(), -3.5D,
            HEAVY_DURABILITY_SCALE);
        addPropertyOverride(new ResourceLocation(NanonaitorsArsenal.MOD_ID, "swinging"),
            (stack, world, entity) -> isActivelySwinging(stack, entity) ? 1.0F : 0.0F);
        addPropertyOverride(new ResourceLocation(NanonaitorsArsenal.MOD_ID, "animation_part"),
            (stack, world, entity) -> stack.hasTagCompound()
                ? stack.getTagCompound().getInteger("ArsenalAnimationPart") : 0.0F);
    }

    private static boolean isActivelySwinging(ItemStack stack, EntityLivingBase entity) {
        return entity != null
            && entity.getHeldItemMainhand().getItem() == stack.getItem()
            && com.nanonaitor.arsenal.data.TransientData.of(entity).getBoolean("ArsenalBallAndChainActive");
    }

    @Override
    public int getMaxItemUseDuration(ItemStack stack) {
        return 72000;
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack held = player.getHeldItem(hand);
        if(player.getCooldownTracker().hasCooldown(this))return new ActionResult<>(EnumActionResult.PASS,held);
        // Held: spins the ball, which takes both hands.
        if (hand != EnumHand.MAIN_HAND || !player.getHeldItemOffhand().isEmpty())
            return new ActionResult<>(EnumActionResult.PASS, held);
        player.setActiveHand(hand);
        return new ActionResult<>(EnumActionResult.SUCCESS, held);
    }

    @Override
    public boolean onLeftClickEntity(ItemStack stack, EntityPlayer player, Entity entity) {
        return true;
    }

    @Override
    public void addInformation(ItemStack stack, World world, List<String> tooltip,
                               ITooltipFlag flag) {
        if (!ArsenalTooltip.begin(tooltip, TextFormatting.GOLD,
                "Attack to throw; attack again as it returns.")) return;
        tooltip.add(TextFormatting.GRAY + "Well-timed hits throw farther.");
        tooltip.add(TextFormatting.GRAY + (com.nanonaitor.arsenal.config.ArsenalConfig.ballAndChain.spinBlocks
            ? "Hold use to spin it: charges damage, blocks attacks."
            : "Hold use to spin it: charges damage."));
        tooltip.add(TextFormatting.GRAY + "Smashes projectiles in its path.");
        tooltip.add(TextFormatting.RED + "Two-Handed");
    }

}
