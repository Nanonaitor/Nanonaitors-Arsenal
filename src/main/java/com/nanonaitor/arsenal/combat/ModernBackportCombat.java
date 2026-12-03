package com.nanonaitor.arsenal.combat;

import com.nanonaitor.arsenal.NanonaitorsArsenal;
import com.nanonaitor.arsenal.config.ArsenalConfig;
import com.nanonaitor.arsenal.item.ItemMorningStar;
import com.nanonaitor.arsenal.item.ItemScimitar;
import com.nanonaitor.arsenal.item.ItemSunWarBulwark;
import com.nanonaitor.arsenal.network.ModernWeaponControlMessage;
import com.nanonaitor.arsenal.registry.ModContent;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemShield;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** Forge-1.12 implementation of the mechanics shared with the 26.1 release. */
@Mod.EventBusSubscriber(modid = NanonaitorsArsenal.MOD_ID)
public final class ModernBackportCombat {
    private static final Map<EntityPlayer, MorningState> MORNING = new WeakHashMap<>();
    private static final Map<UUID, Double> NEXT_SCIMITAR_TURN = new java.util.HashMap<>();
    private static final Map<UUID, Long> LAST_AUXILIARY_SCIMITAR = new java.util.HashMap<>();

    private ModernBackportCombat() {}

    @SubscribeEvent
    public static void onLogout(net.minecraftforge.fml.common.gameevent.PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.player.getUniqueID();
        NEXT_SCIMITAR_TURN.remove(id);
        LAST_AUXILIARY_SCIMITAR.remove(id);
    }

    public static void handleControl(EntityPlayerMP player,byte action,boolean active,int targetId) {
        if (action == ModernWeaponControlMessage.SHIELD_TAKEOVER) {
            if (AbilityUseRules.shield(player, player.getHeldItemOffhand())) {
                // Defenders attack while guarding: a charge, wind-up or throw carries on.
                if (!AbilityUseRules.defender(player.getHeldItemOffhand())) {
                    cancelMorning(player);
                    BallAndChainCombat.cancelAbility(player);
                    AbilityUseRules.lockWeaponAttacks(player, 4);
                }
            }
            return;
        }
        if (action == ModernWeaponControlMessage.MORNING_STAR) morningStar(player, active);
        else if (action == ModernWeaponControlMessage.SCIMITAR_BASH) scimitarBash(player);
        else if (action == ModernWeaponControlMessage.MORNING_CANCEL) cancelMorning(player);
        else if (action == ModernWeaponControlMessage.SCIMITAR_ATTACK) scimitar(player,active,targetId);
        else if (action == ModernWeaponControlMessage.BULWARK_MENU_GUARD) menuGuard(player, active);
        else if (action == ModernWeaponControlMessage.BALL_WIND_BOOST)
            com.nanonaitor.arsenal.data.TransientData.of(player).setBoolean("ArsenalBallWindBoost", active
                && player.getHeldItemMainhand().getItem()
                    instanceof com.nanonaitor.arsenal.item.ItemBallAndChain
                && player.getHeldItemOffhand().isEmpty());
        else if (action == ModernWeaponControlMessage.BULWARK_ATTACK) bulwarkAttack(player);
    }

