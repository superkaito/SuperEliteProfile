package net.superelite.profile.config;

import net.superelite.profile.SuperEliteProfile;
import org.bukkit.Location;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public final class PluginConfig {

    private final SuperEliteProfile plugin;

    private boolean pluginEnabled;
    private boolean debug;
    private boolean inventoryTrace;
    private boolean authenticationEnabled;
    private boolean profileSelectionEnabled;
    private boolean lockPlayer;
    private boolean menuDetectionEnabled;
    private int menuDetectionTimeoutTicks;
    private List<String> menuTitleKeywords;
    private boolean menuReadinessEnabled;
    private long[] menuPreparationPulseTicks;
    private boolean mmoMenuOpenEnabled;
    private List<String> mmoMenuOpenCommands;
    private int mmoMenuOpenMaxAttempts;
    private boolean mmoMenuOpenFallbackOnly;
    private int mmoMenuFallbackDelayTicks;
    private boolean handsOffMmoProfilesGui;
    private int mmoMenuSingleOpenDelayTicks;
    private boolean serverEntryEnabled;
    private boolean teleportToLobby;
    private int maxRetries;
    private int retryDelayTicks;
    private double teleportTolerance;
    private boolean recoveryEnabled;
    private boolean returnToSelectionOnDisplace;
    private boolean keepLockedOnError;
    private int profileLoadTimeoutTicks;
    private boolean nloginCompatibility;
    private boolean mmoprofilesCompatibility;
    private boolean multiverseCompatibility;
    private int lockReapplyIntervalTicks;
    private boolean snapBackToSelection;
    private boolean cancelForeignTeleports;
    private double selectionLockRadius;
    private boolean cleanupOnQuit;
    private List<String> allowedCommands;

    private boolean selectionLocationEnabled;
    private Optional<StoredLocation> selectionLocation = Optional.empty();
    private boolean lobbyEnabled;
    private Optional<StoredLocation> lobbyLocation = Optional.empty();

    private String prefix;

    private boolean feedbackEnabled;
    private boolean feedbackSoundsEnabled;
    private float feedbackVolume;
    private float feedbackPitch;
    private boolean feedbackTitlesEnabled;
    private boolean feedbackChatEnabled;

    public PluginConfig(SuperEliteProfile plugin) {
        this.plugin = plugin;
    }

    public void load() {
        FileConfiguration config = plugin.getConfig();

        pluginEnabled = config.getBoolean("settings.enabled", true);
        debug = config.getBoolean("settings.debug", false);
        inventoryTrace = config.getBoolean("settings.inventory-trace", false);
        authenticationEnabled = config.getBoolean("settings.authentication.enabled", true);
        profileSelectionEnabled = config.getBoolean("settings.profile-selection.enabled", true)
                && config.getBoolean("profile-selection.enabled", true);
        lockPlayer = config.getBoolean("settings.profile-selection.lock-player", true);
        menuDetectionEnabled = config.getBoolean("settings.profile-selection.menu-detection.enabled", true);
        menuDetectionTimeoutTicks = Math.max(20, config.getInt("settings.profile-selection.menu-detection.timeout-ticks", 200));
        menuTitleKeywords = lower(config.getStringList("settings.profile-selection.menu-detection.inventory-title-keywords"));
        menuReadinessEnabled = config.getBoolean("settings.profile-selection.menu-readiness.enabled", true);
        List<Integer> configuredPulses =
                config.getIntegerList("settings.profile-selection.menu-readiness.preparation-pulse-ticks");
        List<Integer> safePulses = ConfigUpdater.sanitizePulseList(
                configuredPulses == null || configuredPulses.isEmpty() ? List.of(20, 60) : configuredPulses);
        menuPreparationPulseTicks = safePulses.stream().mapToLong(Integer::longValue).toArray();

        mmoMenuOpenEnabled = config.getBoolean("settings.profile-selection.mmo-menu-open.enabled", true);
        mmoMenuOpenCommands = config.getStringList("settings.profile-selection.mmo-menu-open.console-commands");
        if (mmoMenuOpenCommands.isEmpty()) {
            mmoMenuOpenCommands = List.of("mmoprofiles open {player}");
        }
        int rawMaxAttempts = config.getInt("settings.profile-selection.mmo-menu-open.max-attempts", 1);
        mmoMenuOpenMaxAttempts = Math.min(Math.max(1, rawMaxAttempts), 2);
        mmoMenuOpenFallbackOnly =
                config.getBoolean("settings.profile-selection.mmo-menu-open.fallback-only", true);
        mmoMenuFallbackDelayTicks = Math.max(40,
                config.getInt("settings.profile-selection.mmo-menu-open.fallback-delay-ticks", 80));
        handsOffMmoProfilesGui =
                config.getBoolean("settings.profile-selection.hands-off-mmoprofiles-gui", true);
        mmoMenuSingleOpenDelayTicks = Math.max(10,
                config.getInt("settings.profile-selection.mmo-menu-open.single-open-delay-ticks", 20));

        serverEntryEnabled = config.getBoolean("settings.server-entry.enabled", true);
        teleportToLobby = config.getBoolean("settings.server-entry.teleport-to-lobby", true);
        maxRetries = Math.max(1, config.getInt("settings.server-entry.max-retries", 3));
        retryDelayTicks = Math.max(1, config.getInt("settings.server-entry.retry-delay-ticks", 10));
        teleportTolerance = config.getDouble("settings.server-entry.teleport-verification-tolerance", 2.0);

        recoveryEnabled = config.getBoolean("settings.recovery.enabled", true);
        returnToSelectionOnDisplace = config.getBoolean("settings.recovery.return-to-selection-on-displace", false);
        keepLockedOnError = config.getBoolean("settings.recovery.keep-player-locked-on-error", true);
        profileLoadTimeoutTicks = Math.max(100, config.getInt("settings.recovery.profile-load-timeout-ticks", 6000));

        nloginCompatibility = config.getBoolean("settings.compatibility.nlogin", true);
        mmoprofilesCompatibility = config.getBoolean("settings.compatibility.mmoprofiles", true);
        multiverseCompatibility = config.getBoolean("settings.compatibility.multiverse", true);

        lockReapplyIntervalTicks = Math.max(1, config.getInt("settings.lock.reapply-interval-ticks", 5));
        snapBackToSelection = config.getBoolean("settings.lock.snap-back-to-selection", true);
        cancelForeignTeleports = config.getBoolean("settings.lock.cancel-foreign-teleports", true);
        selectionLockRadius = Math.max(4.0, config.getDouble("settings.lock.selection-radius", 48.0));
        cleanupOnQuit = config.getBoolean("settings.disconnect.cleanup-on-quit", true);

        allowedCommands = lower(config.getStringList("allowed-commands"));
        for (String builtin : List.of("server", "lobby", "hub", "spawn", "leave")) {
            if (!allowedCommands.contains(builtin)) {
                allowedCommands.add(builtin);
            }
        }

        selectionLocationEnabled = config.getBoolean("profile-selection.enabled", true);
        selectionLocation = StoredLocation.fromSection(config.getConfigurationSection("profile-selection.location"));

        lobbyEnabled = config.getBoolean("lobby.enabled", true);
        lobbyLocation = StoredLocation.fromSection(config.getConfigurationSection("lobby.location"));

        prefix = config.getString("messages.prefix", "&8[&bSuperEliteProfile&8] &7");

        feedbackEnabled = config.getBoolean("settings.feedback.enabled", true);
        feedbackSoundsEnabled = config.getBoolean("settings.feedback.sounds.enabled", true);
        feedbackVolume = (float) config.getDouble("settings.feedback.volume", 1.0);
        feedbackPitch = (float) config.getDouble("settings.feedback.pitch", 1.0);
        feedbackTitlesEnabled = config.getBoolean("settings.feedback.titles.enabled", true);
        feedbackChatEnabled = config.getBoolean("settings.feedback.chat.enabled", true);
    }

    private static List<String> lower(List<String> input) {
        List<String> result = new ArrayList<>();
        for (String value : input) {
            result.add(value.toLowerCase(Locale.ROOT));
        }
        return result;
    }

    public void setSelectionLocation(Location location) {
        selectionLocation = Optional.of(new StoredLocation(
                location.getWorld().getName(),
                location.getX(),
                location.getY(),
                location.getZ(),
                location.getYaw(),
                location.getPitch()
        ));
        selectionLocationEnabled = true;
        FileConfiguration config = plugin.getConfig();
        config.set("profile-selection.enabled", true);
        StoredLocation stored = selectionLocation.orElseThrow();
        var section = config.getConfigurationSection("profile-selection.location");
        if (section == null) {
            section = config.createSection("profile-selection.location");
        }
        stored.write(section);
        plugin.saveConfig();
        load();
    }

    public void removeSelectionLocation() {
        selectionLocation = Optional.empty();
        FileConfiguration config = plugin.getConfig();
        config.set("profile-selection.location", null);
        plugin.saveConfig();
        load();
    }

    public void setLobbyLocation(Location location) {
        lobbyLocation = Optional.of(new StoredLocation(
                location.getWorld().getName(),
                location.getX(),
                location.getY(),
                location.getZ(),
                location.getYaw(),
                location.getPitch()
        ));
        lobbyEnabled = true;
        FileConfiguration config = plugin.getConfig();
        config.set("lobby.enabled", true);
        StoredLocation stored = lobbyLocation.orElseThrow();
        var section = config.getConfigurationSection("lobby.location");
        if (section == null) {
            section = config.createSection("lobby.location");
        }
        stored.write(section);
        plugin.saveConfig();
        load();
    }

    public void removeLobbyLocation() {
        lobbyLocation = Optional.empty();
        FileConfiguration config = plugin.getConfig();
        config.set("lobby.location", null);
        plugin.saveConfig();
        load();
    }

    public boolean isPluginEnabled() {
        return pluginEnabled;
    }

    public boolean isDebug() {
        return debug;
    }

    public boolean isInventoryTrace() {
        return inventoryTrace;
    }

    public boolean isAuthenticationEnabled() {
        return authenticationEnabled;
    }

    public boolean isProfileSelectionEnabled() {
        return profileSelectionEnabled;
    }

    public boolean isLockPlayer() {
        return lockPlayer;
    }

    public boolean isMenuDetectionEnabled() {
        return menuDetectionEnabled;
    }

    public int getMenuDetectionTimeoutTicks() {
        return menuDetectionTimeoutTicks;
    }

    public List<String> getMenuTitleKeywords() {
        return menuTitleKeywords;
    }

    public boolean isMenuReadinessEnabled() {
        return menuReadinessEnabled;
    }

    public long[] getMenuPreparationPulseTicks() {
        return menuPreparationPulseTicks;
    }

    public boolean isMmoMenuOpenEnabled() {
        return mmoMenuOpenEnabled;
    }

    public List<String> getMmoMenuOpenCommands() {
        return mmoMenuOpenCommands;
    }

    public int getMmoMenuOpenMaxAttempts() {
        return mmoMenuOpenMaxAttempts;
    }

    public boolean isMmoMenuOpenFallbackOnly() {
        return mmoMenuOpenFallbackOnly;
    }

    public int getMmoMenuFallbackDelayTicks() {
        return mmoMenuFallbackDelayTicks;
    }

    public boolean isHandsOffMmoProfilesGui() {
        return handsOffMmoProfilesGui;
    }

    public int getMmoMenuSingleOpenDelayTicks() {
        return mmoMenuSingleOpenDelayTicks;
    }

    public boolean isServerEntryEnabled() {
        return serverEntryEnabled;
    }

    public boolean isTeleportToLobby() {
        return teleportToLobby;
    }

    public int getMaxRetries() {
        return maxRetries;
    }

    public int getRetryDelayTicks() {
        return retryDelayTicks;
    }

    public double getTeleportTolerance() {
        return teleportTolerance;
    }

    public boolean isRecoveryEnabled() {
        return recoveryEnabled;
    }

    public boolean isReturnToSelectionOnDisplace() {
        return recoveryEnabled && returnToSelectionOnDisplace;
    }

    public boolean isKeepLockedOnError() {
        return keepLockedOnError;
    }

    public int getProfileLoadTimeoutTicks() {
        return profileLoadTimeoutTicks;
    }

    public boolean isNloginCompatibility() {
        return nloginCompatibility;
    }

    public boolean isMmoprofilesCompatibility() {
        return mmoprofilesCompatibility;
    }

    public boolean isMultiverseCompatibility() {
        return multiverseCompatibility;
    }

    public int getLockReapplyIntervalTicks() {
        return lockReapplyIntervalTicks;
    }

    public boolean isSnapBackToSelection() {
        return snapBackToSelection;
    }

    public boolean isCancelForeignTeleports() {
        return cancelForeignTeleports;
    }

    public double getSelectionLockRadius() {
        return selectionLockRadius;
    }

    public boolean isCleanupOnQuit() {
        return cleanupOnQuit;
    }

    public List<String> getAllowedCommands() {
        return allowedCommands;
    }

    public boolean isSelectionLocationEnabled() {
        return selectionLocationEnabled;
    }

    public Optional<StoredLocation> getSelectionLocation() {
        return selectionLocation;
    }

    public boolean isLobbyEnabled() {
        return lobbyEnabled;
    }

    public Optional<StoredLocation> getLobbyLocation() {
        return lobbyLocation;
    }

    public String getPrefix() {
        return prefix;
    }

    public String message(String key) {
        return prefix + plugin.getConfig().getString("messages." + key, key);
    }

    public boolean isProfileInventoryTitle(String title) {
        if (title == null || title.isBlank()) {
            return false;
        }
        String lower = title.toLowerCase(Locale.ROOT);
        for (String keyword : menuTitleKeywords) {
            if (lower.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    public boolean isLikelyMenuInventoryTitle(String title) {
        if (isProfileInventoryTitle(title)) {
            return true;
        }
        if (title == null || title.isBlank()) {
            return false;
        }
        String lower = title.toLowerCase(Locale.ROOT);
        return lower.contains("menu") || lower.contains("select") || lower.contains("perfil");
    }

    public boolean isFeedbackEnabled() {
        return feedbackEnabled;
    }

    public boolean isFeedbackSoundsEnabled() {
        return feedbackSoundsEnabled;
    }

    public float getFeedbackVolume() {
        return feedbackVolume;
    }

    public float getFeedbackPitch() {
        return feedbackPitch;
    }

    public boolean isFeedbackTitlesEnabled() {
        return feedbackTitlesEnabled;
    }

    public boolean isFeedbackChatEnabled() {
        return feedbackChatEnabled;
    }

    public String getFeedbackSound(String eventKey) {
        return plugin.getConfig().getString("settings.feedback.sounds." + eventKey, "");
    }

    public String getFeedbackTitleLine(String eventKey, String line) {
        return plugin.getConfig().getString("settings.feedback.titles." + eventKey + "." + line, "");
    }

    public String getFeedbackChatMessage(String eventKey) {
        return plugin.getConfig().getString("settings.feedback.chat." + eventKey, "");
    }

    public boolean isCommandAllowed(String rawMessage) {
        String label = commandLabel(rawMessage);
        if (label.isEmpty()) {
            return false;
        }
        for (String allowed : allowedCommands) {
            if (label.equals(allowed) || label.startsWith(allowed + ":")) {
                return true;
            }
        }
        return false;
    }

    public boolean isLeaveOrProxyCommand(String rawMessage) {
        String label = commandLabel(rawMessage);
        if (label.isEmpty()) {
            return false;
        }
        return label.equals("server")
                || label.equals("lobby")
                || label.equals("hub")
                || label.equals("spawn")
                || label.equals("leave")
                || label.equals("gserver")
                || label.endsWith(":server");
    }

    private static String commandLabel(String rawMessage) {
        if (rawMessage == null || rawMessage.isBlank()) {
            return "";
        }
        String trimmed = rawMessage.startsWith("/") ? rawMessage.substring(1) : rawMessage;
        return trimmed.split("\\s+")[0].toLowerCase(Locale.ROOT);
    }
}