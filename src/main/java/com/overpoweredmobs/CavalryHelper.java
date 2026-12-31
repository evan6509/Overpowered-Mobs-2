package com.overpoweredmobs;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.equine.SkeletonHorse;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.equine.AbstractHorse;

public final class CavalryHelper {
    // Only newly generated horsemen have known provenance. Old and /opm cavalry
    // horses can be player property, so the generic mount tag alone never expires them.
    static final String NATURAL_HORSE_TAG = "opm_natural_horse";

    private CavalryHelper() {}

    private static boolean claimed(SkeletonHorse horse) {
        return horse.isTrap() || horse.isPersistenceRequired() || horse.isLeashed() || horse.isPassenger()
            || horse.getOwnerReference() != null || horse.hasCustomName()
            || horse.getFirstPassenger() instanceof Player
            || !horse.getItemBySlot(EquipmentSlot.SADDLE).isEmpty()
            || !horse.getItemBySlot(EquipmentSlot.BODY).isEmpty();
    }

    private static boolean unclaimed(SkeletonHorse horse) {
        return horse.entityTags().contains(NATURAL_HORSE_TAG) && isCavalryMount(horse) && !claimed(horse);
    }

    public static boolean naturalHorseman(Mob rider) {
        return rider instanceof AbstractSkeleton && rider.getVehicle() instanceof SkeletonHorse horse
            && unclaimed(horse) && !rider.isLeashed() && !rider.isPersistenceRequired()
            && (!rider.hasCustomName() || MobSpawnHelper.hasGeneratedName(rider));
    }

    public static boolean abandonedHorse(Mob mount) {
        return mount instanceof SkeletonHorse horse && !horse.isVehicle() && unclaimed(horse);
    }

    public static boolean attachRider(Mob rider, Mob mount) {
        if (OverpoweredMobs.isExcludedMob(rider.getType()) || OverpoweredMobs.isExcludedMob(mount.getType())) return false;
        if (!rider.startRiding(mount)) return false;

        // Untamed horses can run their bucking goal and eject even mob passengers.
        if (mount instanceof AbstractHorse horse) horse.setTamed(true);
        markChickenJockey(mount);

        syncMount(mount);
        syncRider(rider, mount);
        mount.positionRider(rider);
        ensureGoal(rider, mount);
        return true;
    }

    public static void tick(Mob mob) {
        if (OverpoweredMobs.isExcludedMob(mob.getType())) return;
        if (isCavalryMount(mob)) {
            if (mob.level() instanceof ServerLevel) {
                if (mob instanceof SkeletonHorse horse && horse.entityTags().contains(NATURAL_HORSE_TAG)
                    && claimed(horse)) horse.removeTag(NATURAL_HORSE_TAG);
                // Remove stopped goals too. A loaded mount otherwise owns its old rider indefinitely.
                mob.getGoalSelector().removeAllGoals(goal -> goal instanceof CavalryAIGoal cavalry && !cavalry.attached());
            }
            // Repair saved mounts even after their rider has died or dismounted.
            markChickenJockey(mob);
            syncMount(mob);
        }

        if (!mob.isAlive() || !(mob.getVehicle() instanceof Mob mount)
            || !isCavalryMount(mount)) return;

        if (mob.level() instanceof ServerLevel) ensureGoal(mob, mount);
        syncRider(mob, mount);
    }

    public static boolean isCavalryMount(Mob mount) {
        if (OverpoweredMobs.isExcludedMob(mount.getType())) return false;
        // Passenger links are vanilla synchronized data; scoreboard tags are server-only.
        if (!(mount.level() instanceof ServerLevel)) return mount.getFirstPassenger() instanceof Mob;
        return mount.entityTags().contains(OverpoweredMobs.CAVALRY_MOUNT_TAG);
    }

    private static void markChickenJockey(Mob mount) {
        if (mount instanceof Chicken chicken
            && mount.level() instanceof ServerLevel
            && mount.entityTags().contains(OverpoweredMobs.CAVALRY_MOUNT_TAG)) {
            // Vanilla persists this flag, disables egg laying, and permits natural despawning.
            chicken.setChickenJockey(true);
        }
    }

    private static void ensureGoal(Mob rider, Mob mount) {
        var goals = mount.getGoalSelector();
        for (var wrapped : goals.getAvailableGoals()) {
            if (wrapped.getGoal() instanceof CavalryAIGoal cavalry && cavalry.isFor(rider)) return;
        }
        goals.removeAllGoals(goal -> goal instanceof CavalryAIGoal);
        goals.addGoal(1, new CavalryAIGoal(rider, mount));
    }

    private static void syncMount(Mob mount) {
        float mountYaw = Mth.wrapDegrees(mount.getYRot());
        mount.setYBodyRot(mountYaw);
        mount.setYHeadRot(mountYaw);
        // Vanilla already normalized these before our post-AI rotation change.
        mount.yBodyRotO = mountYaw - Mth.wrapDegrees(mountYaw - mount.yBodyRotO);
        mount.yHeadRotO = mountYaw - Mth.wrapDegrees(mountYaw - mount.yHeadRotO);
    }

    private static void syncRider(Mob rider, Mob mount) {
        if (!rider.getNavigation().isDone()) rider.getNavigation().stop();
        float mountYaw = Mth.wrapDegrees(mount.getYRot());
        rider.setYRot(mountYaw);
        rider.setYBodyRot(mountYaw);
        rider.setYHeadRot(mountYaw);
        rider.setXRot(mount.getXRot());
        // Copy the mount's previous rotation as well as its current rotation.
        // The rider's own AI/network interpolation must not introduce a second turn.
        rider.yRotO = mountYaw - Mth.wrapDegrees(mountYaw - mount.yRotO);
        rider.yBodyRotO = mountYaw - Mth.wrapDegrees(mountYaw - mount.yBodyRotO);
        rider.yHeadRotO = mountYaw - Mth.wrapDegrees(mountYaw - mount.yHeadRotO);
        rider.xRotO = mount.xRotO;
    }
}
