package de.theredend2000.duels.menu;

import de.theredend2000.duels.Main;
import de.theredend2000.duels.util.Materials;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public class Button {
    private static final Map<UUID, Long> CLICK_COOLDOWNS = new ConcurrentHashMap<>();
    private static final long COOLDOWN_MS = 150L;

    private ItemStack icon;
    private final Consumer<InventoryClickEvent> action;

    public Button(ItemStack icon, Consumer<InventoryClickEvent> action) {
        this.icon = icon;
        this.action = action;
    }

    public void onClick(InventoryClickEvent event) {
        if (action == null) return;
        if (event.getWhoClicked() instanceof Player) {
            Player player = (Player) event.getWhoClicked();
            long now = System.currentTimeMillis();
            Long last = CLICK_COOLDOWNS.get(player.getUniqueId());
            if (last != null && now - last < COOLDOWN_MS) return;
            CLICK_COOLDOWNS.put(player.getUniqueId(), now);
            Main plugin = Main.getInstance();
            if (plugin != null && plugin.getConfig().getBoolean("menus.click-sound", true)) {
                Materials.play(player, plugin.getConfig().getString("sounds.menu-click", "UI_BUTTON_CLICK"), 0.6f, 1f);
            }
        }
        action.accept(event);
    }

    public ItemStack getIcon() {
        return icon;
    }

    public void setIcon(ItemStack icon) {
        this.icon = icon;
    }

    public static void removeCooldown(UUID uuid) {
        CLICK_COOLDOWNS.remove(uuid);
    }
}
