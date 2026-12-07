package net.superelite.profile.managers;

import net.superelite.profile.SuperEliteProfile;
import net.superelite.profile.models.PlayerSession;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.InventoryView;

/**
 * Detecta el menu MMOProfiles y evita romper clics (p. ej. teleport cada tick con GUI abierta).
 */
public final class ProfileMenuGuard {

    private ProfileMenuGuard() {
    }

    public static boolean allowsInteraction(SuperEliteProfile plugin, Player player, PlayerSession session, String title) {
        if (session.isProfileMenuOpen()) {
            return true;
        }
        if (plugin.getPluginConfig().isProfileInventoryTitle(title)) {
            session.setProfileMenuOpen(true);
            return true;
        }
        if (isAwaitingProfileChoice(plugin, player, session)) {
            InventoryView view = player.getOpenInventory();
            if (view != null && isLikelyProfileContainer(view)) {
                session.setProfileMenuOpen(true);
                return true;
            }
            if (ProfileSelectionGate.isDisplacedFromSelection(plugin, player, session)
                    && view != null
                    && isNonPlayerScreen(view)) {
                session.setProfileMenuOpen(true);
                return true;
            }
            if (plugin.getPluginConfig().isLikelyMenuInventoryTitle(title)) {
                session.setProfileMenuOpen(true);
                return true;
            }
        }
        if (!ProfileSelectionGate.isActive(plugin, player, session)) {
            return false;
        }
        InventoryView view = player.getOpenInventory();
        if (view == null) {
            return false;
        }
        if (isLikelyProfileContainer(view)) {
            session.setProfileMenuOpen(true);
            return true;
        }
        return plugin.getPluginConfig().isLikelyMenuInventoryTitle(title);
    }

    public static boolean shouldPausePositionPin(SuperEliteProfile plugin, Player player, PlayerSession session) {
        if (session.isProfileMenuOpen()) {
            return true;
        }
        InventoryView view = player.getOpenInventory();
        if (view != null && isLikelyProfileContainer(view)) {
            if (ProfileSelectionGate.isActive(plugin, player, session) || isAwaitingProfileChoice(plugin, player, session)) {
                session.setProfileMenuOpen(true);
                return true;
            }
        }
        return false;
    }

    static boolean isAwaitingProfileChoice(SuperEliteProfile plugin, Player player, PlayerSession session) {
        if (!session.isInProfileSelectionPhase()) {
            return false;
        }
        if (!plugin.getNLoginIntegration().isPlayerAuthenticated(player)) {
            return false;
        }
        return plugin.getMmoProfilesIntegration().requiresProfileSelection(player, session);
    }

    private static boolean isLikelyProfileContainer(InventoryView view) {
        if (!isNonPlayerScreen(view)) {
            return false;
        }
        int size = view.getTopInventory().getSize();
        return size >= 9 && size % 9 == 0;
    }

    private static boolean isNonPlayerScreen(InventoryView view) {
        InventoryType type = view.getTopInventory().getType();
        return type != InventoryType.CRAFTING && type != InventoryType.PLAYER;
    }

    public static boolean hasProfileLikeMenuOpen(Player player) {
        InventoryView view = player.getOpenInventory();
        if (view == null) {
            return false;
        }
        return isNonPlayerScreen(view) && view.getTopInventory().getSize() >= 9;
    }
}