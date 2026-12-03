package com.nanonaitor.arsenal.dev;

import com.nanonaitor.arsenal.NanonaitorsArsenal;
import com.nanonaitor.arsenal.client.pose.WeaponPoses;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.fml.relauncher.Side;

/**
 * DEVELOPMENT ONLY. Not included in release jars (see build.gradle).
 *
 * When config/nanonaitors_arsenal_pose_capture.txt exists, this opens a flat
 * creative test world, poses the player with each Arsenal weapon in each
 * animation state, photographs a front and a side view, writes one labelled
 * contact sheet per weapon to arsenal-pose-capture/, then closes the game.
 */
@Mod.EventBusSubscriber(modid = NanonaitorsArsenal.MOD_ID, value = Side.CLIENT)
public final class PoseCapture {
    private static final String MARKER = "config/nanonaitors_arsenal_pose_capture.txt";
    private static final String WORLD = "arsenal_pose_capture";
    private static final float[] VIEWS = {25.0F, 90.0F};
    private static final String[] VIEW_NAMES = {"front", "side"};
    private static final int CELL_W = 340, CELL_H = 370, LABEL_H = 22;

    private static Boolean active;
    private static boolean launched;
    private static int worldTicks;
    private static int shotIndex = -1;
    private static int view;
    private static int waitTicks;
    private static boolean captureNow;
    private static final List<Shot> SHOTS = new ArrayList<>();
    private static final Map<String, List<BufferedImage[]>> SHEETS = new LinkedHashMap<>();
    private static final Map<String, List<String>> LABELS = new LinkedHashMap<>();
    private static BufferedImage[] currentRow;

    private PoseCapture() {}

    private static final class Shot {
        final String sheet, label, main, off;
        final Consumer<WeaponPoses.Input> override;
        /** Hand to actually raise (so blocking item models are used), or null. */
        net.minecraft.util.EnumHand raise;
        /** Exact arm angles to force (calibration shots), or null. */
        float[] angles;
        /** Puts the player in a real attack state every tick (wind-up, throw, orbit), or null. */
        Consumer<EntityPlayer> live;
        /** Shoot from the first-person view instead of the orbiting third-person one. */
        boolean firstPerson;
        /** Camera pitch for this shot (null = level). */
        Float pitch;
        /** Ticks the shot runs before its first picture. */
        int wait = 8;
        Shot(String sheet, String label, String main, String off, Consumer<WeaponPoses.Input> override) {
            this.sheet = sheet; this.label = label; this.main = main; this.off = off; this.override = override;
        }
    }

    private static Shot add(String sheet, String label, String main, String off,
                            Consumer<WeaponPoses.Input> override) {
        Shot shot = new Shot(sheet, label, main, off, override);
        SHOTS.add(shot);
        return shot;
    }

    private static void calibration(String label, float... angles) {
        add("calibration", label, "minecraft:stick", "minecraft:stick", in -> {}).angles = angles;
    }

    /** Marker text "r11": only this round's new visuals. */
    private static boolean focusRound11() {
        try {
            return new String(java.nio.file.Files.readAllBytes(new File(Minecraft.getMinecraft().mcDataDir, MARKER).toPath()),
                java.nio.charset.StandardCharsets.UTF_8).contains("r11");
        } catch (Exception e) {
            return false;
        }
    }

    private static void buildRound11() {
        String scimitar = NanonaitorsArsenal.MOD_ID + ":scimitar_iron";
        for (float phase : new float[] {0.2F, 0.35F, 0.5F}) {
            add("round11", "scimitar swing " + Math.round(phase * 100) + "% (air lines)", scimitar, null, in -> {})
                .live = p -> com.nanonaitor.arsenal.client.pose.AttackTiming.debugPhase = phase;
        }
        add("round11", "dual scimitars swing 35%", scimitar, scimitar, in -> {})
            .live = p -> com.nanonaitor.arsenal.client.pose.AttackTiming.debugPhase = 0.35F;
        for (float phase : new float[] {0.3F, 0.6F}) {
            add("round11", "bash " + Math.round(phase * 100) + "%, guard already dropped", scimitar, scimitar, in -> {})
                .live = p -> com.nanonaitor.arsenal.client.pose.ScimitarBash.debugPhase = phase;
        }
        add("round11", "enchanted ball wind-up (glint)", NanonaitorsArsenal.MOD_ID + ":ball_and_chain_iron#ench", null,
            in -> in.active = false)
            .live = p -> com.nanonaitor.arsenal.client.BallAndChainAnimationHandler.debugSpin(p, Math.PI / 2.0D);
        add("round11", "enchanted flail spin (glint)", NanonaitorsArsenal.MOD_ID + ":flail_iron#ench", null, in -> {})
            .live = p -> com.nanonaitor.arsenal.client.FlailAnimationHandler.debugOrbit(p, Math.PI / 2.0D);
        add("round11", "chain blocks + chain item held", NanonaitorsArsenal.MOD_ID + ":iron_chain", null, in -> {})
            .live = PoseCapture::placeChains;
        add("round11", "armour-break icon", NanonaitorsArsenal.MOD_ID + ":ball_and_chain_iron", null, in -> {})
            .live = p -> com.nanonaitor.arsenal.client.ArsenalClientFx.receive(
                com.nanonaitor.arsenal.network.ArsenalFxMessage.ARMOR_BREAK, p.getEntityId(), 200);
        Shot first = add("round11", "first person chain item", NanonaitorsArsenal.MOD_ID + ":iron_chain", null, in -> {});
        first.firstPerson = true;
    }

    private static boolean chainsPlaced;

    private static void placeChains(EntityPlayer player) {
        if (chainsPlaced) return;
        chainsPlaced = true;
        MinecraftServer server = Minecraft.getMinecraft().getIntegratedServer();
        server.addScheduledTask(() -> {
            net.minecraft.world.World world = server.getWorld(0);
            net.minecraft.block.state.IBlockState chain = com.nanonaitor.arsenal.registry.ModContent.IRON_CHAIN.getDefaultState();
            for (int y = 4; y <= 6; y++) world.setBlockState(new net.minecraft.util.math.BlockPos(-1, y, -1), chain);
            world.setBlockState(new net.minecraft.util.math.BlockPos(1, 5, -1), chain.withProperty(
                com.nanonaitor.arsenal.block.BlockIronChain.AXIS, net.minecraft.util.EnumFacing.Axis.X));
        });
    }

    private static boolean focus(String round) {
        try {
            return new String(java.nio.file.Files.readAllBytes(new File(Minecraft.getMinecraft().mcDataDir, MARKER).toPath()),
                java.nio.charset.StandardCharsets.UTF_8).contains(round);
        } catch (Exception e) {
            return false;
        }
    }

    /** Ram swing and custom materials ("copper" and "amethyst" must be in the test config). */
    private static void buildRound12() {
        String ram = NanonaitorsArsenal.MOD_ID + ":battering_ram_iron";
        for (float phase : new float[] {0.15F, 0.3F, 0.45F, 0.6F, 0.8F}) {
            add("round12", "ram swing " + Math.round(phase * 100) + "%", ram, null,
                in -> { in.active = false; in.attackPhase = phase; });
        }
        String m = NanonaitorsArsenal.MOD_ID + ":";
        for (String tier : new String[] {"copper", "amethyst"}) {
            add("round12", tier + " morning star + scimitar", m + "morning_star_" + tier, m + "scimitar_" + tier, in -> {});
            add("round12", tier + " ball wind-up", m + "ball_and_chain_" + tier, null, in -> in.active = false)
                .live = p -> com.nanonaitor.arsenal.client.BallAndChainAnimationHandler.debugSpin(p, Math.PI / 2.0D);
            add("round12", tier + " flail spin", m + "flail_" + tier, null, in -> {})
                .live = p -> com.nanonaitor.arsenal.client.FlailAnimationHandler.debugOrbit(p, Math.PI / 2.0D);
            add("round12", tier + " ram + claws", m + "battering_ram_" + tier, null, in -> in.active = false);
            add("round12", tier + " claws pair", m + "claws_" + tier, m + "linked_claw_" + tier, in -> in.attackPhase = -1);
            add("round12", tier + " blade staff", m + "blade_staff_" + tier, null, in -> { in.active = false; in.attackPhase = -1; });
        }
    }

    /**
     * Callable Horses' area check, as it posts it: an attack on the player's own
     * horse moved onto the player. Logs whether anything cancels it per weapon,
     * plus a real attack two blocks away as the control.
     */
    private static void buildRound13() {
        String m = NanonaitorsArsenal.MOD_ID + ":";
        String[][] loadouts = {
            {m + "flail_iron", null}, {m + "ball_and_chain_iron", null}, {m + "morning_star_iron", null},
            {m + "claws_iron", m + "linked_claw_iron"}, {m + "battering_ram_iron", null},
            {m + "blade_staff_iron", null}, {m + "scimitar_iron", m + "scimitar_iron"},
            {null, m + "sun_war_bulwark"}, {m + "sun_war_bulwark", null}, {"minecraft:iron_sword", null}};
        for (String[] loadout : loadouts) {
            final String label = (loadout[0] == null ? "-" : loadout[0]) + " + " + (loadout[1] == null ? "-" : loadout[1]);
            add("round13", "horse call check: " + label, loadout[0], loadout[1], in -> {}).live = p -> horseCallCheck(label);
        }
    }

    private static String lastCheck;

    private static void horseCallCheck(String label) {
        if (label.equals(lastCheck)) return;
        lastCheck = label;
        MinecraftServer server = Minecraft.getMinecraft().getIntegratedServer();
        java.util.UUID id = Minecraft.getMinecraft().player.getUniqueID();
        server.addScheduledTask(() -> {
            EntityPlayerMP player = server.getPlayerList().getPlayerByUUID(id);
            if (player == null) return;
            net.minecraft.entity.passive.EntityHorse horse = new net.minecraft.entity.passive.EntityHorse(player.world);
            horse.setPosition(player.posX, player.posY, player.posZ);
            boolean attackCanceled = net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(
                new net.minecraftforge.event.entity.player.AttackEntityEvent(player, horse));
            boolean interactCanceled = net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(
                new net.minecraftforge.event.entity.player.PlayerInteractEvent.EntityInteract(player,
                    net.minecraft.util.EnumHand.MAIN_HAND, horse));
            horse.setPosition(player.posX + 2.0D, player.posY, player.posZ);
            boolean realCanceled = net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(
                new net.minecraftforge.event.entity.player.AttackEntityEvent(player, horse));
            NanonaitorsArsenal.LOGGER.info("horse-call-check [{}] holding {} / {}: area check attack canceled={} interact canceled={} | real attack 2 blocks away canceled={}",
                label, player.getHeldItemMainhand().getItem().getRegistryName(), player.getHeldItemOffhand().getItem().getRegistryName(),
                attackCanceled, interactCanceled, realCanceled);
        });
    }

