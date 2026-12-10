package de.theredend2000.duels.util;

import com.cryptomorin.xseries.XMaterial;
import com.cryptomorin.xseries.XSound;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public final class Materials {
    private static final Map<String, String> POTION_ALIASES = new HashMap<>();

    static {
        alias("SLOW", "SLOWNESS");
        alias("FAST_DIGGING", "HASTE");
        alias("SLOW_DIGGING", "MINING_FATIGUE");
        alias("INCREASE_DAMAGE", "STRENGTH");
        alias("HEAL", "INSTANT_HEALTH");
        alias("HARM", "INSTANT_DAMAGE");
        alias("JUMP", "JUMP_BOOST");
        alias("CONFUSION", "NAUSEA");
        alias("DAMAGE_RESISTANCE", "RESISTANCE");
    }

    private Materials() {
    }

    private static void alias(String legacy, String modern) {
        POTION_ALIASES.put(legacy, modern);
        POTION_ALIASES.put(modern, legacy);
    }

    public static XMaterial match(String name, XMaterial fallback) {
        if (name == null || name.trim().isEmpty()) return fallback;
        Optional<XMaterial> match = XMaterial.matchXMaterial(name.trim().toUpperCase(Locale.ROOT));
        if (match.isPresent() && match.get().isSupported()) {
            return match.get();
        }
        return fallback;
    }

    public static boolean isAir(ItemStack item) {
        return item == null || isAir(item.getType());
    }

    public static boolean isAir(Material material) {
        if (material == null) return true;
        String name = material.name();
        return name.equals("AIR") || name.equals("CAVE_AIR") || name.equals("VOID_AIR");
    }

    public static boolean is(ItemStack item, XMaterial material) {
        return item != null && material.isSimilar(item);
    }

    public static boolean isNamed(ItemStack item, String... names) {
        if (item == null) return false;
        String type = item.getType().name();
        for (String name : names) {
            if (type.equals(name)) return true;
        }
        return false;
    }

    public static PotionEffectType potion(String name) {
        if (name == null) return null;
        String upper = name.trim().toUpperCase(Locale.ROOT);
        PotionEffectType type = byName(upper);
        if (type == null && POTION_ALIASES.containsKey(upper)) {
            type = byName(POTION_ALIASES.get(upper));
        }
        return type;
    }

    @SuppressWarnings("deprecation")
    private static PotionEffectType byName(String name) {
        try {
            return PotionEffectType.getByName(name);
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static Sound sound(String name) {
        if (name == null) return null;
        Optional<XSound> sound = XSound.matchXSound(name);
        return sound.isPresent() ? sound.get().get() : null;
    }

    public static void play(Player player, String soundName, float volume, float pitch) {
        Sound sound = sound(soundName);
        if (sound == null || player == null) return;
        Location location = player.getLocation();
        player.playSound(location, sound, volume, pitch);
    }

    public static String prettyName(Material material) {
        return material == null ? "" : Text.capitalize(material.name());
    }
}
