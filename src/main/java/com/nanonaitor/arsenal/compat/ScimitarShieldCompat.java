package com.nanonaitor.arsenal.compat;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Enchantments;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.util.DamageSource;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.Loader;

/** Uses ShieldBreak's live settings and the stronger matching Spartan shield. */
public final class ScimitarShieldCompat {
    private ScimitarShieldCompat() {}
    public static boolean isPair(EntityPlayer player) {
        return player.getHeldItemMainhand().getItem() instanceof com.nanonaitor.arsenal.item.ItemScimitar
            && player.getHeldItemOffhand().getItem() instanceof com.nanonaitor.arsenal.item.ItemScimitar;
    }
    public static boolean disabled(EntityPlayer player) {
        return isPair(player) && (player.getCooldownTracker().hasCooldown(player.getHeldItemMainhand().getItem())
            || player.getCooldownTracker().hasCooldown(player.getHeldItemOffhand().getItem()));
    }
    public static boolean isGuarding(EntityPlayer player) {
        return isPair(player) && !disabled(player) && player.isHandActive()
            && player.getActiveItemStack().getItem() instanceof com.nanonaitor.arsenal.item.ItemScimitar;
    }
    /** Guard break: Endure may resist it outright and shortens it when it lands. */
    public static void disable(EntityPlayer player, int ticks) {
        int endure=endureLevel(player);
        if(endure>0 && player.getRNG().nextFloat()<.25F*endure)return;
        startCooldown(player, Math.max(1,Math.round(ticks*(1.0F-.25F*endure))));
    }
    /** Puts both scimitars on cooldown and drops the guard, with no Endure roll. */
    public static void startCooldown(EntityPlayer player, int ticks) {
        player.getCooldownTracker().setCooldown(player.getHeldItemMainhand().getItem(), ticks);
        player.getCooldownTracker().setCooldown(player.getHeldItemOffhand().getItem(), ticks);
        player.resetActiveHand();
    }
    private static int endureLevel(EntityPlayer player) {
        return Math.min(2,com.nanonaitor.arsenal.config.ContentSwitches.enabledEnchantmentLevel(
            com.nanonaitor.arsenal.registry.ModContent.ENDURE,player.getHeldItemMainhand())
            + com.nanonaitor.arsenal.config.ContentSwitches.enabledEnchantmentLevel(
                com.nanonaitor.arsenal.registry.ModContent.ENDURE,player.getHeldItemOffhand()));
    }
    public static int bashCooldown() {
        if (!Loader.isModLoaded("spartanshields")) return 30;
        try { return Class.forName("com.oblivioussp.spartanshields.util.ConfigHandler").getField("cooldownShieldBash").getInt(null); }
        catch (ReflectiveOperationException | LinkageError | RuntimeException e) { return 30; }
    }
    public static boolean bashEnabled() {
        if (!Loader.isModLoaded("spartanshields")) return true;
        try { return !Class.forName("com.oblivioussp.spartanshields.util.ConfigHandler").getField("disableShieldBash").getBoolean(null); }
        catch (ReflectiveOperationException | LinkageError | RuntimeException e) { return true; }
    }
    // ShieldBreak's config object is read through reflection, resolved once.
    // If its API differs, the scimitar guard keeps working on Arsenal's own
    // defaults instead of crashing the attack handler.
    private static java.lang.reflect.Field shieldBreakServer;
    private static boolean shieldBreakUnavailable;
    private static final java.util.Map<String, java.lang.reflect.Field> SETTING_FIELDS =
        new java.util.concurrent.ConcurrentHashMap<>();
    private static Object settings() {
        if (shieldBreakUnavailable || !Loader.isModLoaded("shieldbreak")) return null;
        try {
            if (shieldBreakServer == null)
                shieldBreakServer = Class.forName("shieldbreak.handlers.ModConfig").getField("server");
            return shieldBreakServer.get(null);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            shieldBreakUnavailable = true;
            CompatLog.warnOnce("shieldbreak-config", "ShieldBreak's configuration API is not the expected one.", e);
            return null;
        }
    }
    private static double number(Object config, String field, double fallback) {
        if (config == null) return fallback;
        try {
            java.lang.reflect.Field resolved = SETTING_FIELDS.get(field);
            if (resolved == null) {
                resolved = config.getClass().getField(field);
                SETTING_FIELDS.put(field, resolved);
            }
            return ((Number)resolved.get(config)).doubleValue();
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            CompatLog.warnOnce("shieldbreak-" + field, "ShieldBreak setting " + field + " could not be read.", e);
            return fallback;
        }
    }
    public static int raiseDelay() { return (int)number(settings(), "shieldRaiseTickDelay", 2); }
    public static ItemStack referenceShield(com.nanonaitor.arsenal.item.WeaponTier tier) {
        String material=shieldMaterial(tier.getId());
        Item shield=Item.REGISTRY.getObject(new ResourceLocation("spartanshields","shield_basic_"+material));
        if(shield==null || shield==net.minecraft.init.Items.AIR) {
            String fallback=tier.getMaterial().getHarvestLevel()>=3?"diamond":
                tier.getMaterial().getHarvestLevel()>=2?"iron":material;
            shield=Item.REGISTRY.getObject(new ResourceLocation("spartanshields","shield_basic_"+fallback));
        }
        return new ItemStack(shield==null || shield==net.minecraft.init.Items.AIR?net.minecraft.init.Items.SHIELD:shield);
    }
    public static String shieldMaterial(String tier) {
        switch(tier) {
            case "wood":case "stone":case "gold":case "iron":case "diamond":
            case "silver":case "bronze":case "steel":return tier;
            case "umbrium":case "desert_myrmex":case "jungle_myrmex":
            case "desert_venom":case "jungle_venom":return "iron";
            default:return "diamond";
        }
    }
    public static void blocked(EntityPlayer player, DamageSource source, float amount) {
        if (player.world.isRemote) return;
        Object config = settings();
        if(!isPair(player))return;
        ItemStack main=referenceShield(((com.nanonaitor.arsenal.item.ItemScimitar)player.getHeldItemMainhand().getItem()).getTier());
        ItemStack off=referenceShield(((com.nanonaitor.arsenal.item.ItemScimitar)player.getHeldItemOffhand().getItem()).getTier());
        ItemStack reference=main.getMaxDamage()>=off.getMaxDamage()?main:off;
        double protection = Math.max(number(config,"damageMinimumThreshold",1),
            Math.min(number(config,"damageMaximumThreshold",20),reference.getMaxDamage()/number(config,"damageDurabilityScaling",100)));
        EntityLivingBase attacker = source.getTrueSource() instanceof EntityLivingBase
            ? (EntityLivingBase)source.getTrueSource() : null;
        boolean parry = player.getItemInUseMaxCount() < raiseDelay() + number(config,"parryTickRange",10);
        int cooldown = 0;
        if (attacker != null) {
            ItemStack weapon = attacker.getHeldItemMainhand();
            if (!weapon.isEmpty() && weapon.getItem().canDisableShield(weapon,reference,player,attacker)
                && player.getRNG().nextFloat() < number(config,"shieldBypassChance",0.25)
                    + EnchantmentHelper.getEnchantmentLevel(Enchantments.EFFICIENCY,weapon)*0.05)
                cooldown = (int)number(config,"shieldBypassCooldown",100);
        }
        if (cooldown == 0 && !parry && amount > protection) {
            cooldown = (int)Math.max(number(config,"cooldownTicksMinimum",5),Math.min(
                number(config,"cooldownTicksMaximum",60),(amount-protection)*number(config,"cooldownTicksScaling",10)));
        }
        if (cooldown > 0) {
            disable(player,cooldown);
            player.world.setEntityState(player,(byte)30);
        } else player.world.playSound(null,player.posX,player.posY,player.posZ,
            SoundEvents.ITEM_SHIELD_BLOCK,player.getSoundCategory(),1.0F,parry?0.8F:1.0F);
        if (attacker != null && !source.isProjectile()) {
            float power=(float)number(config,cooldown>0?"knockbackBreak":parry?"knockbackParry":"knockbackNormal",0.5);
            attacker.knockBack(player,power,player.posX-attacker.posX,player.posZ-attacker.posZ);
            if (config != null && (cooldown>0 || parry)) applyEffects(config,attacker,player,cooldown==0);
        }
    }
    private static void applyEffects(Object config, EntityLivingBase attacker, EntityPlayer defender, boolean parry) {
        try {
            String suffix=parry?"Parry":"Break";
            for (String who:new String[]{"Attacker","Defender"}) {
                Object list=config.getClass().getMethod("getEffect"+who+suffix).invoke(config);
                if (!(list instanceof Iterable)) continue;
                for(Object effect:(Iterable<?>)list) {
                    Class<?> type=effect.getClass();
                    net.minecraft.potion.Potion potion=(net.minecraft.potion.Potion)type.getMethod("getPotion").invoke(effect);
                    int duration=((Number)type.getMethod("getDuration").invoke(effect)).intValue();
                    int amp=((Number)type.getMethod("getAmplifier").invoke(effect)).intValue();
                    (who.equals("Attacker")?attacker:defender).addPotionEffect(new net.minecraft.potion.PotionEffect(potion,duration,amp));
                }
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            CompatLog.warnOnce("shieldbreak-effects", "ShieldBreak parry/break effects could not be read.", e);
        }
    }
}
