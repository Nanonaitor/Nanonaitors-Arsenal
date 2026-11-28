package com.nanonaitor.arsenal.client;

import com.nanonaitor.arsenal.NanonaitorsArsenal;
import com.nanonaitor.arsenal.compat.ArsenalCompatManager;
import com.nanonaitor.arsenal.item.ItemBatteringRam;
import com.nanonaitor.arsenal.network.BatteringRamChargeMessage;
import com.nanonaitor.arsenal.network.ModNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumHand;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;

@Mod.EventBusSubscriber(modid = NanonaitorsArsenal.MOD_ID, value = Side.CLIENT)
public final class BatteringRamInputHandler {
    private static long lastHeartbeatTick = Long.MIN_VALUE;
    private static boolean cameraLocked;
    /** Crashed into a wall: no charge until the use key is let go. */
    private static boolean crashLock;
    /** The press was meant for a door, chest, villager...: no charge until the use key is let go. */
    private static boolean interactLock;
    private static boolean useWasDown;
    private static float lockedYaw;
    private static float lockedPitch;

    private BatteringRamInputHandler() {}

    /** The server ended the charge against a wall. */
    public static void crashed() {
        crashLock = true;
        cameraLocked = false;
    }

    /** Stable local render state; vanilla may briefly reset active-hand use while attacking. */
    public static boolean isCharging(EntityPlayer player) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (player == minecraft.player) {
            return cameraLocked
                && minecraft.gameSettings.keyBindUseItem.isKeyDown()
                && player.getHeldItemMainhand().getItem() instanceof ItemBatteringRam
                && ArsenalCompatManager.canUseTwoHanded(player);
        }
        return player.isHandActive()
            && player.getActiveItemStack() == player.getHeldItemMainhand();
    }

    /**
     * A right-click aimed at something usable opens or uses it instead of
     * charging: blocks with a block entity (chests, furnaces, modded machines),
     * doors, gates, levers, buttons, beds, crafting tables, anvils, and
     * non-hostile creatures (villagers, horses, pets). Walls and monsters still
     * start a charge.
     */
    private static boolean aimsAtUsable(Minecraft mc) {
        net.minecraft.util.math.RayTraceResult hit = mc.objectMouseOver;
        if (hit == null || mc.world == null) return false;
        if (hit.typeOfHit == net.minecraft.util.math.RayTraceResult.Type.ENTITY) {
            return hit.entityHit != null && !(hit.entityHit instanceof net.minecraft.entity.monster.IMob);
        }
        if (hit.typeOfHit != net.minecraft.util.math.RayTraceResult.Type.BLOCK) return false;
        net.minecraft.block.state.IBlockState state = mc.world.getBlockState(hit.getBlockPos());
        net.minecraft.block.Block block = state.getBlock();
        return block.hasTileEntity(state) || block instanceof net.minecraft.block.BlockDoor
            || block instanceof net.minecraft.block.BlockTrapDoor || block instanceof net.minecraft.block.BlockFenceGate
            || block instanceof net.minecraft.block.BlockLever || block instanceof net.minecraft.block.BlockButton
            || block instanceof net.minecraft.block.BlockBed || block instanceof net.minecraft.block.BlockWorkbench
            || block instanceof net.minecraft.block.BlockAnvil;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft minecraft = Minecraft.getMinecraft();
        EntityPlayer player = minecraft.player;
        if (player == null) {
            cameraLocked = false;
            return;
        }
        boolean holdingRam = player.getHeldItemMainhand().getItem() instanceof ItemBatteringRam;
        boolean useDown = minecraft.gameSettings.keyBindUseItem.isKeyDown();
        if (crashLock && !useDown) crashLock = false;
        if (!useDown) interactLock = false;
        else if (!useWasDown && holdingRam) interactLock = aimsAtUsable(minecraft);
        useWasDown = useDown;
        boolean hasChargeEnergy = com.nanonaitor.arsenal.combat.BatteringRamCombat.hasChargeEnergy(player);
        boolean canCharge = holdingRam && ArsenalCompatManager.canUseTwoHanded(player)
            && !ShieldUsePriority.requested(player)
            && !com.nanonaitor.arsenal.combat.AbilityUseRules.cooling(player,player.getHeldItemMainhand())
            && hasChargeEnergy && !crashLock && !interactLock
            && minecraft.currentScreen == null
            && minecraft.gameSettings.keyBindUseItem.isKeyDown();
        if (!canCharge) {
            cameraLocked = false;
            if (holdingRam && player.isHandActive()
                && player.getActiveHand() == EnumHand.MAIN_HAND) {
                player.resetActiveHand();
            }
            return;
        }
        if (!cameraLocked) {
            cameraLocked = true;
            lockedYaw = player.rotationYaw;
            lockedPitch = player.rotationPitch;
        }
        player.rotationYaw = lockedYaw;
        player.prevRotationYaw = lockedYaw;
        player.rotationYawHead = lockedYaw;
        player.prevRotationYawHead = lockedYaw;
        player.renderYawOffset = lockedYaw;
        player.prevRenderYawOffset = lockedYaw;
        player.rotationPitch = lockedPitch;
        player.prevRotationPitch = lockedPitch;
        if (!player.isHandActive()) {
            player.setActiveHand(EnumHand.MAIN_HAND);
        }
        long now = player.world.getTotalWorldTime();
        if (lastHeartbeatTick == Long.MIN_VALUE || now < lastHeartbeatTick
            || now - lastHeartbeatTick >= 2L) {
            lastHeartbeatTick = now;
            ModNetwork.CHANNEL.sendToServer(new BatteringRamChargeMessage());
        }
    }
}
