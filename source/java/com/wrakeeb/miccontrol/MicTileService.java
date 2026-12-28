package com.wrakeeb.miccontrol;

import android.app.PendingIntent;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/** Non-active tile. Only observe while System UI is displaying the controls. */
public final class MicTileService extends TileService {
    private MicController mic;
    private final Runnable observer = this::render;

    @Override public void onStartListening() {
        super.onStartListening();
        mic = MicController.of(this);
        mic.observe(observer);
        mic.refresh();
    }

    @Override public void onStopListening() {
        detach();
        super.onStopListening();
    }

    @Override public void onDestroy() {
        detach();
        super.onDestroy();
    }

    private void detach() {
        if (mic == null) return;
        if (mic.pending(this, false)) mic.cancelConfirmation();
        mic.remove(observer);
        mic = null;
    }

    private void render() {
        Tile tile = getQsTile();
        if (tile == null || mic == null) return;
        boolean active = mic.hardLock ? mic.lockVerified() : mic.blocked() || mic.muteKnown && mic.muted;
        String state = mic.hardLock ? active ? "Hard Lock" : "Check lock"
                : mic.blocked() ? "Blocked" : mic.talkMode() ? "Push to talk"
                : mic.pending(this, false) ? "Tap again" : !mic.muteKnown ? "Checking"
                : active ? "Muted" : "Unmuted";
        tile.setLabel(mic.pending(this, false) ? "Tap again" : "Mic mute");
        tile.setSubtitle(state);
        tile.setContentDescription("Mic mute, " + state);
        tile.setStateDescription(state);
        tile.setIcon(Icon.createWithResource(this, active ? R.drawable.menu_mic_block : R.drawable.ic_status));
        tile.setState(active ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        tile.updateTile();
    }

    @Override public void onClick() {
        super.onClick();
        if (isLocked()) unlockAndRun(this::handleClick);
        else handleClick();
    }

    @SuppressWarnings("deprecation")
    private void handleClick() {
        if (mic == null || mic.busy || mic.quitting || isLocked()) return;
        if (mic.talkMode() || mic.hardLock || mic.blocked() || !mic.muteKnown) {
            Intent open = new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (Build.VERSION.SDK_INT >= 34) {
                startActivityAndCollapse(PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_IMMUTABLE));
            } else startActivityAndCollapse(open);
            return;
        }
        mic.toggle(this, false);
    }
}
