package de.theredend2000.duels.menu.player;

import com.cryptomorin.xseries.XMaterial;
import de.theredend2000.duels.Main;
import de.theredend2000.duels.data.model.PlayerData;
import de.theredend2000.duels.menu.PagedMenu;
import de.theredend2000.duels.util.ItemBuilder;
import de.theredend2000.duels.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Predicate;

public class PlayerSelectMenu extends PagedMenu<Player> {
    private final Consumer<Player> callback;
    private Predicate<Player> filter = p -> true;
    private String titleKey = "gui.player-select.title";
    private String search;

    public PlayerSelectMenu(Player player, Main plugin, Consumer<Player> callback) {
        super(player, plugin);
        this.callback = callback;
    }

    public PlayerSelectMenu filter(Predicate<Player> filter) {
        this.filter = filter;
        return this;
    }

    public PlayerSelectMenu title(String key) {
        this.titleKey = key;
        return this;
    }

    @Override
    public String getTitle() {
        return msg().plain(titleKey);
    }

    @Override
    protected int autoRefreshTicks() {
        return 60;
    }

    @Override
    protected List<Player> getEntries() {
        List<Player> list = new ArrayList<>();
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (online == player || !player.canSee(online) || !filter.test(online)) continue;
            if (search != null && !online.getName().toLowerCase(Locale.ROOT).contains(search)) continue;
            list.add(online);
        }
        list.sort((a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        return list;
    }

    @Override
    protected void setStaticItems() {
        button(4, icon(XMaterial.OAK_SIGN, "gui.player-select.search", "%search%", search == null ? "-" : search), e -> {
            if (e.isRightClick()) {
                search = null;
                refresh();
                return;
            }
            plugin.getChatInput().prompt(player, "gui.player-select.search-prompt", input -> {
                search = input.toLowerCase(Locale.ROOT);
                page = 0;
                open();
            }, this::open);
        });
    }

    @Override
    protected ItemStack render(Player target) {
        PlayerData data = plugin.getPlayerDataManager().get(target);
        String status;
        if (plugin.getMatchManager().isInMatch(target)) {
            status = msg().plain("gui.player-select.status.match");
        } else if (plugin.getSpectateManager().isSpectating(target)) {
            status = msg().plain("gui.player-select.status.spectating");
        } else if (plugin.getQueueManager().isQueued(target)) {
            status = msg().plain("gui.player-select.status.queue");
        } else {
            status = msg().plain("gui.player-select.status.lobby");
        }
        return new ItemBuilder(XMaterial.PLAYER_HEAD).skullOwner(target)
                .name(msg().plain("gui.player-select.player.name", "%player%", target.getName()))
                .lore(msg().getList("gui.player-select.player.lore",
                        "%status%", status,
                        "%elo%", String.valueOf(data.getElo()),
                        "%wins%", String.valueOf(data.getWins()),
                        "%losses%", String.valueOf(data.getLosses()),
                        "%winrate%", Text.winRate(data.getWins(), data.getLosses())))
                .build();
    }

    @Override
    protected void click(Player target, InventoryClickEvent event) {
        if (!target.isOnline()) {
            msg().send(player, "general.player-not-found");
            refresh();
            return;
        }
        callback.accept(target);
    }
}
