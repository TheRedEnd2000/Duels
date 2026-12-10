package de.theredend2000.duels.arena;

import de.theredend2000.duels.arena.regen.BlockTracker;
import de.theredend2000.duels.kit.Kit;
import de.theredend2000.duels.match.Match;
import de.theredend2000.duels.util.LazyLocation;
import org.bukkit.Location;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class Arena {
    private static String nameColor = "&a";

    private final String name;
    private String icon = "GRASS_BLOCK";
    private boolean enabled = true;

    private LazyLocation spawnA;
    private LazyLocation spawnB;
    private LazyLocation spectatorSpawn;
    private LazyLocation lobby;
    private LazyLocation pos1;
    private LazyLocation pos2;

    private final List<String> kits = new ArrayList<>();

    private ArenaState state = ArenaState.FREE;
    private Match match;
    private BlockTracker tracker;

    public Arena(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }

    public String getDisplayName() {
        return nameColor + name;
    }

    public static void setNameColor(String color) {
        nameColor = color == null ? "" : color;
    }

    public String getIcon() {
        return icon;
    }

    public void setIcon(String icon) {
        this.icon = icon;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public LazyLocation getSpawnA() {
        return spawnA;
    }

    public void setSpawnA(LazyLocation spawnA) {
        this.spawnA = spawnA;
    }

    public LazyLocation getSpawnB() {
        return spawnB;
    }

    public void setSpawnB(LazyLocation spawnB) {
        this.spawnB = spawnB;
    }

    public LazyLocation getSpectatorSpawn() {
        return spectatorSpawn;
    }

    public void setSpectatorSpawn(LazyLocation spectatorSpawn) {
        this.spectatorSpawn = spectatorSpawn;
    }

    public LazyLocation getLobby() {
        return lobby;
    }

    public void setLobby(LazyLocation lobby) {
        this.lobby = lobby;
    }

    public LazyLocation getPos1() {
        return pos1;
    }

    public void setPos1(LazyLocation pos1) {
        this.pos1 = pos1;
    }

    public LazyLocation getPos2() {
        return pos2;
    }

    public void setPos2(LazyLocation pos2) {
        this.pos2 = pos2;
    }

    public List<String> getKits() {
        return kits;
    }

    public Cuboid getRegion() {
        return Cuboid.of(pos1, pos2);
    }

    public boolean hasRegion() {
        Cuboid region = getRegion();
        return region != null && (spawnA == null || region.getWorld().equals(spawnA.getWorld()));
    }

    public Location getSpectatorLocation() {
        if (spectatorSpawn != null && spectatorSpawn.toLocation() != null) {
            return spectatorSpawn.toLocation();
        }
        Location a = spawnA == null ? null : spawnA.toLocation();
        Location b = spawnB == null ? null : spawnB.toLocation();
        if (a == null) return b;
        if (b == null) return a;
        Location middle = a.clone().add(b).multiply(0.5D);
        middle.setY(Math.max(a.getY(), b.getY()) + 4);
        middle.setWorld(a.getWorld());
        return middle;
    }

    public List<String> getMissingSetup() {
        List<String> missing = new ArrayList<>();
        if (spawnA == null) missing.add("arena.setup.spawn-a");
        if (spawnB == null) missing.add("arena.setup.spawn-b");
        if (!hasRegion()) missing.add("arena.setup.region");
        if (spawnA != null && spawnA.toLocation() == null) missing.add("arena.setup.world-not-loaded");
        return missing;
    }

    public boolean isReady() {
        return enabled && getMissingSetup().isEmpty();
    }

    public boolean isAvailable() {
        return isReady() && state == ArenaState.FREE;
    }

    public boolean allowsKit(Kit kit) {
        if (kit == null) return true;
        if (!kits.isEmpty() && !kits.contains(kit.getName().toLowerCase(Locale.ROOT))) return false;
        return kit.allowsArena(this);
    }

    public double getVoidY() {
        Cuboid region = getRegion();
        if (region != null) return region.getMinY() - 1;
        double lowest = Math.min(spawnA == null ? 0 : spawnA.getY(), spawnB == null ? 0 : spawnB.getY());
        return lowest - 30;
    }

    public ArenaState getState() {
        if (!isReady() && state == ArenaState.FREE) return ArenaState.DISABLED;
        return state;
    }

    public void setState(ArenaState state) {
        this.state = state;
    }

    public Match getMatch() {
        return match;
    }

    public void setMatch(Match match) {
        this.match = match;
    }

    public BlockTracker getTracker() {
        return tracker;
    }

    public void setTracker(BlockTracker tracker) {
        this.tracker = tracker;
    }
}
