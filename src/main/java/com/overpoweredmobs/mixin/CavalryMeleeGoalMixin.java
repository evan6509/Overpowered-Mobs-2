package com.overpoweredmobs.mixin;

import com.overpoweredmobs.CavalryHelper;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.level.pathfinder.Path;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MeleeAttackGoal.class)
public class CavalryMeleeGoalMixin {
    @Shadow @Final protected PathfinderMob mob;
    @Shadow private Path path;
    @Shadow private int ticksUntilNextPathRecalculation;

    @Unique
    private boolean opmMounted() {
        return mob.getVehicle() instanceof Mob mount && CavalryHelper.isCavalryMount(mount);
    }

    // The mount owns both the initial path and subsequent movement. A rider can
    // keep attacking even when its own navigation is intentionally idle.
    @Inject(method = {"canUse", "canContinueToUse"}, at = @At("HEAD"), cancellable = true)
    private void followMount(CallbackInfoReturnable<Boolean> cir) {
        if (!opmMounted()) return;
        path = null;
        var target = mob.getTarget();
        cir.setReturnValue(target != null && target.isAlive() && target.level() == mob.level()
            && mob.isWithinHome(target.blockPosition()));
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void leaveMovementToMount(CallbackInfo ci) {
        // Vanilla decrements this before testing for zero. Its independent attack
        // timer, line of sight and reach checks still run on every tick.
        if (opmMounted()) ticksUntilNextPathRecalculation = 2;
    }
}