    /**
     * With a Morning Star in the main hand, the offhand item is not used (no
     * eating, throwing or bow draws mid-fight) unless it is a shield, Defender,
     * scimitar or Ancient Tome. Block and entity interactions are untouched, so
     * chests, doors and villagers still work.
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void morningStarOffhandUse(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickItem event) {
        EntityPlayer player = event.getEntityPlayer();
        if (event.getHand() != EnumHand.OFF_HAND || !(player.getHeldItemMainhand().getItem() instanceof ItemMorningStar)) return;
        ItemStack off = player.getHeldItemOffhand();
        if (off.isEmpty() || AbilityUseRules.defender(off) || off.getItem() instanceof ItemShield
            || off.getItem() instanceof ItemScimitar
            || (off.getItem().getRegistryName() != null && "quark:ancient_tome".equals(off.getItem().getRegistryName().toString()))) return;
        event.setCanceled(true);
        event.setCancellationResult(net.minecraft.util.EnumActionResult.FAIL);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void cancelMorningVanillaAttack(AttackEntityEvent event) {
        if (com.nanonaitor.arsenal.combat.AttackProbe.isAreaProbe(event)) return; // e.g. Callable Horses' area check
        if (com.nanonaitor.arsenal.compat.ScimitarAttackBridge.isControlledOffhandAttack()) return;
        if (event.getEntityPlayer().getHeldItemMainhand().getItem() instanceof ItemMorningStar)
            event.setCanceled(true);
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.world.isRemote
            || !(event.player instanceof EntityPlayerMP)) return;
        EntityPlayerMP player = (EntityPlayerMP) event.player;
        MorningState state = MORNING.get(player);
        if (state == null) return;
        ItemStack stack = player.getHeldItemMainhand();
        long now = player.world.getTotalWorldTime();
        if (!(stack.getItem() instanceof ItemMorningStar) || AbilityUseRules.cooling(player,stack) || isUsingShield(player)
            || now - state.heartbeat > 4L) {
            cancelMorning(player);
            return;
        }
        if (!player.isHandActive()) player.setActiveHand(EnumHand.MAIN_HAND);
        if (!state.chimed && now - state.started >= chargeTicks(player.getHeldItemMainhand())) {
            state.chimed = true;
            player.world.playSound(null, player.posX, player.posY, player.posZ,
                SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.PLAYERS, 0.55F, 1.55F);
        }
    }

    /** Ticks for a full Morning Star charge (Luna shortens it). */
    public static int chargeTicks(ItemStack stack) {
        int luna=com.nanonaitor.arsenal.config.ContentSwitches
            .enabledEnchantmentLevel(ModContent.LUNA,stack);
        return Math.max(1, (int)Math.ceil(ArsenalConfig.morningStar.fullChargeSeconds * 20.0D*(1.0D-.25D*luna)));
    }

    private static void morningStar(EntityPlayerMP player, boolean active) {
        if (AbilityUseRules.suppressedUnlessDefending(player)) { cancelMorning(player); return; }
        if (player.isSpectator() || !com.nanonaitor.arsenal.compat.ReskillableCompat.canUse(player, player.getHeldItemMainhand())) {
            cancelMorning(player);
            return;
        }
        if (!active) {
            releaseMorning(player);
            return;
        }
        ItemStack stack = player.getHeldItemMainhand();
        if (!(stack.getItem() instanceof ItemMorningStar) || isUsingShield(player)) {
            cancelMorning(player);
            return;
        }
        long now = player.world.getTotalWorldTime();
        MorningState state = MORNING.get(player);
        if (state == null) {
            state = new MorningState(now);
            state.strength = player.getCooledAttackStrength(0.5F);
            MORNING.put(player, state);
            player.setActiveHand(EnumHand.MAIN_HAND);
        }
        state.heartbeat = now;
    }

    public static void cancelMorning(EntityPlayer player) {
        MORNING.remove(player);
        if (player.isHandActive() && player.getActiveItemStack().getItem() instanceof ItemMorningStar)
            player.resetActiveHand();
    }

    private static boolean isUsingShield(EntityPlayer player) {
        return player.isHandActive()
            && player.getActiveItemStack().getItem() instanceof ItemShield;
    }

    /** A Morning Star click released within this many ticks (0.25 s) is a tap: a normal hit. */
    public static final int TAP_TICKS = 5;

