package com.nanonaitor.arsenal.client;

import com.nanonaitor.arsenal.NanonaitorsArsenal;
import com.nanonaitor.arsenal.combat.BallAndChainCombat;
import com.nanonaitor.arsenal.combat.BallChargeRules;
import com.nanonaitor.arsenal.item.ItemBallAndChain;
import com.nanonaitor.arsenal.network.BallAndChainThrowMessage;
import com.nanonaitor.arsenal.network.ModNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.client.event.InputUpdateEvent;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;

/**
 * Paddle ball: attack throws the ball; attacking again just as it comes back
 * knocks it out farther. Too early is a miss, and holding the button throws again
 * at base reach. Holding use (an ordinary item use) spins it, charging up bonus damage.
 */
@Mod.EventBusSubscriber(modid = NanonaitorsArsenal.MOD_ID, value = Side.CLIENT)
public final class BallAndChainInputHandler {
    /** Movement speed while spinning: vanilla slows item use to 20%, the spin only to 80%. */
    private static final float SPIN_MOVEMENT = 0.8F / 0.2F;
    private static final long NEVER = -1000L;

    private static boolean clicked;
    private static boolean attackWasDown;
    /** Clicked before the ball was close enough: this return no longer counts as timed. */
    private static boolean missed;
    /** When the last throw gets back to the hand, and when the next one may start. */
    private static long returnTick = NEVER, readyTick = NEVER;
    /** A throw was requested and has not arrived from the server yet. */
    private static long awaitingThrowUntil = NEVER;
    /** Dev capture tools only: treat the attack button as held. */
    public static boolean debugAttackHeld;

    private BallAndChainInputHandler() {}

