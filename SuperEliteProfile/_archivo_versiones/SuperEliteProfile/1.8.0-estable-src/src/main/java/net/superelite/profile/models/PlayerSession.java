package net.superelite.profile.models;

import net.superelite.profile.state.SessionState;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

public final class PlayerSession {

    private final UUID playerId;
    private volatile SessionState state = SessionState.UNAUTHENTICATED;
    private volatile String selectedProfileName;
    private volatile UUID selectedProfileId;
    private volatile UUID profileListUuid;
    private volatile boolean profileApplyNotified;
    private volatile long waitingProfileLoadSince;
    private final AtomicBoolean authenticationHandled = new AtomicBoolean(false);
    private final AtomicBoolean serverEntryInProgress = new AtomicBoolean(false);
    private final AtomicBoolean authorizedTeleport = new AtomicBoolean(false);
    private volatile boolean menuDetected;
    private volatile boolean profileMenuOpen;
    private volatile long stateChangedAt;
    private volatile String lastError;
    private final List<String> debugTrail = new ArrayList<>();
    private Location selectionAnchor;
    private volatile Location freezeAnchor;
    private volatile boolean movementFreezeActive;
    private volatile boolean profileGateLocked;
    private volatile boolean selectionAbandoned;
    private volatile long lastDisplacementRecoveryAt;
    private volatile long lastMmoMenuPromptAt;
    private int menuDetectionTaskId = -1;
    private int lockTaskId = -1;
    private int profileLoadTimeoutTaskId = -1;
    private int authPollTaskId = -1;
    private int profileReadyPollTaskId = -1;
    private int[] menuPrepTaskIds = new int[0];
    private int[] menuOpenRequestTaskIds = new int[0];
    private int mmoMenuOpenAttempts;
    private volatile boolean mmoMenuOpenBlocked;
    private volatile boolean mmoMenuOpenIssued;
    private volatile boolean consoleOpenConsumed;
    private volatile boolean profileGuiLockSoftened;
    private int inventoryTraceLines;
    private Float savedWalkSpeed;
    private Float savedFlySpeed;
    private Double savedMovementSpeed;
    private Double savedJumpStrength;
    private Double savedGravity;
    private final AtomicBoolean preparingSelection = new AtomicBoolean(false);
    private final Object menuOpenMonitor = new Object();

    public PlayerSession(UUID playerId) {
        this.playerId = playerId;
        this.stateChangedAt = System.currentTimeMillis();
    }

    public UUID getPlayerId() {
        return playerId;
    }

    public Object menuOpenMonitor() {
        return menuOpenMonitor;
    }

    public SessionState getState() {
        return state;
    }

    public synchronized boolean transition(SessionState expected, SessionState next) {
        if (state != expected) {
            return false;
        }
        state = next;
        stateChangedAt = System.currentTimeMillis();
        debugTrail.add(expected + " -> " + next);
        if (debugTrail.size() > 40) {
            debugTrail.remove(0);
        }
        return true;
    }

    public synchronized boolean transitionTo(SessionState next) {
        SessionState previous = state;
        state = next;
        stateChangedAt = System.currentTimeMillis();
        debugTrail.add(previous + " -> " + next);
        if (debugTrail.size() > 40) {
            debugTrail.remove(0);
        }
        return true;
    }

    public synchronized boolean tryTransition(SessionState from, SessionState to) {
        if (state != from) {
            return false;
        }
        return transitionTo(to);
    }

    public void forceState(SessionState next) {
        transitionTo(next);
    }

    public boolean markAuthenticationHandled() {
        return authenticationHandled.compareAndSet(false, true);
    }

    public void resetAuthenticationHandled() {
        authenticationHandled.set(false);
    }

    public boolean tryBeginServerEntry() {
        return serverEntryInProgress.compareAndSet(false, true);
    }

    public void endServerEntry() {
        serverEntryInProgress.set(false);
    }

    public boolean isServerEntryInProgress() {
        return serverEntryInProgress.get();
    }

    public void markAuthorizedTeleport(boolean value) {
        authorizedTeleport.set(value);
    }

    public boolean isAuthorizedTeleport() {
        return authorizedTeleport.get();
    }

    public String getSelectedProfileName() {
        return selectedProfileName;
    }

    public void setSelectedProfileName(String selectedProfileName) {
        this.selectedProfileName = selectedProfileName;
    }

    public UUID getSelectedProfileId() {
        return selectedProfileId;
    }

    public void setSelectedProfileId(UUID selectedProfileId) {
        this.selectedProfileId = selectedProfileId;
    }

    public UUID getProfileListUuid() {
        return profileListUuid;
    }

    public void setProfileListUuid(UUID profileListUuid) {
        this.profileListUuid = profileListUuid;
    }

    public boolean isProfileApplyNotified() {
        return profileApplyNotified;
    }

    public void setProfileApplyNotified(boolean profileApplyNotified) {
        this.profileApplyNotified = profileApplyNotified;
    }

    public long getWaitingProfileLoadSince() {
        return waitingProfileLoadSince;
    }

    public void markWaitingProfileLoad() {
        this.waitingProfileLoadSince = System.currentTimeMillis();
    }

