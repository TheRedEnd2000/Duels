package de.theredend2000.duels.hooks;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.RegisteredServiceProvider;

final class VaultHook {
    private final Economy economy;

    private VaultHook(Economy economy) {
        this.economy = economy;
    }

    static VaultHook create() {
        RegisteredServiceProvider<Economy> provider = Bukkit.getServicesManager().getRegistration(Economy.class);
        if (provider == null || provider.getProvider() == null) return null;
        return new VaultHook(provider.getProvider());
    }

    boolean has(OfflinePlayer player, double amount) {
        return economy.has(player, amount);
    }

    boolean withdraw(OfflinePlayer player, double amount) {
        return economy.withdrawPlayer(player, amount).transactionSuccess();
    }

    void deposit(OfflinePlayer player, double amount) {
        economy.depositPlayer(player, amount);
    }

    double balance(OfflinePlayer player) {
        return economy.getBalance(player);
    }

    String format(double amount) {
        return economy.format(amount);
    }

    String name() {
        return economy.getName();
    }
}
