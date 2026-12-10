package de.theredend2000.duels.arena;

import de.theredend2000.duels.util.LazyLocation;
import org.bukkit.Location;
import org.bukkit.block.Block;

public final class Cuboid {
    private final String world;
    private final int minX, minY, minZ, maxX, maxY, maxZ;

    public Cuboid(String world, int x1, int y1, int z1, int x2, int y2, int z2) {
        this.world = world;
        this.minX = Math.min(x1, x2);
        this.minY = Math.min(y1, y2);
        this.minZ = Math.min(z1, z2);
        this.maxX = Math.max(x1, x2);
        this.maxY = Math.max(y1, y2);
        this.maxZ = Math.max(z1, z2);
    }

    public static Cuboid of(LazyLocation a, LazyLocation b) {
        if (a == null || b == null || !a.getWorld().equals(b.getWorld())) return null;
        return new Cuboid(a.getWorld(), a.getBlockX(), a.getBlockY(), a.getBlockZ(), b.getBlockX(), b.getBlockY(), b.getBlockZ());
    }

    public boolean contains(Location location) {
        if (location == null || location.getWorld() == null || !location.getWorld().getName().equals(world)) return false;
        return contains(location.getBlockX(), location.getBlockY(), location.getBlockZ());
    }

    public boolean contains(Block block) {
        return block != null && block.getWorld().getName().equals(world)
                && contains(block.getX(), block.getY(), block.getZ());
    }

    public boolean contains(int x, int y, int z) {
        return x >= minX && x <= maxX && y >= minY && y <= maxY && z >= minZ && z <= maxZ;
    }

    public boolean containsXZ(Location location, int margin) {
        return location.getBlockX() >= minX - margin && location.getBlockX() <= maxX + margin
                && location.getBlockZ() >= minZ - margin && location.getBlockZ() <= maxZ + margin;
    }

    public long volume() {
        return (long) (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
    }

    public String getWorld() {
        return world;
    }

    public int getMinX() {
        return minX;
    }

    public int getMinY() {
        return minY;
    }

    public int getMinZ() {
        return minZ;
    }

    public int getMaxX() {
        return maxX;
    }

    public int getMaxY() {
        return maxY;
    }

    public int getMaxZ() {
        return maxZ;
    }

    public int sizeX() {
        return maxX - minX + 1;
    }

    public int sizeY() {
        return maxY - minY + 1;
    }

    public int sizeZ() {
        return maxZ - minZ + 1;
    }

    public String toDisplay() {
        return sizeX() + "x" + sizeY() + "x" + sizeZ() + " (" + volume() + ")";
    }
}
