package com.overpoweredmobs.bench;

import com.google.gson.Gson;
import com.overpoweredmobs.CavalryAIGoal;
import com.overpoweredmobs.CavalryHelper;
import com.overpoweredmobs.DistanceSpeedGoal;
import com.overpoweredmobs.EndermanTeleportStrikeGoal;
import com.overpoweredmobs.EquipmentHelper;
import com.overpoweredmobs.MobSpawnHelper;
import com.overpoweredmobs.OverpoweredMobs;
import com.overpoweredmobs.PinataLifetime;
import com.overpoweredmobs.config.OverpoweredConfig;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ConversionParams;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.animal.equine.SkeletonHorse;
import net.minecraft.world.entity.animal.rabbit.Rabbit;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.piglin.PiglinAi;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;

/** Drive actual transformed goals synchronously in the disposable packaged-JAR arena. */
final class RegressionCheck {
    private final GameTestHelper test;
    private final ServerPlayer player;
    private final ServerLevel level;
    private final BlockPos center;

    private RegressionCheck(GameTestHelper test, ServerPlayer player, BlockPos center) {
        this.test = test;
        this.player = player;
        this.level = test.getLevel();
        this.center = center;
    }

    static void run(GameTestHelper test, ServerPlayer player, BlockPos center) {
        var saved = OverpoweredMobs.getConfig();
        try {
            var checks = new RegressionCheck(test, player, center);
            checks.persistence();
            checks.cureEquipment();
            checks.distanceSpeed();
            checks.piglins();
            checks.horsemen();
            checks.melee("zombie", "chicken");
            checks.melee("wither_skeleton", "ghast");
            checks.melee("skeleton", "skeleton_horse");
            checks.endermen();
            checks.ghasts();
            checks.vibrations();
            boolean rejected = false;
            try {
                PathTypeCheck.requireMatch(center, PathType.OPEN, PathType.BLOCKED);
            } catch (IllegalStateException expected) {
                rejected = true;
            }
            test.assertTrue(rejected, "Path verifier accepted a deliberate mismatch");
            System.out.println("OPM regression checks passed");
        } finally {
            OverpoweredMobs.setConfig(saved);
        }
    }

    private static void config(String json) {
        OverpoweredMobs.setConfig(new Gson().fromJson(json, OverpoweredConfig.class));
    }

    private void persistence() {
        config("{\"testMode\":true}");
        Mob full = ServerBench.create("zombie", 1);
        for (int i = 0; i < Entity.MAX_ENTITY_TAG_COUNT; i++) full.addTag("t" + i);
        full.setHealth(2);
        for (int i = 0; i < 5; i++) MobSpawnHelper.initialize(full, level);
        test.assertTrue(full.getHealth() == 2 && full.getMainHandItem().isEmpty() && !full.isPassenger(),
            "Saturated tags caused repeated initialization");

        for (boolean named : new boolean[]{false, true}) {
            Mob zombie = ServerBench.create("zombie_villager", 2);
            if (named) zombie.setCustomName(Component.literal("Saved name"));
            zombie.addTag("keep");
            OverpoweredMobs.applyBoosts(zombie);
            OverpoweredMobs.applyElite(zombie);
            var villager = zombie.convertTo(EntityTypes.VILLAGER, ConversionParams.single(zombie, false, false), v -> {});
            test.assertTrue(villager != null && villager.entityTags().equals(java.util.Set.of("keep"))
                && (named ? Component.literal("Saved name").equals(villager.getCustomName()) : !villager.hasCustomName()),
                "Cure leaked combat state or lost player data");
            var reloaded = EntityTypes.VILLAGER.create(level, EntitySpawnReason.LOAD);
            reloaded.restoreFrom(villager);
            villager.discard();
            test.assertTrue(reloaded.entityTags().equals(java.util.Set.of("keep")), "Cured tags changed on reload");
        }

        Mob baby = ServerBench.create("zombie", 1);
        baby.addTag(OverpoweredMobs.PINATA_TAG);
        baby.addTag(OverpoweredMobs.HORDE_TAG);
        ((PinataLifetime) baby).opm$setPinataAgeTicks(598);
        var drowned = baby.convertTo(EntityTypes.DROWNED, ConversionParams.single(baby, false, false), d -> {});
        Mob restored = EntityTypes.DROWNED.create(level, EntitySpawnReason.LOAD);
        restored.restoreFrom(drowned);
        drowned.discard();
        restored.setNoAi(true);
        restored.tick();
        test.assertTrue(!restored.isRemoved() && ((PinataLifetime) restored).opm$getPinataAgeTicks() == 599,
            "Conversion/save lost piñata age");
        restored.tick();
        test.assertTrue(restored.isRemoved(), "Piñata survived 600 active ticks");

        Rabbit parent = (Rabbit) ServerBench.create("rabbit", 1);
        Rabbit child = parent.getBreedOffspring(level, parent);
        child.aiStep();
        int goals = child.getGoalSelector().getAvailableGoals().size();
        child.aiStep();
        test.assertTrue(child.getVariant() == Rabbit.Variant.EVIL && child.getGoalSelector().getAvailableGoals().size() == goals,
            "Bred rabbit missing or duplicating combat goals");
    }

