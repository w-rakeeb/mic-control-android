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
    private final Set<Runnable> observers = new LinkedHashSet<>();
    private final Shizuku.UserServiceArgs args;

    private IPrivacyShell shell;
    private boolean connecting, reading;
    boolean muted, muteKnown, busy, floating, customizing;
    int privacy = PrivacyState.UNKNOWN;
    String notice = "";

    private final BroadcastReceiver muteChanged = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent intent) {
            if (!busy) refresh();
        }
    };
    private final ServiceConnection connection = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName name, IBinder binder) {
            if (observers.isEmpty()) return;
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
            if (context.getSystemService(PowerManager.class).isInteractive()) refresh();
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
        preferences = context.getSharedPreferences("floating", Context.MODE_PRIVATE);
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
        observer.run();
    }

    void remove(Runnable observer) {
        if (!observers.remove(observer) || !observers.isEmpty()) return;
        main.removeCallbacks(poll);
        main.removeCallbacks(timeout);
        context.unregisterReceiver(muteChanged);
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
        if (observers.isEmpty() || !supportsPrivacy || shell != null || connecting || !Shizuku.pingBinder()) return;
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

    void refresh() {
        if (busy || reading || observers.isEmpty()) return;
        IPrivacyShell active = shell;
        reading = true;
        worker.execute(() -> {
            int flags = readPrivacy(active);
            Boolean isMuted = tryMuteState();
            main.post(() -> {
                reading = false;
                if (busy) return;
                boolean changed = muteKnown != (isMuted != null) || isMuted != null && muted != isMuted;
                muteKnown = isMuted != null;
                if (muteKnown) muted = isMuted;
                if (active == shell && privacy != flags) {
                    privacy = flags;
                    changed = true;
                }
                if (changed) notifyViews();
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

    void toggle(boolean deviceAccess) {
        if (busy || !deviceAccess && !muteKnown) return;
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
        boolean target = deviceAccess ? !softwareBlocked() : !initialMute;
        busy = true;
        notice = "";
        notifyViews();
        worker.execute(() -> {
            String error = "";
            int flags = PrivacyState.UNKNOWN;
            Boolean isMuted = initialMute;
            try {
                if (deviceAccess) {
                    flags = active.setBlocked(USER, target);
                    if (flags == PrivacyState.UNKNOWN || PrivacyState.softwareBlocked(flags) != target) {
                        error = "Android didn’t confirm the access change.";
                    }
                } else {
                    flags = readPrivacy(active);
                    if (PrivacyState.blocked(flags)) {
                        error = "Allow microphone access before changing quick mute.";
                    } else {
                        audio.setMicrophoneMute(target);
                        if (audio.isMicrophoneMute() != target) SystemClock.sleep(150);
                    }
                }
                isMuted = tryMuteState();
                if (error.isEmpty() && !deviceAccess && (isMuted == null || isMuted != target)) {
                    error = "Android didn’t confirm the mute change.";
                }
            } catch (Exception e) {
                error = "Android couldn’t change the microphone setting.";
                flags = readPrivacy(active);
                android.util.Log.w("MicControl", "Microphone action failed", e);
            }
            final String result = error;
            final int state = flags;
            final Boolean muteState = isMuted;
            main.post(() -> {
                if (active == shell) privacy = state;
                muteKnown = muteState != null;
                if (muteKnown) muted = muteState;
                busy = false;
                notice = result;
                notifyViews();
            });
        });
    }

    void notifyViews() { for (Runnable observer : Set.copyOf(observers)) observer.run(); }
}
