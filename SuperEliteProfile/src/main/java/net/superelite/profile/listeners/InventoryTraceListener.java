package net.superelite.profile.listeners;

import net.superelite.profile.SuperEliteProfile;
import net.superelite.profile.utils.InventoryTrace;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.server.PluginEnableEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.RegisteredListener;
import org.bukkit.scheduler.BukkitTask;

import java.lang.reflect.Method;
import java.util.Collection;

/**
 * Solo observa. No cancela ni modifica inventarios.
 * LOWEST y MONITOR permiten ver si otro plugin cancela el clic entre medias.
 */
public final class InventoryTraceListener implements Listener {

    private final SuperEliteProfile plugin;
    private boolean listenersDumped;
    private boolean clickWasCancelled;
    private EventPriority clickSeenAt;

    public InventoryTraceListener(SuperEliteProfile plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = false)
    public void onOpenLowest(InventoryOpenEvent event) {
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        InventoryTrace.event(plugin, player, "ABRIR-origen",
                InventoryTrace.viewDetail(event.getView(), event.isCancelled())
                        + " | llamada=" + InventoryTrace.callerStack());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = false)
    public void onOpenMonitor(InventoryOpenEvent event) {
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        InventoryTrace.event(plugin, player, "ABRIR-final",
                InventoryTrace.viewDetail(event.getView(), event.isCancelled()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = false)
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        InventoryTrace.event(plugin, player, "CERRAR-origen",
                InventoryTrace.viewDetail(event.getView(), false)
                        + " | llamada=" + InventoryTrace.callerStack());
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = false)
    public void onClickLowest(InventoryClickEvent event) {
        clickWasCancelled = false;
        clickSeenAt = null;
        observeClick(event, EventPriority.LOWEST);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = false)
    public void onClickLow(InventoryClickEvent event) {
        observeClick(event, EventPriority.LOW);
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = false)
    public void onClickNormal(InventoryClickEvent event) {
        observeClick(event, EventPriority.NORMAL);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = false)
    public void onClickHigh(InventoryClickEvent event) {
        observeClick(event, EventPriority.HIGH);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onClickHighest(InventoryClickEvent event) {
        observeClick(event, EventPriority.HIGHEST);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = false)
    public void onClickMonitor(InventoryClickEvent event) {
        observeClick(event, EventPriority.MONITOR);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        String kind = event.isCancelled() ? "CLIC-final-CANCELADO" : "CLIC-final-aceptado";
        InventoryTrace.event(plugin, player, kind, InventoryTrace.clickDetail(event));
    }

    private void observeClick(InventoryClickEvent event, EventPriority priority) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        boolean now = event.isCancelled();
        if (priority == EventPriority.LOWEST) {
            InventoryTrace.event(plugin, player, "CLIC-inicio",
                    InventoryTrace.clickDetail(event) + " cancel=" + now);
        }
        if (!clickWasCancelled && now) {
            InventoryTrace.event(plugin, player, "CLIC-CANCELADO-EN",
                    priority.name()
                            + " (al entrar aqui ya estaba cancelado; lo hizo un listener de "
                            + (clickSeenAt == null ? "LOWEST" : clickSeenAt.name())
                            + " o de " + priority.name() + " registrado antes que SuperEliteProfile)"
                            + " plugins=" + pluginsAt(clickSeenAt, priority));
        }
        clickWasCancelled = now;
        clickSeenAt = priority;
    }

    private String pluginsAt(EventPriority previous, EventPriority current) {
        StringBuilder builder = new StringBuilder();
        for (RegisteredListener registered : InventoryClickEvent.getHandlerList().getRegisteredListeners()) {
            EventPriority priority = registered.getPriority();
            if (priority != previous && priority != current) {
                continue;
            }
            if (builder.length() > 0) {
                builder.append(", ");
            }
            builder.append(registered.getPlugin().getName()).append('@').append(priority.name());
        }
        return builder.length() == 0 ? "(ninguno)" : builder.toString();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = false)
    public void onDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        InventoryTrace.event(plugin, player, event.isCancelled() ? "ARRASTRE-CANCELADO" : "ARRASTRE",
                InventoryTrace.dragDetail(event));
    }

    @EventHandler
    public void onPluginEnable(PluginEnableEvent event) {
        plugin.getServer().getScheduler().runTaskLater(plugin, this::dumpInventoryListenersOnce, 40L);
    }

    public void dumpWhenReady() {
        dumpInventoryListenersOnce();
    }

    private void dumpInventoryListenersOnce() {
        if (listenersDumped || !InventoryTrace.enabled(plugin)) {
            return;
        }
        listenersDumped = true;
        StringBuilder line = new StringBuilder("[INV-TRACE] listeners InventoryClickEvent:");
        for (org.bukkit.plugin.RegisteredListener registered
                : InventoryClickEvent.getHandlerList().getRegisteredListeners()) {
            line.append(" | ")
                    .append(registered.getPlugin().getName())
                    .append('@')
                    .append(registered.getPriority());
        }
        plugin.getLogger().info(line.toString());
        plugin.getLogger().info("[INV-TRACE] SuperEliteProfile no llama a Player.openInventory. "
                + "Solo puede cerrar inventario en stopMmoMenuOpening, o pedir /mmoprofiles open una vez.");
        dumpRepeatingTasks();
    }

    private void dumpRepeatingTasks() {
        try {
            Method pending = Bukkit.getScheduler().getClass().getMethod("getPendingTasks");
            Object result = pending.invoke(Bukkit.getScheduler());
            if (!(result instanceof Collection<?> tasks)) {
                plugin.getLogger().info("[INV-TRACE] tareas: getPendingTasks no es una lista");
                return;
            }
            int shown = 0;
            for (Object task : tasks) {
                if (!(task instanceof BukkitTask bukkitTask)) {
                    continue;
                }
                long period = readPeriod(task);
                if (period < 0) {
                    continue;
                }
                Plugin owner = bukkitTask.getOwner();
                String ownerName = owner == null ? "?" : owner.getName();
                plugin.getLogger().info("[INV-TRACE] tarea-repetida id=" + bukkitTask.getTaskId()
                        + " cada=" + period + "t plugin=" + ownerName
                        + " clase=" + task.getClass().getName());
                shown++;
                if (shown >= 80) {
                    plugin.getLogger().info("[INV-TRACE] tareas-repetidas: corte a 80");
                    break;
                }
            }
            if (shown == 0) {
                plugin.getLogger().info("[INV-TRACE] ninguna tarea repetida visible en el scheduler");
            }
        } catch (Throwable throwable) {
            plugin.getLogger().info("[INV-TRACE] no se pudieron listar tareas: " + throwable.getMessage());
        }
    }

    private static long readPeriod(Object task) {
        try {
            Method period = task.getClass().getMethod("getPeriod");
            Object value = period.invoke(task);
            if (value instanceof Number number) {
                return number.longValue();
            }
        } catch (Throwable ignored) {
        }
        return -1L;
    }
}
