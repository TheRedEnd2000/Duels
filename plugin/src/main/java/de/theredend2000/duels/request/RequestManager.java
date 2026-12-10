package de.theredend2000.duels.request;

import de.theredend2000.duels.Main;
import de.theredend2000.duels.arena.Arena;
import de.theredend2000.duels.kit.Kit;
import de.theredend2000.duels.managers.MessageManager;
import de.theredend2000.duels.match.MatchType;
import de.theredend2000.duels.party.Party;
import de.theredend2000.duels.party.PartyManager;
import de.theredend2000.duels.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class RequestManager {
    private final Main plugin;
    private final Map<UUID, Map<UUID, DuelRequest>> requests = new HashMap<>();
    private BukkitTask task;

    public RequestManager(Main plugin) {
        this.plugin = plugin;
    }

    private MessageManager msg() {
        return plugin.getMessageManager();
    }

    public void start() {
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::expire, 20L, 20L);
    }

    public void stop() {
        if (task != null) task.cancel();
        requests.clear();
    }

    private long expiryMillis() {
        return Math.max(5, plugin.getConfig().getLong("requests.expiry-seconds", 60)) * 1000L;
    }

    public boolean canChallenge(Player sender, Player target, boolean party) {
        if (target == null || !target.isOnline()) {
            msg().send(sender, "general.player-not-found");
            return false;
        }
        if (target == sender) {
            msg().send(sender, "requests.self");
            return false;
        }
        if (plugin.isDisabledWorld(sender.getWorld()) || plugin.isDisabledWorld(target.getWorld())) {
            msg().send(sender, "general.disabled-world");
            return false;
        }
        if (plugin.getMatchManager().isBusy(sender)) {
            msg().send(sender, "general.busy");
            return false;
        }
        if (plugin.getMatchManager().isBusy(target)) {
            msg().send(sender, "requests.target-busy", "%player%", target.getName());
            return false;
        }
        if (!plugin.getPlayerDataManager().get(target).isAllowRequests()) {
            msg().send(sender, "requests.target-disabled", "%player%", target.getName());
            return false;
        }
        if (getRequest(target, sender) != null) {
            msg().send(sender, "requests.already-sent", "%player%", target.getName());
            return false;
        }
        if (party) {
            PartyManager parties = plugin.getPartyManager();
            Party own = parties.getParty(sender);
            Party other = parties.getParty(target);
            if (own == null || !own.isLeader(sender.getUniqueId())) {
                msg().send(sender, "party.only-leader");
                return false;
            }
            if (other == null || !other.isLeader(target.getUniqueId())) {
                msg().send(sender, "requests.target-not-party-leader", "%player%", target.getName());
                return false;
            }
            if (own == other) {
                msg().send(sender, "requests.same-party");
                return false;
            }
        }
        return true;
    }

    public void send(Player sender, Player target, Kit kit, Arena arena, double bet, boolean party) {
        if (!canChallenge(sender, target, party)) return;
        if (kit == null || !kit.canUse(sender)) {
            msg().send(sender, "requests.choose-kit");
            return;
        }
        if (bet > 0) {
            if (!plugin.getEconomy().isBettingEnabled()) {
                bet = 0;
            } else if (!plugin.getEconomy().has(sender, bet)) {
                msg().send(sender, "bets.not-enough-money-self", "%amount%", plugin.getEconomy().format(bet));
                return;
            }
        }
        DuelRequest request = new DuelRequest(sender.getUniqueId(), target.getUniqueId(), kit, arena, bet, party);
        Map<UUID, DuelRequest> map = requests.get(target.getUniqueId());
        if (map == null) {
            map = new HashMap<>();
            requests.put(target.getUniqueId(), map);
        }
        map.put(sender.getUniqueId(), request);

        String arenaName = arena == null ? msg().plain("requests.random-arena") : Text.color(arena.getDisplayName());
        String betText = bet > 0 ? plugin.getEconomy().format(bet) : msg().plain("requests.no-bet");
        String partyInfo = "";
        if (party) {
            Party own = plugin.getPartyManager().getParty(sender);
            Party other = plugin.getPartyManager().getParty(target);
            partyInfo = own.size() + "v" + other.size();
        }
        msg().send(sender, party ? "requests.party-sent" : "requests.sent", "%player%", target.getName(),
                "%kit%", Text.color(kit.getDisplayName()), "%arena%", arenaName, "%bet%", betText,
                "%seconds%", String.valueOf(expiryMillis() / 1000L));
        msg().sendList(target, party ? "requests.party-received" : "requests.received",
                "%player%", sender.getName(), "%kit%", Text.color(kit.getDisplayName()), "%arena%", arenaName,
                "%bet%", betText, "%size%", partyInfo, "%seconds%", String.valueOf(expiryMillis() / 1000L));
        target.spigot().sendMessage(PartyManager.buttons(
                msg().plain("requests.accept-button"), "/duel accept " + sender.getName(), msg().plain("requests.accept-hover", "%player%", sender.getName()),
                msg().plain("requests.deny-button"), "/duel deny " + sender.getName(), msg().plain("requests.deny-hover", "%player%", sender.getName())));
    }

    public DuelRequest getRequest(Player target, Player sender) {
        Map<UUID, DuelRequest> map = requests.get(target.getUniqueId());
        if (map == null) return null;
        DuelRequest request = map.get(sender.getUniqueId());
        if (request != null && System.currentTimeMillis() - request.getCreatedAt() > expiryMillis()) {
            map.remove(sender.getUniqueId());
            return null;
        }
        return request;
    }

    public List<DuelRequest> getRequestsFor(Player target) {
        Map<UUID, DuelRequest> map = requests.get(target.getUniqueId());
        return map == null ? new ArrayList<DuelRequest>() : new ArrayList<>(map.values());
    }

    public void accept(Player target, Player sender) {
        DuelRequest request = sender == null ? null : getRequest(target, sender);
        if (request == null) {
            msg().send(target, "requests.none", "%player%", sender == null ? "?" : sender.getName());
            return;
        }
        requests.get(target.getUniqueId()).remove(sender.getUniqueId());
        if (plugin.getMatchManager().isBusy(sender)) {
            msg().send(target, "requests.target-busy", "%player%", sender.getName());
            return;
        }
        if (plugin.getMatchManager().isBusy(target)) {
            msg().send(target, "general.busy");
            return;
        }
        if (!request.getKit().isEnabled()) {
            msg().send(target, "queue.kit-unavailable");
            return;
        }
        msg().send(sender, "requests.accepted", "%player%", target.getName());
        msg().send(target, "requests.accepted-self", "%player%", sender.getName());

        if (request.isParty()) {
            Party own = plugin.getPartyManager().getParty(sender);
            Party other = plugin.getPartyManager().getParty(target);
            if (own == null || other == null || own == other) {
                msg().send(target, "party.not-in-party");
                return;
            }
            List<Player> teamA = own.getOnlineMembers();
            List<Player> teamB = other.getOnlineMembers();
            for (Player member : teamA) plugin.getQueueManager().leave(member, true);
            for (Player member : teamB) plugin.getQueueManager().leave(member, true);
            plugin.getMatchManager().start(MatchType.PARTY_DUEL, request.getKit(), request.getArena(), teamA, teamB, request.getBet());
        } else {
            List<Player> teamA = new ArrayList<>();
            teamA.add(sender);
            List<Player> teamB = new ArrayList<>();
            teamB.add(target);
            plugin.getMatchManager().start(MatchType.DUEL, request.getKit(), request.getArena(), teamA, teamB, request.getBet());
        }
    }

    public void deny(Player target, Player sender) {
        DuelRequest request = sender == null ? null : getRequest(target, sender);
        if (request == null) {
            msg().send(target, "requests.none", "%player%", sender == null ? "?" : sender.getName());
            return;
        }
        requests.get(target.getUniqueId()).remove(sender.getUniqueId());
        msg().send(target, "requests.denied-self", "%player%", sender.getName());
        msg().send(sender, "requests.denied", "%player%", target.getName());
    }

    public void cancelAll(Player player) {
        requests.remove(player.getUniqueId());
        for (Map<UUID, DuelRequest> map : requests.values()) {
            map.remove(player.getUniqueId());
        }
    }

    private void expire() {
        long now = System.currentTimeMillis();
        long expiry = expiryMillis();
        for (Map<UUID, DuelRequest> map : requests.values()) {
            Iterator<DuelRequest> iterator = map.values().iterator();
            while (iterator.hasNext()) {
                DuelRequest request = iterator.next();
                if (now - request.getCreatedAt() > expiry) {
                    iterator.remove();
                    Player sender = Bukkit.getPlayer(request.getSender());
                    Player target = Bukkit.getPlayer(request.getTarget());
                    if (sender != null) msg().send(sender, "requests.expired", "%player%", target == null ? "?" : target.getName());
                    if (target != null) msg().send(target, "requests.expired-target", "%player%", sender == null ? "?" : sender.getName());
                }
            }
        }
        requests.values().removeIf(Map::isEmpty);
    }
}
