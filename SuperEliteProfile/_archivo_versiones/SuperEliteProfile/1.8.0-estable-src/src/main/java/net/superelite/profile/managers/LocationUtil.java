package net.superelite.profile.managers;

import org.bukkit.Location;
import org.bukkit.entity.Player;

public final class LocationUtil {

    private LocationUtil() {
    }

    public static void snapIfDrifted(Player player, Location anchor, double maxDistance) {
        if (!player.getWorld().equals(anchor.getWorld())) {
            player.teleportAsync(anchor);
            return;
        }
        if (player.getLocation().distanceSquared(anchor) > maxDistance * maxDistance) {
            player.teleportAsync(anchor);
        }
    }
}