package de.theredend2000.duels.platform.impl;

import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

public class Spigot1205PlatformAdapter extends Spigot113PlatformAdapter {
    @Override
    public String getName() {
        return "Spigot 1.20.5+";
    }

    @Override
    public void applyHideTooltip(ItemMeta meta) {
        if (meta == null) return;
        try {
            meta.setHideTooltip(true);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void applySkullTexture(ItemMeta meta, String base64Texture) {
        if (!(meta instanceof SkullMeta)) return;
        applyModernProfile((SkullMeta) meta, base64Texture);
    }
}
