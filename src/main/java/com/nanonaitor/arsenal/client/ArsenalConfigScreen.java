package com.nanonaitor.arsenal.client;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.nanonaitor.arsenal.Text;
import com.nanonaitor.arsenal.compat.LevelRequirements;
import com.nanonaitor.arsenal.config.ArsenalClientConfig;
import com.nanonaitor.arsenal.config.ArsenalConfig;
import com.nanonaitor.arsenal.config.CustomMaterials;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.ModLoadingContext;

/**
 * The in-game config menu (Mods > Nanonaitor's Arsenal > Config): the options in
 * short pages. The config files keep their own sections. An option missing from
 * this layout still shows up, on the last page.
 */
final class ArsenalConfigScreen extends Screen {
    /** A page of options and further pages. */
    private record Page(Component title, String hint, List<Object> entries) {}
    private record Option(ForgeConfigSpec spec, String path, Component label) {
        @SuppressWarnings("unchecked")
        ForgeConfigSpec.ConfigValue<Object> value() { return spec.getValues().get(path); }
        ForgeConfigSpec.ValueSpec rule() { return spec.getSpec().get(path); }
    }

    private final Screen parent;
    private final Page page;
    private Options list;

    static void register() {
        ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
            () -> new ConfigScreenHandler.ConfigScreenFactory((minecraft, parent) -> open(parent)));
    }

    static Screen open(Screen parent) { return new ArsenalConfigScreen(parent, new Layout().root()); }

    private ArsenalConfigScreen(Screen parent, Page page) {
        super(page.title);
        this.parent = parent;
        this.page = page;
    }

    @Override protected void init() {
        list = addRenderableWidget(new Options(minecraft));
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose()).bounds(width / 2 - 100, height - 27, 200, 20).build());
    }

    @Override public void tick() {
        for (Row row : list.children()) if (row.widget instanceof EditBox box) box.tick();
    }

    @Override public void onClose() {
        for (Object entry : page.entries) if (entry instanceof Option option) option.spec.save();
        minecraft.setScreen(parent);
    }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partial);
        graphics.drawCenteredString(font, title, width / 2, 8, 0xFFFFFF);
        graphics.drawCenteredString(font, Text.of(page.hint).withStyle(ChatFormatting.GRAY), width / 2, 20, 0xFFFFFF);
        Row row = list.hovered(mouseX, mouseY);
        if (row != null && !row.hint.getString().isEmpty()) setTooltipForNextRenderPass(Tooltip.splitTooltip(minecraft, row.hint));
    }

    private final class Options extends ContainerObjectSelectionList<Row> {
        Options(Minecraft minecraft) {
            super(minecraft, ArsenalConfigScreen.this.width, ArsenalConfigScreen.this.height, 34, ArsenalConfigScreen.this.height - 34, 24);
            for (Object entry : page.entries) addEntry(new Row(entry));
        }
        @Override public int getRowWidth() { return Math.min(400, width - 40); }
        @Override protected int getScrollbarPosition() { return width / 2 + getRowWidth() / 2 + 8; }
        /** The row whose name is under the mouse. */
        Row hovered(int mouseX, int mouseY) {
            Row row = isMouseOver(mouseX, mouseY) ? getEntryAtPosition(mouseX, mouseY) : null;
            return row != null && mouseX < row.widget.getX() ? row : null;
        }
    }

    private final class Row extends ContainerObjectSelectionList.Entry<Row> {
        final Component label, hint;
        final AbstractWidget widget;
        private final Button reset;

        Row(Object entry) {
            if (entry instanceof Page sub) {
                label = null;
                hint = Component.empty();
                widget = Button.builder(sub.title, b -> minecraft.setScreen(new ArsenalConfigScreen(ArsenalConfigScreen.this, sub)))
                    .tooltip(sub.hint.isEmpty() ? null : Tooltip.create(Text.of(sub.hint))).bounds(0, 0, 240, 20).build();
                reset = null;
                return;
            }
            Option option = (Option)entry;
            var value = option.value();
            var rule = option.rule();
            label = option.label;
            String comment = rule.getComment() == null ? "" : rule.getComment();
            hint = rule.getDefault() instanceof List ? Component.literal(comment + "\n").append(Text.of("Separate entries with ;")) : Component.literal(comment);
            if (rule.getDefault() instanceof Boolean) {
                widget = Button.builder(onOff(value.get()), b -> {
                    value.set(!(Boolean)value.get());
                    b.setMessage(onOff(value.get()));
                    refresh();
                }).bounds(0, 0, 110, 20).build();
            } else {
                EditBox box = new EditBox(font, 0, 0, 108, 18, label);
                box.setMaxLength(4096);
                box.setValue(text(value.get()));
                box.moveCursorToStart();
                box.setResponder(typed -> {
                    Object parsed = parse(typed, rule.getDefault());
                    boolean valid = parsed != null && rule.test(parsed);
                    box.setTextColor(valid ? 0xE0E0E0 : 0xFF5555);
                    if (valid) value.set(parsed);
                    refresh();
                });
                widget = box;
            }
            reset = Button.builder(Component.translatable("controls.reset"), b -> {
                value.set(rule.getDefault());
                if (widget instanceof EditBox box) box.setValue(text(rule.getDefault()));
                else widget.setMessage(onOff(rule.getDefault()));
                refresh();
            }).bounds(0, 0, 44, 20).build();
            isDefault = () -> text(value.get()).equals(text(rule.getDefault()));
            refresh();
        }

        private java.util.function.BooleanSupplier isDefault;

        private void refresh() { if (reset != null && isDefault != null) reset.active = !isDefault.getAsBoolean(); }

        @Override public void render(GuiGraphics graphics, int index, int top, int left, int width, int height,
                int mouseX, int mouseY, boolean hovered, float partial) {
            if (reset == null) {
                widget.setPosition(left + (width - widget.getWidth()) / 2, top);
            } else {
                reset.setPosition(left + width - 44, top);
                widget.setPosition(left + width - 44 - 4 - 110 + (widget instanceof EditBox ? 1 : 0), top + (widget instanceof EditBox ? 1 : 0));
                int y = top + 2;
                var lines = font.split(label, width - 166);
                if (lines.size() == 1) y = top + 6;
                for (int i = 0; i < Math.min(2, lines.size()); i++) graphics.drawString(font, lines.get(i), left, y + i * 10, 0xFFFFFF);
                reset.render(graphics, mouseX, mouseY, partial);
            }
            widget.render(graphics, mouseX, mouseY, partial);
        }

        @Override public List<? extends GuiEventListener> children() { return reset == null ? List.of(widget) : List.of(widget, reset); }
        @Override public List<? extends NarratableEntry> narratables() { return reset == null ? List.of(widget) : List.of(widget, reset); }
    }

    private static Component onOff(Object value) {
        return ((Boolean)value ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF).copy()
            .withStyle((Boolean)value ? ChatFormatting.GREEN : ChatFormatting.RED);
    }

    private static String text(Object value) {
        return value instanceof List<?> entries ? entries.stream().map(String::valueOf).collect(Collectors.joining("; ")) : String.valueOf(value);
    }

    /** What was typed, as the option's own type; null when it cannot be one. */
    private static Object parse(String typed, Object like) {
        try {
            if (like instanceof Integer) return Integer.valueOf(typed.trim());
            if (like instanceof Double) return Double.valueOf(typed.trim());
            if (!(like instanceof List<?> entries)) return typed;
            boolean numbers = !entries.isEmpty() && entries.get(0) instanceof Number;
            List<Object> parsed = new ArrayList<>();
            for (String part : typed.split(";")) if (!part.isBlank()) parsed.add(numbers ? (Object)Double.valueOf(part.trim()) : part.trim());
            return parsed;
        } catch (NumberFormatException invalid) {
            return null;
        }
    }

    private static final class Layout {
        private final List<String> placed = new ArrayList<>();

        Page root() {
            List<Object> pages = new ArrayList<>(List.of(
                page("Weapons", "Each weapon's damage, attack speed and own options.",
                    weapon("morning_star", "Morning Star", options("morningStar.fullChargeSeconds", "morningStar.aimedSmash"),
                        "morningStarFracture", "morningStarStun", "livingMorningStar"),
                    weapon("scimitar", "Scimitars", options("scimitars.counterMultiplier", "scimitars.counterWindowSeconds"), "scimitarHitExtra"),
                    weapon("blade_staff", "Blade Staff", List.of(), "bladeStaffReflect"),
                    weapon("claws", "Claws", List.of(), "livingClaws"),
                    weapon("flail", "Flail", List.of(option("reach.flail", "Reach in blocks")), "livingFlail"),
                    weapon("battering_ram", "Battering Ram", options("batteringRam.breakBlocks")),
                    weapon("ball_and_chain", "Ball and Chain", List.of(option("ballAndChain.spinBlocks", "Spinning blocks attacks"),
                        option("reach.ballWindup", "Spin reach in blocks"), option("reach.ballThrowPerCharge", "Throw reach per charge")),
                        "ballPlayerFracture", "livingBallAndChain")),
                page("Shields", "The Tartsy Shield and the Sun-War Bulwark.", option("weapons.tartsy_shield", "Tartsy Shield can be crafted"),
                    option("weapons.sun_war_bulwark", "Sun-War Bulwark can be crafted"), option("effects.tartsyDash", "Tartsy Shield dash effects"),
                    option("compatibility.allowShieldEnchantments", "Allow other mods' shield enchantments")),
                enchantments(),
                page("Material Effects and Stun", "Effects from a weapon's material, and what cannot be stunned.",
                    option("compatibility.matchingArmorBonuses", "Gold and Silver armor set bonuses"),
                    option("effects.venomHit", "Venom weapon effects"), option("effects.icedDragonboneHit", "Iced Dragonbone effects"),
                    option("compatibility.electricChainLightning", "Electric Dragonbone chain lightning"),
                    option("compatibility.chainLightningRange", "Chain lightning range"), option("compatibility.chainLightningDamage", "Chain lightning damage"),
                    option("compatibility.livingEvolutionHealth", "Health a Living weapon needs to evolve"),
                    option("compatibility.parasiteMods", "Mods that count as parasites"),
                    option("compatibility.stunnedEntityBlacklist", "Mobs that cannot be stunned"))));
            pages.add(new Page(name("Looks and Sounds"), "Only change your own game.", rest(ArsenalClientConfig.SPEC)));
            pages.add(page("Loot and Mobs", "How Arsenal weapons appear in the world.",
                options("worldEquipment.lootIntegration", "worldEquipment.lootReplacementChance", "worldEquipment.mobEquipment",
                    "worldEquipment.mobReplacementChance").toArray()));
            pages.add(new Page(name("Custom Materials"), "Your own weapon materials, up to 8. Restart after changes.", rest(CustomMaterials.SPEC)));
            if (LevelRequirements.SPEC.isLoaded() && Minecraft.getInstance().hasSingleplayerServer())
                pages.add(new Page(name("Level Requirements"), "Only with Just Leveling installed. Saved per world.", rest(LevelRequirements.SPEC)));
            List<Object> other = rest(ArsenalConfig.SPEC);
            if (!other.isEmpty()) pages.add(new Page(name("Other"), "", other));
            return new Page(Component.literal("Nanonaitor's Arsenal"), "On a server, the server's own settings apply.", pages);
        }

        private Page enchantments() {
            List<Object> entries = new ArrayList<>(List.of(option("enchantments.enabled", "Arsenal enchantments"),
                option("enchantments.longChainMaxLevel", "Long Chain highest level"), option("enchantments.rotationForceMaxLevel", "Rotation Force highest level")));
            List<Object> switches = new ArrayList<>();
            for (String id : ArsenalConfig.ENCHANTMENTS.keySet()) switches.add(option("enchantments." + id));
            entries.add(new Page(name("Turn Enchantments On or Off"), "", switches));
            return new Page(name("Enchantments"), "On or off, and how high they go.", entries);
        }

        /** Crafting, damage and speed first, then the weapon's own options; its effect lists get their own page. */
        private Page weapon(String id, String title, List<Object> own, String... effects) {
            List<Object> entries = new ArrayList<>(List.of(option("weapons." + id, "Can be crafted"),
                option("weapons.damageMultiplier." + id, "Damage multiplier"), option("weapons.attackSpeedMultiplier." + id, "Attack speed multiplier")));
            entries.addAll(own);
            List<Object> hits = new ArrayList<>();
            for (String effect : effects) hits.add(option("effects." + effect));
            hits.add(option("effects." + id + "Extra", "Extra hit effects"));
            entries.add(new Page(name("Hit Effects"), "Potion effects this weapon applies.", hits));
            return new Page(name(title), "", entries);
        }

        private static Page page(String title, String hint, Object... entries) { return new Page(name(title), hint, List.of(entries)); }

        private List<Object> options(String... paths) {
            return Arrays.stream(paths).map(this::option).collect(Collectors.toCollection(ArrayList::new));
        }

        private Object option(String path) { return option(path, words(path.substring(path.lastIndexOf('.') + 1))); }

        private Object option(String path, String label) {
            placed.add(path);
            return new Option(ArsenalConfig.SPEC, path, name(label));
        }

        /** Every option of this file not placed on a page yet. */
        private List<Object> rest(ForgeConfigSpec spec) {
            List<Object> entries = new ArrayList<>();
            collect(spec, spec.getSpec(), "", entries);
            return entries;
        }

        private void collect(ForgeConfigSpec spec, UnmodifiableConfig section, String prefix, List<Object> entries) {
            for (var entry : section.entrySet()) {
                String path = prefix + entry.getKey();
                if (entry.getRawValue() instanceof UnmodifiableConfig sub) collect(spec, sub, path + ".", entries);
                else if (spec != ArsenalConfig.SPEC || !placed.contains(path)) entries.add(new Option(spec, path, name(words(entry.getKey()))));
            }
        }

        /** Translatable (config.nanonaitors_arsenal.damage_multiplier...), in English without a translation. */
        private static Component name(String english) {
            return Component.translatableWithFallback("config.nanonaitors_arsenal."
                + english.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_"), english);
        }

        /** fullChargeSeconds or long_chain as "Full charge seconds", "Long chain". */
        private static String words(String key) {
            String spaced = key.replace('_', ' ').replaceAll("([a-z])([A-Z])", "$1 $2").toLowerCase(Locale.ROOT);
            return Character.toUpperCase(spaced.charAt(0)) + spaced.substring(1);
        }
    }
}
