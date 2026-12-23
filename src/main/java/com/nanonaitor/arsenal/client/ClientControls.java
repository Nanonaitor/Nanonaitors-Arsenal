package com.nanonaitor.arsenal.client;

import com.nanonaitor.arsenal.combat.ArsenalEnchantments;
import com.nanonaitor.arsenal.combat.CombatEvents;
import com.nanonaitor.arsenal.item.ArsenalShieldItem;
import com.nanonaitor.arsenal.item.ArsenalWeaponItem;
import com.nanonaitor.arsenal.item.WeaponKind;
import com.nanonaitor.arsenal.item.WeaponTier;
import com.nanonaitor.arsenal.network.ModNetwork;
import java.util.ArrayList;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.InputEvent.InteractionKeyMappingTriggered;
import net.minecraftforge.event.TickEvent.ClientTickEvent.Post;

public final class ClientControls {
   private static boolean ballWasDown;
   private static boolean ballWindBoostWasDown;
   private static boolean flailWasDown;
   private static boolean tartsyWasDown;
   private static boolean morningStarCharging;
   private static boolean mainClawWasDown;
   private static boolean offhandClawWasDown;
   private static boolean clawNextOffhand;
   private static boolean offhandScimitarWasDown;
   private static boolean scimitarNextOffhand;
   private static boolean menuBulwarkGuard;
   private static boolean scimitarBashLatched;
   private static boolean shieldAttackLatched;
   private static boolean bladeStaffUseLatched;
   private static long lastFlailHeartbeat = Long.MIN_VALUE;
   private static long lastHeartbeat = Long.MIN_VALUE;
   private static boolean ramLocked;
   private static float lockedYaw;
   private static float lockedPitch;
   private static long flailVisualUntil = Long.MIN_VALUE;
   private static long ballStarted = Long.MIN_VALUE;
   private static long ballReleaseStarted = Long.MIN_VALUE;
   private static long morningStarStarted = Long.MIN_VALUE;
   private static long morningStarSwingStarted = Long.MIN_VALUE;
   private static long lastMorningStarHeartbeat = Long.MIN_VALUE;
   private static long lastClawAttack = Long.MIN_VALUE;
   private static long lastScimitarAttack = Long.MIN_VALUE;
   private static boolean morningStarFullSwing;
   private static int releasedCharge;
   private static int ballCharge;
   private static long nextBallSwing = Long.MIN_VALUE;
   private static double releasedDistance;
   private static Vec3 releasedDirection = Vec3.ZERO;
   private static ItemStack activeFlailSprite = ItemStack.EMPTY;
   private static ItemStack activeBallSprite = ItemStack.EMPTY;
   private static UUID activePlayer;
   private static long bladeStaffReflectUntil = Long.MIN_VALUE;

   public static void register() {
      Post.BUS.addListener(ClientControls::tick);
      InteractionKeyMappingTriggered.BUS.addListener(ClientControls::interaction);
      net.minecraftforge.client.event.RenderLivingEvent.Post.BUS.addListener(ClientWeaponRenderer::render);
      RenderHandEvent.BUS.addListener(ClientWeaponRenderer::renderFirstPerson);
   }

