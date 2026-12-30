package com.overpoweredmobs;

import com.overpoweredmobs.config.OverpoweredConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.particles.ParticleTypes;

import java.util.EnumSet;
import java.util.Set;

public class EndermanTeleportStrikeGoal extends Goal {
    private static final double LANDING_MIN_RANGE = 1.5;
    private static final double LANDING_MAX_RANGE = 2.5;
    private static final double STRIKE_RANGE = 3.5;

    private final Monster enderman;
    private long nextStrikeTick;

    public EndermanTeleportStrikeGoal(Monster enderman) {
        this.enderman = enderman;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        OverpoweredConfig config = OverpoweredMobs.getConfig();
        if (!config.isEnableEndermanTeleportStrike()) return false;
        if (!(enderman.level() instanceof ServerLevel level)) return false;
        // Goal selectors do not poll canUse on every server tick.
        if (level.getGameTime() < nextStrikeTick) return false;

        LivingEntity target = enderman.getTarget();
        if (target == null || !target.isAlive() || target.level() != level) return false;

        double distance = enderman.distanceToSqr(target);
        double min = config.getEndermanTeleportMinRange();
        double max = config.getEndermanTeleportMaxRange();
        return distance >= min * min && distance <= max * max;
    }

    @Override
    public boolean canContinueToUse() {
        return false;
    }

    @Override
    public void start() {
        OverpoweredConfig config = OverpoweredMobs.getConfig();
        if (!(enderman.level() instanceof ServerLevel level)) return;
        LivingEntity target = enderman.getTarget();
        if (target == null || !target.isAlive() || target.level() != level) return;
        nextStrikeTick = level.getGameTime() + config.getEndermanTeleportCooldown();

        Vec3 destination = findDestination(level, target);
        if (destination == null) return;

        level.sendParticles(ParticleTypes.PORTAL,
            enderman.getX(), enderman.getY() + 0.8, enderman.getZ(),
            20, 0.4, 0.8, 0.4, 0.2);
        level.playSound(null, enderman.getX(), enderman.getY(), enderman.getZ(),
            SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.0f, 1.0f);

        boolean teleported = enderman.teleportTo(level, destination.x, destination.y, destination.z,
            Set.of(), enderman.getYRot(), enderman.getXRot(), false);
        if (!teleported) return;

        level.sendParticles(ParticleTypes.PORTAL,
            enderman.getX(), enderman.getY() + 0.8, enderman.getZ(),
            20, 0.4, 0.8, 0.4, 0.2);
        level.playSound(null, enderman.getX(), enderman.getY(), enderman.getZ(),
            SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.0f, 1.0f);
        if (enderman.distanceToSqr(target) <= STRIKE_RANGE * STRIKE_RANGE
            && enderman.hasLineOfSight(target)) {
            enderman.doHurtTarget(level, target);
        }
    }

    private Vec3 findDestination(ServerLevel level, LivingEntity target) {
        AABB currentBox = enderman.getBoundingBox();

        for (int attempt = 0; attempt < 12; attempt++) {
            double angle = enderman.getRandom().nextDouble() * Math.PI * 2.0;
            double distance = LANDING_MIN_RANGE
                + enderman.getRandom().nextDouble() * (LANDING_MAX_RANGE - LANDING_MIN_RANGE);
            double x = target.getX() + Math.cos(angle) * distance;
            double y = target.getY();
            double z = target.getZ() + Math.sin(angle) * distance;
            BlockPos feet = BlockPos.containing(x, y, z);
            BlockPos floor = feet.below();
            AABB destinationBox = currentBox.move(x - enderman.getX(), y - enderman.getY(), z - enderman.getZ());
            // Check the whole landing area before reading blocks, which can load chunks.
            // Collision checks only enforce the border near the mob's current position.
            if (!level.hasChunksAt(
                BlockPos.containing(destinationBox.minX, destinationBox.minY - 1.0, destinationBox.minZ),
                BlockPos.containing(destinationBox.maxX, destinationBox.maxY, destinationBox.maxZ))
                || !level.getWorldBorder().isWithinBounds(destinationBox)) {
                continue;
            }
            if (!level.getBlockState(feet).isAir()
                || !level.getBlockState(feet.above()).isAir()
                || !level.getBlockState(floor).entityCanStandOnFace(level, floor, enderman, Direction.UP)) {
                continue;
            }

            if (level.noCollision(enderman, destinationBox) && !level.containsAnyLiquid(destinationBox)) {
                return new Vec3(x, y, z);
            }
        }
        return null;
    }
}
