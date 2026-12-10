package de.theredend2000.duels.replay;

import com.cryptomorin.xseries.XMaterial;
import de.theredend2000.duels.Main;
import de.theredend2000.duels.managers.MessageManager;
import de.theredend2000.duels.platform.PlatformAccess;
import de.theredend2000.duels.platform.PlatformAdapter;
import de.theredend2000.duels.player.PlayerState;
import de.theredend2000.duels.util.ItemBuilder;
import de.theredend2000.duels.util.ItemSerializer;
import de.theredend2000.duels.util.Materials;
import de.theredend2000.duels.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class ReplaySession {
    public static final int SLOT_PLAYERS = 0;
    public static final int SLOT_BACK = 2;
    public static final int SLOT_PAUSE = 3;
    public static final int SLOT_FORWARD = 4;
    public static final int SLOT_SPEED = 6;
    public static final int SLOT_LEAVE = 8;

    private static final double[] SPEEDS = {0.25, 0.5, 1, 2, 4};
    private static final int SKIP_TICKS = 200;
    private static final String[] TEAM_COLORS = {"&9", "&c"};

    public static final class Fake {
        public final ReplayFile.Participant participant;
        public final int entityId;
        public final UUID fakeUuid = UUID.randomUUID();
        boolean spawned;
        boolean hasPosition;
        public boolean eliminated;
        boolean sneaking;
        public double x;
        public double y;
        public double z;
        float yaw;
        float pitch;
        public float health = 20;
        public float maxHealth = 20;
        final ItemStack[] equipment = new ItemStack[ReplayFile.SLOTS];

        Fake(ReplayFile.Participant participant, int entityId) {
            this.participant = participant;
            this.entityId = entityId;
        }

        public boolean isVisible() {
            return hasPosition && !eliminated;
        }
    }

    private final Main plugin;
    private final ReplayManager manager;
    private final Player viewer;
    private final ReplayFile replay;
    private final ReplayRenderer renderer;
    private final Map<Integer, Fake> fakes = new LinkedHashMap<>();
    private final Map<Integer, Integer> projectiles = new HashMap<>();
    private final Map<Long, Location> changedBlocks = new LinkedHashMap<>();
    private final Map<Long, String> pendingBlocks = new LinkedHashMap<>();
    private final Map<String, ItemStack> itemCache = new HashMap<>();
    private final World world;
    private BukkitTask task;
    private int tick;
    private boolean paused;
    private int speedIndex = 2;
    private double accumulator;
    private int timer;
    private boolean endAnnounced;

    ReplaySession(Main plugin, ReplayManager manager, Player viewer, ReplayFile replay, ReplayRenderer renderer, World world) {
        this.plugin = plugin;
        this.manager = manager;
        this.viewer = viewer;
        this.replay = replay;
        this.renderer = renderer;
        this.world = world;
        for (ReplayFile.Participant participant : replay.participants) {
            fakes.put(participant.index, new Fake(participant, renderer.newEntityId()));
        }
    }

    private MessageManager msg() {
        return plugin.getMessageManager();
    }

    public Player getViewer() {
        return viewer;
    }

    public ReplayFile getReplay() {
        return replay;
    }

    public List<Fake> getFakes() {
        return new ArrayList<>(fakes.values());
    }

    void start() {
        plugin.getPlayerStateManager().save(viewer);
        PlayerState.clear(viewer);
        viewer.setGameMode(GameMode.ADVENTURE);
        viewer.setAllowFlight(true);
        viewer.setFlying(true);
        PlatformAdapter adapter = PlatformAccess.get();
        for (Player other : Bukkit.getOnlinePlayers()) {
            if (other == viewer) continue;
            adapter.hidePlayer(plugin, viewer, other);
            adapter.hidePlayer(plugin, other, viewer);
        }
        Location start = startLocation();
        viewer.teleport(start);
        updateItems();

        applyTick(true);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::update, 1L, 1L);
        msg().send(viewer, "replay.started", "%players%", Text.color(title()), "%length%", Text.formatDuration(replay.lengthTicks / 20));
    }

    private Location startLocation() {
        double x = 0, y = 0, z = 0;
        int count = 0;
        for (int i = 0; i < Math.min(40, replay.ticks.size()); i++) {
            for (ReplayFile.Action action : replay.ticks.get(i)) {
                if (action.type != ReplayFile.MOVE) continue;
                x += action.x;
                y += action.y;
                z += action.z;
                count++;
            }
            if (count > 0) break;
        }
        if (count == 0) return world.getSpawnLocation();
        Location location = new Location(world, x / count, y / count + 3, z / count);
        location.setPitch(30f);
        return location;
    }

    public String title() {
        StringBuilder a = new StringBuilder();
        StringBuilder b = new StringBuilder();
        for (ReplayFile.Participant participant : replay.participants) {
            StringBuilder target = participant.team == 0 ? a : b;
            if (target.length() > 0) target.append("&7, ");
            target.append(TEAM_COLORS[participant.team & 1]).append(participant.name);
        }
        return a + " &7vs " + b;
    }

    void stop(boolean quit) {
        if (task != null) {
            task.cancel();
            task = null;
        }
        if (viewer.isOnline()) {
            destroyAll();
            restoreBlocks();
            PlatformAdapter adapter = PlatformAccess.get();
            for (Player other : Bukkit.getOnlinePlayers()) {
                if (other == viewer) continue;
                if (!manager.isWatching(other) && !plugin.getSpectateManager().isSpectating(other)) {
                    adapter.showPlayer(plugin, viewer, other);
                }
                if (!plugin.getSpectateManager().isSpectating(viewer)) {
                    adapter.showPlayer(plugin, other, viewer);
                }
            }
            viewer.setFlying(false);
            viewer.setAllowFlight(false);
        }
        plugin.getPlayerStateManager().restore(viewer, null);
        if (!quit) msg().send(viewer, "replay.stopped");
    }

    private void destroyAll() {
        List<Integer> ids = new ArrayList<>();
        for (Fake fake : fakes.values()) {
            if (fake.spawned) {
                ids.add(fake.entityId);
                renderer.removeProfile(viewer, fake.fakeUuid);
            }
            fake.spawned = false;
        }
        ids.addAll(projectiles.values());
        projectiles.clear();
        int[] array = new int[ids.size()];
        for (int i = 0; i < array.length; i++) array[i] = ids.get(i);
        renderer.destroy(viewer, array);
    }

    private void restoreBlocks() {
        PlatformAdapter adapter = PlatformAccess.get();
        for (Location location : changedBlocks.values()) {
            adapter.sendBlockChange(viewer, location, adapter.serializeBlock(location.getBlock()));
        }
        changedBlocks.clear();
        pendingBlocks.clear();
    }

    private void update() {
        if (!viewer.isOnline()) {
            manager.stop(viewer, true);
            return;
        }
        if (!paused) {
            accumulator += SPEEDS[speedIndex];
            while (accumulator >= 1 && tick < replay.lengthTicks) {
                applyTick(true);
                accumulator -= 1;
            }
            if (tick >= replay.lengthTicks) {
                accumulator = 0;
                paused = true;
                updateItems();
                if (!endAnnounced) {
                    endAnnounced = true;
                    msg().send(viewer, "replay.finished");
                }
            }
        }
        if (++timer % 2 == 0) Text.actionBar(viewer, actionBar());
    }

    private String actionBar() {
        StringBuilder players = new StringBuilder();
        for (Fake fake : fakes.values()) {
            if (players.length() > 0) players.append(" &8| ");
            players.append(TEAM_COLORS[fake.participant.team & 1]).append(fake.participant.name).append(' ');
            players.append(fake.eliminated ? "&8✖" : "&c❤" + Text.hearts(fake.health));
        }
        return msg().plain("replay.action-bar",
                "%state%", msg().plain(paused ? "replay.state-paused" : "replay.state-playing"),
                "%time%", Text.formatDuration(tick / 20),
                "%length%", Text.formatDuration(replay.lengthTicks / 20),
                "%speed%", speedText(),
                "%players%", players.toString());
    }

    private String speedText() {
        double speed = SPEEDS[speedIndex];
        return (speed == (long) speed ? String.valueOf((long) speed) : String.valueOf(speed)) + "x";
    }

    private void applyTick(boolean visual) {
        if (tick < replay.ticks.size()) {
            for (ReplayFile.Action action : replay.ticks.get(tick)) {
                apply(action, visual);
            }
        }
        tick++;
    }

    private void apply(ReplayFile.Action action, boolean visual) {
        Fake fake;
        switch (action.type) {
            case ReplayFile.MOVE:
                fake = fakes.get(action.id);
                if (fake == null || fake.eliminated) return;
                fake.x = action.x;
                fake.y = action.y;
                fake.z = action.z;
                fake.yaw = action.yaw;
                fake.pitch = action.pitch;
                fake.hasPosition = true;
                if (!visual) return;
                if (!fake.spawned) {
                    spawn(fake);
                } else {
                    renderer.move(viewer, fake.entityId, fake.x, fake.y, fake.z, fake.yaw, fake.pitch);
                }
                return;
            case ReplayFile.SNEAK:
                fake = fakes.get(action.id);
                if (fake == null) return;
                fake.sneaking = action.flag;
                if (visual && fake.spawned) renderer.sneak(viewer, fake.entityId, fake.sneaking);
                return;
            case ReplayFile.SWING:
                fake = fakes.get(action.id);
                if (visual && fake != null && fake.spawned) renderer.swing(viewer, fake.entityId);
                return;
            case ReplayFile.HURT:
                fake = fakes.get(action.id);
                if (visual && fake != null && fake.spawned) {
                    renderer.hurt(viewer, fake.entityId);
                    Materials.play(viewer, "ENTITY_PLAYER_HURT", 0.6f, 1f);
                }
                return;
            case ReplayFile.EQUIP:
                fake = fakes.get(action.id);
                if (fake == null) return;
                int slot = (int) action.value;
                if (slot < 0 || slot >= ReplayFile.SLOTS) return;
                fake.equipment[slot] = item(action.text);
                if (visual && fake.spawned) renderer.equip(viewer, fake.entityId, slot, fake.equipment[slot]);
                return;
            case ReplayFile.HEALTH:
                fake = fakes.get(action.id);
                if (fake == null) return;
                fake.health = action.value;
                fake.maxHealth = action.value2;
                return;
            case ReplayFile.ELIMINATED:
                fake = fakes.get(action.id);
                if (fake == null) return;
                fake.eliminated = true;
                if (fake.spawned) {
                    renderer.destroy(viewer, fake.entityId);
                    renderer.removeProfile(viewer, fake.fakeUuid);
                    fake.spawned = false;
                }
                if (visual) {
                    msg().send(viewer, "replay.eliminated", "%player%",
                            Text.color(TEAM_COLORS[fake.participant.team & 1] + fake.participant.name), "%time%", Text.formatDuration(tick / 20));
                }
                return;
            case ReplayFile.BLOCK:
                Location location = new Location(world, action.x, action.y, action.z);
                long key = de.theredend2000.duels.arena.regen.BlockTracker.key((int) action.x, (int) action.y, (int) action.z);
                changedBlocks.put(key, location);
                if (visual) {
                    PlatformAccess.get().sendBlockChange(viewer, location, action.text);
                } else {
                    pendingBlocks.put(key, action.text);
                }
                return;
            case ReplayFile.PROJECTILE_SPAWN:
                if (!visual) return;
                int entityId = renderer.newEntityId();
                if (renderer.spawnProjectile(viewer, entityId, action.text, action.x, action.y, action.z)) {
                    projectiles.put(action.id, entityId);
                }
                return;
            case ReplayFile.PROJECTILE_MOVE:
                Integer moving = projectiles.get(action.id);
                if (visual && moving != null) renderer.moveProjectile(viewer, moving, action.x, action.y, action.z);
                return;
            case ReplayFile.PROJECTILE_REMOVE:
                Integer removed = projectiles.remove(action.id);
                if (removed != null) renderer.destroy(viewer, removed);
                return;
            default:
        }
    }

    private void spawn(final Fake fake) {
        ReplayFile.Participant participant = fake.participant;
        renderer.spawnPlayer(viewer, fake.entityId, fake.fakeUuid, participant.name, participant.textureValue,
                participant.textureSignature, fake.x, fake.y, fake.z, fake.yaw, fake.pitch);
        fake.spawned = true;
        for (int slot = 0; slot < ReplayFile.SLOTS; slot++) {
            if (fake.equipment[slot] != null) renderer.equip(viewer, fake.entityId, slot, fake.equipment[slot]);
        }
        if (fake.sneaking) renderer.sneak(viewer, fake.entityId, true);
        final UUID uuid = fake.fakeUuid;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (viewer.isOnline() && fake.spawned && fake.fakeUuid.equals(uuid)) renderer.removeProfile(viewer, uuid);
        }, 40L);
    }

    private ItemStack item(String base64) {
        if (base64 == null || base64.isEmpty()) return null;
        ItemStack cached = itemCache.get(base64);
        if (cached == null && !itemCache.containsKey(base64)) {
            try {
                cached = ItemSerializer.itemFromBase64(base64);
            } catch (Exception e) {
                cached = null;
            }
            itemCache.put(base64, cached);
        }
        return cached;
    }

    public void seek(int target) {
        target = Math.max(0, Math.min(replay.lengthTicks, target));
        destroyProjectiles();
        if (target < tick) {
            destroyAll();
            restoreBlocks();
            for (Fake reset : fakes.values()) {
                reset.hasPosition = false;
                reset.eliminated = false;
                reset.sneaking = false;
                java.util.Arrays.fill(reset.equipment, null);
            }
            tick = 0;
        }
        while (tick < target) {
            applyTick(false);
        }
        PlatformAdapter adapter = PlatformAccess.get();
        for (Map.Entry<Long, String> entry : pendingBlocks.entrySet()) {
            Location location = changedBlocks.get(entry.getKey());
            if (location != null) adapter.sendBlockChange(viewer, location, entry.getValue());
        }
        pendingBlocks.clear();
        for (Fake fake : fakes.values()) {
            if (!fake.isVisible()) continue;
            if (!fake.spawned) {
                spawn(fake);
            } else {
                renderer.move(viewer, fake.entityId, fake.x, fake.y, fake.z, fake.yaw, fake.pitch);
                renderer.sneak(viewer, fake.entityId, fake.sneaking);
                for (int slot = 0; slot < ReplayFile.SLOTS; slot++) {
                    renderer.equip(viewer, fake.entityId, slot, fake.equipment[slot]);
                }
            }
        }
        accumulator = 0;
        if (tick < replay.lengthTicks) endAnnounced = false;
    }

    private void destroyProjectiles() {
        if (projectiles.isEmpty()) return;
        int[] ids = new int[projectiles.size()];
        int i = 0;
        for (Integer id : projectiles.values()) ids[i++] = id;
        renderer.destroy(viewer, ids);
        projectiles.clear();
    }

    public void handleHotbar(int slot) {
        switch (slot) {
            case SLOT_PLAYERS:
                new de.theredend2000.duels.menu.player.ReplayPlayersMenu(viewer, plugin, this).open();
                break;
            case SLOT_BACK:
                seek(tick - SKIP_TICKS);
                Materials.play(viewer, "UI_BUTTON_CLICK", 0.5f, 0.8f);
                break;
            case SLOT_PAUSE:
                if (paused && tick >= replay.lengthTicks) seek(0);
                paused = !paused;
                updateItems();
                Materials.play(viewer, "UI_BUTTON_CLICK", 0.5f, 1f);
                break;
            case SLOT_FORWARD:
                seek(tick + SKIP_TICKS);
                Materials.play(viewer, "UI_BUTTON_CLICK", 0.5f, 1.2f);
                break;
            case SLOT_SPEED:
                speedIndex = (speedIndex + 1) % SPEEDS.length;
                updateItems();
                Materials.play(viewer, "UI_BUTTON_CLICK", 0.5f, 1.5f);
                break;
            case SLOT_LEAVE:
                manager.stop(viewer, false);
                break;
            default:
        }
    }

    public void teleportTo(Fake fake) {
        if (!fake.isVisible()) return;
        Location location = new Location(world, fake.x, fake.y + 2, fake.z, fake.yaw, 30f);
        viewer.teleport(location);
    }

    private void updateItems() {
        viewer.getInventory().clear();
        viewer.getInventory().setItem(SLOT_PLAYERS, control(XMaterial.COMPASS, "players"));
        viewer.getInventory().setItem(SLOT_BACK, control(XMaterial.RED_DYE, "back"));
        viewer.getInventory().setItem(SLOT_PAUSE, paused ? control(XMaterial.LIME_DYE, "play") : control(XMaterial.GRAY_DYE, "pause"));
        viewer.getInventory().setItem(SLOT_FORWARD, control(XMaterial.LIME_DYE, "forward"));
        ItemStack speed = new ItemBuilder(XMaterial.CLOCK)
                .name(msg().plain("replay.items.speed.name", "%speed%", speedText()))
                .lore(msg().getList("replay.items.speed.lore", "%speed%", speedText()))
                .amount(Math.max(1, (int) SPEEDS[speedIndex]))
                .hideFlags().build();
        viewer.getInventory().setItem(SLOT_SPEED, speed);
        viewer.getInventory().setItem(SLOT_LEAVE, control(XMaterial.RED_BED, "leave"));
        viewer.updateInventory();
    }

    private ItemStack control(XMaterial material, String key) {
        return new ItemBuilder(material)
                .name(msg().plain("replay.items." + key + ".name"))
                .lore(msg().getList("replay.items." + key + ".lore"))
                .hideFlags().build();
    }
}