    /** Quark Ancient Tome applied by right-click (RLTweaker alternate behaviour), per weapon. */
    private static void buildRound14() {
        String m = NanonaitorsArsenal.MOD_ID + ":";
        String[] mains = {m + "morning_star_iron", m + "flail_iron", m + "ball_and_chain_iron", m + "claws_iron",
            m + "battering_ram_iron", m + "blade_staff_iron", m + "scimitar_iron", m + "sun_war_bulwark",
            m + "tartsy_shield", "minecraft:iron_sword"};
        for (String main : mains) {
            add("round14", "tome on " + main, main + "#unbreaking3", "quark:ancient_tome#tome", in -> {})
                .live = p -> tomeCheck(main);
        }
    }

    private static int tomeTicks;
    private static String tomeShot;

    private static void tomeCheck(String main) {
        Minecraft mc = Minecraft.getMinecraft();
        if (!main.equals(tomeShot)) { tomeShot = main; tomeTicks = 0; }
        int key = mc.gameSettings.keyBindUseItem.getKeyCode();
        tomeTicks++;
        if (tomeTicks == 3) {
            NanonaitorsArsenal.LOGGER.info("tome-check [{}] Arsenal swallows a mouse right-click: {}", main,
                com.nanonaitor.arsenal.client.ModernWeaponInputHandler.debugMorningStarBlocksRightClick(mc.player));
            net.minecraft.client.settings.KeyBinding.setKeyBindState(key, true);
            net.minecraft.client.settings.KeyBinding.onTick(key);
        }
        if (tomeTicks == 4) net.minecraft.client.settings.KeyBinding.setKeyBindState(key, false);
        if (tomeTicks == 9) {
            EntityPlayerMP srv = mc.getIntegratedServer().getPlayerList().getPlayerByUUID(mc.player.getUniqueID());
            NanonaitorsArsenal.LOGGER.info("tome-check [{}] after right-click: main unbreaking={} offhand={}", main,
                net.minecraft.enchantment.EnchantmentHelper.getEnchantmentLevel(net.minecraft.init.Enchantments.UNBREAKING,
                    srv.getHeldItemMainhand()), srv.getHeldItemOffhand().getItem().getRegistryName());
        }
    }

    /** Morning Star right-click on a chest, Blade Staff sweep through a wall, Sinful from Arsenal hits. */
    private static void buildRound15() {
        String m = NanonaitorsArsenal.MOD_ID + ":";
        add("round15", "morning star opens a chest", m + "morning_star_iron", "minecraft:bread", in -> {})
            .live = p -> stepped("chest", PoseCapture::chestStep);
        add("round15", "morning star, bread in offhand, right-click air", m + "morning_star_iron", "minecraft:bread", in -> {})
            .live = p -> stepped("air", PoseCapture::airStep);
        add("round15", "blade staff sweep behind a wall", m + "blade_staff_iron", null, in -> {})
            .live = p -> stepped("wall", t -> sweepStep(t, true));
        add("round15", "blade staff sweep, no wall", m + "blade_staff_iron", null, in -> {})
            .live = p -> stepped("open", t -> sweepStep(t, false));
        add("round15", "bulwark punch with Pendant of Wrath", null, m + "sun_war_bulwark", in -> {})
            .live = p -> stepped("sinful", PoseCapture::sinfulStep);
    }

    private static String stepName;
    private static int stepTicks;

    private static void stepped(String name, java.util.function.IntConsumer step) {
        if (!name.equals(stepName)) { stepName = name; stepTicks = 0; }
        step.accept(++stepTicks);
    }

    private static EntityPlayerMP serverPlayer() {
        Minecraft mc = Minecraft.getMinecraft();
        return mc.getIntegratedServer().getPlayerList().getPlayerByUUID(mc.player.getUniqueID());
    }

    private static void onServer(java.util.function.Consumer<EntityPlayerMP> task) {
        MinecraftServer server = Minecraft.getMinecraft().getIntegratedServer();
        server.addScheduledTask(() -> { EntityPlayerMP p = serverPlayer(); if (p != null) task.accept(p); });
    }

    private static void pressUse(int t, int at) {
        int key = Minecraft.getMinecraft().gameSettings.keyBindUseItem.getKeyCode();
        if (t == at) {
            net.minecraft.client.settings.KeyBinding.setKeyBindState(key, true);
            net.minecraft.client.settings.KeyBinding.onTick(key);
        }
        if (t == at + 1) net.minecraft.client.settings.KeyBinding.setKeyBindState(key, false);
    }

    private static void chestStep(int t) {
        Minecraft mc = Minecraft.getMinecraft();
        if (t == 1) onServer(p -> p.world.setBlockState(new net.minecraft.util.math.BlockPos(0, 5, -1),
            net.minecraft.init.Blocks.CHEST.getDefaultState()));
        pressUse(t, 4);
        if (t == 7) {
            NanonaitorsArsenal.LOGGER.info("fix-check [morning star chest] looking at {} -> screen open: {}",
                mc.objectMouseOver == null ? "-" : mc.objectMouseOver.typeOfHit,
                mc.currentScreen == null ? "none" : mc.currentScreen.getClass().getSimpleName());
            mc.displayGuiScreen(null);
            onServer(p -> p.world.setBlockToAir(new net.minecraft.util.math.BlockPos(0, 5, -1)));
        }
    }

    private static void airStep(int t) {
        Minecraft mc = Minecraft.getMinecraft();
        pressUse(t, 4);
        if (t == 6) NanonaitorsArsenal.LOGGER.info("fix-check [morning star + bread, air] eating: {} (should be false)",
            mc.player.isHandActive() && mc.player.getActiveHand() == net.minecraft.util.EnumHand.OFF_HAND);
    }

    private static net.minecraft.entity.monster.EntityZombie[] sweepZombies;

    private static void sweepStep(int t, boolean wall) {
        if (t == 1) onServer(p -> {
            net.minecraft.world.World w = p.world;
            for (int y = 4; y <= 6; y++) for (int z = -3; z <= 0; z++) {
                w.setBlockState(new net.minecraft.util.math.BlockPos(1, y, z),
                    wall ? net.minecraft.init.Blocks.STONE.getDefaultState() : net.minecraft.init.Blocks.AIR.getDefaultState());
            }
            sweepZombies = new net.minecraft.entity.monster.EntityZombie[2];
            double[][] at = {{0.5D, -1.5D}, {2.5D, -1.5D}};
            for (int i = 0; i < 2; i++) {
                net.minecraft.entity.monster.EntityZombie z = new net.minecraft.entity.monster.EntityZombie(w);
                z.setNoAI(true);
                z.setPosition(at[i][0], 4.0D, at[i][1]);
                w.spawnEntity(z);
                sweepZombies[i] = z;
            }
        });
        if (t == 5) onServer(p -> {
            float before = sweepZombies[1].getHealth();
            p.attackTargetEntityWithCurrentItem(sweepZombies[0]);
            NanonaitorsArsenal.LOGGER.info("fix-check [blade staff sweep, wall={}] struck lost {} | zombie beyond lost {}",
                wall, 20.0F - sweepZombies[0].getHealth(), before - sweepZombies[1].getHealth());
            for (net.minecraft.entity.monster.EntityZombie z : sweepZombies) z.setDead();
            for (int y = 4; y <= 6; y++) for (int z = -3; z <= 0; z++)
                p.world.setBlockToAir(new net.minecraft.util.math.BlockPos(1, y, z));
        });
    }

    private static net.minecraft.entity.monster.EntityZombie sinTarget;

    private static void sinfulStep(int t) {
        if (t == 1) onServer(p -> {
            try {
                Object handler = Class.forName("baubles.api.BaublesApi").getMethod("getBaublesHandler", EntityPlayer.class).invoke(null, p);
                Item pendant = ForgeRegistries.ITEMS.getValue(new ResourceLocation("bountifulbaubles:amuletsinwrath"));
                handler.getClass().getMethod("setStackInSlot", int.class, ItemStack.class).invoke(handler, 0, new ItemStack(pendant));
                NanonaitorsArsenal.LOGGER.info("fix-check [sinful] pendant {} equipped", pendant == null ? "MISSING" : pendant.getRegistryName());
            } catch (ReflectiveOperationException e) {
                NanonaitorsArsenal.LOGGER.warn("fix-check [sinful] could not equip the pendant", e);
            }
            sinTarget = new net.minecraft.entity.monster.EntityZombie(p.world);
            sinTarget.setNoAI(true);
            sinTarget.setPosition(0.5D, 4.0D, -1.5D);
            p.world.spawnEntity(sinTarget);
        });
        if (t == 6) onServer(p -> {
            float before = sinTarget.getHealth();
            com.nanonaitor.arsenal.combat.ModernBackportCombat.handleControl(p,
                com.nanonaitor.arsenal.network.ModernWeaponControlMessage.BULWARK_ATTACK, true, -1);
            net.minecraft.potion.Potion sin = net.minecraft.potion.Potion.getPotionFromResourceLocation("bountifulbaubles:sinful");
            NanonaitorsArsenal.LOGGER.info("fix-check [sinful] bulwark punch dealt {} | player has Sinful: {}",
                before - sinTarget.getHealth(), sin != null && p.isPotionActive(sin));
            sinTarget.setDead();
        });
    }

    /** Morning Star: tap hit at low cooldown, aimed ground slam (a wall blocks the blast), smash into air. */
    private static void buildRound16() {
        String ms = NanonaitorsArsenal.MOD_ID + ":morning_star_iron";
        add("round16", "morning star tap, low cooldown", ms, null, in -> {}).live = p -> stepped("tap", PoseCapture::tapStep);
        add("round16", "morning star full charge, aimed at the floor", ms, null, in -> {})
            .live = p -> stepped("floor", t -> smashStep(t, 55.0F, true));
        add("round16", "morning star full charge, aimed up into air", ms, null, in -> {})
            .live = p -> stepped("air", t -> smashStep(t, -35.0F, false));
    }

    private static net.minecraft.entity.monster.EntityZombie[] smashZombies;

    private static net.minecraft.entity.monster.EntityZombie zombieAt(net.minecraft.world.World w, double x, double z) {
        net.minecraft.entity.monster.EntityZombie zombie = new net.minecraft.entity.monster.EntityZombie(w);
        zombie.setNoAI(true);
        zombie.setPosition(x, 4.0D, z);
        w.spawnEntity(zombie);
        return zombie;
    }