    private void cureEquipment() {
        config("{\"testMode\":true,\"enableTotemSecondLife\":false,\"enableShieldGear\":false}");
        for (boolean legacy : new boolean[]{false, true}) {
            var zombie = equippedVillager(legacy);
            ItemStack shield = new ItemStack(Items.SHIELD);
            if (legacy) shield.setDamageValue(20);
            // Use vanilla's pickup path, including its choice of slot and drop chance.
            zombie.equipItemIfPossible(level, shield.copy());
            test.assertTrue(ItemStack.matches(zombie.getOffhandItem(), shield)
                && zombie.getDropChances().byEquipment(EquipmentSlot.OFFHAND) == 2,
                "Shield pickup did not produce a guaranteed offhand drop");
            assertCureDrop(zombie, shield);
        }

        config("{\"testMode\":true,\"enableTotemSecondLife\":false}");
        var current = equippedVillager(false);
        test.assertTrue(current.getOffhandItem().is(Items.SHIELD), "Generated shield missing");
        assertCureDrop(current, ItemStack.EMPTY);
        // Old generated shields have no ownership marker to distinguish them from pickups.
        assertCureDrop(equippedVillager(true), new ItemStack(Items.SHIELD));

        config("{\"testMode\":true}");
        var legacy = equippedVillager(true);
        test.assertTrue(legacy.getOffhandItem().is(Items.TOTEM_OF_UNDYING)
            && legacy.getEquipmentSlotForItem(legacy.getOffhandItem()) == EquipmentSlot.MAINHAND,
            "Expected a generated offhand totem that vanilla picks up in the main hand");
        test.assertTrue(legacy.getMainHandItem().is(Items.NETHERITE_SWORD)
            && legacy.getItemBySlot(EquipmentSlot.CHEST).is(Items.NETHERITE_CHESTPLATE),
            "Missing legacy sword or armor");
        legacy.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
        legacy.getMainHandItem().setDamageValue(20);
        assertCureDrop(legacy, new ItemStack(Items.IRON_BOOTS));

        // A config match alone cannot distinguish a normal sword from a player's.
        for (int sharpness : new int[]{0, 5, 10}) {
            String enchantments = sharpness == 0 ? "{}" : "{\"minecraft:sharpness\":" + sharpness + "}";
            config("{\"testMode\":true,\"defaults\":{\"weapon\":\"minecraft:iron_sword\","
                + "\"weaponEnchantments\":" + enchantments + "}}");
            var custom = equippedVillager(true);
            ItemStack sword = custom.getMainHandItem().copy();
            test.assertTrue(sword.is(Items.IRON_SWORD) && sword.isEnchanted() == (sharpness > 0),
                "Configured weapon missing");
            assertCureDrop(custom, sharpness <= 5 ? sword : ItemStack.EMPTY);
        }
    }

