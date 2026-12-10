package de.theredend2000.duels.platform.impl;

import de.theredend2000.duels.platform.PlatformAdapter;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Spigot18PlatformAdapter implements PlatformAdapter {
    private static final Pattern TEXTURE_URL = Pattern.compile("\"url\"\\s*:\\s*\"([^\"]+)\"");

    @Override
    public String getName() {
        return "Spigot 1.8";
    }

    @Override
    public boolean hasOffHand() {
        return false;
    }

    @Override
    public ItemStack[] getStorageContents(PlayerInventory inventory) {
        ItemStack[] contents = inventory.getContents();
        ItemStack[] result = new ItemStack[36];
        for (int i = 0; i < Math.min(36, contents.length); i++) {
            result[i] = contents[i];
        }
        return result;
    }

    @Override
    public void setStorageContents(PlayerInventory inventory, ItemStack[] contents) {
        for (int i = 0; i < 36; i++) {
            inventory.setItem(i, contents != null && i < contents.length ? contents[i] : null);
        }
    }

    @Override
    public ItemStack getOffHand(PlayerInventory inventory) {
        return null;
    }

    @Override
    public void setOffHand(PlayerInventory inventory, ItemStack item) {
    }

    @Override
    @SuppressWarnings("deprecation")
    public ItemStack getItemInMainHand(Player player) {
        return player.getItemInHand();
    }

    @Override
    public boolean isMainHandInteract(PlayerInteractEvent event) {
        return true;
    }

    @Override
    @SuppressWarnings("deprecation")
    public double getMaxHealth(Player player) {
        return player.getMaxHealth();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void setMaxHealth(Player player, double maxHealth) {
        player.setMaxHealth(maxHealth);
    }

    @Override
    public void setAttackSpeed(Player player, double value) {
    }

    @Override
    @SuppressWarnings("deprecation")
    public void hidePlayer(Plugin plugin, Player viewer, Player target) {
        viewer.hidePlayer(target);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void showPlayer(Plugin plugin, Player viewer, Player target) {
        viewer.showPlayer(target);
    }

    @Override
    public int getPing(Player player) {
        try {
            Object handle = player.getClass().getMethod("getHandle").invoke(player);
            Field ping = handle.getClass().getField("ping");
            return ping.getInt(handle);
        } catch (Throwable ignored) {
            return 0;
        }
    }

    @Override
    public void setItemCooldown(Player player, ItemStack item, int ticks) {
    }

    @Override
    @SuppressWarnings("deprecation")
    public String serializeBlock(Block block) {
        return block.getType().name() + ":" + block.getData();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void applyBlock(Block block, String serialized) {
        if (serialized == null) return;
        int idx = serialized.lastIndexOf(':');
        String name = idx > 0 ? serialized.substring(0, idx) : serialized;
        byte data = 0;
        if (idx > 0) {
            try {
                data = Byte.parseByte(serialized.substring(idx + 1));
            } catch (NumberFormatException ignored) {
            }
        }
        Material material = Material.matchMaterial(name);
        if (material == null) return;
        if (block.getType() != material) {
            block.setType(material, false);
        }
        if (block.getData() != data) {
            block.setData(data, false);
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void sendBlockChange(Player player, org.bukkit.Location location, String serialized) {
        if (serialized == null) return;
        int idx = serialized.lastIndexOf(':');
        String name = idx > 0 ? serialized.substring(0, idx) : serialized;
        byte data = 0;
        if (idx > 0) {
            try {
                data = Byte.parseByte(serialized.substring(idx + 1));
            } catch (NumberFormatException ignored) {
            }
        }
        Material material = Material.matchMaterial(name);
        if (material == null) return;
        player.sendBlockChange(location, material, data);
    }

    @Override
    public int getMinHeight(World world) {
        return 0;
    }

    @Override
    public int getMaxHeight(World world) {
        return world.getMaxHeight();
    }

    @Override
    public void applyHideTooltip(ItemMeta meta) {
    }

    @Override
    public void applySkullTexture(ItemMeta meta, String base64Texture) {
        if (!(meta instanceof SkullMeta) || base64Texture == null || base64Texture.isEmpty()) {
            return;
        }
        if (applyModernProfile((SkullMeta) meta, base64Texture)) {
            return;
        }
        applyGameProfile((SkullMeta) meta, base64Texture);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void applySkullOwner(ItemMeta meta, OfflinePlayer owner) {
        if (meta instanceof SkullMeta && owner != null && owner.getName() != null) {
            ((SkullMeta) meta).setOwner(owner.getName());
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public ItemStack createPlayerHead() {
        return new ItemStack(Material.SKULL_ITEM, 1, (short) 3);
    }

    @Override
    public int getScoreboardTextLimit() {
        return 16;
    }

    @Override
    public int getObjectiveTitleLimit() {
        return 32;
    }

    protected boolean applyModernProfile(SkullMeta meta, String base64Texture) {
        try {
            String url = extractTextureUrl(base64Texture);
            if (url == null) return false;
            Method create = Bukkit.class.getMethod("createPlayerProfile", UUID.class, String.class);
            UUID id = UUID.nameUUIDFromBytes(base64Texture.getBytes(StandardCharsets.UTF_8));
            Object profile = create.invoke(null, id, "duels");
            Object textures = profile.getClass().getMethod("getTextures").invoke(profile);
            textures.getClass().getMethod("setSkin", URL.class).invoke(textures, new URL(url));
            Class<?> texturesClass = Class.forName("org.bukkit.profile.PlayerTextures");
            Class<?> profileClass = Class.forName("org.bukkit.profile.PlayerProfile");
            profileClass.getMethod("setTextures", texturesClass).invoke(profile, textures);
            SkullMeta.class.getMethod("setOwnerProfile", profileClass).invoke(meta, profile);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    protected void applyGameProfile(SkullMeta meta, String base64Texture) {
        try {
            Class<?> gameProfileClass = Class.forName("com.mojang.authlib.GameProfile");
            Class<?> propertyClass = Class.forName("com.mojang.authlib.properties.Property");
            UUID id = UUID.nameUUIDFromBytes(base64Texture.getBytes(StandardCharsets.UTF_8));
            Object profile = gameProfileClass.getConstructor(UUID.class, String.class).newInstance(id, "duels");
            Constructor<?> propertyConstructor = propertyClass.getConstructor(String.class, String.class);
            Object property = propertyConstructor.newInstance("textures", base64Texture);
            Object propertyMap = gameProfileClass.getMethod("getProperties").invoke(profile);
            propertyMap.getClass().getMethod("put", Object.class, Object.class).invoke(propertyMap, "textures", property);

            try {
                Method setProfile = meta.getClass().getDeclaredMethod("setProfile", gameProfileClass);
                setProfile.setAccessible(true);
                setProfile.invoke(meta, profile);
            } catch (NoSuchMethodException e) {
                Field field = meta.getClass().getDeclaredField("profile");
                field.setAccessible(true);
                field.set(meta, profile);
            }
        } catch (Throwable ignored) {
        }
    }

    protected static String extractTextureUrl(String base64Texture) {
        try {
            String json = new String(Base64.getDecoder().decode(base64Texture.trim()), StandardCharsets.UTF_8);
            Matcher matcher = TEXTURE_URL.matcher(json);
            return matcher.find() ? matcher.group(1) : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
