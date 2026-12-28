package com.wrakeeb.miccontrol;

import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.hardware.SensorPrivacyManager;
import android.media.AudioManager;
import android.os.*;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import rikka.shizuku.Shizuku;

final class MicController {
    private static final String MANAGER = "moe.shizuku.privileged.api";
    private static final int USER = android.os.Process.myUid() / 100000;
    private static final String ORIGINAL_MUTE = "original_quick_mute";
    private static final String ORIGINAL_PRIVACY = "original_mic_privacy";
    private static final String LOCK_BASELINE = "hard_lock_previous_privacy";
    static final String ADVANCED = "advanced_shizuku";
    private static final String HELD_MUTE = "held_mic_mute";
    static final String CONFIRM = "confirm_unmute", ROUTES = "check_audio_routes", ALERTS = "watchdog_alerts";
    private static final String TALK_ARMED = "push_to_talk_armed";
    private final MuteGuard guard = new MuteGuard();
    private final Runnable disarm = this::cancelConfirmation;
    private final RouteMonitor routes;
    private boolean checkAgain;
    private static MicController instance;

    static MicController of(Context context) {
        if (instance == null) instance = new MicController(context.getApplicationContext());
        return instance;
    }

    final Context context;
    final AudioManager audio;
    final SharedPreferences preferences;
    final boolean supportsPrivacy;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final ExecutorService statusReader = Executors.newSingleThreadExecutor();
    private final Set<Runnable> observers = new LinkedHashSet<>();
    private final Shizuku.UserServiceArgs args;

    private IPrivacyShell shell;
    private boolean connecting, reading;
    boolean muted, muteKnown, busy, floating, customizing, hardLock, quitting;
    private volatile Object talkOwner;
    private final Runnable talkLimit = () -> talk(talkOwner, false);
    int privacy = PrivacyState.UNKNOWN;
    String notice = "";
    String floatingDestination;

