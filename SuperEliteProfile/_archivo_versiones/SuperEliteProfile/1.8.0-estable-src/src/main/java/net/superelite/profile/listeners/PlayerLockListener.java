package net.superelite.profile.listeners;

import com.destroystokyo.paper.event.entity.EntityJumpEvent;
import com.destroystokyo.paper.event.player.PlayerJumpEvent;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.superelite.profile.SuperEliteProfile;
import net.superelite.profile.managers.ProfileMenuGuard;
import net.superelite.profile.managers.ProfileSelectionGate;
import net.superelite.profile.managers.ProfileSelectionHandsOff;
import net.superelite.profile.models.PlayerSession;
import net.superelite.profile.utils.InventoryTitles;
import net.superelite.profile.utils.InventoryTrace;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityKnockbackEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityToggleGlideEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerBedEnterEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerEditBookEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerTakeLecternBookEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.event.player.PlayerToggleSprintEvent;
import org.bukkit.event.vehicle.VehicleEnterEvent;

public final class PlayerLockListener implements Listener {

    private final SuperEliteProfile plugin;

    public PlayerLockListener(SuperEliteProfile plugin) {
        this.plugin = plugin;
    }

    private boolean gate(Player player, PlayerSession session) {
        return ProfileSelectionGate.isActive(plugin, player, session);
    }

