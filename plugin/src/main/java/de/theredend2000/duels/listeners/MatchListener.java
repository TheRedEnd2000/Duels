package de.theredend2000.duels.listeners;

import com.cryptomorin.xseries.XMaterial;
import de.theredend2000.duels.Main;
import de.theredend2000.duels.arena.Arena;
import de.theredend2000.duels.arena.Cuboid;
import de.theredend2000.duels.kit.Kit;
import de.theredend2000.duels.kit.KitMode;
import de.theredend2000.duels.kit.KitRule;
import de.theredend2000.duels.managers.ItemManager;
import de.theredend2000.duels.match.Match;
import de.theredend2000.duels.match.MatchManager;
import de.theredend2000.duels.match.MatchState;
import de.theredend2000.duels.match.MatchTeam;
import de.theredend2000.duels.platform.PlatformAccess;
import de.theredend2000.duels.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.EnderPearl;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerPickupItemEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.projectiles.ProjectileSource;

import java.util.UUID;

@SuppressWarnings("deprecation")
public class MatchListener implements Listener {
    private final Main plugin;

    public MatchListener(Main plugin) {
        this.plugin = plugin;
    }

    private MatchManager matches() {
        return plugin.getMatchManager();
    }

    private static Player resolveAttacker(Entity damager) {
        if (damager instanceof Player) return (Player) damager;
        if (damager instanceof Projectile) {
            ProjectileSource shooter = ((Projectile) damager).getShooter();
            if (shooter instanceof Player) return (Player) shooter;
        }
        return null;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onBlockInteract(PlayerInteractEvent event) {
        if (event.getClickedBlock() == null) return;
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK && event.getAction() != Action.PHYSICAL) return;
        Match match = matches().getMatch(event.getPlayer());
        if (match == null) return;
        de.theredend2000.duels.kit.InteractCategory category =
                de.theredend2000.duels.kit.InteractCategory.of(event.getClickedBlock().getType());
        if (category == null) return;
        boolean allowed = match.getState() == MatchState.RUNNING && match.isAlive(event.getPlayer().getUniqueId())
                && match.getKit().allowsInteraction(category);
        if (allowed) return;
        if (event.getAction() == Action.PHYSICAL) {
            event.setCancelled(true);
        } else {
            event.setUseInteractedBlock(org.bukkit.event.Event.Result.DENY);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player)) return;
        Player victim = (Player) event.getEntity();

