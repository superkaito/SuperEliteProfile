package net.superelite.profile.commands;

import net.superelite.profile.SuperEliteProfile;
import net.superelite.profile.managers.ProfileSelectionGate;
import net.superelite.profile.models.PlayerSession;
import net.superelite.profile.utils.Messages;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public final class SuperEliteProfileCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUBCOMMANDS = Arrays.asList(
            "setspawn", "spawn", "removespawn",
            "setlobby", "lobby", "removelobby",
            "reload", "status", "reset", "debug", "forceentry"
    );

    private final SuperEliteProfile plugin;

    public SuperEliteProfileCommand(SuperEliteProfile plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("supereliteprofile.admin")) {
            Messages.send(plugin, sender, "no-permission");
            return true;
        }
        if (args.length == 0) {
            Messages.sendRaw(sender, "&bSuperEliteProfile &7- usa /supereliteprofile <subcomando>");
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "setspawn" -> {
                if (!(sender instanceof Player player)) {
                    Messages.sendRaw(sender, "Solo jugadores.");
                    return true;
                }
                plugin.getPluginConfig().setSelectionLocation(player.getLocation());
                Messages.send(plugin, sender, "spawn-set");
            }
            case "spawn" -> {
                var location = plugin.getPluginConfig().getSelectionLocation();
                if (location.isEmpty()) {
                    Messages.send(plugin, sender, "spawn-missing");
                } else {
                    Messages.sendRaw(sender, plugin.getPluginConfig().getPrefix() + location.get().format());
                }
            }
            case "removespawn" -> {
                plugin.getPluginConfig().removeSelectionLocation();
                Messages.send(plugin, sender, "spawn-removed");
            }
            case "setlobby" -> {
                if (!(sender instanceof Player player)) {
                    Messages.sendRaw(sender, "Solo jugadores.");
                    return true;
                }
                plugin.getPluginConfig().setLobbyLocation(player.getLocation());
                Messages.send(plugin, sender, "lobby-set");
            }
            case "lobby" -> {
                var location = plugin.getPluginConfig().getLobbyLocation();
                if (location.isEmpty()) {
                    Messages.send(plugin, sender, "lobby-missing");
                } else {
                    Messages.sendRaw(sender, plugin.getPluginConfig().getPrefix() + location.get().format());
                }
            }
            case "removelobby" -> {
                plugin.getPluginConfig().removeLobbyLocation();
                Messages.send(plugin, sender, "lobby-removed");
            }
            case "reload" -> {
                plugin.reloadPluginConfig();
                plugin.getNLoginIntegration().refreshApi();
                plugin.getMmoProfilesIntegration().refreshProvider();
                Messages.send(plugin, sender, "reload-success");
            }
            case "status" -> handleStatus(sender, args);
            case "reset" -> handleReset(sender, args);
            case "debug" -> handleDebug(sender, args);
            case "forceentry" -> handleForceEntry(sender, args);
            default -> Messages.sendRaw(sender, "Subcomando desconocido.");
        }
        return true;
    }

    private void handleStatus(CommandSender sender, String[] args) {
        Player target = resolvePlayer(sender, args, 1);
        if (target == null) {
            return;
        }
        PlayerSession session = plugin.getSessionManager().getSession(target);
        boolean nloginAuth = plugin.getNLoginIntegration().isPlayerAuthenticated(target);
        String message = plugin.getPluginConfig().message("status")
                .replace("%player%", target.getName())
                .replace("%state%", session.getState().name());
        Messages.sendRaw(sender, message);
        Messages.sendRaw(sender, plugin.getPluginConfig().getPrefix()
                + "&7nLogin autenticado: &f" + nloginAuth
                + " &7| API nLogin: &f" + plugin.getNLoginIntegration().isAvailable());
        Messages.sendRaw(sender, plugin.getPluginConfig().getPrefix()
                + "&7MMOProfiles API: &f" + plugin.getMmoProfilesIntegration().isAvailable()
                + " &7| Perfil: &f" + plugin.getMmoProfilesIntegration().describeCurrentProfile(target));
        Messages.sendRaw(sender, plugin.getPluginConfig().getPrefix()
                + "&7UUID lista: &f" + session.getProfileListUuid()
                + " &7| Seleccion sesion: &f" + session.getSelectedProfileName());
        boolean gate = ProfileSelectionGate.isActive(plugin, target, session);
        Messages.sendRaw(sender, plugin.getPluginConfig().getPrefix()
                + "&7Gate seleccion: &f" + gate
                + " &7| gateLocked: &f" + session.isProfileGateLocked()
                + " &7| lock-player: &f" + plugin.getPluginConfig().isLockPlayer()
                + " &7| v&f" + plugin.getDescription().getVersion());
    }

    private void handleReset(CommandSender sender, String[] args) {
        Player target = resolvePlayer(sender, args, 1);
        if (target == null) {
            return;
        }
        plugin.getSessionManager().reset(target);
        String message = plugin.getPluginConfig().message("reset-done").replace("%player%", target.getName());
        Messages.sendRaw(sender, message);
    }

    private void handleDebug(CommandSender sender, String[] args) {
        Player target = resolvePlayer(sender, args, 1);
        if (target == null) {
            return;
        }
        PlayerSession session = plugin.getSessionManager().getSession(target);
        plugin.getDiagnosticLogger().dumpSession(target, session);
        Messages.sendRaw(sender, plugin.getPluginConfig().getPrefix()
                + "&7Diagnostico enviado al log de consola para &f" + target.getName());
    }

    private void handleForceEntry(CommandSender sender, String[] args) {
        Player target = resolvePlayer(sender, args, 1);
        if (target == null) {
            return;
        }
        if (!plugin.getServerEntryManager().isProfileAvailable(target)) {
            String fail = plugin.getPluginConfig().message("force-entry-fail")
                    .replace("%reason%", "perfil no cargado");
            Messages.sendRaw(sender, fail);
            return;
        }
        plugin.getServerEntryManager().beginEntry(target, true);
        String ok = plugin.getPluginConfig().message("force-entry-done").replace("%player%", target.getName());
        Messages.sendRaw(sender, ok);
    }

    private Player resolvePlayer(CommandSender sender, String[] args, int index) {
        if (args.length <= index) {
            if (sender instanceof Player self) {
                return self;
            }
            Messages.send(plugin, sender, "player-not-found");
            return null;
        }
        Player target = Bukkit.getPlayerExact(args[index]);
        if (target == null) {
            Messages.send(plugin, sender, "player-not-found");
        }
        return target;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("supereliteprofile.admin")) {
            return List.of();
        }
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            List<String> matches = new ArrayList<>();
            for (String sub : SUBCOMMANDS) {
                if (sub.startsWith(prefix)) {
                    matches.add(sub);
                }
            }
            return matches;
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("status")
                || args[0].equalsIgnoreCase("reset")
                || args[0].equalsIgnoreCase("debug")
                || args[0].equalsIgnoreCase("forceentry"))) {
            String prefix = args[1].toLowerCase(Locale.ROOT);
            List<String> names = new ArrayList<>();
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (player.getName().toLowerCase(Locale.ROOT).startsWith(prefix)) {
                    names.add(player.getName());
                }
            }
            return names;
        }
        return List.of();
    }
}