   private static void tick(Post event) {
      Minecraft minecraft = Minecraft.getInstance();
      LocalPlayer player = minecraft.player;
      if (player == null) {
         activePlayer = null;
         clearFlailSprite();
         clearBallSprite();
         ballWindBoostWasDown = false;
         ballWasDown = false;
         flailWasDown = false;
         tartsyWasDown = false;
         ramLocked = false;
         morningStarCharging = false;
         offhandClawWasDown = false;
         mainClawWasDown = false;
      } else {
         if (!player.getUUID().equals(activePlayer)) {
            clearFlailSprite();
            clearBallSprite();
            ramLocked = false;
            tartsyWasDown = false;
            flailWasDown = false;
            ballWindBoostWasDown = false;
            ballWasDown = false;
            offhandScimitarWasDown = false;
            offhandClawWasDown = false;
            mainClawWasDown = false;
            morningStarCharging = false;
            menuBulwarkGuard = false;
            bladeStaffUseLatched = false;
            bladeStaffReflectUntil = Long.MIN_VALUE;
            nextBallSwing = Long.MIN_VALUE;
            ballReleaseStarted = Long.MIN_VALUE;
            ballStarted = Long.MIN_VALUE;
            lastHeartbeat = Long.MIN_VALUE;
            lastFlailHeartbeat = Long.MIN_VALUE;
            morningStarSwingStarted = Long.MIN_VALUE;
            morningStarStarted = Long.MIN_VALUE;
            lastMorningStarHeartbeat = Long.MIN_VALUE;
            lastScimitarAttack = Long.MIN_VALUE;
            lastClawAttack = Long.MIN_VALUE;
            releasedDirection = Vec3.ZERO;
            activePlayer = player.getUUID();
         }

         boolean attack = minecraft.screen == null && minecraft.options.keyAttack.isDown();
         if (!attack) {
            scimitarBashLatched = false;
            shieldAttackLatched = false;
         }

         if (!minecraft.options.keyUse.isDown()) {
            bladeStaffUseLatched = false;
         }

         updateScimitarGuardModels(player);
         tickMenuBulwarkGuard(minecraft, player);
         tickOffhandScimitars(minecraft, player, attack);
         boolean tartsyDown = attack
            && player.isUsingItem()
            && player.getUseItem().getItem() instanceof ArsenalShieldItem tartsy
            && tartsy.shieldType() == ArsenalShieldItem.Type.TARTSY;
         if (tartsyDown && !tartsyWasDown) {
            ModNetwork.send((byte)8, true);
         }

         tartsyWasDown = tartsyDown;
         if (attack
            && player.isUsingItem()
            && player.getMainHandItem().getItem() instanceof ArsenalWeaponItem main
            && main.kind() == WeaponKind.SCIMITAR
            && player.getOffhandItem().getItem() instanceof ArsenalWeaponItem off
            && off.kind() == WeaponKind.SCIMITAR) {
            if (!scimitarBashLatched) {
               scimitarBashLatched = true;
               ModNetwork.send((byte)7, true);
            }
         } else {
            if (attack
               && player.isUsingItem()
               && player.getUseItem().getItem() instanceof ArsenalShieldItem shield
               && shield.shieldType() == ArsenalShieldItem.Type.SUN_WAR
               && !shieldAttackLatched) {
               shieldAttackLatched = true;
               ModNetwork.send((byte)4, true);
            }

            if (!(player.getMainHandItem().getItem() instanceof ArsenalWeaponItem weapon)) {
               if (ballWasDown) {
                  ModNetwork.send((byte)2, false);
               }

               if (ballWindBoostWasDown) {
                  ModNetwork.send((byte)13, false);
               }

               if (flailWasDown) {
                  ModNetwork.send((byte)1, false);
               }

               if (ramLocked) {
                  ModNetwork.send((byte)3, false);
               }

               clearFlailSprite();
               clearBallSprite();
               if (morningStarCharging) {
                  ModNetwork.send((byte)10, false);
               }

               ballWindBoostWasDown = false;
               ballWasDown = false;
               flailWasDown = false;
               ramLocked = false;
               morningStarCharging = false;
               offhandClawWasDown = false;
               mainClawWasDown = false;
            } else {
               long now = player.level().getGameTime();
               if (!bladeStaffReflecting(now) && bladeStaffReflectUntil != Long.MIN_VALUE) {
                  bladeStaffReflectUntil = Long.MIN_VALUE;
                  if (player.isUsingItem() && player.getUseItem().getItem() instanceof ArsenalWeaponItem active && active.kind() == WeaponKind.BLADE_STAFF) {
                     player.stopUsingItem();
                  }
               }

               boolean emptyOffhand = player.getOffhandItem().isEmpty();
               if (weapon.kind() == WeaponKind.CLAWS) {
                  tickClawAutoAttacks(minecraft, player, now);
               } else {
                  offhandClawWasDown = false;
                  mainClawWasDown = false;
               }

               if (weapon.kind() == WeaponKind.MORNING_STAR) {
                  if (attack && !morningStarCharging && player.getAttackStrengthScale(0.5F) >= 1.0F) {
                     morningStarCharging = true;
                     morningStarStarted = now;
                     lastMorningStarHeartbeat = now;
                     // A raised off-hand guard stays up while charging.
                     if (!player.isUsingItem()) {
                        player.startUsingItem(InteractionHand.MAIN_HAND);
                     }
                     ModNetwork.send((byte)10, true);
                  }

                  if (morningStarCharging && attack && (now < lastMorningStarHeartbeat || now - lastMorningStarHeartbeat >= 2L)) {
                     lastMorningStarHeartbeat = now;
                     ModNetwork.send((byte)10, true);
                  }

                  if (morningStarCharging && !attack) {
                     morningStarFullSwing = morningStarChargeProgress(now) >= 1.0F;
                     morningStarSwingStarted = now;
                     morningStarCharging = false;
                     CombatEvents.stopMainHandUse(player);
                     player.swing(InteractionHand.MAIN_HAND, true);
                     player.resetAttackStrengthTicker();
                     ModNetwork.send((byte)10, false);
                  }
               } else if (morningStarCharging) {
                  morningStarCharging = false;
                  CombatEvents.stopMainHandUse(player);
                  ModNetwork.send((byte)10, false);
               }

               boolean flailDown = weapon.kind() == WeaponKind.FLAIL && attack && !isBlockingConventionalShield(player);
               updateFlailSprite(player.getMainHandItem(), flailDown);
               if (flailDown && !player.isUsingItem()) {
                  player.startUsingItem(InteractionHand.MAIN_HAND);
               }

               if (flailDown && (lastFlailHeartbeat == Long.MIN_VALUE || now < lastFlailHeartbeat || now - lastFlailHeartbeat >= 2L)) {
                  lastFlailHeartbeat = now;
                  flailVisualUntil = now + 3L;
                  ModNetwork.send((byte)1, true);
               }

               if (!flailDown && flailWasDown) {
                  ModNetwork.send((byte)1, false);
                  if (player.isUsingItem() && player.getUseItem().getItem() instanceof ArsenalWeaponItem active && active.kind() == WeaponKind.FLAIL) {
                     player.stopUsingItem();
                  }
               }

               flailWasDown = flailDown;
               if (weapon.kind() == WeaponKind.BALL_AND_CHAIN) {
                  boolean releasing = within(now, ballReleaseStarted, 16L);
                  boolean down = attack && emptyOffhand && !releasing && (!player.isUsingItem() || ballWasDown);
                  boolean windBoost = down && minecraft.options.keyUse.isDown();
                  if (windBoost != ballWindBoostWasDown) {
                     ModNetwork.send((byte)13, windBoost);
                     if (windBoost) {
                        nextBallSwing = Math.min(nextBallSwing, now + ballSwingTicks(player, player.getMainHandItem(), true));
                     }

                     ballWindBoostWasDown = windBoost;
                  }

                  if (down && !ballWasDown) {
                     ballStarted = now;
                     nextBallSwing = now;
                     ballCharge = 0;
                  }

                  if (down && now >= nextBallSwing) {
                     int maxCharges = weapon.tier() == WeaponTier.GOLD ? 2 : 3;
                     ballCharge = Math.min(maxCharges, ballCharge + 1);
                     nextBallSwing = now + ballSwingTicks(player, player.getMainHandItem(), windBoost);
                  }

                  if (down && (lastHeartbeat == Long.MIN_VALUE || now < lastHeartbeat || now - lastHeartbeat >= 2L)) {
                     lastHeartbeat = now;
                     ModNetwork.send((byte)2, true);
                  }

                  if (!down && ballWasDown) {
                     int maxCharges = weapon.tier() == WeaponTier.GOLD ? 2 : 3;
                     releasedCharge = Math.max(1, Math.min(maxCharges, ballCharge));
                     int effectiveCharge = weapon.tier() == WeaponTier.GOLD && releasedCharge >= 2 ? 3 : releasedCharge;
                     releasedDirection = player.getViewVector(1.0F).normalize();
                     releasedDistance = visibleThrowDistance(player, releasedDirection, effectiveCharge * 4.0);
                     ballReleaseStarted = now;
                     ModNetwork.send((byte)2, false);
                  }

                  updateBallSprite(player.getMainHandItem(), down || within(now, ballReleaseStarted, 16L) || isBallGuarding(player));
                  ballWasDown = down;
               } else if (ballWasDown) {
                  ModNetwork.send((byte)2, false);
                  if (ballWindBoostWasDown) {
                     ModNetwork.send((byte)13, false);
                  }

                  ballWindBoostWasDown = false;
                  ballWasDown = false;
                  clearBallSprite();
               } else {
                  if (ballWindBoostWasDown) {
                     ModNetwork.send((byte)13, false);
                  }

                  ballWindBoostWasDown = false;
                  clearBallSprite();
               }

               if (weapon.kind() == WeaponKind.BATTERING_RAM) {
                  boolean charging = attack && emptyOffhand && (player.isCreative() || player.getFoodData().getFoodLevel() > 6);
                  if (charging) {
                     if (!ramLocked) {
                        ramLocked = true;
                        lockedYaw = player.getYRot();
                        lockedPitch = player.getXRot();
                        player.resetAttackStrengthTicker();
                     }

                     if (!player.isUsingItem()) {
                        player.startUsingItem(InteractionHand.MAIN_HAND);
                     }

                     player.setYRot(lockedYaw);
                     player.yRotO = lockedYaw;
                     player.setXRot(lockedPitch);
                     player.xRotO = lockedPitch;
                     if (lastHeartbeat == Long.MIN_VALUE || now < lastHeartbeat || now - lastHeartbeat >= 2L) {
                        lastHeartbeat = now;
                        ModNetwork.send((byte)3, true);
                     }
                  } else {
                     if (ramLocked) {
                        ModNetwork.send((byte)3, false);
                     }

                     if (ramLocked
                        && player.isUsingItem()
                        && player.getUseItem().getItem() instanceof ArsenalWeaponItem active
                        && active.kind() == WeaponKind.BATTERING_RAM) {
                        player.stopUsingItem();
                     }

                     ramLocked = false;
                  }
               } else {
                  if (ramLocked) {
                     ModNetwork.send((byte)3, false);
                  }

                  ramLocked = false;
               }
            }
         }
      }
   }

