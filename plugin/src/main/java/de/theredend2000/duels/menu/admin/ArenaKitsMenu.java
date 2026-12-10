package de.theredend2000.duels.menu.admin;

import com.cryptomorin.xseries.XMaterial;
import de.theredend2000.duels.Main;
import de.theredend2000.duels.arena.Arena;
import de.theredend2000.duels.kit.Kit;
import de.theredend2000.duels.menu.PagedMenu;
import de.theredend2000.duels.menu.player.KitIcons;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ArenaKitsMenu extends PagedMenu<Kit> {
    private final Arena arena;

    public ArenaKitsMenu(Player player, Main plugin, Arena arena) {
        super(player, plugin);
        this.arena = arena;
    }

    @Override
    public String getTitle() {
        return msg().plain("gui.arena-kits.title", "%arena%", arena.getName());
    }

    @Override
    protected List<Kit> getEntries() {
        return new ArrayList<>(plugin.getKitManager().getSorted(false));
    }

    @Override
    protected void setStaticItems() {
        item(4, icon(XMaterial.BOOK, "gui.arena-kits.info"));
    }

    @Override
    protected ItemStack render(Kit kit) {
        boolean allowed = arena.getKits().contains(kit.getName().toLowerCase(Locale.ROOT));
        return KitIcons.base(plugin, kit)
                .lore(msg().getList(allowed ? "gui.arena-kits.allowed" : "gui.arena-kits.not-allowed"))
                .glow(allowed).build();
    }

    @Override
    protected void click(Kit kit, InventoryClickEvent event) {
        String key = kit.getName().toLowerCase(Locale.ROOT);
        if (!arena.getKits().remove(key)) arena.getKits().add(key);
        plugin.getArenaManager().save(arena);
        refresh();
    }
}
