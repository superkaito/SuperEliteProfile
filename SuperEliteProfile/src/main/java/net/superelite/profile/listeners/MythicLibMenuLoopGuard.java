package net.superelite.profile.listeners;

import net.superelite.profile.SuperEliteProfile;
import net.superelite.profile.models.PlayerSession;
import net.superelite.profile.state.SessionState;
import net.superelite.profile.utils.InventoryTitles;
import org.bukkit.Bukkit;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * MythicLib Navigator.onClose se dispara al abrir el menu (abrir cierra el anterior)
 * y vuelve a programar openLast. Eso alterna las dos pantallas y anula los clics.
 * Se cancela esa tarea recien creada y se saca al jugador del Navigator.
 * Si el jugador cierra el menu sin elegir perfil, se vuelve a abrir una vez.
 */
public final class MythicLibMenuLoopGuard implements Listener {

    private static final long FRESH_TASK_NS = 750_000_000L;
    private static final long MANUAL_REOPEN_DELAY_TICKS = 3L;

    private final SuperEliteProfile plugin;
    private final Map<UUID, Integer> manualReopenTask = new ConcurrentHashMap<>();
    private boolean reported;

    public MythicLibMenuLoopGuard(SuperEliteProfile plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = false)
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player player) || !relevant(player, holder(event.getInventory().getHolder()))) {
            return;
        }
        stopReopen(player);
        if (!stillChoosing(player)) {
            cancelManualReopen(player);
            return;
        }
        if (closedProfileMenu(event)) {
            queueManualReopen(player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = false)
    public void onOpen(InventoryOpenEvent event) {
        if (!(event.getPlayer() instanceof Player player) || !relevant(player, holder(event.getView().getTopInventory().getHolder()))) {
            return;
        }
        stopReopen(player);
        if (openedProfileMenu(event)) {
            cancelManualReopen(player);
        }
    }

    private boolean stillChoosing(Player player) {
        PlayerSession session = plugin.getSessionManager().getSession(player);
        return session.getState() == SessionState.SELECTING_PROFILE
                && !session.isSelectionAbandoned()
                && session.getSelectedProfileId() == null;
    }

    private void queueManualReopen(Player player) {
        UUID id = player.getUniqueId();
        if (manualReopenTask.containsKey(id)) {
            return;
        }
        int taskId = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            manualReopenTask.remove(id);
            if (!player.isOnline() || !stillChoosing(player)) {
                return;
            }
            plugin.getMmoProfilesIntegration().reopenMenuAfterManualClose(player);
        }, MANUAL_REOPEN_DELAY_TICKS).getTaskId();
        manualReopenTask.put(id, taskId);
    }

    private void cancelManualReopen(Player player) {
        Integer taskId = manualReopenTask.remove(player.getUniqueId());
        if (taskId != null) {
            Bukkit.getScheduler().cancelTask(taskId);
        }
    }

    private boolean closedProfileMenu(InventoryCloseEvent event) {
        InventoryType type = event.getInventory().getType();
        if (type == InventoryType.CRAFTING || type == InventoryType.PLAYER) {
            return false;
        }
        String holderName = holder(event.getInventory().getHolder());
        if (holderName.contains("mmoprofiles") || holderName.contains("profilelist")) {
            return true;
        }
        String title = InventoryTitles.plain(event.getView());
        return plugin.getPluginConfig().isProfileInventoryTitle(title)
                || plugin.getPluginConfig().isLikelyMenuInventoryTitle(title);
    }

    private boolean openedProfileMenu(InventoryOpenEvent event) {
        InventoryType type = event.getView().getTopInventory().getType();
        if (type == InventoryType.CRAFTING || type == InventoryType.PLAYER) {
            return false;
        }
        String holderName = holder(event.getView().getTopInventory().getHolder());
        if (holderName.contains("mmoprofiles") || holderName.contains("profilelist")) {
            return true;
        }
        String title = InventoryTitles.plain(event.getView());
        return plugin.getPluginConfig().isProfileInventoryTitle(title)
                || plugin.getPluginConfig().isLikelyMenuInventoryTitle(title);
    }

    private boolean relevant(Player player, String holder) {
        if (holder.contains("mmoprofiles") || holder.contains("mythiclib")) {
            return true;
        }
        PlayerSession session = plugin.getSessionManager().getSession(player);
        return session.isInProfileSelectionPhase() || session.isMenuDetected();
    }

    private void stopReopen(Player player) {
        int cancelled = cancelFreshReopenTasks();
        boolean detached = detachNavigator(player);
        if ((cancelled > 0 || detached) && !reported) {
            reported = true;
            plugin.getLogger().info("[SuperEliteProfile] MythicLib ya no reabre el menu de "
                    + player.getName() + " (tareas=" + cancelled + ", navigator=" + detached + ")");
        }
    }

    private int cancelFreshReopenTasks() {
        int cancelled = 0;
        Object running = currentTask();
        long now = System.nanoTime();
        try {
            Method pending = Bukkit.getScheduler().getClass().getMethod("getPendingTasks");
            Object result = pending.invoke(Bukkit.getScheduler());
            if (!(result instanceof Collection<?> tasks)) {
                return 0;
            }
            for (Object task : tasks) {
                if (task == running || !(task instanceof BukkitTask bukkitTask) || !bukkitTask.isSync()) {
                    continue;
                }
                Plugin owner = bukkitTask.getOwner();
                if (owner == null || owner.getName().equals(plugin.getName())) {
                    continue;
                }
                String ownerName = owner.getName().toLowerCase();
                if (!ownerName.contains("mythic") && !ownerName.contains("mmoprofile")
                        && !ownerName.contains("phoenix")) {
                    continue;
                }
                long age = now - createdAt(task);
                if (age < 0 || age > FRESH_TASK_NS) {
                    continue;
                }
                bukkitTask.cancel();
                cancelled++;
            }
        } catch (Throwable ignored) {
        }
        return cancelled;
    }

    private Object currentTask() {
        try {
            Field field = Bukkit.getScheduler().getClass().getDeclaredField("currentTask");
            field.setAccessible(true);
            return field.get(Bukkit.getScheduler());
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static long createdAt(Object task) {
        try {
            Field field = task.getClass().getDeclaredField("createdAt");
            field.setAccessible(true);
            Object value = field.get(task);
            if (value instanceof Number number) {
                return number.longValue();
            }
        } catch (Throwable ignored) {
        }
        return 0L;
    }

    private boolean detachNavigator(Player player) {
        Plugin mythic = Bukkit.getPluginManager().getPlugin("MythicLib");
        if (mythic == null) {
            for (Plugin candidate : Bukkit.getPluginManager().getPlugins()) {
                if (candidate.getName().toLowerCase().contains("mythiclib")) {
                    mythic = candidate;
                    break;
                }
            }
        }
        if (mythic == null) {
            return false;
        }
        try {
            Class<?> navigatorClass = Class.forName(
                    "io.lumine.mythiclib.gui.Navigator", true, mythic.getClass().getClassLoader());
            boolean removed = false;
            for (Field field : navigatorClass.getDeclaredFields()) {
                if (!Modifier.isStatic(field.getModifiers()) || !Map.class.isAssignableFrom(field.getType())) {
                    continue;
                }
                field.setAccessible(true);
                Object raw = field.get(null);
                if (!(raw instanceof Map<?, ?> map)) {
                    continue;
                }
                if (map.remove(player.getUniqueId()) != null || map.remove(player) != null) {
                    removed = true;
                }
            }
            Object navigator = findByGetter(navigatorClass, player);
            if (navigator != null) {
                muteCloseHandler(navigator);
                removed = true;
            }
            return removed;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static Object findByGetter(Class<?> navigatorClass, Player player) {
        for (Method method : navigatorClass.getMethods()) {
            if (!Modifier.isStatic(method.getModifiers()) || method.getParameterCount() != 1) {
                continue;
            }
            Class<?> param = method.getParameterTypes()[0];
            if (!param.isAssignableFrom(Player.class) && !param.isAssignableFrom(HumanEntity.class)) {
                continue;
            }
            if (method.getReturnType() != navigatorClass) {
                continue;
            }
            try {
                Object value = method.invoke(null, player);
                if (value != null) {
                    return value;
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private static void muteCloseHandler(Object navigator) {
        Class<?> type = navigator.getClass();
        while (type != null && type != Object.class) {
            for (Field field : type.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) || field.getType() != boolean.class) {
                    continue;
                }
                String name = field.getName().toLowerCase();
                if (!name.contains("close") && !name.contains("ignore") && !name.contains("opening")
                        && !name.contains("switch")) {
                    continue;
                }
                try {
                    field.setAccessible(true);
                    field.setBoolean(navigator, true);
                } catch (Throwable ignored) {
                }
            }
            type = type.getSuperclass();
        }
    }

    private static String holder(Object holder) {
        return holder == null ? "" : holder.getClass().getName().toLowerCase();
    }
}
