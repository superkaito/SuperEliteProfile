package net.superelite.profile.managers;

import net.superelite.profile.SuperEliteProfile;
import net.superelite.profile.config.StoredLocation;
import net.superelite.profile.models.PlayerSession;
import net.superelite.profile.state.SessionState;
import net.superelite.profile.teleport.TeleportService;
import org.bukkit.entity.Player;

import java.util.Optional;

public final class ServerEntryManager {

    private final SuperEliteProfile plugin;
    private final PlayerSessionManager sessionManager;
    private final LockManager lockManager;
    private final TeleportService teleportService;

    public ServerEntryManager(SuperEliteProfile plugin) {
        this.plugin = plugin;
        this.sessionManager = plugin.getSessionManager();
        this.lockManager = plugin.getLockManager();
        this.teleportService = plugin.getTeleportService();
    }

    public void beginEntry(Player player, boolean forced) {
        PlayerSession session = sessionManager.getSession(player);
        if (!plugin.getPluginConfig().isServerEntryEnabled()) {
            sessionManager.completeWithoutLobby(player);
            return;
        }
        if (!session.tryBeginServerEntry() && !forced) {
            plugin.getDiagnosticLogger().debug("Entrada ya en progreso para " + player.getName());
            return;
        }

        SessionState current = session.getState();
        if (current != SessionState.PROFILE_READY
                && current != SessionState.WAITING_PROFILE_LOAD
                && current != SessionState.PROFILE_SELECTION_RECEIVED
                && !forced) {
            session.endServerEntry();
            return;
        }

        plugin.getMmoProfilesIntegration().refreshProvider();
        if (!forced && !isProfileAvailable(player) && session.getSelectedProfileId() == null) {
            session.setLastError("Perfil no disponible en ProfileProvider");
            session.endServerEntry();
            sessionManager.enterError(player, session.getLastError(), plugin.getPluginConfig().isKeepLockedOnError());
            return;
        }

        session.transitionTo(SessionState.SERVER_ENTRY);
        plugin.getDiagnosticLogger().serverEntry(player);

        if (!plugin.getPluginConfig().isTeleportToLobby()) {
            finishEntry(player, session);
            return;
        }

        Optional<StoredLocation> lobbyOptional = plugin.getPluginConfig().getLobbyLocation();
        if (lobbyOptional.isEmpty() || !plugin.getPluginConfig().isLobbyEnabled()) {
            session.setLastError("Lobby no configurado");
            session.endServerEntry();
            sessionManager.enterError(player, session.getLastError(), plugin.getPluginConfig().isKeepLockedOnError());
            return;
        }

        session.transitionTo(SessionState.TELEPORTING);
        plugin.getDiagnosticLogger().teleportLobby(player);
        plugin.getFeedbackManager().lobbyTeleport(player);
        StoredLocation lobby = lobbyOptional.get();

        teleportService.retryUntil(
                player,
                session,
                lobby,
                "lobby-entry",
                plugin.getPluginConfig().getMaxRetries(),
                () -> player.isOnline(),
                () -> {
                    plugin.getDiagnosticLogger().teleportCompleted(player);
                    finishEntry(player, session);
                },
                () -> {
                    session.setLastError("Fallo de teletransporte al lobby");
                    session.endServerEntry();
                    sessionManager.enterError(player, session.getLastError(), plugin.getPluginConfig().isKeepLockedOnError());
                }
        );
    }

    private void finishEntry(Player player, PlayerSession session) {
        session.setProfileMenuOpen(false);
        session.setProfileGateLocked(false);
        lockManager.release(player);
        plugin.getDiagnosticLogger().unlocked(player);
        session.transitionTo(SessionState.COMPLETED);
        session.endServerEntry();
        sessionManager.cancelTasks(session);
        plugin.getDiagnosticLogger().completed(player);
        plugin.getFeedbackManager().completed(player);
    }

    public boolean isProfileAvailable(Player player) {
        PlayerSession session = sessionManager.getSession(player);
        if (session.getSelectedProfileId() != null && session.isProfileApplyNotified()) {
            return true;
        }
        return plugin.getMmoProfilesIntegration().isProfileReady(player, session);
    }
}