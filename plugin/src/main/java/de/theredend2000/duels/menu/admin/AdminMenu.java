package de.theredend2000.duels.menu.admin;

import com.cryptomorin.xseries.XMaterial;
import de.theredend2000.duels.Main;
import de.theredend2000.duels.arena.Arena;
import de.theredend2000.duels.menu.Menu;
import de.theredend2000.duels.menu.player.SpectateMenu;
import org.bukkit.entity.Player;

public class AdminMenu extends Menu {
    public AdminMenu(Player player, Main plugin) {
        super(player, plugin);
    }

    @Override
    public String getTitle() {
        return msg().plain("gui.admin.title");
    }

    @Override
    public int getRows() {
        return 5;
    }

    @Override
    protected void setItems() {
        int ready = 0;
        for (Arena arena : plugin.getArenaManager().getArenas()) {
            if (arena.isReady()) ready++;
        }
        item(4, icon(XMaterial.COMMAND_BLOCK, "gui.admin.info",
                "%version%", plugin.getDescription().getVersion(),
                "%storage%", plugin.getDataRepository().getType(),
                "%arenas%", String.valueOf(plugin.getArenaManager().getArenas().size()),
                "%ready%", String.valueOf(ready),
                "%kits%", String.valueOf(plugin.getKitManager().getKits().size()),
                "%matches%", String.valueOf(plugin.getMatchManager().getMatches().size()),
                "%platform%", de.theredend2000.duels.platform.PlatformAccess.get().getName()));
        button(20, icon(XMaterial.GRASS_BLOCK, "gui.admin.arenas"), e -> new ArenaListMenu(player, plugin).setPreviousMenu(this).open());
        button(22, icon(XMaterial.DIAMOND_CHESTPLATE, "gui.admin.kits"), e -> new KitListMenu(player, plugin).setPreviousMenu(this).open());
        button(24, icon(XMaterial.CLOCK, "gui.admin.matches", "%matches%", String.valueOf(plugin.getMatchManager().getMatches().size())),
                e -> new SpectateMenu(player, plugin, true).setPreviousMenu(this).open());
        final de.theredend2000.duels.util.LazyLocation lobby = plugin.getLobbyManager().getRawLobby();
        /*button(30, icon(XMaterial.RED_BED, lobby == null ? "gui.admin.lobby-unset" : "gui.admin.lobby",
                "%lobby%", lobby == null ? "-" : lobby.toDisplay()), e -> {
            if (e.isShiftClick() && e.isRightClick()) {
                if (lobby == null) return;
                new de.theredend2000.duels.menu.ConfirmMenu(player, plugin, msg().plain("gui.admin.lobby-reset-confirm"), () -> {
                    plugin.getLobbyManager().resetLobby();
                    msg().send(player, "admin.lobby-reset");
                }).setPreviousMenu(this).open();
                return;
            }
            if (e.isRightClick()) {
                if (lobby == null || lobby.toLocation() == null) {
                    msg().send(player, "admin.no-lobby");
                    return;
                }
                player.closeInventory();
                player.teleport(lobby.toLocation());
                return;
            }
            plugin.getLobbyManager().setLobby(player.getLocation());
            msg().send(player, "admin.lobby-set");
            refresh();
        });
        button(32, icon(XMaterial.BLAZE_ROD, "gui.admin.wand"), e -> {
            plugin.getItemManager().give(player, de.theredend2000.duels.managers.ItemManager.WAND);
            msg().send(player, "arena.wand-received");
        });*/
        button(34, icon(XMaterial.REPEATER, "gui.admin.reload"), e -> {
            player.closeInventory();
            player.performCommand("duels reload");
        });
        fillBorder();
        fill();
    }
}
