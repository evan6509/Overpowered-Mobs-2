package com.overpoweredmobs.mixin;

import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(PathNavigationRegion.class)
public interface PathNavigationRegionAccessor {
    @Accessor("chunks")
    ChunkAccess[][] opm$getChunks();

    @Accessor("centerX")
    int opm$getMinChunkX();

    @Accessor("centerZ")
    int opm$getMinChunkZ();
}
