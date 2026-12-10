package de.theredend2000.duels.hooks;

import de.theredend2000.duels.Main;
import de.theredend2000.duels.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;

public class EconomyHook {
    private final Main plugin;
    private VaultHook vault;

    public EconomyHook(Main plugin) {
        this.plugin = plugin;
    }

    public void hook() {
        if (Bukkit.getPluginManager().getPlugin("Vault") == null) {
            plugin.getLogger().info("Vault not found - bets and money rewards are disabled.");
            return;
        }
        try {
            vault = VaultHook.create();
        } catch (Throwable t) {
            vault = null;
        }
        if (vault == null) {
            plugin.getLogger().warning("Vault is installed but no economy plugin registered - bets are disabled.");
        } else {
            plugin.getLogger().info("Hooked into economy " + vault.name() + " via Vault.");
        }
    }

    public boolean isEnabled() {
        return vault != null;
    }

    public boolean isBettingEnabled() {
        return isEnabled() && plugin.getConfig().getBoolean("bets.enabled", true);
    }

    public boolean has(OfflinePlayer player, double amount) {
        return amount <= 0 || (vault != null && vault.has(player, amount));
    }

    public boolean withdraw(OfflinePlayer player, double amount) {
        return amount <= 0 || (vault != null && vault.withdraw(player, amount));
    }

    public void deposit(OfflinePlayer player, double amount) {
        if (vault != null && amount > 0) vault.deposit(player, amount);
    }

    public double balance(OfflinePlayer player) {
        return vault == null ? 0 : vault.balance(player);
    }

    public String format(double amount) {
        if (vault != null) {
            try {
                return vault.format(amount);
            } catch (Throwable ignored) {
            }
        }
        return Text.decimal(amount);
    }
}