    private ZombieVillager equippedVillager(boolean legacy) {
        var original = EntityTypes.ZOMBIE_VILLAGER.create(level, EntitySpawnReason.COMMAND);
        original.setPos(player.position().add(0, 0, 3));
        original.setCustomName(Component.literal("Mira"));
        original.addTag("keep");
        OverpoweredMobs.applyBoosts(original);
        OverpoweredMobs.applyElite(original);
        EquipmentHelper.equipOPGear(original, level.registryAccess());
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (original.getItemBySlot(slot).isEmpty()) continue;
            test.assertTrue(original.getDropChances().byEquipment(slot) == 0, "Generated gear can drop " + slot);
            if (legacy) original.setDropChance(slot, 2);
        }
        return original;
    }

    private void assertCureDrop(ZombieVillager original, ItemStack expected) {
        var zombie = EntityTypes.ZOMBIE_VILLAGER.create(level, EntitySpawnReason.LOAD);
        zombie.restoreFrom(original);
        test.assertTrue(level.addFreshEntity(zombie), "Missing saved zombie villager");
        var area = zombie.getBoundingBox().inflate(1.5);
        zombie.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GOLDEN_APPLE));
        zombie.mobInteract(player, InteractionHand.MAIN_HAND);
        test.assertTrue(zombie.isConverting(), "Golden apple did not start cure");
        zombie.setVillagerConversionTime(1);
        zombie.tick();
        var villagers = level.getEntitiesOfClass(Villager.class, area);
        var drops = level.getEntitiesOfClass(ItemEntity.class, area);
        test.assertTrue(expected.isEmpty() ? drops.isEmpty()
            : drops.size() == 1 && ItemStack.matches(drops.getFirst().getItem(), expected),
            "Expected cure drop " + expected + ", got " + drops);
        test.assertTrue(villagers.size() == 1 && villagers.getFirst().entityTags().equals(java.util.Set.of("keep"))
            && Component.literal("Mira").equals(villagers.getFirst().getCustomName()), "Cure lost name or leaked tags");
        Villager cured = villagers.getFirst();
        var infected = cured.convertTo(EntityTypes.ZOMBIE_VILLAGER, ConversionParams.single(cured, false, false), v -> {});
        test.assertTrue(infected != null && infected.entityTags().equals(java.util.Set.of("keep")),
            "Reinfection inherited stale combat state");
        infected.discard();
        drops.forEach(Entity::discard);
    }

    private void distanceSpeed() {
        config("{}");
        Mob mob = ServerBench.create("zombie", 1);
        mob.setPos(player.position().add(12, 0, 0));
        var speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        var goal = new DistanceSpeedGoal(mob);
        for (int i = 0; i < 250; i++) {
            mob.tickCount++;
            goal.tick();
        }
        double far = speed.getValue();
        mob.getAttributes().getAttributesToSync().clear();
        for (int i = 0; i < 50; i++) {
            mob.tickCount++;
            goal.tick();
        }
        test.assertTrue(!mob.getAttributes().getAttributesToSync().contains(speed), "Steady speed still generated updates");
        mob.setPos(player.position());
        mob.tickCount++;
        goal.tick();
        test.assertTrue(speed.getValue() < far, "Speed did not react to a closer player");
        config("{\"enableDistanceSpeed\":false}");
        test.assertTrue(!goal.canContinueToUse(), "Distance goal ignored disable");
        goal.stop();
        test.assertTrue(!speed.hasModifier(Identifier.fromNamespaceAndPath("overpoweredmobs", "distance_speed")),
            "Speed modifier survived stop");
    }

    private static final class PiglinBehavior extends PiglinAi {
        static void finish(ServerLevel level, Piglin piglin) {
            stopHoldingOffHandItem(level, piglin, true);
        }
    }

    private void piglins() {
        for (boolean legacy : new boolean[]{false, true}) piglins(legacy);
    }

    private Piglin equipPiglin(boolean baby, boolean legacy) {
        Piglin piglin = (Piglin) ServerBench.create("piglin", 2);
        piglin.setBaby(baby);
        OverpoweredMobs.applyBoosts(piglin);
        EquipmentHelper.equipOPGear(piglin, level.registryAccess());
        if (!legacy) return piglin;
        OverpoweredMobs.applyElite(piglin);
        piglin.setDropChance(EquipmentSlot.MAINHAND, 2);
        piglin.setDropChance(EquipmentSlot.OFFHAND, 2);
        Piglin restored = EntityTypes.PIGLIN.create(level, EntitySpawnReason.LOAD);
        restored.restoreFrom(piglin);
        return restored;
    }

    private void piglins(boolean legacy) {
        config("{\"testMode\":true}");
        for (boolean baby : new boolean[]{false, true}) {
            Piglin piglin = equipPiglin(baby, legacy);
            PiglinBehavior.finish(level, piglin);
            test.assertTrue(piglin.getOffhandItem().is(Items.TOTEM_OF_UNDYING)
                && piglin.getMainHandItem().is(Items.NETHERITE_SWORD), "Piglin lost protected gear");
            piglin.hurtServer(level, piglin.damageSources().generic(), 10000);
            test.assertTrue(piglin.isAlive() && piglin.getOffhandItem().isEmpty(), "Piglin second life failed");
            if (baby) {
                piglin.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.GOLD_INGOT));
                PiglinBehavior.finish(level, piglin);
                test.assertTrue(piglin.getMainHandItem().is(Items.NETHERITE_SWORD) && piglin.getOffhandItem().isEmpty(),
                    "Baby threw away its weapon after admiring gold");
            }
        }
        config("{\"enableTotemSecondLife\":false,\"shieldChance\":1}");
        Piglin adult = equipPiglin(false, legacy);
        test.assertTrue(adult.getOffhandItem().is(Items.SHIELD), "Shield fixture missing");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GOLD_INGOT));
        PiglinAi.mobInteract(level, adult, player, InteractionHand.MAIN_HAND);
        test.assertTrue(adult.getOffhandItem().is(Items.GOLD_INGOT)
            && level.getEntitiesOfClass(ItemEntity.class, adult.getBoundingBox().inflate(4),
            drop -> drop.getItem().is(Items.SHIELD) || drop.getItem().is(Items.NETHERITE_SWORD)).isEmpty(),
            "Barter or admiration released protected equipment");
    }

    private void horsemen() {
        config("{\"testMode\":true}");
        var rider = EntityTypes.SKELETON.create(level, EntitySpawnReason.NATURAL);
        rider.setPos(Vec3.atBottomCenterOf(center.offset(-2, 2, 0)));
        MobSpawnHelper.initialize(rider, level);
        test.assertTrue(rider.getVehicle() instanceof SkeletonHorse && !rider.requiresCustomPersistence(),
            "Generated horseman was excluded from the cap");
        SkeletonHorse horse = (SkeletonHorse) rider.getVehicle();
        rider.setTarget(player);
        WrappedGoal cavalry = horse.getGoalSelector().getAvailableGoals().stream()
            .filter(g -> g.getGoal() instanceof CavalryAIGoal).findFirst().orElseThrow();
        cavalry.start();
        cavalry.tick();
        test.assertTrue(horse.getTargetUnchecked() == player, "Mount did not acquire target");

        WrappedGoal bow = rider.getGoalSelector().getAvailableGoals().stream()
            .filter(g -> g.getGoal() instanceof RangedBowAttackGoal).findFirst().orElseThrow();
        rider.setOnGround(true);
        bow.start();
        for (int i = 0; i < 12; i++) {
            bow.tick();
            test.assertTrue(rider.getNavigation().getPath() == null, "Mounted archer pathfinding was not suppressed");
        }
        bow.stop();
        rider.stopRiding();
        CavalryHelper.tick(horse);
        test.assertTrue(horse.getTargetUnchecked() == null && !horse.getGoalSelector().getAvailableGoals().contains(cavalry),
            "Dismount left stale rider or target");

        var replacement = EntityTypes.SKELETON.create(level, EntitySpawnReason.NATURAL);
        test.assertTrue(CavalryHelper.attachRider(replacement, horse), "Cannot replace rider");
        replacement.setTarget(player);
        var next = horse.getGoalSelector().getAvailableGoals().stream()
            .filter(g -> g.getGoal() instanceof CavalryAIGoal).findFirst().orElseThrow();
        next.start();
        next.tick();
        horse.setTarget(rider); // Another goal has taken ownership.
        replacement.discard();
        CavalryHelper.tick(horse);
        test.assertTrue(horse.getTargetUnchecked() == rider && !horse.getGoalSelector().getAvailableGoals().contains(next),
            "Death retained a goal or cleared an unrelated target");
        horse.setTarget(null);
        var copy = EntityTypes.SKELETON_HORSE.create(level, EntitySpawnReason.LOAD);
        copy.restoreFrom(horse);
        copy.setPos(player.position().add(160, 0, 0));
        copy.checkDespawn();
        test.assertTrue(copy.isRemoved(), "Unclaimed saved mount survived despawn distance");
        horse.setItemSlot(EquipmentSlot.SADDLE, new ItemStack(Items.SADDLE));
        CavalryHelper.tick(horse);
        horse.setItemSlot(EquipmentSlot.SADDLE, ItemStack.EMPTY);
        horse.setPos(player.position().add(160, 0, 0));
        horse.checkDespawn();
        test.assertTrue(!horse.isRemoved(), "Claimed horse was discarded");
        horse.discard();

        rider.setNoAi(true);
        rider.setNoGravity(true);
        rider.setPos(player.position().add(6, 2, 0));
        rider.setTarget(player);
        bow.start();
        int shots = 0;
        int last = 0;
        for (int tick = 1; tick <= 150 && shots < 3; tick++) {
            rider.tick();
            bow.tick();
            for (var arrow : level.getEntitiesOfClass(Arrow.class, rider.getBoundingBox().inflate(3))) {
                arrow.discard();
                if (shots > 0) {
                    int vanilla = level.getDifficulty() == net.minecraft.world.Difficulty.HARD ? 40 : 60;
                    int expected = shots == 1 ? Math.max(21, vanilla / 2) : vanilla;
                    test.assertTrue(tick - last == expected, "Bow interval " + (tick - last) + " expected " + expected);
                }
                if (++shots == 1) config("{\"rangedAttackSpeedMultiplier\":1}");
                last = tick;
            }
        }
        test.assertTrue(shots == 3, "Archer did not fire after dismount");
        bow.stop();
    }

    private void melee(String kind, String vehicle) {
        Mob rider = ServerBench.create(kind, 1);
        Mob mount = ServerBench.create(vehicle, 2);
        rider.addTag(OverpoweredMobs.BOOSTED_TAG);
        rider.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        mount.addTag(OverpoweredMobs.CAVALRY_MOUNT_TAG);
        mount.setPos(player.position().add(8, 0, 0));
        rider.setPos(mount.position());
        test.assertTrue(CavalryHelper.attachRider(rider, mount), "Missing melee pair " + kind);
        Mob target = ServerBench.create("cow", 3);
        target.setPos(player.position().add(-7, 0, 0));
        rider.setTarget(target);
        WrappedGoal melee = rider.getGoalSelector().getAvailableGoals().stream()
            .filter(g -> g.getGoal() instanceof MeleeAttackGoal).findFirst().orElseThrow();
        test.assertTrue(melee.canUse(), "Melee rider cannot start " + kind);
        melee.start();
        for (int tick = 0; tick < 40; tick++) {
            melee.tick();
            test.assertTrue(melee.canContinueToUse() && rider.getNavigation().getPath() == null,
                "Mounted melee requested a path or stopped " + kind);
        }
        float before = target.getHealth();
        target.setPos(rider.position().add(0.5, 0, 0));
        rider.getSensing().tick();
        melee.tick();
        test.assertTrue(target.getHealth() < before, "Mounted melee did not hit " + kind);
        melee.stop();
        rider.stopRiding();
        rider.setPos(player.position().add(-2, 0, 0));
        rider.setOnGround(true);
        target.setHealth(target.getMaxHealth());
        target.setPos(player.position().add(2, 0, 0));
        rider.setTarget(target);
        test.assertTrue(melee.canUse(), "Melee cannot resume on foot " + kind);
        melee.start();
        test.assertTrue(rider.getNavigation().getPath() != null, "Dismounted melee failed to navigate " + kind);
        melee.stop();
    }

    private void endermen() {
        config("{\"enableEndermanTeleportStrike\":false}");
        Mob enderman = ServerBench.create("enderman", 1);
        enderman.addTag(OverpoweredMobs.HORDE_TAG);
        enderman.setPos(player.position().add(-5, 0, 0));
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.CARVED_PUMPKIN));
        enderman.getRandom().setSeed(7);
        for (int tick = 0; tick < 100 && enderman.getTarget() == null; tick++) enderman.tick();
        test.assertTrue(enderman.getTarget() == player, "Automatic target missing");
        enderman.tick();
        test.assertTrue(!((NeutralMob) enderman).isAngry(), "Automatic target became persistent anger");
        player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        player.lookAt(EntityAnchorArgument.Anchor.EYES, enderman.getEyePosition());
        enderman.tick();
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.CARVED_PUMPKIN));
        enderman.tick();
        test.assertTrue(!((NeutralMob) enderman).isAngry(), "Passing glance created lasting anger");
        Mob fromSave = ServerBench.create("enderman", 2);
        fromSave.restoreFrom(enderman);
        test.assertTrue(!((NeutralMob) fromSave).isAngry(), "Passing glance survived save/reload");
        config("{\"enableAngryEndermen\":false}");
        for (int i = 0; i < 20; i++) enderman.tick();
        test.assertTrue(enderman.getTargetUnchecked() == null, "Enderman stayed hostile after disable");

        var strike = (EndermanTeleportStrikeGoal) enderman.getGoalSelector().getAvailableGoals().stream()
            .map(WrappedGoal::getGoal).filter(EndermanTeleportStrikeGoal.class::isInstance).findFirst().orElseThrow();
        ServerPlayer peer = ServerBench.addPeer();
        peer.teleportTo(player.getX(), player.getY(), player.getZ());
        enderman.setPos(player.position().add(-6, 0, 0));
        enderman.setTarget(peer);
        test.assertTrue(strike.canUse(), "Peer was not eligible before changing dimensions");
        test.assertTrue(peer.teleportTo(level.getServer().getLevel(Level.NETHER), peer.getX(), peer.getY(), peer.getZ(),
            java.util.Set.of(), 0, 0, false), "Peer did not change dimension");
        peer.hasChangedDimension();
        test.assertTrue(enderman.getTargetUnchecked() == peer && peer.level() != level, "Stale target fixture lost");
        test.assertTrue(!strike.canUse(), "Cross-dimension strike allowed");
        strike.start();
        enderman.setPos(player.position().add(-6, 0, 0));
        enderman.setTarget(player);
        test.assertTrue(strike.canUse(), "Cross-dimension target consumed cooldown");
        level.getServer().getPlayerList().remove(peer);
        config("{\"enableEndermanTeleportStrike\":false}");
        for (boolean stare : new boolean[]{true, false}) {
            Mob provoked = ServerBench.create("enderman", 1);
            provoked.addTag(OverpoweredMobs.HORDE_TAG);
            provoked.getRandom().setSeed(7);
            provoked.setPos(player.position().add(-5, 0, 0));
            for (int i = 0; i < 100 && provoked.getTarget() == null; i++) provoked.tick();
            test.assertTrue(provoked.getTarget() == player, "Missing automatic target for provocation control");
            if (stare) {
                player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                for (int i = 1; i <= 5; i++) {
                    player.lookAt(EntityAnchorArgument.Anchor.EYES, provoked.getEyePosition());
                    provoked.tick();
                    test.assertTrue(((NeutralMob) provoked).isAngry() == (i == 5), "Unexpected stare delay " + i);
                }
                player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.CARVED_PUMPKIN));
            } else {
                provoked.hurtServer(level, level.damageSources().playerAttack(player), 1);
                provoked.tick();
            }
            Mob restored = ServerBench.create("enderman", 2);
            restored.restoreFrom(provoked);
            test.assertTrue(((NeutralMob) restored).isAngry(), "Genuine anger lost across save");
        }
        player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
    }

    private void ghasts() {
        Ghast ghast = (Ghast) ServerBench.create("ghast", 4);
        ghast.addTag(OverpoweredMobs.BOOSTED_TAG);
        ghast.setPos(player.position().add(6, 1, 0));
        ghast.setTarget(player);
        ghast.setSilent(false);
        WrappedGoal shoot = ghast.getGoalSelector().getAvailableGoals().stream()
            .filter(g -> g.getGoal().getClass().getSimpleName().equals("GhastShootFireballGoal")).findFirst().orElseThrow();
        for (double speed : new double[]{0.1, 0.5, 1, 2, 3, 4, 10, 20, 100}) {
            config("{\"rangedAttackSpeedMultiplier\":" + speed + "}");
            int warnings = ServerBench.eventCount(1015);
            int launches = ServerBench.eventCount(1016);
            int interval = (int) (60 / Math.min(speed, 30));
            int last = 0;
            int shots = 0;
            boolean warned = false;
            shoot.start();
            for (int tick = 1; tick <= 3 * interval && shots < 3; tick++) {
                shoot.tick();
                warned |= ghast.isCharging();
                for (var ball : level.getEntitiesOfClass(LargeFireball.class, ghast.getBoundingBox().inflate(8))) {
                    ball.discard();
                    int first = Math.max(2, (int) Math.ceil(20 / speed));
                    test.assertTrue(warned && (shots == 0 ? tick == first : tick - last == interval),
                        "Ghast " + speed + " interval " + (tick - last) + " or missing telegraph");
                    warned = false;
                    last = tick;
                    shots++;
                }
            }
            shoot.stop();
            test.assertTrue(shots == 3 && !ghast.isCharging(), "Ghast cadence failed at " + speed);
            int warningCount = ServerBench.eventCount(1015) - warnings;
            int launchCount = ServerBench.eventCount(1016) - launches;
            test.assertTrue(warningCount == 3 && launchCount == 3,
                "Ghast events at " + speed + " warnings=" + warningCount + " launches=" + launchCount);
        }
        // At 10x a visible tick from charge 9 clips nine units at the warning.
        // Losing sight immediately afterwards must not bank that excess for a burst.
        config("{\"rangedAttackSpeedMultiplier\":10}");
        shoot.start();
        for (int i = 0; i < 12; i++) {
            ghast.setPos(player.position().add(6, 1, 0));
            shoot.tick();
            ghast.setPos(player.position().add(70, 1, 0));
            shoot.tick();
        }
        ghast.setPos(player.position().add(6, 1, 0));
        int last = 0;
        for (int i = 1; i <= 8; i++) {
            shoot.tick();
            for (var ball : level.getEntitiesOfClass(LargeFireball.class, ghast.getBoundingBox().inflate(8))) {
                ball.discard();
                test.assertTrue(i == (last == 0 ? 2 : 8), "Interrupted ghast banked excess shots");
                last = i;
            }
        }
        test.assertTrue(last == 8, "Ghast failed to reacquire target");
        shoot.stop();
    }

    private void vibrations() {
        config("{}");
        var warden = EntityTypes.WARDEN.create(level, EntitySpawnReason.COMMAND);
        warden.addTag(OverpoweredMobs.BOOSTED_TAG);
        warden.setPos(Vec3.atBottomCenterOf(center.offset(25, 1, 25)));
        test.assertTrue(level.addFreshEntity(warden), "Warden fixture missing");
        var advancement = level.getServer().getAdvancements().get(Identifier.withDefaultNamespace("adventure/avoid_vibration"));
        var progress = player.getAdvancements();
        progress.revoke(advancement, "avoid_vibration");
        player.setShiftKeyDown(true);
        level.gameEvent(player, GameEvent.STEP, center.above());
        test.assertTrue(!progress.getOrStartProgress(advancement).isDone(), "Out-of-range vibration awarded advancement");
        warden.setPos(Vec3.atBottomCenterOf(center.offset(25, 1, 0)));
        level.gameEvent(player, GameEvent.STEP, center.above());
        test.assertTrue(progress.getOrStartProgress(advancement).isDone(), "Extended listener did not validate in-range event");
        player.setShiftKeyDown(false);
        warden.discard();
    }
}
