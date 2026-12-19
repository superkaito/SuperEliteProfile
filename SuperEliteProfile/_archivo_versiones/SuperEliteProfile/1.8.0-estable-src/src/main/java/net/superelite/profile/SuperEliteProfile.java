package net.superelite.profile;

import net.superelite.profile.commands.SuperEliteProfileCommand;
import net.superelite.profile.compatibility.MultiverseCompatibility;
import net.superelite.profile.config.ConfigUpdater;
import net.superelite.profile.config.PluginConfig;
import net.superelite.profile.integration.mmoprofiles.MMOProfilesIntegration;
import net.superelite.profile.integration.nlogin.NLoginIntegration;
import net.superelite.profile.listeners.InventoryTraceListener;
import net.superelite.profile.listeners.MythicLibMenuLoopGuard;
import net.superelite.profile.listeners.PlayerConnectionListener;
import net.superelite.profile.listeners.PlayerLockListener;
import net.superelite.profile.managers.PlayerFeedbackManager;
import net.superelite.profile.managers.PlayerSessionManager;
import net.superelite.profile.managers.LockManager;
import net.superelite.profile.managers.ServerEntryManager;
import net.superelite.profile.teleport.TeleportService;
import net.superelite.profile.utils.DiagnosticLogger;
import org.bukkit.plugin.java.JavaPlugin;

public final class SuperEliteProfile extends JavaPlugin {

    private static SuperEliteProfile instance;

    private PluginConfig pluginConfig;
    private DiagnosticLogger diagnosticLogger;
    private NLoginIntegration nLoginIntegration;
    private MMOProfilesIntegration mmoProfilesIntegration;
    private PlayerSessionManager sessionManager;
    private ServerEntryManager serverEntryManager;
    private PlayerFeedbackManager feedbackManager;

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();
        ConfigUpdater.sync(this);
        this.pluginConfig = new PluginConfig(this);
        this.pluginConfig.load();
        this.diagnosticLogger = new DiagnosticLogger(this);

        if (!pluginConfig.isPluginEnabled()) {
            getLogger().warning("SuperEliteProfile is disabled in config.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        this.nLoginIntegration = new NLoginIntegration(this);
        this.mmoProfilesIntegration = new MMOProfilesIntegration(this);
        this.feedbackManager = new PlayerFeedbackManager(this);
        this.sessionManager = new PlayerSessionManager(this);
        this.serverEntryManager = new ServerEntryManager(this);
        this.sessionManager.getLockManager().startGlobalEnforcer();

        nLoginIntegration.register();
        mmoProfilesIntegration.register();

        getServer().getPluginManager().registerEvents(new PlayerConnectionListener(this), this);
        getServer().getPluginManager().registerEvents(new PlayerLockListener(this), this);
        InventoryTraceListener inventoryTrace = new InventoryTraceListener(this);
        getServer().getPluginManager().registerEvents(inventoryTrace, this);
        getServer().getPluginManager().registerEvents(new MythicLibMenuLoopGuard(this), this);
        getServer().getScheduler().runTaskLater(this, inventoryTrace::dumpWhenReady, 100L);

        MultiverseCompatibility.checkAndWarn(this);

        SuperEliteProfileCommand command = new SuperEliteProfileCommand(this);
        var pluginCommand = getCommand("supereliteprofile");
        if (pluginCommand != null) {
            pluginCommand.setExecutor(command);
            pluginCommand.setTabCompleter(command);
        }

        diagnosticLogger.info("SuperEliteProfile habilitado v" + getDescription().getVersion()
                + (pluginConfig.isHandsOffMmoProfilesGui() ? " [hands-off MMO GUI]" : ""));
        diagnosticLogger.logServiceStatus(nLoginIntegration.isAvailable(), mmoProfilesIntegration.isAvailable());
    }

    @Override
    public void onDisable() {
        if (sessionManager != null) {
            sessionManager.shutdown();
        }
        diagnosticLogger.info("SuperEliteProfile deshabilitado");
    }

    public void reloadPluginConfig() {
        reloadConfig();
        ConfigUpdater.sync(this);
        pluginConfig.load();
    }

    public static SuperEliteProfile getInstance() {
        return instance;
    }

    public PluginConfig getPluginConfig() {
        return pluginConfig;
    }

    public DiagnosticLogger getDiagnosticLogger() {
        return diagnosticLogger;
    }

    public NLoginIntegration getNLoginIntegration() {
        return nLoginIntegration;
    }

    public MMOProfilesIntegration getMmoProfilesIntegration() {
        return mmoProfilesIntegration;
    }

    public PlayerSessionManager getSessionManager() {
        return sessionManager;
    }

    public ServerEntryManager getServerEntryManager() {
        return serverEntryManager;
    }

    public LockManager getLockManager() {
        return sessionManager.getLockManager();
    }

    public TeleportService getTeleportService() {
        return sessionManager.getTeleportService();
    }

    public PlayerFeedbackManager getFeedbackManager() {
        return feedbackManager;
    }
}