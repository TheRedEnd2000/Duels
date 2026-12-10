package de.theredend2000.duels.platform;

import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;

public interface PlatformAdapter {
    String getName();

    boolean hasOffHand();

    ItemStack[] getStorageContents(PlayerInventory inventory);

    void setStorageContents(PlayerInventory inventory, ItemStack[] contents);

    ItemStack getOffHand(PlayerInventory inventory);

    void setOffHand(PlayerInventory inventory, ItemStack item);

    ItemStack getItemInMainHand(Player player);

    boolean isMainHandInteract(PlayerInteractEvent event);

    double getMaxHealth(Player player);

    void setMaxHealth(Player player, double maxHealth);

    void setAttackSpeed(Player player, double value);

    void hidePlayer(Plugin plugin, Player viewer, Player target);

    void showPlayer(Plugin plugin, Player viewer, Player target);

    int getPing(Player player);

    void setItemCooldown(Player player, ItemStack item, int ticks);

    String serializeBlock(Block block);

    void applyBlock(Block block, String serialized);

    void sendBlockChange(Player player, org.bukkit.Location location, String serialized);

    int getMinHeight(World world);

    int getMaxHeight(World world);

    void applyHideTooltip(ItemMeta meta);

    void applySkullTexture(ItemMeta meta, String base64Texture);

    void applySkullOwner(ItemMeta meta, OfflinePlayer owner);

    ItemStack createPlayerHead();

    int getScoreboardTextLimit();

    int getObjectiveTitleLimit();
}
