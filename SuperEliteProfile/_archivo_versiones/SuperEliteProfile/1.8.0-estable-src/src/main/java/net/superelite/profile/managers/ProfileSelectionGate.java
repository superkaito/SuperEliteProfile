package net.superelite.profile.managers;

import net.superelite.profile.SuperEliteProfile;
import net.superelite.profile.config.StoredLocation;
import net.superelite.profile.models.PlayerSession;
import net.superelite.profile.state.SessionState;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.Optional;

/**
 * Bloqueo mientras eliges perfil (despues de /login). nLogin bloquea antes del login.
 */
public final class ProfileSelectionGate {

    private ProfileSelectionGate() {
    }

    public static boolean isActive(SuperEliteProfile plugin, Player player, PlayerSession session) {
        if (!plugin.getPluginConfig().isLockPlayer() || !plugin.getPluginConfig().isProfileSelectionEnabled()) {
            return false;
        }
        SessionState state = session.getState();
        if (state == SessionState.COMPLETED || state == SessionState.ERROR) {
            session.setProfileGateLocked(false);
            return false;
        }
        if (state.ordinal() >= SessionState.WAITING_PROFILE_LOAD.ordinal()) {
            session.setProfileGateLocked(false);
            return false;
        }
        if (!isLoginComplete(plugin, player, session)) {
            return false;
        }
        if (!plugin.getMmoProfilesIntegration().requiresProfileSelection(player, session)) {
            session.setProfileGateLocked(false);
            return false;
        }
        if (isInsideLobbyZone(plugin, player)) {
            session.setProfileGateLocked(false);
            return false;
        }

        boolean inSelection = isEffectivelyInSelectionZone(plugin, player);
        if (!inSelection) {
            return false;
        }
        if (state == SessionState.PREPARING_SELECTION
                || state == SessionState.SELECTING_PROFILE
                || state == SessionState.PROFILE_SELECTION_RECEIVED) {
            return true;
        }
        if (state == SessionState.AUTHENTICATED) {
            return true;
        }
        return session.isProfileGateLocked();
    }

    /**
     * Zona de seleccion excluyendo el lobby configurado (evita solapamiento por radio grande).
     */
    public static boolean isEffectivelyInSelectionZone(SuperEliteProfile plugin, Player player) {
        if (!isInsideSelectionZone(plugin, player)) {
            return false;
        }
        if (plugin.getPluginConfig().isLobbyEnabled() && isInsideLobbyZone(plugin, player)) {
            return false;
        }
        return true;
    }

    public static boolean isDisplacedFromSelection(SuperEliteProfile plugin, Player player, PlayerSession session) {
        if (!plugin.getPluginConfig().isProfileSelectionEnabled()) {
            return false;
        }
        SessionState state = session.getState();
        if (state == SessionState.COMPLETED || state == SessionState.ERROR) {
            return false;
        }
        if (state.ordinal() >= SessionState.WAITING_PROFILE_LOAD.ordinal()) {
            return false;
        }
        if (!isLoginComplete(plugin, player, session)) {
            return false;
        }
        if (!plugin.getMmoProfilesIntegration().requiresProfileSelection(player, session)) {
            return false;
        }
        return !isEffectivelyInSelectionZone(plugin, player);
    }

    private static boolean isLoginComplete(SuperEliteProfile plugin, Player player, PlayerSession session) {
        if (session.getState() != SessionState.UNAUTHENTICATED) {
            return true;
        }
        return plugin.getNLoginIntegration().isPlayerAuthenticated(player);
    }

    public static boolean isInsideSelectionZone(SuperEliteProfile plugin, Player player) {
        return isNearConfiguredPoint(plugin, player, plugin.getPluginConfig().getSelectionLocation());
    }

    public static boolean isInsideLobbyZone(SuperEliteProfile plugin, Player player) {
        if (!plugin.getPluginConfig().isLobbyEnabled()) {
            return false;
        }
        return isNearConfiguredPoint(plugin, player, plugin.getPluginConfig().getLobbyLocation());
    }

    public static boolean isLocationNearLobby(SuperEliteProfile plugin, Location location) {
        if (!plugin.getPluginConfig().isLobbyEnabled() || location == null) {
            return false;
        }
        return isNearConfiguredPointAt(plugin, location, plugin.getPluginConfig().getLobbyLocation());
    }

    public static boolean isLocationNearSelection(SuperEliteProfile plugin, Location location) {
        if (location == null) {
            return false;
        }
        return isNearConfiguredPointAt(plugin, location, plugin.getPluginConfig().getSelectionLocation());
    }

    public static Location resolveFreezeAnchor(SuperEliteProfile plugin, PlayerSession session, Player player) {
        if (session.getFreezeAnchor() != null) {
            return session.getFreezeAnchor().clone();
        }
        if (session.getSelectionAnchor() != null) {
            return session.getSelectionAnchor().clone();
        }
        Optional<StoredLocation> configured = plugin.getPluginConfig().getSelectionLocation();
        if (configured.isPresent()) {
            Optional<Location> loc = configured.get().toBukkitLocation();
            if (loc.isPresent()) {
                return loc.get().clone();
            }
        }
        return player.getLocation().clone();
    }

    private static boolean isNearConfiguredPoint(SuperEliteProfile plugin, Player player, Optional<StoredLocation> configured) {
        return isNearConfiguredPointAt(plugin, player.getLocation(), configured);
    }

    private static boolean isNearConfiguredPointAt(SuperEliteProfile plugin, Location at, Optional<StoredLocation> configured) {
        if (configured.isEmpty() || at == null || at.getWorld() == null) {
            return false;
        }
        Optional<Location> anchor = configured.get().toBukkitLocation();
        if (anchor.isEmpty() || anchor.get().getWorld() == null) {
            return false;
        }
        if (!at.getWorld().equals(anchor.get().getWorld())) {
            return false;
        }
        double radius = plugin.getPluginConfig().getSelectionLockRadius();
        return at.distanceSquared(anchor.get()) <= radius * radius;
    }
}