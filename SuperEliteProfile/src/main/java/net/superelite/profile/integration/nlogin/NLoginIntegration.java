package net.superelite.profile.integration.nlogin;

import com.nickuc.login.api.nLoginAPI;
import com.nickuc.login.api.types.Identity;
import net.superelite.profile.SuperEliteProfile;
import net.superelite.profile.utils.MainThread;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

public final class NLoginIntegration {

    private final SuperEliteProfile plugin;
    private NLoginAuthListener authListener;
    private nLoginAPI api;
    private boolean available;
    private boolean listenersRegistered;

    public NLoginIntegration(SuperEliteProfile plugin) {
        this.plugin = plugin;
    }

    public void register() {
        if (!plugin.getPluginConfig().isNloginCompatibility()) {
            plugin.getDiagnosticLogger().warn("Integracion nLogin desactivada en config");
            return;
        }
        ensureListenersRegistered();
        refreshApi();
        scheduleApiRefreshRetries();
        if (!available) {
            plugin.getDiagnosticLogger().warn("nLoginAPI no disponible al habilitar; se reintentara y se usara sondeo de autenticacion");
        } else {
            plugin.getDiagnosticLogger().info("nLoginAPI lista (v" + api.getVersion() + ")");
        }
    }

    private void scheduleApiRefreshRetries() {
        for (long delay : new long[] {1L, 5L, 20L, 40L, 100L}) {
            Bukkit.getScheduler().runTaskLater(plugin, this::refreshApi, delay);
        }
    }

    public void ensureListenersRegistered() {
        if (listenersRegistered) {
            return;
        }
        if (!isNLoginPluginPresent()) {
            plugin.getDiagnosticLogger().debug("Plugin nLogin no encontrado en PluginManager al registrar listeners");
        }
        authListener = new NLoginAuthListener(plugin);
        Bukkit.getPluginManager().registerEvents(authListener, plugin);
        listenersRegistered = true;
        plugin.getDiagnosticLogger().info("Listener nLogin registrado");
    }

    public void refreshApi() {
        try {
            Plugin nlogin = findNLoginPlugin();
            if (nlogin == null || !nlogin.isEnabled()) {
                available = false;
                api = null;
                return;
            }
            api = nLoginAPI.getApi();
            available = api != null && api.isAvailable();
            if (available) {
                ensureListenersRegistered();
            }
        } catch (Throwable throwable) {
            available = false;
            api = null;
            plugin.getDiagnosticLogger().debug("No se pudo obtener nLoginAPI: " + throwable.getMessage());
        }
    }

    private boolean isNLoginPluginPresent() {
        return findNLoginPlugin() != null;
    }

    private Plugin findNLoginPlugin() {
        Plugin direct = Bukkit.getPluginManager().getPlugin("nLogin");
        if (direct != null) {
            return direct;
        }
        for (Plugin plugin : Bukkit.getPluginManager().getPlugins()) {
            String name = plugin.getName();
            if (name != null && name.equalsIgnoreCase("nlogin")) {
                return plugin;
            }
        }
        return null;
    }

    public boolean isAvailable() {
        return available;
    }

    public boolean isPlayerAuthenticated(Player player) {
        if (player == null || !player.isOnline()) {
            return false;
        }
        if (!available || api == null) {
            refreshApi();
        }
        if (api == null || !available) {
            return false;
        }
        try {
            String name = player.getName();
            if (api.isAuthenticated(name)) {
                return true;
            }
            if (api.isAuthenticated(Identity.ofKnownName(name))) {
                return true;
            }
            if (api.isAuthenticated(Identity.ofOffline(name))) {
                return true;
            }
            if (api.isAuthenticated(Identity.ofPremium(name, player.getUniqueId()))) {
                return true;
            }
            String realName = api.getRealName(name);
            if (realName != null && !realName.isBlank() && api.isAuthenticated(realName)) {
                return true;
            }
        } catch (Throwable throwable) {
            plugin.getDiagnosticLogger().debug("Fallo isAuthenticated para " + player.getName() + ": " + throwable.getMessage());
        }
        return false;
    }

    public void onAuthentication(Player player, String method) {
        MainThread.run(plugin, () -> plugin.getSessionManager().onAuthenticated(player, method));
    }

    public String getRealName(String playerName) {
        if (!available || api == null) {
            return null;
        }
        try {
            return api.getRealName(playerName);
        } catch (Throwable ignored) {
            return null;
        }
    }
}