    private static void morningControl(EntityPlayerMP p, boolean active, float pitch) {
        p.rotationYaw = 180.0F;
        p.rotationPitch = pitch;
        com.nanonaitor.arsenal.combat.ModernBackportCombat.handleControl(p,
            com.nanonaitor.arsenal.network.ModernWeaponControlMessage.MORNING_STAR, active, -1);
    }

    private static void tapStep(int t) {
        if (t == 1) onServer(p -> { smashZombies = new net.minecraft.entity.monster.EntityZombie[] {zombieAt(p.world, 0.5D, -1.5D)}; });
        if (t == 4) onServer(p -> { p.resetCooldown(); morningControl(p, true, 0.0F); });
        if (t == 5) onServer(p -> {
            morningControl(p, false, 0.0F);
            NanonaitorsArsenal.LOGGER.info("smash-check [tap right after a swing] zombie lost {} (a reduced normal hit)",
                20.0F - smashZombies[0].getHealth());
            smashZombies[0].setDead();
        });
    }

    private static void smashStep(int t, float pitch, boolean wall) {
        if (t == 1) onServer(p -> {
            net.minecraft.world.World w = p.world;
            // Zombie A beside the impact point; zombie B as close but behind a wall.
            smashZombies = new net.minecraft.entity.monster.EntityZombie[] {zombieAt(w, 1.5D, -2.5D), zombieAt(w, -2.5D, -2.5D)};
            if (wall) for (int y = 4; y <= 6; y++) for (int z = -4; z <= -1; z++)
                w.setBlockState(new net.minecraft.util.math.BlockPos(-1, y, z), net.minecraft.init.Blocks.STONE.getDefaultState());
            morningControl(p, true, pitch);
        });
        if (t >= 2 && t < 12 && t % 2 == 0) onServer(p -> morningControl(p, true, pitch));
        if (t == 12) onServer(p -> {
            p.rotationYaw = 180.0F;
            p.rotationPitch = pitch;
            com.nanonaitor.arsenal.combat.ModernBackportCombat.SmashImpact impact =
                com.nanonaitor.arsenal.combat.ModernBackportCombat.smashImpact(p,
                    p.getEntityAttribute(EntityPlayer.REACH_DISTANCE).getAttributeValue(), 4, 0);
            NanonaitorsArsenal.LOGGER.info("smash-check [pitch {}] impact {} at {} radius {} | zombie A in blast {} | zombie B (behind wall={}) in blast {}",
                pitch, impact.kind == 0 ? "ENTITY" : impact.kind == 1 ? "BLOCK" : "AIR", impact.point, impact.radius,
                impact.targets.contains(smashZombies[0]), wall, impact.targets.contains(smashZombies[1]));
            float a0 = smashZombies[0].getHealth(), b0 = smashZombies[1].getHealth();
            morningControl(p, false, pitch);
            NanonaitorsArsenal.LOGGER.info("smash-check [pitch {}] real release (full charge = {} ticks): A lost {} B lost {}", pitch,
                com.nanonaitor.arsenal.combat.ModernBackportCombat.chargeTicks(p.getHeldItemMainhand()),
                a0 - smashZombies[0].getHealth(), b0 - smashZombies[1].getHealth());
            for (net.minecraft.entity.monster.EntityZombie z : smashZombies) z.setDead();
            if (wall) for (int y = 4; y <= 6; y++) for (int z = -4; z <= -1; z++)
                p.world.setBlockToAir(new net.minecraft.util.math.BlockPos(-1, y, z));
        });
    }

    /** Right-click audit, Arsenal hit events (attack, crit, cancel), Bulwark bash wall check, aim marker. */
    private static void buildRound17() {
        String m = NanonaitorsArsenal.MOD_ID + ":";
        String[][] loadouts = {{m + "morning_star_iron", "minecraft:bread"}, {m + "flail_iron", null},
            {m + "ball_and_chain_iron", null}, {m + "claws_iron", m + "linked_claw_iron"}, {m + "battering_ram_iron", null},
            {m + "blade_staff_iron", null}, {m + "scimitar_iron", m + "scimitar_iron"}, {m + "sun_war_bulwark", null},
            {null, m + "sun_war_bulwark"}, {m + "tartsy_shield", null}};
        for (String[] l : loadouts) {
            String label = (l[0] == null ? "-" : l[0]) + " + " + (l[1] == null ? "-" : l[1]);
            add("round17", "use chest/door/villager: " + label, l[0], l[1], in -> {})
                .live = p -> stepped("use " + label, t -> useAuditStep(t, label));
        }
        add("round17", "Arsenal hit events", null, m + "sun_war_bulwark", in -> {})
            .live = p -> stepped("events", PoseCapture::hitEventStep);
        add("round17", "bulwark bash, zombie behind a wall", m + "sun_war_bulwark", null, in -> {})
            .live = p -> stepped("bash", PoseCapture::bashWallStep);
        for (float charge : new float[] {0.4F, 1.0F}) {
            Shot shot = add("round17", "aim marker " + Math.round(charge * 100) + "% at the floor", m + "morning_star_iron", null,
                in -> in.active = true);
            shot.pitch = 50.0F;
            shot.firstPerson = true;
            shot.live = p -> com.nanonaitor.arsenal.client.ModernWeaponInputHandler.debugMorningCharge = charge;
        }
    }

    private static void useAuditStep(int t, String label) {
        Minecraft mc = Minecraft.getMinecraft();
        net.minecraft.util.math.BlockPos chest = new net.minecraft.util.math.BlockPos(0, 5, -1);
        net.minecraft.util.math.BlockPos door = new net.minecraft.util.math.BlockPos(0, 4, -1);
        if (t == 1) onServer(p -> p.world.setBlockState(chest, net.minecraft.init.Blocks.CHEST.getDefaultState()));
        pressUse(t, 3);
        if (t == 5) {
            String screen = mc.currentScreen == null ? "none" : mc.currentScreen.getClass().getSimpleName();
            mc.displayGuiScreen(null);
            boolean ramCharging = com.nanonaitor.arsenal.client.BatteringRamInputHandler.isCharging(mc.player);
            NanonaitorsArsenal.LOGGER.info("use-audit [{}] chest -> {} | ram charging {}", label, screen, ramCharging);
            onServer(p -> {
                p.world.setBlockToAir(chest);
                net.minecraft.item.ItemDoor.placeDoor(p.world, door, net.minecraft.util.EnumFacing.SOUTH, net.minecraft.init.Blocks.OAK_DOOR, false);
            });
        }
        pressUse(t, 7);
        if (t == 9) {
            net.minecraft.block.state.IBlockState state = mc.world.getBlockState(door.up());
            NanonaitorsArsenal.LOGGER.info("use-audit [{}] door open -> {}", label,
                mc.world.getBlockState(door).getActualState(mc.world, door).getValue(net.minecraft.block.BlockDoor.OPEN));
            onServer(p -> {
                p.world.setBlockToAir(door.up());
                p.world.setBlockToAir(door);
                net.minecraft.entity.passive.EntityVillager v = new net.minecraft.entity.passive.EntityVillager(p.world);
                v.setNoAI(true);
                v.setPosition(0.5D, 4.0D, -1.5D);
                p.world.spawnEntity(v);
            });
        }
        pressUse(t, 11);
        if (t == 13) {
            NanonaitorsArsenal.LOGGER.info("use-audit [{}] villager -> {}", label,
                mc.currentScreen == null ? "none" : mc.currentScreen.getClass().getSimpleName());
            mc.displayGuiScreen(null);
            onServer(p -> {
                for (net.minecraft.entity.passive.EntityVillager v : p.world.getEntitiesWithinAABB(
                    net.minecraft.entity.passive.EntityVillager.class, p.getEntityBoundingBox().grow(5.0D))) v.setDead();
            });
        }
    }

    private static int eventMode; // 0 count only, 1 force crit, 2 cancel attack
    private static int attackEvents, critEvents;

