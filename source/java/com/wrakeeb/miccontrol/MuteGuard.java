package com.wrakeeb.miccontrol;

/** A second tap must come from the same control and request the same action. */
final class MuteGuard {
    static final long WINDOW = 1500;
    private Object source;
    private boolean access;
    private long first;

    boolean confirm(Object control, boolean deviceAccess, long now) {
        long elapsed = now - first;
        if (pending(control, deviceAccess) && elapsed >= 0 && elapsed <= WINDOW) {
            if (elapsed < 90) return false;
            clear();
            return true;
        }
        first = now;
        access = deviceAccess;
        source = control;
        return false;
    }

    boolean pending(Object control, boolean deviceAccess) {
        return source != null && source == control && access == deviceAccess;
    }

    boolean clear() {
        boolean armed = source != null;
        source = null;
        return armed;
    }

    enum Risk { NONE, MUTE_LOST, UNKNOWN_MUTE, CHECK_LOCK, LOCK_LOST }

    static Risk assess(boolean hardLock, int privacy, boolean protectMute, boolean known, boolean muted) {
        if (hardLock) {
            if (privacy == PrivacyState.UNKNOWN) return Risk.CHECK_LOCK;
            return PrivacyState.hardBlocked(privacy) ? Risk.NONE : Risk.LOCK_LOST;
        }
        if (!protectMute || PrivacyState.hardBlocked(privacy)) return Risk.NONE;
        if (!known) return Risk.UNKNOWN_MUTE;
        return muted ? Risk.NONE : Risk.MUTE_LOST;
    }
}
