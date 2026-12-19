package net.superelite.profile.managers;

import net.superelite.profile.SuperEliteProfile;
import net.superelite.profile.models.PlayerSession;
import net.superelite.profile.state.SessionState;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

public final class LockManager {

    private static final double FREEZE_MULTIPLIER = -1.0;

    private final SuperEliteProfile plugin;
    private final NamespacedKey movementKey;
    private final NamespacedKey jumpKey;
    private final NamespacedKey gravityKey;
    private final NamespacedKey flyingSpeedKey;

    private int globalEnforcerTaskId = -1;

    public LockManager(SuperEliteProfile plugin) {
        this.plugin = plugin;
        this.movementKey = new NamespacedKey(plugin, "freeze_movement");
        this.jumpKey = new NamespacedKey(plugin, "freeze_jump");
        this.gravityKey = new NamespacedKey(plugin, "freeze_gravity");
        this.flyingSpeedKey = new NamespacedKey(plugin, "freeze_fly_attr");
    }

    public void startGlobalEnforcer() {
        if (globalEnforcerTaskId != -1) {
            Bukkit.getScheduler().cancelTask(globalEnforcerTaskId);
        }
        globalEnforcerTaskId = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                PlayerSession session = plugin.getSessionManager().getSession(player);
                if (session.isAuthorizedTeleport()) {
                    continue;
                }
                if (!ProfileSelectionGate.isActive(plugin, player, session)) {
                    if (session.isMovementFreezeActive()) {
                        disengageMovement(player, session);
                    }
                    continue;
                }
                if (plugin.getPluginConfig().isHandsOffMmoProfilesGui()
                        && session.isInProfileSelectionPhase()) {
                    continue;
                }
                SessionState state = session.getState();
                if (state == SessionState.AUTHENTICATED && !session.isPreparingSelection()) {
                    plugin.getSessionManager().bootstrapSelectionIfNeeded(player, "gate-enforcer");
                }
                Location anchor = ProfileSelectionGate.resolveFreezeAnchor(plugin, session, player);
                session.setFreezeAnchor(anchor);
                if (!session.isProfileGateLocked()) {
                    session.setProfileGateLocked(true);
                }
                captureWalkSettings(player, session);
                session.setMovementFreezeActive(true);
                enforceFreeze(player, session);
            }
        }, 1L, 1L).getTaskId();
    }

    public void shutdown() {
        if (globalEnforcerTaskId != -1) {
            Bukkit.getScheduler().cancelTask(globalEnforcerTaskId);
            globalEnforcerTaskId = -1;
        }
    }

    public void engageMovement(Player player, PlayerSession session, Location anchor) {
        if (anchor != null) {
            session.setFreezeAnchor(anchor.clone());
        } else if (session.getFreezeAnchor() == null) {
            session.setFreezeAnchor(player.getLocation().clone());
        }
        captureWalkSettings(player, session);
        session.setMovementFreezeActive(true);
        if (ProfileSelectionGate.isActive(plugin, player, session)) {
            enforceFreeze(player, session);
        }
    }

    public void disengageMovement(Player player, PlayerSession session) {
        session.setMovementFreezeActive(false);
        restoreMovement(player, session);
    }

    /** Quita atributos de freeze para que la GUI de MMOProfiles acepte clics. */
    public void stripFreezeSideEffects(Player player, PlayerSession session) {
        removeTransientAttributeFreeze(player);
        if (session.getSavedWalkSpeed() == null) {
            session.setSavedWalkSpeed(player.getWalkSpeed());
        }
    }

    public void softenLockForProfileMenu(Player player, PlayerSession session) {
        if (!session.tryMarkProfileGuiLockSoftened()) {
            return;
        }
        removeTransientAttributeFreeze(player);
        if (session.getSavedWalkSpeed() != null) {
            player.setWalkSpeed(session.getSavedWalkSpeed());
        } else {
            player.setWalkSpeed(0.2f);
        }
        plugin.getDiagnosticLogger().debug("Freeze suavizado para GUI de perfiles: " + player.getName());
    }

    public void release(Player player) {
        PlayerSession session = plugin.getSessionManager().getSession(player);
        disengageMovement(player, session);
        session.clearFreezeAnchor();
    }

    public void syncMovement(Player player, PlayerSession session) {
        if (ProfileSelectionGate.isActive(plugin, player, session)) {
            enforceFreeze(player, session);
        }
    }

    public void applyLock(Player player, PlayerSession session) {
        engageMovement(player, session, session.getFreezeAnchor());
    }

    void enforceFreeze(Player player, PlayerSession session) {
        Location anchor = ProfileSelectionGate.resolveFreezeAnchor(plugin, session, player);
        session.setFreezeAnchor(anchor);

        GameMode mode = player.getGameMode();
        if (mode == GameMode.SPECTATOR || mode == GameMode.CREATIVE) {
            player.setGameMode(GameMode.ADVENTURE);
        }

        // No teleport de freeze: cierra o desincroniza la GUI de MMOProfiles (clics muertos).
        player.setVelocity(new Vector(0, 0, 0));
        player.setWalkSpeed(0.0f);
        player.setFlySpeed(0.0f);
        player.setAllowFlight(false);
        player.setFlying(false);
        player.setGliding(false);
        player.setSprinting(false);
        player.setSwimming(false);

        applyTransientAttributeFreeze(player);
    }

    private void applyTransientAttributeFreeze(Player player) {
        applyIfAbsent(player, Attribute.MOVEMENT_SPEED, movementKey);
        applyIfAbsent(player, Attribute.JUMP_STRENGTH, jumpKey);
        applyIfAbsent(player, Attribute.GRAVITY, gravityKey);
        applyIfAbsent(player, Attribute.FLYING_SPEED, flyingSpeedKey);
    }

    private void applyIfAbsent(Player player, Attribute attribute, NamespacedKey key) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null || instance.getModifier(key) != null) {
            return;
        }
        instance.addTransientModifier(new AttributeModifier(
                key,
                FREEZE_MULTIPLIER,
                AttributeModifier.Operation.MULTIPLY_SCALAR_1
        ));
    }

    private void removeTransientAttributeFreeze(Player player) {
        removeModifier(player, Attribute.MOVEMENT_SPEED, movementKey);
        removeModifier(player, Attribute.JUMP_STRENGTH, jumpKey);
        removeModifier(player, Attribute.GRAVITY, gravityKey);
        removeModifier(player, Attribute.FLYING_SPEED, flyingSpeedKey);
    }

    private void removeModifier(Player player, Attribute attribute, NamespacedKey key) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance != null && instance.getModifier(key) != null) {
            instance.removeModifier(key);
        }
    }

    private void captureWalkSettings(Player player, PlayerSession session) {
        if (session.getSavedWalkSpeed() == null) {
            session.setSavedWalkSpeed(player.getWalkSpeed());
        }
        if (session.getSavedFlySpeed() == null) {
            session.setSavedFlySpeed(player.getFlySpeed());
        }
    }

    private void restoreMovement(Player player, PlayerSession session) {
        removeTransientAttributeFreeze(player);

        if (session.getSavedWalkSpeed() != null) {
            player.setWalkSpeed(session.getSavedWalkSpeed());
        } else {
            player.setWalkSpeed(0.2f);
        }
        if (session.getSavedFlySpeed() != null) {
            player.setFlySpeed(session.getSavedFlySpeed());
        } else {
            player.setFlySpeed(0.1f);
        }

        session.setSavedWalkSpeed(null);
        session.setSavedFlySpeed(null);
        session.setSavedMovementSpeed(null);
        session.setSavedJumpStrength(null);
        session.setSavedGravity(null);
    }
}