package com.nanonaitor.arsenal.combat;

import com.nanonaitor.arsenal.compat.WorldEquipmentCompat;
import com.nanonaitor.arsenal.item.ArsenalShieldItem;
import com.nanonaitor.arsenal.item.ArsenalWeaponItem;
import com.nanonaitor.arsenal.item.WeaponKind;
import com.nanonaitor.arsenal.item.WeaponTier;
import com.nanonaitor.arsenal.registry.ModEffects;
import com.nanonaitor.arsenal.registry.ModItems;
import com.nanonaitor.arsenal.registry.ModSounds;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraftforge.event.TickEvent.PlayerTickEvent.Post;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent.LeftClickBlock;

public final class CombatEvents {
   private static final float BULWARK_BASE_DAMAGE = 1.0F;
   private static final float BULWARK_ARMOR_DAMAGE = 1.0F;
   private static final Identifier BULWARK_SLOW = Identifier.fromNamespaceAndPath("nanonaitors_arsenal", "bulwark_slow");
   private static final TagKey<Block> RAM_WOOD = ramTag("wood");
   private static final TagKey<Block> RAM_STONE = ramTag("stone");
   private static final TagKey<Block> RAM_IRON = ramTag("iron");
   private static final TagKey<Block> RAM_DIAMOND = ramTag("diamond");
   private static final Map<UUID, Long> LAST_FLAIL = new HashMap<>();
   private static final Map<UUID, ItemStack> ACTIVE_FLAIL_SPRITES = new HashMap<>();
   private static final Map<UUID, CombatEvents.BallState> BALLS = new HashMap<>();
   private static final Map<UUID, CombatEvents.RamState> RAMS = new HashMap<>();
   private static final Map<UUID, CombatEvents.MorningStarState> MORNING_STARS = new HashMap<>();
   private static final Map<UUID, Long> LAST_CLAW_OFFHAND = new HashMap<>();
   private static final Map<UUID, Long> LAST_SCIMITAR_ATTACK = new HashMap<>();
   private static final Map<UUID, CombatEvents.PendingMeleeAttack> PENDING_MELEE = new HashMap<>();
   private static final Map<UUID, CombatEvents.PendingBulwarkAttack> PENDING_BULWARK = new HashMap<>();
   private static final ThreadLocal<Boolean> LUNA_SPLASH = ThreadLocal.withInitial(() -> false);
   private static final ThreadLocal<Boolean> REFLECTING = ThreadLocal.withInitial(() -> false);
   private static final ThreadLocal<Boolean> STAFF_SPLASH = ThreadLocal.withInitial(() -> false);
   private static final Map<UUID, Long> STAFF_REFLECT_UNTIL = new HashMap<>();
   private static final Set<UUID> STAFF_REFLECTED = new HashSet<>();
   private static final Map<UUID, Long> TARTSY_DASH_UNTIL = new HashMap<>();
   private static final Map<UUID, Set<Integer>> TARTSY_DASH_HITS = new HashMap<>();
   private static final Map<String, Long> CLAW_PIERCE = new HashMap<>();
   private static final Map<UUID, Integer> GUARD_STRAIN = new HashMap<>();
   private static final Map<UUID, Long> LAST_STRAIN_DECAY = new HashMap<>();
   private static final Identifier PERMANENT_FRACTURE = Identifier.fromNamespaceAndPath("nanonaitors_arsenal", "ball_chain_fracture");
   private static final String TARTSY_CRIT = "ArsenalTartsyCritical";
   private static final String CLAW_LAST_HAND = "ArsenalClawLastHand";
   private static final String CLAW_LAST_TARGET = "ArsenalClawLastTarget";
   private static final String CLAW_CRIT_CHAIN = "ArsenalClawCritChain";

