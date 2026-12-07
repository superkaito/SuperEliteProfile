package net.superelite.profile.utils;

import net.superelite.profile.SuperEliteProfile;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

public final class Messages {

    private Messages() {
    }

    public static void send(SuperEliteProfile plugin, CommandSender sender, String key) {
        sender.sendMessage(color(plugin.getPluginConfig().message(key)));
    }

    public static void sendRaw(CommandSender sender, String text) {
        sender.sendMessage(color(text));
    }

    public static String color(String text) {
        return ChatColor.translateAlternateColorCodes('&', text);
    }
}