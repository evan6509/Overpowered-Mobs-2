package com.overpoweredmobs;

import net.minecraft.world.level.pathfinder.PathType;

/**
 * Path types already worked out for one chunk, so mobs searching the same ground share the work.
 * Boosted follow ranges make path searches large, and nearly all of their time is re-reading blocks.
 *
 * <p>"Raw" is the type of a single block. "Settled" is vanilla's final answer for a position, which
 * also looks at the floor and the 24 blocks around it. Settled types are only kept where all of
 * those lie in this chunk, so loading or unloading a neighbouring chunk cannot make them wrong.
 */
public final class ChunkPathTypes {
    private static final int SECTION_BLOCKS = 4096;
    // Bumped when block tags reload, because path types depend on tags.
    private static int currentGeneration;

    private final int minY;
    private final byte[][] raw;
    private final byte[][] settled;
    private int generation = currentGeneration;

    public ChunkPathTypes(int minY, int sections) {
        this.minY = minY;
        raw = new byte[sections][];
        settled = new byte[sections][];
    }

    public static void invalidateAll() {
        currentGeneration++;
    }

    public static boolean canSettle(int x, int z) {
        int localX = x & 15;
        int localZ = z & 15;
        return localX > 0 && localX < 15 && localZ > 0 && localZ < 15;
    }

    /** Returns the stored ordinal, or -1 when unknown. */
    public int getRaw(int x, int y, int z) {
        return get(raw, x, y, z);
    }

    public int getSettled(int x, int y, int z) {
        return get(settled, x, y, z);
    }

    public void putRaw(int x, int y, int z, int ordinal) {
        put(raw, x, y, z, ordinal);
    }

    public void putSettled(int x, int y, int z, int ordinal) {
        put(settled, x, y, z, ordinal);
    }

    public void blockChanged(int x, int y, int z) {
        clear(raw, x, y, z);
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    // Neighbours outside this chunk never keep settled types that reach into it.
                    if ((x + dx) >> 4 == x >> 4 && (z + dz) >> 4 == z >> 4) clear(settled, x + dx, y + dy, z + dz);
                }
            }
        }
    }

    private int get(byte[][] types, int x, int y, int z) {
        int section = (y - minY) >> 4;
        if (section < 0 || section >= types.length || generation != currentGeneration) return -1;
        byte[] stored = types[section];
        // Zero means unknown, so ordinals are stored shifted by one.
        return stored == null ? -1 : stored[index(x, y, z)] - 1;
    }

    private void put(byte[][] types, int x, int y, int z, int ordinal) {
        int section = (y - minY) >> 4;
        if (section < 0 || section >= types.length || ordinal >= Byte.MAX_VALUE) return;
        if (generation != currentGeneration) {
            java.util.Arrays.fill(raw, null);
            java.util.Arrays.fill(settled, null);
            generation = currentGeneration;
        }
        byte[] stored = types[section];
        if (stored == null) stored = types[section] = new byte[SECTION_BLOCKS];
        stored[index(x, y, z)] = (byte) (ordinal + 1);
    }

    private void clear(byte[][] types, int x, int y, int z) {
        int section = (y - minY) >> 4;
        if (section < 0 || section >= types.length || types[section] == null) return;
        types[section][index(x, y, z)] = 0;
    }

    private static int index(int x, int y, int z) {
        return (y & 15) << 8 | (z & 15) << 4 | x & 15;
    }

    /** Implemented by LevelChunk. */
    public interface Holder {
        ChunkPathTypes opm$getPathTypes();
    }

    /** Implemented by PathfindingContext. */
    public interface Lookup {
        /** The store for this column, or null when its chunk is not loaded or not a normal chunk. */
        ChunkPathTypes opm$pathTypesAt(int x, int z);

        /** The type of a single block, stored if possible. */
        PathType opm$getRawType(int x, int y, int z);

        /** True once this context has met a block whose type must not be stored. */
        boolean opm$sawUnstorable();

        void opm$setSawUnstorable(boolean value);
    }
}
