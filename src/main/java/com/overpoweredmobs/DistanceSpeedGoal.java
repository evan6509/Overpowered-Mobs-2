package com.overpoweredmobs;

import com.overpoweredmobs.config.OverpoweredConfig;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;

public class DistanceSpeedGoal extends Goal {
    private static final Identifier SPEED_MODIFIER_ID =
        Identifier.fromNamespaceAndPath(OverpoweredMobs.MOD_ID, "distance_speed");
    private static final double TICKS_PER_SECOND = 20.0;
    private static final double SMOOTHING = 0.15;

    private final Mob mob;
    private final double referenceSpeed;
    private double currentModifier;
    private int sampleTick = -1;
    private double distanceSquared = -1;
    private static final double EPSILON = 1.0e-6;

    @SuppressWarnings("unchecked")
    public DistanceSpeedGoal(Mob mob) {
        this.mob = mob;
        referenceSpeed = DefaultAttributes.getSupplier((EntityType<? extends LivingEntity>) mob.getType())
            .getBaseValue(Attributes.MOVEMENT_SPEED);
    }

    @Override
    public boolean canUse() {
        return mob.isAlive() && referenceSpeed > 0 && OverpoweredMobs.getConfig().isEnableDistanceSpeed()
            && mob.level() instanceof ServerLevel level && sampleDistance(level) >= 0;
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    @Override
    public void tick() {
        if (!canUse()) return;
        OverpoweredConfig config = OverpoweredMobs.getConfig();
        double range = config.getAggroSlowRange();
        double targetMps = distanceSquared >= range * range ? config.getAggroFarSpeed() : config.getAggroCloseSpeed();
        var speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return;

        // Normalize against vanilla speed so configured boosts and potion effects still apply.
        double target = targetMps / TICKS_PER_SECOND / referenceSpeed - 1.0;
        double delta = target - currentModifier;
        currentModifier = Math.abs(delta) < EPSILON ? target : currentModifier + delta * SMOOTHING;
        var previous = speed.getModifier(SPEED_MODIFIER_ID);
        if (previous != null && previous.amount() == currentModifier) return;
        speed.addOrUpdateTransientModifier(new AttributeModifier(
            SPEED_MODIFIER_ID, currentModifier, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    @Override
    public void stop() {
        var speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.removeModifier(SPEED_MODIFIER_ID);
        currentModifier = 0.0;
        sampleTick = -1;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    // Cache a number, never a player reference, across goal selection and this tick.
    private double sampleDistance(ServerLevel level) {
        if (sampleTick == mob.tickCount) return distanceSquared;
        sampleTick = mob.tickCount;
        double followRange = mob.getAttributeValue(Attributes.FOLLOW_RANGE);
        double searchRange = Math.max(OverpoweredMobs.getConfig().getAggroSlowRange() + 10.0, followRange);
        Player nearest = level.getNearestPlayer(mob, searchRange);
        distanceSquared = nearest == null ? -1 : mob.distanceToSqr(nearest);
        return distanceSquared;
    }
}
