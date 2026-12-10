package de.theredend2000.duels.util;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

public class ConfigUpdater {
    private static final int INDENTATION_SIZE = 2;
    private static final int MARK_BUFFER_SIZE = 8192;
    private static final VersionComparator VERSION_COMPARATOR = new VersionComparator();

    @FunctionalInterface
    public interface MigrationCallback {
        void migrate(FileConfiguration config, String currentVersion, String newVersion);
    }

    public static void update(Plugin plugin, String resourceName, File file) {
        update(plugin, resourceName, file, null);
    }

    public static void update(Plugin plugin, String resourceName, File file, MigrationCallback migrator) {
        FileConfiguration userConfig = YamlConfiguration.loadConfiguration(file);

        if (!file.exists()) {
            plugin.saveResource(resourceName, false);
            return;
        }

        String currentVersion = resolveVersion(
            plugin,
            userConfig.get("config-version"),
            file.getName(),
            "0"
        );

        String newVersion;
        try (InputStream resource = plugin.getResource(resourceName)) {
            if (resource == null) return;

            FileConfiguration defaultConfig = YamlConfiguration.loadConfiguration(new InputStreamReader(resource, StandardCharsets.UTF_8));
            newVersion = resolveVersion(
                plugin,
                defaultConfig.get("config-version"),
                resourceName,
                "1"
            );
        } catch (IOException e) {
            plugin.getLogger().severe("Failed to read default config version: " + e.getMessage());
            return;
        }

        if (VERSION_COMPARATOR.compare(currentVersion, newVersion) >= 0) {
            return;
        }

        if (migrator != null) {
            migrator.migrate(userConfig, currentVersion, newVersion);
        }

        plugin.getLogger().info("Updating " + resourceName + " from version " + currentVersion + " to " + newVersion + "...");

        createBackup(plugin, file);

        File tempFile = new File(file.getParentFile(), file.getName() + ".tmp");
        try (InputStream resource = plugin.getResource(resourceName)) {
            if (resource == null) {
                plugin.getLogger().severe("Resource " + resourceName + " not found in JAR");
                return;
            }

            List<String> newLines = updateLines(resource, userConfig);

            try (BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(tempFile), StandardCharsets.UTF_8))) {
                for (String line : newLines) {
                    writer.write(line);
                    writer.newLine();
                }
            }

            try {
                Files.move(tempFile.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException e) {
                Files.move(tempFile.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }

            plugin.getLogger().info("Successfully updated " + resourceName);
        } catch (IOException e) {
            plugin.getLogger().severe("Failed to update " + resourceName + ": " + e.getMessage());
            if (tempFile.exists()) {
                tempFile.delete();
            }
        }
    }

    private static void createBackup(Plugin plugin, File file) {
        try {
            File backup = new File(file.getParentFile(), file.getName() + ".bak");
            if (backup.exists()) backup.delete();
            Files.copy(file.toPath(), backup.toPath());
        } catch (IOException e) {
            plugin.getLogger().warning("Failed to create backup for " + file.getName());
        }
    }

    private static String resolveVersion(Plugin plugin, Object rawValue, String sourceName, String fallback) {
        if (rawValue == null) {
            return fallback;
        }

        String normalized = String.valueOf(rawValue).trim();
        if (normalized.matches("\\d+(?:\\.\\d+)*")) {
            return normalizeVersion(normalized);
        }

        plugin.getLogger().warning("Invalid config-version '" + rawValue + "' in " + sourceName + "; using " + fallback + " instead.");
        return fallback;
    }

    private static String normalizeVersion(String version) {
        String normalized = version;
        while (normalized.endsWith(".0")) {
            normalized = normalized.substring(0, normalized.length() - 2);
        }
        return normalized;
    }

    private static List<String> updateLines(InputStream resource, FileConfiguration userConfig) throws IOException {
        List<String> lines = new ArrayList<>();

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(resource, StandardCharsets.UTF_8))) {
            String line;

            List<String> pathStack = new ArrayList<>();

            while ((line = reader.readLine()) != null) {
                if (shouldSkipLine(line)) {
                    lines.add(line);
                    continue;
                }

                int indentation = getIndentation(line);
                int depth = indentation / INDENTATION_SIZE;

                while (pathStack.size() > depth) {
                    pathStack.remove(pathStack.size() - 1);
                }

                String key = getKeyFromLine(line);
                if (key == null) {
                    lines.add(line);
                    continue;
                }

                pathStack.add(key);
                String fullPath = String.join(".", pathStack);

                if (fullPath.equals("config-version")) {
                    lines.add(line);
                } else if (userConfig.contains(fullPath)) {
                    Object userValue = userConfig.get(fullPath);

                    if (userValue instanceof ConfigurationSection) {
                        lines.add(line);
                    } else if (userValue instanceof List) {
                        writeList(lines, indentation, key, (List<?>) userValue);
                        skipListInResource(reader, indentation);
                    } else {
                        lines.add(getIndentationString(indentation) + key + ": " + formatValue(userValue));
                    }
                } else {
                    lines.add(line);
                }
            }
        }

        return lines;
    }

    private static boolean shouldSkipLine(String line) {
        String trimmed = line.trim();
        return trimmed.isEmpty() || trimmed.startsWith("#");
    }

    private static void writeList(List<String> lines, int indentation, String key, List<?> list) {
        lines.add(getIndentationString(indentation) + key + ":");
        for (Object item : list) {
            if (item instanceof String) {
                lines.add(getIndentationString(indentation) + "  - \"" + escapeString((String) item) + "\"");
            } else {
                lines.add(getIndentationString(indentation) + "  - " + item);
            }
        }
    }

    private static void skipListInResource(BufferedReader reader, int indentation) throws IOException {
        reader.mark(MARK_BUFFER_SIZE);
        String nextLine;
        while ((nextLine = reader.readLine()) != null) {
            int nextIndent = getIndentation(nextLine);
            if (!nextLine.trim().isEmpty() && !nextLine.trim().startsWith("-") && nextIndent <= indentation) {
                reader.reset();
                break;
            }
            reader.mark(MARK_BUFFER_SIZE);
        }
    }

    private static String formatValue(Object value) {
        if (value instanceof String) {
            return "\"" + escapeString((String) value) + "\"";
        }
        return String.valueOf(value);
    }

    private static int getIndentation(String line) {
        int count = 0;
        for (char c : line.toCharArray()) {
            if (c == ' ') count++;
            else break;
        }
        return count;
    }

    private static String getIndentationString(int n) {
        return new String(new char[n]).replace("\0", " ");
    }

    private static String getKeyFromLine(String line) {
        String trimmed = line.trim();
        if (trimmed.startsWith("-") || trimmed.startsWith("#")) return null;
        int colonIndex = trimmed.indexOf(':');
        if (colonIndex == -1) return null;
        return trimmed.substring(0, colonIndex);
    }

    private static String escapeString(String str) {
        return str.replace("\"", "\\\"");
    }
}
