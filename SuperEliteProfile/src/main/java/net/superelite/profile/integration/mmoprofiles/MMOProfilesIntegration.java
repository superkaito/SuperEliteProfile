package net.superelite.profile.integration.mmoprofiles;

import fr.phoenixdevt.profiles.PlayerProfile;
import fr.phoenixdevt.profiles.ProfileList;
import fr.phoenixdevt.profiles.ProfileProvider;
import net.superelite.profile.SuperEliteProfile;
import net.superelite.profile.managers.ProfileMenuGuard;
import net.superelite.profile.managers.ProfileSelectionHandsOff;
import net.superelite.profile.models.PlayerSession;
import net.superelite.profile.state.SessionState;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;

import java.util.ArrayList;
import java.util.Optional;

public final class MMOProfilesIntegration {

    private final SuperEliteProfile plugin;
    private final MMOProfilesProfileResolver resolver;
    private final MMOProfilesMenuOpener menuOpener;
    private ProfileProvider provider;
    private boolean available;
    private boolean eventBridgeRegistered;

    public MMOProfilesIntegration(SuperEliteProfile plugin) {
        this.plugin = plugin;
        this.resolver = new MMOProfilesProfileResolver(plugin);
        this.menuOpener = new MMOProfilesMenuOpener(plugin);
    }

    public void register() {
        refreshProvider();
        if (!plugin.getPluginConfig().isMmoprofilesCompatibility()) {
            plugin.getDiagnosticLogger().warn("Integracion MMOProfiles desactivada en config");
            return;
        }
        Bukkit.getPluginManager().registerEvents(new MMOProfilesListener(plugin), plugin);
        registerEventBridge();
        plugin.getDiagnosticLogger().info("Listener MMOProfiles registrado");
        if (!available) {
            plugin.getDiagnosticLogger().warn("MMOProfiles ProfileProvider no disponible al habilitar; se reintentara");
        }
        for (long delay : new long[] {1L, 5L, 20L, 40L, 100L}) {
            Bukkit.getScheduler().runTaskLater(plugin, this::refreshProvider, delay);
        }
    }

    public void registerEventBridge() {
        if (eventBridgeRegistered) {
            return;
        }
        if (findMmoProfilesPlugin() == null) {
            return;
        }
        new MMOProfilesEventBridge(plugin).register();
        eventBridgeRegistered = true;
    }

    private org.bukkit.plugin.Plugin findMmoProfilesPlugin() {
        org.bukkit.plugin.Plugin direct = Bukkit.getPluginManager().getPlugin("MMOProfiles");
        if (direct != null) {
            return direct;
        }
        for (org.bukkit.plugin.Plugin candidate : Bukkit.getPluginManager().getPlugins()) {
            String name = candidate.getName();
            if (name != null && name.toLowerCase().contains("mmoprofile")) {
                return candidate;
            }
        }
        return null;
    }

    public void refreshProvider() {
        RegisteredServiceProvider<ProfileProvider> registration =
                Bukkit.getServicesManager().getRegistration(ProfileProvider.class);
        if (registration == null) {
            available = false;
            provider = null;
            return;
        }
        provider = registration.getProvider();
        available = provider != null;
    }

    public boolean isAvailable() {
        return available;
    }

    public ProfileList getPlayerData(Player player) {
        return getPlayerData(player, plugin.getSessionManager().getSession(player));
    }

    public ProfileList getPlayerData(Player player, PlayerSession session) {
        Optional<ProfileList> resolved = resolver.resolvePlayerData(player, session);
        return resolved.orElse(null);
    }

    public PlayerProfile resolveActiveProfile(Player player, PlayerSession session) {
        ProfileList data = getPlayerData(player, session);
        if (data == null) {
            return null;
        }
        return resolver.resolveActiveProfile(player, session, data).orElse(null);
    }

    public boolean isProfileReady(Player player, PlayerSession session) {
        ProfileList data = getPlayerData(player, session);
        if (data == null) {
            return false;
        }
        PlayerProfile profile = resolver.resolveActiveProfile(player, session, data).orElse(null);
        return resolver.isProfileReady(player, session, data, profile);
    }

