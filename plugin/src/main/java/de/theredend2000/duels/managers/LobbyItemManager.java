package de.theredend2000.duels.managers;

import com.cryptomorin.xseries.XMaterial;
import de.theredend2000.duels.Main;
import de.theredend2000.duels.util.ItemBuilder;
import de.theredend2000.duels.util.Materials;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class LobbyItemManager {
    public static final class LobbyItem {
        private final String key;
        private final int slot;
        private final ItemStack item;
        private final String action;

        private LobbyItem(String key, int slot, ItemStack item, String action) {
            this.key = key;
            this.slot = slot;
            this.item = item;
            this.action = action;
        }

        public String getKey() {
            return key;
        }

        public String getAction() {
            return action;
        }
    }

    private final Main plugin;
    private final Map<String, LobbyItem> items = new LinkedHashMap<>();
    private boolean enabled;
    private boolean clearInventory;
    private List<String> worlds = new ArrayList<>();

    public LobbyItemManager(Main plugin) {
        this.plugin = plugin;
        load();
    }

    public void load() {
        items.clear();
        File file = new File(plugin.getDataFolder(), "lobby-items.yml");
        if (!file.exists()) plugin.saveResource("lobby-items.yml", false);
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        enabled = yaml.getBoolean("enabled", false);
        clearInventory = yaml.getBoolean("clear-inventory-on-join", false);
        worlds = yaml.getStringList("worlds");
        ConfigurationSection section = yaml.getConfigurationSection("items");
        if (section == null) return;
        for (String key : section.getKeys(false)) {
            ConfigurationSection s = section.getConfigurationSection(key);
            if (s == null) continue;
            ItemStack item = ItemBuilder.of(s.getString("material"), XMaterial.STONE)
                    .name(s.getString("name", key))
                    .lore(s.getStringList("lore"))
                    .glow(s.getBoolean("glow", false))
                    .hideFlags()
                    .build();
            items.put(key, new LobbyItem(key, s.getInt("slot", 0), item, s.getString("action", "menu:main")));
        }
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void give(Player player) {
        if (!enabled || player == null) return;
        if (!worlds.isEmpty() && !worlds.contains(player.getWorld().getName())) return;
        if (plugin.getMatchManager().isBusy(player)) return;
        if (clearInventory) {
            player.getInventory().clear();
        }
        org.bukkit.inventory.PlayerInventory inventory = player.getInventory();
        for (LobbyItem item : items.values()) {
            int slot = Math.max(0, Math.min(8, item.slot));
            if (hasItem(inventory, item)) continue;
            int free = ItemManager.freeSlot(inventory, slot);
            if (free >= 0) inventory.setItem(free, item.item.clone());
        }
        player.updateInventory();
    }

    private boolean hasItem(org.bukkit.inventory.PlayerInventory inventory, LobbyItem item) {
        for (int i = 0; i < 36; i++) {
            LobbyItem found = match(inventory.getItem(i));
            if (found != null && found.getKey().equals(item.getKey())) return true;
        }
        return false;
    }

    public LobbyItem match(ItemStack stack) {
        if (!enabled || Materials.isAir(stack) || !stack.hasItemMeta()) return null;
        ItemMeta meta = stack.getItemMeta();
        if (meta == null || !meta.hasDisplayName()) return null;
        for (LobbyItem item : items.values()) {
            ItemMeta expected = item.item.getItemMeta();
            if (item.item.getType() == stack.getType() && expected != null && meta.getDisplayName().equals(expected.getDisplayName())) {
                return item;
            }
        }
        return null;
    }
}
