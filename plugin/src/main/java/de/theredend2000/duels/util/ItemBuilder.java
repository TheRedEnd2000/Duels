package de.theredend2000.duels.util;

import com.cryptomorin.xseries.XMaterial;
import de.theredend2000.duels.platform.PlatformAccess;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.OfflinePlayer;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.LeatherArmorMeta;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class ItemBuilder {
    private static Enchantment glowEnchantment;
    private static boolean glowResolved;

    private ItemStack item;
    private ItemMeta meta;
    private String skullTexture;
    private OfflinePlayer skullOwner;

    public ItemBuilder(XMaterial material) {
        ItemStack parsed = material == null ? null : material.parseItem();
        this.item = parsed != null ? parsed : new ItemStack(Material.STONE);
        this.meta = ensureMeta();
    }

    public ItemBuilder(Material material) {
        this.item = new ItemStack(material == null ? Material.STONE : material);
        this.meta = ensureMeta();
    }

    public ItemBuilder(ItemStack item) {
        this.item = item == null ? new ItemStack(Material.STONE) : item.clone();
        this.meta = ensureMeta();
    }

    public static ItemBuilder of(String materialName, XMaterial fallback) {
        return new ItemBuilder(Materials.match(materialName, fallback));
    }

    private ItemMeta ensureMeta() {
        if (meta != null) return meta;
        meta = item.getItemMeta();
        if (meta == null) {
            try {
                meta = Bukkit.getItemFactory().getItemMeta(item.getType());
            } catch (Exception ignored) {
            }
        }
        return meta;
    }

    public ItemBuilder name(String name) {
        if (ensureMeta() != null) meta.setDisplayName(Text.color(name));
        return this;
    }

    public ItemBuilder lore(List<String> lore) {
        if (ensureMeta() != null) meta.setLore(Text.color(lore));
        return this;
    }

    public ItemBuilder lore(String... lore) {
        return lore(Arrays.asList(lore));
    }

    public ItemBuilder addLore(String... lines) {
        if (ensureMeta() == null) return this;
        List<String> lore = meta.hasLore() ? new ArrayList<>(meta.getLore()) : new ArrayList<String>();
        for (String line : lines) {
            lore.add(Text.color(line));
        }
        meta.setLore(lore);
        return this;
    }

    public ItemBuilder addLore(List<String> lines) {
        return addLore(lines.toArray(new String[0]));
    }

    public ItemBuilder amount(int amount) {
        item.setAmount(Math.max(1, Math.min(64, amount)));
        return this;
    }

    public ItemBuilder hideFlags() {
        if (ensureMeta() != null) meta.addItemFlags(ItemFlag.values());
        return this;
    }

    public ItemBuilder glow(boolean glow) {
        if (!glow || ensureMeta() == null) return this;
        Enchantment enchantment = glowEnchantment();
        if (enchantment != null) {
            meta.addEnchant(enchantment, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        }
        return this;
    }

    public ItemBuilder color(Color color) {
        if (ensureMeta() instanceof LeatherArmorMeta) {
            ((LeatherArmorMeta) meta).setColor(color);
        }
        return this;
    }

    public ItemBuilder skullTexture(String base64) {
        this.skullTexture = base64;
        return this;
    }

    public ItemBuilder skullOwner(OfflinePlayer owner) {
        this.skullOwner = owner;
        return this;
    }

    public ItemBuilder hideTooltip() {
        if (ensureMeta() != null) {
            meta.setDisplayName(" ");
            PlatformAccess.get().applyHideTooltip(meta);
        }
        return this;
    }

    public ItemStack build() {
        if (skullTexture != null || skullOwner != null) {
            ItemStack head = PlatformAccess.get().createPlayerHead();
            ItemMeta headMeta = head.getItemMeta();
            if (meta != null && headMeta != null) {
                if (meta.hasDisplayName()) headMeta.setDisplayName(meta.getDisplayName());
                if (meta.hasLore()) headMeta.setLore(meta.getLore());
                headMeta.addItemFlags(meta.getItemFlags().toArray(new ItemFlag[0]));
            }
            head.setAmount(item.getAmount());
            item = head;
            meta = headMeta;
            if (meta != null) {
                if (skullTexture != null) {
                    PlatformAccess.get().applySkullTexture(meta, skullTexture);
                } else {
                    PlatformAccess.get().applySkullOwner(meta, skullOwner);
                }
            }
        }
        if (meta != null) {
            item.setItemMeta(meta);
        }
        return item;
    }

    private static Enchantment glowEnchantment() {
        if (glowResolved) return glowEnchantment;
        glowResolved = true;
        for (String name : new String[]{"UNBREAKING", "DURABILITY", "LURE", "LUCK_OF_THE_SEA"}) {
            try {
                Field field = Enchantment.class.getField(name);
                Object value = field.get(null);
                if (value instanceof Enchantment) {
                    glowEnchantment = (Enchantment) value;
                    break;
                }
            } catch (Throwable ignored) {
            }
        }
        return glowEnchantment;
    }
}
