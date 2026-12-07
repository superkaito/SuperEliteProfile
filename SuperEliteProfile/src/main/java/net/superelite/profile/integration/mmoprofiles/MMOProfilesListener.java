package net.superelite.profile.integration.mmoprofiles;

import fr.phoenixdevt.profiles.PlayerProfile;
import fr.phoenixdevt.profiles.event.ProfileSelectEvent;
import fr.phoenixdevt.profiles.event.ProfileSelectedEvent;
import fr.phoenixdevt.profiles.event.ProfileUnloadEvent;
import net.superelite.profile.SuperEliteProfile;
import net.superelite.profile.models.PlayerSession;
import net.superelite.profile.utils.MainThread;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.server.PluginEnableEvent;

public final class MMOProfilesListener implements Listener {

    private final SuperEliteProfile plugin;

    public MMOProfilesListener(SuperEliteProfile plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onProfileSelect(ProfileSelectEvent event) {
        Player player = event.getPlayer();
        PlayerProfile profile = event.getProfile();
        if (player == null || profile == null) {
            return;
        }
        MainThread.run(plugin, () -> {
            PlayerSession session = plugin.getSessionManager().getSession(player);
            plugin.getSessionManager().onProfileSelectionReceived(
                    player,
                    session,
                    profile.getName(),
                    profile.getUniqueId()
            );
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onProfileSelected(ProfileSelectedEvent event) {
        Player player = event.getPlayer();
        PlayerProfile profile = event.getProfile();
        if (player == null || profile == null) {
            return;
        }
        MainThread.run(plugin, () -> {
            PlayerSession session = plugin.getSessionManager().getSession(player);
            plugin.getSessionManager().onProfileReady(player, session, profile.getName());
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onProfileUnload(ProfileUnloadEvent event) {
        if (!plugin.getPluginConfig().isDebug()) {
            return;
        }
        Player player = event.getPlayer();
        plugin.getDiagnosticLogger().debug("ProfileUnloadEvent: " + (player != null ? player.getName() : "null"));
    }

    @EventHandler
    public void onPluginEnable(PluginEnableEvent event) {
        if (event.getPlugin().getName().toLowerCase().contains("mmoprofile")) {
            plugin.getMmoProfilesIntegration().registerEventBridge();
            plugin.getMmoProfilesIntegration().refreshProvider();
            plugin.getDiagnosticLogger().logServiceStatus(
                    plugin.getNLoginIntegration().isAvailable(),
                    plugin.getMmoProfilesIntegration().isAvailable()
            );
        }
    }
}