package net.superelite.profile.integration.mmoprofiles;

import fr.phoenixdevt.profiles.PlayerProfile;
import fr.phoenixdevt.profiles.ProfileList;
import fr.phoenixdevt.profiles.ProfileProvider;
import net.superelite.profile.SuperEliteProfile;
import net.superelite.profile.models.PlayerSession;
import net.superelite.profile.state.SessionState;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;

import java.util.Optional;

public final class MMOProfilesIntegration {

    private final SuperEliteProfile plugin;
    private final MMOProfilesProfileResolver resolver;
    private ProfileProvider provider;
    private boolean available;
    private boolean eventBridgeRegistered;

    public MMOProfilesIntegration(SuperEliteProfile plugin) {
        this.plugin = plugin;
        this.resolver = new MMOProfilesProfileResolver(plugin);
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

    /**
     * Jugador ya autenticado en nLogin pero aun sin perfil activo en MMOProfiles.
     */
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
}