   private static boolean interaction(InteractionKeyMappingTriggered event) {
      Minecraft minecraft = Minecraft.getInstance();
      LocalPlayer player = minecraft.player;
      if (event.isUseItem()
         && player != null
         && minecraft.screen == null
         && player.getMainHandItem().getItem() instanceof ArsenalWeaponItem staff
         && staff.kind() == WeaponKind.BLADE_STAFF
         && player.getOffhandItem().isEmpty()
         && !bladeStaffUseLatched
         && !anyBladeStaffCooling(player)
         && !bladeStaffReflecting(player.level().getGameTime())) {
         bladeStaffUseLatched = true;
         bladeStaffReflectUntil = player.level().getGameTime() + 20L;
         player.startUsingItem(InteractionHand.MAIN_HAND);
         ModNetwork.send((byte)6, true);
         event.setSwingHand(false);
         return true;
      } else if (event.isUseItem()
         && player != null
         && player.getMainHandItem().getItem() instanceof ArsenalWeaponItem ball
         && ball.kind() == WeaponKind.BALL_AND_CHAIN
         && (ballWasDown || ballRelease(player.level().getGameTime()))) {
         event.setSwingHand(false);
         return true;
      } else if (event.isAttack() && player != null && isBallGuarding(player)) {
         event.setSwingHand(false);
         return true;
      } else if (event.isAttack()
         && player != null
         && minecraft.screen == null
         && player.getMainHandItem().getItem() instanceof ArsenalWeaponItem held
         && (
            held.kind() == WeaponKind.FLAIL
               || held.kind() == WeaponKind.BATTERING_RAM
               || held.kind() == WeaponKind.MORNING_STAR
               || held.kind() == WeaponKind.CLAWS
               || held.kind() == WeaponKind.BALL_AND_CHAIN
         )) {
         event.setSwingHand(false);
         return true;
      } else if (!event.isAttack() && !event.isUseItem()
         || player == null
         || minecraft.screen != null
         || !(
            player.getMainHandItem().getItem() instanceof ArsenalWeaponItem weapon
               && weapon.kind() == WeaponKind.CLAWS
               && player.getOffhandItem().getItem() instanceof ArsenalWeaponItem linked
               && linked.kind() == WeaponKind.LINKED_CLAWS
         )) {
         return false;
      } else if (event.isAttack()) {
         return true;
      } else if (minecraft.hitResult != null && minecraft.hitResult.getType() == Type.BLOCK) {
         return false;
      } else {
         event.setSwingHand(false);
         return true;
      }
   }

