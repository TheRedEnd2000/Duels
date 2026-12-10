package de.theredend2000.duels.player;

import de.theredend2000.duels.platform.PlatformAccess;
import de.theredend2000.duels.platform.PlatformAdapter;
import de.theredend2000.duels.util.ItemSerializer;
import de.theredend2000.duels.util.LazyLocation;
import de.theredend2000.duels.util.Materials;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.List;

public class PlayerState {
    private ItemStack[] storage;
    private ItemStack[] armor;
    private ItemStack offHand;
    private double health;
    private double maxHealth;
    private int food;
    private float saturation;
    private float exp;
    private int level;
    private GameMode gameMode;
    private boolean allowFlight;
    private boolean flying;
    private int fireTicks;
    private final List<String> effects = new ArrayList<>();
    private LazyLocation location;

    private PlayerState() {
    }

    public static PlayerState capture(Player player) {
        PlatformAdapter adapter = PlatformAccess.get();
        PlayerInventory inventory = player.getInventory();
        PlayerState state = new PlayerState();
        state.storage = copy(adapter.getStorageContents(inventory));
        state.armor = copy(inventory.getArmorContents());
        ItemStack off = adapter.getOffHand(inventory);
        state.offHand = Materials.isAir(off) ? null : off.clone();
        state.maxHealth = adapter.getMaxHealth(player);
        state.health = player.getHealth();
        state.food = player.getFoodLevel();
        state.saturation = player.getSaturation();
        state.exp = player.getExp();
        state.level = player.getLevel();
        state.gameMode = player.getGameMode();
        state.allowFlight = player.getAllowFlight();
        state.flying = player.isFlying();
        state.fireTicks = player.getFireTicks();
        for (PotionEffect effect : player.getActivePotionEffects()) {
            state.effects.add(effect.getType().getName() + ":" + effect.getAmplifier() + ":" + effect.getDuration());
        }
        state.location = LazyLocation.of(player.getLocation());
        return state;
    }

    private static ItemStack[] copy(ItemStack[] items) {
        ItemStack[] result = new ItemStack[items.length];
        for (int i = 0; i < items.length; i++) {
            result[i] = items[i] == null ? null : items[i].clone();
        }
        return result;
    }

    public void restore(Player player, Location teleportTarget) {
        PlatformAdapter adapter = PlatformAccess.get();
        PlayerInventory inventory = player.getInventory();
        clear(player);
        inventory.setArmorContents(armor);
        adapter.setStorageContents(inventory, storage);
        adapter.setOffHand(inventory, offHand);
        adapter.setMaxHealth(player, maxHealth <= 0 ? 20 : maxHealth);
        player.setHealth(Math.max(0.5D, Math.min(health, adapter.getMaxHealth(player))));
        player.setFoodLevel(food);
        player.setSaturation(saturation);
        player.setExp(exp);
        player.setLevel(level);
        player.setGameMode(gameMode == null ? GameMode.SURVIVAL : gameMode);
        player.setAllowFlight(allowFlight || gameMode == GameMode.CREATIVE || gameMode == GameMode.SPECTATOR);
        player.setFlying(flying && player.getAllowFlight());
        player.setFireTicks(fireTicks);
        for (String raw : effects) {
            String[] parts = raw.split(":");
            PotionEffectType type = Materials.potion(parts[0]);
            if (type == null || parts.length < 3) continue;
            try {
                player.addPotionEffect(new PotionEffect(type, Integer.parseInt(parts[2]), Integer.parseInt(parts[1])), true);
            } catch (NumberFormatException ignored) {
            }
        }
        player.updateInventory();
        Location target = teleportTarget != null ? teleportTarget : (location == null ? null : location.toLocation());
        if (target != null) {
            player.teleport(target);
        }
    }

    public static void clear(Player player) {
        PlatformAdapter adapter = PlatformAccess.get();
        player.getInventory().clear();
        player.getInventory().setArmorContents(new ItemStack[4]);
        adapter.setOffHand(player.getInventory(), null);
        player.setItemOnCursor(null);
        for (PotionEffect effect : player.getActivePotionEffects()) {
            player.removePotionEffect(effect.getType());
        }
        adapter.setAttackSpeed(player, 0);
        player.setMaximumNoDamageTicks(20);
        player.setFireTicks(0);
        player.setFallDistance(0);
        player.setExp(0);
        player.setLevel(0);
        player.setFoodLevel(20);
        player.setSaturation(20);
        player.setHealth(Math.min(20D, adapter.getMaxHealth(player)));
    }

    public LazyLocation getLocation() {
        return location;
    }

    public void write(YamlConfiguration yaml) {
        yaml.set("storage", ItemSerializer.toBase64(storage));
        yaml.set("armor", ItemSerializer.toBase64(armor));
        yaml.set("offhand", offHand == null ? null : ItemSerializer.itemToBase64(offHand));
        yaml.set("health", health);
        yaml.set("max-health", maxHealth);
        yaml.set("food", food);
        yaml.set("saturation", saturation);
        yaml.set("exp", exp);
        yaml.set("level", level);
        yaml.set("gamemode", gameMode == null ? "SURVIVAL" : gameMode.name());
        yaml.set("allow-flight", allowFlight);
        yaml.set("flying", flying);
        yaml.set("fire-ticks", fireTicks);
        yaml.set("effects", effects);
        yaml.set("location", location == null ? null : location.serialize());
    }

    public static PlayerState read(YamlConfiguration yaml) {
        PlayerState state = new PlayerState();
        state.storage = ItemSerializer.resize(ItemSerializer.fromBase64(yaml.getString("storage")), 36);
        state.armor = ItemSerializer.resize(ItemSerializer.fromBase64(yaml.getString("armor")), 4);
        String off = yaml.getString("offhand");
        state.offHand = off == null ? null : ItemSerializer.itemFromBase64(off);
        state.health = yaml.getDouble("health", 20);
        state.maxHealth = yaml.getDouble("max-health", 20);
        state.food = yaml.getInt("food", 20);
        state.saturation = (float) yaml.getDouble("saturation", 5);
        state.exp = (float) yaml.getDouble("exp", 0);
        state.level = yaml.getInt("level", 0);
        try {
            state.gameMode = GameMode.valueOf(yaml.getString("gamemode", "SURVIVAL"));
        } catch (IllegalArgumentException e) {
            state.gameMode = GameMode.SURVIVAL;
        }
        state.allowFlight = yaml.getBoolean("allow-flight");
        state.flying = yaml.getBoolean("flying");
        state.fireTicks = yaml.getInt("fire-ticks");
        state.effects.addAll(yaml.getStringList("effects"));
        state.location = LazyLocation.parse(yaml.getString("location"));
        return state;
    }
}
