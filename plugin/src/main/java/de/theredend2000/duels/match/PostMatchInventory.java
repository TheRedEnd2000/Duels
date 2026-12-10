package de.theredend2000.duels.match;

import de.theredend2000.duels.platform.PlatformAccess;
import de.theredend2000.duels.platform.PlatformAdapter;
import de.theredend2000.duels.util.Materials;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class PostMatchInventory {
    private final UUID uuid;
    private final String name;
    private final ItemStack[] storage;
    private final ItemStack[] armor;
    private final ItemStack offHand;
    private final double health;
    private final double maxHealth;
    private final int food;
    private final List<String> effects = new ArrayList<>();
    private final int hits;
    private final int longestCombo;
    private final double damageDealt;
    private final boolean dead;
    private final long createdAt = System.currentTimeMillis();

    public PostMatchInventory(Player player, MatchStats stats, boolean dead) {
        PlatformAdapter adapter = PlatformAccess.get();
        this.uuid = player.getUniqueId();
        this.name = player.getName();
        this.storage = copy(adapter.getStorageContents(player.getInventory()));
        this.armor = copy(player.getInventory().getArmorContents());
        ItemStack off = adapter.getOffHand(player.getInventory());
        this.offHand = Materials.isAir(off) ? null : off.clone();
        this.health = dead ? 0 : player.getHealth();
        this.maxHealth = adapter.getMaxHealth(player);
        this.food = player.getFoodLevel();
        for (PotionEffect effect : player.getActivePotionEffects()) {
            if (effect.getDuration() > 20 * 60 * 60) {
                effects.add(de.theredend2000.duels.util.Effects.displayName(effect.getType()) + " " + (effect.getAmplifier() + 1));
            } else {
                effects.add(de.theredend2000.duels.util.Effects.displayName(effect.getType()) + " " + (effect.getAmplifier() + 1) + " (" + (effect.getDuration() / 20) + "s)");
            }
        }
        this.hits = stats == null ? 0 : stats.getHits();
        this.longestCombo = stats == null ? 0 : stats.getLongestCombo();
        this.damageDealt = stats == null ? 0 : stats.getDamageDealt();
        this.dead = dead;
    }

    private static ItemStack[] copy(ItemStack[] items) {
        ItemStack[] result = new ItemStack[items.length];
        for (int i = 0; i < items.length; i++) {
            result[i] = items[i] == null ? null : items[i].clone();
        }
        return result;
    }

    public int countItems(String... typeNames) {
        int count = 0;
        for (ItemStack item : storage) {
            if (Materials.isNamed(item, typeNames)) count += item.getAmount();
        }
        return count;
    }

    public UUID getUuid() {
        return uuid;
    }

    public String getName() {
        return name;
    }

    public ItemStack[] getStorage() {
        return storage;
    }

    public ItemStack[] getArmor() {
        return armor;
    }

    public ItemStack getOffHand() {
        return offHand;
    }

    public double getHealth() {
        return health;
    }

    public double getMaxHealth() {
        return maxHealth;
    }

    public int getFood() {
        return food;
    }

    public List<String> getEffects() {
        return effects;
    }

    public int getHits() {
        return hits;
    }

    public int getLongestCombo() {
        return longestCombo;
    }

    public double getDamageDealt() {
        return damageDealt;
    }

    public boolean isDead() {
        return dead;
    }

    public long getCreatedAt() {
        return createdAt;
    }
}