    public boolean isMenuDetected() {
        return menuDetected;
    }

    public void setMenuDetected(boolean menuDetected) {
        this.menuDetected = menuDetected;
    }

    public boolean isProfileMenuOpen() {
        return profileMenuOpen;
    }

    public void setProfileMenuOpen(boolean profileMenuOpen) {
        this.profileMenuOpen = profileMenuOpen;
    }

    public long getStateChangedAt() {
        return stateChangedAt;
    }

    public String getLastError() {
        return lastError;
    }

    public void setLastError(String lastError) {
        this.lastError = lastError;
    }

    public List<String> getDebugTrail() {
        return List.copyOf(debugTrail);
    }

    public Location getSelectionAnchor() {
        return selectionAnchor;
    }

    public void setSelectionAnchor(Location selectionAnchor) {
        this.selectionAnchor = selectionAnchor != null ? selectionAnchor.clone() : null;
        if (selectionAnchor != null) {
            this.freezeAnchor = selectionAnchor.clone();
        }
    }

    public Location getFreezeAnchor() {
        return freezeAnchor;
    }

    public void setFreezeAnchor(Location freezeAnchor) {
        this.freezeAnchor = freezeAnchor != null ? freezeAnchor.clone() : null;
    }

    public void clearFreezeAnchor() {
        this.freezeAnchor = null;
    }

    public void clearSelectionAnchor() {
        this.selectionAnchor = null;
    }

    public boolean isMovementFreezeActive() {
        return movementFreezeActive;
    }

    public void setMovementFreezeActive(boolean movementFreezeActive) {
        this.movementFreezeActive = movementFreezeActive;
    }

    public boolean isProfileGateLocked() {
        return profileGateLocked;
    }

    public void setProfileGateLocked(boolean profileGateLocked) {
        this.profileGateLocked = profileGateLocked;
    }

    public boolean isSelectionAbandoned() {
        return selectionAbandoned;
    }

    public void setSelectionAbandoned(boolean selectionAbandoned) {
        this.selectionAbandoned = selectionAbandoned;
    }

    public long getLastDisplacementRecoveryAt() {
        return lastDisplacementRecoveryAt;
    }

    public void setLastDisplacementRecoveryAt(long lastDisplacementRecoveryAt) {
        this.lastDisplacementRecoveryAt = lastDisplacementRecoveryAt;
    }

    public long getLastMmoMenuPromptAt() {
        return lastMmoMenuPromptAt;
    }

    public void setLastMmoMenuPromptAt(long lastMmoMenuPromptAt) {
        this.lastMmoMenuPromptAt = lastMmoMenuPromptAt;
    }

    public int getMenuDetectionTaskId() {
        return menuDetectionTaskId;
    }

    public void setMenuDetectionTaskId(int menuDetectionTaskId) {
        this.menuDetectionTaskId = menuDetectionTaskId;
    }

    public int getLockTaskId() {
        return lockTaskId;
    }

    public void setLockTaskId(int lockTaskId) {
        this.lockTaskId = lockTaskId;
    }

    public int getProfileLoadTimeoutTaskId() {
        return profileLoadTimeoutTaskId;
    }

    public void setProfileLoadTimeoutTaskId(int profileLoadTimeoutTaskId) {
        this.profileLoadTimeoutTaskId = profileLoadTimeoutTaskId;
    }

    public int getAuthPollTaskId() {
        return authPollTaskId;
    }

    public void setAuthPollTaskId(int authPollTaskId) {
        this.authPollTaskId = authPollTaskId;
    }

    public int getProfileReadyPollTaskId() {
        return profileReadyPollTaskId;
    }

    public void setProfileReadyPollTaskId(int profileReadyPollTaskId) {
        this.profileReadyPollTaskId = profileReadyPollTaskId;
    }

    public boolean tryBeginPreparingSelection() {
        return preparingSelection.compareAndSet(false, true);
    }

    public void endPreparingSelection() {
        preparingSelection.set(false);
    }

    public boolean isPreparingSelection() {
        return preparingSelection.get();
    }

    public boolean requiresLock(Player player) {
        return movementFreezeActive || isChoosingProfileMovementPhase();
    }

    public boolean isInRestrictedFlow() {
        SessionState current = state;
        return switch (current) {
            case AUTHENTICATED, PREPARING_SELECTION, SELECTING_PROFILE, PROFILE_SELECTION_RECEIVED,
                 WAITING_PROFILE_LOAD, PROFILE_READY, SERVER_ENTRY, TELEPORTING -> true;
            default -> false;
        };
    }

    public boolean isInProfileSelectionPhase() {
        SessionState current = state;
        return switch (current) {
            case PREPARING_SELECTION, SELECTING_PROFILE, PROFILE_SELECTION_RECEIVED,
                 WAITING_PROFILE_LOAD -> true;
            default -> false;
        };
    }

    public boolean isChoosingProfileMovementPhase() {
        SessionState current = state;
        if (current == SessionState.UNAUTHENTICATED) {
            return false;
        }
        if (profileMenuOpen) {
            return true;
        }
        return current == SessionState.PREPARING_SELECTION
                || current == SessionState.SELECTING_PROFILE
                || current == SessionState.PROFILE_SELECTION_RECEIVED;
    }

