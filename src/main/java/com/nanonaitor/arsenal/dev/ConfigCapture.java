package com.nanonaitor.arsenal.dev;

import com.nanonaitor.arsenal.NanonaitorsArsenal;
import com.nanonaitor.arsenal.client.ArsenalGuiFactory;
import java.io.File;
import java.lang.reflect.Field;
import java.util.ArrayDeque;
import java.util.Deque;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.ScreenShotHelper;
import net.minecraftforge.fml.client.config.GuiConfig;
import net.minecraftforge.fml.client.config.GuiConfigEntries;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;

/** DEVELOPMENT ONLY: photographs every page of the config menu, then closes the game. */
@Mod.EventBusSubscriber(modid = NanonaitorsArsenal.MOD_ID, value = Side.CLIENT)
public final class ConfigCapture {
    private static final Deque<GuiScreen> PAGES = new ArrayDeque<>();
    private static Boolean active;
    private static GuiScreen page;
    private static int ticks, number;

    private ConfigCapture() {}

    @SubscribeEvent
    public static void onRender(TickEvent.RenderTickEvent event) throws Exception {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (active == null) active = new File(mc.mcDataDir, "config/nanonaitors_arsenal_config_capture.txt").exists();
        if (!active) return;
        if (page == null) {
            if (!(mc.currentScreen instanceof GuiMainMenu) || ++ticks < 20) return;
            PAGES.add(new ArsenalGuiFactory().createConfigGui(mc.currentScreen));
            next(mc);
            return;
        }
        if (++ticks < 8) return;
        GuiConfig gui = (GuiConfig) page;
        File out = new File(mc.mcDataDir, "config-pages");
        out.mkdirs();
        String name = String.format("%02d %s", number++, gui.titleLine2 == null ? "main" : gui.titleLine2).replaceAll("[^A-Za-z0-9 -]+", "-");
        ImageIO.write(ScreenShotHelper.createScreenshot(mc.displayWidth, mc.displayHeight, mc.getFramebuffer()), "png", new File(out, name + ".png"));
        NanonaitorsArsenal.LOGGER.info("cfg {}: {} rows, scroll {}", name, gui.entryList.listEntries.size(), gui.entryList.getMaxScroll());
        Field child = GuiConfigEntries.CategoryEntry.class.getDeclaredField("childScreen");
        child.setAccessible(true);
        for (GuiConfigEntries.IConfigEntry entry : gui.entryList.listEntries) {
            NanonaitorsArsenal.LOGGER.info("cfg   {} [{}]", entry.getName(), entry.getConfigElement().getLanguageKey());
            if (entry instanceof GuiConfigEntries.CategoryEntry) PAGES.add((GuiScreen) child.get(entry));
        }
        next(mc);
    }

    /** Changes one nested option the way a player would and presses Done. */
    private static void checkSaving(Minecraft mc) {
        GuiConfig root = (GuiConfig) new ArsenalGuiFactory().createConfigGui(null);
        mc.displayGuiScreen(root);
        boolean before = com.nanonaitor.arsenal.config.ArsenalConfig.batteringRam.breakBlocks;
        NanonaitorsArsenal.LOGGER.info("cfg changed option found: {}", toggle(root, "breakBlocks"));
        root.entryList.saveConfigElements();
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(
            new net.minecraftforge.fml.client.event.ConfigChangedEvent.OnConfigChangedEvent(NanonaitorsArsenal.MOD_ID, null, false, false));
        NanonaitorsArsenal.LOGGER.info("cfg saving through nested pages: breakBlocks {} -> {}", before,
            com.nanonaitor.arsenal.config.ArsenalConfig.batteringRam.breakBlocks);
    }

    private static boolean toggle(GuiConfig gui, String name) {
        for (GuiConfigEntries.IConfigEntry entry : gui.entryList.listEntries) {
            if (entry.getName().equals(name) || entry.getConfigElement().getName().equals(name)) {
                ((GuiConfigEntries.ButtonEntry) entry).valueButtonPressed(0);
                return true;
            }
            if (entry instanceof GuiConfigEntries.CategoryEntry) {
                try {
                    Field child = GuiConfigEntries.CategoryEntry.class.getDeclaredField("childScreen");
                    child.setAccessible(true);
                    GuiConfig page = (GuiConfig) child.get(entry);
                    page.setWorldAndResolution(Minecraft.getMinecraft(), 427, 240);
                    if (toggle(page, name)) return true;
                } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
            }
        }
        return false;
    }

    private static void next(Minecraft mc) {
        ticks = 0;
        page = PAGES.poll();
        if (page == null) {
            checkSaving(mc);
            active = false;
            mc.shutdown();
        } else {
            mc.displayGuiScreen(page);
        }
    }
}
