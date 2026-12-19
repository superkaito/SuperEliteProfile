package net.superelite.profile.teleport;

import net.superelite.profile.SuperEliteProfile;
import net.superelite.profile.config.StoredLocation;
import net.superelite.profile.models.PlayerSession;
import net.superelite.profile.utils.DiagnosticLogger;
import net.superelite.profile.utils.InventoryTrace;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;

import java.util.Optional;
import java.util.function.BooleanSupplier;

public final class TeleportService {

    private final SuperEliteProfile plugin;
    private final DiagnosticLogger logger;

    public TeleportService(SuperEliteProfile plugin) {
        this.plugin = plugin;
        this.logger = plugin.getDiagnosticLogger();
    }

    public TeleportResult teleport(Player player, PlayerSession session, StoredLocation stored, String purpose) {
        Optional<Location> optionalLocation = stored.toBukkitLocation();
        if (optionalLocation.isEmpty()) {
            return TeleportResult.failure("World not loaded: " + stored.getWorld());
        }
        Location target = optionalLocation.get();
        Location before = player.getLocation().clone();

        session.markAuthorizedTeleport(true);
        logger.debug("Teleport autorizado " + purpose + " " + player.getName()
                + " from " + format(before) + " to " + format(target));
        InventoryTrace.ourCall(plugin, player, "teleport proposito=" + purpose);
        boolean teleported = player.teleport(target, PlayerTeleportEvent.TeleportCause.PLUGIN);
        if (!teleported) {
            session.markAuthorizedTeleport(false);
            return TeleportResult.failure("Bukkit teleport returned false");
        }
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> session.markAuthorizedTeleport(false), 40L);
        return TeleportResult.success(target);
    }

    public boolean verify(Player player, Location target, double tolerance) {
        if (!player.isOnline()) {
            return false;
        }
        if (!player.getWorld().equals(target.getWorld())) {
            return false;
        }
        return player.getLocation().distanceSquared(target) <= tolerance * tolerance;
    }

    public void retryUntil(
            Player player,
            PlayerSession session,
            StoredLocation stored,
            String purpose,
            int remainingAttempts,
            BooleanSupplier validator,
            Runnable onSuccess,
            Runnable onFailure
    ) {
        if (!player.isOnline()) {
            onFailure.run();
            return;
        }
        TeleportResult result = teleport(player, session, stored, purpose);
        if (!result.isSuccess()) {
            logger.warn("Teleport fallido (" + purpose + ") para " + player.getName() + ": " + result.getError());
            onFailure.run();
            return;
        }
        long delay = plugin.getPluginConfig().getRetryDelayTicks();
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                onFailure.run();
                return;
            }
            boolean positionOk = verify(player, result.getTarget(), plugin.getPluginConfig().getTeleportTolerance());
            boolean valid = positionOk && validator.getAsBoolean();
            if (valid) {
                onSuccess.run();
            } else if (remainingAttempts > 1) {
                logger.warn("Verificacion de teletransporte fallida para " + player.getName()
                        + " (pos=" + positionOk + "), reintento " + (remainingAttempts - 1));
                retryUntil(player, session, stored, purpose, remainingAttempts - 1, validator, onSuccess, onFailure);
            } else {
                logger.warn("Teletransporte no verificado para " + player.getName() + " tras todos los reintentos");
                onFailure.run();
            }
        }, delay);
    }

    private static String format(Location location) {
        return location.getWorld().getName() + ":" + location.getBlockX() + "," + location.getBlockY() + "," + location.getBlockZ();
    }

    public record TeleportResult(boolean success, Location target, String error) {
        public static TeleportResult success(Location target) {
            return new TeleportResult(true, target, null);
        }

        public static TeleportResult failure(String error) {
            return new TeleportResult(false, null, error);
        }

        public boolean isSuccess() {
            return success;
        }

        public Location getTarget() {
            return target;
        }

        public String getError() {
            return error;
        }
    }
}