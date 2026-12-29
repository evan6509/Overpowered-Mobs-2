package com.overpoweredmobs;

import com.overpoweredmobs.command.OPMCommand;
import com.overpoweredmobs.config.OverpoweredConfig;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.phys.AABB;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class OverpoweredMobs implements ModInitializer {
    public static final String MOD_ID = "overpoweredmobs";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    public static final String BOOSTED_TAG = "opm_boosted";
    public static final String PINATA_TAG = "opm_pinata";
    public static final String CAVALRY_MOUNT_TAG = "opm_cavalry_mount";
    public static final String HORDE_TAG = "opm_horde";
    public static final String STRONGHOLD_BOOST_TAG = "opm_stronghold_boost";
    public static final String ELITE_TAG = "opm_elite";
    public static final String LEGACY_ELYTRA_TAG = "opm_elytra";
    public static final String CHAIN_PRIMED_TAG = "opm_chain_primed";

    private static OverpoweredConfig config;

    public static OverpoweredConfig getConfig() {
        return config;
    }

    public static void setConfig(OverpoweredConfig replacement) {
        config = replacement;
    }

    public static boolean loadConfig() {
        try {
            config = OverpoweredConfig.load();
            return true;
        } catch (IllegalStateException e) {
            LOGGER.error("Config load failed; keeping current settings and preserving the file", e);
            if (config == null) config = new OverpoweredConfig();
            config.preventSavesAfterLoadFailure();
            return false;
        }
    }

    public static boolean isExcludedMob(EntityType<?> type) {
        return Identifier.withDefaultNamespace("giant").equals(BuiltInRegistries.ENTITY_TYPE.getKey(type));
    }

    public static boolean isSupportedMonster(EntityType<?> type) {
        return type.getCategory() == MobCategory.MONSTER && !isExcludedMob(type);
    }

    public static void applyBoosts(Mob mob) {
        tryApplyBoosts(mob);
    }

    static boolean tryApplyBoosts(Mob mob) {
        // Reserve the marker before any side effects. Full tag sets reject additions.
        if (isExcludedMob(mob.getType()) || !mob.addTag(BOOSTED_TAG)) return false;

        EntityType<?> type = mob.getType();
        OverpoweredConfig.MobConfig cfg = config.getFor(type);
        double dimMult = config.getDimensionMultiplier(mob.level().dimension().identifier().toString());
        double healthMult = cfg.healthMultiplier() * dimMult;
        double damageMult = cfg.damageMultiplier() * dimMult;
        double speedMult = cfg.speedMultiplier() * dimMult;
        double armorMult = cfg.armorMultiplier() * dimMult;
        double followRangeMult = cfg.followRangeMultiplier() * dimMult;
        OverpoweredMobsLogger.info("  boosting " + type + " health=" + healthMult + " damage=" + damageMult + " speed=" + speedMult + " dim=" + mob.level().dimension().identifier() + " dimMult=" + dimMult);

        multiplyAttribute(mob, Attributes.MAX_HEALTH, healthMult);
        multiplyAttribute(mob, Attributes.ATTACK_DAMAGE, damageMult);
        multiplyAttribute(mob, Attributes.MOVEMENT_SPEED, speedMult);
        multiplyAttribute(mob, Attributes.ARMOR, armorMult);

        if (config.isEnableAggro()) {
            var follow = mob.getAttribute(Attributes.FOLLOW_RANGE);
            if (follow != null) {
                follow.setBaseValue(config.getAggroFollowRange());
            }
        }
        multiplyAttribute(mob, Attributes.FOLLOW_RANGE, followRangeMult);

        if (type == BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.tryParse("minecraft:silverfish"))) {
            var speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null) {
                speed.setBaseValue(speed.getBaseValue() * config.getSilverfishSpeedMultiplier());
            }
        }

        mob.setHealth(mob.getMaxHealth());

        if (config.isEnableMobNames() && (!mob.hasCustomName() || MobSpawnHelper.hasGeneratedName(mob))) {
            mob.setCustomName(Component.literal("\u00A7c\u26A1 Overpowered ").append(mob.getType().getDescription()));
            mob.setCustomNameVisible(true);
        }

        OverpoweredMobsLogger.info("  -> boosted, health=" + mob.getHealth() + " maxHealth=" + mob.getMaxHealth());
        return true;
    }

    public static void tryApplyElite(Mob mob) {
        if (isExcludedMob(mob.getType())) return;
        if (!config.isEnableEliteMobs() || mob.entityTags().contains(ELITE_TAG)) return;
        if (!config.isTestMode() && mob.getRandom().nextDouble() >= config.getEliteChance()) return;

        applyElite(mob);
    }

    public static void applyElite(Mob mob) {
        if (isExcludedMob(mob.getType()) || !mob.addTag(ELITE_TAG)) return;

        multiplyAttribute(mob, Attributes.MAX_HEALTH, config.getEliteHealthMultiplier());
        multiplyAttribute(mob, Attributes.ATTACK_DAMAGE, config.getEliteDamageMultiplier());
        multiplyAttribute(mob, Attributes.MOVEMENT_SPEED, config.getEliteSpeedMultiplier());
        multiplyAttribute(mob, Attributes.ARMOR, config.getEliteArmorMultiplier());
        multiplyAttribute(mob, Attributes.FOLLOW_RANGE, config.getEliteFollowRangeMultiplier());
        mob.setHealth(mob.getMaxHealth());

        if (config.isEnableMobNames() && (!mob.hasCustomName() || MobSpawnHelper.hasGeneratedName(mob))) {
            mob.setCustomName(Component.literal("\u00A75\u00A7l\u2620 Elite ")
                .append(mob.getType().getDescription()));
            mob.setCustomNameVisible(true);
        }

        if (mob.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                mob.getX(), mob.getY() + mob.getBbHeight() * 0.5, mob.getZ(),
                18, 0.6, 0.8, 0.6, 0.04);
            level.playSound(null, mob.getX(), mob.getY(), mob.getZ(),
                SoundEvents.RAID_HORN, SoundSource.HOSTILE, 0.8f, 1.4f);
        }
        OverpoweredMobsLogger.info("  -> elite tier applied to " + mob.getType());
    }

    public static boolean isElite(Mob mob) {
        return mob.entityTags().contains(ELITE_TAG);
    }

    public static boolean isHostileNearby(ServerLevel level, Mob mob, double rangeSq) {
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(mob) < rangeSq) return true;
        }
        return false;
    }

    private static void multiplyAttribute(Mob mob, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute, double multiplier) {
        if (multiplier == 1.0) return;
        var instance = mob.getAttribute(attribute);
        if (instance != null) {
            // Persist scaling separately from vanilla bases, which size changes can reset.
            Identifier id = Identifier.fromNamespaceAndPath(MOD_ID,
                mob.entityTags().contains(ELITE_TAG) ? "elite_stats" : "boost_stats");
            instance.addOrReplacePermanentModifier(new AttributeModifier(id, multiplier - 1.0,
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    @Override
    public void onInitialize() {
        OverpoweredMobsLogger.init(FabricLoader.getInstance().getGameDir());
        loadConfig();
        CommandRegistrationCallback.EVENT.register((dispatcher, commandBuildContext, commandSelection) ->
            OPMCommand.register(dispatcher)
        );

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, damageSource) -> {
            if (!config.isEnablePinata()) return;
            if (!(entity instanceof Zombie zombie)) return;
            if (zombie.entityTags().contains(PINATA_TAG)) return;
            if (!(zombie.level() instanceof ServerLevel serverLevel)) return;
            if (!(damageSource.getEntity() instanceof ServerPlayer)) return;

            double chance = config.getZombiePinataChance();

            AABB area = AABB.ofSize(zombie.position(), 40, 40, 40);
            int nearbyZombies = serverLevel.getEntitiesOfClass(Zombie.class, area).size();
            if (nearbyZombies >= 10) {
                chance = 0.75;
            }

            if (!config.isTestMode() && zombie.getRandom().nextDouble() >= chance) return;

            int count = config.getZombiePinataCount();
            DifficultyInstance difficulty = serverLevel.getCurrentDifficultyAt(zombie.blockPosition());
            for (int i = 0; i < count; i++) {
                Zombie baby = (Zombie) zombie.getType().create(serverLevel, EntitySpawnReason.TRIGGERED);
                if (baby == null) continue;

                baby.setBaby(true);
                baby.setPos(zombie.position());
                baby.addTag(PINATA_TAG);
                baby.finalizeSpawn(serverLevel, difficulty, EntitySpawnReason.TRIGGERED,
                    new Zombie.ZombieGroupData(true, false));
                if (!SpawnSafety.findNearbyFloor(serverLevel, baby, zombie) || !serverLevel.addFreshEntity(baby)) baby.discard();
            }

            serverLevel.playSound(null, zombie.getX(), zombie.getY(), zombie.getZ(),
                SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.HOSTILE, 1.0f, 1.0f);
            serverLevel.sendParticles(ParticleTypes.EXPLOSION_EMITTER,
                zombie.getX(), zombie.getY(), zombie.getZ(), 1, 0, 0, 0, 0);
            serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                zombie.getX(), zombie.getY() + 1, zombie.getZ(),
                30, 1.5, 1.5, 1.5, 0.5);
        });

        ServerTickEvents.START_LEVEL_TICK.register(BossBarManager::onWorldTick);

        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) ->
            BossBarManager.onPlayerDisconnect(oldPlayer)
        );
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, success) -> ChunkPathTypes.invalidateAll());
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> BossBarManager.clear());

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            if (handler.getPlayer() instanceof ServerPlayer player) {
                BossBarManager.onPlayerDisconnect(player);
            }
        });

        OverpoweredMobsLogger.info("Config loaded: zombiePiñataChance=" + config.getZombiePinataChance() + " zombiePiñataCount=" + config.getZombiePinataCount());
        LOGGER.info("Overpowered Mobs initialized!");
        OverpoweredMobsLogger.info("Overpowered Mobs initialized");
    }
}