    private static void releaseMorning(EntityPlayerMP player) {
        MorningState state = MORNING.remove(player);
        if (state == null) return;
        ItemStack stack = player.getHeldItemMainhand();
        if (!(stack.getItem() instanceof ItemMorningStar) || player.isSpectator()
            || !com.nanonaitor.arsenal.compat.ReskillableCompat.canUse(player, stack)) {
            player.resetActiveHand(); return;
        }
        ItemMorningStar item = (ItemMorningStar) stack.getItem();
        long elapsed = Math.max(0L, player.world.getTotalWorldTime() - state.started);
        // Released within TAP_TICKS: a normal hit. Held longer: at least a first-quarter smash.
        int quarters = elapsed < TAP_TICKS ? 0
            : Math.max(1, Math.min(4, (int)Math.floor(elapsed * 4.0D / chargeTicks(stack))));
        boolean full = quarters >= 4;
        float multiplier = 1.0F + quarters * 0.10F;
        double reach = player.getEntityAttribute(EntityPlayer.REACH_DISTANCE).getAttributeValue();
        int luna=com.nanonaitor.arsenal.config.ContentSwitches
            .enabledEnchantmentLevel(ModContent.LUNA,stack);
        float base = (float)player.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue();
        List<EntityLivingBase> targets = new ArrayList<>();
        float scale = multiplier;
        if (quarters == 0) {
            // A tap is a normal hit on what the player aims at, scaled by the
            // attack cooldown like a vanilla swing (so quick clicks still land).
            EntityLivingBase direct = aimedTarget(player, reach);
            if (direct != null) targets.add(direct);
            float strength = state.strength;
            scale = 0.2F + strength * strength * 0.8F;
        } else if (ArsenalConfig.morningStar.aimedSmash) {
            SmashImpact impact = smashImpact(player, reach, quarters, luna);
            targets.addAll(impact.targets);
            if (impact.kind == SmashImpact.AIR) scale *= 0.75F;
            spawnSmash(player, impact, quarters);
        } else {
            targets.addAll(classicSweep(player, reach, quarters, luna));
        }
        boolean hit = false;
        for (EntityLivingBase target : targets) {
            if (!CombatTargetRules.canHit(player, target)) continue;
            float damage = (base + EnchantmentHelper.getModifierForCreature(stack,
                target.getCreatureAttribute())) * scale;
            float arsenalHit = com.nanonaitor.arsenal.compat.CritEventCompat.beginHit(player, target);
            if (arsenalHit >= 0.0F && target.attackEntityFrom(DamageSource.causePlayerDamage(player), damage * arsenalHit)) {
                hit = true;
                WeaponHits.applyHitEnchantments(player, target);
                WeaponHits.applyFireAspect(player, target);
                item.hitEntity(stack, target, player);
                if (full) MorningStarCombat.applyFracture(target, item);
                if (full && ModContent.STUNNED != null && player.getRNG().nextFloat() < 0.20F)
                    com.nanonaitor.arsenal.config.ConfiguredEffects.apply(target,
                        com.nanonaitor.arsenal.config.ArsenalConfig.morningStar.stunEffects, 60, 0);
            }
        }
        player.swingArm(EnumHand.MAIN_HAND);
        player.world.playSound(null, player.posX, player.posY, player.posZ,
            SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, SoundCategory.PLAYERS, 0.85F, 0.88F);
        if (player.isHandActive() && player.getActiveItemStack().getItem() instanceof ItemMorningStar)
            player.resetActiveHand();
        player.resetCooldown();
    }

    /**
     * Where a charged Morning Star smash lands: along the player's view (up or
     * down), at the first enemy or block within reach, or at full reach in open
     * air. Everything within the blast radius that the impact can reach without
     * passing through a block is hit.
     */
    public static final class SmashImpact {
        public static final int ENTITY = 0, BLOCK = 1, AIR = 2;
        public final int kind;
        public final Vec3d point;
        public final double radius;
        public final net.minecraft.block.state.IBlockState block;
        /** The struck block face (BLOCK impacts), else UP. */
        public net.minecraft.util.EnumFacing face = net.minecraft.util.EnumFacing.UP;
        public final List<EntityLivingBase> targets = new ArrayList<>();

        SmashImpact(int kind, Vec3d point, double radius, net.minecraft.block.state.IBlockState block) {
            this.kind = kind; this.point = point; this.radius = radius; this.block = block;
        }
    }

