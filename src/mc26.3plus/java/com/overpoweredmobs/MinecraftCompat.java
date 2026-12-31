package com.overpoweredmobs;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

public final class MinecraftCompat {
    public static final String ENDERMAN = "net.minecraft.world.entity.monster.Enderman";

    public static final String ANGER_UPDATE = "Lnet/minecraft/world/entity/monster/Enderman;updatePersistentAnger(Lnet/minecraft/server/level/ServerLevel;Z)V";

    private MinecraftCompat() {}

    public static ItemEntity dropGift(ServerPlayer player, ItemStack stack) {
        // Match vanilla /give. Player.drop now also triggers a hand swing.
        ItemEntity item = player.createItemStackToDrop(stack, false, false);
        return item != null && player.level().addFreshEntity(item) ? item : null;
    }
}
