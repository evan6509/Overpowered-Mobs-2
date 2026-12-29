package com.overpoweredmobs.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.overpoweredmobs.EndermanAggroGoal;
import com.overpoweredmobs.EndermanTeleportStrikeGoal;
import com.overpoweredmobs.MinecraftCompat;
import com.overpoweredmobs.OverpoweredMobs;
import com.overpoweredmobs.config.OverpoweredConfig;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = MinecraftCompat.ENDERMAN)
public abstract class EndermanMixin extends Monster {

    @Unique private EndermanAggroGoal opmAutomatic;
    @Shadow private boolean isBeingStaredBy(Player player) { throw new AssertionError(); }
    @Shadow public abstract boolean hasBeenStaredAt();

    protected EndermanMixin(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Inject(method = "registerGoals", at = @At("TAIL"))
    private void addEndermanGoals(CallbackInfo ci) {
        goalSelector.addGoal(1, new EndermanTeleportStrikeGoal(this));
        // Run ahead of vanilla stare-based targeting; install for every Enderman,
        // including unboosted mobs and entities loaded from saved chunks.
        opmAutomatic = new EndermanAggroGoal(this);
        targetSelector.addGoal(0, opmAutomatic);
    }

    // Never turn automatic pursuit into saved vanilla anger. Real damage, stares and
    // existing anger retain vanilla timers, even when automatic aggression is disabled.
    @WrapWithCondition(method = "aiStep", at = @At(value = "INVOKE", target = MinecraftCompat.ANGER_UPDATE))
    private boolean updateRealAnger(@Coerce Object enderman, ServerLevel level, boolean refresh) {
        if (!(getTarget() instanceof Player player) || opmAutomatic == null || !opmAutomatic.owns(player)) return true;
        return ((NeutralMob) enderman).isAngry() || getLastHurtByMob() == player || hasBeenStaredAt()
            || (player.level() == level && isBeingStaredBy(player));
    }

    @Inject(method = "isSensitiveToWater", at = @At("HEAD"), cancellable = true)
    private void onIsSensitiveToWater(CallbackInfoReturnable<Boolean> cir) {
        OverpoweredConfig config = OverpoweredMobs.getConfig();
        if (config.isEnableWaterEndermen()) {
            cir.setReturnValue(false);
        }
    }
}