        if (plugin.getSpectateManager().isSpectating(victim) || plugin.getKitEditorManager().isEditing(victim)) {
            event.setCancelled(true);
            return;
        }
        Match match = matches().getMatch(victim);
        if (match == null) return;
        if (match.getState() != MatchState.RUNNING || !match.isAlive(victim.getUniqueId())) {
            event.setCancelled(true);
            victim.setFireTicks(0);
            return;
        }
        Kit kit = match.getKit();
        EntityDamageEvent.DamageCause cause = event.getCause();
        if (cause == EntityDamageEvent.DamageCause.FALL && !kit.is(KitRule.FALL_DAMAGE)) {
            event.setCancelled(true);
            return;
        }
        if (kit.getMode().isDamageless()) {
            if (cause == EntityDamageEvent.DamageCause.ENTITY_ATTACK || cause == EntityDamageEvent.DamageCause.PROJECTILE) {
                event.setDamage(0);
            } else if (cause != EntityDamageEvent.DamageCause.VOID) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDamageByEntity(EntityDamageByEntityEvent event) {
        Player attacker = resolveAttacker(event.getDamager());
        if (attacker == null) return;

        if (plugin.getSpectateManager().isSpectating(attacker) || plugin.getKitEditorManager().isEditing(attacker)) {
            event.setCancelled(true);
            return;
        }
        Match attackerMatch = matches().getMatch(attacker);
        if (!(event.getEntity() instanceof Player)) {
            if (attackerMatch != null && !attackerMatch.isAlive(attacker.getUniqueId())) event.setCancelled(true);
            return;
        }
        Player victim = (Player) event.getEntity();
        Match victimMatch = matches().getMatch(victim);
        if (attackerMatch == null && victimMatch == null) return;

        if (attacker == victim) {
            return;
        }
        if (attackerMatch != victimMatch || attackerMatch.getState() != MatchState.RUNNING
                || !attackerMatch.isAlive(attacker.getUniqueId()) || !attackerMatch.isAlive(victim.getUniqueId())) {
            event.setCancelled(true);
            return;
        }
        Match match = attackerMatch;
        MatchTeam team = match.getTeam(attacker.getUniqueId());
        if (team != null && team.contains(victim.getUniqueId()) && !match.getKit().is(KitRule.FRIENDLY_FIRE)) {
            event.setCancelled(true);
            return;
        }

        match.setLastDamager(victim.getUniqueId(), attacker.getUniqueId());
        match.getStats(attacker.getUniqueId()).hit(event.getFinalDamage());
        match.getStats(victim.getUniqueId()).resetCombo();

        if (match.getKit().getMode() == KitMode.BOXING && event.getDamager() instanceof Player && team != null) {
            int target = match.getKit().value(KitRule.BOXING_HITS);
            if (teamHits(match, team) >= target) {
                event.setCancelled(true);
                MatchTeam enemy = match.getOther(team);
                java.util.List<UUID> alive = new java.util.ArrayList<>(enemy.getAlive());
                alive.remove(victim.getUniqueId());
                alive.add(0, victim.getUniqueId());
                for (UUID uuid : alive) {
                    if (match.getState() != MatchState.RUNNING) break;
                    Player loser = Bukkit.getPlayer(uuid);
                    if (loser != null) matches().eliminate(match, loser, attacker.getUniqueId(), "boxing", false);
                }
            }
        }
    }

    public static int teamHits(Match match, MatchTeam team) {
        int hits = 0;
        for (UUID member : team.getMembers()) hits += match.getStats(member).getHits();
        return hits;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onLethalDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player)) return;
        Player victim = (Player) event.getEntity();
        Match match = matches().getMatch(victim);
        if (match == null || match.getState() != MatchState.RUNNING || !match.isAlive(victim.getUniqueId())) return;

        if (event.isCancelled() && event instanceof EntityDamageByEntityEvent
                && plugin.getConfig().getBoolean("match.override-pvp-protection", true)) {
            Player attacker = resolveAttacker(((EntityDamageByEntityEvent) event).getDamager());
            if (attacker != null && attacker != victim && match.isAlive(attacker.getUniqueId())) {
                MatchTeam team = match.getTeam(attacker.getUniqueId());
                boolean teammate = team != null && team.contains(victim.getUniqueId());
                if (!teammate || match.getKit().is(KitRule.FRIENDLY_FIRE)) {
                    event.setCancelled(false);
                }
            }
        }
        if (event.isCancelled()) return;