   static boolean flailVisual(long now) {
      return now <= flailVisualUntil;
   }

   static boolean flailActive() {
      return flailWasDown;
   }

   static boolean ramActive() {
      return ramLocked;
   }

   static boolean bladeStaffReflecting(long now) {
      return now <= bladeStaffReflectUntil;
   }

   static boolean morningStarCharging() {
      return morningStarCharging;
   }

   static float morningStarChargeProgress(long now) {
      return morningStarCharging && morningStarStarted != Long.MIN_VALUE ? (float)Math.min(1.0, Math.max(0.0, (now - morningStarStarted) / 40.0)) : 0.0F;
   }

   static boolean morningStarSwing(long now) {
      return morningStarSwingStarted != Long.MIN_VALUE && now >= morningStarSwingStarted && now - morningStarSwingStarted < 7L;
   }

   static boolean morningStarFullSwing(long now) {
      return morningStarFullSwing && morningStarSwing(now);
   }

   static float morningStarSwingProgress(long now, float partial) {
      return morningStarSwing(now) ? Math.min(1.0F, ((float)(now - morningStarSwingStarted) + partial) / 7.0F) : 0.0F;
   }

   static boolean ballWindup(long now) {
      return ballWasDown && !within(now, ballReleaseStarted, 16L);
   }

