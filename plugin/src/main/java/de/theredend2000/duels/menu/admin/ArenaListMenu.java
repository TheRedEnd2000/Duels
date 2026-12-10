package de.theredend2000.duels.menu.admin;

import com.cryptomorin.xseries.XMaterial;
import de.theredend2000.duels.Main;
import de.theredend2000.duels.arena.Arena;
import de.theredend2000.duels.menu.PagedMenu;
import de.theredend2000.duels.menu.player.KitIcons;
import de.theredend2000.duels.util.Text;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ArenaListMenu extends PagedMenu<Arena> {
    public ArenaListMenu(Player player, Main plugin) {
        super(player, plugin);
    }

    @Override
    public String getTitle() {
        return msg().plain("gui.arena-list.title");
    }

    @Override
    protected int autoRefreshTicks() {
        return 40;
    }

    @Override
    protected List<Arena> getEntries() {
        List<Arena> arenas = new ArrayList<>(plugin.getArenaManager().getArenas());
        arenas.sort((a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        return arenas;
    }

    @Override
    protected void setStaticItems() {
        button(4, icon(XMaterial.EMERALD, "gui.arena-list.create"), e ->
                plugin.getChatInput().prompt(player, "arena.name-prompt", name -> {
                    if (!Text.isValidName(name)) {
                        msg().send(player, "general.invalid-name");
                    } else if (plugin.getArenaManager().get(name) != null) {
                        msg().send(player, "arena.exists", "%arena%", name);
                    } else {
                        Arena arena = plugin.getArenaManager().create(name);
                        msg().send(player, "arena.created", "%arena%", name);
                        new ArenaEditorMenu(player, plugin, arena).setPreviousMenu(this).open();
                        return;
                    }
                    open();
                }, this::open));
    }

    @Override
    protected ItemStack render(Arena arena) {
        List<String> lore = new ArrayList<>(msg().getList("gui.arena-list.lore",
                "%status%", msg().plain("gui.arena-status." + arena.getState().name().toLowerCase(Locale.ROOT)),
                "%kits%", arena.getKits().isEmpty() ? msg().plain("gui.common.all") : String.join(", ", arena.getKits())));
        for (String missing : arena.getMissingSetup()) {
            lore.add(msg().plain("gui.arena-list.missing", "%step%", msg().plain(missing)));
        }
        lore.addAll(msg().getList("gui.arena-list.click"));
        return KitIcons.arena(plugin, arena).lore(lore).build();
    }

    @Override
    protected void click(Arena arena, InventoryClickEvent event) {
        new ArenaEditorMenu(player, plugin, arena).setPreviousMenu(this).open();
    }
}
