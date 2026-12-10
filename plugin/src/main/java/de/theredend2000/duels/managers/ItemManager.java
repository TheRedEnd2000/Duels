package de.theredend2000.duels.managers;

import com.cryptomorin.xseries.XMaterial;
import de.theredend2000.duels.Main;
import de.theredend2000.duels.util.ItemBuilder;
import de.theredend2000.duels.util.Materials;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public class ItemManager {
    public static final String REMATCH = "rematch";
    public static final String LEAVE_MATCH = "leave-match";
    public static final String SPECTATOR_TELEPORT = "spectator-teleport";
    public static final String SPECTATOR_LEAVE = "spectator-leave";
    public static final String QUEUE_LEAVE = "queue-leave";
    public static final String WAND = "wand";

    private final Main plugin;

    public ItemManager(Main plugin) {
        this.plugin = plugin;
    }

    private XMaterial defaultMaterial(String key) {
        switch (key) {
            case REMATCH:
                return XMaterial.PAPER;
            case LEAVE_MATCH:
            case SPECTATOR_LEAVE:
                return XMaterial.RED_BED;
            case SPECTATOR_TELEPORT:
                return XMaterial.COMPASS;
            case QUEUE_LEAVE:
                return XMaterial.RED_DYE;
            case WAND:
                return XMaterial.BLAZE_ROD;
            default:
                return XMaterial.STONE;
        }
    }

    private int defaultSlot(String key) {
        switch (key) {
            case REMATCH:
            case SPECTATOR_TELEPORT:
            case WAND:
                return 0;
            default:
                return 8;
        }
    }

    public boolean isEnabled(String key) {
        return plugin.getConfig().getBoolean("items." + key + ".enabled", true);
    }

    public ItemStack build(String key) {
        MessageManager messages = plugin.getMessageManager();
        return ItemBuilder.of(plugin.getConfig().getString("items." + key + ".material"), defaultMaterial(key))
                .name(messages.plain("items." + key + ".name"))
                .lore(messages.getList("items." + key + ".lore"))
                .hideFlags()
                .build();
    }

    public void give(Player player, String key) {
        if (!isEnabled(key)) return;
        org.bukkit.inventory.PlayerInventory inventory = player.getInventory();
        for (int i = 0; i < 36; i++) {
            if (matches(inventory.getItem(i), key)) return;
        }
        int slot = Math.max(0, Math.min(8, plugin.getConfig().getInt("items." + key + ".slot", defaultSlot(key))));
        int free = freeSlot(inventory, slot);
        if (free >= 0) inventory.setItem(free, build(key));
    }

    public static int freeSlot(org.bukkit.inventory.PlayerInventory inventory, int preferred) {
        if (preferred >= 0 && Materials.isAir(inventory.getItem(preferred))) return preferred;
        for (int i = 0; i < 9; i++) {
            if (Materials.isAir(inventory.getItem(i))) return i;
        }
        for (int i = 9; i < 36; i++) {
            if (Materials.isAir(inventory.getItem(i))) return i;
        }
        return -1;
    }

    public boolean matches(ItemStack item, String key) {
        if (Materials.isAir(item) || !item.hasItemMeta()) return false;
        ItemStack expected = build(key);
        if (expected.getType() != item.getType()) return false;
        ItemMeta a = item.getItemMeta();
        ItemMeta b = expected.getItemMeta();
        return a != null && b != null && a.hasDisplayName() && a.getDisplayName().equals(b.getDisplayName());
    }

    public String identify(ItemStack item) {
        for (String key : new String[]{REMATCH, LEAVE_MATCH, SPECTATOR_TELEPORT, SPECTATOR_LEAVE, QUEUE_LEAVE, WAND}) {
            if (matches(item, key)) return key;
        }
        return null;
    }
}