   static boolean ballWindBoost() {
      return ballWasDown && ballWindBoostWasDown;
   }

   static int ballSwingTicks(LocalPlayer player, ItemStack stack, boolean boosted) {
      int normal = ArsenalEnchantments.rotationTicks(player, stack);
      return Math.max(1, boosted ? (int)Math.ceil(normal * 0.5) : normal);
   }

   static long ballStarted() {
      return ballStarted;
   }

   static boolean ballRelease(long now) {
      return within(now, ballReleaseStarted, 16L);
   }

   static long ballReleaseStarted() {
      return ballReleaseStarted;
   }

   static int releasedCharge() {
      return releasedCharge;
   }

   static double releasedDistance() {
      return releasedDistance;
   }

   static Vec3 releasedDirection() {
      return releasedDirection;
   }

   private static double visibleThrowDistance(LocalPlayer player, Vec3 direction, double requested) {
      if (direction.lengthSqr() < 1.0E-4) {
         return requested;
      } else {
         Vec3 start = player.getEyePosition();
         HitResult hit = player.level()
            .clip(new ClipContext(start, start.add(direction.normalize().scale(requested)), Block.COLLIDER, Fluid.NONE, CollisionContext.empty()));
         return hit instanceof BlockHitResult block ? start.distanceTo(block.getLocation()) : requested;
      }
   }

   private static boolean within(long now, long started, long duration) {
      return started != Long.MIN_VALUE && now >= started && now - started < duration;
   }

