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

public class KitArenasMenu extends PagedMenu<Arena> {
    private final Kit kit;

    public KitArenasMenu(Player player, Main plugin, Kit kit) {
        super(player, plugin);
        this.kit = kit;
    }

    @Override
    public String getTitle() {
        return msg().plain("gui.kit-arenas.title", "%kit%", kit.getName());
    }

    @Override
    protected List<Arena> getEntries() {
        return new ArrayList<>(plugin.getArenaManager().getArenas());
    }

    @Override
    protected void setStaticItems() {
        item(4, icon(XMaterial.BOOK, "gui.kit-arenas.info"));
    }

    @Override
    protected ItemStack render(Arena arena) {
        boolean allowed = kit.getArenas().contains(arena.getName().toLowerCase(Locale.ROOT));
        return KitIcons.arena(plugin, arena)
                .lore(msg().getList(allowed ? "gui.arena-kits.allowed" : "gui.arena-kits.not-allowed"))
                .glow(allowed).build();
    }

    @Override
    protected void click(Arena arena, InventoryClickEvent event) {
        String key = arena.getName().toLowerCase(Locale.ROOT);
        if (!kit.getArenas().remove(key)) kit.getArenas().add(key);
        plugin.getKitManager().save(kit);
        refresh();
    }
}