    public static void cancelForShield(EntityPlayer player) {
        clicked = false;
        awaitingThrowUntil = NEVER;
        missed = true;
        BallAndChainAnimationHandler.cancelForShield(player);
        if (player.isHandActive() && player.getActiveItemStack().getItem() instanceof ItemBallAndChain)
            player.resetActiveHand();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onMouse(MouseEvent event) {
        if (ShieldInputHandler.handleShieldAttack(event)) return;
        Minecraft mc = Minecraft.getMinecraft();
        int key = mc.gameSettings.keyBindAttack.getKeyCode();
        if (key >= 0 || event.getButton() != key + 100 || mc.currentScreen != null) return;
        EntityPlayer player = mc.player;
        if (player == null || ShieldUsePriority.weaponAttackSuppressed(player)
            || !(player.getHeldItemMainhand().getItem() instanceof ItemBallAndChain)) return;
        // Own both edges: otherwise RLCombat starts an ordinary targeted melee swing.
        event.setCanceled(true);
        ClientInput.clearAttackKey(mc);
        if (event.isButtonstate()) clicked = true; // also catches clicks shorter than a tick
    }

    public static boolean isAttackPhysicallyDown() {
        if (debugAttackHeld) return true;
        Minecraft mc = Minecraft.getMinecraft();
        if (!mc.inGameHasFocus || mc.currentScreen != null) return false;
        int key = mc.gameSettings.keyBindAttack.getKeyCode();
        if (key < 0) {
            int button = key + 100;
            return button >= 0 && button < org.lwjgl.input.Mouse.getButtonCount()
                && org.lwjgl.input.Mouse.isButtonDown(button);
        }
        return key > 0 && key < org.lwjgl.input.Keyboard.KEYBOARD_SIZE
            && org.lwjgl.input.Keyboard.isKeyDown(key);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayer player = mc.player;
        boolean usable = player != null && mc.currentScreen == null
            && player.getHeldItemMainhand().getItem() instanceof ItemBallAndChain
            && !ShieldUsePriority.weaponAttackSuppressed(player);
        // START prevents held-click attacks in Minecraft's tick; END also
        // covers combat mods polling the binding after that tick.
        if (usable) ClientInput.clearAttackKey(mc);
        if (event.phase != TickEvent.Phase.END) return;
        boolean down = usable && isAttackPhysicallyDown()
            && !com.nanonaitor.arsenal.combat.AbilityUseRules.cooling(player, player.getHeldItemMainhand());
        boolean press = usable && (clicked || down && !attackWasDown);
        clicked = false;
        attackWasDown = down;
        if (player == null) {
            returnTick = readyTick = awaitingThrowUntil = NEVER;
            return;
        }
        long now = player.world.getTotalWorldTime();
        if (readyTick - now > 1000L) returnTick = readyTick = awaitingThrowUntil = NEVER; // another world's clock
        if (now < awaitingThrowUntil) return;
        if (press && BallChargeRules.inTime(now, returnTick, readyTick)) {
            requestThrow(now, !missed);
        } else if (press && now < readyTick) {
            missed = true;
        } else if ((press || down) && now >= readyTick) {
            requestThrow(now, false);
        }
    }

    private static void requestThrow(long now, boolean timed) {
        // A missed return still has to come all the way back first.
        if (!timed && now < readyTick) return;
        ModNetwork.CHANNEL.sendToServer(new BallAndChainThrowMessage(timed));
        awaitingThrowUntil = Math.max(now, readyTick) + 12L;
    }

    /** The server started this player's throw. */
    static void throwStarted(long now, int durationTicks, int readyTicks) {
        returnTick = now + durationTicks;
        readyTick = now + readyTicks;
        awaitingThrowUntil = NEVER;
        missed = false;
    }

    /** The next throw is on its way: keep the ball in view at the hand until it starts. */
    static boolean awaitingThrow() {
        Minecraft mc = Minecraft.getMinecraft();
        return mc.world != null && mc.world.getTotalWorldTime() < awaitingThrowUntil;
    }

    /** Fired before vanilla applies its item-use slowdown, so this offsets most of it. */
    @SubscribeEvent
    public static void onMovementInput(InputUpdateEvent event) {
        EntityPlayer player = event.getEntityPlayer();
        if (!BallAndChainCombat.holdsSpin(player) || player.isRiding()) return;
        event.getMovementInput().moveForward *= SPIN_MOVEMENT;
        event.getMovementInput().moveStrafe *= SPIN_MOVEMENT;
    }

    /** Only Arsenal's server-timed sound events may represent this weapon's attacks. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void suppressRlCombatSwingSound(PlaySoundEvent event) {
        if (event.getResultSound() == null) return;
        Minecraft minecraft = Minecraft.getMinecraft();
        EntityPlayer player = minecraft.player;
        if (player == null || !(player.getHeldItemMainhand().getItem() instanceof ItemBallAndChain)
            || minecraft.world == null) return;
        net.minecraft.client.audio.ISound playing = event.getResultSound();
        net.minecraft.util.ResourceLocation sound = playing.getSoundLocation();
        if (!ChainSwingSoundFilter.isExtraMeleeSound(sound.getResourceDomain(),
            sound.getResourcePath())) return;
        // RLCombat also schedules sounds after mouse-up, and vanilla attack
        // sounds can occur while an entity is targeted. Do not gate on input.
        // Restrict suppression to sounds originating at this player, not every
        // other player's attacks. Arsenal's namespaced timed sounds pass through.
        EntityPlayer source = minecraft.world.getClosestPlayer(playing.getXPosF(),
            playing.getYPosF(), playing.getZPosF(), 2.0D, false);
        if (source == player) {
            event.setResultSound(null);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onAttackEntity(AttackEntityEvent event) {
        if (com.nanonaitor.arsenal.combat.AttackProbe.isAreaProbe(event)) return; // e.g. Callable Horses' area check
        EntityPlayer player = event.getEntityPlayer();
        if (player.world.isRemote && player.getHeldItemMainhand().getItem()
            instanceof ItemBallAndChain) {
            event.setCanceled(true);
        }
    }
}