   private static boolean isBlockingConventionalShield(LocalPlayer player) {
      if (!player.isUsingItem()) {
         return false;
      } else {
         ItemStack active = player.getUseItem();
         if (!active.isEmpty() && active.getItem().getUseAnimation(active) == ItemUseAnimation.BLOCK) {
            Identifier id = BuiltInRegistries.ITEM.getKey(active.getItem());
            return id == null || !"defenders".equals(id.getNamespace());
         } else {
            return false;
         }
      }
   }

   private static void tickClawAutoAttacks(Minecraft minecraft, LocalPlayer player, long now) {
      double cooldown = 20.0 / Math.max(0.1, player.getAttributeValue(Attributes.ATTACK_SPEED));
      boolean paired = player.getOffhandItem().getItem() instanceof ArsenalWeaponItem linked && linked.kind() == WeaponKind.LINKED_CLAWS;
      boolean mainDown = minecraft.screen == null && minecraft.options.keyAttack.isDown();
      boolean offDown = minecraft.screen == null && paired && minecraft.options.keyUse.isDown();
      boolean charged = player.getAttackStrengthScale(0.5F) >= 1.0F;
      if ((mainDown || offDown) && charged && elapsed(now, lastClawAttack, cooldown)) {
         boolean offhand = offDown && (!mainDown || clawNextOffhand);
         player.swing(offhand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND, true);
         player.playSound(SoundEvents.PLAYER_ATTACK_NODAMAGE, 0.45F, offhand ? 1.18F : 1.05F);
         ModNetwork.send((byte)(offhand ? 5 : 9), true);
         lastClawAttack = now;
         if (mainDown && offDown) {
            clawNextOffhand = !clawNextOffhand;
         }

         player.resetAttackStrengthTicker();
      }

      mainClawWasDown = mainDown;
      offhandClawWasDown = offDown;
   }

   private static void tickOffhandScimitars(Minecraft minecraft, LocalPlayer player, boolean attack) {
      ItemStack main = player.getMainHandItem();
      ItemStack off = player.getOffhandItem();
      boolean mainScimitar = isScimitar(main);
      boolean offScimitar = isScimitar(off);
      boolean dual = mainScimitar && offScimitar;
      boolean use = minecraft.screen == null && minecraft.options.keyUse.isDown();
      if (player.isUsingItem()) {
         offhandScimitarWasDown = use;
      } else {
         boolean request = dual ? attack : offScimitar && use;
         double speed = 1.8 * (dual ? 2.0 : 1.0);
         long now = player.level().getGameTime();
         if (request && elapsed(now, lastScimitarAttack, 20.0 / speed)) {
            boolean offhand = !dual || scimitarNextOffhand;
            player.swing(offhand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND, true);
            player.playSound(SoundEvents.PLAYER_ATTACK_NODAMAGE, 0.42F, offhand ? 1.12F : 1.0F);
            ModNetwork.send((byte)11, offhand);
            lastScimitarAttack = now;
            if (dual) {
               scimitarNextOffhand = !scimitarNextOffhand;
               player.resetAttackStrengthTicker();
            }
         }

         offhandScimitarWasDown = use;
      }
   }

   private static boolean isScimitar(ItemStack stack) {
      return stack.getItem() instanceof ArsenalWeaponItem weapon && weapon.kind() == WeaponKind.SCIMITAR;
   }

   static boolean isBallGuarding(LocalPlayer player) {
      return !ballWasDown
         && Minecraft.getInstance().options.keyUse.isDown()
         && player.isUsingItem()
         && player.getUsedItemHand() == InteractionHand.MAIN_HAND
         && player.getUseItem().getItem() instanceof ArsenalWeaponItem weapon
         && weapon.kind() == WeaponKind.BALL_AND_CHAIN
         && player.getOffhandItem().isEmpty()
         && !ballRelease(player.level().getGameTime());
   }

