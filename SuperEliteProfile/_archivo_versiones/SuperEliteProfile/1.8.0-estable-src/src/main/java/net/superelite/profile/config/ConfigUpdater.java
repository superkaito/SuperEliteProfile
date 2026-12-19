package net.superelite.profile.config;

import net.superelite.profile.SuperEliteProfile;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;

/**
 * Al actualizar el JAR, fusiona claves nuevas del config por defecto y migra valores obsoletos
 * sin sobrescribir ubicaciones ni mensajes personalizados.
 */
public final class ConfigUpdater {

    public static final int CURRENT_CONFIG_VERSION = 7;

    private ConfigUpdater() {
    }

    public static void sync(SuperEliteProfile plugin) {
        plugin.saveDefaultConfig();
        FileConfiguration live = plugin.getConfig();
        YamlConfiguration defaults = loadDefaults(plugin);
        if (defaults == null) {
            return;
        }

        boolean changed = mergeMissing(live, defaults, "");
        changed |= migrate(plugin, live);
        changed |= migrateMenuAutomation(live);
        if (changed) {
            live.set("config-version", CURRENT_CONFIG_VERSION);
            plugin.saveConfig();
            plugin.getLogger().info("[SuperEliteProfile] config.yml sincronizado automaticamente "
                    + "(version " + CURRENT_CONFIG_VERSION + "). No hace falta copiarlo a mano.");
        }
    }

    private static YamlConfiguration loadDefaults(SuperEliteProfile plugin) {
        try (InputStream stream = plugin.getResource("config.yml")) {
            if (stream == null) {
                return null;
            }
            return YamlConfiguration.loadConfiguration(new InputStreamReader(stream, StandardCharsets.UTF_8));
        } catch (Throwable throwable) {
            plugin.getLogger().log(Level.WARNING, "No se pudo leer config.yml del JAR", throwable);
            return null;
        }
    }

    private static boolean mergeMissing(FileConfiguration target, ConfigurationSection defaults, String path) {
        boolean changed = false;
        for (String key : defaults.getKeys(false)) {
            String fullPath = path.isEmpty() ? key : path + "." + key;
            if (shouldSkipMerge(fullPath)) {
                continue;
            }
            if (defaults.isConfigurationSection(key)) {
                ConfigurationSection targetSection = target.getConfigurationSection(key);
                if (targetSection == null) {
                    targetSection = target.createSection(key);
                    changed = true;
                }
                changed |= mergeMissing(targetSection, defaults.getConfigurationSection(key), fullPath);
                continue;
            }
            if (!target.contains(fullPath)) {
                target.set(fullPath, defaults.get(key));
                changed = true;
            }
        }
        return changed;
    }

    private static boolean mergeMissing(ConfigurationSection target, ConfigurationSection defaults, String path) {
        boolean changed = false;
        for (String key : defaults.getKeys(false)) {
            String fullPath = path + "." + key;
            if (shouldSkipMerge(fullPath)) {
                continue;
            }
            if (defaults.isConfigurationSection(key)) {
                ConfigurationSection child = target.getConfigurationSection(key);
                if (child == null) {
                    child = target.createSection(key);
                    changed = true;
                }
                changed |= mergeMissing(child, defaults.getConfigurationSection(key), fullPath);
                continue;
            }
            if (!target.contains(key)) {
                target.set(key, defaults.get(key));
                changed = true;
            }
        }
        return changed;
    }

    private static boolean shouldSkipMerge(String fullPath) {
        String lower = fullPath.toLowerCase(Locale.ROOT);
        return lower.equals("profile-selection.location")
                || lower.equals("lobby.location")
                || lower.startsWith("profile-selection.location.")
                || lower.startsWith("lobby.location.");
    }

    private static boolean migrate(SuperEliteProfile plugin, FileConfiguration config) {
        int version = config.getInt("config-version", 0);
        boolean changed = false;
        if (version < CURRENT_CONFIG_VERSION) {
            changed |= migrateMenuAutomation(config);
            if (config.getBoolean("settings.inventory-trace", false)) {
                config.set("settings.inventory-trace", false);
                changed = true;
            }
            plugin.getLogger().info("[SuperEliteProfile] Migracion de config "
                    + version + " -> " + CURRENT_CONFIG_VERSION);
        }
        return changed;
    }

    static boolean migrateMenuAutomation(FileConfiguration config) {
        boolean changed = false;

        String handsOffPath = "settings.profile-selection.hands-off-mmoprofiles-gui";
        if (!config.contains(handsOffPath)) {
            config.set(handsOffPath, true);
            changed = true;
        }

        String maxPath = "settings.profile-selection.mmo-menu-open.max-attempts";
        int maxAttempts = config.getInt(maxPath, 5);
        if (maxAttempts > 1) {
            config.set(maxPath, 1);
            changed = true;
        }

        String fallbackOnlyPath = "settings.profile-selection.mmo-menu-open.fallback-only";
        if (!config.contains(fallbackOnlyPath)) {
            config.set(fallbackOnlyPath, true);
            changed = true;
        }

        String singleOpenPath = "settings.profile-selection.mmo-menu-open.single-open-delay-ticks";
        if (!config.contains(singleOpenPath)) {
            config.set(singleOpenPath, 20);
            changed = true;
        }

        String fallbackDelayPath = "settings.profile-selection.mmo-menu-open.fallback-delay-ticks";
        if (!config.contains(fallbackDelayPath)
                || config.getInt(fallbackDelayPath, 0) < 40) {
            config.set(fallbackDelayPath, 80);
            changed = true;
        }

        String pulsesPath = "settings.profile-selection.menu-readiness.preparation-pulse-ticks";
        List<Integer> pulses = config.getIntegerList(pulsesPath);
        if (pulses == null || pulses.isEmpty() || isLegacyAggressivePulses(pulses)) {
            config.set(pulsesPath, List.of(20, 60));
            changed = true;
        } else {
            List<Integer> sanitized = sanitizePulseList(pulses);
            if (!sanitized.equals(pulses)) {
                config.set(pulsesPath, sanitized);
                changed = true;
            }
        }

        return changed;
    }

    static boolean isLegacyAggressivePulses(List<Integer> pulses) {
        if (pulses.size() >= 4 && pulses.get(0) != null && pulses.get(0) <= 10) {
            return true;
        }
        for (Integer tick : pulses) {
            if (tick != null && tick < 15) {
                return true;
            }
        }
        return false;
    }

    static List<Integer> sanitizePulseList(List<Integer> pulses) {
        List<Integer> result = new ArrayList<>();
        for (Integer tick : pulses) {
            if (tick == null || tick < 15) {
                continue;
            }
            result.add(tick);
            if (result.size() >= 3) {
                break;
            }
        }
        if (result.isEmpty()) {
            return List.of(20, 60);
        }
        return result;
    }
}