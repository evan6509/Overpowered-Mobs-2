package com.overpoweredmobs.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.overpoweredmobs.ChunkPathTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(WalkNodeEvaluator.class)
public class WalkNodeEvaluatorMixin {
    @Unique
    private static final PathType[] OPM_PATH_TYPES = PathType.values();

    // Plain redirects: these run for every step of every search, and a wrapped method would
    // allocate on every call, even when the answer is already stored.
    @Redirect(
        method = "getPathType(Lnet/minecraft/world/level/pathfinder/PathfindingContext;III)Lnet/minecraft/world/level/pathfinder/PathType;",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/pathfinder/WalkNodeEvaluator;getPathTypeStatic(Lnet/minecraft/world/level/pathfinder/PathfindingContext;Lnet/minecraft/core/BlockPos$MutableBlockPos;)Lnet/minecraft/world/level/pathfinder/PathType;")
    )
    private PathType reuseSettledType(PathfindingContext context, BlockPos.MutableBlockPos pos) {
        int x = pos.getX();
        int y = pos.getY();
        int z = pos.getZ();
        ChunkPathTypes.Lookup lookup = (ChunkPathTypes.Lookup) context;
        ChunkPathTypes types = ChunkPathTypes.canSettle(x, z) ? lookup.opm$pathTypesAt(x, z) : null;
        if (types == null) return WalkNodeEvaluator.getPathTypeStatic(context, pos);
        int stored = types.getSettled(x, y, z);
        if (stored >= 0) return OPM_PATH_TYPES[stored];

        lookup.opm$setSawUnstorable(false);
        PathType type = WalkNodeEvaluator.getPathTypeStatic(context, pos);
        if (!lookup.opm$sawUnstorable()) types.putSettled(x, y, z, type.ordinal());
        return type;
    }

    @Redirect(
        method = {
            "getPathTypeStatic(Lnet/minecraft/world/level/pathfinder/PathfindingContext;Lnet/minecraft/core/BlockPos$MutableBlockPos;)Lnet/minecraft/world/level/pathfinder/PathType;",
            "checkNeighbourBlocks"
        },
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/pathfinder/PathfindingContext;getPathTypeFromState(III)Lnet/minecraft/world/level/pathfinder/PathType;")
    )
    private static PathType reuseRawType(PathfindingContext context, int x, int y, int z) {
        return ((ChunkPathTypes.Lookup) context).opm$getRawType(x, y, z);
    }

    // Vanilla scans the shape's voxels on every step; almost every floor is a full block or air.
    @WrapOperation(
        method = "getFloorLevel(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)D",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/shapes/VoxelShape;isEmpty()Z")
    )
    private static boolean skipEmptyScan(VoxelShape shape, Operation<Boolean> original) {
        return shape == Shapes.empty() || shape != Shapes.block() && original.call(shape);
    }

    @WrapOperation(
        method = "getFloorLevel(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)D",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/shapes/VoxelShape;max(Lnet/minecraft/core/Direction$Axis;)D")
    )
    private static double skipFullBlockScan(VoxelShape shape, Direction.Axis axis, Operation<Double> original) {
        return shape == Shapes.block() ? 1.0 : original.call(shape, axis);
    }
}
