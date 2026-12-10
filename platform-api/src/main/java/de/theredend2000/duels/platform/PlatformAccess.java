package de.theredend2000.duels.platform;

import org.bukkit.Bukkit;

public final class PlatformAccess {
    private static volatile PlatformAdapter adapter;

    private PlatformAccess() {
    }

    public static PlatformAdapter get() {
        PlatformAdapter local = adapter;
        if (local != null) {
            return local;
        }
        synchronized (PlatformAccess.class) {
            if (adapter == null) {
                adapter = loadAdapter();
            }
            return adapter;
        }
    }

    private static PlatformAdapter loadAdapter() {
        MinecraftVersion version = MinecraftVersion.get();
        String implClass;
        if (version.isLessThan(1, 9, 0)) {
            implClass = "de.theredend2000.duels.platform.impl.Spigot18PlatformAdapter";
        } else if (version.isLessThan(1, 13, 0)) {
            implClass = "de.theredend2000.duels.platform.impl.Spigot19PlatformAdapter";
        } else if (version.isLessThan(1, 20, 5)) {
            implClass = "de.theredend2000.duels.platform.impl.Spigot113PlatformAdapter";
        } else {
            implClass = "de.theredend2000.duels.platform.impl.Spigot1205PlatformAdapter";
        }
        try {
            Class<?> clazz = Class.forName(implClass, true, PlatformAccess.class.getClassLoader());
            Object instance = clazz.getDeclaredConstructor().newInstance();
            if (!(instance instanceof PlatformAdapter)) {
                throw new IllegalStateException("Not a PlatformAdapter: " + implClass);
            }
            Bukkit.getLogger().info("[Duels] Using platform adapter " + ((PlatformAdapter) instance).getName() + " (MC " + version + ")");
            return (PlatformAdapter) instance;
        } catch (Throwable t) {
            throw new IllegalStateException("Failed to load platform adapter " + implClass + " (MC " + version + ")", t);
        }
    }
}
