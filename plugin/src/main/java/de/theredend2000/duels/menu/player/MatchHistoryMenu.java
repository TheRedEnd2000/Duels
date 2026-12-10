package de.theredend2000.duels.menu.player;

import com.cryptomorin.xseries.XMaterial;
import de.theredend2000.duels.Main;
import de.theredend2000.duels.data.model.MatchRecord;
import de.theredend2000.duels.menu.PagedMenu;
import de.theredend2000.duels.util.ItemBuilder;
import de.theredend2000.duels.util.Tasks;
import de.theredend2000.duels.util.Text;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;

public class MatchHistoryMenu extends PagedMenu<MatchRecord> {
    private final UUID target;
    private final String name;
    private List<MatchRecord> records;

    public MatchHistoryMenu(Player player, Main plugin, UUID target, String name) {
        super(player, plugin);
        this.target = target;
        this.name = name;
    }

    @Override
    public void open() {
        if (records != null) {
            super.open();
            return;
        }
        int limit = plugin.getConfig().getInt("stats.match-history-size", 280);
        Tasks.then(plugin.getDataRepository().getRecentMatches(target, limit), list -> {
            records = list;
            super.open();
        });
    }

    @Override
    public String getTitle() {
        return msg().plain("gui.history.title", "%player%", name == null ? "?" : name);
    }

    @Override
    protected List<MatchRecord> getEntries() {
        return records == null ? new ArrayList<MatchRecord>() : records;
    }

    @Override
    protected ItemStack render(MatchRecord record) {
        boolean draw = record.isDraw();
        boolean won = record.getWinners().contains(target);
        String opponents = won ? record.getLoserNames() : record.getWinnerNames();
        String key = draw ? "gui.history.draw" : won ? "gui.history.win" : "gui.history.loss";
        String date = new SimpleDateFormat(plugin.getConfig().getString("stats.date-format", "dd.MM.yyyy HH:mm")).format(new Date(record.getTimestamp()));
        String elo = record.isRanked() && !draw ? (won ? "+" : "-") + record.getEloChange() : "-";
        java.util.List<String> lore = new java.util.ArrayList<>(msg().getList("gui.history.lore",
                        "%kit%", record.getKit(),
                        "%arena%", record.getArena(),
                        "%type%", record.isRanked() ? msg().plain("types.ranked") : msg().plain("types.unranked"),
                        "%duration%", Text.formatDuration(record.getDurationSeconds()),
                        "%elo%", elo,
                        "%date%", date));
        if (hasReplay(record)) lore.addAll(msg().getList("gui.history.replay"));
        return new ItemBuilder(draw ? XMaterial.GRAY_DYE : won ? XMaterial.LIME_DYE : XMaterial.RED_DYE)
                .name(msg().plain(key + ".name", "%opponent%", draw ? record.getLoserNames() : opponents))
                .lore(lore)
                .build();
    }

    private boolean hasReplay(MatchRecord record) {
        return plugin.getReplayManager() != null && plugin.getReplayManager().getStore().get(record.getId()) != null;
    }

    @Override
    protected void click(MatchRecord entry, InventoryClickEvent event) {
        if (!hasReplay(entry)) return;
        player.closeInventory();
        plugin.getReplayManager().watch(player, entry.getId());
    }
}
