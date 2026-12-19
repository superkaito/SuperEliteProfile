package net.superelite.profile.managers;

import net.superelite.profile.SuperEliteProfile;
import net.superelite.profile.models.PlayerSession;
import net.superelite.profile.utils.InventoryTitles;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.InventoryView;

/**
 * Detecta el menu MMOProfiles y evita romper clics (p. ej. teleport cada tick con GUI abierta).
 */
public final class ProfileMenuGuard {

    private ProfileMenuGuard() {
    }

    public static boolean permitsGuiInteraction(SuperEliteProfile plugin, Player player, PlayerSession session) {
        if (session.isProfileMenuOpen() || session.isMenuDetected()) {
            return true;
        }
        if (session.isInProfileSelectionPhase() && looksLikeMmoProfileMenu(plugin, player, session)) {
            session.setProfileMenuOpen(true);
            return true;
        }
        if (allowsInteraction(plugin, player, session, InventoryTitles.plain(player.getOpenInventory()))) {
            return true;
        }
        if (!isAwaitingProfileChoice(plugin, player, session)) {
            return false;
        }
        if (looksLikeMmoProfileMenu(plugin, player, session)) {
            session.setProfileMenuOpen(true);
            return true;
        }
        return false;
    }

    public static boolean allowsInteraction(SuperEliteProfile plugin, Player player, PlayerSession session, String title) {
        if (session.isProfileMenuOpen() || session.isMenuDetected()) {
            return true;
        }
        if (plugin.getPluginConfig().isProfileInventoryTitle(title)) {
            session.setProfileMenuOpen(true);
            return true;
        }
        InventoryView view = player.getOpenInventory();
        if (looksLikeMmoProfileMenu(plugin, player, session)) {
            session.setProfileMenuOpen(true);
            return true;
        }
        if (isAwaitingProfileChoice(plugin, player, session)) {
            if (plugin.getPluginConfig().isLikelyMenuInventoryTitle(title)) {
                session.setProfileMenuOpen(true);
                return true;
            }
        }
        if (!ProfileSelectionGate.isActive(plugin, player, session)) {
            return false;
        }
        if (view == null) {
            return false;
        }
        return looksLikeMmoProfileMenu(plugin, player, session);
    }

    public static boolean shouldPausePositionPin(SuperEliteProfile plugin, Player player, PlayerSession session) {
        if (shouldAllowProfileMenuInput(plugin, player, session)) {
            session.setProfileMenuOpen(true);
            return true;
        }
        return permitsGuiInteraction(plugin, player, session);
    }

    /**
     * MMOProfiles controla clics/teclas del menu; no aplicar lock del plugin sobre eso.
     */
    public static boolean shouldAllowProfileMenuInput(SuperEliteProfile plugin, Player player, PlayerSession session) {
        if (session.isProfileMenuOpen() || session.isMenuDetected()) {
            return true;
        }
        if (!session.isInProfileSelectionPhase()) {
            return false;
        }
        return isPluginInventoryView(player.getOpenInventory());
    }

    public static boolean isClickOnProfileMenu(InventoryClickEvent event, Player player) {
        if (event.getView() == null) {
            return false;
        }
        int topSize = event.getView().getTopInventory().getSize();
        if (event.getRawSlot() >= 0 && event.getRawSlot() < topSize) {
            return true;
        }
        if (event.getClick().isKeyboardClick() && event.getHotbarButton() >= 0) {
            return true;
        }
        if (event.getClickedInventory() != null
                && event.getClickedInventory().equals(event.getView().getTopInventory())) {
            return true;
        }
        return false;
    }

    public static boolean isDragOnProfileMenu(InventoryDragEvent event) {
        if (event.getView() == null) {
            return false;
        }
        int topSize = event.getView().getTopInventory().getSize();
        for (int slot : event.getRawSlots()) {
            if (slot >= 0 && slot < topSize) {
                return true;
            }
        }
        return false;
    }

    static boolean isAwaitingProfileChoice(SuperEliteProfile plugin, Player player, PlayerSession session) {
        if (!session.isInProfileSelectionPhase()) {
            return false;
        }
        if (!isLoginSatisfied(plugin, player, session)) {
            return false;
        }
        return plugin.getMmoProfilesIntegration().requiresProfileSelection(player, session);
    }

    private static boolean isLoginSatisfied(SuperEliteProfile plugin, Player player, PlayerSession session) {
        if (session.getState() != net.superelite.profile.state.SessionState.UNAUTHENTICATED) {
            return true;
        }
        return plugin.getNLoginIntegration().isPlayerAuthenticated(player);
    }

    public static boolean hasProfileLikeMenuOpen(SuperEliteProfile plugin, Player player, PlayerSession session) {
        return looksLikeMmoProfileMenu(plugin, player, session);
    }

    public static boolean looksLikeMmoProfileMenu(SuperEliteProfile plugin, Player player, PlayerSession session) {
        return looksLikeMmoProfileMenu(plugin, session, player.getOpenInventory());
    }

    public static boolean looksLikeMmoProfileMenu(SuperEliteProfile plugin, PlayerSession session, InventoryView view) {
        if (view == null || !isNonPlayerScreen(view)) {
            return false;
        }
        String title = InventoryTitles.plain(view);
        if (plugin.getPluginConfig().isProfileInventoryTitle(title)) {
            return true;
        }
        if (!session.isInProfileSelectionPhase()) {
            return false;
        }
        if (title == null || title.isBlank()) {
            int size = view.getTopInventory().getSize();
            return size >= 9 && size <= 54;
        }
        return plugin.getPluginConfig().isLikelyMenuInventoryTitle(title);
    }

    /** Pantalla de menu/cofre (no inventario del jugador). Usar event.getView() en InventoryOpenEvent. */
    public static boolean isPluginInventoryView(InventoryView view) {
        return view != null && isNonPlayerScreen(view);
    }

    private static boolean isNonPlayerScreen(InventoryView view) {
        InventoryType type = view.getTopInventory().getType();
        return type != InventoryType.CRAFTING && type != InventoryType.PLAYER;
    }
}