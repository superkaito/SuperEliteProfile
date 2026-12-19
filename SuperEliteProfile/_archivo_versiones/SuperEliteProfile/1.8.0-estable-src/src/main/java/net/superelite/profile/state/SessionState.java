package net.superelite.profile.state;

public enum SessionState {
    UNAUTHENTICATED,
    AUTHENTICATED,
    PREPARING_SELECTION,
    SELECTING_PROFILE,
    PROFILE_SELECTION_RECEIVED,
    WAITING_PROFILE_LOAD,
    PROFILE_READY,
    SERVER_ENTRY,
    TELEPORTING,
    COMPLETED,
    ERROR;

    public boolean isAtLeast(SessionState other) {
        return ordinal() >= other.ordinal();
    }

    public boolean isLockedPhase() {
        return this != UNAUTHENTICATED
                && this != COMPLETED
                && this != ERROR;
    }
}