    public int[] getMenuPrepTaskIds() {
        return menuPrepTaskIds;
    }

    public void setMenuPrepTaskIds(int[] menuPrepTaskIds) {
        this.menuPrepTaskIds = menuPrepTaskIds != null ? menuPrepTaskIds : new int[0];
    }

    public void clearMenuPrepTaskIds() {
        this.menuPrepTaskIds = new int[0];
    }

    public int[] getMenuOpenRequestTaskIds() {
        return menuOpenRequestTaskIds;
    }

    public void setMenuOpenRequestTaskIds(int[] menuOpenRequestTaskIds) {
        this.menuOpenRequestTaskIds = menuOpenRequestTaskIds != null ? menuOpenRequestTaskIds : new int[0];
    }

    public void clearMenuOpenRequestTaskIds() {
        this.menuOpenRequestTaskIds = new int[0];
    }

    public Float getSavedWalkSpeed() {
        return savedWalkSpeed;
    }

    public void setSavedWalkSpeed(Float savedWalkSpeed) {
        this.savedWalkSpeed = savedWalkSpeed;
    }

    public Float getSavedFlySpeed() {
        return savedFlySpeed;
    }

    public void setSavedFlySpeed(Float savedFlySpeed) {
        this.savedFlySpeed = savedFlySpeed;
    }

    public Double getSavedGravity() {
        return savedGravity;
    }

    public void setSavedGravity(Double savedGravity) {
        this.savedGravity = savedGravity;
    }

    public Double getSavedMovementSpeed() {
        return savedMovementSpeed;
    }

    public void setSavedMovementSpeed(Double savedMovementSpeed) {
        this.savedMovementSpeed = savedMovementSpeed;
    }

    public Double getSavedJumpStrength() {
        return savedJumpStrength;
    }

    public void setSavedJumpStrength(Double savedJumpStrength) {
        this.savedJumpStrength = savedJumpStrength;
    }

    public int getMmoMenuOpenAttempts() {
        return mmoMenuOpenAttempts;
    }

    public void incrementMmoMenuOpenAttempts() {
        mmoMenuOpenAttempts++;
    }

    public void resetMmoMenuOpenAttempts() {
        mmoMenuOpenAttempts = 0;
        lastMmoMenuPromptAt = 0L;
    }

    /** Reinicia reintentos de apertura al llegar a la zona de seleccion (sin desbloquear si el menu ya se detecto). */
    public void resetMmoMenuOpenCycle() {
        mmoMenuOpenAttempts = 0;
        lastMmoMenuPromptAt = 0L;
        if (!menuDetected) {
            mmoMenuOpenIssued = false;
            mmoMenuOpenBlocked = false;
        }
    }

    public boolean isMmoMenuOpenBlocked() {
        return mmoMenuOpenBlocked;
    }

    public void stopFurtherMmoMenuOpens() {
        mmoMenuOpenBlocked = true;
    }

    public boolean isMmoMenuOpenIssued() {
        return mmoMenuOpenIssued;
    }

    public void markMmoMenuOpenIssued() {
        mmoMenuOpenIssued = true;
        mmoMenuOpenBlocked = true;
    }

    /** Una sola vez por conexion. resetMmoMenuOpenCycle no lo desbloquea. */
    public boolean tryConsumeConsoleOpen() {
        if (consoleOpenConsumed) {
            return false;
        }
        consoleOpenConsumed = true;
        return true;
    }

    public boolean isProfileGuiLockSoftened() {
        return profileGuiLockSoftened;
    }

    public int incrementInventoryTraceLines() {
        return ++inventoryTraceLines;
    }

    public boolean tryMarkProfileGuiLockSoftened() {
        if (profileGuiLockSoftened) {
            return false;
        }
        profileGuiLockSoftened = true;
        return true;
    }

    public void resetForReconnect() {
        authenticationHandled.set(false);
        serverEntryInProgress.set(false);
        authorizedTeleport.set(false);
        menuDetected = false;
        profileMenuOpen = false;
        selectedProfileName = null;
        selectedProfileId = null;
        profileListUuid = null;
        profileApplyNotified = false;
        waitingProfileLoadSince = 0L;
        lastError = null;
        selectionAnchor = null;
        freezeAnchor = null;
        movementFreezeActive = false;
        profileGateLocked = false;
        selectionAbandoned = false;
        savedWalkSpeed = null;
        savedFlySpeed = null;
        savedMovementSpeed = null;
        savedJumpStrength = null;
        savedGravity = null;
        state = SessionState.UNAUTHENTICATED;
        stateChangedAt = System.currentTimeMillis();
        debugTrail.clear();
        preparingSelection.set(false);
        mmoMenuOpenAttempts = 0;
        mmoMenuOpenBlocked = false;
        mmoMenuOpenIssued = false;
        consoleOpenConsumed = false;
        profileGuiLockSoftened = false;
        inventoryTraceLines = 0;
        selectionAbandoned = false;
    }
}