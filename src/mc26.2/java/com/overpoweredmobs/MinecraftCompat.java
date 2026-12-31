package com.overpoweredmobs;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

public final class MinecraftCompat {
    public static final String ENDERMAN = "net.minecraft.world.entity.monster.EnderMan";

    public static final String ANGER_UPDATE = "Lnet/minecraft/world/entity/monster/EnderMan;updatePersistentAnger(Lnet/minecraft/server/level/ServerLevel;Z)V";

    private MinecraftCompat() {}

    public static ItemEntity dropGift(ServerPlayer player, ItemStack stack) {
        return player.drop(stack, false);
    }
}
