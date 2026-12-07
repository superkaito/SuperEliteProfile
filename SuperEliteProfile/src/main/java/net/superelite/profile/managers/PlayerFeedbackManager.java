package net.superelite.profile.managers;

import net.superelite.profile.SuperEliteProfile;
import net.superelite.profile.utils.Messages;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.Locale;
import java.util.Optional;

public final class PlayerFeedbackManager {

    private final SuperEliteProfile plugin;

    public PlayerFeedbackManager(SuperEliteProfile plugin) {
        this.plugin = plugin;
    }

    public void authentication(Player player) {
        play(player, "authentication");
        title(player, "authentication");
        message(player, "authentication", null);
    }

    public void selectionTeleport(Player player) {
        play(player, "selection-teleport");
        title(player, "selection-teleport");
        message(player, "selection-teleport", null);
    }

    public void menuDetected(Player player) {
        play(player, "menu-detected");
        title(player, "menu-detected");
        message(player, "menu-detected", null);
    }

    public void profileSelected(Player player, String profileName) {
        play(player, "profile-selected");
        title(player, "profile-selected", profileName);
        message(player, "profile-selected", profileName);
    }

    public void profileReady(Player player, String profileName) {
        play(player, "profile-ready");
        title(player, "profile-ready", profileName);
        message(player, "profile-ready", profileName);
    }

    public void lobbyTeleport(Player player) {
        play(player, "lobby-teleport");
        title(player, "lobby-teleport");
        message(player, "lobby-teleport", null);
    }

    public void completed(Player player) {
        play(player, "completed");
        title(player, "completed");
        message(player, "completed", null);
    }

    private void play(Player player, String key) {
        if (!plugin.getPluginConfig().isFeedbackEnabled()
                || !plugin.getPluginConfig().isFeedbackSoundsEnabled()) {
            return;
        }
        Optional<Sound> sound = parseSound(plugin.getPluginConfig().getFeedbackSound(key));
        if (sound.isEmpty()) {
            return;
        }
        Location at = player.getLocation();
        player.playSound(
                at,
                sound.get(),
                plugin.getPluginConfig().getFeedbackVolume(),
                plugin.getPluginConfig().getFeedbackPitch()
        );
    }

    private void title(Player player, String key) {
        title(player, key, null);
    }

    private void title(Player player, String key, String profileName) {
        if (!plugin.getPluginConfig().isFeedbackEnabled()
                || !plugin.getPluginConfig().isFeedbackTitlesEnabled()) {
            return;
        }
        String title = plugin.getPluginConfig().getFeedbackTitleLine(key, "title");
        String subtitle = plugin.getPluginConfig().getFeedbackTitleLine(key, "subtitle");
        if (profileName != null) {
            if (title != null) {
                title = title.replace("%profile%", profileName);
            }
            if (subtitle != null) {
                subtitle = subtitle.replace("%profile%", profileName);
            }
        }
        if ((title == null || title.isBlank()) && (subtitle == null || subtitle.isBlank())) {
            return;
        }
        player.sendTitle(
                Messages.color(title == null ? "" : title),
                Messages.color(subtitle == null ? "" : subtitle),
                10, 50, 20
        );
    }

    private void message(Player player, String key, String profileName) {
        if (!plugin.getPluginConfig().isFeedbackEnabled()
                || !plugin.getPluginConfig().isFeedbackChatEnabled()) {
            return;
        }
        String template = plugin.getPluginConfig().getFeedbackChatMessage(key);
        if (template == null || template.isBlank()) {
            return;
        }
        if (profileName != null) {
            template = template.replace("%profile%", profileName);
        }
        player.sendMessage(Messages.color(plugin.getPluginConfig().getPrefix() + template));
    }

    private Optional<Sound> parseSound(String name) {
        if (name == null || name.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(Sound.valueOf(name.trim().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException exception) {
            plugin.getDiagnosticLogger().debug("Sonido invalido en config: " + name);
            return Optional.empty();
        }
    }
}
