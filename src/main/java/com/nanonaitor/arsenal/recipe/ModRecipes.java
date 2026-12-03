package com.nanonaitor.arsenal.recipe;

import com.nanonaitor.arsenal.NanonaitorsArsenal;
import com.nanonaitor.arsenal.compat.ArsenalCompatManager;
import com.nanonaitor.arsenal.item.ItemArsenalWeapon;
import com.nanonaitor.arsenal.item.WeaponTier;
import com.nanonaitor.arsenal.registry.ModContent;
import java.util.Map;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.registries.IForgeRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.oredict.ShapedOreRecipe;
import net.minecraft.init.Items;

@Mod.EventBusSubscriber(modid = NanonaitorsArsenal.MOD_ID)
public final class ModRecipes {
    /** Tiers whose material comes from other mods through the ore dictionary. */
    private static final WeaponTier[] ORE_TIERS = {WeaponTier.SILVER, WeaponTier.BRONZE, WeaponTier.STEEL};
    /** False during the recipe registry event, true for the pass after every mod's init. */
    private static boolean finalPass;

    private ModRecipes() {}
    @SubscribeEvent public static void register(RegistryEvent.Register<IRecipe> event) {
        IForgeRegistry<IRecipe> registry = event.getRegistry();
        ShapedOreRecipe tartsy = new ShapedOreRecipe(
            new ResourceLocation(NanonaitorsArsenal.MOD_ID, "equipment"),
            new ItemStack(ModContent.TARTSY_SHIELD),
            " P ", "PBP", " L ", 'P', "plankWood",
            'B', net.minecraft.init.Blocks.IRON_BLOCK, 'L', Items.LEATHER);
        tartsy.setRegistryName(NanonaitorsArsenal.MOD_ID, "tartsy_shield");
        if (com.nanonaitor.arsenal.config.ContentSwitches.enabled("tartsy_shield")) registry.register(tartsy);
        WeaponTier[] base = {WeaponTier.SILVER, WeaponTier.BRONZE, WeaponTier.STEEL,
            WeaponTier.UMBRIUM, WeaponTier.DRAGONBONE, WeaponTier.DESERT_MYRMEX,
            WeaponTier.JUNGLE_MYRMEX};
        // Each other-mod material on its own: one that is missing pieces only loses its own recipes.
        for (WeaponTier tier : base) optional(tier, () -> registerFamily(registry, tier, false));
        optional(WeaponTier.DESERT_VENOM, () -> registerFamily(registry, WeaponTier.DESERT_VENOM, true));
        optional(WeaponTier.JUNGLE_VENOM, () -> registerFamily(registry, WeaponTier.JUNGLE_VENOM, true));
        optional(WeaponTier.LIVING, () -> registerLiving(registry));
        if (!ArsenalCompatManager.hasDragonForge()) {
            optional(WeaponTier.DRAGONBONE, () -> {
                upgrades(registry, WeaponTier.FLAMED_DRAGONBONE, "iceandfire:fire_dragon_blood");
                upgrades(registry, WeaponTier.ICED_DRAGONBONE, "iceandfire:ice_dragon_blood");
                upgrades(registry, WeaponTier.ELECTRIC_DRAGONBONE, "iceandfire:lightning_dragon_blood");
            });
        }
    }

    private static void optional(WeaponTier tier, Runnable recipes) {
        com.nanonaitor.arsenal.compat.CompatLog.optional(tier.getId() + " weapon recipes", recipes);
    }

    /**
     * Second pass, run from post-initialization. Forge fires the recipe
     * registry event before any mod's init, and some mods (HBM's Nuclear Tech
     * steel, for one) only add their ingots and blocks to the ore dictionary
     * during init. Those tiers had no recipes at all; anything still missing
     * is registered now, and recipes that already exist are left alone.
     */
    public static void registerLateOreRecipes() {
        finalPass = true;
        for (WeaponTier tier : ORE_TIERS) optional(tier, () -> registerFamily(ForgeRegistries.RECIPES, tier, false));
        // Custom materials: crafted like the other material tiers, once every mod's ore entries exist.
        for (WeaponTier tier : WeaponTier.values()) {
            if (tier.isCustom() && ArsenalCompatManager.isTierAvailable(tier)) {
                optional(tier, () -> registerFamily(ForgeRegistries.RECIPES, tier, false));
            }
        }
    }