    @SubscribeEvent
    public static void countAttack(net.minecraftforge.event.entity.player.AttackEntityEvent event) {
        if (!"events".equals(stepName) || event.getEntityPlayer().world.isRemote) return;
        attackEvents++;
        if (eventMode == 2) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void countCrit(net.minecraftforge.event.entity.player.CriticalHitEvent event) {
        if (!"events".equals(stepName) || event.getEntityPlayer().world.isRemote) return;
        critEvents++;
        if (eventMode == 1) event.setResult(net.minecraftforge.fml.common.eventhandler.Event.Result.ALLOW);
    }

    private static void hitEventStep(int t) {
        if (t == 1) onServer(p -> { smashZombies = new net.minecraft.entity.monster.EntityZombie[] {zombieAt(p.world, 0.5D, -1.5D)}; });
        for (int mode = 0; mode < 3; mode++) {
            final int md = mode;
            if (t == 3 + mode * 3) onServer(p -> {
                eventMode = md; attackEvents = critEvents = 0;
                smashZombies[0].setHealth(20.0F);
                smashZombies[0].hurtResistantTime = 0;
                // Off cooldown for a full-strength punch.
                try {
                    java.lang.reflect.Field f = net.minecraftforge.fml.relauncher.ReflectionHelper.findField(
                        net.minecraft.entity.EntityLivingBase.class, "ticksSinceLastSwing", "field_184617_aD");
                    f.setInt(p, 100);
                } catch (RuntimeException | IllegalAccessException e) { NanonaitorsArsenal.LOGGER.warn("cooldown", e); }
                float strength = p.getCooledAttackStrength(0.5F);
                com.nanonaitor.arsenal.combat.ModernBackportCombat.handleControl(p,
                    com.nanonaitor.arsenal.network.ModernWeaponControlMessage.BULWARK_ATTACK, true, -1);
                float punch = 20.0F - smashZombies[0].getHealth();
                smashZombies[0].setHealth(20.0F);
                smashZombies[0].hurtResistantTime = 0;
                attackEvents = critEvents = 0;
                float mult = com.nanonaitor.arsenal.compat.CritEventCompat.beginHit(p, smashZombies[0]);
                NanonaitorsArsenal.LOGGER.info("event-check [{}] cooldown strength before punch {} punch damage {} | direct beginHit -> multiplier {} (attack events {} crit events {})",
                    md == 0 ? "plain" : md == 1 ? "a mod forces a crit" : "a mod cancels the attack",
                    strength, punch, mult, attackEvents, critEvents);
                if (false) NanonaitorsArsenal.LOGGER.info("event-check [{}] attack events {} crit events {} damage {}",
                    md == 0 ? "plain" : md == 1 ? "a mod forces a crit" : "a mod cancels the attack",
                    attackEvents, critEvents, 20.0F - smashZombies[0].getHealth());
            });
        }
        if (t == 12) onServer(p -> { smashZombies[0].setDead(); eventMode = 0; });
    }

    private static void bashWallStep(int t) {
        if (t == 1) onServer(p -> {
            for (int y = 4; y <= 6; y++) for (int x = -1; x <= 1; x++)
                p.world.setBlockState(new net.minecraft.util.math.BlockPos(x, y, -1), net.minecraft.init.Blocks.STONE.getDefaultState());
            smashZombies = new net.minecraft.entity.monster.EntityZombie[] {zombieAt(p.world, 0.5D, -2.5D), zombieAt(p.world, 2.5D, 0.5D)};
            p.setActiveHand(net.minecraft.util.EnumHand.MAIN_HAND);
        });
        if (t == 6) onServer(p -> {
            if (!p.isHandActive()) p.setActiveHand(net.minecraft.util.EnumHand.MAIN_HAND);
            com.nanonaitor.arsenal.combat.ShieldCombat.bash(p);
            NanonaitorsArsenal.LOGGER.info("bash-check behind wall lost {} | in the open lost {}",
                20.0F - smashZombies[0].getHealth(), 20.0F - smashZombies[1].getHealth());
            for (net.minecraft.entity.monster.EntityZombie z : smashZombies) z.setDead();
            for (int y = 4; y <= 6; y++) for (int x = -1; x <= 1; x++)
                p.world.setBlockToAir(new net.minecraft.util.math.BlockPos(x, y, -1));
        });
    }

    /** Round 19: smash debris and star imprint; real mouse right-clicks; Wrath pendant; a real horse call. */
    private static void buildRound19() {
        String m = NanonaitorsArsenal.MOD_ID + ":";
        String ms = m + "morning_star_iron";
        Object[][] scenes = {{"flat ground", 48.0F}, {"steps and slabs", 48.0F}, {"wall", 5.0F}, {"enemy", 12.0F}};
        for (Object[] scene : scenes) {
            String name = (String) scene[0];
            float pitch = (Float) scene[1];
            Shot shot = add("round19", "smash: " + name, ms, null, in -> {});
            shot.pitch = pitch;
            shot.firstPerson = true;
            shot.live = p -> stepped("scene " + name, t -> sceneStep(t, name, pitch));
        }
        String[][] loadouts = {{ms, null}, {ms, "minecraft:bread"}, {m + "flail_iron", null}, {m + "ball_and_chain_iron", null},
            {m + "claws_iron", m + "linked_claw_iron"}, {m + "battering_ram_iron", null}, {m + "blade_staff_iron", null},
            {m + "scimitar_iron", m + "scimitar_iron"}, {m + "sun_war_bulwark", null}, {m + "tartsy_shield", null}};
        for (String[] l : loadouts) {
            String label = l[0].substring(m.length()) + " + " + (l[1] == null ? "-" : l[1]);
            add("round19", "mouse click: " + label, l[0], l[1], in -> {}).live = p -> stepped("mouse " + label, t -> mouseStep(t, label));
        }
        for (String[] l : loadouts) {
            if ("minecraft:bread".equals(l[1])) continue;
            String label = l[0].substring(m.length());
            add("round19", "attack: " + label, l[0], l[1], in -> {}).live = p -> stepped("attack " + label, t -> attackStep(t, label));
        }
        add("round19", "wrath pendant, morning star", ms, null, in -> {}).live = p -> stepped("pendant", PoseCapture::pendantStep);
        add("round19", "horse call", ms, null, in -> {}).live = p -> stepped("horse", PoseCapture::horseStep);
    }

    private static void clearArea(net.minecraft.world.World w) {
        for (int x = -5; x <= 6; x++) for (int y = 4; y <= 8; y++) for (int z = -7; z <= -1; z++)
            w.setBlockToAir(new net.minecraft.util.math.BlockPos(x, y, z));
        for (Entity e : new ArrayList<>(w.loadedEntityList)) if (!(e instanceof EntityPlayer)) e.setDead();
    }

    private static void sceneStep(int t, String name, float pitch) {
        if (t == 1) onServer(p -> {
            net.minecraft.world.World w = p.world;
            clearArea(w);
            net.minecraft.block.state.IBlockState stone = net.minecraft.init.Blocks.STONE.getDefaultState();
            if (name.startsWith("steps")) for (int x = -5; x <= 6; x++) for (int z = -7; z <= -2; z++) {
                boolean step = z <= -3;
                w.setBlockState(new net.minecraft.util.math.BlockPos(x, 3, z), stone);
                if (step) w.setBlockState(new net.minecraft.util.math.BlockPos(x, 4, z),
                    x < 0 ? net.minecraft.init.Blocks.STONE_SLAB.getDefaultState() : stone);
            }
            else for (int x = -5; x <= 6; x++) for (int z = -7; z <= -2; z++)
                w.setBlockState(new net.minecraft.util.math.BlockPos(x, 3, z), net.minecraft.init.Blocks.GRASS.getDefaultState());
            if (name.equals("wall")) for (int x = -5; x <= 6; x++) for (int y = 4; y <= 8; y++)
                w.setBlockState(new net.minecraft.util.math.BlockPos(x, y, -4), net.minecraft.init.Blocks.STONEBRICK.getDefaultState());
            if (name.equals("enemy")) zombieAt(w, 0.5D, -2.5D);
        });
        if (t == 2 || t == 4 || t == 6) onServer(p -> morningControl(p, true, pitch));
        if (t == 8) onServer(p -> morningControl(p, false, pitch));
    }

    /** A mouse press as Forge sends it (so every mod's mouse listener sees it), then vanilla's key handling unless cancelled. */
    private static boolean postMouse(int button, boolean down) {
        net.minecraftforge.client.event.MouseEvent event = new net.minecraftforge.client.event.MouseEvent();
        try {
            for (Object[] f : new Object[][] {{"button", button}, {"buttonstate", down}}) {
                java.lang.reflect.Field field = net.minecraftforge.client.event.MouseEvent.class.getDeclaredField((String) f[0]);
                field.setAccessible(true);
                field.set(event, f[1]);
            }
        } catch (ReflectiveOperationException e) {
            NanonaitorsArsenal.LOGGER.warn("mouse event", e);
        }
        return net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(event);
    }

    private static boolean clickCancelled;

    private static void mouseStep(int t, String label) {
        Minecraft mc = Minecraft.getMinecraft();
        int key = mc.gameSettings.keyBindUseItem.getKeyCode();
        net.minecraft.util.math.BlockPos chest = new net.minecraft.util.math.BlockPos(0, 5, -1);
        if (t == 1) onServer(p -> { clearArea(p.world); p.world.setBlockState(chest, net.minecraft.init.Blocks.CHEST.getDefaultState()); });
        if (t == 5) {
            clickCancelled = postMouse(1, true);
            if (!clickCancelled) {
                net.minecraft.client.settings.KeyBinding.setKeyBindState(key, true);
                net.minecraft.client.settings.KeyBinding.onTick(key);
            }
        }
        if (t == 6) {
            postMouse(1, false);
            net.minecraft.client.settings.KeyBinding.setKeyBindState(key, false);
        }
        if (t == 9) {
            NanonaitorsArsenal.LOGGER.info("r19 mouse [{}] click swallowed {} | screen {}", label, clickCancelled,
                mc.currentScreen == null ? "none" : mc.currentScreen.getClass().getSimpleName());
            mc.displayGuiScreen(null);
            onServer(p -> { p.closeScreen(); p.world.setBlockToAir(chest); });
        }
    }

    private static net.minecraft.entity.monster.EntityZombie attacked;

    private static void attackStep(int t, String label) {
        Minecraft mc = Minecraft.getMinecraft();
        int key = mc.gameSettings.keyBindAttack.getKeyCode();
        if (t == 1) onServer(p -> { clearArea(p.world); attacked = zombieAt(p.world, 0.5D, -1.2D); });
        if (t == 4) {
            boolean cancelled = postMouse(0, true);
            com.nanonaitor.arsenal.client.BallAndChainInputHandler.debugAttackHeld = true;
            if (!cancelled) {
                net.minecraft.client.settings.KeyBinding.setKeyBindState(key, true);
                net.minecraft.client.settings.KeyBinding.onTick(key);
            }
        }
        if (t == 8) {
            postMouse(0, false);
            com.nanonaitor.arsenal.client.BallAndChainInputHandler.debugAttackHeld = false;
            net.minecraft.client.settings.KeyBinding.setKeyBindState(key, false);
        }
        if (t == 12) onServer(p -> {
            NanonaitorsArsenal.LOGGER.info("r19 attack [{}] zombie lost {}", label, 20.0F - attacked.getHealth());
            attacked.setDead();
        });
    }

    private static void pendantStep(int t) {
        net.minecraft.potion.Potion sin = net.minecraft.potion.Potion.getPotionFromResourceLocation("bountifulbaubles:sinful");
        if (t == 1) onServer(p -> {
            clearArea(p.world);
            try {
                Object handler = Class.forName("baubles.api.BaublesApi").getMethod("getBaublesHandler", EntityPlayer.class).invoke(null, p);
                handler.getClass().getMethod("setStackInSlot", int.class, ItemStack.class).invoke(handler, 0,
                    new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation("bountifulbaubles:amuletsinwrath"))));
            } catch (ReflectiveOperationException e) { NanonaitorsArsenal.LOGGER.warn("r19 pendant", e); }
            zombieAt(p.world, 0.5D, -1.5D);
            morningControl(p, true, 0.0F);
        });
        if (t == 3) onServer(p -> {
            morningControl(p, false, 0.0F);
            NanonaitorsArsenal.LOGGER.info("r19 pendant: Morning Star tap -> Sinful {}", sin != null && p.isPotionActive(sin));
            if (sin != null) p.removePotionEffect(sin);
            for (Entity e : p.world.loadedEntityList) if (e instanceof EntityLivingBase) ((EntityLivingBase) e).hurtResistantTime = 0;
            morningControl(p, true, 0.0F);
        });
        if (t == 5 || t == 7) onServer(p -> morningControl(p, true, 0.0F));
        if (t == 10) onServer(p -> {
            morningControl(p, false, 0.0F);
            NanonaitorsArsenal.LOGGER.info("r19 pendant: Morning Star charged smash -> Sinful {}", sin != null && p.isPotionActive(sin));
        });
    }

    private static void horseStep(int t) {
        if (t != 4) return;
        onServer(p -> {
            clearArea(p.world);
            try {
                Class<?> manager = Class.forName("tschipp.callablehorses.common.HorseManager");
                net.minecraft.entity.passive.EntityHorse horse = new net.minecraft.entity.passive.EntityHorse(p.world);
                horse.setPosition(p.posX + 2.0D, p.posY, p.posZ);
                horse.setTamedBy(p);
                p.world.spawnEntity(horse);
                p.startRiding(horse, true);
                manager.getMethod("setHorse", EntityPlayer.class).invoke(null, p);
                p.dismountRidingEntity();
                p.connection.setPlayerLocation(0.5D, 4.0D, 0.5D, 180.0F, 0.0F);
                String m = NanonaitorsArsenal.MOD_ID + ":";
                for (String id : new String[] {"minecraft:iron_sword", m + "morning_star_iron", m + "flail_iron", m + "ball_and_chain_iron",
                    m + "claws_iron", m + "battering_ram_iron", m + "blade_staff_iron", m + "scimitar_iron", m + "sun_war_bulwark"}) {
                    p.setHeldItem(net.minecraft.util.EnumHand.MAIN_HAND, stack(id));
                    p.setHeldItem(net.minecraft.util.EnumHand.OFF_HAND, id.contains("scimitar") ? stack(id) : ItemStack.EMPTY);
                    NanonaitorsArsenal.LOGGER.info("r19 horse call holding {}: {}", id,
                        manager.getMethod("callHorse", EntityPlayer.class).invoke(null, p));
                }
            } catch (ReflectiveOperationException e) { NanonaitorsArsenal.LOGGER.warn("r19 horse", e); }
        });
    }

    /** Round 21: paired scimitars once fully recovered, and the shield bash; every hit is counted. */
    private static void buildRound21() {
        String m = NanonaitorsArsenal.MOD_ID + ":scimitar_iron";
        Shot pair = add("round21", "paired scimitars, held attack", m, m, in -> {});
        pair.wait = 90;
        pair.live = p -> stepped("pair", t -> pairStep(t, false));
        // Sheet "probe": the tool leaves the hands alone, so the real guard starts on client and server.
        Shot bash = add("probe", "scimitar shield bash", m, m, in -> {});
        bash.wait = 90;
        bash.live = p -> stepped("bash21", t -> pairStep(t, true));
    }

    private static final List<String> HITS = new ArrayList<>();

    @SubscribeEvent
    public static void recordHit(net.minecraftforge.event.entity.living.LivingHurtEvent event) {
        if (attacked != null && event.getEntityLiving() == attacked && !event.getSource().isFireDamage())
            HITS.add(event.getSource().getDamageType() + " " + event.getAmount() + " @" + attacked.world.getTotalWorldTime());
    }

    private static void pairStep(int t, boolean bash) {
        Minecraft mc = Minecraft.getMinecraft();
        int use = mc.gameSettings.keyBindUseItem.getKeyCode();
        if (t == 1) onServer(p -> { clearArea(p.world); attacked = zombieAt(p.world, 0.5D, -1.2D); HITS.clear(); });
        if (bash && t == 30) {
            net.minecraft.client.settings.KeyBinding.setKeyBindState(use, true);
            net.minecraft.client.settings.KeyBinding.onTick(use);
        }
        if (t == 39 && bash) onServer(p -> NanonaitorsArsenal.LOGGER.info("r21 guarding before the bash: server {}",
            com.nanonaitor.arsenal.compat.ScimitarShieldCompat.isGuarding(p)));
        if (t == 40) {
            postMouse(0, true);
            com.nanonaitor.arsenal.client.BallAndChainInputHandler.debugAttackHeld = true;
        }
        if (t == (bash ? 44 : 75)) {
            postMouse(0, false);
            com.nanonaitor.arsenal.client.BallAndChainInputHandler.debugAttackHeld = false;
        }
        if (t == 80) {
            net.minecraft.client.settings.KeyBinding.setKeyBindState(use, false);
            onServer(p -> {
                NanonaitorsArsenal.LOGGER.info("r21 {}: {} hits {}", bash ? "shield bash" : "paired attacks", HITS.size(), HITS);
                attacked.setDead();
            });
        }
    }

    /** Round 22: Ball and Chain paddle ball, spin, blocking and off-hand rules. */
    private static void buildRound22() {
        String ball = NanonaitorsArsenal.MOD_ID + ":ball_and_chain_iron";
        for (String name : new String[] {"rally", "early", "hold", "spincharge", "spinrelease", "spinstale", "goldspin", "spin", "sneakspin", "throwspin", "offhand", "walk", "spinwalk", "sneak", "view",
                "defender", "defenderidle", "defenderclean", "spinview0", "spinview1", "spinview2", "spinview3", "spinview4"}) {
            String off = name.equals("offhand") ? "minecraft:stick" : name.startsWith("defender") ? "defenders:defender_iron" : null;
            if (name.startsWith("defender") && ForgeRegistries.ITEMS.getValue(new ResourceLocation(off)) == net.minecraft.init.Items.AIR) continue;
            Shot shot = add("probe", "ball " + name, name.equals("goldspin") ? ball.replace("iron", "gold") : ball, off, in -> {});
            shot.wait = name.equals("rally") || isCharging(name) ? 190 : name.startsWith("spinview") ? 60 + 5 * (name.charAt(8) - '0') : 110;
            shot.firstPerson = name.equals("spinwalk") || name.contains("view");
            shot.live = p -> stepped("ball " + name, t -> ballStep(t, name));
        }
    }

    private static Object peek(Class<?> owner, Object target, String field) {
        try {
            java.lang.reflect.Field f = owner.getDeclaredField(field);
            f.setAccessible(true);
            return f.get(target);
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }

    /** Spins two full turns before throwing: still held, just let go, or let go too long ago. */
    private static boolean isCharging(String name) {
        return name.equals("spincharge") || name.equals("spinrelease") || name.equals("spinstale");
    }

    private static long lastThrow;
    private static double walkedFrom;

    private static void ballStep(int t, String name) {
        Minecraft mc = Minecraft.getMinecraft();
        int use = mc.gameSettings.keyBindUseItem.getKeyCode();
        Class<?> input = com.nanonaitor.arsenal.client.BallAndChainInputHandler.class;
        long now = mc.world.getTotalWorldTime(), back = (Long) peek(input, null, "readyTick");
        boolean walking = name.endsWith("walk");
        if (t == 1) onServer(p -> { clearArea(p.world); attacked = walking || name.contains("view") ? null : zombieAt(p.world, 0.5D, -1.7D); HITS.clear(); p.setHealth(20.0F); });
        boolean uses = name.contains("spin") || name.equals("offhand") || name.startsWith("defender");
        if (name.startsWith("sneak")) net.minecraft.client.settings.KeyBinding.setKeyBindState(mc.gameSettings.keyBindSneak.getKeyCode(), t > 5 && t < 100);
        if (uses && t == 20 && !postMouse(1, true)) {
            net.minecraft.client.settings.KeyBinding.setKeyBindState(use, true);
            net.minecraft.client.settings.KeyBinding.onTick(use);
        }
        if (t == 92 && name.equals("spinrelease") || t == 75 && name.equals("spinstale")) {
            postMouse(1, false);
            net.minecraft.client.settings.KeyBinding.setKeyBindState(use, false);
        }
        boolean click = name.equals("goldspin") ? t == 70 : isCharging(name) ? t == 96 || name.equals("spincharge") && t > 100 && t < 150 && now == back : name.equals("view") ? t == 103 : t == 40 && !walking && !name.equals("spin") && !name.contains("view") && !name.equals("defenderidle") && !name.startsWith("sneak")
            || name.equals("rally") && t > 45 && now == back
            || name.equals("early") && t > 45 && t < 90 && (now == back - 7 || now == back);
        if (click) postMouse(0, true); else if (t > 40) postMouse(0, false);
        if (name.equals("hold")) com.nanonaitor.arsenal.client.BallAndChainInputHandler.debugAttackHeld = t >= 40 && t < 95;
        if (walking) {
            if (t == 35) walkedFrom = mc.player.posZ;
            net.minecraft.client.settings.KeyBinding.setKeyBindState(mc.gameSettings.keyBindForward.getKeyCode(), t >= 30 && t < 50);
            if (t == 50) NanonaitorsArsenal.LOGGER.info("r22 {}: walked {} blocks in 15 ticks, spinning {}", name, Math.abs(mc.player.posZ - walkedFrom), mc.player.isHandActive());
        }
        onServer(p -> {
            Class<?> combat = com.nanonaitor.arsenal.combat.BallAndChainCombat.class;
            Object last = ((com.nanonaitor.arsenal.combat.SidedPlayerMap<?>) peek(combat, null, "LAST_THROWS")).get(p);
            if (last != null && (Long) peek(last.getClass(), last, "startTick") != lastThrow) {
                lastThrow = (Long) peek(last.getClass(), last, "startTick");
                NanonaitorsArsenal.LOGGER.info("r22 {}: throw at {} charge {} damage {} for {} ticks, guarding {}", name, t,
                    peek(last.getClass(), last, "charge"), peek(last.getClass(), last, "baseDamage"), peek(last.getClass(), last, "durationTicks"),
                    com.nanonaitor.arsenal.combat.AbilityUseRules.activeShield(p));
            }
            if (name.startsWith("defender") && t >= 34 && t <= 60 && t % 2 == 0) NanonaitorsArsenal.LOGGER.info("r22 {} {}: active {} count {} cooling {}", name, t,
                p.getActiveItemStack(), p.getItemInUseMaxCount(), p.getCooldownTracker().hasCooldown(p.getHeldItemOffhand().getItem()));
            if (t == 35 && !name.equals("defenderclean") || t == 46) {
                p.getServer().setDifficultyForAllWorlds(net.minecraft.world.EnumDifficulty.NORMAL);
                p.capabilities.disableDamage = false;
                p.hurtResistantTime = 0;
                p.setHealth(20.0F);
                net.minecraft.entity.monster.EntityZombie mob = new net.minecraft.entity.monster.EntityZombie(p.world);
                mob.setPosition(p.posX, p.posY, p.posZ - 1.0D);
                boolean hurt = p.attackEntityFrom(net.minecraft.util.DamageSource.causeMobDamage(mob), 4.0F);
                NanonaitorsArsenal.LOGGER.info("r22 {}: at {} spinning {} sneaking {} -> a mob's hit {}", name, t,
                    com.nanonaitor.arsenal.combat.BallAndChainCombat.isSpinning(p), p.isSneaking(), hurt ? "lands" : "is blocked");
            }
            if (t == 100 || (name.equals("rally") || isCharging(name)) && t == 185) NanonaitorsArsenal.LOGGER.info("r22 {}: spinning at the end {}; {} hits {}", name,
                com.nanonaitor.arsenal.combat.BallAndChainCombat.isSpinning(p), HITS.size(), HITS);
        });
    }

    /** Round 23: the Flail's trail without and with the reach ring, recorded one frame a tick. */
    private static void buildRound23() {
        for (int mode = 0; mode < 3; mode++) {
            for (boolean first : new boolean[] {false, true}) {
                int m = mode;
                String name = "flail" + mode + (first ? "first" : "third");
                Shot shot = add("probe", name, NanonaitorsArsenal.MOD_ID + ":flail_iron", null, in -> {});
                shot.wait = 110;
                shot.firstPerson = first;
                shot.pitch = first ? 18.0F : -28.0F;
                shot.live = p -> stepped(name, t -> {
                    if (t == 1) onServer(s -> clearArea(s.world));
                    if (t > 20) com.nanonaitor.arsenal.client.FlailAnimationHandler.debugOrbit(Minecraft.getMinecraft().player, (t - 20) / 25.0D * Math.PI * 2.0D);
                    com.nanonaitor.arsenal.config.ArsenalConfig.flail.reachRing = m == 1;
                    if (t > 20 && t % 25 == 21) onServer(com.nanonaitor.arsenal.combat.FlailCombat::tryServerSwing);
                    if (t >= 46 && t < 96) recording = String.format("%s_%03d", name, t - 46);
                });
            }
        }
    }

    /** Round 24: balance settings, Morning Star full charge and the ram's block breaking. */
    private static void buildRound24() {
        for (String family : new String[] {"morning_star", "scimitar", "blade_staff", "claws", "flail", "battering_ram", "ball_and_chain"}) {
            add("probe", "stats " + family, NanonaitorsArsenal.MOD_ID + ":" + family + "_iron", "minecraft:stick", in -> {})
                .live = p -> stepped("stats " + family, t -> {
                    if (t != 6) return;
                    net.minecraft.item.ItemStack held = p.getHeldItemMainhand();
                    for (double k : new double[] {1.0D, 2.0D}) {
                        for (Object section : new Object[] {com.nanonaitor.arsenal.config.ArsenalConfig.morningStar, com.nanonaitor.arsenal.config.ArsenalConfig.scimitars,
                            com.nanonaitor.arsenal.config.ArsenalConfig.bladeStaff, com.nanonaitor.arsenal.config.ArsenalConfig.claws, com.nanonaitor.arsenal.config.ArsenalConfig.flail,
                            com.nanonaitor.arsenal.config.ArsenalConfig.batteringRam, com.nanonaitor.arsenal.config.ArsenalConfig.ballAndChain}) {
                            try {
                                section.getClass().getField("damageMultiplier").setDouble(section, k);
                                section.getClass().getField("attackSpeedMultiplier").setDouble(section, k);
                            } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
                        }
                        double damage = 1.0D, speed = 4.0D;
                        for (Map.Entry<String, net.minecraft.entity.ai.attributes.AttributeModifier> m :
                            held.getAttributeModifiers(net.minecraft.inventory.EntityEquipmentSlot.MAINHAND).entries()) {
                            if (m.getKey().contains("attackDamage")) damage += m.getValue().getAmount(); else speed += m.getValue().getAmount();
                        }
                        NanonaitorsArsenal.LOGGER.info("r24 {} x{}: damage {} speed {}; player attribute speed {}", family, k, damage, speed,
                            p.getEntityAttribute(net.minecraft.entity.SharedMonsterAttributes.ATTACK_SPEED).getAttributeValue());
                    }
                    com.nanonaitor.arsenal.config.ArsenalConfig.morningStar.damageMultiplier = 1.0D;
                    com.nanonaitor.arsenal.config.ArsenalConfig.morningStar.attackSpeedMultiplier = 1.0D;
                    com.nanonaitor.arsenal.config.ArsenalConfig.batteringRam.damageMultiplier = 1.0D;
                });
        }
        for (int ticks : new int[] {2, 12, 32, 45}) {
            Shot shot = add("probe", "smash " + ticks, NanonaitorsArsenal.MOD_ID + ":morning_star_iron", null, in -> {});
            shot.wait = 100;
            shot.live = p -> stepped("smash " + ticks, t -> {
                if (t == 1) onServer(s -> { clearArea(s.world); attacked = zombieAt(s.world, 0.5D, -1.7D); HITS.clear(); });
                if (t >= 40 && t < 40 + ticks) onServer(s -> morningControl(s, true, 10.0F));
                if (t == 40 + ticks) onServer(s -> morningControl(s, false, 10.0F));
                if (t == 95) onServer(s -> NanonaitorsArsenal.LOGGER.info("r24 morning star held {} ticks: {}", ticks, HITS));
            });
        }
        Shot spam = add("probe", "smash spam", NanonaitorsArsenal.MOD_ID + ":morning_star_iron", null, in -> {});
        spam.wait = 170;
        spam.live = p -> stepped("smash spam", t -> {
            if (t == 1) onServer(s -> { clearArea(s.world); attacked = zombieAt(s.world, 0.5D, -1.7D); HITS.clear();
                attacked.getEntityAttribute(net.minecraft.entity.SharedMonsterAttributes.MAX_HEALTH).setBaseValue(500.0D); attacked.setHealth(500.0F); attacked.getEntityAttribute(net.minecraft.entity.SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0D); });
            if (t >= 40 && t < 140) onServer(s -> morningControl(s, (t - 40) % 12 != 11, 10.0F));
            if (t == 165) onServer(s -> NanonaitorsArsenal.LOGGER.info("r24 rapid half-second smashes for 100 ticks: {}", HITS));
        });
        for (boolean breaks : new boolean[] {false, true}) {
            Shot shot = add("probe", "ram " + breaks, NanonaitorsArsenal.MOD_ID + ":battering_ram_iron", null, in -> {});
            shot.wait = 100;
            shot.live = p -> stepped("ram " + breaks, t -> {
                int use = Minecraft.getMinecraft().gameSettings.keyBindUseItem.getKeyCode();
                net.minecraft.util.math.BlockPos wall = new net.minecraft.util.math.BlockPos(0, 4, -4);
                if (t == 1) {
                    com.nanonaitor.arsenal.config.ArsenalConfig.batteringRam.breakBlocks = breaks;
                    onServer(s -> { clearArea(s.world); attacked = null;
                        for (int x = -3; x <= 3; x++) for (int y = 0; y < 3; y++)
                            s.world.setBlockState(wall.add(x, y, 0), net.minecraft.init.Blocks.PLANKS.getDefaultState()); });
                }
                if (t == 30 && !postMouse(1, true)) {
                    net.minecraft.client.settings.KeyBinding.setKeyBindState(use, true);
                    net.minecraft.client.settings.KeyBinding.onTick(use);
                }
                if (t == 60) { postMouse(1, false); net.minecraft.client.settings.KeyBinding.setKeyBindState(use, false); }
                if (t == 90) onServer(s -> {
                    NanonaitorsArsenal.LOGGER.info("r24 ram breakBlocks {}: wall still there {}, player at z {}", breaks,
                        s.world.getBlockState(wall).getBlock() == net.minecraft.init.Blocks.PLANKS, s.posZ);
                    for (int x = -3; x <= 3; x++) for (int y = 0; y < 3; y++) s.world.setBlockToAir(wall.add(x, y, 0));
                });
            });
        }
    }

    private static String recording;

    @SubscribeEvent
    public static void recordFrame(TickEvent.RenderTickEvent event) throws java.io.IOException {
        if (event.phase != TickEvent.Phase.END || recording == null) return;
        Minecraft mc = Minecraft.getMinecraft();
        File out = new File(mc.mcDataDir, "frames");
        out.mkdirs();
        javax.imageio.ImageIO.write(ScreenShotHelper.createScreenshot(mc.displayWidth, mc.displayHeight, mc.getFramebuffer()),
            "png", new File(out, recording + ".png"));
        recording = null;
    }

    private static void buildShots() {
        if (focus("r24")) {
            buildRound24();
            return;
        }
        if (focus("r23")) {
            buildRound23();
            return;
        }
        if (focus("r22")) {
            buildRound22();
            return;
        }
        if (focus("r21")) {
            buildRound21();
            return;
        }
        if (focus("r19")) {
            buildRound19();
            return;
        }
        if (focus("r17")) {
            buildRound17();
            return;
        }
        if (focus("r16")) {
            buildRound16();
            return;
        }
        if (focus("r15")) {
            buildRound15();
            return;
        }
        if (focus("r14")) {
            buildRound14();
            return;
        }
        if (focus("r13")) {
            buildRound13();
            return;
        }
        if (focus("r12")) {
            buildRound12();
            return;
        }
        if (focusRound11()) {
            buildRound11();
            return;
        }
        // Known vanilla arm angles, to line the Mo' Bends path up with vanilla.
        calibration("both forward (X -1.57)", -1.57F, 0, 0, -1.57F, 0, 0);
        calibration("forward, turned inward (Y -/+0.6)", -1.57F, -0.6F, 0, -1.57F, 0.6F, 0);
        calibration("raised sideways (Z +/-0.6)", 0, 0, 0.6F, 0, 0, -0.6F);
        calibration("forward-down inward (-0.8, -/+0.5)", -0.8F, -0.5F, 0, -0.8F, 0.5F, 0);
        calibration("all three axes", -1.0F, -0.4F, -0.5F, -1.3F, 0.9F, 0.4F);
        add("calibration", "staff, three axes", NanonaitorsArsenal.MOD_ID + ":blade_staff_iron", null,
            in -> {}).angles = new float[] {-0.95F, -0.30F, -0.30F, -1.3F, 0.9F, 0.0F};
        String torch = "minecraft:torch";
        String ram = NanonaitorsArsenal.MOD_ID + ":battering_ram_iron";
        add("battering_ram", "idle, two hands", ram, null, in -> in.active = false);
        add("battering_ram", "ramming", ram, null, in -> in.active = true);
        add("battering_ram", "attack lunge 25%", ram, null, in -> { in.active = false; in.attackPhase = 0.25F; });
        add("battering_ram", "one hand, at the hip", ram, torch, in -> in.attackPhase = -1);
        add("battering_ram", "one hand lunge 25%", ram, torch, in -> in.attackPhase = 0.25F);

        String staff = NanonaitorsArsenal.MOD_ID + ":blade_staff_iron";
        add("blade_staff", "idle, two hands", staff, null, in -> { in.active = false; in.attackPhase = -1; });
        for (int side = 0; side < 2; side++) {
            final int count = side;
            for (float phase : new float[] {0.25F, 0.5F, 0.75F}) {
                add("blade_staff", "paddle " + (side == 0 ? "right " : "left ") + Math.round(phase * 100) + "%",
                    staff, null, in -> { in.active = false; in.attackPhase = phase; in.attackCount = count; });
            }
        }
        add("blade_staff", "reflecting", staff, null, in -> in.active = true);
        add("blade_staff", "one hand idle", staff, torch, in -> { in.active = false; in.attackPhase = -1; });
        for (float phase : new float[] {0.2F, 0.45F, 0.7F}) {
            add("blade_staff", "one hand strike " + Math.round(phase * 100) + "%", staff, torch,
                in -> { in.active = false; in.attackPhase = phase; in.attackCount = 0; });
        }

        String ball = NanonaitorsArsenal.MOD_ID + ":ball_and_chain_iron";
        add("ball_and_chain", "idle", ball, null, in -> { in.spinAngle = Double.NaN; in.throwProgress = -1; in.active = false; });
        // Real attack states, so the drawn ball and chain show with the pose.
        for (int q = 0; q < 4; q++) {
            final double angle = q * Math.PI / 2.0D;
            add("ball_and_chain", "wind-up ~" + (q * 90) + " deg", ball, null, in -> in.active = false)
                .live = p -> com.nanonaitor.arsenal.client.BallAndChainAnimationHandler.debugSpin(p, angle);
        }
        for (double t : new double[] {0.05D, 0.3D, 0.58D, 0.75D}) {
            add("ball_and_chain", "throw ~" + Math.round(t * 100) + "%", ball, null, in -> in.active = false)
                .live = p -> com.nanonaitor.arsenal.client.BallAndChainAnimationHandler.debugRelease(p, t);
        }
        for (String tier : new String[] {"gold", "sentient"}) {
            add("ball_and_chain", tier + " wind-up ~0 deg", NanonaitorsArsenal.MOD_ID + ":ball_and_chain_" + tier, null,
                in -> in.active = false)
                .live = p -> com.nanonaitor.arsenal.client.BallAndChainAnimationHandler.debugSpin(p, 0.0D);
        }
        add("ball_and_chain", "one hand wind-up ~90 deg", ball, torch, in -> in.active = false)
            .live = p -> com.nanonaitor.arsenal.client.BallAndChainAnimationHandler.debugSpin(p, Math.PI / 2.0D);

        String flail = NanonaitorsArsenal.MOD_ID + ":flail_iron";
        add("flail", "idle", flail, null, in -> in.spinAngle = Double.NaN);
        for (int q = 0; q < 4; q++) {
            final double angle = q * Math.PI / 2.0D;
            add("flail", "spin ~" + (q * 90) + " deg", flail, null, in -> {})
                .live = p -> com.nanonaitor.arsenal.client.FlailAnimationHandler.debugOrbit(p, angle);
        }

        for (int q : new int[] {1, 3}) {
            final double angle = q * Math.PI / 2.0D;
            Shot first = add("flail", "first person spin ~" + (q * 90) + " deg", flail, null, in -> {});
            first.firstPerson = true;
            first.live = p -> com.nanonaitor.arsenal.client.FlailAnimationHandler.debugOrbit(p, angle);
        }

        String bulwark = NanonaitorsArsenal.MOD_ID + ":sun_war_bulwark";
        add("sun_war_bulwark", "carry, two hands", bulwark, null, in -> in.active = false);
        add("sun_war_bulwark", "guard, two hands", bulwark, null, in -> in.active = true)
            .raise = net.minecraft.util.EnumHand.MAIN_HAND;
        add("sun_war_bulwark", "one hand (struggle)", bulwark, torch, in -> in.active = false);
        add("sun_war_bulwark", "in offhand, guard", null, bulwark, in -> in.active = true)
            .raise = net.minecraft.util.EnumHand.OFF_HAND;

        String scimitar = NanonaitorsArsenal.MOD_ID + ":scimitar_iron";
        add("scimitars", "guard", scimitar, scimitar, in -> in.attackPhase = -1)
            .raise = net.minecraft.util.EnumHand.MAIN_HAND;
        for (float phase : new float[] {0.15F, 0.4F, 0.6F, 0.85F}) {
            add("scimitars", "bash " + Math.round(phase * 100) + "%", scimitar, scimitar, in -> in.attackPhase = phase)
                .raise = net.minecraft.util.EnumHand.MAIN_HAND;
        }

        for (float phase : new float[] {0.3F, 0.55F}) {
            Shot first = add("scimitars", "first person bash " + Math.round(phase * 100) + "%", scimitar, scimitar,
                in -> in.attackPhase = phase);
            first.raise = net.minecraft.util.EnumHand.MAIN_HAND;
            first.firstPerson = true;
            first.live = p -> com.nanonaitor.arsenal.client.pose.AttackTiming.debugPhase = phase;
        }

        String claws = NanonaitorsArsenal.MOD_ID + ":claws_iron";
        String linked = NanonaitorsArsenal.MOD_ID + ":linked_claw_iron";
        add("claws", "ready", claws, linked, in -> in.attackPhase = -1);
        for (float phase : new float[] {0.12F, 0.3F, 0.45F}) {
            add("claws", "right rake " + Math.round(phase * 100) + "%", claws, linked,
                in -> { in.attackPhase = phase; in.attackCount = 1; in.offAttackPhase = -1; })
                .live = p -> com.nanonaitor.arsenal.client.pose.AttackTiming.debugPhase = phase;
        }
        add("claws", "both hands 35%", claws, linked,
            in -> { in.attackPhase = 0.35F; in.attackCount = 1; in.offAttackPhase = 0.35F; in.offAttackCount = 1; })
            .live = p -> com.nanonaitor.arsenal.client.pose.AttackTiming.debugPhase = 0.35F;
        add("claws", "third-hit lunge 40%", claws, linked,
            in -> { in.attackPhase = 0.4F; in.attackCount = 3; in.offAttackPhase = -1; })
            .live = p -> com.nanonaitor.arsenal.client.pose.AttackTiming.debugPhase = 0.4F;

        // Probe: Blade Staff + Tartsy Shield with right-click held; logs whether the shield is up.
        String tartsy = NanonaitorsArsenal.MOD_ID + ":tartsy_shield";
        add("probe", "staff + tartsy, right-click held", staff, tartsy, in -> {})
            .live = PoseCapture::probeHoldUse;
        add("probe", "staff + vanilla shield, right-click held", staff, "minecraft:shield", in -> {})
            .live = PoseCapture::probeHoldUse;
        add("probe", "sword + tartsy, right-click held", "minecraft:iron_sword", tartsy, in -> {})
            .live = PoseCapture::probeHoldUse;

        String morning = NanonaitorsArsenal.MOD_ID + ":morning_star_iron";
        add("morning_star", "charging", morning, null, in -> { in.active = true; in.attackPhase = -1; });
        add("morning_star", "smash 15%", morning, null, in -> { in.active = false; in.attackPhase = 0.15F; });
        add("morning_star", "smash 40%", morning, null, in -> { in.active = false; in.attackPhase = 0.40F; });
        for (float charge : new float[] {0.0F, 0.5F, 1.0F}) {
            Shot first = add("morning_star", "first person charge " + Math.round(charge * 100) + "%", morning, null,
                in -> in.active = true);
            first.firstPerson = true;
            first.live = p -> com.nanonaitor.arsenal.client.ModernWeaponInputHandler.debugMorningCharge = charge;
        }
    }

    private static boolean active() {
        if (active == null) {
            File marker = new File(Minecraft.getMinecraft().mcDataDir, MARKER);
            active = marker.isFile() && !WeaponClips.requested(marker);
            if (active) {
                buildShots();
                NanonaitorsArsenal.LOGGER.info("Arsenal pose capture: {} shots queued", SHOTS.size());
            }
        }
        return active;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !active()) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (!launched && mc.currentScreen instanceof GuiMainMenu) {
            launched = true;
            WorldSettings settings = new WorldSettings(4242L, GameType.CREATIVE, false, false, WorldType.FLAT);
            settings.enableCommands();
            mc.launchIntegratedServer(WORLD, WORLD, settings);
            return;
        }
        if (mc.player == null || mc.world == null || mc.getIntegratedServer() == null) return;
        // First-person shots need the GUI pass on: it also draws the hands.
        mc.gameSettings.hideGUI = !(shotIndex >= 0 && shotIndex < SHOTS.size() && SHOTS.get(shotIndex).firstPerson);
        mc.gameSettings.thirdPersonView = shotIndex >= 0 && shotIndex < SHOTS.size()
            && SHOTS.get(shotIndex).firstPerson ? 0 : 2;
        mc.gameSettings.fovSetting = 50.0F;
        mc.player.rotationYaw = mc.player.prevRotationYaw = 180.0F;
        float shotPitch = shotIndex >= 0 && shotIndex < SHOTS.size() && SHOTS.get(shotIndex).pitch != null
            ? SHOTS.get(shotIndex).pitch : 0.0F;
        mc.player.rotationPitch = mc.player.prevRotationPitch = shotPitch;
        if (++worldTicks == 40) prepareWorld(mc);
        if (shotIndex >= 0 && shotIndex < SHOTS.size()) {
            // Keep a raised shield up: the game lowers it whenever the use key is not held.
            net.minecraft.util.EnumHand raise = SHOTS.get(shotIndex).raise;
            if (raise != null && !mc.player.isHandActive()) mc.player.setActiveHand(raise);
            if (raise == null && SHOTS.get(shotIndex).live != (Consumer<EntityPlayer>) PoseCapture::probeHoldUse
                && !"probe".equals(SHOTS.get(shotIndex).sheet) && mc.player.isHandActive()) mc.player.resetActiveHand();
            Consumer<EntityPlayer> live = SHOTS.get(shotIndex).live;
            if (live != null) live.accept(mc.player);
        }
        if (worldTicks < 80 || captureNow) return;
        if (waitTicks > 0) {
            waitTicks--;
            return;
        }
        if (shotIndex < 0 || view >= VIEWS.length) {
            if (shotIndex >= 0) finishRow();
            shotIndex++;
            view = 0;
            if (shotIndex >= SHOTS.size()) {
                writeSheets(mc);
                WeaponPoses.debugOverride = null;
                WeaponPoses.debugAngles = null;
                active = false;
                mc.shutdown();
                return;
            }
            Shot shot = SHOTS.get(shotIndex);
            equip(mc, shot);
            WeaponPoses.debugOverride = shot.override;
            WeaponPoses.debugAngles = shot.angles;
            currentRow = new BufferedImage[VIEWS.length];
            waitTicks = shot.wait;
            return;
        }
        captureNow = true;
    }

    @SubscribeEvent
    public static void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !captureNow || active == null || !active) return;
        Minecraft mc = Minecraft.getMinecraft();
        BufferedImage screen = ScreenShotHelper.createScreenshot(mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
        currentRow[view] = SHOTS.get(shotIndex).firstPerson ? fit(screen) : crop(screen);
        captureNow = false;
        view++;
        waitTicks = 3;
    }

    /**
     * Orbits the third-person camera, not the body, so each view sees the player
     * from a fixed angle and effects drawn from the facing (chains) stay in place.
     */
    @SubscribeEvent
    public static void orbitCamera(net.minecraftforge.client.event.EntityViewRenderEvent.CameraSetup event) {
        if (active == null || !active || shotIndex < 0 || shotIndex >= SHOTS.size()
            || SHOTS.get(shotIndex).firstPerson) return;
        if (SHOTS.get(shotIndex).label.startsWith("flail")) {
            // Step back far enough to see the whole circle.
            net.minecraft.client.renderer.GlStateManager.translate(0.0F, 0.0F, SHOTS.get(shotIndex).firstPerson ? 0.0F : 5.0F);
            return;
        }
        event.setYaw(event.getYaw() - VIEWS[Math.min(view, VIEWS.length - 1)]);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void faceView(RenderPlayerEvent.Pre event) {
        if (active == null || !active || shotIndex < 0 || shotIndex >= SHOTS.size()) return;
        EntityPlayer player = event.getEntityPlayer();
        if (player != Minecraft.getMinecraft().player) return;
        float yaw = player.rotationYaw;
        player.renderYawOffset = player.prevRenderYawOffset = yaw;
        player.rotationYawHead = player.prevRotationYawHead = yaw;
        player.limbSwing = player.limbSwingAmount = player.prevLimbSwingAmount = 0.0F;
    }

    private static void prepareWorld(Minecraft mc) {
        MinecraftServer server = mc.getIntegratedServer();
        java.util.UUID id = mc.player.getUniqueID();
        server.addScheduledTask(() -> {
            EntityPlayerMP player = server.getPlayerList().getPlayerByUUID(id);
            if (player == null) return;
            player.world.setWorldTime(6000L);
            player.world.getGameRules().setOrCreateGameRule("doDaylightCycle", "false");
            player.world.getGameRules().setOrCreateGameRule("doMobSpawning", "false");
            player.world.getWorldInfo().setRaining(false);
            player.world.getWorldInfo().setThundering(false);
            standOnGround(player);
        });
    }

    /** The default flat world's surface is y = 4; the spawn chunk may not report a height yet. */
    private static void standOnGround(EntityPlayerMP player) {
        player.capabilities.isFlying = false;
        player.fallDistance = 0.0F;
        player.connection.setPlayerLocation(0.5D, 4.0D, 0.5D, 180.0F, 0.0F);
    }

    private static int probeTicks;

    /** Holds the use key as a player would, and logs client and server shield state each tick. */
    private static void probeHoldUse(EntityPlayer player) {
        Minecraft mc = Minecraft.getMinecraft();
        int key = mc.gameSettings.keyBindUseItem.getKeyCode();
        net.minecraft.client.settings.KeyBinding.setKeyBindState(key, true);
        if (probeTicks % 4 == 0) net.minecraft.client.settings.KeyBinding.onTick(key);
        EntityPlayerMP server = mc.getIntegratedServer().getPlayerList().getPlayerByUUID(player.getUniqueID());
        NanonaitorsArsenal.LOGGER.info("probe-detail [{}] t={} offhandId={} offCooldown={} mainCooldown={} itemInUse={}",
            SHOTS.get(shotIndex).label, probeTicks, System.identityHashCode(player.getHeldItemOffhand()),
            player.getCooldownTracker().hasCooldown(player.getHeldItemOffhand().getItem()),
            player.getCooldownTracker().hasCooldown(player.getHeldItemMainhand().getItem()), player.getItemInUseCount());
        EntityPlayerMP srv = mc.getIntegratedServer().getPlayerList().getPlayerByUUID(player.getUniqueID());
        NanonaitorsArsenal.LOGGER.info("probe-nbt t={} client off={} main={} | server off={} main={}", probeTicks,
            player.getHeldItemOffhand().getTagCompound(), player.getHeldItemMainhand().getTagCompound(),
            srv == null ? "-" : srv.getHeldItemOffhand().getTagCompound(), srv == null ? "-" : srv.getHeldItemMainhand().getTagCompound());
        NanonaitorsArsenal.LOGGER.info("probe [{}] t={} client active={} hand={} item={} | server active={} item={}",
            SHOTS.get(shotIndex).label, probeTicks, player.isHandActive(), player.getActiveHand(), player.getActiveItemStack().getItem().getRegistryName(),
            server != null && server.isHandActive(), server == null ? "-" : server.getActiveItemStack().getItem().getRegistryName());
        probeTicks++;
    }

    private static void equip(Minecraft mc, Shot shot) {
        probeTicks = 0;
        net.minecraft.client.settings.KeyBinding.setKeyBindState(mc.gameSettings.keyBindUseItem.getKeyCode(), false);
        com.nanonaitor.arsenal.client.pose.AttackTiming.debugPhase = -1.0F;
        com.nanonaitor.arsenal.client.ModernWeaponInputHandler.debugMorningCharge = -1.0F;
        com.nanonaitor.arsenal.client.pose.ScimitarBash.debugPhase = -1.0F;
        ItemStack main = stack(shot.main), off = stack(shot.off);
        MinecraftServer server = mc.getIntegratedServer();
        java.util.UUID id = mc.player.getUniqueID();
        server.addScheduledTask(() -> {
            EntityPlayerMP player = server.getPlayerList().getPlayerByUUID(id);
            if (player == null) return;
            standOnGround(player);
            player.inventory.setInventorySlotContents(player.inventory.currentItem, main.copy());
            player.inventory.offHandInventory.set(0, off.copy());
            player.inventoryContainer.detectAndSendChanges();
        });
        mc.player.inventory.setInventorySlotContents(mc.player.inventory.currentItem, main.copy());
        mc.player.inventory.offHandInventory.set(0, off.copy());
    }

    private static ItemStack stack(String id) {
        if (id == null) return ItemStack.EMPTY;
        String tag = id.contains("#") ? id.substring(id.indexOf('#') + 1) : "";
        if (!tag.isEmpty()) id = id.substring(0, id.indexOf('#'));
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(id));
        ItemStack stack = item == null ? ItemStack.EMPTY : new ItemStack(item);
        if (stack.isEmpty()) return stack;
        if (tag.equals("ench")) stack.addEnchantment(net.minecraft.init.Enchantments.UNBREAKING, 1);
        if (tag.equals("unbreaking3")) stack.addEnchantment(net.minecraft.init.Enchantments.UNBREAKING, 3);
        if (tag.equals("tome")) {
            // An Ancient Tome of Unbreaking III, written both ways a tome may store it.
            stack.addEnchantment(net.minecraft.init.Enchantments.UNBREAKING, 3);
            net.minecraft.nbt.NBTTagList stored = new net.minecraft.nbt.NBTTagList();
            net.minecraft.nbt.NBTTagCompound entry = new net.minecraft.nbt.NBTTagCompound();
            entry.setShort("id", (short) net.minecraft.enchantment.Enchantment.getEnchantmentID(net.minecraft.init.Enchantments.UNBREAKING));
            entry.setShort("lvl", (short) 3);
            stored.appendTag(entry);
            stack.getTagCompound().setTag("StoredEnchantments", stored);
        }
        return stack;
    }

    /** The whole screen, scaled to fit a cell (first-person shots). */
    private static BufferedImage fit(BufferedImage screen) {
        double k = Math.min(CELL_W / (double) screen.getWidth(), CELL_H / (double) screen.getHeight());
        int w = (int) (screen.getWidth() * k), h = (int) (screen.getHeight() * k);
        BufferedImage out = new BufferedImage(CELL_W, CELL_H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(screen, (CELL_W - w) / 2, (CELL_H - h) / 2, w, h, null);
        g.dispose();
        return out;
    }

    private static BufferedImage crop(BufferedImage screen) {
        // Layout is tuned for a 480-pixel-tall window; scale for larger windows.
        double s = screen.getHeight() / 480.0D;
        int cx = screen.getWidth() / 2, cy = screen.getHeight() / 2;
        int cw = (int) (CELL_W * s), ch = (int) (CELL_H * s);
        int x = Math.max(0, cx - cw / 2), y = Math.max(0, cy - (int) (150 * s));
        int w = Math.min(cw, screen.getWidth() - x), h = Math.min(ch, screen.getHeight() - y);
        BufferedImage out = new BufferedImage(CELL_W, CELL_H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(screen.getSubimage(x, y, w, h), 0, 0, (int) (w / s), (int) (h / s), null);
        g.dispose();
        return out;
    }

    private static void finishRow() {
        Shot shot = SHOTS.get(shotIndex);
        SHEETS.computeIfAbsent(shot.sheet, k -> new ArrayList<>()).add(currentRow);
        LABELS.computeIfAbsent(shot.sheet, k -> new ArrayList<>()).add(shot.label);
    }

    private static void writeSheets(Minecraft mc) {
        File dir = new File(mc.mcDataDir, "arsenal-pose-capture");
        dir.mkdirs();
        String mode = net.minecraftforge.fml.common.Loader.isModLoaded("mobends") ? "mobends" : "vanilla";
        for (Map.Entry<String, List<BufferedImage[]>> entry : SHEETS.entrySet()) {
            List<BufferedImage[]> rows = entry.getValue();
            List<String> labels = LABELS.get(entry.getKey());
            int width = CELL_W * VIEWS.length;
            int rowH = CELL_H + LABEL_H;
            BufferedImage sheet = new BufferedImage(width, rows.size() * rowH, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = sheet.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 15));
            for (int r = 0; r < rows.size(); r++) {
                int top = r * rowH;
                g.setColor(new Color(24, 24, 30));
                g.fillRect(0, top, width, LABEL_H);
                g.setColor(Color.WHITE);
                for (int v = 0; v < VIEWS.length; v++) {
                    g.drawString(labels.get(r) + " - " + VIEW_NAMES[v], v * CELL_W + 6, top + 16);
                    if (rows.get(r)[v] != null) g.drawImage(rows.get(r)[v], v * CELL_W, top + LABEL_H, null);
                }
                g.setColor(new Color(24, 24, 30));
                g.drawLine(CELL_W, top, CELL_W, top + rowH);
            }
            g.dispose();
            try {
                ImageIO.write(sheet, "png", new File(dir, mode + "_" + entry.getKey() + ".png"));
            } catch (java.io.IOException exception) {
                NanonaitorsArsenal.LOGGER.error("Arsenal pose capture: could not write sheet", exception);
            }
        }
        NanonaitorsArsenal.LOGGER.info("Arsenal pose capture done: {}", dir.getAbsolutePath());
    }
}
