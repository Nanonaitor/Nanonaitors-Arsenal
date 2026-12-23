package com.nanonaitor.arsenal.client;

import com.nanonaitor.arsenal.NanonaitorsArsenal;
import com.nanonaitor.arsenal.config.ArsenalConfig;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.common.config.ConfigElement;
import net.minecraftforge.fml.client.IModGuiFactory;
import net.minecraftforge.fml.client.config.DummyConfigElement.DummyCategoryElement;
import net.minecraftforge.fml.client.config.GuiConfig;
import net.minecraftforge.fml.client.config.IConfigElement;

/**
 * The in-game config menu. It groups the options into short pages that fit the
 * screen; the config file keeps its own sections, so nothing moves there. An
 * option missing from this layout still shows up, on its section's own page.
 */
public final class ArsenalGuiFactory implements IModGuiFactory {
    private static final String KEY = "config.nanonaitors_arsenal.";

    @Override public void initialize(Minecraft minecraft) {}
    @Override public boolean hasConfigGui() { return true; }
    @Override public Set<RuntimeOptionCategoryElement> runtimeGuiCategories() { return Collections.emptySet(); }

    @Override public GuiScreen createConfigGui(GuiScreen parent) {
        return new GuiConfig(parent, new Layout().pages(), NanonaitorsArsenal.MOD_ID, false, false,
            com.nanonaitor.arsenal.Text.of("Nanonaitor's Arsenal - some changes require a restart"));
    }

    private static final class Layout {
        /** Section name (lower case) to its options by name, each removed once placed. */
        private final Map<String, Map<String, IConfigElement>> unplaced = new LinkedHashMap<>();

        Layout() {
            for (IConfigElement section : ConfigElement.from(ArsenalConfig.class).getChildElements()) {
                Map<String, IConfigElement> options = new LinkedHashMap<>();
                for (IConfigElement option : section.getChildElements()) options.put(option.getName(), option);
                unplaced.put(section.getName(), options);
            }
        }

        List<IConfigElement> pages() {
            // First, so these are taken off their weapons' pages: they only change looks.
            List<IConfigElement> looks = join(all("animations"), take("morningStar", "starImprint"), take("flail", "reachRing"), all("sounds"));
            List<IConfigElement> pages = new ArrayList<>(Arrays.asList(
                page("pageWeapons",
                    weapon("morningStar", "fullChargeSeconds", "aimedSmash"),
                    weapon("scimitars", "counterMultiplier", "counterWindowSeconds"),
                    weapon("bladeStaff"),
                    weapon("claws"),
                    weapon("flail", "radius"),
                    weapon("batteringRam", "breakBlocks"),
                    weapon("ballAndChain", "spinBlocks", "windupReach", "throwReachPerCharge")),
                page("pageShields", join(
                    Arrays.asList(page("tartsyShield", all("tartsyShield", "enabled")),
                        page("sunWarBulwark", all("sunWarBulwark", "enabled"))),
                    all("shields"))),
                page("enchantments", join(
                    take("enchantments", "enableAll", "longChainMaxLevel", "rotationForceMaxLevel"),
                    Collections.singletonList(page("pageEnchantmentSwitches", all("enchantments"))))),
                page("pageEffects", join(all("materials"), all("stunned"))),
                page("pageLooks", looks),
                page("worldEquipment", all("worldEquipment", "lootIntegration", "lootReplacementChance",
                    "mobEquipment", "mobReplacementChance", "socketMobEquipment", "unlockRecipesInBook")),
                page("customMaterials", all("customMaterials")),
                page("reskillable", all("reskillable"))));
            for (String section : new ArrayList<>(unplaced.keySet())) {
                List<IConfigElement> rest = all(section);
                if (!rest.isEmpty()) pages.add(page(section, rest));
            }
            return pages;
        }

        /** Enabled, damage and speed first, then the weapon's own options; its effect lists get their own page. */
        private IConfigElement weapon(String section, String... own) {
            List<IConfigElement> options = join(
                take(section, "enabled", "damageMultiplier", "attackSpeedMultiplier"), take(section, own));
            List<IConfigElement> effects = all(section);
            if (!effects.isEmpty()) options.add(page("pageHitEffects", effects));
            return page(section, options);
        }

        private List<IConfigElement> take(String section, String... names) {
            Map<String, IConfigElement> options = unplaced.get(section.toLowerCase(Locale.ROOT));
            List<IConfigElement> taken = new ArrayList<>();
            if (options == null) return taken;
            for (String name : names) {
                IConfigElement option = options.remove(name);
                if (option != null) taken.add(option);
            }
            return taken;
        }

        /** Everything left in a section, these options first. */
        private List<IConfigElement> all(String section, String... first) {
            List<IConfigElement> taken = take(section, first);
            Map<String, IConfigElement> options = unplaced.get(section.toLowerCase(Locale.ROOT));
            if (options != null) {
                taken.addAll(options.values());
                options.clear();
            }
            return taken;
        }

        private static IConfigElement page(String name, IConfigElement... options) {
            return page(name, Arrays.asList(options));
        }

        private static IConfigElement page(String name, List<IConfigElement> options) {
            return new DummyCategoryElement(name, KEY + name, options);
        }

        @SafeVarargs
        private static List<IConfigElement> join(List<IConfigElement>... lists) {
            List<IConfigElement> joined = new ArrayList<>();
            for (List<IConfigElement> list : lists) joined.addAll(list);
            return joined;
        }
    }
}
