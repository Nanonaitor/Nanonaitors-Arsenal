package com.nanonaitor.arsenal.combat;

import com.nanonaitor.arsenal.NanonaitorsArsenal;
import com.nanonaitor.arsenal.compat.ArsenalCompatManager;
import com.nanonaitor.arsenal.compat.ReskillableCompat;
import com.nanonaitor.arsenal.item.ItemBatteringRam;
import com.nanonaitor.arsenal.item.WeaponTier;
import com.nanonaitor.arsenal.registry.ModContent;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.block.Block;
import net.minecraft.block.BlockStoneSlab;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.init.Blocks;
import net.minecraft.init.Enchantments;
import net.minecraft.init.Items;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.oredict.OreDictionary;

@Mod.EventBusSubscriber(modid = NanonaitorsArsenal.MOD_ID)
public final class BatteringRamCombat {
    private static final double CHARGE_SPEED = 0.38D;
    private static final int MINIMUM_FOOD_TO_CHARGE = 6;
    private static final float CHARGE_EXHAUSTION_PER_TICK = 0.08F;
    private static final float BLOCK_BREAK_EXHAUSTION = 0.15F;
    private static final float ENTITY_HIT_EXHAUSTION = 0.30F;
    private static final Map<EntityPlayer, ChargeState> CHARGES = new WeakHashMap<>();
    /** Block state -> lowest ram break level that can break it (NOT_BREAKABLE if none). */
    private static final Map<IBlockState, Integer> BREAK_LEVELS = new java.util.HashMap<>();
    private static final int NOT_BREAKABLE = Integer.MAX_VALUE;
    /** After crashing into a wall, the use key must be let go before charging again. */
    private static final Map<EntityPlayer, Long> CRASHED = new WeakHashMap<>();
    /** Normal ram hits: extra Knockback levels waiting for the target's knockback. */
    private static final Map<EntityPlayer, long[]> PENDING_KNOCKBACK = new WeakHashMap<>();

    private BatteringRamCombat() {}

    public static void markCharging(EntityPlayerMP player) {
        ItemStack stack = player.getHeldItemMainhand();
        if (!(stack.getItem() instanceof ItemBatteringRam)
            || AbilityUseRules.shield(player, player.getHeldItemOffhand())
            || !ArsenalCompatManager.canUseTwoHanded(player) || player.isSpectator()
            || !ReskillableCompat.canUse(player, stack)
            || !hasChargeEnergy(player)) {
            return;
        }
        long tick = player.world.getTotalWorldTime();
        Long crashed = CRASHED.get(player);
        if (crashed != null) {
            if (tick - crashed <= 3L) {
                CRASHED.put(player, tick);
                return;
            }
            CRASHED.remove(player);
        }
        ChargeState state = CHARGES.get(player);
        if (state == null) {
            state = new ChargeState(player.rotationYaw, player.rotationPitch,
                WeaponHits.chargeMultiplier(player));
            state.startTick = tick;
            CHARGES.put(player, state);
            player.resetCooldown();
            // The log creaks as the charge starts.
            player.world.playSound(null, player.posX, player.posY, player.posZ,
                com.nanonaitor.arsenal.registry.ModSounds.RAM_CHARGE, player.getSoundCategory(),
                0.8F, 0.55F + player.getRNG().nextFloat() * 0.1F);
        }
        state.lastHeartbeatTick = player.world.getTotalWorldTime();
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.world.isRemote
            || !(event.player instanceof EntityPlayerMP)) {
            return;
        }
        EntityPlayerMP player = (EntityPlayerMP) event.player;
        ChargeState state = CHARGES.get(player);
        ItemStack stack = player.getHeldItemMainhand();
        long now = player.world.getTotalWorldTime();
        boolean active = state != null && now - state.lastHeartbeatTick <= 3L
            && !AbilityUseRules.shield(player, player.getHeldItemOffhand())
            && stack.getItem() instanceof ItemBatteringRam
            && ArsenalCompatManager.canUseTwoHanded(player) && player.isEntityAlive()
            && ReskillableCompat.canUse(player, stack)
            && !player.isSpectator() && hasChargeEnergy(player);
        if (!active) {
            if (state != null) {
                state.hitEntities.clear();
                CHARGES.remove(player);
            }
            if (player.isHandActive() && player.getActiveHand()==EnumHand.MAIN_HAND
                && player.getActiveItemStack().getItem() instanceof ItemBatteringRam) {
                player.resetActiveHand();
            }
            return;
        }

