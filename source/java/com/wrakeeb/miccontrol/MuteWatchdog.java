package com.wrakeeb.miccontrol;

import android.app.*;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

/** One notification per incident. Never repeat a sound on each poll. */
final class MuteWatchdog {
    static final String CHANNEL = "microphone_protection";
    private static final int ID = 42;
    private final Context context;
    private final MicController mic;
    private final NotificationManager manager;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable verify = () -> evaluate(true);
    private MuteGuard.Risk incident = MuteGuard.Risk.NONE;
    private long lastSignal = -30000;

    MuteWatchdog(Context context, MicController mic) {
        this.context = context;
        this.mic = mic;
        manager = context.getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel(CHANNEL,
                "Mute protection alerts", NotificationManager.IMPORTANCE_HIGH));
    }

    void evaluate(boolean delayed) {
        if (!mic.preferences.getBoolean(MicController.ALERTS, true) || !mic.needsProtection() && !mic.busy) {
            clear();
            return;
        }
        if (mic.busy || mic.quitting) return;
        MuteGuard.Risk risk = mic.risk();
        if (risk == MuteGuard.Risk.UNKNOWN_MUTE || risk == MuteGuard.Risk.CHECK_LOCK) {
            // Give the initial Android read and Shizuku bind time to finish.
            if (!delayed && incident == MuteGuard.Risk.NONE) {
                if (!main.hasCallbacks(verify)) main.postDelayed(verify, 1600);
                return;
            }
        }
        main.removeCallbacks(verify);
        if (risk == incident) return;
        boolean recovered = risk == MuteGuard.Risk.NONE;
        incident = risk;
        long now = SystemClock.elapsedRealtime();
        boolean silent = recovered || now - lastSignal < 30000;
        if (!silent) lastSignal = now;
        String title = recovered ? "Mic protection restored" :
                risk == MuteGuard.Risk.MUTE_LOST ? "Microphone mute interrupted" :
                risk == MuteGuard.Risk.LOCK_LOST ? "Hard Lock interrupted" :
                risk == MuteGuard.Risk.CHECK_LOCK ? "Check Hard Lock" : "Check microphone mute";
        String message = recovered ? "Protection was interrupted. Android now reports the mic is muted."
                : "Your microphone may be live. Tap to check Mic Control.";
        PendingIntent open = PendingIntent.getActivity(context, ID, new Intent(context, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder alert = new Notification.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_status).setContentIntent(open)
                .setVisibility(Notification.VISIBILITY_PRIVATE).setCategory(Notification.CATEGORY_STATUS)
                .setOnlyAlertOnce(silent).setAutoCancel(true).setContentTitle(title)
                .setContentText(message).setStyle(new Notification.BigTextStyle().bigText(message));
        if (recovered) alert.setTimeoutAfter(15000);
        if (manager.areNotificationsEnabled()) manager.notify(ID, alert.build());
    }

    void clear() {
        main.removeCallbacks(verify);
        incident = MuteGuard.Risk.NONE;
        manager.cancel(ID);
    }
}
