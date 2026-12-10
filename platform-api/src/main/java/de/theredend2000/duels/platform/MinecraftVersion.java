package de.theredend2000.duels.platform;

import org.bukkit.Bukkit;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class MinecraftVersion {
    private static final Pattern VERSION_PATTERN = Pattern.compile("^(\\d+)\\.(\\d+)(?:\\.(\\d+))?.*$");
    private static volatile MinecraftVersion current;

    private final int major;
    private final int minor;
    private final int patch;

    private MinecraftVersion(int major, int minor, int patch) {
        this.major = major;
        this.minor = minor;
        this.patch = patch;
    }

    public static MinecraftVersion get() {
        MinecraftVersion local = current;
        if (local == null) {
            local = detect();
            current = local;
        }
        return local;
    }

    static MinecraftVersion detect() {
        String raw = Bukkit.getBukkitVersion();
        String base = raw == null ? "" : raw.split("-")[0];
        Matcher m = VERSION_PATTERN.matcher(base);
        if (!m.matches()) {
            Bukkit.getLogger().warning("[Duels] Failed to parse Minecraft version '" + raw + "', defaulting to 1.8.8");
            return new MinecraftVersion(1, 8, 8);
        }
        return new MinecraftVersion(parse(m.group(1), 1), parse(m.group(2), 8), parse(m.group(3), 0));
    }

    public boolean isAtLeast(int otherMajor, int otherMinor, int otherPatch) {
        return !isLessThan(otherMajor, otherMinor, otherPatch);
    }

    public boolean isLessThan(int otherMajor, int otherMinor, int otherPatch) {
        if (major != otherMajor) return major < otherMajor;
        if (minor != otherMinor) return minor < otherMinor;
        return patch < otherPatch;
    }

    private static int parse(String s, int fallback) {
        if (s == null) return fallback;
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    @Override
    public String toString() {
        return major + "." + minor + "." + patch;
    }
}
