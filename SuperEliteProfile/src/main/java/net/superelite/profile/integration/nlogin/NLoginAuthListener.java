package net.superelite.profile.integration.nlogin;

import com.nickuc.login.api.event.bukkit.auth.AuthenticateEvent;
import com.nickuc.login.api.event.bukkit.auth.BedrockLoginEvent;
import com.nickuc.login.api.event.bukkit.auth.LoginEvent;
import com.nickuc.login.api.event.bukkit.auth.PremiumLoginEvent;
import com.nickuc.login.api.event.bukkit.auth.RegisterEvent;
import com.nickuc.login.api.event.bukkit.auth.SessionLoginEvent;
import net.superelite.profile.SuperEliteProfile;
import net.superelite.profile.state.SessionState;
import net.superelite.profile.utils.MainThread;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.server.PluginEnableEvent;

public final class NLoginAuthListener implements Listener {

    private final SuperEliteProfile plugin;

    public NLoginAuthListener(SuperEliteProfile plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onLogin(LoginEvent event) {
        handle(event.getPlayer(), "login");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onRegister(RegisterEvent event) {
        handle(event.getPlayer(), "register");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSession(SessionLoginEvent event) {
        handle(event.getPlayer(), "session");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPremium(PremiumLoginEvent event) {
        handle(event.getPlayer(), "premium");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBedrock(BedrockLoginEvent event) {
        handle(event.getPlayer(), "bedrock");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onAuthenticate(AuthenticateEvent event) {
        handle(event.getPlayer(), "authenticate");
    }

    @EventHandler
    public void onPluginEnable(PluginEnableEvent event) {
        if (event.getPlugin().getName().equalsIgnoreCase("nlogin")) {
            plugin.getNLoginIntegration().ensureListenersRegistered();
            plugin.getNLoginIntegration().refreshApi();
            plugin.getDiagnosticLogger().info("nLogin habilitado; API re-sincronizada");
        }
    }

    private void handle(Player player, String method) {
        if (!plugin.getPluginConfig().isAuthenticationEnabled() || player == null) {
            return;
        }
        plugin.getDiagnosticLogger().debug("Evento nLogin recibido: " + method + " -> " + player.getName());
        MainThread.run(plugin, () -> plugin.getNLoginIntegration().onAuthentication(player, method));
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            if (plugin.getSessionManager().getSession(player).getState() == SessionState.UNAUTHENTICATED) {
                plugin.getNLoginIntegration().onAuthentication(player, method + "-retry");
            }
        }, 5L);
    }
}