   public static boolean onLivingAttack(LivingAttackEvent event) {
      if (event.getEntity() instanceof Player player) {
         if (TARTSY_DASH_UNTIL.getOrDefault(player.getUUID(), Long.MIN_VALUE) >= player.level().getGameTime()) {
            return true;
         } else if (!REFLECTING.get()
            && player.getMainHandItem().getItem() instanceof ArsenalWeaponItem staff
            && staff.kind() == WeaponKind.BLADE_STAFF
            && STAFF_REFLECT_UNTIL.getOrDefault(player.getUUID(), Long.MIN_VALUE) >= player.level().getGameTime()
            && event.getSource().getEntity() instanceof LivingEntity attacker) {
            if (!player.level().isClientSide() && player.level() instanceof ServerLevel level) {
               float returned = staff.tier() == WeaponTier.WOOD ? 1.0F : event.getAmount() * staff.tier().reflectionMultiplier();
               boolean reverso = ArsenalEnchantments.level(player, player.getMainHandItem(), "reverso") > 0;
               REFLECTING.set(true);

               boolean successful;
               try {
                  if (reverso) {
                     player.heal(returned);
                     successful = returned > 0.0F;
                  } else {
                     successful = attacker.hurtServer(level, player.damageSources().playerAttack(player), returned);
                  }
               } finally {
                  REFLECTING.set(false);
               }

               if (reverso) {
                  player.getMainHandItem().setDamageValue(Math.max(0, player.getMainHandItem().getDamageValue() - (int)Math.ceil(returned)));
               }

               if (successful) {
                  level.playSound(
                     null,
                     player.blockPosition(),
                     reverso ? ModSounds.REVERSO_HEAL.get() : ModSounds.BLADE_STAFF_REFLECT.get(),
                     SoundSource.PLAYERS,
                     1.0F,
                     1.0F
                  );
               }

               damage(player.getMainHandItem(), player, (int)Math.floor(event.getAmount()));
               STAFF_REFLECTED.add(player.getUUID());
               STAFF_REFLECT_UNTIL.remove(player.getUUID());
               setBladeStaffActive(player, false);
               addBladeStaffCooldown(player, recoveryCooldown(player, player.getMainHandItem(), 10));
               player.stopUsingItem();
               if (event.getSource().getDirectEntity() != event.getSource().getEntity()) {
                  attacker.addEffect(new MobEffectInstance(ModEffects.STUNNED.getHolder().orElseThrow(), 20, 0, false, true, true));
               }
            }

            return true;
         } else {
            ItemStack active = player.getUseItem();
            DamageSource source = event.getSource();
            if (active.getItem() instanceof ArsenalWeaponItem chain
               && chain.kind() == WeaponKind.BALL_AND_CHAIN
               && player.getMainHandItem() == active
               && player.getOffhandItem().isEmpty()
               && !BALLS.containsKey(player.getUUID())
               && source.getEntity() != null
               && sunWarBlocks(source)) {
               if (!player.level().isClientSide()) {
                  damage(active, player, 1);
                  EnchantmentHelper.doPostAttackEffects((ServerLevel)player.level(), player, source);
                  ((ServerLevel)player.level()).playSound(null, player.blockPosition(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, 0.85F, 0.92F);
               }

               return true;
            } else if (isDualScimitarGuard(player) && source.getEntity() != null) {
               if (!player.level().isClientSide()) {
                  int wear = Math.max(1, (int)Math.ceil(event.getAmount() / 2.0F));
                  damage(player.getMainHandItem(), player, wear);
                  damage(player.getOffhandItem(), player, wear);
                  EnchantmentHelper.doPostAttackEffects((ServerLevel)player.level(), player, source);
                  if (source.getEntity() instanceof LivingEntity attacker && attacker.getMainHandItem().getItem() instanceof AxeItem) {
                     int endure = Math.min(
                        2,
                        ArsenalEnchantments.level(player, player.getMainHandItem(), "endure")
                           + ArsenalEnchantments.level(player, player.getOffhandItem(), "endure")
                     );
                     if (endure == 0 || player.getRandom().nextFloat() >= 0.25F * endure) {
                        int cooldown = Math.max(1, Math.round(100.0F * (1.0F - 0.25F * endure)));
                        player.getCooldowns().addCooldown(player.getMainHandItem(), cooldown);
                        player.getCooldowns().addCooldown(player.getOffhandItem(), cooldown);
                        player.stopUsingItem();
                     }
                  }
               }

               return true;
            } else if (active.getItem() instanceof ArsenalShieldItem shield) {
               if (shield.shieldType() == ArsenalShieldItem.Type.TARTSY && source.getEntity() != null) {
                  if (!player.level().isClientSide()) {
                     damage(active, player, 1);
                     int breeched = ArsenalEnchantments.level(player, active, "breeched");
                     int cooldown = recoveryCooldown(player, active, 80) * (breeched > 0 ? 2 : 1);
                     player.getCooldowns().addCooldown(active, cooldown);
                     player.stopUsingItem();
                     EnchantmentHelper.doPostAttackEffects((ServerLevel)player.level(), player, source);
                  }

                  return true;
               } else {
                  boolean activeMain = player.getMainHandItem() == active;
                  boolean oppositeEmpty = activeMain ? player.getOffhandItem().isEmpty() : player.getMainHandItem().isEmpty();
                  if (shield.shieldType() == ArsenalShieldItem.Type.SUN_WAR
                     && oppositeEmpty
                     && sunWarBlocks(source)
                     && !player.getCooldowns().isOnCooldown(active)) {
                     if (!player.level().isClientSide()) {
                        damage(active, player, 1);
                        int strain = GUARD_STRAIN.merge(player.getUUID(), 1, Integer::sum);
                        if (strain >= 25) {
                           GUARD_STRAIN.put(player.getUUID(), 0);
                           player.getCooldowns().addCooldown(active, 60);
                           player.stopUsingItem();
                        }

                        EnchantmentHelper.doPostAttackEffects((ServerLevel)player.level(), player, source);
                        ((ServerLevel)player.level())
                           .playSound(null, player.blockPosition(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, 0.9F, 0.9F);
                     }

                     return true;
                  } else {
                     return false;
                  }
               }
            } else {
               return false;
            }
         }
      } else {
         return false;
      }
   }

   public static void onLivingHurt(LivingHurtEvent event) {
      if (event.getEntity() instanceof Player player) {
         ItemStack bulwark = equippedShield(player, ArsenalShieldItem.Type.SUN_WAR);
         if (!bulwark.isEmpty() && (player.getMainHandItem() == bulwark ? player.getOffhandItem().isEmpty() : player.getMainHandItem().isEmpty())) {
            event.setAmount(event.getAmount() * 0.85F);
         }
      }

      if (event.getSource().getEntity() instanceof Player attacker) {
         if (attacker.getPersistentData().getBooleanOr("ArsenalTartsyCritical", false)) {
            attacker.getPersistentData().putBoolean("ArsenalTartsyCritical", false);
            event.setAmount(event.getAmount() * 1.5F);
         }

         if (!(attacker.getMainHandItem().getItem() instanceof ArsenalShieldItem shield && shield.shieldType() == ArsenalShieldItem.Type.SUN_WAR)) {
            ItemStack weapon = attacker.getMainHandItem();
            if (weapon.getItem() instanceof ArsenalWeaponItem arsenal) {
               LivingEntity var30 = event.getEntity();
               if (arsenal.kind() == WeaponKind.BLADE_STAFF && !STAFF_SPLASH.get() && attacker.level() instanceof ServerLevel level && event.getAmount() > 0.0F
                  )
                {
                  STAFF_SPLASH.set(true);

                  try {
                     for (LivingEntity nearby : level.getEntitiesOfClass(
                        LivingEntity.class,
                        var30.getBoundingBox().inflate(2.0),
                        other -> other != var30 && validTarget(attacker, other) && other.distanceToSqr(var30) <= 4.0
                     )) {
                        nearby.hurtServer(level, attacker.damageSources().playerAttack(attacker), event.getAmount());
                     }
                  } finally {
                     STAFF_SPLASH.set(false);
                  }
               }

               CombatEvents.PendingMeleeAttack pending = PENDING_MELEE.remove(attacker.getUUID());
               boolean fullyCharged = pending != null
                  && pending.fullyCharged
                  && pending.kind == arsenal.kind()
                  && pending.targetId == var30.getId()
                  && attacker.level().getGameTime() - pending.gameTime <= 1L;
               if (arsenal.kind() == WeaponKind.MORNING_STAR && fullyCharged) {
                  MobEffectInstance current = var30.getEffect(ModEffects.ARMOR_FRACTURE.getHolder().orElseThrow());
                  int next = Math.min(arsenal.tier().fractureCap, current == null ? 1 : current.getAmplifier() + 2);
                  int duration = var30 instanceof Player ? 200 : 600;
                  var30.addEffect(new MobEffectInstance(ModEffects.ARMOR_FRACTURE.getHolder().orElseThrow(), duration, next - 1, false, true, true));
                  if (attacker.level() instanceof ServerLevel level) {
                     VisualEffects.armorFracture(level, var30, next);
                  }

                  int luna = ArsenalEnchantments.level(attacker, weapon, "luna");
                  if (luna > 0 && !LUNA_SPLASH.get() && attacker.level() instanceof ServerLevel level) {
                     double radius = 2.0 * (1.0 + 0.25 * luna);
                     LUNA_SPLASH.set(true);

                     try {
                        for (LivingEntity nearby : level.getEntitiesOfClass(
                           LivingEntity.class,
                           var30.getBoundingBox().inflate(radius),
                           other -> other != var30 && validTarget(attacker, other) && other.distanceToSqr(var30) <= radius * radius
                        )) {
                           nearby.hurtServer(level, attacker.damageSources().playerAttack(attacker), event.getAmount());
                        }
                     } finally {
                        LUNA_SPLASH.set(false);
                     }
                  }
               }

               if (arsenal.kind() == WeaponKind.SCIMITAR) {
                  var30.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200, 1, false, true, true));
               }
            }
         } else if (!attacker.getOffhandItem().isEmpty()) {
            event.setAmount(0.0F);
         } else {
            CombatEvents.PendingBulwarkAttack pendingx = PENDING_BULWARK.remove(attacker.getUUID());
            float chargeMultiplier = pendingx != null
                  && pendingx.targetId == event.getEntity().getId()
                  && attacker.level().getGameTime() - pendingx.gameTime <= 1L
               ? pendingx.chargeMultiplier
               : attackChargeMultiplier(attacker);
            event.setAmount(bulwarkDamage(attacker) * chargeMultiplier);
         }
      }
   }

   public static boolean onAttackEntity(AttackEntityEvent event) {
      Player player = event.getEntity();
      if (player.getMainHandItem().getItem() instanceof ArsenalShieldItem shield && shield.shieldType() == ArsenalShieldItem.Type.SUN_WAR) {
         if (!player.getOffhandItem().isEmpty()) {
            return true;
         } else {
            if (!player.level().isClientSide()) {
               PENDING_BULWARK.put(
                  player.getUUID(),
                  new CombatEvents.PendingBulwarkAttack(event.getTarget().getId(), player.level().getGameTime(), attackChargeMultiplier(player))
               );
            }

            return false;
         }
      } else if (!(player.getMainHandItem().getItem() instanceof ArsenalWeaponItem weapon)) {
         return false;
      } else if (weapon.kind() != WeaponKind.FLAIL && weapon.kind() != WeaponKind.BALL_AND_CHAIN) {
         if (!player.level().isClientSide() && (weapon.kind() == WeaponKind.MORNING_STAR || weapon.kind() == WeaponKind.CLAWS)) {
            int luna = weapon.kind() == WeaponKind.MORNING_STAR ? ArsenalEnchantments.level(player, player.getMainHandItem(), "luna") : 0;
            float fullThreshold = 0.9F * (1.0F - 0.25F * luna);
            PENDING_MELEE.put(
               player.getUUID(),
               new CombatEvents.PendingMeleeAttack(
                  event.getTarget().getId(), player.level().getGameTime(), weapon.kind(), player.getAttackStrengthScale(0.5F) >= fullThreshold, 0
               )
            );
         }

         if (weapon.kind() == WeaponKind.CLAWS
            && event.getTarget() instanceof LivingEntity target
            && !player.level().isClientSide()
            && player.getAttackStrengthScale(0.5F) >= 0.9F
            && clawPierceReady(player, target)) {
            target.invulnerableTime = 0;
            markClawPierce(player, target);
         }

         return false;
      } else {
         return true;
      }
   }

