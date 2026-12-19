package net.superelite.profile.managers;

import fr.phoenixdevt.profiles.PlayerProfile;
import fr.phoenixdevt.profiles.ProfileList;
import net.superelite.profile.SuperEliteProfile;
import net.superelite.profile.config.StoredLocation;
import net.superelite.profile.models.PlayerSession;
import net.superelite.profile.state.SessionState;
import net.superelite.profile.teleport.TeleportService;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PlayerSessionManager {

    private final SuperEliteProfile plugin;
    private final LockManager lockManager;
    private final TeleportService teleportService;
    private final MmoMenuReadinessManager menuReadinessManager;
    private final Map<UUID, PlayerSession> sessions = new ConcurrentHashMap<>();

    public PlayerSessionManager(SuperEliteProfile plugin) {
        this.plugin = plugin;
        this.lockManager = new LockManager(plugin);
        this.teleportService = new TeleportService(plugin);
        this.menuReadinessManager = new MmoMenuReadinessManager(plugin);
    }

    public PlayerSession getOrCreate(Player player) {
        return sessions.computeIfAbsent(player.getUniqueId(), PlayerSession::new);
    }

    public PlayerSession getSession(Player player) {
        return getOrCreate(player);
    }

    public Optional<PlayerSession> find(UUID playerId) {
        return Optional.ofNullable(sessions.get(playerId));
    }

    public LockManager getLockManager() {
        return lockManager;
    }

    public TeleportService getTeleportService() {
        return teleportService;
    }

    public MmoMenuReadinessManager getMenuReadinessManager() {
        return menuReadinessManager;
    }

    public void handleJoin(Player player) {
        PlayerSession session = getOrCreate(player);
        session.resetForReconnect();
        plugin.getDiagnosticLogger().playerConnected(player.getUniqueId());
        startAuthenticationPolling(player);
        for (long delay : new long[] {1L, 10L, 20L, 40L}) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!player.isOnline()) {
                    return;
                }
                plugin.getNLoginIntegration().refreshApi();
                if (!plugin.getNLoginIntegration().isPlayerAuthenticated(player)) {
                    return;
                }
                PlayerSession live = getSession(player);
                if (live.getState() == SessionState.UNAUTHENTICATED) {
                    plugin.getNLoginIntegration().onAuthentication(player, "join-sync");
                } else if (ProfileSelectionGate.isActive(plugin, player, live)) {
                    bootstrapSelectionIfNeeded(player, "join-gate");
                }
            }, delay);
        }
    }

    public void handleQuit(Player player) {
        PlayerSession session = sessions.get(player.getUniqueId());
        if (session != null) {
            cancelTasks(session);
            session.setProfileMenuOpen(false);
            session.setProfileGateLocked(false);
            lockManager.release(player);
        }
        if (plugin.getPluginConfig().isCleanupOnQuit()) {
            sessions.remove(player.getUniqueId());
        }
    }

    /**
     * Para el spam de /mmoprofiles open. No suelta freeze ni teleports.
     */
    public void stopMmoMenuOpening(Player player, boolean closeInventory, String reason) {
        PlayerSession session = getSession(player);
        boolean alreadyBlocked = session.isMmoMenuOpenBlocked();
        session.stopFurtherMmoMenuOpens();
        menuReadinessManager.cancelPreparation(session);
        if (closeInventory) {
            try {
                net.superelite.profile.utils.InventoryTrace.ourCall(plugin, player, "cerrar-inventario motivo=" + reason);
                player.closeInventory();
            } catch (Throwable ignored) {
            }
            session.setProfileMenuOpen(false);
        }
        if (!alreadyBlocked) {
            plugin.getDiagnosticLogger().debug(
                    "Apertura de menu MMO detenida (" + reason + ") para " + player.getName());
        }
    }

    /**
     * @deprecated usar {@link #stopMmoMenuOpening(Player, boolean, String)} — no corta freeze/TP.
     */
    public void abandonSelection(Player player, String reason) {
        stopMmoMenuOpening(player, true, reason);
    }

    public void releaseSelectionLockIfDisplaced(Player player, String reason) {
        PlayerSession session = getSession(player);
        if (!ProfileSelectionGate.isDisplacedFromSelection(plugin, player, session)
                && !ProfileSelectionGate.isInsideLobbyZone(plugin, player)) {
            return;
        }
        stopMmoMenuOpening(player, false, reason);
    }

    /**
     * Fuera de la zona de seleccion: no cerrar GUI ni reiniciar el flujo salvo que este activado return-to-selection.
     */
    public void recoverIfDisplacedFromSelection(Player player, String reason) {
        if (!player.isOnline()) {
            return;
        }
        releaseSelectionLockIfDisplaced(player, reason);
        if (!ProfileSelectionGate.isDisplacedFromSelection(plugin, player, getSession(player))) {
            return;
        }
        PlayerSession displacedSession = getSession(player);
        if (ProfileMenuGuard.hasProfileLikeMenuOpen(plugin, player, displacedSession)
                || displacedSession.isProfileMenuOpen()) {
            return;
        }
        if (!plugin.getPluginConfig().isReturnToSelectionOnDisplace()) {
            return;
        }

        PlayerSession session = getSession(player);
        long now = System.currentTimeMillis();
        if (now - session.getLastDisplacementRecoveryAt() < 8000L) {
            return;
        }
        session.setLastDisplacementRecoveryAt(now);

        Optional<StoredLocation> selectionOptional = plugin.getPluginConfig().getSelectionLocation();
        if (selectionOptional.isEmpty() || !plugin.getPluginConfig().isSelectionLocationEnabled()) {
            return;
        }

        plugin.getDiagnosticLogger().warn(
                "Devolviendo a zona de seleccion a " + player.getName() + " (" + reason + ")");

        teleportService.retryUntil(
                player,
                session,
                selectionOptional.get(),
                "selection-recover",
                plugin.getPluginConfig().getMaxRetries(),
                () -> player.isOnline(),
                () -> afterSelectionTeleport(player, session, selectionOptional.get()),
                () -> plugin.getDiagnosticLogger().warn("No se pudo devolver a seleccion: " + player.getName())
        );
    }

    private void startAuthenticationPolling(Player player) {
        PlayerSession session = getSession(player);
        if (session.getAuthPollTaskId() != -1) {
            Bukkit.getScheduler().cancelTask(session.getAuthPollTaskId());
        }
        final int maxAttempts = 120;
        final int[] attempts = {0};
        int taskId = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!player.isOnline()) {
                cancelAuthPoll(session);
                return;
            }
            if (session.getState() != SessionState.UNAUTHENTICATED) {
                cancelAuthPoll(session);
                return;
            }
            attempts[0]++;
            plugin.getNLoginIntegration().refreshApi();
            if (plugin.getNLoginIntegration().isPlayerAuthenticated(player)) {
                plugin.getNLoginIntegration().onAuthentication(player, "api-poll");
                cancelAuthPoll(session);
                return;
            }
            if (attempts[0] >= maxAttempts) {
                plugin.getDiagnosticLogger().warn(
                        "Autenticacion no detectada tras sondeo para " + player.getName()
                                + " (comprueba nLogin y settings.debug)");
                cancelAuthPoll(session);
            }
        }, 10L, 10L).getTaskId();
        session.setAuthPollTaskId(taskId);
    }

    private void cancelAuthPoll(PlayerSession session) {
        if (session.getAuthPollTaskId() != -1) {
            Bukkit.getScheduler().cancelTask(session.getAuthPollTaskId());
            session.setAuthPollTaskId(-1);
        }
    }

    public void onAuthenticated(Player player, String method) {
        PlayerSession session = getSession(player);
        if (!session.markAuthenticationHandled()) {
            if (session.getState() == SessionState.UNAUTHENTICATED) {
                plugin.getDiagnosticLogger().debug("Reintentando flujo tras autenticacion duplicada: " + player.getName());
                session.transitionTo(SessionState.AUTHENTICATED);
                plugin.getServer().getScheduler().runTaskLater(plugin, () -> prepareSelection(player, session), 2L);
            } else {
                plugin.getDiagnosticLogger().debug("Autenticacion duplicada ignorada: " + player.getName());
            }
            return;
        }

        cancelAuthPoll(session);
        plugin.getDiagnosticLogger().authenticationCompleted(player, method);
        session.transitionTo(SessionState.AUTHENTICATED);
        plugin.getFeedbackManager().authentication(player);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> prepareSelection(player, session), 2L);
    }

    public void prepareSelection(Player player, PlayerSession session) {
        if (!plugin.getPluginConfig().isProfileSelectionEnabled()) {
            plugin.getServerEntryManager().beginEntry(player, false);
            return;
        }
        SessionState current = session.getState();
        if (current == SessionState.SELECTING_PROFILE
                || current == SessionState.PROFILE_SELECTION_RECEIVED
                || current == SessionState.WAITING_PROFILE_LOAD) {
            plugin.getDiagnosticLogger().debug("prepareSelection omitido (flujo activo): " + player.getName());
            return;
        }
        if (!session.tryBeginPreparingSelection()) {
            plugin.getDiagnosticLogger().debug("Preparacion de seleccion ya en curso: " + player.getName());
            return;
        }
        session.setProfileGateLocked(false);
        session.transitionTo(SessionState.PREPARING_SELECTION);
        plugin.getDiagnosticLogger().preparingSelection(player);

        Optional<StoredLocation> selectionOptional = plugin.getPluginConfig().getSelectionLocation();
        if (selectionOptional.isEmpty() || !plugin.getPluginConfig().isSelectionLocationEnabled()) {
            session.endPreparingSelection();
            session.setLastError("Ubicacion de seleccion no configurada");
            enterError(player, session.getLastError(), plugin.getPluginConfig().isKeepLockedOnError());
            return;
        }

        StoredLocation selection = selectionOptional.get();
        session.transitionTo(SessionState.SELECTING_PROFILE);

        teleportService.retryUntil(
                player,
                session,
                selection,
                "selection-spawn",
                plugin.getPluginConfig().getMaxRetries(),
                () -> player.isOnline(),
                () -> {
                    session.endPreparingSelection();
                    afterSelectionTeleport(player, session, selection);
                },
                () -> {
                    session.endPreparingSelection();
                    session.setLastError("Fallo al teletransportar a seleccion");
                    enterError(player, session.getLastError(), true);
                }
        );
    }

    public void bootstrapSelectionIfNeeded(Player player, String reason) {
        if (!player.isOnline()) {
            return;
        }
        PlayerSession session = getSession(player);
        if (session.getState() == SessionState.COMPLETED || session.getState() == SessionState.ERROR) {
            return;
        }
        if (session.getState().ordinal() >= SessionState.SELECTING_PROFILE.ordinal()
                && ProfileSelectionGate.isDisplacedFromSelection(plugin, player, session)) {
            stopMmoMenuOpening(player, false, reason);
            return;
        }
        if (session.getState().ordinal() >= SessionState.SELECTING_PROFILE.ordinal()) {
            if (ProfileSelectionGate.isActive(plugin, player, session)
                    && !plugin.getPluginConfig().isHandsOffMmoProfilesGui()) {
                lockManager.engageMovement(player, session, session.getFreezeAnchor());
            }
            return;
        }
        plugin.getDiagnosticLogger().debug("Bootstrap seleccion (" + reason + "): " + player.getName());
        if (session.getState() == SessionState.UNAUTHENTICATED) {
            session.transitionTo(SessionState.AUTHENTICATED);
        }
        prepareSelection(player, session);
    }

    private void afterSelectionTeleport(Player player, PlayerSession session, StoredLocation selection) {
        selection.toBukkitLocation().ifPresent(loc -> {
            session.setSelectionAnchor(loc.clone());
            session.setProfileGateLocked(true);
            if (!plugin.getPluginConfig().isHandsOffMmoProfilesGui()) {
                lockManager.engageMovement(player, session, loc);
            } else {
                lockManager.stripFreezeSideEffects(player, session);
            }
        });
        plugin.getDiagnosticLogger().movedToSelection(player);
        plugin.getFeedbackManager().selectionTeleport(player);
        plugin.getDiagnosticLogger().waitingMenu(player);
        startMenuDetection(player, session);
        startProfileReadyPoll(player, session);
        if (plugin.getPluginConfig().isMenuReadinessEnabled()
                && !plugin.getPluginConfig().isHandsOffMmoProfilesGui()) {
            session.resetMmoMenuOpenCycle();
            menuReadinessManager.beginPreparation(player, session);
        } else if (plugin.getPluginConfig().isHandsOffMmoProfilesGui()) {
            long delay = plugin.getPluginConfig().getMmoMenuSingleOpenDelayTicks();
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (player.isOnline()) {
                    plugin.getMmoProfilesIntegration().openMenuOnce(player);
                }
            }, delay);
        }
    }

    public void checkProfileFromProvider(Player player, String reason) {
        if (!player.isOnline()) {
            return;
        }
        PlayerSession session = getSession(player);
        if (session.getState() == SessionState.COMPLETED || session.getState() == SessionState.ERROR) {
            return;
        }
        ProfileList data = plugin.getMmoProfilesIntegration().getPlayerData(player, session);
        if (data == null) {
            plugin.getDiagnosticLogger().debug("checkProfileFromProvider sin datos (" + reason + "): " + player.getName());
            return;
        }
        PlayerProfile profile = plugin.getMmoProfilesIntegration().resolveActiveProfile(player, session);
        boolean ready = plugin.getMmoProfilesIntegration().getResolver().isProfileReady(player, session, data, profile);
        if (!ready) {
            return;
        }
        String profileName = profile != null
                ? profile.getName()
                : session.getSelectedProfileName();
        if (profileName == null) {
            return;
        }
        plugin.getDiagnosticLogger().info("Perfil listo detectado (" + reason + "): "
                + player.getName() + " -> " + profileName);
        if (profile != null && session.getState().ordinal() <= SessionState.SELECTING_PROFILE.ordinal()) {
            onProfileSelectionReceived(player, session, profile.getName(), profile.getUniqueId());
        }
        onProfileReady(player, session, profileName);
    }

    public void onProfileSelectionReceived(Player player, PlayerSession session, String profileName, UUID profileId) {
        session.setProfileMenuOpen(false);
        if (session.getState() == SessionState.COMPLETED) {
            return;
        }
        if (session.getState().ordinal() < SessionState.SELECTING_PROFILE.ordinal()) {
            bootstrapSelectionIfNeeded(player, "profile-select-event");
        }
        if (!session.tryTransition(SessionState.SELECTING_PROFILE, SessionState.PROFILE_SELECTION_RECEIVED)
                && session.getState() != SessionState.PROFILE_SELECTION_RECEIVED
                && session.getState() != SessionState.WAITING_PROFILE_LOAD) {
            session.transitionTo(SessionState.PROFILE_SELECTION_RECEIVED);
        }
        session.setSelectedProfileName(profileName);
        session.setSelectedProfileId(profileId);
        plugin.getDiagnosticLogger().profileSelectionReceived(player, profileName);
        plugin.getFeedbackManager().profileSelected(player, profileName);
        session.transitionTo(SessionState.WAITING_PROFILE_LOAD);
        session.setProfileGateLocked(false);
        lockManager.disengageMovement(player, session);
        session.markWaitingProfileLoad();
        plugin.getDiagnosticLogger().waitingProfileLoad(player);
        startProfileLoadTimeout(player, session);
        startProfileReadyPoll(player, session);
    }

    public void onProfileReady(Player player, PlayerSession session, String profileName) {
        cancelProfileLoadTimeout(session);
        cancelProfileReadyPoll(session);
        if (session.getState() == SessionState.COMPLETED || session.getState() == SessionState.SERVER_ENTRY
                || session.getState() == SessionState.TELEPORTING) {
            return;
        }
        session.setSelectedProfileName(profileName);
        session.setProfileApplyNotified(true);
        session.transitionTo(SessionState.PROFILE_READY);
        lockManager.disengageMovement(player, session);
        plugin.getDiagnosticLogger().profileReady(player, profileName);
        plugin.getFeedbackManager().profileReady(player, profileName);
        plugin.getServer().getScheduler().runTaskLater(plugin,
                () -> plugin.getServerEntryManager().beginEntry(player, false), 5L);
    }

    public void completeWithoutLobby(Player player) {
        PlayerSession session = getSession(player);
        lockManager.release(player);
        session.transitionTo(SessionState.COMPLETED);
        cancelTasks(session);
        plugin.getDiagnosticLogger().completed(player);
        plugin.getFeedbackManager().completed(player);
    }

    public void enterError(Player player, String reason, boolean keepLocked) {
        PlayerSession session = getSession(player);
        session.setLastError(reason);
        session.transitionTo(SessionState.ERROR);
        session.endServerEntry();
        cancelTasks(session);
        session.setProfileGateLocked(false);
        lockManager.disengageMovement(player, session);
        plugin.getDiagnosticLogger().warn("Error en flujo de " + player.getName() + ": " + reason);
        if (!keepLocked) {
            lockManager.release(player);
            plugin.getDiagnosticLogger().unlocked(player);
        }
    }

    public void reset(Player player) {
        PlayerSession session = getOrCreate(player);
        cancelTasks(session);
        lockManager.release(player);
        session.resetForReconnect();
        plugin.getDiagnosticLogger().info("Estado reiniciado manualmente: " + player.getName());
    }

    public void markMenuDetected(Player player) {
        PlayerSession session = getSession(player);
        synchronized (session.menuOpenMonitor()) {
            if (session.isMenuDetected()) {
                return;
            }
            session.setProfileMenuOpen(true);
            cancelMenuOpenRequests(session);
            menuReadinessManager.cancelPreparation(session);
            session.markMmoMenuOpenIssued();
            session.setMenuDetected(true);
            plugin.getDiagnosticLogger().menuDetected(player);
            plugin.getFeedbackManager().menuDetected(player);
        }
    }

    public void cancelMenuOpenRequests(PlayerSession session) {
        for (int taskId : session.getMenuOpenRequestTaskIds()) {
            if (taskId != -1) {
                Bukkit.getScheduler().cancelTask(taskId);
            }
        }
        session.clearMenuOpenRequestTaskIds();
    }

    public void shutdown() {
        lockManager.shutdown();
        for (PlayerSession session : sessions.values()) {
            cancelTasks(session);
        }
        sessions.clear();
    }

    public void cancelTasks(PlayerSession session) {
        if (session.getMenuDetectionTaskId() != -1) {
            Bukkit.getScheduler().cancelTask(session.getMenuDetectionTaskId());
            session.setMenuDetectionTaskId(-1);
        }
        cancelProfileLoadTimeout(session);
        cancelAuthPoll(session);
        cancelProfileReadyPoll(session);
        cancelMenuOpenRequests(session);
        menuReadinessManager.cancelPreparation(session);
    }

    private void startProfileReadyPoll(Player player, PlayerSession session) {
        cancelProfileReadyPoll(session);
        final int maxAttempts = 400;
        final int[] attempts = {0};
        int taskId = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!player.isOnline()) {
                cancelProfileReadyPoll(session);
                return;
            }
            SessionState state = session.getState();
            if (state == SessionState.COMPLETED || state == SessionState.SERVER_ENTRY
                    || state == SessionState.TELEPORTING || state == SessionState.PROFILE_READY) {
                cancelProfileReadyPoll(session);
                return;
            }
            if (state != SessionState.SELECTING_PROFILE
                    && state != SessionState.WAITING_PROFILE_LOAD
                    && state != SessionState.PROFILE_SELECTION_RECEIVED) {
                return;
            }
            attempts[0]++;
            checkProfileFromProvider(player, "poll");
            if (session.getState() == SessionState.PROFILE_READY
                    || session.getState() == SessionState.SERVER_ENTRY
                    || session.getState() == SessionState.TELEPORTING
                    || session.getState() == SessionState.COMPLETED) {
                cancelProfileReadyPoll(session);
                return;
            }
            if (attempts[0] >= maxAttempts) {
                plugin.getDiagnosticLogger().debug(
                        "Sondeo de perfil listo detenido para " + player.getName() + " (sigue esperando eventos MMOProfiles)");
                cancelProfileReadyPoll(session);
            }
        }, 2L, 2L).getTaskId();
        session.setProfileReadyPollTaskId(taskId);
    }

    private void cancelProfileReadyPoll(PlayerSession session) {
        if (session.getProfileReadyPollTaskId() != -1) {
            Bukkit.getScheduler().cancelTask(session.getProfileReadyPollTaskId());
            session.setProfileReadyPollTaskId(-1);
        }
    }

    private void startMenuDetection(Player player, PlayerSession session) {
        if (!plugin.getPluginConfig().isMenuDetectionEnabled()) {
            return;
        }
        int timeout = plugin.getPluginConfig().getMenuDetectionTimeoutTicks();
        int taskId = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            if (session.getState() != SessionState.SELECTING_PROFILE
                    && session.getState() != SessionState.WAITING_PROFILE_LOAD
                    && session.getState() != SessionState.PROFILE_SELECTION_RECEIVED) {
                return;
            }
            if (!session.isMenuDetected()) {
                plugin.getDiagnosticLogger().menuMissing(player);
                plugin.getDiagnosticLogger().dumpSession(player, session);
            }
        }, timeout).getTaskId();
        session.setMenuDetectionTaskId(taskId);
    }

    private void startProfileLoadTimeout(Player player, PlayerSession session) {
        cancelProfileLoadTimeout(session);
        int timeout = plugin.getPluginConfig().getProfileLoadTimeoutTicks();
        int taskId = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            if (session.getState() == SessionState.WAITING_PROFILE_LOAD) {
                session.setLastError("Tiempo de espera de carga de perfil agotado");
                enterError(player, session.getLastError(), plugin.getPluginConfig().isKeepLockedOnError());
            }
        }, timeout).getTaskId();
        session.setProfileLoadTimeoutTaskId(taskId);
    }

    private void cancelProfileLoadTimeout(PlayerSession session) {
        if (session.getProfileLoadTimeoutTaskId() != -1) {
            Bukkit.getScheduler().cancelTask(session.getProfileLoadTimeoutTaskId());
            session.setProfileLoadTimeoutTaskId(-1);
        }
    }
}