package com.overpoweredmobs.mixin;

import com.overpoweredmobs.ChunkPathTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelChunk.class)
public class LevelChunkPathTypesMixin implements ChunkPathTypes.Holder {
    @Unique
    private ChunkPathTypes opm$pathTypes;

    @Override
    public ChunkPathTypes opm$getPathTypes() {
        if (opm$pathTypes == null) {
            LevelChunk chunk = (LevelChunk) (Object) this;
            opm$pathTypes = new ChunkPathTypes(chunk.getMinY(), chunk.getSectionsCount());
        }
        return opm$pathTypes;
    }

    // Directly after the block is stored: later steps of setBlockState can already run game logic.
    @Inject(
        method = "setBlockState",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/chunk/LevelChunkSection;setBlockState(IIILnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/world/level/block/state/BlockState;",
            shift = At.Shift.AFTER
        )
    )
    private void forgetChangedPathTypes(BlockPos pos, BlockState state, int flags, CallbackInfoReturnable<BlockState> cir) {
        if (opm$pathTypes != null) opm$pathTypes.blockChanged(pos.getX(), pos.getY(), pos.getZ());
    }
}
