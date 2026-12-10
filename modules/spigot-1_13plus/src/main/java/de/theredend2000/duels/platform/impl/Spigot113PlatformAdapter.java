package de.theredend2000.duels.platform.impl;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.OfflinePlayer;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.lang.reflect.Method;

public class Spigot113PlatformAdapter extends Spigot19PlatformAdapter {
    @Override
    public String getName() {
        return "Spigot 1.13+";
    }

    @Override
    public String serializeBlock(Block block) {
        return block.getBlockData().getAsString();
    }

    @Override
    public void sendBlockChange(Player player, org.bukkit.Location location, String serialized) {
        if (serialized == null) return;
        BlockData data;
        try {
            data = Bukkit.createBlockData(serialized);
        } catch (IllegalArgumentException e) {
            int idx = serialized.indexOf(':');
            String name = idx > 0 && !serialized.startsWith("minecraft:") ? serialized.substring(0, idx) : serialized;
            Material material = Material.matchMaterial(name);
            if (material == null || !material.isBlock()) return;
            data = material.createBlockData();
        }
        player.sendBlockChange(location, data);
    }

    @Override
    public void applyBlock(Block block, String serialized) {
        if (serialized == null) return;
        BlockData data;
        try {
            data = Bukkit.createBlockData(serialized);
        } catch (IllegalArgumentException e) {
            int idx = serialized.indexOf(':');
            String name = idx > 0 && !serialized.startsWith("minecraft:") ? serialized.substring(0, idx) : serialized;
            Material material = Material.matchMaterial(name);
            if (material == null || !material.isBlock()) return;
            data = material.createBlockData();
        }
        if (!block.getBlockData().equals(data)) {
            block.setBlockData(data, false);
        }
    }

    @Override
    public int getMinHeight(World world) {
        try {
            Method method = World.class.getMethod("getMinHeight");
            return (Integer) method.invoke(world);
        } catch (Throwable ignored) {
            return 0;
        }
    }

    @Override
    public ItemStack createPlayerHead() {
        return new ItemStack(Material.PLAYER_HEAD);
    }

    @Override
    public void applySkullOwner(ItemMeta meta, OfflinePlayer owner) {
        if (meta instanceof SkullMeta && owner != null) {
            ((SkullMeta) meta).setOwningPlayer(owner);
        }
    }

    @Override
    public int getScoreboardTextLimit() {
        return 64;
    }

    @Override
    public int getObjectiveTitleLimit() {
        return 128;
    }
}
