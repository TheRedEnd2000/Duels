package de.theredend2000.duels.menu.player;

import com.cryptomorin.xseries.XMaterial;
import de.theredend2000.duels.Main;
import de.theredend2000.duels.match.MatchType;
import de.theredend2000.duels.menu.Menu;
import de.theredend2000.duels.party.Party;
import de.theredend2000.duels.util.ItemBuilder;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.UUID;

public class PartyMenu extends Menu {
    private static final int[] MEMBER_SLOTS = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25};

    public PartyMenu(Player player, Main plugin) {
        super(player, plugin);
    }

    @Override
    public String getTitle() {
        return msg().plain("gui.party.title");
    }

    @Override
    public int getRows() {
        return plugin.getPartyManager().getParty(player) == null ? 3 : 6;
    }

    @Override
    protected int autoRefreshTicks() {
        return 40;
    }

    @Override
    public void refresh() {
        if (inventory != null && inventory.getSize() != getRows() * 9) {
            open();
            return;
        }
        super.refresh();
    }

    @Override
    protected void setItems() {
        Party party = plugin.getPartyManager().getParty(player);
        final boolean external = plugin.getPartyManager().isExternal();
        if (party == null && external) {
            item(13, icon(XMaterial.CAKE, "gui.party.external", "%plugin%", plugin.getPartyManager().getExternalName()));
            fillBorder();
            fill();
            return;
        }
        if (party == null) {
            button(11, icon(XMaterial.CAKE, "gui.party.create"), e -> {
                plugin.getPartyManager().create(player);
                refresh();
            });
            button(15, icon(XMaterial.OAK_DOOR, "gui.party.browse",
                    "%parties%", String.valueOf(countOpen())), e -> new PartyListMenu(player, plugin).setPreviousMenu(this).open());
            fillBorder();
            fill();
            return;
        }
        final boolean leader = party.isLeader(player.getUniqueId());
        int max = plugin.getConfig().getInt("party.max-size", 8);
        item(4, icon(XMaterial.NAME_TAG, "gui.party.info",
                "%leader%", party.getLeaderName(),
                "%size%", String.valueOf(party.size()),
                "%max%", String.valueOf(max),
                "%open%", msg().plain(party.isOpen() ? "gui.party.state-open" : "gui.party.state-closed")));

        label(9, XMaterial.PURPLE_STAINED_GLASS_PANE, "members", "%size%", String.valueOf(party.size()), "%max%", String.valueOf(max));
        java.util.List<UUID> members = new java.util.ArrayList<>(party.getMembers());
        members.sort((a, b) -> Boolean.compare(!party.isLeader(a), !party.isLeader(b)));
        int i = 0;
        for (UUID uuid : members) {
            if (i >= MEMBER_SLOTS.length) break;
            Player member = Bukkit.getPlayer(uuid);
            if (member == null) continue;
            boolean isLeader = party.isLeader(uuid);
            final Player target = member;
            button(MEMBER_SLOTS[i++], new ItemBuilder(XMaterial.PLAYER_HEAD).skullOwner(member)
                    .name(msg().plain(isLeader ? "gui.party.member-leader.name" : "gui.party.member.name", "%player%", member.getName()))
                    .lore(msg().getList(leader && !isLeader && !external ? "gui.party.member.lore-leader" : "gui.party.member.lore"))
                    .build(), e -> {
                if (!leader || external || target == player) return;
                if (e.isRightClick()) {
                    plugin.getPartyManager().kick(player, target);
                } else if (e.isShiftClick()) {
                    plugin.getPartyManager().promote(player, target);
                }
                refresh();
            });
        }
        if (!external && leader && i < MEMBER_SLOTS.length && party.size() < max) {
            button(MEMBER_SLOTS[i], icon(XMaterial.LIME_DYE, "gui.party.invite"), e -> openInvite());
        }

        label(27, XMaterial.RED_STAINED_GLASS_PANE, "fight");
        leaderButton(29, leader, icon(XMaterial.IRON_SWORD, "gui.party.queue",
                "%size%", String.valueOf(plugin.getQueueManager().getPartyQueueSize())),
                () -> new QueueMenu(player, plugin, MatchType.PARTY_QUEUE).setPreviousMenu(this).open());
        leaderButton(31, leader, icon(XMaterial.DIAMOND_SWORD, "gui.party.duel"), () -> new PlayerSelectMenu(player, plugin,
                target -> new DuelSetupMenu(player, plugin, target, true).setPreviousMenu(this).open())
                .filter(p -> {
                    Party other = plugin.getPartyManager().getParty(p);
                    return other != null && other != party && other.isLeader(p.getUniqueId());
                }).title("gui.party.duel-title").setPreviousMenu(this).open());
        leaderButton(33, leader, icon(XMaterial.SHEARS, "gui.party.split"), () -> new KitSelectMenu(player, plugin,
                kit -> {
                    player.closeInventory();
                    plugin.getPartyManager().split(player, kit);
                }, k -> k.canUse(player) && plugin.getArenaManager().hasReadyArena(k)).title("gui.party.split-title").setPreviousMenu(this).open());

        if (external) {
            item(40, icon(XMaterial.BOOK, "gui.party.external-manage", "%plugin%", plugin.getPartyManager().getExternalName()));
            fillBorder();
            fill();
            return;
        }
        label(36, XMaterial.GRAY_STAINED_GLASS_PANE, "manage");
        leaderButton(38, leader, icon(XMaterial.WRITABLE_BOOK, "gui.party.invite"), this::openInvite);
        leaderButton(40, leader, icon(party.isOpen() ? XMaterial.OAK_DOOR : XMaterial.IRON_DOOR, "gui.party.toggle-open",
                "%state%", msg().plain(party.isOpen() ? "gui.party.state-open" : "gui.party.state-closed")), () -> {
            plugin.getPartyManager().toggleOpen(player);
            refresh();
        });
        button(42, icon(XMaterial.BARRIER, leader ? "gui.party.disband" : "gui.party.leave"), e -> {
            if (leader) {
                plugin.getPartyManager().disband(party, player);
            } else {
                plugin.getPartyManager().leave(player);
            }
            refresh();
        });
        fillBorder();
        fill();
    }

    private void openInvite() {
        new PlayerSelectMenu(player, plugin, target -> {
            plugin.getPartyManager().invite(player, target);
            open();
        }).filter(p -> !plugin.getPartyManager().isInParty(p)).title("gui.party.invite-title").setPreviousMenu(this).open();
    }

    private void leaderButton(int slot, boolean leader, org.bukkit.inventory.ItemStack icon, Runnable action) {
        if (leader) {
            button(slot, icon, e -> action.run());
            return;
        }
        String name = icon.hasItemMeta() && icon.getItemMeta().hasDisplayName() ? icon.getItemMeta().getDisplayName() : "";
        item(slot, new ItemBuilder(XMaterial.GRAY_DYE)
                .name("&7" + de.theredend2000.duels.util.Text.strip(name))
                .lore(msg().getList("gui.party.leader-only"))
                .hideFlags().build());
    }

    private void label(int slot, XMaterial pane, String key, String... placeholders) {
        item(slot, new ItemBuilder(pane)
                .name(msg().plain("gui.party.section." + key + ".name", placeholders))
                .lore(msg().getList("gui.party.section." + key + ".lore", placeholders))
                .hideFlags().build());
    }

    private int countOpen() {
        int count = 0;
        for (Party party : plugin.getPartyManager().getParties()) {
            if (party.isOpen()) count++;
        }
        return count;
    }
}
