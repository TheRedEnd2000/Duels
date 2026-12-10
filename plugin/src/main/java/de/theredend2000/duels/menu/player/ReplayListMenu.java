package de.theredend2000.duels.menu.player;

import com.cryptomorin.xseries.XMaterial;
import de.theredend2000.duels.Main;
import de.theredend2000.duels.kit.Kit;
import de.theredend2000.duels.menu.ConfirmMenu;
import de.theredend2000.duels.menu.PagedMenu;
import de.theredend2000.duels.replay.ReplayManager;
import de.theredend2000.duels.replay.ReplayStore;
import de.theredend2000.duels.util.ItemBuilder;
import de.theredend2000.duels.util.Text;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;

public class ReplayListMenu extends PagedMenu<ReplayStore.Info> {
    private final UUID target;
    private final String name;

    public ReplayListMenu(Player player, Main plugin, UUID target, String name) {
        super(player, plugin);
        this.target = target;
        this.name = name;
    }

    private ReplayManager replays() {
        return plugin.getReplayManager();
    }

    @Override
    public String getTitle() {
        return target == null ? msg().plain("gui.replays.title-all")
                : msg().plain("gui.replays.title", "%player%", name == null ? "?" : name);
    }

    @Override
    protected List<ReplayStore.Info> getEntries() {
        List<ReplayStore.Info> result = new ArrayList<>();
        for (ReplayStore.Info info : replays().getStore().list(target)) {
            if (replays().canWatch(player, info)) result.add(info);
        }
        return result;
    }

    @Override
    protected ItemStack emptyIcon() {
        return icon(XMaterial.BARRIER, "gui.replays.empty");
    }

    @Override
    protected void setStaticItems() {
        item(4, icon(XMaterial.ENDER_EYE, "gui.replays.info",
                "%days%", String.valueOf(plugin.getConfig().getInt("replays.keep-days", 7)),
                "%amount%", String.valueOf(plugin.getConfig().getInt("replays.keep-per-player", 20))));
    }

    @Override
    protected ItemStack render(ReplayStore.Info info) {
        Kit kit = plugin.getKitManager().get(info.kit);
        ItemBuilder builder = kit != null ? KitIcons.base(plugin, kit) : new ItemBuilder(XMaterial.PAPER);
        String date = new SimpleDateFormat(plugin.getConfig().getString("stats.date-format", "dd.MM.yyyy HH:mm")).format(new Date(info.time));
        String result;
        if (info.winnerTeam < 0) {
            result = msg().plain("gui.replays.result-draw");
        } else {
            result = msg().plain("gui.replays.result-winner", "%winner%", info.teamNames(info.winnerTeam));
        }
        List<String> lore = new ArrayList<>(msg().getList("gui.replays.entry.lore",
                "%kit%", info.kit, "%arena%", info.arena,
                "%type%", msg().plain("types." + typeKey(info.type)),
                "%length%", Text.formatDuration(info.lengthTicks / 20),
                "%date%", date, "%result%", result));
        if (player.hasPermission("duels.replay.delete")) lore.addAll(msg().getList("gui.replays.entry.lore-delete"));
        return builder
                .name(msg().plain("gui.replays.entry.name", "%team_a%", info.teamNames(0), "%team_b%", info.teamNames(1)))
                .lore(lore)
                .build();
    }

    private static String typeKey(String type) {
        switch (type) {
            case "RANKED":
                return "ranked";
            case "DUEL":
                return "duel";
            case "PARTY_QUEUE":
                return "party-queue";
            case "PARTY_DUEL":
                return "party-duel";
            case "PARTY_SPLIT":
                return "party-split";
            default:
                return "unranked";
        }
    }

    @Override
    protected void click(ReplayStore.Info info, InventoryClickEvent event) {
        if (event.isShiftClick() && event.isRightClick()) {
            if (!player.hasPermission("duels.replay.delete")) return;
            new ConfirmMenu(player, plugin, msg().plain("gui.replays.delete-confirm"), () -> {
                replays().getStore().delete(info.id);
                msg().send(player, "replay.deleted");
            }).setPreviousMenu(this).open();
            return;
        }
        player.closeInventory();
        replays().watch(player, info.id);
    }
}