        if (victim.getHealth() - event.getFinalDamage() > 0) return;
        if (MatchManager.isTotem(PlatformAccess.get().getItemInMainHand(victim))
                || MatchManager.isTotem(PlatformAccess.get().getOffHand(victim.getInventory()))) {
            return;
        }
        event.setCancelled(true);
        UUID killer = match.getLastDamager(victim.getUniqueId());
        if (event instanceof EntityDamageByEntityEvent) {
            Player attacker = resolveAttacker(((EntityDamageByEntityEvent) event).getDamager());
            if (attacker != null && attacker != victim) killer = attacker.getUniqueId();
        }
        matches().eliminate(match, victim, killer, causeKey(event.getCause()), false);
    }

    private static String causeKey(EntityDamageEvent.DamageCause cause) {
        switch (cause.name()) {
            case "VOID":
                return "void";
            case "FALL":
                return "fall";
            case "FIRE":
            case "FIRE_TICK":
            case "HOT_FLOOR":
                return "fire";
            case "LAVA":
                return "lava";
            case "PROJECTILE":
                return "projectile";
            case "BLOCK_EXPLOSION":
            case "ENTITY_EXPLOSION":
                return "explosion";
            case "MAGIC":
            case "POISON":
            case "WITHER":
                return "magic";
            case "DROWNING":
                return "drowning";
            default:
                return "generic";
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        Match match = matches().getMatch(player);
        if (match == null) return;
        event.getDrops().clear();
        event.setDroppedExp(0);
        event.setDeathMessage(null);
        if (match.isAlive(player.getUniqueId()) && match.getState() == MatchState.RUNNING) {
            matches().eliminate(match, player, match.getLastDamager(player.getUniqueId()), "generic", false);
        }
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline() && player.isDead()) {
                try {
                    player.spigot().respawn();
                } catch (Throwable ignored) {
                }
            }
        }, 2L);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        Match match = matches().getMatch(player);
        if (match == null) return;
        Location spectator = match.getArena().getSpectatorLocation();
        if (spectator != null) event.setRespawnLocation(spectator);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (matches().getMatch(player) != match) return;
            player.setAllowFlight(true);
            player.setFlying(true);
            if (match.getState() == MatchState.ENDING && match.getType().isRematchAllowed() && match.isSolo()) {
                plugin.getItemManager().give(player, ItemManager.REMATCH);
            }
            plugin.getItemManager().give(player, ItemManager.LEAVE_MATCH);
        }, 1L);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFood(FoodLevelChangeEvent event) {
        if (!(event.getEntity() instanceof Player)) return;
        Player player = (Player) event.getEntity();
        if (plugin.getSpectateManager().isSpectating(player) || plugin.getKitEditorManager().isEditing(player)) {
            event.setCancelled(true);
            return;
        }
        Match match = matches().getMatch(player);
        if (match == null) return;
        if (match.getState() != MatchState.RUNNING || !match.isAlive(player.getUniqueId()) || !match.getKit().is(KitRule.HUNGER)) {
            if (event.getFoodLevel() < player.getFoodLevel()) event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onRegen(EntityRegainHealthEvent event) {
        if (!(event.getEntity() instanceof Player)) return;
        Match match = matches().getMatch((Player) event.getEntity());
        if (match == null || match.getKit().is(KitRule.NATURAL_REGEN)) return;
        String reason = event.getRegainReason().name();
        if (reason.equals("SATIATED") || reason.equals("REGEN")) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        Player player = event.getPlayer();
        if (plugin.getSpectateManager().isSpectating(player) || plugin.getKitEditorManager().isEditing(player)) {
            event.setCancelled(true);
            return;
        }
        Match match = matches().getMatch(player);
        if (match == null) return;
        if (match.getState() != MatchState.RUNNING || !match.isAlive(player.getUniqueId())
                || !match.getKit().is(KitRule.DROP_ITEMS)
                || plugin.getItemManager().identify(event.getItemDrop().getItemStack()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPickup(PlayerPickupItemEvent event) {
        Player player = event.getPlayer();
        if (plugin.getSpectateManager().isSpectating(player) || plugin.getKitEditorManager().isEditing(player)) {
            event.setCancelled(true);
            return;
        }
        Match match = matches().getMatch(player);
        if (match == null) return;
        if (match.getState() != MatchState.RUNNING || !match.isAlive(player.getUniqueId()) || !match.getKit().is(KitRule.PICKUP_ITEMS)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onLaunch(ProjectileLaunchEvent event) {
        Projectile projectile = event.getEntity();
        if (!(projectile.getShooter() instanceof Player)) return;
        Player player = (Player) projectile.getShooter();
        if (plugin.getSpectateManager().isSpectating(player)) {
            event.setCancelled(true);
            return;
        }
        Match match = matches().getMatch(player);
        if (match == null) return;
        if (match.getState() != MatchState.RUNNING || !match.isAlive(player.getUniqueId())) {
            event.setCancelled(true);
            return;
        }
        if (projectile instanceof EnderPearl) {
            int cooldown = match.getKit().value(KitRule.ENDERPEARL_COOLDOWN);
            if (cooldown > 0) {
                match.getPearlCooldowns().put(player.getUniqueId(), System.currentTimeMillis());
                PlatformAccess.get().setItemCooldown(player, XMaterial.ENDER_PEARL.parseItem(), cooldown * 20);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPearlUse(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (event.getItem() == null || !XMaterial.ENDER_PEARL.isSimilar(event.getItem())) return;
        Player player = event.getPlayer();
        Match match = matches().getMatch(player);
        if (match == null) return;
        if (match.getState() != MatchState.RUNNING || !match.isAlive(player.getUniqueId())) {
            event.setCancelled(true);
            return;
        }
        int cooldown = match.getKit().value(KitRule.ENDERPEARL_COOLDOWN);
        if (cooldown <= 0) return;
        Long last = match.getPearlCooldowns().get(player.getUniqueId());
        long now = System.currentTimeMillis();
        if (last != null && now - last < cooldown * 1000L) {
            event.setCancelled(true);
            player.updateInventory();
            plugin.getMessageManager().send(player, "match.pearl-cooldown",
                    "%seconds%", Text.decimal((cooldown * 1000L - (now - last)) / 1000.0D));
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null || (from.getBlockX() == to.getBlockX() && from.getBlockY() == to.getBlockY() && from.getBlockZ() == to.getBlockZ())) {
            return;
        }
        Player player = event.getPlayer();
        Match match = matches().getMatch(player);
        if (match == null) return;

        if (match.getState() == MatchState.STARTING) {
            if (plugin.getConfig().getBoolean("match.countdown.freeze", true)
                    && (from.getBlockX() != to.getBlockX() || from.getBlockZ() != to.getBlockZ())) {
                Location back = from.clone();
                back.setYaw(to.getYaw());
                back.setPitch(to.getPitch());
                event.setTo(back);
            }
            return;
        }
        if (match.getState() != MatchState.RUNNING || !match.isAlive(player.getUniqueId())) {
            if (to.getY() < match.getArena().getVoidY()) {
                Location spectator = match.getArena().getSpectatorLocation();
                if (spectator != null) event.setTo(spectator);
            }
            return;
        }

        Arena arena = match.getArena();
        Kit kit = match.getKit();
        if (to.getY() < arena.getVoidY()) {
            matches().eliminate(match, player, match.getLastDamager(player.getUniqueId()), "void", false);
            return;
        }
        if (kit.getMode() == KitMode.SUMO || kit.is(KitRule.DEATH_IN_WATER)) {
            String type = to.getBlock().getType().name();
            if (type.contains("WATER")) {
                matches().eliminate(match, player, match.getLastDamager(player.getUniqueId()), "water", false);
                return;
            }
        }
        if (kit.getMode() == KitMode.SUMO) {
            double lowest = Math.min(arena.getSpawnA().getY(), arena.getSpawnB().getY());
            if (to.getY() < lowest - plugin.getConfig().getDouble("rules.sumo-fall-distance", 3)) {
                matches().eliminate(match, player, match.getLastDamager(player.getUniqueId()), "sumo", false);
                return;
            }
        }
        Cuboid region = arena.getRegion();
        String action = plugin.getConfig().getString("match.leave-region", "TELEPORT_BACK");
        if (region != null && !region.containsXZ(to, 0) && !"NONE".equalsIgnoreCase(action)) {
            if ("ELIMINATE".equalsIgnoreCase(action)) {
                matches().eliminate(match, player, match.getLastDamager(player.getUniqueId()), "left-arena", false);
            } else {
                event.setTo(from);
                plugin.getMessageManager().send(player, "match.leave-region");
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPearlTeleport(PlayerTeleportEvent event) {
        if (event.getCause() != PlayerTeleportEvent.TeleportCause.ENDER_PEARL) return;
        Match match = matches().getMatch(event.getPlayer());
        if (match == null) return;
        Cuboid region = match.getArena().getRegion();
        if (region != null && !region.contains(event.getTo())) {
            event.setCancelled(true);
            plugin.getMessageManager().send(event.getPlayer(), "match.leave-region");
        }
    }
}
