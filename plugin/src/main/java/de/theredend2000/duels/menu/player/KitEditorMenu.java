package de.theredend2000.duels.menu.player;

import com.cryptomorin.xseries.XMaterial;
import de.theredend2000.duels.Main;
import de.theredend2000.duels.kit.Kit;
import de.theredend2000.duels.menu.Menu;
import de.theredend2000.duels.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryCloseEvent;

public class KitEditorMenu extends Menu {
    private final Kit kit;
    private boolean handled;

    public KitEditorMenu(Player player, Main plugin, Kit kit) {
        super(player, plugin);
        this.kit = kit;
    }

    @Override
    public String getTitle() {
        return msg().plain("gui.kit-editor.title", "%kit%", Text.strip(kit.getDisplayName()));
    }

    @Override
    public int getRows() {
        return 3;
    }

    @Override
    protected int closeSlot() {
        return -1;
    }

    @Override
    public boolean allowPlayerInventory() {
        return true;
    }

    @Override
    protected void setItems() {
        item(4, KitIcons.base(plugin, kit).lore(msg().getList("gui.kit-editor.info")).build());
        button(11, icon(XMaterial.LIME_DYE, "gui.kit-editor.save"), e -> {
            handled = true;
            plugin.getKitEditorManager().save(player);
            if (plugin.getKitEditorManager().isEditing(player)) {
                handled = false;
            }
        });
        button(13, icon(XMaterial.YELLOW_DYE, "gui.kit-editor.reset"), e -> plugin.getKitEditorManager().reset(player));
        button(15, icon(XMaterial.BARRIER, "gui.kit-editor.cancel"), e -> {
            handled = true;
            plugin.getKitEditorManager().cancel(player);
        });
        fill();
    }

    @Override
    public void onClose(InventoryCloseEvent event) {
        if (handled) return;
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (plugin.getKitEditorManager().isEditing(player)) {
                plugin.getKitEditorManager().cancel(player);
            }
        });
    }
}
