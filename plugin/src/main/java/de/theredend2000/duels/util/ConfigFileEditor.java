package de.theredend2000.duels.util;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

public final class ConfigFileEditor {
    private ConfigFileEditor() {
    }

    public static boolean setValue(File file, String path, String value) throws IOException {
        List<String> lines = Files.readAllLines(file.toPath(), StandardCharsets.UTF_8);
        String[] keys = path.split("\\.");
        List<String> stack = new ArrayList<>();
        List<Integer> indents = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith("-")) continue;
            int colon = trimmed.indexOf(':');
            if (colon < 0) continue;
            int indent = line.length() - line.replaceAll("^\\s+", "").length();
            while (!indents.isEmpty() && indents.get(indents.size() - 1) >= indent) {
                indents.remove(indents.size() - 1);
                stack.remove(stack.size() - 1);
            }
            String key = trimmed.substring(0, colon).trim();
            stack.add(key);
            indents.add(indent);
            if (stack.size() == keys.length && String.join(".", stack).equals(path)) {
                String comment = "";
                int hash = trimmed.indexOf(" #", colon);
                if (hash > 0) comment = " " + trimmed.substring(hash + 1);
                lines.set(i, line.substring(0, indent) + key + ": " + value + comment);
                Files.write(file.toPath(), lines, StandardCharsets.UTF_8);
                return true;
            }
        }
        return false;
    }
}
