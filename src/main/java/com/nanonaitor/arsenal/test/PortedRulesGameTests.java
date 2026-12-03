package com.nanonaitor.arsenal.test;

import com.nanonaitor.arsenal.ArsenalMod;
import com.nanonaitor.arsenal.combat.*;
import com.nanonaitor.arsenal.compat.WorldEquipmentCompat;
import com.nanonaitor.arsenal.config.ArsenalConfig;
import com.nanonaitor.arsenal.item.*;
import com.nanonaitor.arsenal.network.ModNetwork;
import com.nanonaitor.arsenal.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Rules ported from Arsenal 1.12.2 2.0.21-2.0.26. */
@GameTestHolder(ArsenalMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PortedRulesGameTests {
    private static net.minecraftforge.common.util.FakePlayer player(GameTestHelper h, String name) {
        var p = net.minecraftforge.common.util.FakePlayerFactory.get(h.getLevel(),
            new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), name));
        BlockPos pos = h.absolutePos(new BlockPos(1, 1, 1));
        p.setPos(pos.getX() + .5, pos.getY(), pos.getZ() + .5);
        p.setYRot(0); p.setXRot(0); p.setYHeadRot(0);
        return p;
    }

    private static net.minecraft.world.entity.monster.Zombie dummy(GameTestHelper h, int z) {
        var target = h.spawn(EntityType.ZOMBIE, new BlockPos(1, 1, z));
        target.setNoAi(true);
        target.getAttribute(Attributes.ARMOR).setBaseValue(0);
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        target.setHealth(100);
        return target;
    }

    private static ItemStack weapon(WeaponKind kind, WeaponTier tier) {
        return new ItemStack(ModItems.get(kind, tier).get());
    }

    @GameTest(template = "empty", templateNamespace = "forge")
    public static void scimitarBlockCounterEmpowersNextBash(GameTestHelper h) {
        var p = player(h, "CounterTest");
        var main = weapon(WeaponKind.SCIMITAR, WeaponTier.IRON);
        var off = weapon(WeaponKind.SCIMITAR, WeaponTier.IRON);
        p.setItemSlot(EquipmentSlot.MAINHAND, main); p.setItemSlot(EquipmentSlot.OFFHAND, off);
        var attacker = dummy(h, 3);
        var target = dummy(h, 2);
        h.assertTrue(!ScimitarCounter.isCharged(p), "No counter before a block");
        p.startUsingItem(InteractionHand.MAIN_HAND);
        h.assertTrue(ParityRules.guarding(p), "Dual scimitars guard");
        boolean blocked = CombatEvents.onLivingAttack(new LivingAttackEvent(p, p.damageSources().mobAttack(attacker), 4));
        h.assertTrue(blocked && ScimitarCounter.isCharged(p), "A blocked hit readies the counter");
        float combined = (float)(ParityRules.attribute(p, main, Attributes.ATTACK_DAMAGE)
            + ParityRules.attribute(p, off, Attributes.ATTACK_DAMAGE));
        CombatEvents.handleControl(p, ModNetwork.SCIMITAR_BASH, true);
        float expected = combined * ArsenalConfig.SCIMITAR_COUNTER_MULTIPLIER.get().floatValue();
        h.assertTrue(Math.abs(target.getHealth() - (100 - expected)) < .02F,
            "Bash deals combined dual-wield damage x1.3, got " + (100 - target.getHealth()) + " expected " + expected);
        h.assertTrue(!ScimitarCounter.isCharged(p), "The counter is used up by one bash");
        h.assertTrue(Math.abs(ScimitarCounter.counterDamage(10, 1.3D) - 13) < .001F, "x1.3 multiplier");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "forge")
    public static void scimitarCounterFadesAndIgnoresOtherWeapons(GameTestHelper h) {
        var p = player(h, "CounterFade");
        p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        ScimitarCounter.blocked(p);
        h.assertTrue(!ScimitarCounter.isCharged(p), "Blocking without a scimitar gives no counter");
        p.setItemSlot(EquipmentSlot.OFFHAND, weapon(WeaponKind.SCIMITAR, WeaponTier.WOOD));
        ScimitarCounter.blocked(p);
        h.assertTrue(ScimitarCounter.isCharged(p), "A scimitar in either hand counts");
        var target = dummy(h, 2);
        TierEffects.hurtWithStack(p.getMainHandItem(), target, p.damageSources().playerAttack(p), 5);
        h.assertTrue(Math.abs(target.getHealth() - 95) < .01F && ScimitarCounter.isCharged(p),
            "A sword hit is not a scimitar hit and keeps the counter");
        long window = ArsenalConfig.SCIMITAR_COUNTER_SECONDS.get() * 20L;
        h.assertTrue(window == 100L, "Five second default window");
        p.getPersistentData().putLong("ArsenalScimitarCounterUntil", h.getLevel().getGameTime() - 1);
        h.assertTrue(!ScimitarCounter.isCharged(p), "The counter fades after its window");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "forge")
    public static void scimitarNoLongerWeakensByDefault(GameTestHelper h) {
        var p = player(h, "NoWeakness");
        var scimitar = weapon(WeaponKind.SCIMITAR, WeaponTier.DIAMOND);
        p.setItemSlot(EquipmentSlot.MAINHAND, scimitar);
        var target = dummy(h, 2);
        h.assertTrue(ArsenalConfig.EFFECTS.get("scimitarHitExtra").get().isEmpty(), "scimitarHitExtra is empty by default");
        h.assertTrue(!ArsenalConfig.EFFECTS.containsKey("scimitarHit"), "Old scimitarHit list renamed");
        TierEffects.hurtWithStack(scimitar, target, p.damageSources().playerAttack(p), 2);
        h.assertTrue(target.getEffect(net.minecraft.world.effect.MobEffects.WEAKNESS) == null, "No Weakness by default");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "forge")
    public static void spinningBallBlocksAndShovesWithKnockback(GameTestHelper h) {
        var p = player(h, "BallGuard");
        var ball = weapon(WeaponKind.BALL_AND_CHAIN, WeaponTier.IRON);
        ball.enchant(Enchantments.KNOCKBACK, 2);
        p.setItemSlot(EquipmentSlot.MAINHAND, ball);
        ball.use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        h.assertTrue(p.isUsingItem() && CombatEvents.ballSpinning(p), "Holding use spins the ball, no crouching needed");
        var attacker = dummy(h, 2);
        var behind = h.spawn(EntityType.ZOMBIE, new BlockPos(1, 1, 0));
        Vec3 before = attacker.getDeltaMovement();
        h.assertTrue(CombatEvents.onLivingAttack(new LivingAttackEvent(p, p.damageSources().mobAttack(attacker), 4)), "The spin blocks a hit from the front");
        h.assertTrue(ball.getDamageValue() == 2, "Blocking wears the ball by half the damage");
        h.assertTrue(attacker.getHealth() == 100 && attacker.getDeltaMovement().z > before.z + 0.1D, "Knockback shoves the attacker away unhurt");
        h.assertTrue(CombatEvents.onLivingAttack(new LivingAttackEvent(p, p.damageSources().mobAttack(behind), 4)), "And a hit from behind");
        h.assertTrue(!CombatEvents.onLivingAttack(new LivingAttackEvent(p, p.damageSources().fall(), 4)), "Falling is not blocked");
        h.assertTrue(CombatEvents.guardKnockback(0) == 0 && Math.abs(CombatEvents.guardKnockback(2) - 1.4F) < .001F,
            "Shove scales with the Knockback level");
        CombatEvents.handleControl(p, ModNetwork.BALL_CHAIN, true);
        h.assertTrue(!CombatEvents.onLivingAttack(new LivingAttackEvent(p, p.damageSources().mobAttack(attacker), 4)), "A thrown ball never blocks");
        p.stopUsingItem();
        p.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TORCH));
        ball.use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        h.assertTrue(!p.isUsingItem(), "Spinning needs an empty offhand");
        h.succeed();
    }

    /** A fake player's attributes don't follow its held item by themselves. */
    private static void applyHeld(net.minecraft.world.entity.player.Player p) {
        p.getAttributes().addTransientAttributeModifiers(p.getMainHandItem().getAttributeModifiers(EquipmentSlot.MAINHAND));
    }

    @GameTest(template = "empty", templateNamespace = "forge", timeoutTicks = 160)
    public static void ballThrowsAtOnceAndAgainWhenBack(GameTestHelper h) {
        var p = player(h, "BallThrows");
        p.setXRot(-90); // straight up: nothing in the way
        p.setItemSlot(EquipmentSlot.MAINHAND, weapon(WeaponKind.BALL_AND_CHAIN, WeaponTier.IRON));
        p.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TORCH));
        applyHeld(p);
        CombatEvents.handleControl(p, ModNetwork.BALL_CHAIN, true);
        double[] thrown = CombatEvents.ballThrow(p);
        h.assertTrue(thrown != null && thrown[0] == 1 && Math.abs(thrown[1] - 4) < .01 && thrown[2] == 16 && thrown[3] == 16,
            "One click throws at once, 4 blocks, 16 ticks, an offhand item doesn't slow it: " + java.util.Arrays.toString(thrown));
        h.assertTrue(!p.isUsingItem(), "A throw is no use action: it does not slow walking");
        CombatEvents.handleControl(p, ModNetwork.BALL_CHAIN, true);
        var tick = new net.minecraftforge.event.TickEvent.PlayerTickEvent(net.minecraftforge.event.TickEvent.Phase.END, p);
        int[] gaps = {0};
        h.onEachTick(() -> { CombatEvents.onPlayerTick(tick); if (CombatEvents.ballThrow(p) == null) gaps[0]++; });
        h.runAfterDelay(20, () -> h.assertTrue(gaps[0] == 0 && CombatEvents.ballThrow(p) != null, "A click while it is out throws again without a gap: " + gaps[0]));
        h.runAfterDelay(40, () -> {
            h.assertTrue(CombatEvents.ballThrow(p) == null, "Two clicks are two throws");
            h.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = "forge", timeoutTicks = 200)
    public static void ballSpinChargesTheNextThrow(GameTestHelper h) {
        var p = player(h, "BallSpin");
        var ball = weapon(WeaponKind.BALL_AND_CHAIN, WeaponTier.IRON);
        p.setItemSlot(EquipmentSlot.MAINHAND, ball);
        applyHeld(p);
        var target = dummy(h, 2);
        target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        float full = (float)p.getAttributeValue(Attributes.ATTACK_DAMAGE);
        int turn = com.nanonaitor.arsenal.combat.ChainWeaponStats.ballSpinTicks(p, ball);
        h.assertTrue(turn == 31, "Spin speed is attack speed + 0.15: " + turn);
        ball.use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        var tick = new net.minecraftforge.event.TickEvent.PlayerTickEvent(net.minecraftforge.event.TickEvent.Phase.END, p);
        CombatEvents.onPlayerTick(tick);
        h.assertTrue(CombatEvents.ballSpinCharge(p) == 1, "The first hit comes at once and is charge 1");
        h.assertTrue(Math.abs(100 - target.getHealth() - full / 2) < .01F, "Spin hits do half damage: " + (100 - target.getHealth()) + " of " + full);
        h.onEachTick(() -> CombatEvents.onPlayerTick(tick));
        h.runAfterDelay(turn + 1, () -> h.assertTrue(CombatEvents.ballSpinCharge(p) == 2, "One turn: charge 2"));
        h.runAfterDelay(turn * 2 + 1, () -> {
            h.assertTrue(CombatEvents.ballSpinCharge(p) == 3, "Two turns: charge 3");
            p.stopUsingItem();
        });
        h.runAfterDelay(turn * 2 + 6, () -> {
            p.setXRot(-90);
            CombatEvents.handleControl(p, ModNetwork.BALL_CHAIN, true);
            double[] thrown = CombatEvents.ballThrow(p);
            h.assertTrue(thrown != null && thrown[0] == 3 && thrown[1] > 11.9, "Letting go keeps the charge for a moment: " + java.util.Arrays.toString(thrown));
            h.assertTrue(CombatEvents.ballSpinCharge(p) == 0, "One throw spends every charge");
            h.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = "forge", timeoutTicks = 200)
    public static void ballSpinChargeFades(GameTestHelper h) {
        var p = player(h, "BallFade");
        p.setXRot(-90);
        var ball = weapon(WeaponKind.BALL_AND_CHAIN, WeaponTier.IRON);
        p.setItemSlot(EquipmentSlot.MAINHAND, ball);
        applyHeld(p);
        ball.use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        var tick = new net.minecraftforge.event.TickEvent.PlayerTickEvent(net.minecraftforge.event.TickEvent.Phase.END, p);
        h.onEachTick(() -> CombatEvents.onPlayerTick(tick));
        h.runAfterDelay(40, () -> {
            h.assertTrue(CombatEvents.ballSpinCharge(p) == 2, "Charged");
            p.stopUsingItem();
        });
        h.runAfterDelay(54, () -> {
            CombatEvents.handleControl(p, ModNetwork.BALL_CHAIN, true);
            h.assertTrue(CombatEvents.ballThrow(p)[0] == 1, "The charge is gone after 10 ticks");
            h.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = "forge")
    public static void ballChargesSkipOnlyWithMatchingSet(GameTestHelper h) {
        var p = player(h, "BallSets");
        h.assertTrue(TierEffects.nextBallCharge(p, WeaponTier.GOLD, 1) == 2 && TierEffects.nextBallCharge(p, WeaponTier.GOLD, 3) == 3, "Gold charges 1, 2, 3 like the rest");
        p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET));
        p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.GOLDEN_CHESTPLATE));
        p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.GOLDEN_LEGGINGS));
        p.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.GOLDEN_BOOTS));
        h.assertTrue(TierEffects.nextBallCharge(p, WeaponTier.GOLD, 0) == 1 && TierEffects.nextBallCharge(p, WeaponTier.GOLD, 1) == 3, "With the gold set, 1 then 3");
        h.assertTrue(TierEffects.nextBallCharge(p, WeaponTier.IRON, 1) == 2, "Only its own metal counts");
        h.succeed();
    }

    /** A wall sends the ball back sooner, but the next throw still waits its full turn. */
    @GameTest(template = "empty", templateNamespace = "forge")
    public static void ballNearWallKeepsItsTurn(GameTestHelper h) {
        var p = player(h, "BallWall");
        p.setItemSlot(EquipmentSlot.MAINHAND, weapon(WeaponKind.BALL_AND_CHAIN, WeaponTier.IRON));
        applyHeld(p);
        for (int y = 1; y <= 3; y++) for (int x = 0; x <= 2; x++)
            h.setBlock(new BlockPos(x, y, 2), net.minecraft.world.level.block.Blocks.STONE);
        CombatEvents.handleControl(p, ModNetwork.BALL_CHAIN, true);
        double[] thrown = CombatEvents.ballThrow(p);
        h.assertTrue(thrown[2] < 8 && thrown[3] == 16, "Back sooner, next throw in 16 ticks: " + java.util.Arrays.toString(thrown));
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "forge", timeoutTicks = 120)
    public static void fullMorningStarChargeDoublesDamage(GameTestHelper h) {
        var p = player(h, "StarDouble");
        var star = weapon(WeaponKind.MORNING_STAR, WeaponTier.IRON);
        p.setItemSlot(EquipmentSlot.MAINHAND, star);
        applyHeld(p);
        float full = (float)p.getAttributeValue(Attributes.ATTACK_DAMAGE);
        var target = dummy(h, 2);
        var tick = new net.minecraftforge.event.TickEvent.PlayerTickEvent(net.minecraftforge.event.TickEvent.Phase.END, p);
        // A fake player's attack cooldown doesn't refill by itself.
        net.minecraftforge.fml.util.ObfuscationReflectionHelper.setPrivateValue(net.minecraft.world.entity.LivingEntity.class, p, 1000, "f_20922_");
        h.onEachTick(() -> { if (h.getTick() <= 45) { CombatEvents.handleControl(p, ModNetwork.MORNING_STAR, true); CombatEvents.onPlayerTick(tick); } });
        h.runAfterDelay(46, () -> {
            CombatEvents.handleControl(p, ModNetwork.MORNING_STAR, false);
            h.assertTrue(Math.abs(100 - target.getHealth() - full * 2) < .05F, "x2 at full charge: " + (100 - target.getHealth()) + " of " + full);
            h.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = "forge")
    public static void weaponMultipliersScaleWholeValues(GameTestHelper h) {
        var staff = weapon(WeaponKind.BLADE_STAFF, WeaponTier.IRON);
        var p = player(h, "Multipliers");
        java.util.function.BiFunction<ItemStack, net.minecraft.world.entity.ai.attributes.Attribute, Double> held = (stack, attribute) ->
            p.getAttributeBaseValue(attribute) + stack.getAttributeModifiers(EquipmentSlot.MAINHAND).get(attribute).iterator().next().getAmount();
        double damage = held.apply(staff, Attributes.ATTACK_DAMAGE), speed = held.apply(staff, Attributes.ATTACK_SPEED);
        h.assertTrue(damage == 6, "Iron Blade Staff damage: " + damage);
        try {
            ArsenalConfig.DAMAGE.get("blade_staff").set(1.5D);
            ArsenalConfig.SPEED.get("blade_staff").set(0.5D);
            h.assertTrue(Math.abs(held.apply(staff, Attributes.ATTACK_DAMAGE) - damage * 1.5D) < 1e-6, "Damage x1.5");
            h.assertTrue(Math.abs(held.apply(staff, Attributes.ATTACK_SPEED) - speed * 0.5D) < 1e-6, "Speed x0.5");
            h.assertTrue(held.apply(weapon(WeaponKind.FLAIL, WeaponTier.IRON), Attributes.ATTACK_DAMAGE) == 5, "Other weapons keep theirs");
        } finally {
            ArsenalConfig.DAMAGE.get("blade_staff").set(1.0D);
            ArsenalConfig.SPEED.get("blade_staff").set(1.0D);
        }
        h.assertTrue(held.apply(staff, Attributes.ATTACK_DAMAGE) == damage, "Back to normal");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "forge")
    public static void ballThrowGeometry(GameTestHelper h) {
        for (int charge = 1; charge <= 3; charge++) {
            double visual = BallPath.visualBallRadius(charge);
            h.assertTrue(Math.abs(BallPath.hitRadius(charge) - visual * 1.3D) < 1e-9, "Hit radius is 1.3x the drawn ball");
            h.assertTrue(Math.abs(BallPath.crashRadius(charge) - visual * 0.8D) < 1e-9, "Crash radius is 0.8x the drawn ball");
            h.assertTrue(Math.abs(visual - BallPath.throwModelScale(charge) * 5.0D / 16.0D) < 1e-9, "Radius matches the drawn head");
        }
        h.assertTrue(BallPath.throwDuration(20, 6, 12) == 10, "A throw cut to half keeps its speed (half the time)");
        h.assertTrue(BallPath.throwDuration(20, 12, 12) == 20, "A clear throw keeps its time");
        h.assertTrue(BallPath.throwDuration(20, 0.2, 12) == 4, "Very short throws still take a few ticks");
        // A wall five blocks ahead: the ball stops with its surface at the wall face.
        for (int y = 0; y <= 3; y++) for (int x = -1; x <= 3; x++)
            h.setBlock(new BlockPos(x, y, 6), net.minecraft.world.level.block.Blocks.STONE);
        BlockPos base = h.absolutePos(new BlockPos(1, 1, 1));
        Vec3 origin = new Vec3(base.getX() + .5, base.getY() + 1.25, base.getZ() + .5);
        double radius = BallPath.crashRadius(2);
        double wallFace = h.absolutePos(new BlockPos(1, 1, 6)).getZ() - origin.z;
        double stop = BallPath.stopDistance(h.getLevel(), origin, new Vec3(0, 0, 1), 12, radius);
        h.assertTrue(Math.abs(stop - (wallFace - radius)) < .01D, "Stops with the ball surface at the wall: " + stop);
        h.assertTrue(BallPath.cutShort(stop, 12), "The wall cuts the throw short");
        h.assertTrue(BallPath.stopDistance(h.getLevel(), origin, new Vec3(0, 0, 1), 3, radius) == 3, "Clear path keeps its reach");
        h.assertTrue(Math.abs(BallPath.travel(4, 0.5D) - 4) < 1e-9 && BallPath.travel(4, 1.0D) < 1e-9, "Out and back");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "forge")
    public static void shieldTypeOffhandOwnsRightClick(GameTestHelper h) {
        var p = player(h, "ShieldPriority");
        var staff = weapon(WeaponKind.BLADE_STAFF, WeaponTier.IRON);
        p.setItemSlot(EquipmentSlot.MAINHAND, staff);
        for (ItemStack shield : new ItemStack[] {new ItemStack(ModItems.TARTSY_SHIELD.get()),
                new ItemStack(ModItems.SUN_WAR.get()), new ItemStack(Items.SHIELD)}) {
            p.setItemSlot(EquipmentSlot.OFFHAND, shield);
            h.assertTrue(ArsenalWeaponItem.offhandGuard(p), "Shield-type offhand detected: " + shield);
        }
        p.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(ModItems.TARTSY_SHIELD.get()));
        var ball = weapon(WeaponKind.BALL_AND_CHAIN, WeaponTier.IRON);
        p.setItemSlot(EquipmentSlot.MAINHAND, ball);
        p.setShiftKeyDown(true);
        var result = ball.use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        h.assertTrue(result.getResult() == net.minecraft.world.InteractionResult.PASS && !p.isUsingItem(),
            "The main-hand weapon passes the right-click to the shield");
        p.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.STICK));
        h.assertTrue(!ArsenalWeaponItem.offhandGuard(p), "Ordinary items are not guards");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "forge")
    public static void ballThrowEndKeepsOtherRaisedItem(GameTestHelper h) {
        var p = player(h, "DefenderStandIn");
        var ball = weapon(WeaponKind.BALL_AND_CHAIN, WeaponTier.IRON);
        p.setItemSlot(EquipmentSlot.MAINHAND, ball);
        p.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.BOW));
        p.getInventory().add(new ItemStack(Items.ARROW));
        CombatEvents.handleControl(p, ModNetwork.BALL_CHAIN, true);
        var tick = new net.minecraftforge.event.TickEvent.PlayerTickEvent(net.minecraftforge.event.TickEvent.Phase.END, p);
        CombatEvents.onPlayerTick(tick);
        p.startUsingItem(InteractionHand.OFF_HAND);
        h.assertTrue(p.isUsingItem() && p.getUsedItemHand() == InteractionHand.OFF_HAND, "Off-hand item raised");
        h.assertTrue(CombatEvents.ballThrow(p) != null, "The ball is thrown");
        h.assertTrue(p.isUsingItem() && p.getUsedItemHand() == InteractionHand.OFF_HAND, "Throwing keeps it raised");
        h.onEachTick(() -> CombatEvents.onPlayerTick(tick));
        h.runAfterDelay(60, () -> {
            h.assertTrue(CombatEvents.ballThrow(p) == null, "The throw finished");
            h.assertTrue(p.isUsingItem() && p.getUsedItemHand() == InteractionHand.OFF_HAND,
                "The end of the throw keeps the raised off-hand item up (using=" + p.isUsingItem()
                    + " hand=" + p.getUsedItemHand() + " item=" + p.getUseItem() + ")");
            h.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = "forge")
    public static void worldEquipmentKeepsDesignedGear(GameTestHelper h) {
        ItemStack plain = new ItemStack(Items.IRON_SWORD);
        h.assertTrue(!WorldEquipmentCompat.isSpecialStack(plain), "Plain sword can be swapped");
        plain.enchant(Enchantments.SHARPNESS, 1); plain.setDamageValue(5);
        h.assertTrue(!WorldEquipmentCompat.isSpecialStack(plain), "Enchanted, worn sword can be swapped");
        ItemStack named = new ItemStack(Items.IRON_SWORD);
        named.setHoverName(Component.literal("Stone Breaker"));
        h.assertTrue(WorldEquipmentCompat.isSpecialStack(named), "Named sword is kept");
        ItemStack unbreakable = new ItemStack(Items.IRON_SWORD);
        unbreakable.getOrCreateTag().putBoolean("Unbreakable", true);
        h.assertTrue(WorldEquipmentCompat.isSpecialStack(unbreakable), "Unbreakable sword is kept");
        ItemStack attributes = new ItemStack(Items.IRON_SWORD);
        attributes.addAttributeModifier(Attributes.ATTACK_DAMAGE, new net.minecraft.world.entity.ai.attributes.AttributeModifier(
            "legendary", 10, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADDITION), EquipmentSlot.MAINHAND);
        h.assertTrue(WorldEquipmentCompat.isSpecialStack(attributes), "Attribute gear is kept");
        // Rolls at chance 1 directly: changing the config value here raced Forge's config file
        // watcher, which could reload the old value mid-test or keep the test value afterwards.
        var namedMob = h.spawn(EntityType.ZOMBIE, new BlockPos(1, 1, 1));
        namedMob.setCustomName(Component.literal("Bob"));
        namedMob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        WorldEquipmentCompat.equip(namedMob, 1.0D);
        h.assertTrue(namedMob.getMainHandItem().is(Items.IRON_SWORD), "Named mobs keep their weapon");
        var mob = h.spawn(EntityType.ZOMBIE, new BlockPos(2, 1, 1));
        mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        WorldEquipmentCompat.equip(mob, 1.0D);
        h.assertTrue(mob.getMainHandItem().getItem() instanceof ArsenalWeaponItem, "Plain mob gear still becomes Arsenal");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "forge")
    public static void clawsRingEveryThirdHit(GameTestHelper h) {
        h.assertTrue(!ClawSounds.ringsOn(1) && !ClawSounds.ringsOn(2) && ClawSounds.ringsOn(3) && ClawSounds.ringsOn(6),
            "Ring on every third hit");
        var p = player(h, "ClawCombo");
        long a = ClawSounds.slash(p), b = ClawSounds.slash(p), c = ClawSounds.slash(p);
        h.assertTrue(a == 1 && b == 2 && c == 3, "Hits in one combo count up");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "forge")
    public static void bladeStaffUsesPoleRecipeShape(GameTestHelper h) {
        var recipe = h.getLevel().getRecipeManager().byKey(new net.minecraft.resources.ResourceLocation(ArsenalMod.MOD_ID, "blade_staff_iron"));
        h.assertTrue(recipe.isPresent(), "Blade Staff recipe loads through its conditional form");
        boolean spartan = net.minecraftforge.fml.ModList.get().isLoaded("spartanweaponry");
        var handle = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(
            new net.minecraft.resources.ResourceLocation(spartan ? "spartanweaponry" : "minecraft", spartan ? "pole" : "stick"));
        h.assertTrue(recipe.get().getIngredients().stream().anyMatch(i -> i.test(new ItemStack(handle))),
            "Uses Spartan's Pole when installed, otherwise a stick");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "forge")
    public static void segmentDistanceMath(GameTestHelper h) {
        Vec3 o = Vec3.ZERO;
        h.assertTrue(Math.abs(CombatEvents.segmentDistanceSqr(o, new Vec3(0, 0, 4), new Vec3(-2, 0, 2), new Vec3(2, 0, 2))) < 1e-9,
            "Crossing segments touch");
        h.assertTrue(Math.abs(CombatEvents.segmentDistanceSqr(o, new Vec3(0, 0, 4), new Vec3(1, 0, 0), new Vec3(1, 0, 4)) - 1) < 1e-9,
            "Parallel segments one block apart");
        h.assertTrue(Math.abs(CombatEvents.segmentDistanceSqr(o, new Vec3(0, 0, 4), new Vec3(0, 3, 6), new Vec3(0, 3, 6)) - 13) < 1e-9,
            "Point beyond the end measures to the end");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "forge", timeoutTicks = 120)
    public static void thrownBallSmashesProjectiles(GameTestHelper h) {
        var p = player(h, "BallSmash");
        p.setItemSlot(EquipmentSlot.MAINHAND, weapon(WeaponKind.BALL_AND_CHAIN, WeaponTier.IRON));
        // Two slow arrows hanging in the throw's path: one from a mob, one the wielder's own.
        var foreign = h.spawn(EntityType.ARROW, new Vec3(1.5, 2.0, 3.5));
        var own = h.spawn(EntityType.ARROW, new Vec3(1.7, 2.0, 3.5));
        own.setOwner(p);
        for (var arrow : new net.minecraft.world.entity.projectile.Arrow[] {foreign, own}) {
            arrow.setNoGravity(true);
            arrow.setDeltaMovement(0.0D, 0.0D, 0.06D);
        }
        var tick = new net.minecraftforge.event.TickEvent.PlayerTickEvent(net.minecraftforge.event.TickEvent.Phase.END, p);
        CombatEvents.handleControl(p, ModNetwork.BALL_CHAIN, true);
        h.onEachTick(() -> CombatEvents.onPlayerTick(tick));
        h.runAfterDelay(60, () -> {
            h.assertTrue(!foreign.isAlive(), "The thrown ball smashes a projectile in its path");
            h.assertTrue(own.isAlive(), "The wielder's own projectiles are left alone");
            h.succeed();
        });
    }

    private static net.minecraft.world.entity.monster.Zombie zombieAt(GameTestHelper h, int x, int z) {
        var zombie = h.spawn(EntityType.ZOMBIE, new BlockPos(x, 1, z));
        zombie.setNoAi(true);
        zombie.getAttribute(Attributes.ARMOR).setBaseValue(0);
        zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        zombie.setHealth(100);
        return zombie;
    }

    @GameTest(template = "empty", templateNamespace = "forge")
    public static void morningStarSmashLandsWhereYouLook(GameTestHelper h) {
        var stone = net.minecraft.world.level.block.Blocks.STONE;
        for (int x = -1; x <= 3; x++) for (int z = 0; z <= 6; z++) h.setBlock(new BlockPos(x, 0, z), stone);
        // A wall between the impact and a zombie further on.
        for (int x = -1; x <= 3; x++) for (int y = 1; y <= 3; y++) h.setBlock(new BlockPos(x, y, 4), stone);
        var p = player(h, "MorningSmash");
        p.setItemSlot(EquipmentSlot.MAINHAND, weapon(WeaponKind.MORNING_STAR, WeaponTier.IRON));
        var near = zombieAt(h, 1, 3);
        var walled = zombieAt(h, 1, 5);
        double reach = p.getAttributeValue(net.minecraftforge.common.ForgeMod.ENTITY_REACH.get());
        // Full charge aimed 55 degrees down: a floor slam.
        p.setXRot(55.0F);
        var slam = CombatEvents.smashImpact(p, reach, 4, 0);
        h.assertTrue(slam.kind == CombatEvents.SmashImpact.BLOCK, "Aiming down hits the floor: " + slam.kind);
        h.assertTrue(Math.abs(slam.radius - 3.0D) < 1e-9, "Full-charge radius is 3: " + slam.radius);
        h.assertTrue(slam.targets.contains(near), "The zombie next to the impact is hit");
        h.assertTrue(!slam.targets.contains(walled), "The zombie behind the wall is not");
        // One quarter with Luna I: (1 + 0.5) x 1.25.
        h.assertTrue(Math.abs(CombatEvents.smashImpact(p, reach, 1, 1).radius - 1.875D) < 1e-9, "Quarter + Luna radius");
        // Aimed 35 degrees up: open air, smaller blast, nothing in it.
        p.setXRot(-35.0F);
        var air = CombatEvents.smashImpact(p, reach, 4, 0);
        h.assertTrue(air.kind == CombatEvents.SmashImpact.AIR, "Aiming up into the sky is an air impact: " + air.kind);
        h.assertTrue(Math.abs(air.radius - 1.8D) < 1e-9, "Air blast is 0.6x: " + air.radius);
        h.assertTrue(!air.targets.contains(walled), "The air blast does not reach past the wall");
        // Level at the zombie: it is the impact.
        p.setXRot(0.0F);
        var direct = CombatEvents.smashImpact(p, reach, 4, 0);
        h.assertTrue(direct.kind == CombatEvents.SmashImpact.ENTITY && direct.targets.contains(near), "Aiming at a foe lands on it");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "forge")
    public static void arsenalHitsPostAttackAndCritEvents(GameTestHelper h) {
        var p = player(h, "HitEvents");
        p.setItemSlot(EquipmentSlot.MAINHAND, weapon(WeaponKind.MORNING_STAR, WeaponTier.IRON));
        ((com.nanonaitor.arsenal.mixin.LivingDamageAccessor)p).arsenal$setAttackStrengthTicker(100);
        var plain = zombieAt(h, 1, 3);
        CombatEvents.handleControl(p, ModNetwork.MORNING_STAR, true);
        CombatEvents.handleControl(p, ModNetwork.MORNING_STAR, false);
        float normal = 100 - plain.getHealth();
        h.assertTrue(normal > 0.0F, "A full-strength tap hits: Arsenal's own attack event is not cancelled by Arsenal");
        plain.discard();

        var critTarget = zombieAt(h, 1, 3);
        java.util.function.Consumer<net.minecraftforge.event.entity.player.CriticalHitEvent> forceCrit = e -> {
            if (e.getTarget() == critTarget) e.setResult(net.minecraftforge.eventbus.api.Event.Result.ALLOW); };
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(forceCrit);
        try {
            ((com.nanonaitor.arsenal.mixin.LivingDamageAccessor)p).arsenal$setAttackStrengthTicker(100);
            CombatEvents.handleControl(p, ModNetwork.MORNING_STAR, true);
            CombatEvents.handleControl(p, ModNetwork.MORNING_STAR, false);
        } finally { net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(forceCrit); }
        float crit = 100 - critTarget.getHealth();
        h.assertTrue(Math.abs(crit - normal * 1.5F) < 0.01F, "A crit forced by another mod deals x1.5: " + crit + " vs " + normal);
        critTarget.discard();

        var guarded = zombieAt(h, 1, 3);
        java.util.function.Consumer<net.minecraftforge.event.entity.player.AttackEntityEvent> cancel = e -> {
            if (e.getTarget() == guarded) e.setCanceled(true); };
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(cancel);
        try {
            ((com.nanonaitor.arsenal.mixin.LivingDamageAccessor)p).arsenal$setAttackStrengthTicker(100);
            CombatEvents.handleControl(p, ModNetwork.MORNING_STAR, true);
            CombatEvents.handleControl(p, ModNetwork.MORNING_STAR, false);
        } finally { net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(cancel); }
        h.assertTrue(guarded.getHealth() == 100, "A hit another mod cancels deals nothing: " + guarded.getHealth());
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "forge")
    public static void bulwarkPunchKeepsItsStrength(GameTestHelper h) {
        var p = player(h, "BulwarkPunch");
        p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(com.nanonaitor.arsenal.registry.ModItems.SUN_WAR.get()));
        ((com.nanonaitor.arsenal.mixin.LivingDamageAccessor)p).arsenal$setAttackStrengthTicker(100);
        var target = zombieAt(h, 1, 3);
        CombatEvents.handleControl(p, ModNetwork.BULWARK_ATTACK, false);
        float dealt = 100 - target.getHealth();
        float full = CombatEvents.bulwarkDamage(p);
        h.assertTrue(Math.abs(dealt - full) < 0.01F, "A full-strength punch deals full damage: " + dealt + " vs " + full);
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "forge")
    public static void morningStarClassicSweepIsFlat(GameTestHelper h) {
        // Called directly: switching aimedSmash in a test would rewrite the config file mid-run.
        var stone = net.minecraft.world.level.block.Blocks.STONE;
        for (int z = 1; z <= 3; z++) for (int y = 1; y <= 2; y++) h.setBlock(new BlockPos(2, y, z), stone);
        var p = player(h, "ClassicSweep");
        p.setItemSlot(EquipmentSlot.MAINHAND, weapon(WeaponKind.MORNING_STAR, WeaponTier.IRON));
        var ahead = zombieAt(h, 1, 3);
        var walled = zombieAt(h, 3, 2);
        double reach = p.getAttributeValue(net.minecraftforge.common.ForgeMod.ENTITY_REACH.get());
        for (float pitch : new float[] {55.0F, -35.0F}) {
            p.setXRot(pitch);
            var hit = CombatEvents.classicSweep(p, reach, 4, 0);
            h.assertTrue(hit.contains(ahead), "Aimed " + pitch + ": the sweep stays flat and hits the zombie ahead");
            h.assertTrue(!hit.contains(walled), "Aimed " + pitch + ": not the one to the side behind a wall");
        }
        p.setXRot(0.0F);
        h.assertTrue(!CombatEvents.classicSweep(p, reach, 1, 0).contains(walled), "A quarter charge is narrow");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "forge")
    public static void morningStarTapWindowIsQuarterSecond(GameTestHelper h) {
        h.assertTrue(CombatEvents.morningStarQuarters(4, 40) == 0, "Released within 5 ticks: a tap");
        h.assertTrue(CombatEvents.morningStarQuarters(5, 40) == 1, "Just past it: at least a quarter-1 smash");
        h.assertTrue(CombatEvents.morningStarQuarters(20, 40) == 2 && CombatEvents.morningStarQuarters(80, 40) == 4, "Then by quarters");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "forge")
    public static void morningStarTapHitsWithoutFullCooldown(GameTestHelper h) {
        var p = player(h, "MorningTap");
        p.setItemSlot(EquipmentSlot.MAINHAND, weapon(WeaponKind.MORNING_STAR, WeaponTier.IRON));
        p.resetAttackStrengthTicker();
        var target = zombieAt(h, 1, 3);
        float strength = p.getAttackStrengthScale(0.5F);
        CombatEvents.handleControl(p, ModNetwork.MORNING_STAR, true);
        CombatEvents.handleControl(p, ModNetwork.MORNING_STAR, false);
        float dealt = 100 - target.getHealth();
        float expected = (float)p.getAttributeValue(Attributes.ATTACK_DAMAGE) * (0.2F + strength * strength * 0.8F);
        h.assertTrue(strength < 0.95F, "The swing was still cooling down: " + strength);
        h.assertTrue(dealt > 0.0F, "A tap right after a swing still hits");
        h.assertTrue(Math.abs(dealt - expected) < 0.01F, "Scaled like a vanilla swing: " + dealt + " vs " + expected);
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "forge")
    public static void bladeStaffSplashStopsAtWalls(GameTestHelper h) {
        var p = player(h, "StaffWall");
        p.setItemSlot(EquipmentSlot.MAINHAND, weapon(WeaponKind.BLADE_STAFF, WeaponTier.IRON));
        var struck = dummy(h, 2);
        var open = h.spawn(EntityType.ZOMBIE, new BlockPos(3, 1, 2));
        var walled = h.spawn(EntityType.ZOMBIE, new BlockPos(1, 1, 4));
        for (var z : new net.minecraft.world.entity.monster.Zombie[] {open, walled}) {
            z.setNoAi(true);
            z.getAttribute(Attributes.ARMOR).setBaseValue(0);
            z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
            z.setHealth(100);
        }
        // A stone wall between the struck zombie and the one 2 blocks behind it.
        for (int x = 0; x <= 2; x++) for (int y = 1; y <= 2; y++)
            h.setBlock(new BlockPos(x, y, 3), net.minecraft.world.level.block.Blocks.STONE);
        struck.hurt(p.damageSources().playerAttack(p), 4);
        h.assertTrue(struck.getHealth() < 100, "The struck zombie is hit");
        h.assertTrue(open.getHealth() < 100, "The splash hits a zombie in the open: " + open.getHealth());
        h.assertTrue(walled.getHealth() == 100, "The splash does not pass through the wall: " + walled.getHealth());
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "forge", timeoutTicks = 60)
    public static void electricChainLightningHops(GameTestHelper h) {
        var p = player(h, "ChainLightning");
        var blade = weapon(WeaponKind.SCIMITAR, WeaponTier.ELECTRIC_DRAGONBONE);
        p.setItemSlot(EquipmentSlot.MAINHAND, blade);
        var first = dummy(h, 2);
        var second = h.spawn(EntityType.ZOMBIE, new BlockPos(3, 1, 2));
        var third = h.spawn(EntityType.ZOMBIE, new BlockPos(5, 1, 2));
        for (var z : new net.minecraft.world.entity.monster.Zombie[] {second, third}) {
            z.setNoAi(true);
            z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
            z.setHealth(100);
        }
        var hops = ChainLightning.strike(p, first);
        h.assertTrue(hops.size() == 3 && hops.get(0) == first && hops.get(1) == second && hops.get(2) == third,
            "Lightning hops from the target to the nearest enemies in turn: " + hops.size());
        h.assertTrue(Math.abs(first.getHealth() - 95) < .01F && Math.abs(second.getHealth() - 96) < .01F
            && Math.abs(third.getHealth() - 97) < .01F, "5, 4, 3 damage per hop, through armor: "
                + first.getHealth() + " " + second.getHealth() + " " + third.getHealth());
        h.assertTrue(p.getHealth() == p.getMaxHealth(), "The wielder is never struck");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "forge")
    public static void dragonforgeKeepsWeaponData(GameTestHelper h) {
        if (!net.minecraftforge.fml.ModList.get().isLoaded("iceandfire")) { h.succeed(); return; }
        var core = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(
            new net.minecraft.resources.ResourceLocation("iceandfire", "dragonforge_fire_core"));
        h.setBlock(new BlockPos(1, 1, 1), core);
        var forge = (net.minecraft.world.Container)h.getBlockEntity(new BlockPos(1, 1, 1));
        var claws = weapon(WeaponKind.CLAWS, WeaponTier.DRAGONBONE);
        claws.setHoverName(Component.literal("Old Friend"));
        claws.enchant(Enchantments.SHARPNESS, 3);
        claws.setDamageValue(claws.getMaxDamage() / 2);
        forge.setItem(0, claws);
        forge.setItem(1, new ItemStack(net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(
            new net.minecraft.resources.ResourceLocation("iceandfire", "fire_dragon_blood"))));
        try {
            forge.getClass().getMethod("smeltItem").invoke(forge);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException(error);
        }
        ItemStack out = forge.getItem(2);
        h.assertTrue(out.getItem() == ModItems.get(WeaponKind.CLAWS, WeaponTier.FLAMED_DRAGONBONE).get(),
            "The Dragonforge upgrades the claws: " + out);
        h.assertTrue(out.getHoverName().getString().equals("Old Friend"), "Name kept");
        h.assertTrue(net.minecraft.world.item.enchantment.EnchantmentHelper.getItemEnchantmentLevel(Enchantments.SHARPNESS, out) == 3,
            "Enchantments kept");
        h.assertTrue(Math.abs((float)out.getDamageValue() / out.getMaxDamage() - 0.5F) < 0.01F, "Proportional wear kept");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "forge")
    public static void customMaterialsRegisterAndCraft(GameTestHelper h) {
        var custom = WeaponTier.activeValues().stream().filter(WeaponTier::custom).toList();
        if (custom.isEmpty()) { h.succeed(); return; } // only when a materials file lists some
        for (WeaponTier tier : custom) {
            for (WeaponKind kind : WeaponKind.values()) {
                var item = (ArsenalWeaponItem)ModItems.get(kind, tier).get();
                h.assertTrue(item.tier() == tier && item.kind() == kind, "Registered " + kind + " " + tier.id);
                if (kind == WeaponKind.LINKED_CLAWS) continue;
                var stack = new ItemStack(item);
                h.assertTrue(stack.getHoverName().getString().contains(tier.displayName()), "Named after the material: " + stack.getHoverName().getString());
                h.assertTrue(stack.getMaxDamage() == tier.material.getUses(), "Durability from the entry");
                var recipe = h.getLevel().getRecipeManager().byKey(new net.minecraft.resources.ResourceLocation(
                    ArsenalMod.MOD_ID, "custom/" + kind.id + "_" + tier.id));
                h.assertTrue(recipe.isPresent(), "Generated recipe for " + kind.id + "_" + tier.id);
                h.assertTrue(recipe.get().getResultItem(h.getLevel().registryAccess()).getItem() == item, "Recipe makes the custom weapon");
                h.assertTrue(recipe.get().getIngredients().stream().noneMatch(i -> i.test(new ItemStack(Items.IRON_INGOT))
                    || i.test(new ItemStack(Items.IRON_BLOCK))), "Iron is swapped for the custom ingredient");
            }
        }
        h.succeed();
    }

    private PortedRulesGameTests() {}
}
