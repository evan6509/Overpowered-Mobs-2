package com.overpoweredmobs.bench;

import com.overpoweredmobs.EndermanTeleportStrikeGoal;
import com.overpoweredmobs.OverpoweredMobs;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.nio.file.Path;
import java.util.List;

/** Runs in an isolated GameTest world with its own config and simulated server player. */
final class GameplayCheck {
    private GameplayCheck() {}

    static void run(GameTestHelper test, ServerPlayer player, BlockPos center) {
        var origin = FabricLoader.getInstance().getModContainer(OverpoweredMobs.MOD_ID).orElseThrow().getOrigin();
        test.assertTrue(origin.getPaths().equals(List.of(Path.of(System.getProperty("opm.bench.jar")))),
            "Expected the installable JAR, found " + origin.getPaths());
        var level = test.getLevel();
        // GameTest saves the arena on shutdown. Isolate retries from earlier drops and riders.
        for (var entity : level.getAllEntities()) {
            if (entity instanceof Mob || entity instanceof ItemEntity) entity.discard();
        }
        var commands = level.getServer().getCommands();
        var source = player.createCommandSourceStack();
        var admin = source.withPermission(PermissionSet.ALL_PERMISSIONS);
        var inventory = player.getInventory();
        inventory.clearContent();
        commands.performPrefixedCommand(source.withPermission(PermissionSet.NO_PERMISSIONS), "opm testsword");
        test.assertTrue(!inventory.contains(s -> s.is(Items.NETHERITE_SWORD)), "Unprivileged /opm succeeded");
        commands.performPrefixedCommand(admin, "opm testsword");
        test.assertTrue(inventory.contains(s -> s.is(Items.NETHERITE_SWORD)), "Missing test sword");
        for (int i = 0; i < inventory.getNonEquipmentItems().size(); i++) {
            inventory.setItem(i, new ItemStack(Items.STONE));
        }
        commands.performPrefixedCommand(admin, "opm testsword");
        var drops = level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(3),
            item -> item.getItem().is(Items.NETHERITE_SWORD) && !item.hasPickUpDelay());
        test.assertTrue(drops.size() == 1, "Expected one immediately collectible sword for a full inventory");

        commands.performPrefixedCommand(admin, "opm set zombie health 2.75");
        commands.performPrefixedCommand(admin, "opm reload");
        test.assertTrue(OverpoweredMobs.getConfig().getEffectiveFor("minecraft:zombie").healthMultiplier() == 2.75,
            "Zombie health setting did not survive reload");
        commands.performPrefixedCommand(admin.withPosition(Vec3.atBottomCenterOf(center.offset(2, 1, 0))),
            "opm cavalry skeleton chicken");
        test.assertTrue(level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(6),
            mob -> mob.entityTags().contains(OverpoweredMobs.CAVALRY_MOUNT_TAG)
                && mob.getFirstPassenger() instanceof Mob).size() == 1, "Missing cavalry pair");

        Mob zombie = spawn(test, "zombie", 0);
        Mob enderman = spawn(test, "enderman", 1);
        Creeper creeper = (Creeper) spawn(test, "creeper", 2);
        // Constructing a Warden also loads the mixin on its nested vibration listener.
        ServerBench.create("minecraft:warden", 3).discard();
        Mob horde = ServerBench.create("minecraft:zombie", 4);
        horde.addTag(OverpoweredMobs.HORDE_TAG);
        test.assertTrue(level.addFreshEntity(horde), "Failed to spawn horde zombie");
        test.runAfterDelay(5, () -> {
            test.assertTrue(zombie.getMaxHealth() >= 55 && zombie.getMainHandItem().isEnchanted(),
                "Zombie did not receive configured health and enchanted gear");
            test.assertTrue(!enderman.isSensitiveToWater() && enderman.getGoalSelector().getAvailableGoals()
                .stream().anyMatch(goal -> goal.getGoal() instanceof EndermanTeleportStrikeGoal),
                "Enderman water immunity or teleport goal missing");
            test.assertTrue(creeper.isPowered() && creeper.entityTags().contains(OverpoweredMobs.BOOSTED_TAG),
                "Creeper did not receive its boost and charge");
            test.assertTrue(!horde.entityTags().contains(OverpoweredMobs.BOOSTED_TAG)
                && horde.getMainHandItem().isEmpty(), "Horde zombie received a boost or weapon");
            test.succeed();
        });
    }

    private static Mob spawn(GameTestHelper test, String kind, int index) {
        Mob mob = ServerBench.create("minecraft:" + kind, index);
        mob.addTag(OverpoweredMobs.STRONGHOLD_BOOST_TAG);
        test.assertTrue(test.getLevel().addFreshEntity(mob), "Failed to spawn " + kind);
        return mob;
    }
}
