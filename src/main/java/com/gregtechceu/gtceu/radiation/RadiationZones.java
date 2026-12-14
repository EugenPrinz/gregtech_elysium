package com.gregtechceu.gtceu.radiation;

import net.minecraft.world.level.ChunkPos;

import it.unimi.dsi.fastutil.longs.Long2ByteMap;
import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;

import java.awt.geom.Area;
import java.awt.geom.Path2D;

/**
 * Remembers where the radiation isn't safe, in square cells, and finds the outlines of these zones.
 */
public class RadiationZones {

    /** The size of a cell in blocks. */
    public static final int CELL_SIZE = 4;

    private static final byte SAFE = (byte) RadiationLevel.SAFE.ordinal();

    /** The packed position of a cell to the ordinal of its level. Safe cells aren't stored. */
    private final Long2ByteMap cells = new Long2ByteOpenHashMap();

    /**
     * @return whether this changed anything
     */
    public boolean set(int cellX, int cellZ, RadiationLevel level) {
        long key = ChunkPos.asLong(cellX, cellZ);
        byte value = (byte) level.ordinal();
        return value == SAFE ? cells.remove(key) != SAFE : cells.put(key, value) != value;
    }

    public RadiationLevel get(int cellX, int cellZ) {
        return RadiationLevel.values()[cells.getOrDefault(ChunkPos.asLong(cellX, cellZ), SAFE)];
    }

    public boolean isEmpty() {
        return cells.isEmpty();
    }

    /**
     * @return the area where the radiation is at least as dangerous as {@code minimum}, in blocks
     */
    public Area getArea(RadiationLevel minimum) {
        // sorted by rows, so that neighbors can be merged
        Cell[] sorted = cells.long2ByteEntrySet().stream()
                .filter(entry -> entry.getByteValue() >= minimum.ordinal())
                .map(entry -> new Cell(ChunkPos.getX(entry.getLongKey()), ChunkPos.getZ(entry.getLongKey())))
                .sorted()
                .toArray(Cell[]::new);

        Path2D path = new Path2D.Double();
        for (int start = 0, end; start < sorted.length; start = end) {
            end = start + 1;
            while (end < sorted.length && sorted[end].z == sorted[start].z &&
                    sorted[end].x == sorted[end - 1].x + 1) {
                end++;
            }
            addRectangle(path, sorted[start].x, sorted[start].z, end - start);
        }
        return new Area(path);
    }

    private static void addRectangle(Path2D path, int cellX, int cellZ, int length) {
        double x = cellX * CELL_SIZE, z = cellZ * CELL_SIZE;
        path.moveTo(x, z);
        path.lineTo(x + length * CELL_SIZE, z);
        path.lineTo(x + length * CELL_SIZE, z + CELL_SIZE);
        path.lineTo(x, z + CELL_SIZE);
        path.closePath();
    }

    private record Cell(int x, int z) implements Comparable<Cell> {

        @Override
        public int compareTo(Cell other) {
            return z != other.z ? Integer.compare(z, other.z) : Integer.compare(x, other.x);
        }
    }
}
