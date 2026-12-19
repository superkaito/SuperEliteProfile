package net.superelite.profile.utils;

import net.superelite.profile.SuperEliteProfile;
import net.superelite.profile.models.PlayerSession;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.InventoryView;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Registro temporal. No cambia el flujo del menu.
 */
public final class InventoryTrace {

    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm:ss.SSS");
    private static final int MAX_LINES_PER_PLAYER = 800;
    private static final ConcurrentHashMap<UUID, Long> LAST_PIN_LOG = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<UUID, Integer> PIN_SKIPS = new ConcurrentHashMap<>();

    private InventoryTrace() {
    }

    public static boolean enabled(SuperEliteProfile plugin) {
        return plugin.getPluginConfig().isInventoryTrace();
    }

    public static void event(SuperEliteProfile plugin, Player player, String kind, String detail) {
        if (!enabled(plugin) || player == null) {
            return;
        }
        PlayerSession session = plugin.getSessionManager().getSession(player);
        int count = session.incrementInventoryTraceLines();
        if (count == MAX_LINES_PER_PLAYER + 1) {
            plugin.getLogger().warning("[INV-TRACE] limite de " + MAX_LINES_PER_PLAYER
                    + " lineas para " + player.getName() + " (el bucle sigue, el log se corta)");
            return;
        }
        if (count > MAX_LINES_PER_PLAYER) {
            return;
        }
        plugin.getLogger().info("[INV-TRACE] " + LocalTime.now().format(CLOCK)
                + " " + player.getName()
                + " " + kind
                + " | " + detail
                + " | " + sessionSnapshot(session, player));
    }

    public static void pin(SuperEliteProfile plugin, Player player) {
        if (!enabled(plugin) || player == null) {
            return;
        }
        long now = System.currentTimeMillis();
        UUID id = player.getUniqueId();
        Long last = LAST_PIN_LOG.get(id);
        if (last != null && now - last < 1000L) {
            PIN_SKIPS.merge(id, 1, Integer::sum);
            return;
        }
        int skipped = PIN_SKIPS.getOrDefault(id, 0);
        PIN_SKIPS.put(id, 0);
        LAST_PIN_LOG.put(id, now);
        String chest = player.getOpenInventory().getTopInventory().getType().name();
        ourCall(plugin, player, "fijar-posicion tipoInventario=" + chest + " repeticiones-omitidas=" + skipped);
    }

    public static void ourCall(SuperEliteProfile plugin, Player player, String action) {
        if (!enabled(plugin) || player == null) {
            return;
        }
        event(plugin, player, "NUESTRO", action + " pila=" + shortStack());
    }

    public static String viewDetail(InventoryView view, boolean cancelled) {
        if (view == null) {
            return "vista=null cancel=" + cancelled;
        }
        String holder = view.getTopInventory().getHolder() == null
                ? "null"
                : view.getTopInventory().getHolder().getClass().getName();
        return "titulo='" + InventoryTitles.plain(view) + "'"
                + " tipo=" + view.getTopInventory().getType()
                + " slots=" + view.getTopInventory().getSize()
                + " holder=" + holder
                + " cancel=" + cancelled;
    }

    public static String clickDetail(InventoryClickEvent event) {
        return viewDetail(event.getView(), event.isCancelled())
                + " slot=" + event.getRawSlot()
                + " click=" + event.getClick()
                + " accion=" + event.getAction();
    }

    public static String dragDetail(InventoryDragEvent event) {
        return viewDetail(event.getView(), event.isCancelled())
                + " slots=" + event.getRawSlots();
    }

    private static String sessionSnapshot(PlayerSession session, Player player) {
        InventoryView open = player.getOpenInventory();
        String openTitle = InventoryTitles.plain(open);
        return "estado=" + session.getState()
                + " menuDetectado=" + session.isMenuDetected()
                + " openEmitido=" + session.isMmoMenuOpenIssued()
                + " fase=" + session.isInProfileSelectionPhase()
                + " walk=" + String.format(Locale.ROOT, "%.3f", player.getWalkSpeed())
                + " yaAbierto=" + describeView(open, openTitle);
    }

    /**
     * Lo que el jugador tiene abierto AHORA. Crafting es el inventario vacio por defecto
     * de Bukkit cuando no hay menu: no es una pantalla de MMOProfiles.
     */
    public static String describeView(InventoryView view, String title) {
        if (view == null) {
            return "ninguno";
        }
        String type = view.getTopInventory().getType().name();
        String note = "CRAFTING".equals(type)
                ? " (defecto Bukkit, no es un menu)"
                : "";
        return "'" + title + "' tipo=" + type + note;
    }

    /** Pila de quien ha llamado a openInventory/closeInventory. El evento se dispara dentro de esa llamada. */
    public static String callerStack() {
        StringBuilder builder = new StringBuilder();
        int kept = 0;
        for (StackTraceElement frame : Thread.currentThread().getStackTrace()) {
            String name = frame.getClassName();
            if (skipFrame(name)) {
                continue;
            }
            if (kept > 0) {
                builder.append(" <- ");
            }
            builder.append(name)
                    .append('.')
                    .append(frame.getMethodName())
                    .append(':')
                    .append(frame.getLineNumber());
            kept++;
            if (kept >= 14) {
                break;
            }
        }
        return kept == 0 ? "(sin-plugin-en-la-pila)" : builder.toString();
    }

    private static boolean skipFrame(String name) {
        return name.startsWith("java.")
                || name.startsWith("jdk.")
                || name.startsWith("sun.")
                || name.startsWith("org.bukkit.plugin.RegisteredListener")
                || name.startsWith("org.bukkit.plugin.TimedRegisteredListener")
                || name.startsWith("org.bukkit.plugin.SimplePluginManager")
                || name.startsWith("org.bukkit.event.")
                || name.startsWith("com.destroystokyo.paper.event.")
                || name.startsWith("io.papermc.paper.event.")
                || name.startsWith("net.superelite.profile.listeners.InventoryTraceListener")
                || name.startsWith("net.superelite.profile.utils.InventoryTrace");
    }

    private static String shortStack() {
        StringBuilder builder = new StringBuilder();
        int kept = 0;
        for (StackTraceElement frame : Thread.currentThread().getStackTrace()) {
            String name = frame.getClassName();
            if (!name.startsWith("net.superelite.profile.")) {
                continue;
            }
            if (name.endsWith("InventoryTrace")) {
                continue;
            }
            if (kept > 0) {
                builder.append(" <- ");
            }
            builder.append(frame.getMethodName())
                    .append(':')
                    .append(frame.getLineNumber());
            kept++;
            if (kept >= 6) {
                break;
            }
        }
        return builder.length() == 0 ? "(fuera-de-superelite)" : builder.toString();
    }
}