   public static boolean onLeftClickBlock(LeftClickBlock event) {
      return event.getEntity().getMainHandItem().getItem() instanceof ArsenalWeaponItem weapon
         && (weapon.kind() == WeaponKind.FLAIL || weapon.kind() == WeaponKind.BALL_AND_CHAIN);
   }

   public static void onLoggedOut(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) {
      UUID id = event.getEntity().getUUID();

      for (Map<UUID, ?> map : java.util.List.<Map<UUID, ?>>of(
         LAST_FLAIL, ACTIVE_FLAIL_SPRITES, BALLS, RAMS, MORNING_STARS, LAST_CLAW_OFFHAND, LAST_SCIMITAR_ATTACK,
         PENDING_MELEE, PENDING_BULWARK, STAFF_REFLECT_UNTIL, TARTSY_DASH_UNTIL, TARTSY_DASH_HITS
      )) {
         map.remove(id);
      }
   }

   public static boolean onEntityJoin(EntityJoinLevelEvent event) {
      WorldEquipmentCompat.onEntityJoin(event);
      return event.getEntity() instanceof ItemDisplay display && display.getPersistentData().getBooleanOr("ArsenalTransientWeaponVisual", false)
         ? true
         : event.getEntity() instanceof ItemEntity item
            && item.getItem().getItem() instanceof ArsenalWeaponItem weapon
            && weapon.kind() == WeaponKind.LINKED_CLAWS;
   }

   public static void handleControl(ServerPlayer player, byte action, boolean active) {
      if (action == 1) {
         flailControl(player, active);
      } else if (action == 2) {
         ballControl(player, active);
      } else if (action == 3) {
         ramControl(player, active);
      } else if (action == 4) {
         bulwarkBash(player);
      } else if (action == 5) {
         clawAttack(player);
      } else if (action == 9) {
         clawMainAttack(player);
      } else if (action == 10) {
         morningStarControl(player, active);
      } else if (action == 11) {
         scimitarAttack(player, active);
      } else if (action == 12) {
         bulwarkMenuGuard(player, active);
      } else if (action == 6) {
         beginStaffReflection(player);
      } else if (action == 7) {
         scimitarBash(player);
      } else if (action == 8) {
         tartsyBash(player);
      } else if (action == 13) {
         ballWindBoost(player, active);
      }
   }

