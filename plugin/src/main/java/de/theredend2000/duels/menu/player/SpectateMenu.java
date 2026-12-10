package de.theredend2000.duels.menu.player;

import de.theredend2000.duels.Main;
import de.theredend2000.duels.match.Match;
import de.theredend2000.duels.match.MatchState;
import de.theredend2000.duels.menu.PagedMenu;
import de.theredend2000.duels.util.Text;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

public class SpectateMenu extends PagedMenu<Match> {
    private final boolean admin;

    public SpectateMenu(Player player, Main plugin) {
        this(player, plugin, false);
    }

    public SpectateMenu(Player player, Main plugin, boolean admin) {
        super(player, plugin);
        this.admin = admin;
    }

    @Override
    public String getTitle() {
        return msg().plain(admin ? "gui.spectate.title-admin" : "gui.spectate.title");
    }

    @Override
    protected int autoRefreshTicks() {
        return 20;
    }

    @Override
    protected List<Match> getEntries() {
        List<Match> list = new ArrayList<>();
        for (Match match : plugin.getMatchManager().getMatches()) {
            if (match.getState() != MatchState.FINISHED) list.add(match);
        }
        return list;
    }

    @Override
    protected ItemStack render(Match match) {
        List<String> lore = new ArrayList<>(msg().getList("gui.spectate.lore",
                "%kit%", Text.color(match.getKit().getDisplayName()),
                "%arena%", Text.color(match.getArena().getDisplayName()),
                "%type%", msg().plain("types." + match.getType().getKey()),
                "%duration%", Text.formatDuration(match.getDurationSeconds()),
                "%state%", msg().plain("gui.match-state." + match.getState().name().toLowerCase(java.util.Locale.ROOT)),
                "%spectators%", String.valueOf(match.getSpectators().size())));
        if (admin) lore.addAll(msg().getList("gui.spectate.lore-admin"));
        return KitIcons.base(plugin, match.getKit())
                .name(msg().plain("gui.spectate.entry-name",
                        "%team_a%", match.getTeamNames(match.getTeamA()),
                        "%team_b%", match.getTeamNames(match.getTeamB())))
                .lore(lore)
                .build();
    }

    @Override
    protected void click(Match match, InventoryClickEvent event) {
        if (admin && event.isRightClick() && event.isShiftClick()) {
            plugin.getMatchManager().forceEnd(match);
            msg().send(player, "admin.match-ended", "%id%", match.getId(),
                    "%team_a%", match.getTeamNames(match.getTeamA()), "%team_b%", match.getTeamNames(match.getTeamB()), "%kit%", match.getKit().getName());
            refresh();
            return;
        }
        player.closeInventory();
        plugin.getSpectateManager().start(player, match, null);
    }
}
