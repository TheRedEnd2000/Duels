package de.theredend2000.duels.menu.player;

import com.cryptomorin.xseries.XMaterial;
import de.theredend2000.duels.Main;
import de.theredend2000.duels.match.Match;
import de.theredend2000.duels.match.MatchTeam;
import de.theredend2000.duels.menu.PagedMenu;
import de.theredend2000.duels.util.ItemBuilder;
import de.theredend2000.duels.util.Text;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;

public class SpectatorTeleportMenu extends PagedMenu<Player> {
    private final Match match;

    public SpectatorTeleportMenu(Player player, Main plugin, Match match) {
        super(player, plugin);
        this.match = match;
    }

    @Override
    public String getTitle() {
        return msg().plain("gui.spectator-teleport.title");
    }

    @Override
    protected int autoRefreshTicks() {
        return 20;
    }

    @Override
    protected List<Player> getEntries() {
        return match.getAlivePlayers();
    }

    @Override
    protected ItemStack render(Player target) {
        MatchTeam team = match.getTeam(target.getUniqueId());
        return new ItemBuilder(XMaterial.PLAYER_HEAD).skullOwner(target)
                .name(Text.color((team == null ? "&f" : team.getColor()) + target.getName()))
                .lore(msg().getList("gui.spectator-teleport.lore",
                        "%health%", Text.hearts(target.getHealth()),
                        "%hits%", String.valueOf(match.getStats(target.getUniqueId()).getHits())))
                .build();
    }

    @Override
    protected void click(Player target, InventoryClickEvent event) {
        player.closeInventory();
        if (target.isOnline()) player.teleport(target.getLocation().add(0, 1.5, 0));
    }
}
