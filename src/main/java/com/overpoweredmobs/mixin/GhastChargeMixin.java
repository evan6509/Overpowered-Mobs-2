package com.overpoweredmobs.mixin;

import com.overpoweredmobs.OverpoweredMobs;

import net.minecraft.world.entity.monster.Ghast;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(targets = "net.minecraft.world.entity.monster.Ghast$GhastShootFireballGoal")
public class GhastChargeMixin {

    @Shadow
    public int chargeTime;

    @Shadow
    @Final
    private Ghast ghast;

    @Unique
    private double opmCarry;

    @Unique
    private double opmRate;

    @Inject(method = "start", at = @At("HEAD"))
    private void resetCharge(CallbackInfo ci) {
        opmCarry = 0;
    }

    // The second 10 is the vanilla visual check, after the sound and shot checks.
    // Include the sound tick so even the fastest shots have a visible warning.
    @ModifyConstant(method = "tick", constant = @Constant(intValue = 10, ordinal = 1))
    private int includeWarningTick(int threshold) {
        return ghast.entityTags().contains(OverpoweredMobs.BOOSTED_TAG) ? threshold - 1 : threshold;
    }

    // The second unit step is vanilla's decay on loss of sight. Repeatedly
    // crossing the warning threshold must not bank progress for a later volley.
    @ModifyConstant(method = "tick", constant = @Constant(intValue = 1, ordinal = 1))
    private int clearInterruptedProgress(int decrement) {
        opmCarry = 0;
        return decrement;
    }

    @ModifyConstant(method = "tick", constant = @Constant(intValue = 1, ordinal = 0))
    private int scaleChargeStep(int increment) {
        if (!ghast.entityTags().contains(OverpoweredMobs.BOOSTED_TAG)) return increment;

        // Vanilla requires two distinct equality events per 60 units of progress.
        // Keep unused units (or debt for leaving 10) across both boundaries.
        double rate = Math.min(30.0, OverpoweredMobs.getConfig().getRangedAttackSpeedMultiplier());
        if (opmRate != rate) {
            opmRate = rate;
            opmCarry = 0;
        }
        double available = rate + opmCarry;
        int boundary = chargeTime < 10 ? 10 : 20;
        int step = Math.clamp((int) Math.floor(available + 1.0e-9), chargeTime == 10 ? 1 : 0, boundary - chargeTime);
        opmCarry = available - step;
        return step;
    }
}
