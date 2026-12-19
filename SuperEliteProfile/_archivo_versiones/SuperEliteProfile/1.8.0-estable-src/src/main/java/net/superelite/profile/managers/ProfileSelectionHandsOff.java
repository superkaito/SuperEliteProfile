package net.superelite.profile.managers;

import net.superelite.profile.SuperEliteProfile;
import net.superelite.profile.models.PlayerSession;
import org.bukkit.entity.Player;

/**
 * MMOProfiles controla toda la GUI. SuperEliteProfile no escucha inventario ni reabre menu.
 */
public final class ProfileSelectionHandsOff {

    private ProfileSelectionHandsOff() {
    }

    public static boolean enabled(SuperEliteProfile plugin) {
        return plugin.getPluginConfig().isHandsOffMmoProfilesGui();
    }

    public static boolean active(SuperEliteProfile plugin, PlayerSession session) {
        return enabled(plugin) && session.isInProfileSelectionPhase();
    }

    /** En hands-off no registrar logica de inventario (evita bucles al cambiar pagina). */
    public static boolean bypassAllInventoryHandling(SuperEliteProfile plugin, PlayerSession session) {
        return active(plugin, session);
    }

    /**
     * Tras el primer menu detectado, no mover ni modificar al jugador hasta elegir perfil.
     */
    public static boolean mustNotDisturbPlayer(Player player, PlayerSession session) {
        if (session.isMenuDetected()) {
            return true;
        }
        return ProfileMenuGuard.isPluginInventoryView(player.getOpenInventory());
    }

    public static boolean playerHasProfileMenuOpen(SuperEliteProfile plugin, Player player, PlayerSession session) {
        if (session.isMenuDetected() || session.isMmoMenuOpenIssued()) {
            return true;
        }
        if (ProfileMenuGuard.isPluginInventoryView(player.getOpenInventory())) {
            return true;
        }
        return ProfileMenuGuard.hasProfileLikeMenuOpen(plugin, player, session);
    }

    public static boolean mayIssueMenuOpen(SuperEliteProfile plugin, Player player, PlayerSession session) {
        if (!session.isInProfileSelectionPhase()) {
            return false;
        }
        if (session.isMenuDetected() || session.isMmoMenuOpenIssued() || session.isMmoMenuOpenBlocked()) {
            return false;
        }
        return !ProfileMenuGuard.isPluginInventoryView(player.getOpenInventory())
                && !ProfileMenuGuard.hasProfileLikeMenuOpen(plugin, player, session);
    }
}