    /** Durante seleccion: solo movimiento; MMOProfiles gestiona GUI, clics y teclas. */
    private boolean gameplayGate(Player player, PlayerSession session) {
        if (plugin.getPluginConfig().isHandsOffMmoProfilesGui() && session.isInProfileSelectionPhase()) {
            return false;
        }
        return gate(player, session);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onMoveLowest(PlayerMoveEvent event) {
        clampMove(event);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onMoveHighest(PlayerMoveEvent event) {
        clampMove(event);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onMoveMonitor(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        PlayerSession session = plugin.getSessionManager().getSession(player);
        if (!gate(player, session)) {
            return;
        }
        if (plugin.getPluginConfig().isHandsOffMmoProfilesGui() && session.isInProfileSelectionPhase()) {
            return;
        }
        plugin.getLockManager().syncMovement(player, session);
    }

    private void clampMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        PlayerSession session = plugin.getSessionManager().getSession(player);
        if (!gate(player, session)) {
            return;
        }
        if (plugin.getPluginConfig().isHandsOffMmoProfilesGui()
                && session.isInProfileSelectionPhase()) {
            return;
        }
        if (ProfileSelectionHandsOff.playerHasProfileMenuOpen(plugin, player, session)) {
            return;
        }
        Location to = event.getTo();
        Location pinned = ProfileSelectionGate.resolveFreezeAnchor(plugin, session, player);
        pinned.setYaw(to.getYaw());
        pinned.setPitch(to.getPitch());
        event.setTo(pinned);
        plugin.getLockManager().syncMovement(player, session);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onAsyncChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        if (gate(player, plugin.getSessionManager().getSession(player))) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onLegacyChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        if (gate(player, plugin.getSessionManager().getSession(player))) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerJump(PlayerJumpEvent event) {
        Player player = event.getPlayer();
        if (gate(player, plugin.getSessionManager().getSession(player))) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityJump(EntityJumpEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        if (gate(player, plugin.getSessionManager().getSession(player))) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onKnockback(EntityKnockbackEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        if (gate(player, plugin.getSessionManager().getSession(player))) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onGameMode(PlayerGameModeChangeEvent event) {
        Player player = event.getPlayer();
        if (gate(player, plugin.getSessionManager().getSession(player))) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        Player player = event.getPlayer();
        PlayerSession session = plugin.getSessionManager().getSession(player);
        if (!gate(player, session)) {
            return;
        }
        if (session.isAuthorizedTeleport()) {
            return;
        }
        if (event.getTo() != null && isAllowedDisplacementTeleport(event)) {
            return;
        }
        if (!plugin.getPluginConfig().isCancelForeignTeleports()) {
            return;
        }
        event.setCancelled(true);
    }

    private boolean isAllowedDisplacementTeleport(PlayerTeleportEvent event) {
        Location to = event.getTo();
        if (to == null) {
            return false;
        }
        if (event.getFrom().getWorld() != null && to.getWorld() != null
                && !event.getFrom().getWorld().equals(to.getWorld())) {
            return true;
        }
        return ProfileSelectionGate.isLocationNearLobby(plugin, to)
                || ProfileSelectionGate.isLocationNearSelection(plugin, to);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleportComplete(PlayerTeleportEvent event) {
        Player player = event.getPlayer();
        PlayerSession session = plugin.getSessionManager().getSession(player);
        if (session.isAuthorizedTeleport()) {
            return;
        }
        if (!gate(player, session)) {
            return;
        }
        if (isFreezeMaintenanceTeleport(player, event, session)) {
            return;
        }
        if (event.getTo() == null || !isAllowedDisplacementTeleport(event)) {
            return;
        }
        plugin.getSessionManager().stopMmoMenuOpening(player, false, "teleport-displace");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorldChange(PlayerChangedWorldEvent event) {
        Player player = event.getPlayer();
        PlayerSession session = plugin.getSessionManager().getSession(player);
        if (!gate(player, session) || session.isAuthorizedTeleport()) {
            return;
        }
        plugin.getSessionManager().stopMmoMenuOpening(player, false, "world-change");
    }

    private boolean isFreezeMaintenanceTeleport(Player player, PlayerTeleportEvent event, PlayerSession session) {
        Location to = event.getTo();
        if (to == null) {
            return false;
        }
        Location anchor = ProfileSelectionGate.resolveFreezeAnchor(plugin, session, player);
        if (anchor.getWorld() == null || to.getWorld() == null
                || !anchor.getWorld().equals(to.getWorld())) {
            return false;
        }
        if (to.distanceSquared(anchor) > 4.0) {
            return false;
        }
        return event.getCause() == PlayerTeleportEvent.TeleportCause.PLUGIN
                || event.getCause() == PlayerTeleportEvent.TeleportCause.UNKNOWN;
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        String message = event.getMessage();
        if (plugin.getPluginConfig().isLeaveOrProxyCommand(message)) {
            plugin.getSessionManager().stopMmoMenuOpening(player, true, "command:" + message);
            return;
        }
        if (plugin.getPluginConfig().isCommandAllowed(message)) {
            return;
        }
        if (!gate(player, plugin.getSessionManager().getSession(player))) {
            return;
        }
        event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = false)
    public void onInventoryOpen(InventoryOpenEvent event) {
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        PlayerSession session = plugin.getSessionManager().getSession(player);
        if (ProfileSelectionHandsOff.active(plugin, session)) {
            if (!session.isMenuDetected()
                    && ProfileMenuGuard.isPluginInventoryView(event.getView())) {
                plugin.getSessionManager().markMenuDetected(player);
            }
            return;
        }
        if (!session.isInProfileSelectionPhase()) {
            return;
        }
        if (event.isCancelled()) {
            return;
        }
        if (ProfileMenuGuard.isPluginInventoryView(event.getView())) {
            plugin.getSessionManager().markMenuDetected(player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = false)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        PlayerSession session = plugin.getSessionManager().getSession(player);
        if (ProfileSelectionHandsOff.bypassAllInventoryHandling(plugin, session)) {
            return;
        }
        if (!session.isInProfileSelectionPhase()) {
            return;
        }
        if (ProfileMenuGuard.isPluginInventoryView(event.getView())) {
            plugin.getSessionManager().markMenuDetected(player);
            plugin.getDiagnosticLogger().debug("Clic GUI perfiles " + player.getName()
                    + " slot=" + event.getRawSlot() + " tipo=" + event.getClick()
                    + " cancel=" + event.isCancelled());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        PlayerSession session = plugin.getSessionManager().getSession(player);
        if (ProfileSelectionHandsOff.bypassAllInventoryHandling(plugin, session)) {
            return;
        }
        String title = InventoryTitles.plain(event.getView());
        if (session.isProfileMenuOpen()
                || plugin.getPluginConfig().isProfileInventoryTitle(title)
                || plugin.getPluginConfig().isLikelyMenuInventoryTitle(title)) {
            session.setProfileMenuOpen(false);
            if (!session.isSelectionAbandoned()) {
                plugin.getServer().getScheduler().runTaskLater(plugin,
                        () -> plugin.getSessionManager().checkProfileFromProvider(player, "menu-close"), 3L);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = false)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        PlayerSession session = plugin.getSessionManager().getSession(player);
        if (ProfileSelectionHandsOff.bypassAllInventoryHandling(plugin, session)) {
            return;
        }
        if (!session.isInProfileSelectionPhase()) {
            return;
        }
        if (ProfileMenuGuard.isPluginInventoryView(event.getView())) {
            plugin.getSessionManager().markMenuDetected(player);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onGeneric(PlayerInteractEvent event) {
        blockIfGate(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        blockIfGate(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        blockIfGate(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        blockIfGate(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        blockIfGate(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (event.getEntity() instanceof Player player) {
            blockIfGate(player, event);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent event) {
        blockIfGate(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player) {
            blockIfGate(player, event);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamageByEntity(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player player) {
            blockIfGate(player, event);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onProjectile(ProjectileLaunchEvent event) {
        if (event.getEntity().getShooter() instanceof Player player) {
            blockIfGate(player, event);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onVehicle(VehicleEnterEvent event) {
        if (event.getEntered() instanceof Player player) {
            blockIfGate(player, event);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onArmorStand(PlayerArmorStandManipulateEvent event) {
        blockIfGate(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onToggleFlight(PlayerToggleFlightEvent event) {
        Player player = event.getPlayer();
        if (gate(player, plugin.getSessionManager().getSession(player))) {
            event.setCancelled(true);
            player.setFlying(false);
            player.setAllowFlight(false);
            plugin.getLockManager().syncMovement(player, plugin.getSessionManager().getSession(player));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onToggleSneak(PlayerToggleSneakEvent event) {
        blockIfGate(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onToggleSprint(PlayerToggleSprintEvent event) {
        blockIfGate(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onGlide(EntityToggleGlideEvent event) {
        if (event.getEntity() instanceof Player player) {
            blockIfGate(player, event);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onItemHeld(PlayerItemHeldEvent event) {
        blockIfGate(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onConsume(PlayerItemConsumeEvent event) {
        blockIfGate(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent event) {
        blockIfGate(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent event) {
        blockIfGate(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onFish(PlayerFishEvent event) {
        blockIfGate(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEditBook(PlayerEditBookEvent event) {
        blockIfGate(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBedEnter(PlayerBedEnterEvent event) {
        blockIfGate(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onLecternBook(PlayerTakeLecternBookEvent event) {
        blockIfGate(event.getPlayer(), event);
    }

    private void blockIfGate(Player player, Event event) {
        PlayerSession session = plugin.getSessionManager().getSession(player);
        if (!gameplayGate(player, session)) {
            return;
        }
        if (event instanceof org.bukkit.event.Cancellable cancellable) {
            cancellable.setCancelled(true);
        }
    }
}