package com.wrakeeb.miccontrol;

import android.media.AudioDeviceCallback;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.os.Handler;

/** Listen only while mute is protected. Device IDs and names are never retained. */
final class RouteMonitor extends AudioDeviceCallback {
    private final AudioManager audio;
    private final Handler main;
    private final Runnable check;
    private final AudioManager.OnCommunicationDeviceChangedListener communication = device -> changed();
    private final AudioManager.OnModeChangedListener mode = value -> changed();
    private boolean running;

    RouteMonitor(AudioManager audio, Handler main, Runnable check) {
        this.audio = audio;
        this.main = main;
        this.check = check;
    }

    void setActive(boolean active) {
        if (running == active) return;
        running = active;
        if (active) {
            try { audio.registerAudioDeviceCallback(this, main); }
            catch (RuntimeException e) { unavailable(e); }
            try { audio.addOnCommunicationDeviceChangedListener(main::post, communication); }
            catch (RuntimeException e) { unavailable(e); }
            try { audio.addOnModeChangedListener(main::post, mode); }
            catch (RuntimeException e) { unavailable(e); }
        } else {
            main.removeCallbacks(check);
            try { audio.unregisterAudioDeviceCallback(this); } catch (RuntimeException ignored) {}
            try { audio.removeOnCommunicationDeviceChangedListener(communication); } catch (RuntimeException ignored) {}
            try { audio.removeOnModeChangedListener(mode); } catch (RuntimeException ignored) {}
        }
    }

    private void unavailable(RuntimeException e) {
        android.util.Log.w("MicControl", "Audio callback unavailable, using periodic checks", e);
    }

    @Override public void onAudioDevicesAdded(AudioDeviceInfo[] added) { changed(); }
    @Override public void onAudioDevicesRemoved(AudioDeviceInfo[] removed) { changed(); }

    private void changed() {
        if (!running) return;
        // Bluetooth may negotiate its input after the output has already switched.
        main.removeCallbacks(check);
        main.post(check);
        main.postDelayed(check, 650);
    }
}
