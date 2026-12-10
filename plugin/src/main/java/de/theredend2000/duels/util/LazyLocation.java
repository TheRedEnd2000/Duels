package de.theredend2000.duels.util;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;

import java.util.Locale;

public final class LazyLocation {
    private final String world;
    private final double x;
    private final double y;
    private final double z;
    private final float yaw;
    private final float pitch;

    public LazyLocation(String world, double x, double y, double z, float yaw, float pitch) {
        this.world = world;
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        this.pitch = pitch;
    }

    public static LazyLocation of(Location location) {
        if (location == null || location.getWorld() == null) return null;
        return new LazyLocation(location.getWorld().getName(), location.getX(), location.getY(), location.getZ(),
                location.getYaw(), location.getPitch());
    }

    public static LazyLocation centered(Location location) {
        if (location == null || location.getWorld() == null) return null;
        return new LazyLocation(location.getWorld().getName(), location.getBlockX() + 0.5D, location.getY(),
                location.getBlockZ() + 0.5D, Math.round(location.getYaw() / 45f) * 45f, 0f);
    }

    public static LazyLocation parse(String raw) {
        if (raw == null || raw.trim().isEmpty()) return null;
        String[] parts = raw.split(";");
        if (parts.length < 4) return null;
        try {
            return new LazyLocation(parts[0],
                    Double.parseDouble(parts[1]), Double.parseDouble(parts[2]), Double.parseDouble(parts[3]),
                    parts.length > 4 ? Float.parseFloat(parts[4]) : 0f,
                    parts.length > 5 ? Float.parseFloat(parts[5]) : 0f);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public String serialize() {
        return world + ";" + fmt(x) + ";" + fmt(y) + ";" + fmt(z) + ";" + fmt(yaw) + ";" + fmt(pitch);
    }

    private static String fmt(double value) {
        return String.format(Locale.ROOT, "%.3f", value);
    }

    public Location toLocation() {
        World w = Bukkit.getWorld(world);
        return w == null ? null : new Location(w, x, y, z, yaw, pitch);
    }

    public String getWorld() {
        return world;
    }

    public double getX() {
        return x;
    }

    public double getY() {
        return y;
    }

    public double getZ() {
        return z;
    }

    public int getBlockX() {
        return (int) Math.floor(x);
    }

    public int getBlockY() {
        return (int) Math.floor(y);
    }

    public int getBlockZ() {
        return (int) Math.floor(z);
    }

    public String toDisplay() {
        return world + " " + getBlockX() + ", " + getBlockY() + ", " + getBlockZ();
    }

    @Override
    public String toString() {
        return serialize();
    }
}
