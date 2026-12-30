package com.overpoweredmobs.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.overpoweredmobs.CavalryHelper;
import com.overpoweredmobs.OverpoweredMobs;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(RangedBowAttackGoal.class)
public class SkeletonBowCooldownMixin {
    private static final int BOW_DRAW_TICKS = 20;

    @Shadow @Final private Monster mob;

    // Read the live setting after each shot, preserving the active draw and vanilla difficulty interval.
    @ModifyExpressionValue(method = "tick", at = @At(value = "FIELD",
        target = "Lnet/minecraft/world/entity/ai/goal/RangedBowAttackGoal;attackIntervalMin:I"))
    private int scaleBoostedBowCooldown(int vanillaInterval) {
        if (!(mob instanceof AbstractSkeleton) || !mob.entityTags().contains(OverpoweredMobs.BOOSTED_TAG)) {
            return vanillaInterval;
        }
        double multiplier = OverpoweredMobs.getConfig().getRangedAttackSpeedMultiplier();
        int totalAttackTicks = BOW_DRAW_TICKS + vanillaInterval;
        return Math.max(1, (int) Math.round(totalAttackTicks / multiplier) - BOW_DRAW_TICKS);
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/ai/navigation/PathNavigation;moveTo(Lnet/minecraft/world/entity/Entity;D)Z"))
    private boolean letMountNavigate(PathNavigation navigation, Entity target, double speed, Operation<Boolean> original) {
        if (mob.getVehicle() instanceof Mob mount && CavalryHelper.isCavalryMount(mount)) return false;
        return original.call(navigation, target, speed);
    }
}