    public boolean requiresProfileSelection(Player player, PlayerSession session) {
        SessionState state = session.getState();
        if (state == SessionState.COMPLETED || state == SessionState.ERROR) {
            return false;
        }
        if (state.ordinal() >= SessionState.WAITING_PROFILE_LOAD.ordinal()) {
            return false;
        }
        ProfileList data = getPlayerData(player, session);
        if (data == null) {
            return true;
        }
        return data.getCurrent() == null;
    }

    public String describeCurrentProfile(Player player) {
        PlayerSession session = plugin.getSessionManager().getSession(player);
        ProfileList data = getPlayerData(player, session);
        if (data == null) {
            return "sin-datos";
        }
        PlayerProfile profile = resolver.resolveActiveProfile(player, session, data).orElse(null);
        if (profile != null) {
            return profile.getName();
        }
        if (session.getSelectedProfileName() != null) {
            return "seleccionado:" + session.getSelectedProfileName();
        }
        return "sin-perfil-activo";
    }

    public ProfileProvider getProvider() {
        return provider;
    }

    public MMOProfilesProfileResolver getResolver() {
        return resolver;
    }

    /** Una sola vez por conexion. Si el menu ya esta abierto, no lanza el comando. */
    public void openMenuOnce(Player player) {
        if (!player.isOnline()) {
            return;
        }
        PlayerSession session = plugin.getSessionManager().getSession(player);
        if (session.isMenuDetected()
                || ProfileSelectionHandsOff.playerHasProfileMenuOpen(plugin, player, session)) {
            session.tryConsumeConsoleOpen();
            plugin.getSessionManager().markMenuDetected(player);
            return;
        }
        menuOpener.tryOpenConsoleOnce(player, session, "unica");
    }

    /** Cierre con E u otra salida, sin perfil elegido. No es la apertura inicial. */
    public void reopenMenuAfterManualClose(Player player) {
        menuOpener.reopenAfterManualClose(player);
    }

    /**
     * Un unico intento programado. Nunca reabre si el menu ya se vio o ya se envio open.
     */
    public void requestProfileMenuOpen(Player player, String reason) {
        if (!player.isOnline()) {
            return;
        }
        refreshProvider();
        PlayerSession session = plugin.getSessionManager().getSession(player);
        synchronized (session.menuOpenMonitor()) {
            if (!ProfileSelectionHandsOff.mayIssueMenuOpen(plugin, player, session)) {
                return;
            }
            plugin.getSessionManager().cancelMenuOpenRequests(session);
            long openDelay = plugin.getPluginConfig().getMmoMenuSingleOpenDelayTicks();
            int openId = Bukkit.getScheduler().runTaskLater(plugin,
                    () -> openProfileMenuSingleShot(player, reason), openDelay).getTaskId();
            session.setMenuOpenRequestTaskIds(new int[] {openId});
        }
    }

    private void openProfileMenuSingleShot(Player player, String reason) {
        if (!player.isOnline()) {
            return;
        }
        PlayerSession session = plugin.getSessionManager().getSession(player);
        synchronized (session.menuOpenMonitor()) {
            plugin.getSessionManager().cancelMenuOpenRequests(session);
            if (ProfileMenuGuard.hasProfileLikeMenuOpen(plugin, player, session)
                    || ProfileSelectionHandsOff.playerHasProfileMenuOpen(plugin, player, session)) {
                plugin.getSessionManager().markMenuDetected(player);
                return;
            }
            if (!ProfileSelectionHandsOff.mayIssueMenuOpen(plugin, player, session)) {
                return;
            }
            boolean opened;
            if (ProfileSelectionHandsOff.enabled(plugin)) {
                opened = menuOpener.tryOpenConsoleOnce(player, session, reason + "-console");
            } else {
                opened = menuOpener.tryOpenApiOnly(player, session, reason + "-api");
                if (!opened) {
                    opened = menuOpener.tryOpenConsoleOnce(player, session, reason + "-console");
                }
            }
            if (opened) {
                session.markMmoMenuOpenIssued();
                plugin.getDiagnosticLogger().info("Apertura unica MMOProfiles para " + player.getName());
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (!player.isOnline()) {
                        return;
                    }
                    if (ProfileSelectionHandsOff.playerHasProfileMenuOpen(
                            plugin, player, plugin.getSessionManager().getSession(player))) {
                        plugin.getSessionManager().markMenuDetected(player);
                    }
                }, 12L);
            }
        }
    }
}