    public static SmashImpact smashImpact(EntityPlayer player, double reach, int quarters, int luna) {
        Vec3d eye = player.getPositionEyes(1.0F);
        Vec3d look = player.getLookVec().normalize();
        Vec3d far = eye.add(look.scale(reach));
        net.minecraft.util.math.RayTraceResult blockHit = player.world.rayTraceBlocks(eye, far, false, true, false);
        double blockAlong = blockHit == null ? Double.MAX_VALUE : blockHit.hitVec.distanceTo(eye);
        EntityLivingBase aimed = aimedTarget(player, Math.min(reach, blockAlong));
        double radius = (1.0D + 2.0D * quarters / 4.0D) * (1.0D + .25D * luna);
        SmashImpact impact;
        if (aimed != null) {
            impact = new SmashImpact(SmashImpact.ENTITY, aimed.getEntityBoundingBox().getCenter(), radius, null);
        } else if (blockHit != null) {
            // Slightly in front of the struck face, so the blast is not inside the block.
            Vec3d at = blockHit.hitVec.subtract(look.scale(0.15D));
            impact = new SmashImpact(SmashImpact.BLOCK, at, radius, player.world.getBlockState(blockHit.getBlockPos()));
            if (blockHit.sideHit != null) impact.face = blockHit.sideHit;
        } else {
            impact = new SmashImpact(SmashImpact.AIR, far, radius * 0.6D, null);
        }
        double r = impact.radius;
        for (EntityLivingBase target : player.world.getEntitiesWithinAABB(EntityLivingBase.class,
                new AxisAlignedBB(impact.point, impact.point).grow(r + 1.0D),
                e -> CombatTargetRules.canHit(player, e))) {
            AxisAlignedBB box = target.getEntityBoundingBox();
            Vec3d nearest = new Vec3d(
                Math.max(box.minX, Math.min(impact.point.x, box.maxX)),
                Math.max(box.minY, Math.min(impact.point.y, box.maxY)),
                Math.max(box.minZ, Math.min(impact.point.z, box.maxZ)));
            if (nearest.squareDistanceTo(impact.point) > r * r) continue;
            // The blast does not pass through blocks.
            if (target != aimed && player.world.rayTraceBlocks(impact.point, box.getCenter(), false, true, false) != null) continue;
            impact.targets.add(target);
        }
        impact.targets.sort(Comparator.comparingDouble(t -> t.getDistanceSq(impact.point.x, impact.point.y, impact.point.z)));
        return impact;
    }