   private static void clawAttack(ServerPlayer player) {
      if (player.getMainHandItem().getItem() instanceof ArsenalWeaponItem claws
         && claws.kind() == WeaponKind.CLAWS
         && player.getOffhandItem().getItem() instanceof ArsenalWeaponItem linked
         && linked.kind() == WeaponKind.LINKED_CLAWS) {
         double reach = player.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE);
         Vec3 from = player.getEyePosition();
         Vec3 to = from.add(player.getLookAngle().scale(reach));
         EntityHitResult hitResult = ProjectileUtil.getEntityHitResult(
            player,
            from,
            to,
            player.getBoundingBox().expandTowards(player.getLookAngle().scale(reach)).inflate(1.0),
            entity -> entity instanceof LivingEntity living && validTarget(player, living),
            reach * reach
         );
         player.swing(InteractionHand.OFF_HAND, true);
         long now = player.level().getGameTime();
         long previous = LAST_CLAW_OFFHAND.getOrDefault(player.getUUID(), Long.MIN_VALUE);
         double attackSpeed = Math.max(0.1, player.getAttributeValue(Attributes.ATTACK_SPEED));
         double cooldownTicks = 20.0 / attackSpeed;
         float strength = previous == Long.MIN_VALUE ? 1.0F : (float)Math.max(0.0, Math.min(1.0, (now - previous + 0.5) / cooldownTicks));
         LAST_CLAW_OFFHAND.put(player.getUUID(), now);
         if (hitResult != null && hitResult.getEntity() instanceof LivingEntity target) {
            boolean pierceFrames = strength >= 0.9F && clawPierceReady(player, target);
            if (pierceFrames) {
               target.invulnerableTime = 0;
               markClawPierce(player, target);
            }

            ServerLevel level = player.level();
            float baseDamage = (float)player.getAttributeValue(Attributes.ATTACK_DAMAGE);
            float damage = baseDamage * (0.2F + strength * strength * 0.8F);
            ItemStack linkedStack = player.getOffhandItem();
            DamageSource source = player.damageSources().playerAttack(player);
            damage = EnchantmentHelper.modifyDamage(level, linkedStack, target, source, damage);
            float enchantedKnockback = EnchantmentHelper.modifyKnockback(level, linkedStack, target, source, 0.0F);
            PENDING_MELEE.put(player.getUUID(), new CombatEvents.PendingMeleeAttack(target.getId(), now, WeaponKind.CLAWS, strength >= 0.9F, 1));
            if (target.hurtServer(level, source, damage)) {
               if (enchantedKnockback > 0.0F) {
                  double yaw = Math.toRadians(player.getYRot());
                  target.knockback(enchantedKnockback, Math.sin(yaw), -Math.cos(yaw));
               }

               EnchantmentHelper.doPostAttackEffectsWithItemSource(level, target, source, linkedStack);
               player.getMainHandItem().hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
               syncClawPair(player);
               level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 1.0F, 1.15F);
               if (pierceFrames) {
                  level.playSound(null, target.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 0.9F, 1.35F);
               }
            }
         }
      }
   }

   private static void clawMainAttack(ServerPlayer player) {
      if (player.getMainHandItem().getItem() instanceof ArsenalWeaponItem claws && claws.kind() == WeaponKind.CLAWS) {
         LivingEntity target = targetInReach(player, player.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE));
         player.swing(InteractionHand.MAIN_HAND, true);
         if (target != null) {
            player.attack(target);
         }
      }
   }

   public static void onPlayerTick(Post event) {
      Player player = event.player();
      if (!player.level().isClientSide() && player instanceof ServerPlayer server) {
         pairClaws(player);
         updateScimitarGuardModels(player);
         updateBulwarkMovement(player);
         updateBall(server);
         updateRam(server);
         updateMorningStar(server);
         updateTartsyDash(server);
         long now = player.level().getGameTime();
         if (now - LAST_STRAIN_DECAY.getOrDefault(player.getUUID(), now) >= 20L) {
            LAST_STRAIN_DECAY.put(player.getUUID(), now);
            GUARD_STRAIN.computeIfPresent(player.getUUID(), (id, value) -> Math.max(0, value - 1));
         }

         Long reflectUntil = STAFF_REFLECT_UNTIL.get(player.getUUID());
         if (reflectUntil != null && player.level().getGameTime() >= reflectUntil) {
            STAFF_REFLECT_UNTIL.remove(player.getUUID());
            setBladeStaffActive(player, false);
            if (!STAFF_REFLECTED.remove(player.getUUID())) {
               addBladeStaffCooldown(player, recoveryCooldown(player, player.getMainHandItem(), 60));
            }

            if (player.isUsingItem() && player.getUseItem().getItem() instanceof ArsenalWeaponItem active && active.kind() == WeaponKind.BLADE_STAFF) {
               player.stopUsingItem();
            }
         }
      }
   }

   private static void flailControl(ServerPlayer player, boolean active) {
      if (!active) {
         setServerFlailSprite(player, ItemStack.EMPTY);
         if (player.isUsingItem() && player.getUseItem().getItem() instanceof ArsenalWeaponItem activeWeapon && activeWeapon.kind() == WeaponKind.FLAIL) {
            player.stopUsingItem();
         }
      } else if (player.getMainHandItem().getItem() instanceof ArsenalWeaponItem weapon && weapon.kind() == WeaponKind.FLAIL) {
         if (isBlockingConventionalShield(player)) {
            setServerFlailSprite(player, ItemStack.EMPTY);
         } else {
            setServerFlailSprite(player, player.getMainHandItem());
            if (!player.isUsingItem()) {
               player.startUsingItem(InteractionHand.MAIN_HAND);
            }

            long now = player.level().getGameTime();
            long previous = LAST_FLAIL.getOrDefault(player.getUUID(), -4611686018427387904L);
            if (now - previous >= ArsenalEnchantments.rotationTicks(player, player.getMainHandItem())) {
               LAST_FLAIL.put(player.getUUID(), now);
               ServerLevel level = player.level();
               ItemStack flail = player.getMainHandItem();
               DamageSource source = flail.getDamageSource(player, () -> player.damageSources().playerAttack(player));
               float attackStrength = player.getAttackStrengthScale(0.5F);
               boolean hit = false;

               for (LivingEntity target : level.getEntitiesOfClass(
                  LivingEntity.class, player.getBoundingBox().inflate(4.0), targetx -> validTarget(player, targetx) && player.hasLineOfSight(targetx)
               )) {
                  target.invulnerableTime = 0;
                  hit |= target.hurtServer(level, source, effectiveMeleeDamage(player, target, source, attackStrength));
               }

               if (hit) {
                  flail.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
               }

               player.resetAttackStrengthTicker();
               level.playSound(
                  null,
                  player.blockPosition(),
                  hit ? SoundEvents.PLAYER_ATTACK_SWEEP : SoundEvents.PLAYER_ATTACK_NODAMAGE,
                  SoundSource.PLAYERS,
                  hit ? 1.0F : 0.65F,
                  0.82F
               );
               VisualEffects.flail(level, player, weapon.tier());
            }
         }
      }
   }

   private static boolean isBlockingConventionalShield(Player player) {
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

   private static float effectiveMeleeDamage(ServerPlayer player, LivingEntity target, DamageSource source, float attackStrength) {
      float attributeDamage = (float)player.getAttributeValue(Attributes.ATTACK_DAMAGE);
      float scaledBase = attributeDamage * (0.2F + attackStrength * attackStrength * 0.8F);
      float enchantedDamage = EnchantmentHelper.modifyDamage(player.level(), player.getMainHandItem(), target, source, attributeDamage);
      return scaledBase + attackStrength * (enchantedDamage - attributeDamage);
   }

   private static void setServerFlailSprite(ServerPlayer player, ItemStack active) {
      ItemStack previous = ACTIVE_FLAIL_SPRITES.remove(player.getUUID());
      if (previous != null && previous != active) {
         setFlailFlag(previous, false);
      }

      if (!active.isEmpty()) {
         setFlailFlag(active, true);
         ACTIVE_FLAIL_SPRITES.put(player.getUUID(), active);
      }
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

   private static void ballControl(ServerPlayer player, boolean active) {
      if (!active) {
         releaseBall(player);
      } else if (player.getMainHandItem().getItem() instanceof ArsenalWeaponItem weapon
         && weapon.kind() == WeaponKind.BALL_AND_CHAIN
         && player.getOffhandItem().isEmpty()) {
         CombatEvents.BallState state = BALLS.computeIfAbsent(player.getUUID(), id -> new CombatEvents.BallState(player.level().getGameTime()));
         state.lastHeartbeat = player.level().getGameTime();
         setFlailFlag(player.getMainHandItem(), true);
      }
   }

   private static void ballWindBoost(ServerPlayer player, boolean active) {
      CombatEvents.BallState state = BALLS.get(player.getUUID());
      if (state != null && !state.releasing) {
         state.windBoost = active && player.getOffhandItem().isEmpty();
         if (state.windBoost) {
            state.nextSwing = Math.min(state.nextSwing, player.level().getGameTime() + ballSwingTicks(player, player.getMainHandItem(), true));
         }
      }
   }

   private static int ballSwingTicks(Player player, ItemStack stack, boolean boosted) {
      int normal = ArsenalEnchantments.rotationTicks(player, stack);
      return Math.max(1, boosted ? (int)Math.ceil(normal * 0.5) : normal);
   }

   private static void morningStarControl(ServerPlayer player, boolean active) {
      if (!active) {
         releaseMorningStar(player);
      } else if (player.getMainHandItem().getItem() instanceof ArsenalWeaponItem weapon && weapon.kind() == WeaponKind.MORNING_STAR) {
         CombatEvents.MorningStarState state = MORNING_STARS.get(player.getUUID());
         if (state == null) {
            if (player.getAttackStrengthScale(0.5F) < 1.0F) {
               return;
            }

            state = new CombatEvents.MorningStarState(player.level().getGameTime(), weapon.tier());
            MORNING_STARS.put(player.getUUID(), state);
            if (!player.isUsingItem()) {
               player.startUsingItem(InteractionHand.MAIN_HAND);
            }
         }

         state.lastHeartbeat = player.level().getGameTime();
      }
   }

   private static int morningStarChargeTicks(Player player, ItemStack stack) {
      int luna = ArsenalEnchantments.level(player, stack, "luna");
      return Math.max(1, (int)Math.ceil(40.0 * (1.0 - 0.25 * luna)));
   }

   private static void updateMorningStar(ServerPlayer player) {
      CombatEvents.MorningStarState state = MORNING_STARS.get(player.getUUID());
      if (state != null) {
         if (player.getMainHandItem().getItem() instanceof ArsenalWeaponItem weapon
            && weapon.kind() == WeaponKind.MORNING_STAR
            && weapon.tier() == state.tier
            && player.level().getGameTime() - state.lastHeartbeat <= 4L) {
            if (!player.isUsingItem()) {
               player.startUsingItem(InteractionHand.MAIN_HAND);
            }

            long elapsed = player.level().getGameTime() - state.started;
            if (!state.chimed && elapsed >= morningStarChargeTicks(player, player.getMainHandItem())) {
               state.chimed = true;
               player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.55F, 1.55F);
            }

            if (player.level().getGameTime() % 3L == 0L) {
               double p = Math.min(1.0, (double)elapsed / morningStarChargeTicks(player, player.getMainHandItem()));
               VisualEffects.morningStarCharge(player.level(), player, p);
            }
         } else {
            cancelMorningStar(player);
         }
      }
   }

   private static void cancelMorningStar(ServerPlayer player) {
      MORNING_STARS.remove(player.getUUID());
      if (player.isUsingItem() && player.getUseItem().getItem() instanceof ArsenalWeaponItem weapon && weapon.kind() == WeaponKind.MORNING_STAR) {
         player.stopUsingItem();
      }
   }

   private static void releaseMorningStar(ServerPlayer player) {
      CombatEvents.MorningStarState state = MORNING_STARS.remove(player.getUUID());
      if (state != null) {
         if (player.getMainHandItem().getItem() instanceof ArsenalWeaponItem weapon && weapon.kind() == WeaponKind.MORNING_STAR && weapon.tier() == state.tier) {
            ItemStack stack = player.getMainHandItem();
            ServerLevel level = player.level();
            long elapsed = Math.max(0L, player.level().getGameTime() - state.started);
            int chargeTicks = morningStarChargeTicks(player, stack);
            int quarters = Math.min(4, (int)Math.floor(elapsed * 4.0 / chargeTicks));
            boolean full = elapsed >= chargeTicks;
            float multiplier = 1.0F + quarters * 0.1F;
            double reach = Math.max(3.0, player.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE));
            Vec3 direction = player.getLookAngle().normalize();
            Vec3 start = player.getEyePosition();
            double sweep = Math.max(1.0, reach) * quarters / 4.0 * (1.0 + 0.25 * ArsenalEnchantments.level(player, stack, "luna"));
            DamageSource source = player.damageSources().playerAttack(player);
            boolean hit = false;

            for (LivingEntity target : level.getEntitiesOfClass(
               LivingEntity.class,
               player.getBoundingBox().inflate(reach + 1.0, 1.75, reach + 1.0),
               entity -> validTarget(player, entity) && player.hasLineOfSight(entity)
            )) {
               Vec3 relative = target.getBoundingBox().getCenter().subtract(start);
               double forward = relative.dot(direction);
               Vec3 sideways = relative.subtract(direction.scale(forward));
               Vec3 horizontal = target.position().subtract(player.position()).multiply(1.0, 0.0, 1.0);
               Vec3 lookH = direction.multiply(1.0, 0.0, 1.0);
               if (lookH.lengthSqr() > 1.0E-4) {
                  lookH = lookH.normalize();
               }

               double lateral = horizontal.dot(new Vec3(-lookH.z, 0.0, lookH.x));
               boolean direct = forward >= -0.25 && forward <= reach + target.getBbWidth() && sideways.lengthSqr() <= 1.0;
               boolean swept = quarters > 0
                  && horizontal.dot(lookH) >= 0.0
                  && horizontal.dot(lookH) <= reach
                  && Math.abs(lateral) <= sweep + target.getBbWidth() * 0.5;
               if (direct || swept) {
                  float amount = EnchantmentHelper.modifyDamage(
                     level, stack, target, source, (float)player.getAttributeValue(Attributes.ATTACK_DAMAGE) * multiplier
                  );
                  if (target.hurtServer(level, source, amount)) {
                     hit = true;
                     EnchantmentHelper.doPostAttackEffectsWithItemSource(level, target, source, stack);
                     if (full) {
                        applyMorningStarFracture(target, weapon.tier());
                        if (level.getRandom().nextFloat() < 0.2F) {
                           target.addEffect(new MobEffectInstance(ModEffects.STUNNED.getHolder().orElseThrow(), 60, 0, false, true, true));
                        }
                     }
                  }
               }
            }

            player.swing(InteractionHand.MAIN_HAND, true);
            stopMainHandUse(player);
            player.resetAttackStrengthTicker();
            if (sweep > 0.0) {
               VisualEffects.morningStarSweep(level, player, weapon.tier(), sweep, reach);
            }

            if (hit) {
               stack.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
            }

            level.playSound(
               null,
               player.blockPosition(),
               hit ? SoundEvents.PLAYER_ATTACK_SWEEP : SoundEvents.PLAYER_ATTACK_NODAMAGE,
               SoundSource.PLAYERS,
               hit ? 1.0F : 0.65F,
               full ? 0.72F : 0.92F
            );
         } else {
            stopMainHandUse(player);
         }
      }
   }

   /** Ends the main-hand weapon's own use, and leaves an off-hand guard such as a Defender raised. */
   public static void stopMainHandUse(Player player) {
      if (player.isUsingItem() && player.getUsedItemHand() == InteractionHand.MAIN_HAND) {
         player.stopUsingItem();
      }
   }

   private static void applyMorningStarFracture(LivingEntity target, WeaponTier tier) {
      MobEffectInstance current = target.getEffect(ModEffects.ARMOR_FRACTURE.getHolder().orElseThrow());
      int next = Math.min(tier.fractureCap, current == null ? 1 : current.getAmplifier() + 2);
      target.addEffect(
         new MobEffectInstance(ModEffects.ARMOR_FRACTURE.getHolder().orElseThrow(), target instanceof Player ? 200 : 600, next - 1, false, true, true)
      );
      if (target.level() instanceof ServerLevel level) {
         VisualEffects.armorFracture(level, target, next);
      }
   }

   private static void updateBall(ServerPlayer player) {
      CombatEvents.BallState state = BALLS.get(player.getUUID());
      if (state != null) {
         if (state.releasing) {
            updateBallRelease(player, state);
         } else if (player.getMainHandItem().getItem() instanceof ArsenalWeaponItem weapon
            && weapon.kind() == WeaponKind.BALL_AND_CHAIN
            && player.getOffhandItem().isEmpty()) {
            long now = player.level().getGameTime();
            if (!player.isUsingItem()) {
               player.startUsingItem(InteractionHand.MAIN_HAND);
            }

            if (now - state.lastHeartbeat > 3L) {
               releaseBall(player);
            } else {
               if (now >= state.nextSwing) {
                  int maxCharges = maxBallCharges(weapon.tier());
                  int previousCharge = state.charge;
                  state.nextSwing = now + ballSwingTicks(player, player.getMainHandItem(), state.windBoost);
                  state.charge = Math.min(maxCharges, state.charge + 1);
                  lineAttack(player, 3.0, 0.5F, 0.3F, false, false, weapon.tier());
                  player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.65F, 0.72F);
                  if (previousCharge < maxCharges && state.charge == maxCharges) {
                     player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.55F, 1.55F);
                     VisualEffects.ballFullCharge(player.level(), player);
                  }
               }

               VisualEffects.ballWindup(player.level(), player, weapon.tier(), state.charge);
            }
         } else {
            setBallChainActive(player, false);
            BALLS.remove(player.getUUID());
         }
      }
   }

   private static void releaseBall(ServerPlayer player) {
      CombatEvents.BallState state = BALLS.get(player.getUUID());
      if (state != null && !state.releasing && state.charge > 0) {
         state.releasing = true;
         state.releaseTick = player.level().getGameTime();
         state.direction = player.getLookAngle().normalize();
         WeaponTier tier = ((ArsenalWeaponItem)player.getMainHandItem().getItem()).tier();
         int maxCharges = maxBallCharges(tier);
         int effectiveCharge = effectiveBallCharge(tier, state.charge);
         state.distance = stopDistance(player.level(), player.getEyePosition(), state.direction, effectiveCharge * 4.0);
         lineAttack(player, state.distance, ballDamageMultiplier(tier, state.charge), ballKnockback(tier, state.charge), state.charge >= maxCharges, true, tier);
         player.level().playSound(null, player.blockPosition(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 0.9F, 0.72F);
      } else {
         setBallChainActive(player, false);
         BALLS.remove(player.getUUID());
      }
   }

   private static void updateBallRelease(ServerPlayer player, CombatEvents.BallState state) {
      long age = player.level().getGameTime() - state.releaseTick;
      if (age == 8L && !state.returned) {
         state.returned = true;
         WeaponTier tier = ((ArsenalWeaponItem)player.getMainHandItem().getItem()).tier();
         lineAttack(player, state.distance, ballDamageMultiplier(tier, state.charge), ballKnockback(tier, state.charge), false, true, tier);
         player.level().playSound(null, player.blockPosition(), SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 0.9F, 0.78F);
      }

      if (age >= 16L) {
         setBallChainActive(player, false);
         BALLS.remove(player.getUUID());
         player.stopUsingItem();
      } else {
         WeaponTier tier = ((ArsenalWeaponItem)player.getMainHandItem().getItem()).tier();
         double progress = age / 16.0;
         VisualEffects.ballRelease(player.level(), player, tier, state, progress);
      }
   }

   private static void lineAttack(
      ServerPlayer player, double distance, float multiplier, float knockback, boolean fracture, boolean applyEnchantments, WeaponTier tier
   ) {
      ServerLevel level = player.level();
      Vec3 start = player.getEyePosition().add(0.0, -0.55, 0.0);
      Vec3 direction = player.getLookAngle().normalize();
      Vec3 end = start.add(direction.scale(stopDistance(level, start, direction, distance)));
      AABB box = new AABB(start, end).inflate(0.75, 1.0, 0.75);
      float attributeDamage = (float)player.getAttributeValue(Attributes.ATTACK_DAMAGE);
      float base = attributeDamage * multiplier;
      ItemStack weapon = player.getMainHandItem();
      DamageSource source = weapon.getDamageSource(player, () -> player.damageSources().playerAttack(player));

      for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box, targetx -> validTarget(player, targetx))) {
         if (target.getBoundingBox().inflate(0.7, 1.0, 0.7).clip(start, end).isPresent()) {
            target.invulnerableTime = 0;
            float damage = applyEnchantments ? EnchantmentHelper.modifyDamage(level, weapon, target, source, base) : base;
            float finalKnockback = applyEnchantments ? EnchantmentHelper.modifyKnockback(level, weapon, target, source, knockback) : knockback;
            if (target.hurtServer(level, source, damage)) {
               target.knockback(finalKnockback, -direction.x, -direction.z);
               if (applyEnchantments) {
                  EnchantmentHelper.doPostAttackEffectsWithItemSource(level, target, source, weapon);
               }

               player.getMainHandItem().hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
               if (fracture) {
                  fractureArmor(target, tier);
               }
            }
         }
      }
   }

   private static void fractureArmor(LivingEntity target, WeaponTier tier) {
      if (target instanceof Player) {
         int amp = tier.armorPiercePercent() >= 100 ? 4 : (tier.armorPiercePercent() >= 75 ? 2 : (tier.armorPiercePercent() >= 50 ? 1 : 0));
         target.addEffect(new MobEffectInstance(ModEffects.ARMOR_FRACTURE.getHolder().orElseThrow(), 200, amp));
      } else {
         AttributeInstance armor = target.getAttribute(Attributes.ARMOR);
         if (armor != null) {
            AttributeModifier old = armor.getModifier(PERMANENT_FRACTURE);
            double oldAmount = old == null ? 0.0 : old.amount();
            double reduction = Math.max(2.0, Math.max(0.0, armor.getValue()) * 0.1);
            armor.addOrReplacePermanentModifier(new AttributeModifier(PERMANENT_FRACTURE, oldAmount - reduction, Operation.ADD_VALUE));
         }
      }
   }

   private static void ramControl(ServerPlayer player, boolean active) {
      if (!active) {
         RAMS.remove(player.getUUID());
         if (player.isUsingItem() && player.getUseItem().getItem() instanceof ArsenalWeaponItem weapon && weapon.kind() == WeaponKind.BATTERING_RAM) {
            player.stopUsingItem();
         }
      } else if (player.getMainHandItem().getItem() instanceof ArsenalWeaponItem weapon
         && weapon.kind() == WeaponKind.BATTERING_RAM
         && player.getOffhandItem().isEmpty()
         && (player.isCreative() || player.getFoodData().getFoodLevel() > 6)) {
         CombatEvents.RamState state = RAMS.get(player.getUUID());
         if (state == null) {
            state = new CombatEvents.RamState(player.getYRot(), player.getXRot(), attackChargeMultiplier(player));
            RAMS.put(player.getUUID(), state);
            player.resetAttackStrengthTicker();
         }

         state.lastHeartbeat = player.level().getGameTime();
      }
   }

   private static void updateRam(ServerPlayer player) {
      CombatEvents.RamState state = RAMS.get(player.getUUID());
      if (state != null) {
         if (!(
            player.getMainHandItem().getItem() instanceof ArsenalWeaponItem weapon
               && weapon.kind() == WeaponKind.BATTERING_RAM
               && player.getOffhandItem().isEmpty()
               && player.level().getGameTime() - state.lastHeartbeat <= 4L
               && (player.isCreative() || player.getFoodData().getFoodLevel() > 6)
         )) {
            RAMS.remove(player.getUUID());
            if (player.isUsingItem()) {
               player.stopUsingItem();
            }
         } else {
            if (!player.isUsingItem()) {
               player.startUsingItem(InteractionHand.MAIN_HAND);
            }

            player.setYRot(state.yaw);
            player.setXRot(state.pitch);
            Vec3 forward = Vec3.directionFromRotation(0.0F, state.yaw).normalize();
            player.setDeltaMovement(forward.x * 0.32, player.getDeltaMovement().y, forward.z * 0.32);
            player.hurtMarked = true;
            breakRamBlocks(player, weapon.tier(), forward);

            for (LivingEntity target : player.level()
               .getEntitiesOfClass(
                  LivingEntity.class, player.getBoundingBox().move(forward.scale(0.8)).inflate(0.7, 0.4, 0.7), targetx -> validTarget(player, targetx)
               )) {
               boolean magicLog = ArsenalEnchantments.level(player, player.getMainHandItem(), "magic_log") > 0;
               DamageSource ramSource = magicLog ? player.damageSources().magic() : player.damageSources().playerAttack(player);
               if (state.hit.add(target.getId())
                  && target.hurtServer(player.level(), ramSource, (float)player.getAttributeValue(Attributes.ATTACK_DAMAGE) * state.damageMultiplier)) {
                  damage(player.getMainHandItem(), player, 1);
                  player.causeFoodExhaustion(magicLog ? 0.25F : 0.5F);
               }
            }
         }
      }
   }

   private static void breakRamBlocks(ServerPlayer player, WeaponTier tier, Vec3 forward) {
      ServerLevel level = player.level();
      Vec3 right = new Vec3(-forward.z, 0.0, forward.x);
      Vec3 center = player.position().add(forward.scale(1.25));
      Set<BlockPos> positions = new HashSet<>();

      for (int lateral = -1; lateral <= 1; lateral++) {
         for (int vertical = 0; vertical <= 2; vertical++) {
            positions.add(BlockPos.containing(center.add(right.scale(lateral)).add(0.0, vertical, 0.0)));
         }
      }

      for (BlockPos pos : positions) {
         BlockState state = level.getBlockState(pos);
         if (state.isAir() || !ramCanBreak(state, tier)) {
            continue;
         }

         // Ask like a normal block break, so spawn protection and claim mods can refuse.
         if (!player.mayInteract(level, pos)
            || !player.mayUseItemAt(pos, net.minecraft.core.Direction.UP, player.getMainHandItem())
            || net.minecraftforge.common.ForgeHooks.onBlockBreakEvent(level, player.gameMode(), player, pos) < 0) {
            continue;
         }

         if (level.destroyBlock(pos, true, player)) {
            boolean magicLog = ArsenalEnchantments.level(player, player.getMainHandItem(), "magic_log") > 0;
            damage(player.getMainHandItem(), player, 1);
            player.causeFoodExhaustion(magicLog ? 0.175F : 0.35F);
            if (player.getMainHandItem().isEmpty()) {
               return;
            }
         }
      }
   }

   private static boolean ramCanBreak(BlockState state, WeaponTier tier) {
      return state.is(switch (tier) {
         case WOOD -> RAM_WOOD;
         case STONE, COPPER, GOLD -> RAM_STONE;
         case IRON -> RAM_IRON;
         case DIAMOND, NETHERITE -> RAM_DIAMOND;
      });
   }

   private static TagKey<Block> ramTag(String tier) {
      return TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("nanonaitors_arsenal", "battering_ram/" + tier));
   }

   private static void bulwarkBash(ServerPlayer player) {
      ItemStack bulwark = player.getUseItem();
      if (bulwark.getItem() instanceof ArsenalShieldItem shield
         && shield.shieldType() == ArsenalShieldItem.Type.SUN_WAR
         && (player.getUsedItemHand() == InteractionHand.MAIN_HAND ? player.getOffhandItem().isEmpty() : player.getMainHandItem().isEmpty())) {
         long now = player.level().getGameTime();
         long ready = player.getPersistentData().getLongOr("ArsenalBulwarkReady", 0L);
         if (now >= ready) {
            InteractionHand bashHand = player.getUsedItemHand();
            player.getPersistentData().putLong("ArsenalBulwarkReady", now + 60L);
            player.getCooldowns().addCooldown(bulwark, 60);
            player.stopUsingItem();
            player.swing(bashHand, true);
            float damage = bulwarkDamage(player) * attackChargeMultiplier(player);
            ServerLevel level = player.level();

            for (LivingEntity target : level.getEntitiesOfClass(
               LivingEntity.class, player.getBoundingBox().inflate(4.0), targetx -> validTarget(player, targetx) && player.distanceToSqr(targetx) <= 16.0
            )) {
               if (target.hurtServer(level, player.damageSources().playerAttack(player), damage)) {
                  target.knockback(1.4, player.getX() - target.getX(), player.getZ() - target.getZ());
                  damage(bulwark, player, 1);
                  if (bulwark.isEmpty()) {
                     break;
                  }
               }
            }

            level.playSound(null, player.blockPosition(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, 1.0F, 0.75F);
            level.playSound(null, player.blockPosition(), SoundEvents.IRON_GOLEM_ATTACK, SoundSource.PLAYERS, 0.9F, 0.7F);
            player.resetAttackStrengthTicker();
         }
      }
   }

   private static void updateBulwarkMovement(Player player) {
      AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
      if (speed != null) {
         ItemStack bulwark = equippedShield(player, ArsenalShieldItem.Type.SUN_WAR);
         boolean held = !bulwark.isEmpty() && (player.getMainHandItem() == bulwark ? player.getOffhandItem().isEmpty() : player.getMainHandItem().isEmpty());
         if (!held) {
            speed.removeModifier(BULWARK_SLOW);
         } else {
            boolean guarding = player.isUsingItem() && player.getUseItem() == bulwark;
            speed.addOrUpdateTransientModifier(new AttributeModifier(BULWARK_SLOW, guarding ? -0.75 : -0.4, Operation.ADD_MULTIPLIED_TOTAL));
         }
      }
   }

   private static int maxBallCharges(WeaponTier tier) {
      return tier == WeaponTier.GOLD ? 2 : 3;
   }

   private static int effectiveBallCharge(WeaponTier tier, int charge) {
      return tier == WeaponTier.GOLD && charge >= 2 ? 3 : charge;
   }

   private static float attackChargeMultiplier(Player player) {
      float charge = player.getAttackStrengthScale(0.5F);
      return 0.2F + charge * charge * 0.8F;
   }

   private static float ballDamageMultiplier(WeaponTier tier, int charge) {
      return new float[]{0.0F, 1.0F, 1.5F, 2.0F}[effectiveBallCharge(tier, charge)];
   }

   private static float ballKnockback(WeaponTier tier, int charge) {
      return tier == WeaponTier.GOLD ? 2.4F * charge / 2.0F : 0.75F + charge * 0.55F;
   }

   private static void pairClaws(Player player) {
      ItemStack main = player.getMainHandItem();
      if (main.getItem() instanceof ArsenalWeaponItem weapon && weapon.kind() == WeaponKind.CLAWS) {
         ItemStack off = player.getOffhandItem();
         if (off.isEmpty() || off.getItem() instanceof ArsenalWeaponItem linked && linked.kind() == WeaponKind.LINKED_CLAWS) {
            ItemStack desired = new ItemStack(ModItems.get(WeaponKind.LINKED_CLAWS, weapon.tier()).get());
            desired.applyComponents(main.getComponentsPatch());
            player.setItemSlot(EquipmentSlot.OFFHAND, desired);
         }
      } else if (player.getOffhandItem().getItem() instanceof ArsenalWeaponItem linked && linked.kind() == WeaponKind.LINKED_CLAWS) {
         player.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
      }
   }

   private static void syncClawPair(Player player) {
      if (!player.getMainHandItem().isEmpty()
         && player.getOffhandItem().getItem() instanceof ArsenalWeaponItem linked
         && linked.kind() == WeaponKind.LINKED_CLAWS) {
         player.getOffhandItem().applyComponents(player.getMainHandItem().getComponentsPatch());
      }
   }

   private static boolean sunWarBlocks(DamageSource source) {
      if (!source.is(DamageTypeTags.IS_FALL) && !source.is(DamageTypeTags.IS_FIRE)) {
         String id = source.getMsgId().toLowerCase(Locale.ROOT);
         return !id.contains("drown")
            && !id.contains("starve")
            && !id.contains("cactus")
            && !id.contains("inwall")
            && !id.contains("hotfloor")
            && !id.contains("outofworld");
      } else {
         return false;
      }
   }

   private static float bulwarkDamage(Player player) {
      return 1.0F + player.getArmorValue() * 1.0F;
   }

   private static ItemStack equippedShield(Player player, ArsenalShieldItem.Type type) {
      if (player.getMainHandItem().getItem() instanceof ArsenalShieldItem shield && shield.shieldType() == type) {
         return player.getMainHandItem();
      } else {
         return player.getOffhandItem().getItem() instanceof ArsenalShieldItem shield && shield.shieldType() == type
            ? player.getOffhandItem()
            : ItemStack.EMPTY;
      }
   }

   private static boolean validTarget(Player player, LivingEntity target) {
      return target != player && target.isAlive() && !player.isAlliedTo(target);
   }

   private static double stopDistance(ServerLevel level, Vec3 start, Vec3 direction, double distance) {
      HitResult hit = level.clip(
         new ClipContext(
            start, start.add(direction.scale(distance)), net.minecraft.world.level.ClipContext.Block.COLLIDER, Fluid.NONE, playerForClip(start, level)
         )
      );
      return hit instanceof BlockHitResult block ? start.distanceTo(block.getLocation()) : distance;
   }

   private static CollisionContext playerForClip(Vec3 start, ServerLevel level) {
      return CollisionContext.empty();
   }

   private static void damage(ItemStack stack, LivingEntity owner, int amount) {
      if (amount > 0 && !stack.isEmpty()) {
         stack.hurtAndBreak(amount, owner, owner.getOffhandItem() == stack ? EquipmentSlot.OFFHAND : EquipmentSlot.MAINHAND);
      }
   }

   private static boolean clawPierceReady(Player player, LivingEntity target) {
      return player.level().getGameTime() - CLAW_PIERCE.getOrDefault(player.getUUID() + ":" + target.getId(), -4611686018427387904L) >= 4L;
   }

   private static void markClawPierce(Player player, LivingEntity target) {
      CLAW_PIERCE.put(player.getUUID() + ":" + target.getId(), player.level().getGameTime());
   }

   private static void beginStaffReflection(ServerPlayer player) {
      if (player.getMainHandItem().getItem() instanceof ArsenalWeaponItem staff
         && staff.kind() == WeaponKind.BLADE_STAFF
         && player.getOffhandItem().isEmpty()
         && !anyBladeStaffCooling(player)
         && !STAFF_REFLECT_UNTIL.containsKey(player.getUUID())) {
         STAFF_REFLECTED.remove(player.getUUID());
         STAFF_REFLECT_UNTIL.put(player.getUUID(), player.level().getGameTime() + 20L);
         setBladeStaffActive(player, true);
         player.startUsingItem(InteractionHand.MAIN_HAND);
         player.level().playSound(null, player.blockPosition(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 0.9F, 1.1F);
      }
   }

   private static void tartsyBash(ServerPlayer player) {
      ItemStack stack = player.getUseItem();
      if (stack.getItem() instanceof ArsenalShieldItem shield
         && shield.shieldType() == ArsenalShieldItem.Type.TARTSY
         && !player.getCooldowns().isOnCooldown(stack)) {
         Vec3 look = player.getLookAngle().multiply(1.0, 0.0, 1.0);
         if (!(look.lengthSqr() < 0.001)) {
            look = look.normalize();
            player.setDeltaMovement(look.x * 1.0125, 0.12, look.z * 1.0125);
            player.hurtMarked = true;
            long now = player.level().getGameTime();
            TARTSY_DASH_UNTIL.put(player.getUUID(), now + 20L);
            TARTSY_DASH_HITS.put(player.getUUID(), new HashSet<>());
            player.getCooldowns().addCooldown(stack, recoveryCooldown(player, stack, 80));
            player.stopUsingItem();
         }
      }
   }

   private static void updateTartsyDash(ServerPlayer player) {
      long now = player.level().getGameTime();
      Long until = TARTSY_DASH_UNTIL.get(player.getUUID());
      if (until != null) {
         if (now > until) {
            TARTSY_DASH_UNTIL.remove(player.getUUID());
            TARTSY_DASH_HITS.remove(player.getUUID());
         } else {
            Set<Integer> hit = TARTSY_DASH_HITS.computeIfAbsent(player.getUUID(), ignored -> new HashSet<>());
            ServerLevel level = player.level();

            for (LivingEntity target : level.getEntitiesOfClass(
               LivingEntity.class, player.getBoundingBox().inflate(0.65, 0.35, 0.65), entity -> validTarget(player, entity)
            )) {
               if (hit.add(target.getId()) && target.hurtServer(level, player.damageSources().playerAttack(player), 2.0F)) {
                  target.addEffect(new MobEffectInstance(ModEffects.STUNNED.getHolder().orElseThrow(), 20, 0, false, true, true));
                  target.knockback(0.55, player.getX() - target.getX(), player.getZ() - target.getZ());
                  player.getPersistentData().putBoolean("ArsenalTartsyCritical", true);
               }
            }
         }
      }
   }

   private static boolean isDualScimitarGuard(Player player) {
      return player.isUsingItem()
         && player.getMainHandItem().getItem() instanceof ArsenalWeaponItem main
         && main.kind() == WeaponKind.SCIMITAR
         && player.getOffhandItem().getItem() instanceof ArsenalWeaponItem off
         && off.kind() == WeaponKind.SCIMITAR;
   }

   private static void scimitarBash(ServerPlayer player) {
      if (isDualScimitarGuard(player)) {
         ServerLevel level = player.level();
         LivingEntity target = level.getEntitiesOfClass(
               LivingEntity.class, player.getBoundingBox().inflate(3.0), entity -> validTarget(player, entity) && player.hasLineOfSight(entity)
            )
            .stream()
            .min(Comparator.comparingDouble(player::distanceToSqr))
            .orElse(null);
         if (target != null) {
            float damage = (float)player.getAttributeValue(Attributes.ATTACK_DAMAGE) * 1.5F;
            if (target.hurtServer(level, player.damageSources().playerAttack(player), damage)) {
               damage(player.getMainHandItem(), player, 1);
               damage(player.getOffhandItem(), player, 1);
               level.playSound(null, player.blockPosition(), ModSounds.SCIMITAR_BASH.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
               player.getCooldowns().addCooldown(player.getMainHandItem(), 30);
               player.getCooldowns().addCooldown(player.getOffhandItem(), 30);
               player.stopUsingItem();
            }
         }
      }
   }

   private static void scimitarAttack(ServerPlayer player, boolean offhand) {
      InteractionHand hand = offhand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
      ItemStack stack = player.getItemInHand(hand);
      if (stack.getItem() instanceof ArsenalWeaponItem weapon && weapon.kind() == WeaponKind.SCIMITAR) {
         boolean dual = player.getMainHandItem().getItem() instanceof ArsenalWeaponItem main
            && main.kind() == WeaponKind.SCIMITAR
            && player.getOffhandItem().getItem() instanceof ArsenalWeaponItem off
            && off.kind() == WeaponKind.SCIMITAR;
         if (!dual || !player.isUsingItem()) {
            if (offhand || dual) {
               long now = player.level().getGameTime();
               long previous = LAST_SCIMITAR_ATTACK.getOrDefault(player.getUUID(), Long.MIN_VALUE);
               double speed = 1.8 * (dual ? 2.0 : 1.0);
               double cooldown = 20.0 / speed;
               if (previous == Long.MIN_VALUE || now < previous || !(now - previous + 0.5 < cooldown)) {
                  LAST_SCIMITAR_ATTACK.put(player.getUUID(), now);
                  LivingEntity target = targetInReach(player, player.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE));
                  player.swinging = false;
                  player.swing(hand, true);
                  if (target != null) {
                     ServerLevel level = player.level();
                     DamageSource source = player.damageSources().playerAttack(player);
                     float base = offhand
                        ? Math.round((1.0F + weapon.tier().material.attackDamageBonus() + WeaponKind.SCIMITAR.damageBaseline) * 0.9F * 2.0F) / 2.0F
                        : (float)player.getAttributeValue(Attributes.ATTACK_DAMAGE);
                     float amount = EnchantmentHelper.modifyDamage(level, stack, target, source, base);
                     if (target.hurtServer(level, source, amount)) {
                        target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200, 1, false, true, true));
                        EnchantmentHelper.doPostAttackEffectsWithItemSource(level, target, source, stack);
                        damage(stack, player, 1);
                        level.playSound(null, target.blockPosition(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 0.85F, offhand ? 1.08F : 0.98F);
                     }
                  }

                  if (dual || !offhand) {
                     player.resetAttackStrengthTicker();
                  }
               }
            }
         }
      }
   }

   private static LivingEntity targetInReach(ServerPlayer player, double reach) {
      Vec3 from = player.getEyePosition();
      Vec3 to = from.add(player.getLookAngle().scale(reach));
      EntityHitResult hit = ProjectileUtil.getEntityHitResult(
         player,
         from,
         to,
         player.getBoundingBox().expandTowards(player.getLookAngle().scale(reach)).inflate(1.0),
         entity -> entity instanceof LivingEntity livingx && validTarget(player, livingx),
         reach * reach
      );
      return hit != null && hit.getEntity() instanceof LivingEntity living ? living : null;
   }

   private static void bulwarkMenuGuard(ServerPlayer player, boolean active) {
      if (!active) {
         if (player.isUsingItem() && player.getUseItem().getItem() instanceof ArsenalShieldItem shield && shield.shieldType() == ArsenalShieldItem.Type.SUN_WAR
            )
          {
            player.stopUsingItem();
         }
      } else {
         ItemStack stack = equippedShield(player, ArsenalShieldItem.Type.SUN_WAR);
         if (!stack.isEmpty() && !player.getCooldowns().isOnCooldown(stack)) {
            boolean main = player.getMainHandItem() == stack;
            if (main ? player.getOffhandItem().isEmpty() : player.getMainHandItem().isEmpty()) {
               player.startUsingItem(main ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
            }
         }
      }
   }

   private static void updateScimitarGuardModels(Player player) {
      boolean guard = isDualScimitarGuard(player);
      if (player.getMainHandItem().getItem() instanceof ArsenalWeaponItem main && main.kind() == WeaponKind.SCIMITAR) {
         setFlailFlag(player.getMainHandItem(), false);
      }

      if (player.getOffhandItem().getItem() instanceof ArsenalWeaponItem off && off.kind() == WeaponKind.SCIMITAR) {
         setFlailFlag(player.getOffhandItem(), guard);
      }
   }

   private static boolean anyBladeStaffCooling(Player player) {
      for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
         ItemStack stack = player.getInventory().getItem(i);
         if (stack.getItem() instanceof ArsenalWeaponItem weapon && weapon.kind() == WeaponKind.BLADE_STAFF && player.getCooldowns().isOnCooldown(stack)) {
            return true;
         }
      }

      return false;
   }

   private static void addBladeStaffCooldown(Player player, int ticks) {
      for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
         ItemStack stack = player.getInventory().getItem(i);
         if (stack.getItem() instanceof ArsenalWeaponItem weapon && weapon.kind() == WeaponKind.BLADE_STAFF) {
            player.getCooldowns().addCooldown(stack, ticks);
         }
      }
   }

   private static void setBladeStaffActive(Player player, boolean active) {
      for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
         ItemStack stack = player.getInventory().getItem(i);
         if (stack.getItem() instanceof ArsenalWeaponItem weapon && weapon.kind() == WeaponKind.BLADE_STAFF) {
            setFlailFlag(stack, active && stack == player.getMainHandItem());
         }
      }
   }

   private static void setBallChainActive(Player player, boolean active) {
      for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
         ItemStack stack = player.getInventory().getItem(i);
         if (stack.getItem() instanceof ArsenalWeaponItem weapon && weapon.kind() == WeaponKind.BALL_AND_CHAIN) {
            setFlailFlag(stack, active && stack == player.getMainHandItem());
         }
      }
   }

   private static int recoveryCooldown(Player player, ItemStack stack, int base) {
      return ArsenalEnchantments.level(player, stack, "recovery") > 0 ? Math.max(1, base / 2) : base;
   }

   private CombatEvents() {
   }

   public static final class BallState {
      long started;
      long lastHeartbeat;
      long releaseTick;
      long nextSwing;
      int charge;
      boolean releasing;
      boolean returned;
      boolean windBoost;
      double distance;
      Vec3 direction;

      BallState(long tick) {
         this.started = this.lastHeartbeat = this.nextSwing = tick;
      }

      public int charge() {
         return this.charge;
      }

      public double distance() {
         return this.distance;
      }
   }

   private static final class MorningStarState {
      final long started;
      final WeaponTier tier;
      long lastHeartbeat;
      boolean chimed;

      MorningStarState(long started, WeaponTier tier) {
         this.started = this.lastHeartbeat = started;
         this.tier = tier;
      }
   }

   private record PendingBulwarkAttack(int targetId, long gameTime, float chargeMultiplier) {
   }

   private record PendingMeleeAttack(int targetId, long gameTime, WeaponKind kind, boolean fullyCharged, int hand) {
   }

   private static final class RamState {
      final float yaw;
      final float pitch;
      final float damageMultiplier;
      long lastHeartbeat;
      final Set<Integer> hit = new HashSet<>();

      RamState(float yaw, float pitch, float damageMultiplier) {
         this.yaw = yaw;
         this.pitch = pitch;
         this.damageMultiplier = damageMultiplier;
      }
   }
}
