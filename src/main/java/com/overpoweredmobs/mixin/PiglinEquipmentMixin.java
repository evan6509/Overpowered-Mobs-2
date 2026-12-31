package com.overpoweredmobs.mixin;

import com.overpoweredmobs.EquipmentHelper;
import com.overpoweredmobs.OverpoweredMobs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.piglin.PiglinAi;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PiglinAi.class)
public class PiglinEquipmentMixin {
    @Shadow private static void putInInventory(Piglin piglin, ItemStack stack) { throw new AssertionError(); }

    @Unique
    private static boolean protectedSlot(Piglin piglin, EquipmentSlot slot) {
        if (!piglin.entityTags().contains(OverpoweredMobs.BOOSTED_TAG)) return false;
        float chance = piglin.getDropChances().byEquipment(slot);
        // Legacy elites were saved with guaranteed drops. Barter runs before death protection.
        return chance == 0 || EquipmentHelper.hasLegacyGear(piglin, slot);
    }

    @Unique
    private static boolean protectedOffhand(Piglin piglin) {
        ItemStack stack = piglin.getOffhandItem();
        return (stack.is(Items.TOTEM_OF_UNDYING) || stack.is(Items.SHIELD))
            && protectedSlot(piglin, EquipmentSlot.OFFHAND);
    }

    @Inject(method = "stopHoldingOffHandItem", at = @At("HEAD"), cancellable = true)
    private static void keepEquipment(ServerLevel level, Piglin piglin, boolean barter, CallbackInfo ci) {
        if (protectedOffhand(piglin)) {
            ci.cancel();
        } else if (piglin.isBaby() && protectedSlot(piglin, EquipmentSlot.MAINHAND)
            && !piglin.getMainHandItem().isEmpty() && !piglin.getOffhandItem().isEmpty()) {
            // Babies normally throw their weapon away to hold the admired item.
            ItemStack admired = piglin.getOffhandItem();
            piglin.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
            putInInventory(piglin, admired);
            ci.cancel();
        }
    }

    // A barter can replace an OPM offhand, but cannot eject it as a collectible.
    @Inject(method = "holdInOffhand", at = @At("HEAD"))
    private static void replaceOffhand(ServerLevel level, Piglin piglin, ItemStack item, CallbackInfo ci) {
        if (protectedOffhand(piglin)) piglin.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
    }

    @Inject(method = "cancelAdmiring", at = @At("HEAD"), cancellable = true)
    private static void keepOffhand(ServerLevel level, Piglin piglin, CallbackInfo ci) {
        if (protectedOffhand(piglin)) ci.cancel();
    }
}
