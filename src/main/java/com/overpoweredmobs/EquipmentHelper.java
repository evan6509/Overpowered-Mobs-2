package com.overpoweredmobs;

import net.minecraft.core.HolderGetter;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import com.overpoweredmobs.config.OverpoweredConfig;

import java.util.Map;
import java.util.Set;

public final class EquipmentHelper {
    private static final Set<EntityType<?>> NO_EQUIP_TYPES = buildNoEquipTypes();

    private static EntityType<?> et(String id) {
        return BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.tryParse(id));
    }

    private static Set<EntityType<?>> buildNoEquipTypes() {
        return Set.of(
            et("minecraft:creeper"),
            et("minecraft:spider"),
            et("minecraft:cave_spider"),
            et("minecraft:slime"),
            et("minecraft:magma_cube"),
            et("minecraft:enderman"),
            et("minecraft:silverfish"),
            et("minecraft:endermite"),
            et("minecraft:blaze"),
            et("minecraft:ghast"),
            et("minecraft:guardian"),
            et("minecraft:elder_guardian"),
            et("minecraft:witch"),
            et("minecraft:phantom")
        );
    }

    public static boolean isEquippable(EntityType<?> type) {
        return !OverpoweredMobs.isExcludedMob(type) && !NO_EQUIP_TYPES.contains(type);
    }

    private static final Set<EntityType<?>> PIGLIN_TYPES = Set.of(
        et("minecraft:piglin"),
        et("minecraft:piglin_brute"),
        et("minecraft:zombified_piglin")
    );

    public static boolean isPiglin(EntityType<?> type) {
        return PIGLIN_TYPES.contains(type);
    }

    public static void equipOPGear(Mob mob, RegistryAccess registryAccess) {
        if (!isEquippable(mob.getType())) return;

        OverpoweredConfig config = OverpoweredMobs.getConfig();
        if (mob.getType() == et("minecraft:piglin_brute")
            && !config.isTestMode()
            && mob.getRandom().nextDouble() >= config.getPiglinBruteGearChance()) {
            return;
        }

        HolderGetter<Enchantment> enchants = registryAccess.lookupOrThrow(Registries.ENCHANTMENT);

        boolean isPinata = mob.entityTags().contains(OverpoweredMobs.PINATA_TAG);
        if (!isPinata) {
            if (isPiglin(mob.getType())) {
                setSlot(mob, EquipmentSlot.HEAD, enchanted(enchants, Items.GOLDEN_HELMET, Enchantments.PROTECTION, 10));
                setSlot(mob, EquipmentSlot.CHEST, enchanted(enchants, Items.GOLDEN_CHESTPLATE, Enchantments.PROTECTION, 10));
                setSlot(mob, EquipmentSlot.LEGS, enchanted(enchants, Items.GOLDEN_LEGGINGS, Enchantments.PROTECTION, 10));
                setSlot(mob, EquipmentSlot.FEET, enchanted(enchants, Items.GOLDEN_BOOTS, Enchantments.PROTECTION, 10));
            } else {
                setSlot(mob, EquipmentSlot.HEAD, enchanted(enchants, Items.NETHERITE_HELMET, Enchantments.PROTECTION, 10));
                setSlot(mob, EquipmentSlot.CHEST, enchanted(enchants, Items.NETHERITE_CHESTPLATE, Enchantments.PROTECTION, 10));
                setSlot(mob, EquipmentSlot.LEGS, enchanted(enchants, Items.NETHERITE_LEGGINGS, Enchantments.PROTECTION, 10));
                setSlot(mob, EquipmentSlot.FEET, enchanted(enchants, Items.NETHERITE_BOOTS, Enchantments.PROTECTION, 10));
            }

            if (config.isEnableTotemSecondLife()
                && (config.isTestMode() || mob.getRandom().nextDouble() < config.getTotemChance())) {
                setSlot(mob, EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
                OverpoweredMobsLogger.info("  -> equipped totem of undying");
            } else if (config.isEnableShieldGear()
                && (config.isTestMode() || mob.getRandom().nextDouble() < config.getShieldChance())) {
                setSlot(mob, EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
                OverpoweredMobsLogger.info("  -> equipped shield");
            }
        }

        OverpoweredConfig.MobConfig cfg = OverpoweredMobs.getConfig().getFor(mob.getType());
        String weaponId = cfg.weapon();
        if (weaponId != null) {
            Identifier weaponKey = Identifier.tryParse(weaponId);
            if (weaponKey != null && BuiltInRegistries.ITEM.containsKey(weaponKey)) {
                Item weaponItem = BuiltInRegistries.ITEM.getValue(weaponKey);
                Map<String, Integer> enchantsMap = cfg.weaponEnchantments();
                if (enchantsMap != null && !enchantsMap.isEmpty()) {
                    setSlot(mob, EquipmentSlot.MAINHAND, enchanted(enchantsMap, weaponItem, registryAccess));
                } else {
                    setSlot(mob, EquipmentSlot.MAINHAND, new ItemStack(weaponItem));
                }
                OverpoweredMobsLogger.info("  -> equipped custom weapon: " + weaponId);
                return;
            }
            OverpoweredMobsLogger.warn("  -> unknown weapon: " + weaponId + "; using default weapon");
        }
        if (isRangedMob(mob.getType())) {
            setSlot(mob, EquipmentSlot.MAINHAND, enchanted(enchants, Items.BOW, Enchantments.POWER, 10, Enchantments.PUNCH, 3, Enchantments.FLAME, 1));
            OverpoweredMobsLogger.info("  -> equipped OP bow");
        } else if (mob.getType() == et("minecraft:pillager")) {
            setSlot(mob, EquipmentSlot.MAINHAND, enchanted(enchants, Items.CROSSBOW, Enchantments.QUICK_CHARGE, 3, Enchantments.PIERCING, 4));
            OverpoweredMobsLogger.info("  -> equipped OP crossbow");
        } else {
            setSlot(mob, EquipmentSlot.MAINHAND, enchanted(enchants, Items.NETHERITE_SWORD, Enchantments.SHARPNESS, 10, Enchantments.FIRE_ASPECT, 3));
            OverpoweredMobsLogger.info("  -> equipped OP sword");
        }
    }

    public static boolean isRangedMob(EntityType<?> type) {
        return type == et("minecraft:skeleton")
            || type == et("minecraft:stray")
            || type == et("minecraft:bogged")
            || type == et("minecraft:parched")
            || type == et("minecraft:illusioner");
    }

    private static void setSlot(Mob mob, EquipmentSlot slot, ItemStack stack) {
        mob.setItemSlot(slot, stack);
        mob.setDropChance(slot, 0.0f);
    }

    /** Old elites saved generated equipment with the same 2.0 chance as picked-up items. */
    public static boolean hasLegacyGear(Mob mob, EquipmentSlot slot) {
        if (!OverpoweredMobs.isElite(mob) || !mob.entityTags().contains(OverpoweredMobs.BOOSTED_TAG)
            || mob.getDropChances().byEquipment(slot) != 2.0f) return false;
        ItemStack stack = mob.getItemBySlot(slot);
        if (stack.isEmpty() || stack.getCount() != 1 || stack.has(DataComponents.CUSTOM_NAME)) return false;
        // A cure should return ordinary pickups even when they exactly match old gear.
        // Piglin barter has its own requirement to keep generated shields and weapons.
        if (mob instanceof ZombieVillager && couldBeOrdinaryPickup(mob, slot, stack)) return false;
        ItemStack pristine = stack.copy();
        if (pristine.isDamageableItem()) pristine.setDamageValue(0);
        var enchants = mob.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        if (slot == EquipmentSlot.OFFHAND) {
            return (stack.is(Items.SHIELD) || stack.is(Items.TOTEM_OF_UNDYING))
                && ItemStack.isSameItemSameComponents(pristine, new ItemStack(stack.getItem()));
        }
        if (slot == EquipmentSlot.MAINHAND) {
            if (stack.is(Items.NETHERITE_SWORD) && ItemStack.isSameItemSameComponents(pristine,
                enchanted(enchants, Items.NETHERITE_SWORD, Enchantments.SHARPNESS, 10, Enchantments.FIRE_ASPECT, 3))) return true;
            var cfg = OverpoweredMobs.getConfig().getFor(mob.getType());
            if (cfg.weapon() == null || !BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(Identifier.tryParse(cfg.weapon()))) {
                return false;
            }
            var levels = cfg.weaponEnchantments();
            ItemStack weapon = levels == null || levels.isEmpty() ? new ItemStack(stack.getItem())
                : enchanted(levels, stack.getItem(), mob.registryAccess());
            return ItemStack.isSameItemSameComponents(pristine, weapon);
        }
        Item armor = switch (slot) {
            case HEAD -> Items.NETHERITE_HELMET;
            case CHEST -> Items.NETHERITE_CHESTPLATE;
            case LEGS -> Items.NETHERITE_LEGGINGS;
            case FEET -> Items.NETHERITE_BOOTS;
            default -> null;
        };
        return armor != null && stack.is(armor) && ItemStack.isSameItemSameComponents(pristine,
            enchanted(enchants, armor, Enchantments.PROTECTION, 10));
    }

    private static boolean couldBeOrdinaryPickup(Mob mob, EquipmentSlot slot, ItemStack stack) {
        // Vanilla picks shields up into the offhand, but totems into the main hand.
        // The main hand can also receive armor that didn't replace an equipped piece.
        if (slot != EquipmentSlot.MAINHAND && mob.getEquipmentSlotForItem(stack) != slot) return false;
        return stack.getEnchantments().entrySet().stream()
            .noneMatch(entry -> entry.getIntValue() > entry.getKey().value().getMaxLevel());
    }

    public static void suppressEquipmentDrops(Mob mob) {
        if (OverpoweredMobs.isExcludedMob(mob.getType())) return;
        if (!mob.entityTags().contains(OverpoweredMobs.BOOSTED_TAG)) return;

        // Saved elite mobs can still carry the old guaranteed equipment drop chances.
        // Vanilla skips zero-chance slots before applying any Looting bonus.
        for (EquipmentSlot slot : EquipmentSlot.values()) mob.setDropChance(slot, 0.0f);
    }

    @SuppressWarnings("unchecked")
    private static ItemStack enchanted(HolderGetter<Enchantment> enchants, Item item, Object... data) {
        ItemStack stack = new ItemStack(item);
        var mutable = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        for (int i = 0; i < data.length; i += 2) {
            ResourceKey<Enchantment> key = (ResourceKey<Enchantment>) data[i];
            int level = (int) data[i + 1];
            mutable.set(enchants.getOrThrow(key), level);
        }
        stack.set(DataComponents.ENCHANTMENTS, mutable.toImmutable());
        return stack;
    }

    private static ItemStack enchanted(Map<String, Integer> enchantments, Item item, RegistryAccess registryAccess) {
        ItemStack stack = new ItemStack(item);
        var mutable = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        HolderGetter<Enchantment> enchants = registryAccess.lookupOrThrow(Registries.ENCHANTMENT);
        for (Map.Entry<String, Integer> entry : enchantments.entrySet()) {
            Identifier id = Identifier.tryParse(entry.getKey());
            if (id != null) {
                ResourceKey<Enchantment> key = ResourceKey.create(Registries.ENCHANTMENT, id);
                enchants.get(key).ifPresent(holder -> mutable.set(holder, entry.getValue()));
            }
        }
        stack.set(DataComponents.ENCHANTMENTS, mutable.toImmutable());
        return stack;
    }

    private EquipmentHelper() {}
}
