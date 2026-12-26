package com.wrakeeb.miccontrol;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.Insets;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.*;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Button;
import android.widget.FrameLayout;

public final class TouchLockService extends AccessibilityService {
    private static TouchLockService connected;
    private FrameLayout shield;
    private WindowManager windows;
    private boolean registered, armed;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable resume = () -> { if (armed) showShield(); };
    private final BroadcastReceiver screen = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) {
                main.removeCallbacks(resume);
                detachShield();
            } else restoreShield();
        }
    };

    static boolean ready() { return connected != null; }
    static boolean locked() { return ready() && connected.shield != null; }
    static boolean lock() {
        if (!ready() || !connected.showShield()) return false;
        connected.armed = true;
        return true;
    }
    static void release() { if (ready()) connected.unlock(); }

    @Override protected void onServiceConnected() {
        if (!registered) {
            IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_OFF);
            filter.addAction(Intent.ACTION_SCREEN_ON);
            filter.addAction(Intent.ACTION_USER_PRESENT);
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(screen, filter, Context.RECEIVER_EXPORTED);
            else registerReceiver(screen, filter);
            registered = true;
        }
        windows = getSystemService(WindowManager.class);
        connected = this;
    }

    @SuppressWarnings("deprecation")
    private boolean showShield() {
        if (shield != null) return true;
        if (!getSystemService(PowerManager.class).isInteractive()
                || getSystemService(KeyguardManager.class).isKeyguardLocked()) return false;

        MicController mic = MicController.of(this);
        Ui.Palette palette = Ui.palette(mic.preferences);
        WindowMetrics metrics = windows.getCurrentWindowMetrics();
        Rect screen = metrics.getBounds();
        Insets safe = metrics.getWindowInsets().getInsetsIgnoringVisibility(
                WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());

        FrameLayout overlay = new FrameLayout(this);
        overlay.setOnTouchListener((view, event) -> true);
        overlay.setSystemUiVisibility(View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        Button unlock = new Button(this);
        boolean taps = mic.preferences.getBoolean(FloatingMicService.UNLOCK_BY_TAPS, false);
        unlock.setText(taps ? "Tap 3 times to unlock" : "Hold to unlock touches");
        unlock.setAllCaps(false);
        unlock.setMinHeight(Ui.dp(this, 48));
        unlock.setMinWidth(Ui.dp(this, 200));
        unlock.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), 0);
        unlock.setStateListAnimator(null);
        unlock.setTypeface(palette.face(this, 500));
        Ui.buttonStyle(unlock, palette.raised, palette.ink);
        if (taps) {
            unlock.setOnClickListener(new View.OnClickListener() {
                private int count;
                private long lastTap;
                private final Runnable reset = () -> {
                    count = 0;
                    unlock.setText("Tap 3 times to unlock");
                };

                @Override public void onClick(View view) {
                    long now = SystemClock.uptimeMillis();
                    unlock.removeCallbacks(reset);
                    if (now - lastTap > 700) count = 0;
                    lastTap = now;
                    if (++count == 3) unlock();
                    else {
                        unlock.setText(count == 1 ? "Tap twice more" : "Tap once more");
                        unlock.postDelayed(reset, 700);
                    }
                }
            });
        } else {
            unlock.setOnLongClickListener(view -> { unlock(); return true; });
        }
        FrameLayout.LayoutParams position = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        position.topMargin = safe.top + Ui.dp(this, 16);
        overlay.addView(unlock, position);

        // A focusable fullscreen Accessibility window receives edge gestures before System UI.
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(screen.width(), screen.height(),
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_FULLSCREEN | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.LEFT;
        params.setTitle("Mic Control touch lock");
        try {
            windows.addView(overlay, params);
            shield = overlay;
            mic.notifyViews();
            return true;
        } catch (WindowManager.BadTokenException | SecurityException e) {
            android.util.Log.w("MicControl", "Could not show Touch Lock", e);
            return false;
        }
    }

    private void unlock() {
        armed = false;
        main.removeCallbacks(resume);
        detachShield();
    }

    private void restoreShield() {
        if (!armed) return;
        main.removeCallbacks(resume);
        if (!showShield()) main.postDelayed(resume, 300);
    }

    private void detachShield() {
        FrameLayout overlay = shield;
        if (overlay == null) return;
        shield = null;
        if (overlay.isAttachedToWindow()) windows.removeViewImmediate(overlay);
        MicController.of(this).notifyViews();
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {}

    @Override public void onInterrupt() {}

    @Override public boolean onUnbind(Intent intent) {
        disconnect();
        return super.onUnbind(intent);
    }

    @Override public void onConfigurationChanged(Configuration configuration) {
        super.onConfigurationChanged(configuration);
        detachShield();
        restoreShield();
    }

    private void disconnect() {
        unlock();
        if (connected == this) connected = null;
        if (registered) {
            unregisterReceiver(screen);
            registered = false;
        }
    }

    @Override public void onDestroy() {
        disconnect();
        super.onDestroy();
    }
}
