package de.theredend2000.duels.menu.player;

import com.cryptomorin.xseries.XMaterial;
import de.theredend2000.duels.Main;
import de.theredend2000.duels.arena.Arena;
import de.theredend2000.duels.data.model.PlayerData;
import de.theredend2000.duels.kit.Kit;
import de.theredend2000.duels.menu.Menu;
import de.theredend2000.duels.util.ItemBuilder;
import de.theredend2000.duels.util.Text;
import org.bukkit.entity.Player;

import java.util.List;

public class DuelSetupMenu extends Menu {
    private final Player target;
    private final boolean party;
    private Kit kit;
    private Arena arena;
    private double bet;

    public DuelSetupMenu(Player player, Main plugin, Player target, boolean party) {
        super(player, plugin);
        this.target = target;
        this.party = party;
        List<Kit> kits = new java.util.ArrayList<>();
        for (Kit candidate : plugin.getKitManager().getSorted(true)) {
            if (candidate.canUse(player) && plugin.getArenaManager().hasReadyArena(candidate)) kits.add(candidate);
        }
        if (kits.size() == 1) kit = kits.get(0);
    }

    public DuelSetupMenu kit(Kit kit) {
        this.kit = kit;
        return this;
    }

    @Override
    public String getTitle() {
        return msg().plain(party ? "gui.duel-setup.title-party" : "gui.duel-setup.title", "%player%", target.getName());
    }

    @Override
    public int getRows() {
        return 5;
    }

    @Override
    protected void setItems() {
        PlayerData data = plugin.getPlayerDataManager().get(target);
        item(13, new ItemBuilder(XMaterial.PLAYER_HEAD).skullOwner(target)
                .name(msg().plain("gui.duel-setup.target.name", "%player%", target.getName()))
                .lore(msg().getList("gui.duel-setup.target.lore",
                        "%elo%", String.valueOf(data.getElo()),
                        "%wins%", String.valueOf(data.getWins()),
                        "%losses%", String.valueOf(data.getLosses()),
                        "%winrate%", Text.winRate(data.getWins(), data.getLosses())))
                .build());

        boolean betting = plugin.getEconomy().isBettingEnabled();
        int kitSlot = betting ? 29 : 30;
        int arenaSlot = betting ? 31 : 32;
        if (kit == null) {
            button(kitSlot, icon(XMaterial.CHEST, "gui.duel-setup.kit-random"), e -> openKitSelect());
        } else {
            button(kitSlot, KitIcons.base(plugin, kit).lore(msg().getList("gui.duel-setup.kit-selected")).glow(true).build(), e -> {
                if (e.isRightClick()) {
                    kit = null;
                    refresh();
                    return;
                }
                openKitSelect();
            });
        }

        if (arena == null) {
            button(arenaSlot, icon(XMaterial.MAP, "gui.duel-setup.arena-random"), e -> openArenaSelect());
        } else {
            button(arenaSlot, KitIcons.arena(plugin, arena).lore(msg().getList("gui.duel-setup.arena-selected")).glow(true).build(), e -> openArenaSelect());
        }

        if (betting) {
            final double step = plugin.getConfig().getDouble("bets.step", 10);
            final double max = plugin.getConfig().getDouble("bets.max", 10000);
            button(33, icon(XMaterial.GOLD_INGOT, "gui.duel-setup.bet",
                    "%bet%", bet > 0 ? plugin.getEconomy().format(bet) : msg().plain("requests.no-bet"),
                    "%balance%", plugin.getEconomy().format(plugin.getEconomy().balance(player)),
                    "%step%", plugin.getEconomy().format(step)), e -> {
                if (e.isShiftClick()) {
                    plugin.getChatInput().prompt(player, "gui.duel-setup.bet-prompt", input -> {
                        try {
                            bet = Math.max(0, Math.min(max, Double.parseDouble(input.replace(",", "."))));
                        } catch (NumberFormatException ex) {
                            msg().send(player, "general.invalid-number");
                        }
                        open();
                    }, this::open);
                    return;
                }
                bet = e.isRightClick() ? Math.max(0, bet - step) : Math.min(max, bet + step);
                refresh();
            });
        }

        button(39, icon(XMaterial.RED_STAINED_GLASS_PANE, "gui.duel-setup.cancel"), e -> player.closeInventory());
        button(41, icon(XMaterial.LIME_DYE, "gui.duel-setup.send",
                "%player%", target.getName(),
                "%kit%", kit == null ? msg().plain("requests.random-kit") : Text.color(kit.getDisplayName()),
                "%arena%", arena == null ? msg().plain("requests.random-arena") : Text.color(arena.getDisplayName()),
                "%bet%", bet > 0 ? plugin.getEconomy().format(bet) : msg().plain("requests.no-bet")), e -> {
            Kit chosen = kit != null ? kit : randomKit();
            if (chosen == null) {
                msg().send(player, "requests.no-kit-available");
                return;
            }
            player.closeInventory();
            plugin.getRequestManager().send(player, target, chosen, arena, bet, party);
        });
        fillBorder();
        fill();
    }

    private Kit randomKit() {
        List<Kit> options = new java.util.ArrayList<>();
        for (Kit candidate : plugin.getKitManager().getSorted(true)) {
            if (!candidate.canUse(player) || !candidate.canUse(target)) continue;
            if (!plugin.getArenaManager().hasReadyArena(candidate)) continue;
            if (arena != null && !arena.allowsKit(candidate)) continue;
            options.add(candidate);
        }
        if (options.isEmpty()) return null;
        return options.get(java.util.concurrent.ThreadLocalRandom.current().nextInt(options.size()));
    }

    private void openKitSelect() {
        new KitSelectMenu(player, plugin, selected -> {
            kit = selected;
            if (arena != null && !arena.allowsKit(kit)) arena = null;
            open();
        }, k -> k.canUse(player) && plugin.getArenaManager().hasReadyArena(k)).setPreviousMenu(this).open();
    }

    private void openArenaSelect() {
        new ArenaSelectMenu(player, plugin, kit, selected -> {
            arena = selected;
            open();
        }).setPreviousMenu(this).open();
    }
}
