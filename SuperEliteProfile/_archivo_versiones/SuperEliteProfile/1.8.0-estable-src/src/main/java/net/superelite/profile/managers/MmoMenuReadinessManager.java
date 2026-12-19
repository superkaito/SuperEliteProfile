package net.superelite.profile.managers;

import net.superelite.profile.SuperEliteProfile;
import net.superelite.profile.integration.mmoprofiles.MMOProfilesMenuOpener;
import net.superelite.profile.managers.ProfileSelectionHandsOff;
import net.superelite.profile.models.PlayerSession;
import net.superelite.profile.state.SessionState;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.Arrays;

/**
 * Deja que MMOProfiles abra el menu solo; un unico intento de consola solo si tras el delay no hay GUI.
 */
public final class MmoMenuReadinessManager {

    private final SuperEliteProfile plugin;
    private final MMOProfilesMenuOpener menuOpener;

    public MmoMenuReadinessManager(SuperEliteProfile plugin) {
        this.plugin = plugin;
        this.menuOpener = new MMOProfilesMenuOpener(plugin);
    }

    public void beginPreparation(Player player, PlayerSession session) {
        cancelPreparation(session);
        if (ProfileSelectionHandsOff.enabled(plugin)) {
            return;
        }
        if (!plugin.getPluginConfig().isMenuReadinessEnabled()
                || !plugin.getPluginConfig().isMmoMenuOpenEnabled()) {
            return;
        }

        long[] delays;
        if (plugin.getPluginConfig().isMmoMenuOpenFallbackOnly()) {
            delays = new long[] {plugin.getPluginConfig().getMmoMenuFallbackDelayTicks()};
        } else {
            delays = plugin.getPluginConfig().getMenuPreparationPulseTicks();
        }

        int[] taskIds = new int[delays.length];
        Arrays.fill(taskIds, -1);
        session.setMenuPrepTaskIds(taskIds);
        for (int i = 0; i < delays.length; i++) {
            long delay = delays[i];
            int index = i;
            taskIds[i] = plugin.getServer().getScheduler()
                    .runTaskLater(plugin, () -> pulse(player, index), delay)
                    .getTaskId();
        }
        session.setMenuPrepTaskIds(taskIds);
    }

    public void cancelPreparation(PlayerSession session) {
        for (int taskId : session.getMenuPrepTaskIds()) {
            if (taskId != -1) {
                plugin.getServer().getScheduler().cancelTask(taskId);
            }
        }
        session.clearMenuPrepTaskIds();
    }

    public void promptMmoMenuIfNeeded(Player player, PlayerSession session, String reason) {
        menuOpener.tryOpen(player, session, reason);
    }

    private void pulse(Player player, int index) {
        if (!player.isOnline()) {
            return;
        }
        PlayerSession session = plugin.getSessionManager().getSession(player);
        synchronized (session.menuOpenMonitor()) {
            if (!isAwaitingMmoMenu(session) || session.isMmoMenuOpenBlocked()) {
                cancelPreparation(session);
                return;
            }
            if (session.isMenuDetected() || session.isProfileMenuOpen()
                    || ProfileMenuGuard.hasProfileLikeMenuOpen(plugin, player, session)) {
                plugin.getDiagnosticLogger().debug("Pulso menu omitido (GUI ya visible) #" + index + " "
                        + player.getName());
                cancelPreparation(session);
                return;
            }

            Location anchor = session.getSelectionAnchor();
            if (anchor != null) {
                Chunk chunk = anchor.getChunk();
                if (!chunk.isLoaded()) {
                    chunk.load(true);
                }
            }

            if (!ProfileMenuGuard.shouldPausePositionPin(plugin, player, session)
                    && ProfileSelectionGate.isActive(plugin, player, session)) {
                plugin.getLockManager().engageMovement(player, session, session.getFreezeAnchor());
            }

            menuOpener.tryOpen(player, session, plugin.getPluginConfig().isMmoMenuOpenFallbackOnly()
                    ? "fallback"
                    : "pulse-" + index);
            plugin.getDiagnosticLogger().debug("Pulso menu MMOProfiles #" + index + " para " + player.getName());
        }
    }

    public static boolean isAwaitingMmoMenu(PlayerSession session) {
        SessionState state = session.getState();
        return state == SessionState.AUTHENTICATED
                || state == SessionState.PREPARING_SELECTION
                || state == SessionState.SELECTING_PROFILE
                || state == SessionState.PROFILE_SELECTION_RECEIVED
                || state == SessionState.WAITING_PROFILE_LOAD;
    }
}