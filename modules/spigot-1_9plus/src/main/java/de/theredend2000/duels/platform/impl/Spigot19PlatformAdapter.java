package de.theredend2000.duels.platform.impl;

import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

public class Spigot19PlatformAdapter extends Spigot18PlatformAdapter {
    private Attribute maxHealthAttribute;
    private Attribute attackSpeedAttribute;
    private boolean attributesResolved;

    @Override
    public String getName() {
        return "Spigot 1.9+";
    }

    @Override
    public boolean hasOffHand() {
        return true;
    }

    @Override
    public ItemStack[] getStorageContents(PlayerInventory inventory) {
        ItemStack[] storage = inventory.getStorageContents();
        ItemStack[] result = new ItemStack[36];
        System.arraycopy(storage, 0, result, 0, Math.min(36, storage.length));
        return result;
    }

    @Override
    public void setStorageContents(PlayerInventory inventory, ItemStack[] contents) {
        ItemStack[] result = new ItemStack[36];
        if (contents != null) {
            System.arraycopy(contents, 0, result, 0, Math.min(36, contents.length));
        }
        inventory.setStorageContents(result);
    }

    @Override
    public ItemStack getOffHand(PlayerInventory inventory) {
        return inventory.getItemInOffHand();
    }

    @Override
    public void setOffHand(PlayerInventory inventory, ItemStack item) {
        inventory.setItemInOffHand(item);
    }

    @Override
    public ItemStack getItemInMainHand(Player player) {
        return player.getInventory().getItemInMainHand();
    }

    @Override
    public boolean isMainHandInteract(PlayerInteractEvent event) {
        return event.getHand() == null || event.getHand() == EquipmentSlot.HAND;
    }

    private void resolveAttributes() {
        if (attributesResolved) return;
        attributesResolved = true;
        maxHealthAttribute = findAttribute("MAX_HEALTH", "GENERIC_MAX_HEALTH");
        attackSpeedAttribute = findAttribute("ATTACK_SPEED", "GENERIC_ATTACK_SPEED");
    }

    private static Attribute findAttribute(String... names) {
        for (String name : names) {
            try {
                Field field = Attribute.class.getField(name);
                Object value = field.get(null);
                if (value instanceof Attribute) {
                    return (Attribute) value;
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    @Override
    public double getMaxHealth(Player player) {
        resolveAttributes();
        if (maxHealthAttribute != null) {
            AttributeInstance instance = player.getAttribute(maxHealthAttribute);
            if (instance != null) return instance.getValue();
        }
        return super.getMaxHealth(player);
    }

    @Override
    public void setMaxHealth(Player player, double maxHealth) {
        resolveAttributes();
        if (maxHealthAttribute != null) {
            AttributeInstance instance = player.getAttribute(maxHealthAttribute);
            if (instance != null) {
                instance.setBaseValue(maxHealth);
                return;
            }
        }
        super.setMaxHealth(player, maxHealth);
    }

    @Override
    public void setAttackSpeed(Player player, double value) {
        resolveAttributes();
        if (attackSpeedAttribute == null) return;
        AttributeInstance instance = player.getAttribute(attackSpeedAttribute);
        if (instance == null) return;
        instance.setBaseValue(value > 0 ? value : 4.0D);
    }

    @Override
    public void hidePlayer(Plugin plugin, Player viewer, Player target) {
        try {
            Method method = Player.class.getMethod("hidePlayer", Plugin.class, Player.class);
            method.invoke(viewer, plugin, target);
        } catch (Throwable ignored) {
            super.hidePlayer(plugin, viewer, target);
        }
    }

    @Override
    public void showPlayer(Plugin plugin, Player viewer, Player target) {
        try {
            Method method = Player.class.getMethod("showPlayer", Plugin.class, Player.class);
            method.invoke(viewer, plugin, target);
        } catch (Throwable ignored) {
            super.showPlayer(plugin, viewer, target);
        }
    }

    @Override
    public int getPing(Player player) {
        try {
            Method method = Player.class.getMethod("getPing");
            return (Integer) method.invoke(player);
        } catch (Throwable ignored) {
            return super.getPing(player);
        }
    }

    @Override
    public void setItemCooldown(Player player, ItemStack item, int ticks) {
        if (item == null) return;
        try {
            Method method = player.getClass().getMethod("setCooldown", Material.class, int.class);
            method.invoke(player, item.getType(), ticks);
        } catch (Throwable ignored) {
        }
    }
}
