package de.theredend2000.duels.menu.player;

import com.cryptomorin.xseries.XMaterial;
import de.theredend2000.duels.Main;
import de.theredend2000.duels.arena.Arena;
import de.theredend2000.duels.kit.Kit;
import de.theredend2000.duels.menu.PagedMenu;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class ArenaSelectMenu extends PagedMenu<Arena> {
    private final Kit kit;
    private final Consumer<Arena> callback;

    public ArenaSelectMenu(Player player, Main plugin, Kit kit, Consumer<Arena> callback) {
        super(player, plugin);
        this.kit = kit;
        this.callback = callback;
    }

    @Override
    public String getTitle() {
        return msg().plain("gui.arena-select.title");
    }

    @Override
    protected int autoRefreshTicks() {
        return 40;
    }

    @Override
    protected List<Arena> getEntries() {
        List<Arena> list = new ArrayList<>();
        for (Arena arena : plugin.getArenaManager().getArenas()) {
            if (arena.isReady() && arena.allowsKit(kit)) list.add(arena);
        }
        return list;
    }

    @Override
    protected void setStaticItems() {
        button(4, icon(XMaterial.MAP, "gui.arena-select.random"), e -> callback.accept(null));
    }

    @Override
    protected ItemStack render(Arena arena) {
        String status = msg().plain("gui.arena-status." + arena.getState().name().toLowerCase(java.util.Locale.ROOT));
        return KitIcons.arena(plugin, arena)
                .lore(msg().getList("gui.arena-select.lore", "%status%", status))
                .build();
    }

    @Override
    protected void click(Arena arena, InventoryClickEvent event) {
        callback.accept(arena);
    }
}