    /**
     * The classic (pre-2.0.31) charged smash, for morningStar.aimedSmash = false:
     * a flat sweep in front of the player, as wide as the charge, within two
     * blocks up or down, and only targets the player can see.
     */
    private static List<EntityLivingBase> classicSweep(EntityPlayerMP player, double reach, int quarters, int luna) {
        double halfWidth = 2.0D * quarters / 4.0D * (1.0D + .25D * luna);
        Vec3d eye = player.getPositionEyes(1.0F);
        Vec3d look = player.getLookVec().normalize();
        Vec3d horizontal = new Vec3d(look.x, 0, look.z);
        if (horizontal.lengthSquared() < 0.0001D) horizontal = new Vec3d(0, 0, 1);
        horizontal = horizontal.normalize();
        Vec3d right = new Vec3d(-horizontal.z, 0, horizontal.x);
        List<EntityLivingBase> targets = new ArrayList<>();
        AxisAlignedBB query = player.getEntityBoundingBox().grow(reach + 2.0D, 1.5D, reach + 2.0D);
        for (EntityLivingBase target : player.world.getEntitiesWithinAABB(EntityLivingBase.class, query,
                e -> CombatTargetRules.canHit(player, e))) {
            Vec3d rel = target.getEntityBoundingBox().getCenter().subtract(eye);
            double forward = rel.dotProduct(horizontal);
            double lateral = rel.dotProduct(right);
            if (forward >= -0.25D && forward <= reach + target.width * 0.5D
                && Math.abs(lateral) <= halfWidth + target.width * 0.5D
                && Math.abs(rel.y) <= 2.0D && player.canEntityBeSeen(target)) targets.add(target);
        }
        targets.sort(Comparator.comparingDouble(player::getDistanceSq));
        int forwardSteps = Math.max(1, (int) Math.ceil(reach));
        int sideSteps = Math.max(1, (int) Math.ceil(halfWidth * 2.0D));
        for (int f = 1; f <= forwardSteps; f++) {
            double along = Math.min(reach, f);
            for (int s = 0; s <= sideSteps; s++) {
                double lateral = -halfWidth + (halfWidth * 2.0D * s / sideSteps);
                Vec3d point = eye.add(horizontal.scale(along)).add(right.scale(lateral));
                player.getServerWorld().spawnParticle(EnumParticleTypes.SWEEP_ATTACK,
                    point.x, player.posY + 0.75D, point.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
            }
        }
        return targets;
    }

    /**
     * Smash effects. On a surface (the aimed block, or the ground under an aimed
     * enemy) nearby clients draw the debris wave and star imprint, with the
     * block's own break sound and a thud. In open air: a plain swing puff.
     */
    private static void spawnSmash(EntityPlayerMP player, SmashImpact impact, int quarters) {
        net.minecraft.world.WorldServer world = player.getServerWorld();
        Vec3d p = impact.point;
        net.minecraft.util.EnumFacing face = impact.face;
        net.minecraft.util.math.BlockPos struck = null;
        if (impact.kind == SmashImpact.BLOCK) {
            struck = new net.minecraft.util.math.BlockPos(p.subtract(new Vec3d(face.getDirectionVec()).scale(0.3D)));
        } else if (impact.kind == SmashImpact.ENTITY) {
            net.minecraft.util.math.RayTraceResult ground = world.rayTraceBlocks(p, p.subtract(0.0D, 3.0D, 0.0D), false, true, false);
            if (ground != null && ground.sideHit == net.minecraft.util.EnumFacing.UP) {
                p = ground.hitVec;
                struck = ground.getBlockPos();
            }
        }
        if (struck == null) {
            world.spawnParticle(EnumParticleTypes.SWEEP_ATTACK, p.x, p.y, p.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
            return;
        }
        com.nanonaitor.arsenal.network.ModNetwork.CHANNEL.sendToAllAround(
            new com.nanonaitor.arsenal.network.MorningSmashMessage(p, face, impact.radius, quarters),
            new net.minecraftforge.fml.common.network.NetworkRegistry.TargetPoint(player.dimension, p.x, p.y, p.z, 48.0D));
        net.minecraft.block.state.IBlockState block = impact.kind == SmashImpact.BLOCK && impact.block != null
            ? impact.block : world.getBlockState(struck);
        net.minecraft.block.SoundType sound = block.getBlock().getSoundType(block, world, struck, player);
        world.playSound(null, p.x, p.y, p.z, sound.getBreakSound(), SoundCategory.PLAYERS, 1.0F, sound.getPitch() * 0.6F);
        world.playSound(null, p.x, p.y, p.z, SoundEvents.ENTITY_GENERIC_BIG_FALL, SoundCategory.PLAYERS, 0.9F, 0.7F);
    }

    private static final String BASH_TICK = "ArsenalScimitarBashTick";
    /** Ticks after a bash during which the pair lands no other melee hit. */
    private static final int BASH_EXCLUSIVE_TICKS = 10;

    static boolean recentlyBashed(EntityPlayer player) {
        net.minecraft.nbt.NBTTagCompound data = com.nanonaitor.arsenal.data.TransientData.of(player);
        if (!data.hasKey(BASH_TICK)) return false;
        long age = player.world.getTotalWorldTime() - data.getLong(BASH_TICK);
        return age >= 0L && age <= BASH_EXCLUSIVE_TICKS;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onlyTheBashHits(net.minecraftforge.event.entity.living.LivingAttackEvent event) {
        net.minecraft.util.DamageSource source = event.getSource();
        if (!(source.getImmediateSource() instanceof EntityPlayer) || source.getTrueSource() != source.getImmediateSource()
            || "arsenal_scimitar_bash".equals(source.getDamageType())) return;
        EntityPlayer player = (EntityPlayer)source.getImmediateSource();
        if (player.world.isRemote || !com.nanonaitor.arsenal.compat.ScimitarShieldCompat.isPair(player)) return;
        if (recentlyBashed(player)) event.setCanceled(true);
    }

    private static void scimitarBash(EntityPlayerMP player) {
        if (!com.nanonaitor.arsenal.compat.ScimitarShieldCompat.isGuarding(player)
            || !com.nanonaitor.arsenal.compat.ScimitarShieldCompat.bashEnabled()) return;
        ItemStack main = player.getHeldItemMainhand(), off = player.getHeldItemOffhand();
        if (!com.nanonaitor.arsenal.compat.ReskillableCompat.canUse(player, main)
            || !com.nanonaitor.arsenal.compat.ReskillableCompat.canUse(player, off)) return;
        net.minecraft.entity.Entity entity = scimitarTarget(player, 4.0D, -1);
        // The bash is the click's only hit: no native or paired swing rides along.
        com.nanonaitor.arsenal.data.TransientData.of(player).setLong(BASH_TICK, player.world.getTotalWorldTime());
        if (entity instanceof EntityLivingBase && CombatTargetRules.canHit(player, (EntityLivingBase)entity)) {
            EntityLivingBase target = (EntityLivingBase)entity;
            float damage = com.nanonaitor.arsenal.compat.ScimitarAttackBridge.bashDamage(player, target);
            float arsenalHit = com.nanonaitor.arsenal.compat.CritEventCompat.beginHit(player, target);
            if (arsenalHit >= 0.0F && target.attackEntityFrom(new net.minecraft.util.EntityDamageSource("arsenal_scimitar_bash",player), damage * arsenalHit)) {
                com.nanonaitor.arsenal.compat.ScimitarAttackBridge.bashEnchantments(player,target);
                main.getItem().hitEntity(main, target, player);
                off.getItem().hitEntity(off, target, player);
                int knock = Math.max(EnchantmentHelper.getEnchantmentLevel(net.minecraft.init.Enchantments.KNOCKBACK,main),
                    EnchantmentHelper.getEnchantmentLevel(net.minecraft.init.Enchantments.KNOCKBACK,off));
                target.knockBack(player,1.0F+knock,player.posX-target.posX,player.posZ-target.posZ);
                int fire = Math.max(EnchantmentHelper.getEnchantmentLevel(net.minecraft.init.Enchantments.FIRE_ASPECT,main),
                    EnchantmentHelper.getEnchantmentLevel(net.minecraft.init.Enchantments.FIRE_ASPECT,off));
                if(fire>0)target.setFire(fire*4);
            }
        }
        // The bash cooldown always applies. Endure only resists guard breaks,
        // so it must not roll here (a skipped roll left bash with no cooldown).
        com.nanonaitor.arsenal.compat.ScimitarShieldCompat.startCooldown(player,
            com.nanonaitor.arsenal.compat.ScimitarShieldCompat.bashCooldown());
        player.world.playSound(null,player.posX,player.posY,player.posZ,
            com.nanonaitor.arsenal.registry.ModSounds.SCIMITAR_BASH,SoundCategory.PLAYERS,1.0F,1.0F);
        player.addExhaustion(0.1F);
    }

    private static void scimitar(EntityPlayerMP player,boolean offhand,int targetId) {
        boolean independentOffhand = offhand && (player.getHeldItemMainhand().getItem() instanceof ItemMorningStar
            || player.getHeldItemMainhand().getItem() instanceof com.nanonaitor.arsenal.item.ItemFlail);
        if (player.isHandActive() && !(independentOffhand && player.getActiveHand() == EnumHand.MAIN_HAND)) return;
        EnumHand hand = offhand ? EnumHand.OFF_HAND : EnumHand.MAIN_HAND;
        ItemStack stack = player.getHeldItem(hand);
        if (!(stack.getItem() instanceof ItemScimitar)) return;
        if (player.isSpectator() || !com.nanonaitor.arsenal.compat.ReskillableCompat.canUse(player, stack)) return;
        boolean dual = player.getHeldItemMainhand().getItem() instanceof ItemScimitar
            && player.getHeldItemOffhand().getItem() instanceof ItemScimitar;
        if (dual && com.nanonaitor.arsenal.compat.ScimitarShieldCompat.disabled(player)) return;
        if (!dual && !offhand) return;
        long now = player.world.getTotalWorldTime();
        boolean auxiliary = offhand && !dual;
        if(auxiliary) {
            long last=LAST_AUXILIARY_SCIMITAR.getOrDefault(player.getUniqueID(),Long.MIN_VALUE);
            double cooldown=com.nanonaitor.arsenal.compat.ScimitarAttackBridge.cooldown(player,true);
            if((last!=Long.MIN_VALUE && now-last+0.5D<cooldown)
                || !com.nanonaitor.arsenal.compat.ScimitarAttackBridge.ready(player,true))return;
            LAST_AUXILIARY_SCIMITAR.put(player.getUniqueID(),now);
        } else {
            double deadline=NEXT_SCIMITAR_TURN.getOrDefault(player.getUniqueID(),Double.NEGATIVE_INFINITY);
            if(now+0.5D<deadline)return;
            double interval=com.nanonaitor.arsenal.compat.ScimitarAttackBridge.pairedDamageInterval(player);
            NEXT_SCIMITAR_TURN.put(player.getUniqueID(),GuardRules.nextTurnDeadline(deadline,now,interval));
        }
        net.minecraft.entity.Entity target=scimitarTarget(player,
            com.nanonaitor.arsenal.compat.ScimitarAttackBridge.reach(player,offhand),targetId);
        player.isSwingInProgress = false;
        player.swingArm(hand);
        if (target != null) {
            if (!auxiliary)
                com.nanonaitor.arsenal.compat.ScimitarAttackBridge.prepareScheduledStrike(player,offhand);
            com.nanonaitor.arsenal.compat.ScimitarAttackBridge.strike(player, target, offhand);
        }
    }

    private static net.minecraft.entity.Entity scimitarTarget(EntityPlayer player,double reach,int targetId) {
        if(targetId>=0) {
            net.minecraft.entity.Entity selected=player.world.getEntityByID(targetId);
            if(validScimitarTarget(player,selected)
                && player.getDistanceSq(selected)<=Math.pow(reach+selected.width+1.0D,2.0D)
                && player.canEntityBeSeen(selected))return selected;
        }
        Vec3d start = player.getPositionEyes(1.0F), end = start.add(player.getLookVec().scale(reach));
        net.minecraft.util.math.RayTraceResult wall = player.world.rayTraceBlocks(start, end, false, true, false);
        double closest = wall == null ? reach : start.distanceTo(wall.hitVec);
        net.minecraft.entity.Entity best = null;
        for (net.minecraft.entity.Entity candidate : player.world.getEntitiesWithinAABBExcludingEntity(player,
                player.getEntityBoundingBox().expand(end.x-start.x,end.y-start.y,end.z-start.z).grow(1.0D))) {
            if(!validScimitarTarget(player,candidate))continue;
            AxisAlignedBB bounds = candidate.getEntityBoundingBox().grow(candidate.getCollisionBorderSize());
            net.minecraft.util.math.RayTraceResult hit = bounds.calculateIntercept(start,end);
            double distance = bounds.contains(start) ? 0.0D : hit == null ? Double.MAX_VALUE : start.distanceTo(hit.hitVec);
            if (distance < closest) { closest = distance; best = candidate; }
        }
        return best;
    }

    private static boolean validScimitarTarget(EntityPlayer player,net.minecraft.entity.Entity candidate) {
        if(candidate==null || !candidate.canBeCollidedWith() || candidate.isDead
            || player.isOnSameTeam(candidate))return false;
        return !(candidate instanceof EntityPlayer) || (!((EntityPlayer)candidate).isSpectator()
            && player.canAttackPlayer((EntityPlayer)candidate));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void exclusiveScimitarInput(AttackEntityEvent event) {
        if (com.nanonaitor.arsenal.combat.AttackProbe.isAreaProbe(event)) return; // e.g. Callable Horses' area check
        EntityPlayer player = event.getEntityPlayer();
        if (player.isHandActive() && player.getActiveItemStack().getItem() instanceof ItemShield
            && player.getHeldItemMainhand().getItem() instanceof ItemScimitar) {
            event.setCanceled(true);
            return;
        }
        boolean dual = player.getHeldItemMainhand().getItem() instanceof ItemScimitar
            && player.getHeldItemOffhand().getItem() instanceof ItemScimitar;
        if (dual && recentlyBashed(player)) {
            event.setCanceled(true);
            return;
        }
        // A disabled cross-guard is a recovery state for the pair, not an
        // opportunity for RLCombat to fall back to a native hand attack.
        if (dual && com.nanonaitor.arsenal.compat.ScimitarShieldCompat.disabled(player)) {
            event.setCanceled(true);
            return;
        }
        boolean nativeRlCombat = "bettercombat.mod.event.RLCombatAttackEntityEvent"
            .equals(event.getClass().getName());
        if (dual && (player.isHandActive()
            || !nativeRlCombat
                && !com.nanonaitor.arsenal.compat.ScimitarAttackBridge.isControlledAttack()))
            event.setCanceled(true);
    }

    private static double reach(EntityPlayer player) {
        return player.getEntityAttribute(EntityPlayer.REACH_DISTANCE).getAttributeValue();
    }

    private static EntityLivingBase aimedTarget(EntityPlayer player, double reach) {
        Vec3d eye = player.getPositionEyes(1.0F), look = player.getLookVec().normalize();
        EntityLivingBase best = null; double bestAlong = Double.MAX_VALUE;
        AxisAlignedBB box = player.getEntityBoundingBox().expand(look.x * reach, look.y * reach,
            look.z * reach).grow(1.0D);
        for (EntityLivingBase target : player.world.getEntitiesWithinAABB(EntityLivingBase.class, box,
                e -> CombatTargetRules.canHit(player, e))) {
            Vec3d rel = target.getEntityBoundingBox().getCenter().subtract(eye);
            double along = rel.dotProduct(look);
            if (along < 0 || along > reach) continue;
            double sideSq = rel.subtract(look.scale(along)).lengthSquared();
            double radius = 0.75D + target.width * 0.5D;
            if (sideSq <= radius * radius && along < bestAlong
                && player.world.rayTraceBlocks(eye, target.getEntityBoundingBox().getCenter(), false, true, false) == null) {
                best = target; bestAlong = along;
            }
        }
        return best;
    }

    /**
     * The client can only request a menu guard. The server grants it only for
     * a ready, off-cooldown bulwark, and clears it again on any bulwark attack
     * or bash, when the bulwark leaves the hands, and on logout.
     */
    private static void menuGuard(EntityPlayerMP player, boolean active) {
        ShieldCombat.setMenuGuard(player, active && ShieldCombat.isBulwarkReady(player)
            && ShieldCombat.isBulwarkOffCooldown(player));
    }

    private static void bulwarkAttack(EntityPlayerMP player) {
        ItemStack stack = player.getHeldItemOffhand();
        ShieldCombat.setMenuGuard(player, false);
        if(AbilityUseRules.cooling(player,stack))return;
        if (!(stack.getItem() instanceof ItemSunWarBulwark) || !player.getHeldItemMainhand().isEmpty()
            || player.getCooledAttackStrength(0.5F) < 0.95F) return;
        EntityLivingBase target = aimedTarget(player, reach(player));
        // Strength before the swing: swinging the off hand restarts the attack cooldown.
        float charge = WeaponHits.chargeMultiplier(player);
        player.swingArm(EnumHand.OFF_HAND);
        if (target != null) {
            float damage = ShieldCombat.armorScaledDamage(player) * charge;
            float arsenalHit = com.nanonaitor.arsenal.compat.CritEventCompat.beginHit(player, target);
            // The Bulwark's damage rule recomputes the hit at damage time: hand it this punch's numbers.
            if (arsenalHit >= 0.0F) ShieldCombat.notePunch(player, target, charge * arsenalHit);
            if (arsenalHit >= 0.0F && target.attackEntityFrom(DamageSource.causePlayerDamage(player), damage * arsenalHit))
                stack.damageItem(1, player);
        }
        player.resetCooldown();
    }

    private static final class MorningState {
        final long started; long heartbeat; boolean chimed;
        /** Attack cooldown when the button went down: scales a tap like a vanilla hit. */
        float strength = 1.0F;
        MorningState(long now) { started = heartbeat = now; }
    }
}
