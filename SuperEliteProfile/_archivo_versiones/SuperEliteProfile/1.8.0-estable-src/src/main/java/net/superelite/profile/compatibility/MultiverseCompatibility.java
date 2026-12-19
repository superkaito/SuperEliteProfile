package net.superelite.profile.compatibility;

import net.superelite.profile.SuperEliteProfile;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.nio.file.Files;

public final class MultiverseCompatibility {

    private MultiverseCompatibility() {
    }

    public static void checkAndWarn(SuperEliteProfile plugin) {
        if (!plugin.getPluginConfig().isMultiverseCompatibility()) {
            return;
        }
        Plugin multiverse = Bukkit.getPluginManager().getPlugin("Multiverse-Core");
        if (multiverse == null || !multiverse.isEnabled()) {
            return;
        }
        File configFile = new File(multiverse.getDataFolder(), "config.yml");
        if (!configFile.exists()) {
            return;
        }
        try {
            String content = Files.readString(configFile.toPath());
            if (content.contains("firstspawnoverride") && content.contains("true")) {
                plugin.getDiagnosticLogger().warn(
                        "Multiverse-Core tiene firstspawnoverride activo; puede interferir con teletransportes iniciales"
                );
            }
        } catch (Exception exception) {
            plugin.getDiagnosticLogger().debug("No se pudo leer config de Multiverse: " + exception.getMessage());
        }
    }
}