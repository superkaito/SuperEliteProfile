package net.superelite.profile.integration.mmoprofiles;

import fr.phoenixdevt.profiles.ProfileProvider;
import net.superelite.profile.SuperEliteProfile;
import net.superelite.profile.models.PlayerSession;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.lang.reflect.Method;
import java.util.List;

/**
 * Abre el GUI de selección de MMOProfiles cuando el servidor no lo muestra tras nLogin
 * (comando oficial documentado: /mmoprofiles open &lt;jugador&gt;).
 */
public final class MMOProfilesMenuOpener {

    private final SuperEliteProfile plugin;

    public MMOProfilesMenuOpener(SuperEliteProfile plugin) {
        this.plugin = plugin;
    }

    public boolean tryOpen(Player player, PlayerSession session, String reason) {
        if (!plugin.getPluginConfig().isMmoMenuOpenEnabled()) {
            return false;
        }
        if (!player.isOnline() || session.isMenuDetected() || session.isProfileMenuOpen()) {
            return false;
        }
        int max = plugin.getPluginConfig().getMmoMenuOpenMaxAttempts();
        if (session.getMmoMenuOpenAttempts() >= max) {
            return false;
        }
        session.incrementMmoMenuOpenAttempts();

        boolean commandOk = dispatchConfiguredCommands(player);
        boolean apiOk = invokeProviderOpen(player);
        boolean success = commandOk || apiOk;

        plugin.getDiagnosticLogger().info("Solicitud apertura menu MMOProfiles (" + reason + ") para "
                + player.getName() + " intento=" + session.getMmoMenuOpenAttempts()
                + " cmd=" + commandOk + " api=" + apiOk);

        return success;
    }

    private boolean dispatchConfiguredCommands(Player player) {
        boolean any = false;
        List<String> commands = plugin.getPluginConfig().getMmoMenuOpenCommands();
        for (String template : commands) {
            if (template == null || template.isBlank()) {
                continue;
            }
            String command = template
                    .replace("{player}", player.getName())
                    .replace("{uuid}", player.getUniqueId().toString())
                    .trim();
            if (command.startsWith("/")) {
                command = command.substring(1);
            }
            boolean ok = Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command);
            any = any || ok;
            plugin.getDiagnosticLogger().debug("Comando MMOProfiles: /" + command + " -> " + ok);
        }
        return any;
    }

    private boolean invokeProviderOpen(Player player) {
        plugin.getMmoProfilesIntegration().refreshProvider();
        ProfileProvider provider = plugin.getMmoProfilesIntegration().getProvider();
        if (provider == null) {
            return false;
        }
        String[] methodNames = {"openProfileSelection", "openProfileSelect", "openSelection", "openGui", "open"};
        for (String name : methodNames) {
            for (Method method : provider.getClass().getMethods()) {
                if (!method.getName().equalsIgnoreCase(name)) {
                    continue;
                }
                if (tryInvoke(provider, method, player)) {
                    plugin.getDiagnosticLogger().debug("API MMOProfiles: " + method.getName());
                    return true;
                }
            }
        }
        for (Method method : provider.getClass().getMethods()) {
            String lower = method.getName().toLowerCase();
            if (!lower.contains("open") || method.getParameterCount() != 1) {
                continue;
            }
            if (tryInvoke(provider, method, player)) {
                plugin.getDiagnosticLogger().debug("API MMOProfiles (reflexion): " + method.getName());
                return true;
            }
        }
        return false;
    }

    private boolean tryInvoke(ProfileProvider provider, Method method, Player player) {
        Class<?>[] params = method.getParameterTypes();
        if (params.length != 1) {
            return false;
        }
        try {
            if (Player.class.isAssignableFrom(params[0])) {
                method.invoke(provider, player);
                return true;
            }
            if (params[0] == String.class) {
                method.invoke(provider, player.getName());
                return true;
            }
            if (params[0] == java.util.UUID.class) {
                method.invoke(provider, player.getUniqueId());
                return true;
            }
        } catch (Throwable throwable) {
            plugin.getDiagnosticLogger().debug("Reflexion " + method.getName() + " fallo: " + throwable.getMessage());
        }
        return false;
    }
}