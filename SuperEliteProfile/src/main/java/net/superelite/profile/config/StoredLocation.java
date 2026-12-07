package net.superelite.profile.config;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;

import java.util.Optional;

public final class StoredLocation {

    private final String world;
    private final double x;
    private final double y;
    private final double z;
    private final float yaw;
    private final float pitch;

    public StoredLocation(String world, double x, double y, double z, float yaw, float pitch) {
        this.world = world;
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        this.pitch = pitch;
    }

    public static Optional<StoredLocation> fromSection(ConfigurationSection section) {
        if (section == null || !section.isSet("world")) {
            return Optional.empty();
        }
        String worldName = section.getString("world");
        if (worldName == null || worldName.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(new StoredLocation(
                worldName,
                section.getDouble("x"),
                section.getDouble("y"),
                section.getDouble("z"),
                (float) section.getDouble("yaw"),
                (float) section.getDouble("pitch")
        ));
    }

    public void write(ConfigurationSection section) {
        section.set("world", world);
        section.set("x", x);
        section.set("y", y);
        section.set("z", z);
        section.set("yaw", yaw);
        section.set("pitch", pitch);
    }

    public Optional<Location> toBukkitLocation() {
        World bukkitWorld = Bukkit.getWorld(world);
        if (bukkitWorld == null) {
            return Optional.empty();
        }
        return Optional.of(new Location(bukkitWorld, x, y, z, yaw, pitch));
    }

    public String getWorld() {
        return world;
    }

  public String format() {
        return world + " @ " + x + ", " + y + ", " + z + " (yaw=" + yaw + ", pitch=" + pitch + ")";
    }
}