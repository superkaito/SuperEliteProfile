package net.superelite.profile.integration.mmoprofiles;

import net.superelite.profile.SuperEliteProfile;
import net.superelite.profile.models.PlayerSession;
import net.superelite.profile.utils.MainThread;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.plugin.EventExecutor;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.UUID;

public final class MMOProfilesEventBridge implements Listener {

    private final SuperEliteProfile plugin;

    public MMOProfilesEventBridge(SuperEliteProfile plugin) {
        this.plugin = plugin;
    }

    public void register() {
        Plugin mmo = findMmoProfilesPlugin();
        if (mmo == null) {
            plugin.getDiagnosticLogger().warn("MMOProfiles no encontrado para puente de eventos");
            return;
        }
        ClassLoader loader = mmo.getClass().getClassLoader();
        registerBridgedEvent(loader, "fr.phoenixdevt.profiles.event.ProfileSelectEvent", EventKind.SELECT);
        registerBridgedEvent(loader, "fr.phoenixdevt.profiles.event.ProfileSelectedEvent", EventKind.APPLIED);
        registerBridgedEvent(loader, "fr.phoenixdevt.profiles.event.ProxyProfileSelectEvent", EventKind.SELECT);
        registerPlayerIdDispatch(loader);
        plugin.getDiagnosticLogger().info("Puente de eventos MMOProfiles registrado (" + mmo.getName() + ")");
    }

    private void registerBridgedEvent(ClassLoader loader, String className, EventKind kind) {
        try {
            Class<? extends Event> eventClass = loader.loadClass(className).asSubclass(Event.class);
            EventExecutor executor = (ignored, event) -> handleProfileEvent(event, kind, className);
            Bukkit.getPluginManager().registerEvent(eventClass, this, EventPriority.MONITOR, executor, plugin, true);
            plugin.getDiagnosticLogger().debug("Evento enlazado: " + className);
        } catch (Throwable throwable) {
            plugin.getDiagnosticLogger().debug("No se pudo enlazar " + className + ": " + throwable.getMessage());
        }
    }

    private void registerPlayerIdDispatch(ClassLoader loader) {
        try {
            Class<? extends Event> eventClass =
                    loader.loadClass("fr.phoenixdevt.profiles.event.PlayerIdDispatchEvent").asSubclass(Event.class);
            EventExecutor executor = (ignored, event) -> {
                try {
                    Player player = (Player) event.getClass().getMethod("getPlayer").invoke(event);
                    UUID initialId = (UUID) event.getClass().getMethod("getInitialId").invoke(event);
                    UUID fakeId = (UUID) event.getClass().getMethod("getFakeId").invoke(event);
                    MainThread.run(plugin, () -> {
                        PlayerSession session = plugin.getSessionManager().getSession(player);
                        session.setProfileListUuid(initialId);
                        plugin.getDiagnosticLogger().info("PlayerIdDispatch: " + player.getName()
                                + " initial=" + initialId + " fake=" + fakeId);
                        plugin.getSessionManager().checkProfileFromProvider(player, "player-id-dispatch");
                    });
                } catch (Throwable throwable) {
                    plugin.getDiagnosticLogger().debug("PlayerIdDispatch error: " + throwable.getMessage());
                }
            };
            Bukkit.getPluginManager().registerEvent(eventClass, this, EventPriority.MONITOR, executor, plugin, true);
        } catch (Throwable throwable) {
            plugin.getDiagnosticLogger().debug("No se pudo enlazar PlayerIdDispatchEvent: " + throwable.getMessage());
        }
    }

    private void handleProfileEvent(Event event, EventKind kind, String className) {
        try {
            Method getPlayer = event.getClass().getMethod("getPlayer");
            Method getProfile = event.getClass().getMethod("getProfile");
            Object playerObj = getPlayer.invoke(event);
            Object profileObj = getProfile.invoke(event);
            if (!(playerObj instanceof Player player) || profileObj == null) {
                return;
            }
            String profileName = String.valueOf(profileObj.getClass().getMethod("getName").invoke(profileObj));
            UUID profileId = (UUID) profileObj.getClass().getMethod("getUniqueId").invoke(profileObj);
            UUID listUuid = null;
            try {
                Object playerData = event.getClass().getMethod("getPlayerData").invoke(event);
                listUuid = (UUID) playerData.getClass().getMethod("getUniqueId").invoke(playerData);
            } catch (Throwable ignored) {
            }
            UUID capturedListUuid = listUuid;
            plugin.getDiagnosticLogger().info("Evento MMOProfiles (" + className + "): "
                    + player.getName() + " -> " + profileName + (capturedListUuid != null ? (" list=" + capturedListUuid) : ""));
            MainThread.run(plugin, () -> {
                PlayerSession session = plugin.getSessionManager().getSession(player);
                if (capturedListUuid != null) {
                    session.setProfileListUuid(capturedListUuid);
                }
                if (kind == EventKind.SELECT) {
                    plugin.getSessionManager().onProfileSelectionReceived(player, session, profileName, profileId);
                } else {
                    session.setProfileApplyNotified(true);
                    plugin.getSessionManager().onProfileReady(player, session, profileName);
                }
            });
        } catch (Throwable throwable) {
            plugin.getDiagnosticLogger().warn("Error procesando evento MMOProfiles: " + throwable.getMessage());
        }
    }

    private Plugin findMmoProfilesPlugin() {
        Plugin direct = Bukkit.getPluginManager().getPlugin("MMOProfiles");
        if (direct != null) {
            return direct;
        }
        for (Plugin candidate : Bukkit.getPluginManager().getPlugins()) {
            String name = candidate.getName();
            if (name != null && name.toLowerCase().contains("mmoprofile")) {
                return candidate;
            }
        }
        return null;
    }

    private enum EventKind {
        SELECT,
        APPLIED
    }
}