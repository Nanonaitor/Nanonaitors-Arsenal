package com.nanonaitor.arsenal.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.nanonaitor.arsenal.combat.ArsenalEnchantments;
import com.nanonaitor.arsenal.item.ArsenalWeaponItem;
import com.nanonaitor.arsenal.item.WeaponKind;
import com.nanonaitor.arsenal.item.WeaponTier;
import com.nanonaitor.arsenal.registry.ModItems;
import java.util.Comparator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderLivingEvent.Post;
import org.joml.Quaternionf;

public final class ClientWeaponRenderer {
   private static final float FLAIL_HEAD_SCALE = 0.58F;
   private static final float FLAIL_LINK_SCALE = 0.2F;

   public static void render(Post<?, ?, ?> event) {
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft.player != null && minecraft.level != null) {
         AbstractClientPlayer player = minecraft.level.players().stream().min(Comparator.comparingDouble(candidate -> {
            double dxx = event.getState().x - candidate.getX();
            double dyx = event.getState().y - candidate.getY();
            double dzx = event.getState().z - candidate.getZ();
            return dxx * dxx + dyx * dyx + dzx * dzx;
         })).orElse(null);
         if (player != null) {
            double dx = event.getState().x - player.getX();
            double dy = event.getState().y - player.getY();
            double dz = event.getState().z - player.getZ();
            if (!(dx * dx + dy * dy + dz * dz > 0.5)) {
               if (player.getMainHandItem().getItem() instanceof ArsenalWeaponItem weapon) {
                  long var36 = minecraft.level.getGameTime();
                  boolean local = player == minecraft.player;
                  if (weapon.kind() == WeaponKind.BLADE_STAFF && modelFlag(player.getMainHandItem())) {
                     double partial = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
                     double bodyYaw = Math.toRadians(Mth.rotLerp((float)partial, player.yBodyRotO, player.yBodyRot));
                     renderSpinningItem(
                        event.getPoseStack(),
                        event.getNodeCollector(),
                        event.getState().lightCoords,
                        event.getState().outlineColor,
                        player.getMainHandItem().copy(),
                        0.0,
                        1.15,
                        0.0,
                        1.35F,
                        (float)((var36 + partial) * 72.0),
                        (float)(-Math.toDegrees(bodyYaw))
                     );
                  } else if (weapon.kind() != WeaponKind.FLAIL || (local ? !ClientControls.flailActive() : !player.isUsingItem())) {
                     if (weapon.kind() == WeaponKind.BALL_AND_CHAIN) {
                        double partial = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
                        double bodyYaw = Math.toRadians(Mth.rotLerp((float)partial, player.yBodyRotO, player.yBodyRot));
                        double sinBody = Math.sin(bodyYaw);
                        double cosBody = Math.cos(bodyYaw);
                        double handX = cosBody * 0.32 - sinBody * 0.12;
                        double handY = 1.2;
                        double handZ = sinBody * 0.32 + cosBody * 0.12;
                        boolean guarding = local
                           ? ClientControls.isBallGuarding(minecraft.player)
                           : player.isUsingItem() && player.getUseItem() == player.getMainHandItem() && !modelFlag(player.getMainHandItem());
                        if (guarding) {
                           renderItem(
                              event.getPoseStack(),
                              event.getNodeCollector(),
                              event.getState().lightCoords,
                              event.getState().outlineColor,
                              ballVisualStack(weapon.tier()),
                              -sinBody * 0.46,
                              1.08,
                              cosBody * 0.46,
                              0.842F
                           );
                        } else if (local && ClientControls.ballWindup(var36) || !local && modelFlag(player.getMainHandItem())) {
                           double angle = (var36 - (local ? ClientControls.ballStarted() : var36 - player.getTicksUsingItem()) + partial)
                              / ballSwingTicks(player, player.getMainHandItem(), local && ClientControls.ballWindBoost())
                              * Math.PI
                              * 2.0;
                           Vec3 anchor = ballWindupAnchor(player, (float)partial);
                           Vec3 ball = ballWindupHead(player, (float)partial, angle);
                           renderChain(event, player.getMainHandItem(), weapon.tier(), anchor.x, anchor.y, anchor.z, ball.x, ball.y, ball.z, 0.528F, true);
                        } else if (local && ClientControls.ballRelease(var36)) {
                           double progress = (var36 - ClientControls.ballReleaseStarted() + partial) / 16.0;
                           double travel = Math.sin(progress * Math.PI);
                           double distance = ClientControls.releasedDistance() * travel;
                           Vec3 look = ClientControls.releasedDirection();
                           Vec3 anchor = ballAnchor(look, player.isCrouching());
                           renderChain(
                              event,
                              player.getMainHandItem(),
                              weapon.tier(),
                              anchor.x,
                              anchor.y,
                              anchor.z,
                              anchor.x + look.x * distance,
                              anchor.y + look.y * distance,
                              anchor.z + look.z * distance,
                              0.48F + ClientControls.releasedCharge() * 0.05F,
                              true
                           );
                        }
                     }
                  } else {
                     double partial = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
                     Vec3 anchor = flailAnchor(player, (float)partial);
                     Vec3 head = flailHead(player, player.getMainHandItem(), var36 + partial, (float)partial);
                     renderChain(event, player.getMainHandItem(), weapon.tier(), anchor.x, anchor.y, anchor.z, head.x, head.y, head.z, 0.58F, false);
                  }
               }
            }
         }
      }
   }

   public static boolean renderFirstPerson(RenderHandEvent event) {
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft.player == null || minecraft.level == null) {
         return false;
      } else if (isDualScimitarGuard(minecraft, event.getItemStack())) {
         renderBlockingScimitar(event);
         return true;
      } else if (event.getHand() == InteractionHand.MAIN_HAND
         && ClientControls.isBallGuarding(minecraft.player)
         && event.getItemStack().getItem() instanceof ArsenalWeaponItem ball
         && ball.kind() == WeaponKind.BALL_AND_CHAIN) {
         renderItem(event.getPoseStack(), event.getNodeCollector(), event.getPackedLight(), 0, ballVisualStack(ball.tier()), 0.0, -0.52, -1.05, 0.842F);
         return true;
      } else if (event.getHand() == InteractionHand.MAIN_HAND && event.getItemStack().getItem() instanceof ArsenalWeaponItem weapon) {
         long var23 = minecraft.level.getGameTime();
         double partial = event.getPartialTick();
         if (weapon.kind() == WeaponKind.BATTERING_RAM && ClientControls.ramActive()) {
            double pulse = Math.sin((var23 + partial) * 0.85);
            event.getPoseStack().translate(-0.08, -0.08 + Math.abs(pulse) * 0.025, -0.42 - Math.max(0.0, pulse) * 0.035);
            event.getPoseStack().mulPose(Axis.XP.rotationDegrees(-7.0F));
         } else {
            if (weapon.kind() == WeaponKind.BLADE_STAFF && ClientControls.bladeStaffReflecting(var23)) {
               renderSpinningItem(
                  event.getPoseStack(),
                  event.getNodeCollector(),
                  event.getPackedLight(),
                  0,
                  event.getItemStack().copy(),
                  0.0,
                  -0.18,
                  -1.05,
                  1.6875F,
                  (float)((var23 + partial) * 72.0)
               );
               return true;
            }

            if (weapon.kind() == WeaponKind.MORNING_STAR && ClientControls.morningStarCharging()) {
               float progress = ClientControls.morningStarChargeProgress(var23);
               event.getPoseStack().translate(-0.08, -0.1 - 0.18 * progress, -0.16);
               event.getPoseStack().mulPose(Axis.XP.rotationDegrees(-12.0F - 35.0F * progress));
            } else if (weapon.kind() == WeaponKind.MORNING_STAR && ClientControls.morningStarSwing(var23)) {
               float progress = ClientControls.morningStarSwingProgress(var23, (float)partial);
               event.getPoseStack().translate(-0.08, -0.12, -0.2);
               event.getPoseStack().mulPose(Axis.ZP.rotationDegrees(-110.0F + 220.0F * progress));
            } else {
               if (weapon.kind() == WeaponKind.FLAIL && ClientControls.flailActive()) {
                  Vec3 anchor = flailAnchor(minecraft.player, (float)partial);
                  Vec3 head = flailHead(minecraft.player, event.getItemStack(), var23 + partial, (float)partial);
                  double yaw = Math.toRadians(Mth.rotLerp((float)partial, minecraft.player.yRotO, minecraft.player.getYRot()));
                  double pitch = Math.toRadians(Mth.lerp((float)partial, minecraft.player.xRotO, minecraft.player.getXRot()));
                  Vec3 cameraHand = worldToCamera(anchor.x, anchor.y - minecraft.player.getEyeHeight(), anchor.z, yaw, pitch);
                  Vec3 cameraHead = worldToCamera(head.x, head.y - minecraft.player.getEyeHeight(), head.z, yaw, pitch);
                  renderChain(
                     event.getPoseStack(),
                     event.getNodeCollector(),
                     event.getPackedLight(),
                     0,
                     weapon.tier(),
                     cameraHand.x,
                     cameraHand.y,
                     cameraHand.z,
                     cameraHead.x,
                     cameraHead.y,
                     cameraHead.z,
                     0.58F,
                     0.2F,
                     false
                  );
                  return true;
               }

               if (weapon.kind() == WeaponKind.BALL_AND_CHAIN && ClientControls.ballWindup(var23)) {
                  double viewYaw = Math.toRadians(Mth.rotLerp((float)partial, minecraft.player.yRotO, minecraft.player.getYRot()));
                  double pitch = Math.toRadians(Mth.lerp((float)partial, minecraft.player.xRotO, minecraft.player.getXRot()));
                  double angle = (var23 - ClientControls.ballStarted() + partial)
                     / ballSwingTicks(minecraft.player, event.getItemStack(), ClientControls.ballWindBoost())
                     * Math.PI
                     * 2.0;
                  Vec3 anchor = ballWindupAnchor(minecraft.player, (float)partial);
                  Vec3 ball = ballWindupHead(minecraft.player, (float)partial, angle);
                  Vec3 cameraHand = worldToCamera(anchor.x, anchor.y - minecraft.player.getEyeHeight(), anchor.z, viewYaw, pitch);
                  Vec3 cameraBall = worldToCamera(ball.x, ball.y - minecraft.player.getEyeHeight(), ball.z, viewYaw, pitch);
                  renderChain(
                     event.getPoseStack(),
                     event.getNodeCollector(),
                     event.getPackedLight(),
                     0,
                     weapon.tier(),
                     cameraHand.x,
                     cameraHand.y,
                     cameraHand.z,
                     cameraBall.x,
                     cameraBall.y,
                     cameraBall.z,
                     0.528F,
                     0.2F,
                     true
                  );
               } else if (weapon.kind() == WeaponKind.BALL_AND_CHAIN && ClientControls.ballRelease(var23)) {
                  double viewYaw = Math.toRadians(Mth.rotLerp((float)partial, minecraft.player.yRotO, minecraft.player.getYRot()));
                  double pitch = Math.toRadians(Mth.lerp((float)partial, minecraft.player.xRotO, minecraft.player.getXRot()));
                  double progress = (var23 - ClientControls.ballReleaseStarted() + partial) / 16.0;
                  double travel = Math.sin(progress * Math.PI);
                  double distance = ClientControls.releasedDistance() * travel;
                  Vec3 look = ClientControls.releasedDirection();
                  Vec3 anchor = ballAnchor(look, minecraft.player.isCrouching());
                  Vec3 cameraHand = worldToCamera(anchor.x, anchor.y - minecraft.player.getEyeHeight(), anchor.z, viewYaw, pitch);
                  Vec3 cameraBall = worldToCamera(
                     anchor.x + look.x * distance, anchor.y + look.y * distance - minecraft.player.getEyeHeight(), anchor.z + look.z * distance, viewYaw, pitch
                  );
                  renderChain(
                     event.getPoseStack(),
                     event.getNodeCollector(),
                     event.getPackedLight(),
                     0,
                     weapon.tier(),
                     cameraHand.x,
                     cameraHand.y,
                     cameraHand.z,
                     cameraBall.x,
                     cameraBall.y,
                     cameraBall.z,
                     0.48F + ClientControls.releasedCharge() * 0.05F,
                     0.2F,
                     true
                  );
                  return true;
               }
            }
         }

         return false;
      } else {
         return false;
      }
   }

   private static void renderChain(
      Post<?, ?, ?> event,
      ItemStack held,
      WeaponTier tier,
      double ax,
      double ay,
      double az,
      double bx,
      double by,
      double bz,
      float ballScale,
      boolean spikedHead
   ) {
      renderChain(
         event.getPoseStack(),
         event.getNodeCollector(),
         event.getState().lightCoords,
         event.getState().outlineColor,
         tier,
         ax,
         ay,
         az,
         bx,
         by,
         bz,
         ballScale,
         0.2F,
         spikedHead
      );
   }

   private static void renderChain(
      PoseStack pose,
      SubmitNodeCollector collector,
      int light,
      int outline,
      WeaponTier tier,
      double ax,
      double ay,
      double az,
      double bx,
      double by,
      double bz,
      float ballScale,
      float linkScale,
      boolean spikedHead
   ) {
      double dx = bx - ax;
      double dy = by - ay;
      double dz = bz - az;
      double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
      int links = Math.max(1, (int)Math.ceil(length / 0.28));

      for (int i = 1; i < links; i++) {
         double t = (double)i / links;
         renderLink(pose, collector, light, outline, ax + dx * t, ay + dy * t, az + dz * t, dx / length, dy / length, dz / length, linkScale, 0.0F);
      }

      if (spikedHead) {
         renderItem(pose, collector, light, outline, ballVisualStack(tier), bx, by, bz, ballScale);
      } else {
         renderCrossedFlailBall(pose, collector, light, outline, flailSpikeStack(tier), bx, by, bz, ballScale);
      }
   }

   private static void renderLink(
      PoseStack pose,
      SubmitNodeCollector collector,
      int light,
      int outline,
      double x,
      double y,
      double z,
      double dx,
      double dy,
      double dz,
      float scale,
      float twist
   ) {
      pose.pushPose();
      pose.translate(x, y, z);
      pose.mulPose(new Quaternionf().rotationTo(0.0F, 1.0F, 0.0F, (float)dx, (float)dy, (float)dz));
      pose.mulPose(Axis.YP.rotationDegrees(twist));
      pose.scale(scale, scale, scale);
      submitItem(pose, collector, light, outline, new ItemStack(ModItems.CHAIN_LINK_UPRIGHT.get()));
      pose.popPose();
   }

   private static void renderItem(
      PoseStack pose, SubmitNodeCollector collector, int light, int outline, ItemStack stack, double x, double y, double z, float scale
   ) {
      pose.pushPose();
      pose.translate(x, y, z);
      pose.scale(scale, scale, scale);
      submitItem(pose, collector, light, outline, stack);
      pose.popPose();
   }

   private static void renderBlockingScimitar(RenderHandEvent event) {
      boolean main = event.getHand() == InteractionHand.MAIN_HAND;
      double side = main ? 1.0 : -1.0;
      PoseStack pose = event.getPoseStack();
      pose.pushPose();
      pose.translate(side * 0.18, -0.25, -0.86);
      pose.mulPose(Axis.ZP.rotationDegrees((float)(-side * 66.0)));
      pose.mulPose(Axis.XP.rotationDegrees(-8.0F));
      pose.scale(main ? -0.79F : 0.79F, 0.79F, 0.79F);
      submitItem(pose, event.getNodeCollector(), event.getPackedLight(), 0, event.getItemStack().copy());
      pose.popPose();
   }

   private static void renderCrossedFlailBall(
      PoseStack pose, SubmitNodeCollector collector, int light, int outline, ItemStack stack, double x, double y, double z, float scale
   ) {
      renderRotatedItem(pose, collector, light, outline, stack, x, y, z, scale, 0.0F);
      renderRotatedItem(pose, collector, light, outline, stack, x, y, z, scale, 90.0F);
   }

   private static void renderRotatedItem(
      PoseStack pose, SubmitNodeCollector collector, int light, int outline, ItemStack stack, double x, double y, double z, float scale, float yaw
   ) {
      pose.pushPose();
      pose.translate(x, y, z);
      pose.mulPose(Axis.YP.rotationDegrees(yaw));
      pose.scale(scale, scale, scale);
      submitItem(pose, collector, light, outline, stack);
      pose.popPose();
   }

   private static void renderSpinningItem(
      PoseStack pose, SubmitNodeCollector collector, int light, int outline, ItemStack stack, double x, double y, double z, float scale, float angle
   ) {
      pose.pushPose();
      pose.translate(x, y, z);
      pose.mulPose(Axis.ZP.rotationDegrees(angle));
      pose.scale(scale, scale, scale);
      submitItem(pose, collector, light, outline, stack);
      pose.popPose();
   }

   private static void renderSpinningItem(
      PoseStack pose, SubmitNodeCollector collector, int light, int outline, ItemStack stack, double x, double y, double z, float scale, float angle, float yaw
   ) {
      pose.pushPose();
      pose.translate(x, y, z);
      pose.mulPose(Axis.YP.rotationDegrees(yaw));
      pose.translate(0.0, 0.0, 0.58);
      pose.mulPose(Axis.ZP.rotationDegrees(angle));
      pose.scale(scale, scale, scale);
      submitItem(pose, collector, light, outline, stack);
      pose.popPose();
   }

   private static Vec3 flailAnchor(Player player, float partial) {
      double yaw = Math.toRadians(Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot));
      double rightX = -Math.cos(yaw);
      double rightZ = -Math.sin(yaw);
      return new Vec3(rightX * 0.38, player.isCrouching() ? 1.0 : 1.2, rightZ * 0.38);
   }

   private static Vec3 flailHead(Player player, ItemStack stack, double time, float partial) {
      double angle = -time / ArsenalEnchantments.rotationTicks(player, stack) * Math.PI * 2.0;
      double yaw = Math.toRadians(Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot));
      double rightX = -Math.cos(yaw);
      double rightZ = -Math.sin(yaw);
      double forwardX = -Math.sin(yaw);
      double forwardZ = Math.cos(yaw);
      return new Vec3(
         rightX * Math.cos(angle) * 4.0 + forwardX * Math.sin(angle) * 4.0,
         player.isCrouching() ? 0.85 : 1.05,
         rightZ * Math.cos(angle) * 4.0 + forwardZ * Math.sin(angle) * 4.0
      );
   }

   private static Vec3 ballAnchor(Vec3 forward, boolean crouching) {
      double horizontal = Math.sqrt(forward.x * forward.x + forward.z * forward.z);
      double rightX = horizontal > 1.0E-4 ? -forward.z / horizontal : -1.0;
      double rightZ = horizontal > 1.0E-4 ? forward.x / horizontal : 0.0;
      return new Vec3(forward.x * 0.18 + rightX * 0.28, crouching ? 1.05 : 1.25, forward.z * 0.18 + rightZ * 0.28);
   }

   private static Vec3 ballWindupAnchor(Player player, float partial) {
      double yaw = Math.toRadians(Mth.rotLerp(partial, player.yRotO, player.getYRot()));
      return ballAnchor(new Vec3(-Math.sin(yaw), 0.0, Math.cos(yaw)), player.isCrouching());
   }

   private static Vec3 ballWindupHead(Player player, float partial, double angle) {
      double yaw = Math.toRadians(Mth.rotLerp(partial, player.yRotO, player.getYRot()));
      Vec3 forward = new Vec3(-Math.sin(yaw), 0.0, Math.cos(yaw));
      Vec3 anchor = ballAnchor(forward, player.isCrouching());
      double distance = 0.75 + Math.cos(angle) * 0.45;
      return new Vec3(anchor.x + forward.x * distance, anchor.y + Math.sin(angle) * 0.72, anchor.z + forward.z * distance);
   }

   private static int ballSwingTicks(Player player, ItemStack stack, boolean boosted) {
      int normal = ArsenalEnchantments.rotationTicks(player, stack);
      return Math.max(1, boosted ? (int)Math.ceil(normal * 0.5) : normal);
   }

   private static Vec3 worldToCamera(double x, double y, double z, double yaw, double pitch) {
      double cameraX = -Math.cos(yaw) * x - Math.sin(yaw) * z;
      double cameraZ = Math.sin(yaw) * x - Math.cos(yaw) * z;
      return new Vec3(cameraX, y * Math.cos(pitch) - cameraZ * Math.sin(pitch), cameraZ * Math.cos(pitch) + y * Math.sin(pitch));
   }

   private static boolean modelFlag(ItemStack stack) {
      CustomModelData data = stack.getOrDefault(DataComponents.CUSTOM_MODEL_DATA, CustomModelData.EMPTY);
      return !data.flags().isEmpty() && data.flags().get(0);
   }

   private static void submitItem(PoseStack pose, SubmitNodeCollector collector, int light, int outline, ItemStack stack) {
      ItemStackRenderState state = new ItemStackRenderState();
      Minecraft minecraft = Minecraft.getInstance();
      minecraft.getItemModelResolver().updateForTopItem(state, stack, ItemDisplayContext.NONE, minecraft.level, minecraft.player, stack.hashCode());
      state.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, outline);
   }

   private static ItemStack materialStack(WeaponTier tier) {
      return new ItemStack(switch (tier) {
         case WOOD -> Items.OAK_PLANKS;
         case STONE -> Items.COBBLESTONE;
         case COPPER -> Items.COPPER_BLOCK;
         case GOLD -> Items.GOLD_BLOCK;
         case IRON -> Items.IRON_BLOCK;
         case DIAMOND -> Items.DIAMOND_BLOCK;
         case NETHERITE -> Items.NETHERITE_BLOCK;
      });
   }

   private static ItemStack ballVisualStack(WeaponTier tier) {
      return new ItemStack(ModItems.BALL_VISUALS.get(tier).get());
   }

   private static ItemStack flailSpikeStack(WeaponTier tier) {
      return new ItemStack(ModItems.FLAIL_SPIKE_VISUALS.get(tier).get());
   }

   private static boolean isDualScimitarGuard(Minecraft minecraft, ItemStack stack) {
      return stack.getItem() instanceof ArsenalWeaponItem weapon && weapon.kind() == WeaponKind.SCIMITAR && minecraft.player.isUsingItem()
         ? minecraft.player.getMainHandItem().getItem() instanceof ArsenalWeaponItem main
            && main.kind() == WeaponKind.SCIMITAR
            && minecraft.player.getOffhandItem().getItem() instanceof ArsenalWeaponItem off
            && off.kind() == WeaponKind.SCIMITAR
         : false;
   }

   private ClientWeaponRenderer() {
   }
}