    private final BroadcastReceiver muteChanged = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent intent) {
            requestCheck();
        }
    };
    private final ServiceConnection connection = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName name, IBinder binder) {
            if (observers.isEmpty() || !advanced()) return;
            shell = IPrivacyShell.Stub.asInterface(binder);
            connecting = false;
            notice = "";
            notifyViews();
            refresh();
        }
        @Override public void onServiceDisconnected(ComponentName name) { disconnected(); }
    };
    private final Runnable poll = new Runnable() {
        @Override public void run() {
            if (observers.isEmpty()) return;
            if (needsProtection() || context.getSystemService(PowerManager.class).isInteractive()) refresh();
            main.postDelayed(this, 3000);
        }
    };
    private final Runnable timeout = () -> {
        if (!connecting) return;
        connecting = false;
        notice = "Shizuku connection timed out. Try connecting again.";
        notifyViews();
    };

    @SuppressWarnings("deprecation")
    private MicController(Context context) {
        this.context = context;
        audio = context.getSystemService(AudioManager.class);
        routes = new RouteMonitor(audio, main, this::requestCheck);
        preferences = context.getSharedPreferences("floating", Context.MODE_PRIVATE);
        hardLock = preferences.contains(LOCK_BASELINE);
        SensorPrivacyManager manager = context.getSystemService(SensorPrivacyManager.class);
        supportsPrivacy = manager != null && manager.supportsSensorToggle(SensorPrivacyManager.Sensors.MICROPHONE);
        args = new Shizuku.UserServiceArgs(new ComponentName(context, PrivacyShell.class))
                .daemon(false).processNameSuffix("privacy").version(1);
        Shizuku.addBinderReceivedListenerSticky(this::connect);
        Shizuku.addBinderDeadListener(this::disconnected);
        Shizuku.addRequestPermissionResultListener((requestCode, result) -> {
            if (requestCode != 1) return;
            if (result == PackageManager.PERMISSION_GRANTED) connect();
            else {
                notice = "Shizuku permission wasn’t granted.";
                notifyViews();
            }
        });
    }

    void observe(Runnable observer) {
        if (observers.add(observer) && observers.size() == 1) {
            IntentFilter filter = new IntentFilter(AudioManager.ACTION_MICROPHONE_MUTE_CHANGED);
            if (Build.VERSION.SDK_INT >= 33) context.registerReceiver(muteChanged, filter, Context.RECEIVER_EXPORTED);
            else context.registerReceiver(muteChanged, filter);
            connect();
            main.removeCallbacks(poll);
            main.post(poll);
        }
        updateRoutes();
        observer.run();
    }

    void remove(Runnable observer) {
        if (!observers.remove(observer) || !observers.isEmpty()) return;
        routes.setActive(false);
        guard.clear();
        main.removeCallbacks(disarm);
        main.removeCallbacks(poll);
        main.removeCallbacks(timeout);
        context.unregisterReceiver(muteChanged);
        disconnectBridge();
    }

    private void disconnectBridge() {
        if (shell != null || connecting) {
            try { Shizuku.unbindUserService(args, connection, false); }
            catch (RuntimeException e) { android.util.Log.w("MicControl", "Unbind failed", e); }
        }
        shell = null;
        privacy = PrivacyState.UNKNOWN;
        connecting = false;
    }

    private void disconnected() {
        shell = null;
        privacy = PrivacyState.UNKNOWN;
        connecting = false;
        main.removeCallbacks(timeout);
        notifyViews();
    }

    private void connect() {
        if (observers.isEmpty() || !advanced() || !supportsPrivacy || shell != null || connecting || !Shizuku.pingBinder()) return;
        try {
            if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) return;
            connecting = true;
            Shizuku.bindUserService(args, connection);
            main.removeCallbacks(timeout);
            main.postDelayed(timeout, 12000);
        } catch (RuntimeException e) {
            connecting = false;
            notice = "Couldn’t connect to Shizuku.";
        }
        notifyViews();
    }

    boolean hasPrivacySession() { return preferences.contains(ORIGINAL_PRIVACY); }
    static boolean advancedRequested(SharedPreferences prefs) {
        return prefs.getBoolean(ADVANCED, prefs.contains(ORIGINAL_PRIVACY));
    }
    boolean advanced() { return hardLock || advancedRequested(preferences); }

    void updateAdvanced() {
        if (advanced()) connect();
        else disconnectBridge();
        notifyViews();
        refresh();
    }

    void requestAccess(Activity activity) {
        notice = "";
        try {
            if (!Shizuku.pingBinder()) {
                Intent manager = context.getPackageManager().getLaunchIntentForPackage(MANAGER);
                if (manager != null) activity.startActivity(manager);
                else {
                    notice = "Start Shizuku to control mic access here.";
                    activity.startActivity(new Intent(android.provider.Settings.ACTION_PRIVACY_SETTINGS));
                }
            } else if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                if (shell == null) connect();
                else refresh();
            } else if (Shizuku.shouldShowRequestPermissionRationale()) {
                notice = "Allow Mic Control in Shizuku’s authorized apps.";
                Intent manager = context.getPackageManager().getLaunchIntentForPackage(MANAGER);
                if (manager != null) activity.startActivity(manager);
            } else {
                Shizuku.requestPermission(1);
            }
        } catch (RuntimeException e) {
            notice = "Open Shizuku and check Mic Control’s authorization.";
        }
        notifyViews();
    }

    private void requestCheck() {
        if (observers.isEmpty()) return;
        if (reading || busy) checkAgain = true;
        else refresh();
    }

    private void updateRoutes() {
        routes.setActive(!observers.isEmpty() && needsProtection() && preferences.getBoolean(ROUTES, true));
    }

    void refresh() {
        if (busy || reading || observers.isEmpty()) return;
        checkAgain = false;
        IPrivacyShell active = shell;
        reading = true;
        long revision = actionRevision;
        statusReader.execute(() -> {
            int flags = readPrivacy(active);
            Boolean isMuted = tryMuteState();
            main.post(() -> {
                reading = false;
                if (checkAgain && !busy) main.post(this::refresh);
                if (busy || revision != actionRevision || observers.isEmpty() || active != shell) return;
                boolean changed = muteKnown != (isMuted != null) || isMuted != null && muted != isMuted;
                muteKnown = isMuted != null;
                if (muteKnown) muted = isMuted;
                if (active == shell && privacy != flags) {
                    privacy = flags;
                    changed = true;
                }
                if (changed) {
                    guard.clear();
                    notifyViews();
                }
                if (hardLock && active == shell && flags != PrivacyState.UNKNOWN
                        && !PrivacyState.softwareBlocked(flags)) enforceLock();
                if (!hardLock && talkOwner == null && !blocked() && Boolean.FALSE.equals(isMuted)) {
                    if (keepingMute() && automaticMuteAllowed()) changeTalk(false, null);
                    else if (talkArmed() && automaticMuteAllowed()) armTalk();
                }
            });
        });
    }

    private Boolean tryMuteState() {
        try { return audio.isMicrophoneMute(); }
        catch (RuntimeException e) { return null; }
    }

    private static int readPrivacy(IPrivacyShell active) {
        if (active == null) return PrivacyState.UNKNOWN;
        try { return active.status(USER); }
        catch (Exception e) { return PrivacyState.UNKNOWN; }
    }

    boolean connecting() { return connecting; }
    boolean hasBridge() { return shell != null; }
    boolean privacyKnown() { return privacy != PrivacyState.UNKNOWN; }
    boolean blocked() { return PrivacyState.blocked(privacy); }
    boolean softwareBlocked() { return PrivacyState.softwareBlocked(privacy); }
    boolean lockVerified() { return hardLock && PrivacyState.hardBlocked(privacy); }
    boolean talkMode() { return FloatingMicService.action(preferences) == FloatingMicService.TALK; }
    boolean talking() { return talkOwner != null; }
    boolean keepingMute() { return !talkMode() && preferences.getBoolean(HELD_MUTE, false); }
    boolean talkArmed() { return talkMode() && preferences.getBoolean(TALK_ARMED, false); }
    boolean needsProtection() { return hardLock || keepingMute() || talkArmed(); }

    MuteGuard.Risk risk() {
        return MuteGuard.assess(hardLock, privacy, keepingMute() || talkArmed() && !talking(), muteKnown, muted);
    }

    boolean guarded() { return preferences.getBoolean(CONFIRM, true); }
    boolean pending(Object source, boolean access) { return guard.pending(source, access); }
    void cancelConfirmation() {
        main.removeCallbacks(disarm);
        if (guard.clear()) notifyViews();
    }

    void startMonitor() {
        if (floating) return;
        try {
            context.startForegroundService(new Intent(context, FloatingMicService.class)
                    .setAction(FloatingMicService.MONITOR));
        } catch (RuntimeException e) {
            android.widget.Toast.makeText(context, "Open Mic Control to keep mute protected.", android.widget.Toast.LENGTH_LONG).show();
        }
    }

    private long actionRevision;

    private void begin() {
        guard.clear();
        main.removeCallbacks(disarm);
        actionRevision++;
        busy = true;
        notice = "";
        notifyViews();
    }

    private void complete(IPrivacyShell active, int flags, Boolean currentMute, String error) {
        if (active == shell) privacy = flags;
        muteKnown = currentMute != null;
        if (muteKnown) muted = currentMute;
        busy = false;
        notice = error;
        notifyViews();
        if (checkAgain) main.post(this::refresh);
    }

    private void remember(String key, boolean value) {
        if (!preferences.contains(key) && !preferences.edit().putBoolean(key, value).commit()) {
            throw new IllegalStateException("Could not save the previous microphone setting");
        }
    }

    private int changePrivacy(IPrivacyShell active, boolean target) throws Exception {
        if (active == null) throw new IllegalStateException("Shizuku is unavailable");
        int flags = active.setBlocked(USER, target);
        if (flags == PrivacyState.UNKNOWN || PrivacyState.softwareBlocked(flags) != target) {
            throw new IllegalStateException("Android didn’t confirm the privacy setting");
        }
        return flags;
    }

    void setHardLock(boolean enabled) {
        if (busy || quitting || talking() || enabled == hardLock) return;
        IPrivacyShell active = shell;
        if (active == null || !privacyKnown()) {
            notice = "Connect Shizuku to change Hard Lock.";
            notifyViews();
            return;
        }
        begin();
        worker.execute(() -> {
            String error = "";
            int flags = PrivacyState.UNKNOWN;
            try {
                if (enabled) {
                    int before = readPrivacy(active);
                    if (before == PrivacyState.UNKNOWN) throw new IllegalStateException("Camera and microphone status unavailable");
                    boolean wasBlocked = PrivacyState.softwareBlocked(before);
                    remember(ORIGINAL_PRIVACY, wasBlocked);
                    remember(LOCK_BASELINE, wasBlocked);
                    flags = changePrivacy(active, true);
                } else {
                    flags = changePrivacy(active, preferences.getBoolean(LOCK_BASELINE, true));
                    if (!preferences.edit().remove(LOCK_BASELINE).commit()) {
                        throw new IllegalStateException("Could not save the Hard Lock setting");
                    }
                }
            } catch (Exception e) {
                flags = readPrivacy(active);
                error = "Android couldn’t confirm the Hard Lock change.";
            }
            int state = flags;
            String result = error;
            Boolean muteState = tryMuteState();
            main.post(() -> {
                hardLock = preferences.contains(LOCK_BASELINE);
                complete(active, state, muteState, result);
            });
        });
    }

    private void enforceLock() {
        IPrivacyShell active = shell;
        if (active == null || busy || quitting) return;
        // Leave Android in charge when telephony takes over the microphone.
        if (!automaticMuteAllowed()) return;
        begin();
        worker.execute(() -> {
            int flags = PrivacyState.UNKNOWN;
            String error = "";
            try { flags = changePrivacy(active, true); }
            catch (Exception e) { error = "Android couldn’t reapply Hard Lock."; }
            int state = flags;
            String result = error;
            Boolean muteState = tryMuteState();
            main.post(() -> complete(active, state, muteState, result));
        });
    }

    private boolean automaticMuteAllowed() {
        try {
            int mode = audio.getMode();
            return mode == AudioManager.MODE_NORMAL || mode == AudioManager.MODE_IN_COMMUNICATION;
        } catch (RuntimeException unavailable) { return false; }
    }

    void changeMode(int next) {
        cancelConfirmation();
        SharedPreferences.Editor editor = preferences.edit().putInt(FloatingMicService.ACTION, next);
        if (talkArmed() && next != FloatingMicService.TALK) {
            editor.remove(TALK_ARMED).putBoolean(HELD_MUTE, true);
        }
        editor.apply();
    }

    void armTalk() {
        if (!talkMode() || hardLock || busy || quitting || talking()) return;
        if (!talkArmed()) {
            preferences.edit().putBoolean(TALK_ARMED, true).apply();
            startMonitor();
            notifyViews();
        }
        if (blocked() || !automaticMuteAllowed() || muteKnown && muted) return;
        changeTalk(false, null);
    }

    boolean talk(Object owner, boolean down) {
        if (owner == null) return false;
        if (down) {
            if (!talkArmed() || hardLock || quitting || busy || blocked() || !muteKnown || talkOwner != null) return false;
            talkOwner = owner;
            main.removeCallbacks(talkLimit);
            main.postDelayed(talkLimit, 30_000);
        } else {
            if (owner != talkOwner) return false;
            talkOwner = null;
            main.removeCallbacks(talkLimit);
        }
        changeTalk(down, owner);
        return true;
    }

    private void changeTalk(boolean down, Object owner) {
        long revision = actionRevision + 1;
        begin();
        worker.execute(() -> {
            String error = "";
            try {
                if (!down || talkOwner == owner) {
                    Boolean before = tryMuteState();
                    if (before == null) throw new IllegalStateException("Microphone mute status unavailable");
                    remember(ORIGINAL_MUTE, before);
                    // A queued press must never open the microphone after its release.
                    if (!down || talkOwner == owner) audio.setMicrophoneMute(!down);
                }
            } catch (RuntimeException e) { error = "Android couldn’t change the microphone mute."; }
            Boolean current = tryMuteState();
            String result = error.isEmpty() && !Boolean.valueOf(!down).equals(current)
                    ? "Android didn’t confirm the microphone mute." : error;
            main.post(() -> {
                if (revision != actionRevision) return;
                complete(shell, privacy, current, result);
            });
        });
    }

    void quit(Runnable finished) {
        if (busy || quitting) return;
        if (preferences.contains(ORIGINAL_PRIVACY) && shell == null) {
            notice = "Enable advanced controls and connect Shizuku to restore microphone access before quitting.";
            notifyViews();
            return;
        }
        quitting = true;
        talkOwner = null;
        main.removeCallbacks(talkLimit);
        IPrivacyShell active = shell;
        begin();
        worker.execute(() -> {
            String error = "";
            int flags = readPrivacy(active);
            try {
                if (preferences.contains(ORIGINAL_PRIVACY) && flags == PrivacyState.UNKNOWN) {
                    throw new IllegalStateException("Reconnect Shizuku before restoring access");
                }
                if (preferences.contains(ORIGINAL_MUTE)) {
                    boolean baseline = preferences.getBoolean(ORIGINAL_MUTE, true);
                    audio.setMicrophoneMute(baseline);
                    if (!PrivacyState.blocked(flags) && !Boolean.valueOf(baseline).equals(tryMuteState())) {
                        throw new IllegalStateException("Android didn’t confirm the restored quick mute");
                    }
                }
                if (preferences.contains(ORIGINAL_PRIVACY)) {
                    flags = changePrivacy(active, preferences.getBoolean(ORIGINAL_PRIVACY, true));
                }
                if (!preferences.edit().remove(ORIGINAL_MUTE).remove(ORIGINAL_PRIVACY)
                        .remove(LOCK_BASELINE).remove(HELD_MUTE).remove(TALK_ARMED).commit()) {
                    throw new IllegalStateException("Could not clear the saved microphone session");
                }
            } catch (Exception e) {
                if (preferences.contains(LOCK_BASELINE) && active != null) {
                    try { flags = changePrivacy(active, true); }
                    catch (Exception ignored) { flags = readPrivacy(active); }
                }
                error = "Microphone settings couldn’t be fully restored. Check Shizuku and try again.";
            }
            String result = error;
            int state = flags;
            Boolean current = tryMuteState();
            main.post(() -> {
                hardLock = preferences.contains(LOCK_BASELINE);
                complete(active, state, current, result);
                if (result.isEmpty()) finished.run();
                quitting = false;
            });
        });
    }

    void toggle(Object source, boolean deviceAccess) {
        if (busy || quitting || hardLock || talking() || !deviceAccess && (!muteKnown || talkMode())) return;
        IPrivacyShell active = shell;
        if (deviceAccess && (active == null || !privacyKnown())) {
            notice = "Connect Shizuku or use Android’s Mic access control.";
            notifyViews();
            return;
        }
        if (!deviceAccess && blocked()) {
            notice = "Allow microphone access before changing quick mute.";
            notifyViews();
            return;
        }
        boolean initialMute = muted;
        // Never turn a failed re-mute into a request to release protection.
        boolean target = deviceAccess ? !softwareBlocked() : !initialMute;
        if (!target && guarded() && !guard.confirm(source, deviceAccess, SystemClock.elapsedRealtime())) {
            main.removeCallbacks(disarm);
            main.postDelayed(disarm, MuteGuard.WINDOW);
            notifyViews();
            return;
        }
        begin();
        worker.execute(() -> {
            String error = "";
            int flags = PrivacyState.UNKNOWN;
            Boolean isMuted = initialMute;
            try {
                if (deviceAccess) {
                    flags = readPrivacy(active);
                    if (flags == PrivacyState.UNKNOWN) throw new IllegalStateException("Microphone access unavailable");
                    remember(ORIGINAL_PRIVACY, PrivacyState.softwareBlocked(flags));
                    // Arm the mute before clearing Android’s access block in push-to-talk mode.
                    if (!target && (talkMode() || keepingMute())) {
                        Boolean before = tryMuteState();
                        if (before == null) throw new IllegalStateException("Quick mute status unavailable");
                        remember(ORIGINAL_MUTE, before);
                        audio.setMicrophoneMute(true);
                        if (!Boolean.TRUE.equals(tryMuteState())) {
                            throw new IllegalStateException("Could not arm push-to-talk");
                        }
                    }
                    flags = changePrivacy(active, target);
                } else {
                    flags = readPrivacy(active);
                    if (PrivacyState.blocked(flags)) {
                        error = "Allow microphone access before changing quick mute.";
                    } else {
                        Boolean before = tryMuteState();
                        if (before == null) throw new IllegalStateException("Quick mute status unavailable");
                        remember(ORIGINAL_MUTE, before);
                        audio.setMicrophoneMute(target);
                        if (audio.isMicrophoneMute() != target) SystemClock.sleep(150);
                    }
                }
                isMuted = tryMuteState();
                if (error.isEmpty() && !deviceAccess && (isMuted == null || isMuted != target)) {
                    error = "Android didn’t confirm the mute change.";
                }
                if (error.isEmpty() && !deviceAccess && !preferences.edit().putBoolean(HELD_MUTE, target).commit()) {
                    error = "Mute changed, but Android couldn’t save it for background protection.";
                }
            } catch (Exception e) {
                error = "Android couldn’t change the microphone setting.";
                flags = readPrivacy(active);
                android.util.Log.w("MicControl", "Microphone action failed", e);
            }
            final String result = error;
            final int state = flags;
            final Boolean muteState = isMuted;
            main.post(() -> complete(active, state, muteState, result));
        });
        if (target && !deviceAccess) startMonitor();
    }

    void notifyViews() {
        updateRoutes();
        for (Runnable observer : Set.copyOf(observers)) observer.run();
    }
}