        if (!player.isHandActive()) {
            player.setActiveHand(EnumHand.MAIN_HAND);
        }
        player.rotationYaw = state.lockedYaw;
        player.rotationYawHead = state.lockedYaw;
        player.renderYawOffset = state.lockedYaw;
        player.rotationPitch = state.lockedPitch;
        double yaw = Math.toRadians(state.lockedYaw);
        double forwardX = -Math.sin(yaw);
        double forwardZ = Math.cos(yaw);
        player.motionX = forwardX * CHARGE_SPEED;
        player.motionZ = forwardZ * CHARGE_SPEED;
        player.velocityChanged = true;
        if (!player.capabilities.isCreativeMode) {
            player.addExhaustion(CHARGE_EXHAUSTION_PER_TICK * hungerMultiplier(stack));
        }

        int broken = breakRamBlocks(player, stack, forwardX, forwardZ, state.lockedYaw);
        if (broken > 0) {
            impact(player, state, now, 1.2F, 0.75F);
        } else if (player.collidedHorizontally && now - state.startTick >= 3L) {
            // Ramming a wall it cannot break: a thump, a short bounce back and a
            // camera jolt. The charge ends until the use key is let go.
            crash(player, state, forwardX, forwardZ, now);
            return;
        }
        hitRamTargets(player, state, stack, forwardX, forwardZ, now);
    }

    private static void crash(EntityPlayerMP player, ChargeState state, double forwardX, double forwardZ, long now) {
        player.world.playSound(null, player.posX, player.posY, player.posZ,
            com.nanonaitor.arsenal.registry.ModSounds.RAM_THUMP, player.getSoundCategory(),
            1.0F, 0.75F + player.getRNG().nextFloat() * 0.1F);
        player.world.playSound(null, player.posX, player.posY, player.posZ,
            com.nanonaitor.arsenal.registry.ModSounds.RAM_IMPACT, player.getSoundCategory(),
            0.6F, 0.6F + player.getRNG().nextFloat() * 0.1F);
        player.swingArm(EnumHand.MAIN_HAND);
        player.motionX = -forwardX * 0.55D;
        player.motionY = player.onGround ? 0.22D : player.motionY;
        player.motionZ = -forwardZ * 0.55D;
        player.velocityChanged = true;
        state.hitEntities.clear();
        CHARGES.remove(player);
        CRASHED.put(player, now);
        player.resetActiveHand();
        com.nanonaitor.arsenal.network.ModNetwork.CHANNEL.sendTo(new com.nanonaitor.arsenal.network.ArsenalFxMessage(
            com.nanonaitor.arsenal.network.ArsenalFxMessage.RAM_CRASH, player.getEntityId(), 100), player);
    }

    /**
     * Normal (non-charge) ram hits push like Knockback II at full strength and
     * Knockback I otherwise, on top of any Knockback enchantment.
     */
    @SubscribeEvent(priority = net.minecraftforge.fml.common.eventhandler.EventPriority.LOW)
    public static void onRamAttack(net.minecraftforge.event.entity.player.AttackEntityEvent event) {
        if (com.nanonaitor.arsenal.combat.AttackProbe.isAreaProbe(event)) return; // e.g. Callable Horses' area check
        EntityPlayer player = event.getEntityPlayer();
        if (event.isCanceled() || player.world.isRemote || CHARGES.containsKey(player)
            || !(player.getHeldItemMainhand().getItem() instanceof ItemBatteringRam)) return;
        int levels = player.getCooledAttackStrength(0.5F) >= 0.95F ? 2 : 1;
        PENDING_KNOCKBACK.put(player, new long[] {event.getTarget().getEntityId(), levels,
            player.world.getTotalWorldTime()});
    }

    @SubscribeEvent
    public static void onRamKnockback(net.minecraftforge.event.entity.living.LivingKnockBackEvent event) {
        if (!(event.getAttacker() instanceof EntityPlayer)) return;
        EntityPlayer player = (EntityPlayer) event.getAttacker();
        long[] pending = PENDING_KNOCKBACK.get(player);
        if (pending == null) return;
        PENDING_KNOCKBACK.remove(player);
        if (pending[0] != event.getEntityLiving().getEntityId()
            || player.world.getTotalWorldTime() - pending[2] > 1L) return;
        // Vanilla's Knockback enchantment adds 0.5 strength per level.
        event.setStrength(event.getStrength() + 0.5F * pending[1]);
    }

    /** Bash sound and a recoil swing (the arms kick back), at most every 8 ticks. */
    private static void impact(EntityPlayerMP player, ChargeState state, long now, float volume, float pitch) {
        if (now - state.lastImpactTick < 8L) return;
        state.lastImpactTick = now;
        player.world.playSound(null, player.posX, player.posY, player.posZ,
            com.nanonaitor.arsenal.registry.ModSounds.RAM_IMPACT, player.getSoundCategory(),
            volume, pitch + player.getRNG().nextFloat() * 0.1F);
        player.swingArm(EnumHand.MAIN_HAND);
    }

    /** @return how many blocks broke this tick */
    private static int breakRamBlocks(EntityPlayerMP player, ItemStack stack,
                                       double forwardX, double forwardZ,
                                       float lockedYaw) {
        if (!com.nanonaitor.arsenal.config.ArsenalConfig.batteringRam.breakBlocks) return 0;
        int broken = 0;
        double rightX = forwardZ;
        double rightZ = -forwardX;
        Set<BlockPos> columns = new HashSet<>();
        double[] forwardSamples = {0.55D, 1.05D, 1.55D};
        double[] widthSamples = {-1.0D, -0.5D, 0.0D, 0.5D, 1.0D};
        for (double distance : forwardSamples) {
            for (double width : widthSamples) {
                columns.add(new BlockPos(player.posX + forwardX * distance + rightX * width,
                    player.posY + 0.5D,
                    player.posZ + forwardZ * distance + rightZ * width));
            }
        }
        EnumFacing facing = EnumFacing.getHorizontal(
            MathHelper.floor(lockedYaw * 4.0F / 360.0F + 0.5D) & 3);

        WeaponTier tier = ((ItemBatteringRam) stack.getItem()).getTier();
        for (BlockPos column : columns) {
            for (int vertical = 0; vertical <= 2 && !stack.isEmpty(); vertical++) {
                BlockPos pos = column.up(vertical);
                IBlockState blockState = player.world.getBlockState(pos);
                if (blockState.getMaterial() == Material.AIR
                    || !isBreakableRamBlock(blockState, tier) || blockState.getBlockHardness(
                    player.world, pos) < 0.0F || !player.canPlayerEdit(pos, facing, stack)) {
                    continue;
                }
                // Let claim and protection mods veto the break like a normal mining
                // action. Posted directly: ForgeHooks.onBlockBreakEvent pre-cancels
                // every break by a creative player holding a sword-class item.
                if (net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(
                    new net.minecraftforge.event.world.BlockEvent.BreakEvent(
                        player.world, pos, blockState, player))) {
                    continue;
                }
                if (player.world.destroyBlock(pos, true)) {
                    broken++;
                    int previousDamage = stack.getItemDamage();
                    stack.damageItem(1, player);
                    if (!player.capabilities.isCreativeMode) {
                        if (!stack.isEmpty() && stack.getItemDamage() == previousDamage
                            && EnchantmentHelper.getEnchantmentLevel(
                                Enchantments.UNBREAKING, stack) == 0) {
                            stack.setItemDamage(previousDamage + 1);
                        }
                        player.addExhaustion(BLOCK_BREAK_EXHAUSTION * hungerMultiplier(stack));
                        player.inventory.markDirty();
                    }
                }
            }
        }
        return broken;
    }

    private static boolean isBreakableRamBlock(IBlockState state, WeaponTier tier) {
        Integer level = BREAK_LEVELS.get(state);
        if (level == null) {
            level = requiredBreakLevel(state);
            BREAK_LEVELS.put(state, level);
        }
        return level <= tier.getRamBreakLevel();
    }

    /** The ram break level a block needs; checked once per block state, then cached. */
    private static int requiredBreakLevel(IBlockState state) {
        Block block = state.getBlock();
        if (block.hasTileEntity(state)) {
            return NOT_BREAKABLE;
        }
        Material material = state.getMaterial();
        boolean softSoil = material == Material.GROUND || material == Material.GRASS
            || material == Material.SAND;
        if (softSoil) {
            return 0;
        }
        boolean glass = material == Material.GLASS || block == Blocks.GLASS
            || block == Blocks.GLASS_PANE || block == Blocks.STAINED_GLASS
            || block == Blocks.STAINED_GLASS_PANE;
        if (glass) {
            return 0;
        }
        String path = registryPath(block);
        boolean firedClay = material == Material.CLAY || block == Blocks.HARDENED_CLAY
            || block == Blocks.STAINED_HARDENED_CLAY || path.contains("terracotta")
            || path.contains("hardened_clay");
        boolean log = isOreDictionaryMatch(state, "logWood")
            || registryPath(block).contains("log");
        boolean craftedWood = material == Material.WOOD && !log;
        if (craftedWood) {
            return 1;
        }
        if (log || isCobblestoneDerivative(state) || firedClay) {
            return 2;
        }
        return isOrdinaryStoneDerivative(state) ? 3 : NOT_BREAKABLE;
    }

    private static boolean isCobblestoneDerivative(IBlockState state) {
        Block block = state.getBlock();
        if (block == Blocks.COBBLESTONE || block == Blocks.STONE_STAIRS
            || block == Blocks.COBBLESTONE_WALL) {
            return true;
        }
        if ((block == Blocks.STONE_SLAB || block == Blocks.DOUBLE_STONE_SLAB)
            && state.getValue(BlockStoneSlab.VARIANT)
                == BlockStoneSlab.EnumType.COBBLESTONE) {
            return true;
        }
        String path = registryPath(block);
        if (path.contains("cobble")) {
            return true;
        }
        return isOreDictionaryNameContaining(state, "cobble");
    }

    private static boolean isOrdinaryStoneDerivative(IBlockState state) {
        Block block = state.getBlock();
        String path = registryPath(block);
        if (state.getMaterial() != Material.ROCK || path.contains("ore")
            || path.contains("obsidian")
            || path.contains("bedrock")) {
            return false;
        }
        return block == Blocks.STONE || block == Blocks.STONEBRICK
            || block == Blocks.STONE_BRICK_STAIRS
            || path.contains("stone") || path.contains("granite")
            || path.contains("diorite") || path.contains("andesite")
            || path.contains("rock");
    }

    private static String registryPath(Block block) {
        ResourceLocation registryName = block.getRegistryName();
        return registryName == null ? "" : registryName.getResourcePath().toLowerCase();
    }

    private static boolean isOreDictionaryMatch(IBlockState state, String exactName) {
        return hasOreName(state, name -> name.equals(exactName));
    }

    private static boolean isOreDictionaryNameContaining(IBlockState state,
                                                          String fragment) {
        return hasOreName(state, name -> name.toLowerCase().contains(fragment));
    }

    private static boolean hasOreName(IBlockState state,
                                      java.util.function.Predicate<String> predicate) {
        Block block = state.getBlock();
        net.minecraft.item.Item item = net.minecraft.item.Item.getItemFromBlock(block);
        if (item == Items.AIR) {
            return false;
        }
        ItemStack stack = new ItemStack(item, 1, block.getMetaFromState(state));
        for (int oreId : OreDictionary.getOreIDs(stack)) {
            if (predicate.test(OreDictionary.getOreName(oreId))) {
                return true;
            }
        }
        return false;
    }

    private static void hitRamTargets(EntityPlayerMP player, ChargeState state,
                                      ItemStack stack, double forwardX, double forwardZ, long now) {
        List<EntityLivingBase> targets = player.world.getEntitiesWithinAABB(
            EntityLivingBase.class,
            player.getEntityBoundingBox().offset(forwardX * 0.8D, 0.0D, forwardZ * 0.8D)
                .grow(0.7D, 0.4D, 0.7D),
            // canHit checks isDead, not isEntityAlive(): MmmMmmMmmMmm's training
            // dummy reports itself as not alive even though it accepts damage.
            target -> CombatTargetRules.canHit(player, target) && player.canEntityBeSeen(target)
                && !state.hitEntities.contains(target.getEntityId()));
        float baseDamage = (float) player.getEntityAttribute(
            SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue();
        for (EntityLivingBase target : targets) {
            float enchantmentDamage = EnchantmentHelper.getModifierForCreature(
                stack, target.getCreatureAttribute());
            boolean magic=com.nanonaitor.arsenal.config.ContentSwitches
                .enabledEnchantmentLevel(ModContent.MAGIC_LOG,stack)>0;
            float arsenalHit = com.nanonaitor.arsenal.compat.CritEventCompat.beginHit(player, target);
            if (arsenalHit >= 0.0F && target.attackEntityFrom(magic?DamageSource.MAGIC:DamageSource.causePlayerDamage(player),
                (baseDamage * state.damageMultiplier + enchantmentDamage) * arsenalHit)) {
                state.hitEntities.add(target.getEntityId());
                // Charge hits shove hard; Knockback adds its usual 0.5 per level.
                target.knockBack(player, 1.5F + 0.5F * EnchantmentHelper.getEnchantmentLevel(
                    Enchantments.KNOCKBACK, stack), forwardX, forwardZ);
                impact(player, state, now, 1.0F, 0.9F);
                stack.damageItem(1, player);
                if (!player.capabilities.isCreativeMode) {
                    player.addExhaustion(ENTITY_HIT_EXHAUSTION * hungerMultiplier(stack));
                }
            }
        }
    }

    private static float hungerMultiplier(ItemStack stack) {
        return com.nanonaitor.arsenal.config.ContentSwitches
            .enabledEnchantmentLevel(ModContent.MAGIC_LOG,stack)>0 ? 0.5F : 1.0F;
    }

    /** Charging needs more than 6 food points unless the player is in creative. */
    public static boolean hasChargeEnergy(EntityPlayer player) {
        return player.capabilities.isCreativeMode
            || player.getFoodStats().getFoodLevel() > MINIMUM_FOOD_TO_CHARGE;
    }

    private static final class ChargeState {
        private final float lockedYaw;
        private final float lockedPitch;
        private final float damageMultiplier;
        private long lastHeartbeatTick;
        private long lastImpactTick = Long.MIN_VALUE / 2;
        private long startTick;
        private final Set<Integer> hitEntities = new HashSet<>();

        private ChargeState(float lockedYaw, float lockedPitch,
                            float damageMultiplier) {
            this.lockedYaw = lockedYaw;
            this.lockedPitch = lockedPitch;
            this.damageMultiplier = damageMultiplier;
        }
    }
}
