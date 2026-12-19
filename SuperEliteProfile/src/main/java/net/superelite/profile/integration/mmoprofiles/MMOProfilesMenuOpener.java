package net.superelite.profile.integration.mmoprofiles;

import fr.phoenixdevt.profiles.ProfileProvider;
import net.superelite.profile.SuperEliteProfile;
import net.superelite.profile.managers.ProfileMenuGuard;
import net.superelite.profile.managers.ProfileSelectionHandsOff;
import net.superelite.profile.models.PlayerSession;
import net.superelite.profile.state.SessionState;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.lang.reflect.Method;

/**
 * La primera apertura es un solo comando. Una reapertura posterior solo ocurre si el jugador cierra el menu sin elegir perfil.
 */
public final class MMOProfilesMenuOpener {

    private static final long MIN_MS_BETWEEN_ATTEMPTS = 2500L;

    private final SuperEliteProfile plugin;

    public MMOProfilesMenuOpener(SuperEliteProfile plugin) {
        this.plugin = plugin;
    }

    public boolean tryOpen(Player player, PlayerSession session, String reason) {
        if (ProfileSelectionHandsOff.enabled(plugin) || !plugin.getPluginConfig().isMmoMenuOpenEnabled()
                || !player.isOnline()) {
            return false;
        }
        session = plugin.getSessionManager().getSession(player);
        synchronized (session.menuOpenMonitor()) {
            if (!shouldOpenMenu(player, session)) {
                return false;
            }
            int max = Math.max(1, plugin.getPluginConfig().getMmoMenuOpenMaxAttempts());
            if (session.getMmoMenuOpenAttempts() >= max) {
                session.stopFurtherMmoMenuOpens();
                return false;
            }
            long now = System.currentTimeMillis();
            if (session.getMmoMenuOpenAttempts() > 0
                    && now - session.getLastMmoMenuPromptAt() < MIN_MS_BETWEEN_ATTEMPTS) {
                return false;
            }

            if (!shouldOpenMenu(player, session)) {
                return false;
            }

            session.incrementMmoMenuOpenAttempts();
            session.setLastMmoMenuPromptAt(now);

            if (!shouldOpenMenu(player, session)) {
                return false;
            }

            boolean commandOk = dispatchConfiguredCommands(player);
            boolean apiOk = !commandOk && invokeProviderOpen(player);
            if (commandOk || apiOk) {
                plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                    if (!player.isOnline()) {
                        return;
                    }
                    PlayerSession fresh = plugin.getSessionManager().getSession(player);
                    if (ProfileMenuGuard.hasProfileLikeMenuOpen(plugin, player, fresh)) {
                        plugin.getSessionManager().markMenuDetected(player);
                    }
                }, 3L);
            }

            plugin.getDiagnosticLogger().info("Apertura menu MMOProfiles (" + reason + ") para "
                    + player.getName() + " intento=" + session.getMmoMenuOpenAttempts() + "/" + max
                    + " cmd=" + commandOk + " api=" + apiOk);

            if (commandOk || apiOk) {
                session.markMmoMenuOpenIssued();
            }
            return commandOk || apiOk;
        }
    }

    public boolean tryOpenConsoleOnce(Player player, PlayerSession session, String reason) {
        if (!player.isOnline() || !plugin.getPluginConfig().isMmoMenuOpenEnabled()) {
            return false;
        }
        session = plugin.getSessionManager().getSession(player);
        synchronized (session.menuOpenMonitor()) {
            if (!ProfileSelectionHandsOff.mayIssueMenuOpen(plugin, player, session)) {
                return false;
            }
            boolean commandOk = dispatchFirstConfiguredCommand(player);
            if (commandOk) {
                plugin.getDiagnosticLogger().info("Apertura unica consola MMOProfiles (" + reason + ") para "
                        + player.getName());
            }
            return commandOk;
        }
    }

    /**
     * El jugador salio del menu sin elegir perfil. No usa el pestillo de la primera apertura.
     */
    public boolean reopenAfterManualClose(Player player) {
        if (!player.isOnline() || !plugin.getPluginConfig().isMmoMenuOpenEnabled()) {
            return false;
        }
        PlayerSession session = plugin.getSessionManager().getSession(player);
        if (!stillAwaitingChoice(player, session)) {
            return false;
        }
        synchronized (session.menuOpenMonitor()) {
            session = plugin.getSessionManager().getSession(player);
            if (!stillAwaitingChoice(player, session)) {
                return false;
            }
            boolean ok = dispatchReopenCommand(player);
            if (ok) {
                plugin.getDiagnosticLogger().info(
                        "Menu cerrado sin perfil, reabriendo para " + player.getName());
            }
            return ok;
        }
    }

    private boolean stillAwaitingChoice(Player player, PlayerSession session) {
        if (session.getState() != SessionState.SELECTING_PROFILE || session.isSelectionAbandoned()) {
            return false;
        }
        if (session.getSelectedProfileId() != null) {
            return false;
        }
        return !ProfileMenuGuard.isPluginInventoryView(player.getOpenInventory());
    }

    private boolean dispatchReopenCommand(Player player) {
        for (String template : plugin.getPluginConfig().getMmoMenuOpenCommands()) {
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
            plugin.getDiagnosticLogger().info("Reapertura manual /" + command + " -> " + ok);
            return ok;
        }
        return false;
    }

    private boolean shouldOpenMenu(Player player, PlayerSession session) {
        return ProfileSelectionHandsOff.mayIssueMenuOpen(plugin, player, session);
    }

    private boolean dispatchConfiguredCommands(Player player) {
        return dispatchFirstConfiguredCommand(player);
    }

    private boolean dispatchFirstConfiguredCommand(Player player) {
        PlayerSession session = plugin.getSessionManager().getSession(player);
        if (session.isMenuDetected()) {
            return false;
        }
        if (!session.tryConsumeConsoleOpen()) {
            return false;
        }
        for (String template : plugin.getPluginConfig().getMmoMenuOpenCommands()) {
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
            plugin.getDiagnosticLogger().info("Apertura unica /" + command + " -> " + ok);
            session.markMmoMenuOpenIssued();
            return ok;
        }
        return false;
    }

    public boolean tryOpenApiOnly(Player player, PlayerSession session, String reason) {
        if (!player.isOnline()) {
            return false;
        }
        session = plugin.getSessionManager().getSession(player);
        synchronized (session.menuOpenMonitor()) {
            if (!ProfileSelectionHandsOff.mayIssueMenuOpen(plugin, player, session)) {
                return false;
            }
            boolean apiOk = invokeProviderOpen(player);
            if (apiOk) {
                plugin.getDiagnosticLogger().info("Apertura API MMOProfiles (" + reason + ") para " + player.getName());
            }
            return apiOk;
        }
    }

    private boolean invokeProviderOpen(Player player) {
        if (!shouldOpenMenu(player, plugin.getSessionManager().getSession(player))) {
            return false;
        }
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