   private static void updateScimitarGuardModels(LocalPlayer player) {
      boolean guard = player.isUsingItem() && isScimitar(player.getMainHandItem()) && isScimitar(player.getOffhandItem());
      if (isScimitar(player.getMainHandItem())) {
         setFlailFlag(player.getMainHandItem(), false);
      }

      if (isScimitar(player.getOffhandItem())) {
         setFlailFlag(player.getOffhandItem(), guard);
      }
   }

   private static boolean elapsed(long now, long prior, double cooldown) {
      return prior == Long.MIN_VALUE || now < prior || now - prior + 0.5 >= cooldown;
   }

   private static void tickMenuBulwarkGuard(Minecraft minecraft, LocalPlayer player) {
      boolean menu = minecraft.screen instanceof AbstractContainerScreen;
      InteractionHand hand = bulwarkHand(player);
      boolean guard = menu && hand != null && !player.getCooldowns().isOnCooldown(player.getItemInHand(hand));
      if (guard != menuBulwarkGuard) {
         menuBulwarkGuard = guard;
         if (guard) {
            player.startUsingItem(hand);
            ModNetwork.send((byte)12, true);
         } else {
            if (player.isUsingItem()
               && player.getUseItem().getItem() instanceof ArsenalShieldItem shield
               && shield.shieldType() == ArsenalShieldItem.Type.SUN_WAR) {
               player.stopUsingItem();
            }

            ModNetwork.send((byte)12, false);
         }
      }
   }

   private static InteractionHand bulwarkHand(LocalPlayer player) {
      if (player.getMainHandItem().getItem() instanceof ArsenalShieldItem shield
         && shield.shieldType() == ArsenalShieldItem.Type.SUN_WAR
         && player.getOffhandItem().isEmpty()) {
         return InteractionHand.MAIN_HAND;
      } else {
         return player.getOffhandItem().getItem() instanceof ArsenalShieldItem shield
               && shield.shieldType() == ArsenalShieldItem.Type.SUN_WAR
               && player.getMainHandItem().isEmpty()
            ? InteractionHand.OFF_HAND
            : null;
      }
   }

   private static boolean anyBladeStaffCooling(LocalPlayer player) {
      for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
         ItemStack stack = player.getInventory().getItem(i);
         if (stack.getItem() instanceof ArsenalWeaponItem weapon && weapon.kind() == WeaponKind.BLADE_STAFF && player.getCooldowns().isOnCooldown(stack)) {
            return true;
         }
      }

      return false;
   }

   private static void updateFlailSprite(ItemStack stack, boolean active) {
      if (!active) {
         clearFlailSprite();
      } else {
         if (activeFlailSprite != stack) {
            clearFlailSprite();
            activeFlailSprite = stack;
         }

         setFlailFlag(stack, true);
      }
   }

   private static void clearFlailSprite() {
      if (!activeFlailSprite.isEmpty()) {
         setFlailFlag(activeFlailSprite, false);
      }

      activeFlailSprite = ItemStack.EMPTY;
   }

   private static void updateBallSprite(ItemStack stack, boolean active) {
      if (!active) {
         clearBallSprite();
      } else {
         if (activeBallSprite != stack) {
            clearBallSprite();
            activeBallSprite = stack;
         }

         setFlailFlag(stack, true);
      }
   }

   private static void clearBallSprite() {
      if (!activeBallSprite.isEmpty()) {
         setFlailFlag(activeBallSprite, false);
      }

      activeBallSprite = ItemStack.EMPTY;
   }

   private static void setFlailFlag(ItemStack stack, boolean active) {
      CustomModelData old = stack.getOrDefault(DataComponents.CUSTOM_MODEL_DATA, CustomModelData.EMPTY);
      ArrayList<Boolean> flags = new ArrayList<>(old.flags());
      if (flags.isEmpty()) {
         flags.add(false);
      }

      if (flags.get(0) != active) {
         flags.set(0, active);
         stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(old.floats(), flags, old.strings(), old.colors()));
      }
   }

   private ClientControls() {
   }
}
