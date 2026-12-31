package com.overpoweredmobs.mixin;

import com.overpoweredmobs.OverpoweredMobs;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.animal.rabbit.Rabbit;
import net.minecraft.world.level.ServerLevelAccessor;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Rabbit.class)
public class RabbitMixin {

    @Shadow
    private void setVariant(Rabbit.Variant variant) {
        throw new AssertionError();
    }

    @Inject(method = "finalizeSpawn", at = @At("RETURN"))
    private void onFinalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, SpawnGroupData data, CallbackInfoReturnable<SpawnGroupData> cir) {
        ensureEvilVariant();
    }

    // Breeding and saved entities bypass finalizeSpawn.
    @Inject(method = "aiStep", at = @At("HEAD"))
    private void onRabbitAi(CallbackInfo ci) {
        ensureEvilVariant();
    }

    @Unique
    private void ensureEvilVariant() {
        Rabbit rabbit = (Rabbit) (Object) this;
        if (rabbit.level() instanceof ServerLevel && rabbit.getVariant() != Rabbit.Variant.EVIL
            && OverpoweredMobs.getConfig().isEnableEvilBunnies()) {
            setVariant(Rabbit.Variant.EVIL);
        }
    }
}
