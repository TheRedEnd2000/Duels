package de.theredend2000.duels.util;

import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class Effects {
    private static final Map<String, String> MODERN = new HashMap<>();
    private static List<PotionEffectType> allTypes;

    static {
        MODERN.put("SLOW", "SLOWNESS");
        MODERN.put("FAST_DIGGING", "HASTE");
        MODERN.put("SLOW_DIGGING", "MINING_FATIGUE");
        MODERN.put("INCREASE_DAMAGE", "STRENGTH");
        MODERN.put("HEAL", "INSTANT_HEALTH");
        MODERN.put("HARM", "INSTANT_DAMAGE");
        MODERN.put("JUMP", "JUMP_BOOST");
        MODERN.put("CONFUSION", "NAUSEA");
        MODERN.put("DAMAGE_RESISTANCE", "RESISTANCE");
    }

    private Effects() {
    }

    public static String key(PotionEffectType type) {
        String raw = null;
        try {
            Method getKey = type.getClass().getMethod("getKey");
            Object namespacedKey = getKey.invoke(type);
            raw = (String) namespacedKey.getClass().getMethod("getKey").invoke(namespacedKey);
        } catch (Throwable ignored) {
        }
        if (raw == null) raw = legacyName(type);
        return normalize(raw);
    }

    @SuppressWarnings("deprecation")
    private static String legacyName(PotionEffectType type) {
        return type.getName();
    }

    public static String normalize(String name) {
        if (name == null) return "";
        String trimmed = name.trim();
        int colon = trimmed.indexOf(':');
        if (colon >= 0) trimmed = trimmed.substring(colon + 1);
        return trimmed.toUpperCase(Locale.ROOT).replace(' ', '_');
    }

    public static String displayName(String key) {
        String normalized = normalize(key);
        String modern = MODERN.get(normalized);
        return Text.capitalize(modern != null ? modern : normalized);
    }

    public static String displayName(PotionEffectType type) {
        return displayName(key(type));
    }

    public static PotionEffectType find(String name) {
        String key = normalize(name);
        if (key.isEmpty()) return null;
        PotionEffectType type = Materials.potion(key);
        if (type != null) return type;
        for (PotionEffectType candidate : all()) {
            if (key(candidate).equals(key)) return candidate;
        }
        return null;
    }

    public static final class Entry {
        public final String key;
        public final int amplifier;
        public final int seconds;

        public Entry(String key, int amplifier, int seconds) {
            this.key = normalize(key);
            this.amplifier = Math.max(0, amplifier);
            this.seconds = seconds;
        }

        public static Entry parse(String raw) {
            if (raw == null) return null;
            String[] parts = raw.trim().split(":");
            int amplifier = 0;
            int seconds = -1;
            int nameParts = parts.length;
            if (parts.length >= 3 && isInt(parts[parts.length - 1]) && isInt(parts[parts.length - 2])) {
                amplifier = Integer.parseInt(parts[parts.length - 2].trim());
                seconds = Integer.parseInt(parts[parts.length - 1].trim());
                nameParts = parts.length - 2;
            } else if (parts.length >= 2 && isInt(parts[parts.length - 1])) {
                amplifier = Integer.parseInt(parts[parts.length - 1].trim());
                nameParts = parts.length - 1;
            }
            StringBuilder name = new StringBuilder();
            for (int i = 0; i < nameParts; i++) {
                if (i > 0) name.append(':');
                name.append(parts[i]);
            }
            return new Entry(name.toString(), amplifier, seconds);
        }

        public PotionEffectType type() {
            return find(key);
        }

        public PotionEffect toEffect() {
            PotionEffectType type = type();
            if (type == null) return null;
            int ticks = seconds < 0 ? Integer.MAX_VALUE : seconds * 20;
            return new PotionEffect(type, ticks, amplifier, false, false);
        }

        public Entry withAmplifier(int value) {
            return new Entry(key, value, seconds);
        }

        public Entry withSeconds(int value) {
            return new Entry(key, amplifier, value);
        }

        public String serialize() {
            return key + ":" + amplifier + ":" + seconds;
        }

        private static boolean isInt(String s) {
            try {
                Integer.parseInt(s.trim());
                return true;
            } catch (NumberFormatException e) {
                return false;
            }
        }
    }

    public static synchronized List<PotionEffectType> all() {
        if (allTypes != null) return allTypes;
        List<PotionEffectType> list = new ArrayList<>();
        try {
            Method values = PotionEffectType.class.getMethod("values");
            for (Object type : (Object[]) values.invoke(null)) {
                if (type != null) list.add((PotionEffectType) type);
            }
        } catch (Throwable ignored) {
            try {
                Class<?> registry = Class.forName("org.bukkit.Registry");
                for (String field : new String[]{"EFFECT", "MOB_EFFECT"}) {
                    try {
                        Field f = registry.getField(field);
                        for (Object type : (Iterable<?>) f.get(null)) list.add((PotionEffectType) type);
                        break;
                    } catch (NoSuchFieldException next) {
                    }
                }
            } catch (Throwable ignoredToo) {
            }
        }
        List<PotionEffectType> unique = new ArrayList<>();
        List<String> seen = new ArrayList<>();
        for (PotionEffectType type : list) {
            String key = key(type);
            if (!seen.contains(key)) {
                seen.add(key);
                unique.add(type);
            }
        }
        unique.sort(Comparator.comparing((PotionEffectType t) -> displayName(t)));
        allTypes = Collections.unmodifiableList(unique);
        return allTypes;
    }
}
