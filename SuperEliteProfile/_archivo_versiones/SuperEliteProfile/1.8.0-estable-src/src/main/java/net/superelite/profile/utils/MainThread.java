package net.superelite.profile.utils;

import net.superelite.profile.SuperEliteProfile;
import org.bukkit.Bukkit;
import org.bukkit.event.Event;

import java.util.function.Consumer;

public final class MainThread {

    private MainThread() {
    }

    public static void run(SuperEliteProfile plugin, Runnable action) {
        if (Bukkit.isPrimaryThread()) {
            action.run();
        } else {
            Bukkit.getScheduler().runTask(plugin, action);
        }
    }

    public static void runLater(SuperEliteProfile plugin, long delayTicks, Runnable action) {
        Bukkit.getScheduler().runTaskLater(plugin, action, delayTicks);
    }

    public static void runAsync(SuperEliteProfile plugin, Runnable action) {
        Bukkit.getScheduler().runTaskAsynchronously(plugin, action);
    }

    public static <T extends Event> void onEvent(SuperEliteProfile plugin, T event, Consumer<T> consumer) {
        if (event.isAsynchronous()) {
            Bukkit.getScheduler().runTask(plugin, () -> consumer.accept(event));
        } else {
            consumer.accept(event);
        }
    }
}