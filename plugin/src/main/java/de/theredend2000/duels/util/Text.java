package de.theredend2000.duels.util;

import de.theredend2000.duels.Main;
import net.kyori.adventure.platform.bukkit.BukkitAudiences;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.title.Title;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class Text {
    private static final DecimalFormat ONE_DECIMAL = new DecimalFormat("0.#", DecimalFormatSymbols.getInstance(Locale.ENGLISH));
    private static final DecimalFormat TWO_DECIMALS = new DecimalFormat("0.##", DecimalFormatSymbols.getInstance(Locale.ENGLISH));

    private Text() {
    }

    public static String color(String text) {
        if (text == null) return "";
        return HexColor.color(text, '&');
    }

    public static List<String> color(List<String> lines) {
        List<String> result = new ArrayList<>();
        if (lines == null) return result;
        for (String line : lines) {
            result.add(color(line));
        }
        return result;
    }

    public static String strip(String text) {
        return text == null ? "" : ChatColor.stripColor(color(text));
    }

    public static void actionBar(Player player, String message) {
        BukkitAudiences audiences = audiences();
        if (audiences == null || player == null) return;
        try {
            audiences.player(player).sendActionBar(component(message));
        } catch (Throwable ignored) {
        }
    }

    public static void title(Player player, String title, String subtitle, int fadeIn, int stay, int fadeOut) {
        BukkitAudiences audiences = audiences();
        if (audiences == null || player == null) return;
        try {
            Title.Times times = Title.Times.times(
                    Duration.ofMillis(fadeIn * 50L), Duration.ofMillis(stay * 50L), Duration.ofMillis(fadeOut * 50L));
            audiences.player(player).showTitle(Title.title(component(title), component(subtitle), times));
        } catch (Throwable ignored) {
        }
    }

    public static void clearTitle(Player player) {
        BukkitAudiences audiences = audiences();
        if (audiences == null || player == null) return;
        try {
            audiences.player(player).clearTitle();
        } catch (Throwable ignored) {
        }
    }

    private static Component component(String legacy) {
        return LegacyComponentSerializer.legacySection().deserialize(color(legacy == null ? "" : legacy));
    }

    private static BukkitAudiences audiences() {
        Main plugin = Main.getInstance();
        return plugin == null ? null : plugin.getAdventure();
    }

    public static String formatDuration(long seconds) {
        if (seconds < 0) seconds = 0;
        long h = seconds / 3600;
        long m = (seconds % 3600) / 60;
        long s = seconds % 60;
        if (h > 0) {
            return String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s);
        }
        return String.format(Locale.ROOT, "%d:%02d", m, s);
    }

    public static String hearts(double health) {
        return ONE_DECIMAL.format(Math.max(0, health) / 2.0D);
    }

    public static String decimal(double value) {
        return TWO_DECIMALS.format(value);
    }

    public static String kd(int kills, int deaths) {
        return decimal(deaths == 0 ? kills : (double) kills / deaths);
    }

    public static String winRate(int wins, int losses) {
        int total = wins + losses;
        if (total == 0) return "0";
        return ONE_DECIMAL.format(wins * 100.0D / total);
    }

    public static String heartBar(double health, double maxHealth) {
        int full = (int) Math.round(Math.max(0, Math.min(maxHealth, health)) / 2.0D);
        int total = (int) Math.round(maxHealth / 2.0D);
        StringBuilder sb = new StringBuilder("§c");
        for (int i = 0; i < total; i++) {
            if (i == full) sb.append("§7");
            sb.append('❤');
        }
        return sb.toString();
    }

    public static String capitalize(String enumName) {
        if (enumName == null || enumName.isEmpty()) return "";
        String[] parts = enumName.toLowerCase(Locale.ROOT).split("_");
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return sb.toString();
    }

    public static boolean isValidName(String name) {
        return name != null && name.matches("[A-Za-z0-9_-]{1,32}");
    }
}
