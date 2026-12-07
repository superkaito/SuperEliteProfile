package net.superelite.profile.managers;

import net.superelite.profile.SuperEliteProfile;
import net.superelite.profile.integration.mmoprofiles.MMOProfilesMenuOpener;
import net.superelite.profile.models.PlayerSession;
import net.superelite.profile.managers.ProfileMenuGuard;
import net.superelite.profile.managers.ProfileSelectionGate;
import net.superelite.profile.state.SessionState;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/**
 * Prepara condiciones para que MMOProfiles abra su GUI por su cuenta (sin abrir ni simular el menú).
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
        long[] delays = plugin.getPluginConfig().getMenuPreparationPulseTicks();
        int[] taskIds = new int[delays.length];
        for (int i = 0; i < delays.length; i++) {
            long delay = delays[i];
            int index = i;
            taskIds[i] = plugin.getServer().getScheduler().runTaskLater(plugin, () -> pulse(player, session, index), delay)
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
        if (!player.isOnline() || session.isProfileMenuOpen() || session.isMenuDetected()) {
            return;
        }
        if (ProfileMenuGuard.hasProfileLikeMenuOpen(player)) {
            session.setProfileMenuOpen(true);
            return;
        }
        long now = System.currentTimeMillis();
        if (now - session.getLastMmoMenuPromptAt() < 4000L) {
            return;
        }
        session.setLastMmoMenuPromptAt(now);
        menuOpener.tryOpen(player, session, "displaced-" + reason);
    }

    private void pulse(Player player, PlayerSession session, int index) {
        if (!player.isOnline()) {
            return;
        }
        if (ProfileSelectionGate.isDisplacedFromSelection(plugin, player, session)) {
            cancelPreparation(session);
            return;
        }
        if (!isAwaitingMmoMenu(session)) {
            cancelPreparation(session);
            return;
        }
        if (session.isMenuDetected() || session.isProfileMenuOpen()) {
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

        String openTitle = net.superelite.profile.utils.InventoryTitles.plain(player.getOpenInventory());
        boolean profileLike = plugin.getPluginConfig().isProfileInventoryTitle(openTitle);
        if (!profileLike && player.getOpenInventory().getTopInventory().getSize() > 0) {
            String lower = openTitle.toLowerCase();
            if (!lower.contains("cosmetic") && !lower.contains("mmo")) {
                player.closeInventory();
            }
        }

        player.updateInventory();
        if (ProfileSelectionGate.isActive(plugin, player, session)) {
            plugin.getLockManager().engageMovement(player, session, session.getFreezeAnchor());
        }
        menuOpener.tryOpen(player, session, "pulse-" + index);
        plugin.getDiagnosticLogger().debug("Pulso preparacion menu MMOProfiles #" + index + " para " + player.getName());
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