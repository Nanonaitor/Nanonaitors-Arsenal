package com.nanonaitor.arsenal.combat;

import com.nanonaitor.arsenal.item.WeaponTier;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

public final class VisualEffects {
   public static void flail(ServerLevel level, ServerPlayer player, WeaponTier tier) {
      double base = Math.toRadians(player.getYRot());

      for (int i = 0; i < 32; i++) {
         double angle = base + (Math.PI * 2) * i / 32.0;
         level.sendParticles(
            ParticleTypes.SWEEP_ATTACK,
            player.getX() + Math.cos(angle) * 4.0,
            player.getY() + 1.0,
            player.getZ() + Math.sin(angle) * 4.0,
            1,
            0.0,
            0.0,
            0.0,
            0.0
         );
      }
   }

   public static void morningStarSweep(ServerLevel level, ServerPlayer player, WeaponTier tier, double range, double forwardReach) {
      Vec3 look = player.getLookAngle().multiply(1.0, 0.0, 1.0).normalize();
      Vec3 right = new Vec3(-look.z, 0.0, look.x);

      for (int i = 0; i <= 8; i++) {
         double side = -range + range * 2.0 * i / 8.0;
         Vec3 point = player.position().add(look.scale(forwardReach)).add(right.scale(side));
         level.sendParticles(ParticleTypes.SWEEP_ATTACK, point.x, player.getY() + 1.0, point.z, 1, 0.0, 0.0, 0.0, 0.0);
      }
   }

   public static void morningStarCharge(ServerLevel level, ServerPlayer player, double progress) {
      Vec3 look = player.getLookAngle().multiply(1.0, 0.0, 1.0);
      Vec3 right = new Vec3(-look.z, 0.0, look.x);
      Vec3 point = player.position().add(0.0, 1.85 + progress * 0.25, 0.0).add(right.scale(0.3)).subtract(look.scale(0.12));
      level.sendParticles(
         progress >= 1.0 ? ParticleTypes.ENCHANTED_HIT : ParticleTypes.CRIT, point.x, point.y, point.z, progress >= 1.0 ? 4 : 2, 0.08, 0.1, 0.08, 0.02
      );
   }

   public static void ballWindup(ServerLevel level, ServerPlayer player, WeaponTier tier, int charge) {
      Vec3 look = player.getLookAngle();
      level.sendParticles(
         ParticleTypes.CRIT,
         player.getX() + look.x * 1.2,
         player.getY() + 1.0 + Math.sin(player.tickCount * 0.5) * 0.7,
         player.getZ() + look.z * 1.2,
         3,
         0.08,
         0.08,
         0.08,
         0.02
      );
   }

   public static void armorFracture(ServerLevel level, LivingEntity target, int stacks) {
      double y = target.getY() + target.getBbHeight() * 0.55;
      level.sendParticles(
         ParticleTypes.DAMAGE_INDICATOR,
         target.getX(),
         y,
         target.getZ(),
         8 + stacks * 2,
         target.getBbWidth() * 0.35,
         target.getBbHeight() * 0.25,
         target.getBbWidth() * 0.35,
         0.12
      );
      level.sendParticles(
         ParticleTypes.CRIT, target.getX(), y, target.getZ(), 12, target.getBbWidth() * 0.45, target.getBbHeight() * 0.35, target.getBbWidth() * 0.45, 0.18
      );
   }

   public static void ballFullCharge(ServerLevel level, ServerPlayer player) {
      level.sendParticles(ParticleTypes.ENCHANTED_HIT, player.getX(), player.getY() + 1.1, player.getZ(), 24, 0.65, 0.55, 0.65, 0.16);
   }

   public static void ballRelease(ServerLevel level, ServerPlayer player, WeaponTier tier, CombatEvents.BallState state, double progress) {
      double distance = state.distance() * Math.sin(Math.PI * progress);
      Vec3 point = player.getEyePosition().add(player.getLookAngle().scale(distance));
      level.sendParticles(ParticleTypes.CRIT, point.x, point.y, point.z, 5, 0.12, 0.12, 0.12, 0.02);
   }

   private VisualEffects() {
   }
}
