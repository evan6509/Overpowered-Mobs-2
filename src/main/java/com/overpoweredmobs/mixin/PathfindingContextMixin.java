package com.overpoweredmobs.mixin;

import com.overpoweredmobs.ChunkPathTypes;
import net.fabricmc.fabric.api.registry.LandPathTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PathfindingContext.class)
public class PathfindingContextMixin implements ChunkPathTypes.Lookup {
    @Unique
    private static final PathType[] OPM_PATH_TYPES = PathType.values();

    @Shadow
    @Final
    private CollisionGetter level;

    @Shadow
    @Final
    private BlockPos.MutableBlockPos mutablePos;

    @Unique
    private ChunkAccess[][] opm$chunks;

    @Unique
    private int opm$minChunkX;

    @Unique
    private int opm$minChunkZ;

    @Unique
    private int opm$lastChunkX;

    @Unique
    private int opm$lastChunkZ;

    @Unique
    private ChunkPathTypes opm$lastTypes;

    @Unique
    private boolean opm$sawUnstorable;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void readRegion(CollisionGetter level, Mob mob, CallbackInfo ci) {
        // Client chunks are replaced by packets without going through setBlockState. Other getters
        // (such as a whole Level) keep vanilla's path; they are not used for searches.
        // Lithium creates contexts without a mob.
        if (!(level instanceof PathNavigationRegion) || mob == null || !(mob.level() instanceof ServerLevel)) return;
        PathNavigationRegionAccessor region = (PathNavigationRegionAccessor) level;
        opm$chunks = region.opm$getChunks();
        opm$minChunkX = region.opm$getMinChunkX();
        opm$minChunkZ = region.opm$getMinChunkZ();
    }

    @Override
    public ChunkPathTypes opm$pathTypesAt(int x, int z) {
        if (opm$chunks == null) return null;
        int chunkX = (x >> 4) - opm$minChunkX;
        int chunkZ = (z >> 4) - opm$minChunkZ;
        if (opm$lastTypes != null && chunkX == opm$lastChunkX && chunkZ == opm$lastChunkZ) return opm$lastTypes;
        if (chunkX < 0 || chunkX >= opm$chunks.length || chunkZ < 0 || chunkZ >= opm$chunks[chunkX].length) return null;
        if (!(opm$chunks[chunkX][chunkZ] instanceof ChunkPathTypes.Holder holder)) return null;
        opm$lastChunkX = chunkX;
        opm$lastChunkZ = chunkZ;
        return opm$lastTypes = holder.opm$getPathTypes();
    }

    @Override
    public boolean opm$sawUnstorable() {
        return opm$sawUnstorable;
    }

    @Override
    public void opm$setSawUnstorable(boolean value) {
        opm$sawUnstorable = value;
    }

    // Answers before Fabric's hook, which otherwise re-reads the block even on a vanilla cache hit.
    @Override
    public PathType opm$getRawType(int x, int y, int z) {
        PathfindingContext context = (PathfindingContext) (Object) this;
        ChunkPathTypes types = opm$pathTypesAt(x, z);
        if (types == null) {
            opm$sawUnstorable = true;
            return context.getPathTypeFromState(x, y, z);
        }
        int stored = types.getRaw(x, y, z);
        if (stored >= 0) return OPM_PATH_TYPES[stored];

        // Another mod may decide this block's type from its surroundings, so ask it every time.
        // Mods register these at startup; one added later applies once the block's entry is cleared.
        BlockPos pos = mutablePos.set(x, y, z);
        if (LandPathTypeRegistry.getPathTypeProvider(level.getBlockState(pos).getBlock()) != null) {
            opm$sawUnstorable = true;
            return context.getPathTypeFromState(x, y, z);
        }
        // Read the block itself: vanilla's own cache is cleared later than ours, and never by a tag
        // reload, so an old answer from it could otherwise be kept here.
        PathType type = WalkNodeEvaluatorInvoker.opm$getPathTypeFromState(level, pos);
        types.putRaw(x, y, z, type.ordinal());
        return type;
    }
}
