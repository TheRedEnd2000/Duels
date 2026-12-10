package de.theredend2000.duels.util;

import de.theredend2000.duels.Main;
import org.bukkit.Bukkit;
import org.bukkit.scheduler.BukkitTask;

import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

public final class Tasks {
    private Tasks() {
    }

    public static void sync(Runnable runnable) {
        Main plugin = Main.getInstance();
        if (plugin == null || !plugin.isEnabled()) return;
        if (Bukkit.isPrimaryThread()) {
            runnable.run();
        } else {
            Bukkit.getScheduler().runTask(plugin, runnable);
        }
    }

    public static BukkitTask later(long ticks, Runnable runnable) {
        return Bukkit.getScheduler().runTaskLater(Main.getInstance(), runnable, ticks);
    }

    public static BukkitTask timer(long delay, long period, Runnable runnable) {
        return Bukkit.getScheduler().runTaskTimer(Main.getInstance(), runnable, delay, period);
    }

    public static void async(Runnable runnable) {
        Bukkit.getScheduler().runTaskAsynchronously(Main.getInstance(), runnable);
    }

    public static <T> void then(CompletableFuture<T> future, Consumer<T> consumer) {
        future.whenComplete((value, error) -> {
            if (error == null) {
                sync(() -> consumer.accept(value));
            }
        });
    }
}