    private static void registerOnce(IForgeRegistry<IRecipe> registry, IRecipe recipe) {
        if (!registry.containsKey(recipe.getRegistryName())) registry.register(recipe);
    }
    private static void registerFamily(IForgeRegistry<IRecipe> e, WeaponTier t, boolean venom) {
        if (!ArsenalCompatManager.isTierAvailable(t)) return;
        Object m = ingredient(t.getRepairIngredient());
        if (m == null) return;
        Object v = venom && ArsenalCompatManager.hasItem("iceandfire:myrmex_stinger")
            ? ArsenalCompatManager.itemStack("iceandfire:myrmex_stinger") : m;
        recipe(e, "morning_star", t, ModContent.MORNING_STARS,
            venom ? " V " : " M ", venom ? "VMV" : "MMM", " S ",
            'M', m, 'V', v);
        recipe(e, "scimitar", t, ModContent.SCIMITARS, venom?" VM":" MM", "MM ", "S  ", 'M', m, 'V', v);
        recipe(e, "blade_staff", t, ModContent.DOUBLE_BLADED_SCIMITARS,
            venom ? "VM " : "MM ", " S ", venom ? " MV" : " MM",
            'M', m, 'V', v);
        recipe(e, "claws", t, ModContent.CLAWS, venom?"V V":"M M", "MWM", " S ", 'M', m, 'V', v, 'W', "plankWood");
        recipe(e, "flail", t, ModContent.FLAILS, venom?"VM ":"MM ",
            " C ", " S ", 'M', m, 'V', v,
            'C', "chainIron");
        // Heavy weapons cost a full block, like the vanilla tiers. Bronze falls
        // back to a single ingot only in packs that register no bronze block.
        // The ingot fallback waits for the final pass, when a late block is known to be absent.
        Object heavyMaterial = blockIngredient(t);
        if (heavyMaterial == null && t == WeaponTier.BRONZE && finalPass) heavyMaterial = m;
        if (heavyMaterial != null) {
            recipe(e, "battering_ram", t, ModContent.BATTERING_RAMS, venom?" VM":"  M", "LLL", " S ", 'M', heavyMaterial, 'V', v, 'L', "logWood");
            recipe(e, "ball_and_chain", t, ModContent.BALLS_AND_CHAINS,
                "  B", " C ", "C  ", 'B', heavyMaterial,
                'C', "chainIron");
        }
    }
    private static Object blockIngredient(WeaponTier t) {
        String id = t.getId();
        if (t.isCustom()) {
            // ore:ingotX / ore:gemX -> blockX when it exists, otherwise the material itself.
            String repair = t.getRepairIngredient();
            String suffix = repair.startsWith("ore:ingot") ? repair.substring(9)
                : repair.startsWith("ore:gem") ? repair.substring(7) : null;
            if (suffix != null && ArsenalCompatManager.hasOre("block" + suffix)) return "block" + suffix;
            return ingredient(repair);
        }
        if (id.contains("dragonbone")) {
            ItemStack dragonboneBlock = ArsenalCompatManager.itemStack("iceandfire:dragon_bone_block");
            return dragonboneBlock.isEmpty() ? null : dragonboneBlock;
        }
        if (id.contains("desert_venom")) {
            ItemStack cocoon = ArsenalCompatManager.itemStack("iceandfire:desert_myrmex_cocoon");
            return cocoon.isEmpty() ? null : cocoon;
        }
        if (id.contains("jungle_venom")) {
            ItemStack cocoon = ArsenalCompatManager.itemStack("iceandfire:jungle_myrmex_cocoon");
            return cocoon.isEmpty() ? null : cocoon;
        }
        if (id.contains("desert_myrmex")) {
            ItemStack resin = ArsenalCompatManager.itemStack(
                "iceandfire:myrmex_desert_resin_block");
            return resin.isEmpty() ? null : resin;
        }
        if (id.contains("jungle_myrmex")) {
            ItemStack resin = ArsenalCompatManager.itemStack(
                "iceandfire:myrmex_jungle_resin_block");
            return resin.isEmpty() ? null : resin;
        }
        String ore = "block" + Character.toUpperCase(id.charAt(0)) + id.substring(1);
        return ArsenalCompatManager.hasOre(ore) ? ore : null;
    }
    private static void registerLiving(IForgeRegistry<IRecipe> e) {
        WeaponTier t = WeaponTier.LIVING;
        if (!ArsenalCompatManager.isTierAvailable(t)
            || !ArsenalCompatManager.hasItem("srparasites:infectious_blade_fragment")
            || !ArsenalCompatManager.hasItem("srparasites:hardened_bone_handle")
            || !ArsenalCompatManager.hasItem("srparasites:dried_tendons")
            || !ArsenalCompatManager.hasItem("srparasites:vile_shell")) return;
        Object f = ArsenalCompatManager.itemStack("srparasites:infectious_blade_fragment");
        Object c = ArsenalCompatManager.itemStack("srparasites:living_core");
        Object h = ArsenalCompatManager.itemStack("srparasites:hardened_bone_handle");
        Object tendon = ArsenalCompatManager.itemStack("srparasites:dried_tendons");
        Object shell = ArsenalCompatManager.itemStack("srparasites:vile_shell");
        living(e, "morning_star", ModContent.MORNING_STARS.get(t), " F ", "FCF", " H ", f,c,h);
        living(e, "scimitar", ModContent.SCIMITARS.get(t), " FF", "FC ", "H  ", f,c,h);
        living(e, "blade_staff", ModContent.DOUBLE_BLADED_SCIMITARS.get(t),
            "FF ", " H ", " FF", f,c,h);
        living(e, "claws", ModContent.CLAWS.get(t), "F F", "FCF", " H ", f,c,h);
        living(e, "flail", ModContent.FLAILS.get(t), "FC ", " T ", " H ", f,c,h, 'T',tendon);
        living(e, "battering_ram", ModContent.BATTERING_RAMS.get(t), "  C", "VVV", " H ", f,c,h, 'V',shell);
        ItemStack bolsterHusk = ArsenalCompatManager.itemStack(
            "srparasites:ada_bolster_drop");
        if (!bolsterHusk.isEmpty() && c instanceof ItemStack
            && !((ItemStack) c).isEmpty()) {
            recipe(e, "ball_and_chain", t, ModContent.BALLS_AND_CHAINS,
                " HC", " TH", "T  ", 'C', c, 'H', bolsterHusk,
                'T', tendon);
        }
    }
    private static void living(IForgeRegistry<IRecipe> e, String family,
                               ItemArsenalWeapon out, String a,String b,String c,
                               Object f,Object core,Object handle,Object... extraKeys) {
        if (!com.nanonaitor.arsenal.config.ContentSwitches.enabled(family)) return;
        java.util.List<Object> args = new java.util.ArrayList<>();
        args.add(a); args.add(b); args.add(c);
        addLivingIngredient(args, a,b,c, 'F',f);
        addLivingIngredient(args, a,b,c, 'C',core);
        addLivingIngredient(args, a,b,c, 'H',handle);
        for (int i=0; i<extraKeys.length; i+=2) {
            addLivingIngredient(args, a,b,c, (Character)extraKeys[i], extraKeys[i+1]);
        }
        ShapedOreRecipe r = new ShapedOreRecipe(new ResourceLocation(NanonaitorsArsenal.MOD_ID,"compat"),
            new ItemStack(out), args.toArray());
        r.setRegistryName(NanonaitorsArsenal.MOD_ID, family + "_living"); registerOnce(e, r);
    }
    private static void addLivingIngredient(java.util.List<Object> args,
                                            String a,String b,String c,char symbol,Object ingredient) {
        if (a.indexOf(symbol)<0 && b.indexOf(symbol)<0 && c.indexOf(symbol)<0) return;
        args.add(symbol);
        args.add(ingredient);
    }
    private static void upgrades(IForgeRegistry<IRecipe> e, WeaponTier target, String blood) {
        if (!ArsenalCompatManager.isTierAvailable(target)) return;
        upgrade(e,"morning_star",ModContent.MORNING_STARS,target,blood);
        upgrade(e,"scimitar",ModContent.SCIMITARS,target,blood);
        upgrade(e,"claws",ModContent.CLAWS,target,blood);
        upgrade(e,"flail",ModContent.FLAILS,target,blood);
        upgrade(e,"battering_ram",ModContent.BATTERING_RAMS,target,blood);
        upgrade(e,"ball_and_chain",ModContent.BALLS_AND_CHAINS,target,blood);
        upgrade(e,"blade_staff",ModContent.DOUBLE_BLADED_SCIMITARS,target,blood);
    }
    private static <T extends ItemArsenalWeapon> void upgrade(IForgeRegistry<IRecipe> e,
            String family, Map<WeaponTier,T> map, WeaponTier target, String blood) {
        if (!com.nanonaitor.arsenal.config.ContentSwitches.enabled(family)) return;
        ArsenalUpgradeRecipe r = new ArsenalUpgradeRecipe(map.get(WeaponTier.DRAGONBONE), map.get(target), blood);
        r.setRegistryName(NanonaitorsArsenal.MOD_ID, family + "_" + target.getId()); registerOnce(e, r);
    }
    private static <T extends ItemArsenalWeapon> void recipe(IForgeRegistry<IRecipe> e,
            String family, WeaponTier t, Map<WeaponTier,T> map, String a,String b,String c,Object... keys) {
        if (!com.nanonaitor.arsenal.config.ContentSwitches.enabled(family)) return;
        java.util.List<Object> args = new java.util.ArrayList<>();
        args.add(a);args.add(b);args.add(c);
        for (int i=0;i<keys.length;i+=2) {
            char key=(Character)keys[i]; if (a.indexOf(key)<0 && b.indexOf(key)<0 && c.indexOf(key)<0) continue;
            args.add(key);args.add(keys[i+1]);
        }
        if (a.indexOf('S') >= 0 || b.indexOf('S') >= 0 || c.indexOf('S') >= 0) {
            args.add('S');args.add("blade_staff".equals(family) ? poleIngredient(t) : handleIngredient(t));
        }
        ShapedOreRecipe r = new ShapedOreRecipe(new ResourceLocation(NanonaitorsArsenal.MOD_ID,"compat"),
            new ItemStack(map.get(t)), args.toArray());
        r.setRegistryName(NanonaitorsArsenal.MOD_ID, family + "_" + t.getId()); registerOnce(e, r);
    }
    private static Object handleIngredient(WeaponTier tier) {
        if (tier.isMyrmex()) {
            ItemStack witherbone = ArsenalCompatManager.itemStack(
                "spartanfire:witherbone_handle");
            if (!witherbone.isEmpty()) return witherbone;
        }
        return "handleWeapon";
    }
    /** The Blade Staff is long-hafted: Spartan's Pole (or Witherbone Pole) when present, else a stick. */
    private static Object poleIngredient(WeaponTier tier) {
        if (tier.isMyrmex()) {
            ItemStack witherbone = ArsenalCompatManager.itemStack(
                "spartanfire:witherbone_pole");
            if (!witherbone.isEmpty()) return witherbone;
        }
        return "poleWeapon";
    }
    private static Object ingredient(String descriptor) {
        if (descriptor.startsWith("ore:")) return descriptor.substring(4);
        ItemStack stack=ArsenalCompatManager.itemStack(descriptor); return stack.isEmpty()?null:stack;
    }
}
