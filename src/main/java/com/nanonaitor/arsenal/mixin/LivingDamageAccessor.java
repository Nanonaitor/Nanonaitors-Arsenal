package com.nanonaitor.arsenal.mixin;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
@Mixin(LivingEntity.class)
public interface LivingDamageAccessor {
    @Accessor("lastHurt") float arsenal$getLastHurt();
    @Accessor("lastHurt") void arsenal$setLastHurt(float value);
    /** Game tests: a fake player is never ticked, so its attack cooldown is set directly. */
    @Accessor("attackStrengthTicker") void arsenal$setAttackStrengthTicker(int value);
}
