package de.theredend2000.duels.party;

import de.theredend2000.duels.Main;
import de.theredend2000.duels.api.PartyCreateEvent;
import de.theredend2000.duels.api.PartyDisbandEvent;
import de.theredend2000.duels.api.PartyJoinEvent;
import de.theredend2000.duels.api.PartyLeaderChangeEvent;
import de.theredend2000.duels.api.PartyLeaveEvent;
import de.theredend2000.duels.hooks.ExternalParties;
import de.theredend2000.duels.hooks.PartiesHook;
import de.theredend2000.duels.kit.Kit;
import de.theredend2000.duels.managers.MessageManager;
import de.theredend2000.duels.match.MatchType;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class PartyManager {
    private final Main plugin;
    private final Map<UUID, Party> byPlayer = new HashMap<>();
    private final Map<UUID, Party> externalParties = new HashMap<>();
    private ExternalParties external;

    public PartyManager(Main plugin) {
        this.plugin = plugin;
    }

    public void setupExternal() {
        external = null;
        externalParties.clear();
        String provider = plugin.getConfig().getString("party.provider", "AUTO").toUpperCase(java.util.Locale.ROOT);
        if (provider.equals("DUELS")) return;
        if (Bukkit.getPluginManager().isPluginEnabled("Parties")) {
            try {
                external = new PartiesHook();
                plugin.getLogger().info("Using parties of the plugin Parties.");
            } catch (Throwable t) {
                plugin.getLogger().warning("Could not hook into Parties: " + t);
            }
        } else if (provider.equals("PARTIES")) {
            plugin.getLogger().warning("party.provider is PARTIES, but the plugin Parties is not installed. Using Duels parties.");
        }
    }

    public boolean isExternal() {
        return external != null;
    }

    public String getExternalName() {
        return external == null ? "Duels" : external.getName();
    }

    private boolean blockExternal(Player player) {
        if (external == null) return false;
        msg().send(player, "party.external", "%plugin%", external.getName());
        return true;
    }

    private Party syncExternal(UUID uuid) {
        UUID id = external.getPartyId(uuid);
        if (id == null) return null;
        Set<UUID> members = external.getMembers(id);
        if (members.isEmpty()) return null;
        UUID leader = external.getLeader(id);
        if (leader == null || !members.contains(leader)) leader = members.iterator().next();
        Party party = externalParties.get(id);
        if (party == null) {
            party = new Party(leader);
            externalParties.put(id, party);
        }
        party.setLeader(leader);
        party.getMembers().clear();
        party.getMembers().addAll(members);
        return party;
    }

    private MessageManager msg() {
        return plugin.getMessageManager();
    }

    public Party getParty(Player player) {
        return getParty(player.getUniqueId());
    }

    public Party getParty(UUID uuid) {
        if (external != null) return syncExternal(uuid);
        return byPlayer.get(uuid);
    }

    public boolean isInParty(Player player) {
        return getParty(player) != null;
    }

    public Collection<Party> getParties() {
        if (external != null) {
            Set<Party> parties = new LinkedHashSet<>();
            for (Player online : Bukkit.getOnlinePlayers()) {
                Party party = syncExternal(online.getUniqueId());
                if (party != null) parties.add(party);
            }
            return Collections.unmodifiableCollection(parties);
        }
        return Collections.unmodifiableCollection(new LinkedHashSet<>(byPlayer.values()));
    }

    private int maxSize() {
        return Math.max(2, plugin.getConfig().getInt("party.max-size", 8));
    }

    public Party create(Player player) {
        if (blockExternal(player)) return null;
        if (isInParty(player)) {
            msg().send(player, "party.already-in-party");
            return null;
        }
        Party party = new Party(player.getUniqueId());
        byPlayer.put(player.getUniqueId(), party);
        Bukkit.getPluginManager().callEvent(new PartyCreateEvent(party, player.getUniqueId()));
        msg().send(player, "party.created");
        return party;
    }

    public void invite(Player inviter, Player target) {
        if (blockExternal(inviter)) return;
        Party party = getParty(inviter);
        if (party == null) {
            party = create(inviter);
            if (party == null) return;
        }
        if (!party.isLeader(inviter.getUniqueId())) {
            msg().send(inviter, "party.only-leader");
            return;
        }
        if (target == inviter) {
            msg().send(inviter, "party.invite-self");
            return;
        }
        if (isInParty(target)) {
            msg().send(inviter, "party.target-in-party", "%player%", target.getName());
            return;
        }
        if (!plugin.getPlayerDataManager().get(target).isAllowPartyInvites()) {
            msg().send(inviter, "party.invites-disabled", "%player%", target.getName());
            return;
        }
        if (party.size() >= maxSize()) {
            msg().send(inviter, "party.full", "%max%", String.valueOf(maxSize()));
            return;
        }
        party.getInvites().put(target.getUniqueId(), System.currentTimeMillis());
        msg().send(inviter, "party.invite-sent", "%player%", target.getName());

        msg().sendList(target, "party.invite-received", "%player%", inviter.getName());
        target.spigot().sendMessage(buttons(
                msg().plain("party.invite-accept-button"), "/duel party accept " + inviter.getName(), msg().plain("party.invite-accept-hover"),
                msg().plain("party.invite-deny-button"), "/duel party deny " + inviter.getName(), msg().plain("party.invite-deny-hover")));
    }

    public static BaseComponent[] buttons(String accept, String acceptCommand, String acceptHover,
                                          String deny, String denyCommand, String denyHover) {
        List<BaseComponent> parts = new ArrayList<>();
        TextComponent a = new TextComponent(TextComponent.fromLegacyText(accept));
        a.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, acceptCommand));
        a.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, TextComponent.fromLegacyText(acceptHover)));
        parts.add(a);
        parts.add(new TextComponent("   "));
        TextComponent d = new TextComponent(TextComponent.fromLegacyText(deny));
        d.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, denyCommand));
        d.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, TextComponent.fromLegacyText(denyHover)));
        parts.add(d);
        return parts.toArray(new BaseComponent[0]);
    }

    public void accept(Player player, Player leader) {
        if (blockExternal(player)) return;
        Party party = leader == null ? null : getParty(leader);
        if (party == null || !isInviteValid(party, player.getUniqueId())) {
            msg().send(player, "party.no-invite");
            return;
        }
        if (isInParty(player)) {
            msg().send(player, "party.already-in-party");
            return;
        }
        if (party.size() >= maxSize()) {
            msg().send(player, "party.full", "%max%", String.valueOf(maxSize()));
            return;
        }
        party.getInvites().remove(player.getUniqueId());
        addMember(party, player);
    }

    public void join(Player player, Player leader) {
        if (blockExternal(player)) return;
        Party party = leader == null ? null : getParty(leader);
        if (party == null || !party.isOpen()) {
            msg().send(player, "party.not-open");
            return;
        }
        if (isInParty(player)) {
            msg().send(player, "party.already-in-party");
            return;
        }
        if (party.size() >= maxSize()) {
            msg().send(player, "party.full", "%max%", String.valueOf(maxSize()));
            return;
        }
        addMember(party, player);
    }

    private void addMember(Party party, Player player) {
        if (plugin.getQueueManager().isQueued(party.getLeaderPlayer() == null ? player : party.getLeaderPlayer())) {
            Player leader = party.getLeaderPlayer();
            if (leader != null) plugin.getQueueManager().leave(leader, false);
        }
        plugin.getQueueManager().leave(player, true);
        party.getMembers().add(player.getUniqueId());
        byPlayer.put(player.getUniqueId(), party);
        Bukkit.getPluginManager().callEvent(new PartyJoinEvent(party, player.getUniqueId()));
        broadcast(party, "party.joined", "%player%", player.getName());
    }

    public void deny(Player player, Player leader) {
        if (blockExternal(player)) return;
        Party party = leader == null ? null : getParty(leader);
        if (party == null || party.getInvites().remove(player.getUniqueId()) == null) {
            msg().send(player, "party.no-invite");
            return;
        }
        msg().send(player, "party.invite-denied-self", "%player%", leader.getName());
        msg().send(leader, "party.invite-denied", "%player%", player.getName());
    }

    private boolean isInviteValid(Party party, UUID uuid) {
        Long time = party.getInvites().get(uuid);
        long expiry = plugin.getConfig().getLong("party.invite-expiry-seconds", 60) * 1000L;
        return time != null && System.currentTimeMillis() - time <= expiry;
    }

    public void leave(Player player) {
        if (blockExternal(player)) return;
        Party party = getParty(player);
        if (party == null) {
            msg().send(player, "party.not-in-party");
            return;
        }
        plugin.getQueueManager().leave(player, false);
        if (party.isLeader(player.getUniqueId()) && party.size() <= 1) {
            disband(party, player);
            return;
        }
        removeMember(party, player.getUniqueId(), PartyLeaveEvent.Reason.LEFT);
        msg().send(player, "party.left-self");
        broadcast(party, "party.left", "%player%", player.getName());
    }

    private void removeMember(Party party, UUID uuid, PartyLeaveEvent.Reason reason) {
        party.getMembers().remove(uuid);
        byPlayer.remove(uuid);
        Bukkit.getPluginManager().callEvent(new PartyLeaveEvent(party, uuid, reason));
        if (party.getMembers().isEmpty()) return;
        if (party.isLeader(uuid)) {
            UUID next = party.getMembers().iterator().next();
            party.setLeader(next);
            Bukkit.getPluginManager().callEvent(new PartyLeaderChangeEvent(party, uuid, next));
            Player leader = Bukkit.getPlayer(next);
            broadcast(party, "party.new-leader", "%player%", leader == null ? "?" : leader.getName());
        }
        if (party.size() == 1 && plugin.getConfig().getBoolean("party.disband-when-alone", false)) {
            Player last = party.getLeaderPlayer();
            disband(party, last);
        }
    }

    public void kick(Player leader, Player target) {
        if (blockExternal(leader)) return;
        Party party = getParty(leader);
        if (party == null) {
            msg().send(leader, "party.not-in-party");
            return;
        }
        if (!party.isLeader(leader.getUniqueId())) {
            msg().send(leader, "party.only-leader");
            return;
        }
        if (target == null || !party.getMembers().contains(target.getUniqueId()) || target == leader) {
            msg().send(leader, "party.not-member");
            return;
        }
        plugin.getQueueManager().leave(leader, false);
        removeMember(party, target.getUniqueId(), PartyLeaveEvent.Reason.KICKED);
        msg().send(target, "party.kicked-self");
        broadcast(party, "party.kicked", "%player%", target.getName());
    }

    public void promote(Player leader, Player target) {
        if (blockExternal(leader)) return;
        Party party = getParty(leader);
        if (party == null || !party.isLeader(leader.getUniqueId())) {
            msg().send(leader, "party.only-leader");
            return;
        }
        if (target == null || !party.getMembers().contains(target.getUniqueId()) || target == leader) {
            msg().send(leader, "party.not-member");
            return;
        }
        party.setLeader(target.getUniqueId());
        Bukkit.getPluginManager().callEvent(new PartyLeaderChangeEvent(party, leader.getUniqueId(), target.getUniqueId()));
        broadcast(party, "party.new-leader", "%player%", target.getName());
    }

    public void disband(Party party, Player by) {
        if (by != null && blockExternal(by)) return;
        if (external != null) return;
        if (by != null && !party.isLeader(by.getUniqueId())) {
            msg().send(by, "party.only-leader");
            return;
        }
        Player leader = party.getLeaderPlayer();
        if (leader != null) plugin.getQueueManager().leave(leader, true);
        broadcast(party, "party.disbanded");
        Bukkit.getPluginManager().callEvent(new PartyDisbandEvent(party));
        for (UUID uuid : new ArrayList<>(party.getMembers())) {
            byPlayer.remove(uuid);
        }
        party.getMembers().clear();
    }

    public void toggleOpen(Player player) {
        if (blockExternal(player)) return;
        Party party = getParty(player);
        if (party == null || !party.isLeader(player.getUniqueId())) {
            msg().send(player, "party.only-leader");
            return;
        }
        party.setOpen(!party.isOpen());
        broadcast(party, party.isOpen() ? "party.opened" : "party.closed", "%player%", player.getName());
    }

    public void chat(Player player, String message) {
        if (blockExternal(player)) return;
        Party party = getParty(player);
        if (party == null) {
            msg().send(player, "party.not-in-party");
            return;
        }
        String formatted = msg().get("party.chat-format", "%player%", player.getName(), "%message%", message);
        for (Player member : party.getOnlineMembers()) {
            member.sendMessage(formatted);
        }
    }

    public void split(Player leader, Kit kit) {
        Party party = getParty(leader);
        if (party == null || !party.isLeader(leader.getUniqueId())) {
            msg().send(leader, "party.only-leader");
            return;
        }
        List<Player> members = party.getOnlineMembers();
        if (members.size() < 2) {
            msg().send(leader, "party.split-too-small");
            return;
        }
        for (Player member : members) {
            if (plugin.getMatchManager().isBusy(member)) {
                msg().send(leader, "party.member-busy", "%player%", member.getName());
                return;
            }
        }
        plugin.getQueueManager().leave(leader, true);
        Collections.shuffle(members);
        List<Player> teamA = new ArrayList<>(members.subList(0, members.size() / 2));
        List<Player> teamB = new ArrayList<>(members.subList(members.size() / 2, members.size()));
        plugin.getMatchManager().start(MatchType.PARTY_SPLIT, kit, null, teamA, teamB, 0);
    }

    public void handleQuit(Player player) {
        Party party = getParty(player);
        if (party == null) return;
        plugin.getQueueManager().leave(player, true);
        if (external != null) return;
        if (party.size() <= 1) {
            party.getMembers().clear();
            byPlayer.remove(player.getUniqueId());
            return;
        }
        removeMember(party, player.getUniqueId(), PartyLeaveEvent.Reason.QUIT);
        broadcast(party, "party.left", "%player%", player.getName());
    }

    public void broadcast(Party party, String key, String... placeholders) {
        for (Player member : party.getOnlineMembers()) {
            msg().send(member, key, placeholders);
        }
    }
}
