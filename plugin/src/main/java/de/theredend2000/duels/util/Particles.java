package de.theredend2000.duels.util;

import org.bukkit.Effect;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.lang.reflect.Method;

public final class Particles {

    private static Object particle;
    private static Method spawnParticle;
    private static Effect legacy;
    private static boolean loaded;

    private Particles() {
    }

    private static void load() {
        if (loaded) return;
        loaded = true;
        try {
            Class<?> particleClass = Class.forName("org.bukkit.Particle");
            for (String name : new String[]{"HAPPY_VILLAGER", "VILLAGER_HAPPY"}) {
                try {
                    particle = particleClass.getField(name).get(null);
                    break;
                } catch (NoSuchFieldException ignored) {
                }
            }
            spawnParticle = Player.class.getMethod("spawnParticle", particleClass, Location.class, int.class);
        } catch (Exception e) {
            particle = null;
            try {
                legacy = Effect.valueOf("HAPPY_VILLAGER");
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    public static void show(Player player, Location location) {
        load();
        try {
            if (particle != null && spawnParticle != null) {
                spawnParticle.invoke(player, particle, location, 1);
            } else if (legacy != null) {
                player.playEffect(location, legacy, 0);
            }
        } catch (Exception ignored) {
        }
    }
}
