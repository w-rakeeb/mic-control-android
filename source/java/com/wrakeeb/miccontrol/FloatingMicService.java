package com.wrakeeb.miccontrol;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.graphics.*;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;

public final class FloatingMicService extends Service {
    private static final String STOP = "com.wrakeeb.miccontrol.HIDE_FLOATING";
    private static final String CHANNEL = "floating_control";
    static final String SIZE = "size", LABEL = "label", OPACITY = "opacity", SNAP = "snap", MODE = "mode";
    static final String X = "position_x", Y = "position_y";
    static final int[] SIZES = {48, 56, 68};
    static final int[] OPACITIES = {70, 85, 100};
    private MicController mic;
    private WindowManager windows;
    private WindowManager.LayoutParams layout;
    private LinearLayout bubble;
    private Ui.MicIcon icon;
    private TextView label;
    private final Runnable observer = this::render;
    private final SharedPreferences.OnSharedPreferenceChangeListener options = (p, key) -> configure();
    private final BroadcastReceiver screen = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (bubble == null) return;
            if (Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) bubble.setVisibility(View.INVISIBLE);
            else visibleWhenUnlocked();
        }
    };
    private boolean screenRegistered;
    private float downX, downY;
    private int startX, startY;
    private boolean dragging;

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public int onStartCommand(Intent intent, int flags, int id) {
        if (intent == null || STOP.equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (bubble != null) return START_NOT_STICKY;
        mic = MicController.of(this);
        if (!Settings.canDrawOverlays(this)) {
            mic.notice = "Allow display over other apps to show the floating button.";
            mic.notifyViews();
            stopSelf();
            return START_NOT_STICKY;
        }
        try {
            Notification notification = notification();
            if (Build.VERSION.SDK_INT >= 34) startForeground(41, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            else startForeground(41, notification);
            attach();
        } catch (RuntimeException e) {
            android.util.Log.w("MicControl", "Floating button failed", e);
            mic.notice = "Android couldn’t show the floating button.";
            mic.notifyViews();
            stopSelf();
        }
        return START_NOT_STICKY;
    }

    private Notification notification() {
        NotificationManager manager = getSystemService(NotificationManager.class);
        NotificationChannel channel = new NotificationChannel(CHANNEL, "Floating microphone control", NotificationManager.IMPORTANCE_LOW);
        channel.setShowBadge(false);
        manager.createNotificationChannel(channel);
        PendingIntent open = PendingIntent.getActivity(this, 1,
                new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        PendingIntent hide = PendingIntent.getService(this, 2,
                new Intent(this, FloatingMicService.class).setAction(STOP), PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_status)
                .setContentTitle("Floating mic button active").setContentIntent(open)
                .setOngoing(true).setOnlyAlertOnce(true).setVisibility(Notification.VISIBILITY_SECRET)
                .addAction(new Notification.Action.Builder(null, "Hide button", hide).build()).build();
    }

    private void attach() {
        windows = getSystemService(WindowManager.class);
        bubble = new LinearLayout(this);
        bubble.setGravity(Gravity.CENTER);
        bubble.setFocusable(true);
        icon = new Ui.MicIcon(this);
        bubble.addView(icon, new LinearLayout.LayoutParams(dp(24), dp(24)));
        label = new TextView(this);
        label.setTextSize(12);
        label.setTextColor(Ui.INK);
        label.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        label.setPadding(dp(7), 0, 0, 0);
        label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        bubble.addView(label);
        bubble.setOnClickListener(view -> {
            boolean access = mic.preferences.getBoolean(MODE, false);
            if (getSystemService(KeyguardManager.class).isKeyguardLocked() || mic.busy) return;
            if ((access && !mic.privacyKnown()) || (!access && mic.blocked())) {
                Toast.makeText(this, access ? "Open Mic Control to connect Shizuku."
                        : "Allow microphone access in Mic Control first.", Toast.LENGTH_SHORT).show();
                return;
            }
            mic.toggle(access);
        });
        bubble.setOnTouchListener((view, event) -> drag(event));
        layout = new WindowManager.LayoutParams(
                dp(56), dp(56), WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        layout.gravity = Gravity.TOP | Gravity.LEFT;
        layout.setTitle("Mic Control floating button");
        configure();
        visibleWhenUnlocked();
        windows.addView(bubble, layout);
        mic.preferences.registerOnSharedPreferenceChangeListener(options);
        IntentFilter events = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        events.addAction(Intent.ACTION_SCREEN_ON);
        events.addAction(Intent.ACTION_USER_PRESENT);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(screen, events, Context.RECEIVER_EXPORTED);
        else registerReceiver(screen, events);
        screenRegistered = true;
        mic.floating = true;
        mic.observe(observer);
        mic.notifyViews();
    }

    private void configure() {
        if (bubble == null || layout == null) return;
        SharedPreferences prefs = mic.preferences;
        int size = SIZES[prefs.getInt(SIZE, 1)];
        boolean named = prefs.getBoolean(LABEL, false);
        layout.height = dp(size);
        layout.width = dp(named ? size + 63 : size);
        label.setVisibility(named ? View.VISIBLE : View.GONE);
        Rect travel = travel();
        layout.x = travel.left + Math.round(travel.width() * prefs.getFloat(X, 1f));
        layout.y = travel.top + Math.round(travel.height() * prefs.getFloat(Y, .68f));
        updateWindow();
        render();
    }

    private Rect travel() {
        WindowMetrics metrics = windows.getCurrentWindowMetrics();
        Rect bounds = metrics.getBounds();
        Insets insets = metrics.getWindowInsets().getInsetsIgnoringVisibility(
                WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
        int left = bounds.left + insets.left + dp(12), top = bounds.top + insets.top + dp(12);
        return new Rect(left, top, Math.max(left, bounds.right - insets.right - layout.width - dp(12)),
                Math.max(top, bounds.bottom - insets.bottom - layout.height - dp(12)));
    }

    private boolean drag(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getRawX();
                downY = event.getRawY();
                startX = layout.x;
                startY = layout.y;
                dragging = false;
                bubble.setPressed(true);
                return true;
            case MotionEvent.ACTION_MOVE:
                float dx = event.getRawX() - downX, dy = event.getRawY() - downY;
                if (!dragging && Math.hypot(dx, dy) > ViewConfiguration.get(this).getScaledTouchSlop()) dragging = true;
                if (dragging) {
                    bubble.setPressed(false);
                    Rect space = travel();
                    layout.x = Math.max(space.left, Math.min(space.right, startX + Math.round(dx)));
                    layout.y = Math.max(space.top, Math.min(space.bottom, startY + Math.round(dy)));
                    updateWindow();
                }
                return true;
            case MotionEvent.ACTION_UP:
                bubble.setPressed(false);
                if (dragging) {
                    Rect space = travel();
                    if (mic.preferences.getBoolean(SNAP, true)) {
                        layout.x = layout.x - space.left < space.right - layout.x ? space.left : space.right;
                    }
                    float x = space.width() == 0 ? 1 : (layout.x - space.left) / (float) space.width();
                    float y = space.height() == 0 ? 0 : (layout.y - space.top) / (float) space.height();
                    mic.preferences.edit().putFloat(X, x).putFloat(Y, y).apply();
                    updateWindow();
                } else bubble.performClick();
                return true;
            case MotionEvent.ACTION_CANCEL:
                bubble.setPressed(false);
                configure();
                return true;
            default:
                return true;
        }
    }

    private void render() {
        if (bubble == null) return;
        boolean off = mic.blocked() || mic.muted;
        boolean access = mic.preferences.getBoolean(MODE, false);
        String state = access && !mic.privacyKnown() ? "Setup"
                : mic.blocked() ? "Blocked" : mic.muted ? "Muted" : "Unmuted";
        String action = access ? (mic.softwareBlocked() ? "allow microphone access" : "block microphone access")
                : (mic.muted ? "unmute microphone" : "mute microphone");
        int fore = off ? Ui.RED : Ui.ACCENT;
        int opacity = OPACITIES[mic.preferences.getInt(OPACITY, 2)];
        int background = (Math.round(255 * opacity / 100f) << 24) | (Ui.PANEL & 0xffffff);
        bubble.setBackground(Ui.touch(this, background, 28, fore));
        icon.style(off, fore, Ui.PANEL);
        label.setText(state);
        bubble.setContentDescription("Mic Control floating button, " + state + ", " + action);
        visibleWhenUnlocked();
    }

    private void visibleWhenUnlocked() {
        boolean visible = !mic.customizing && getSystemService(PowerManager.class).isInteractive()
                && !getSystemService(KeyguardManager.class).isKeyguardLocked();
        bubble.setVisibility(visible ? View.VISIBLE : View.INVISIBLE);
    }

    private void updateWindow() {
        if (bubble.isAttachedToWindow()) {
            try { windows.updateViewLayout(bubble, layout); }
            catch (IllegalArgumentException | SecurityException e) { stopSelf(); }
        }
    }

    @Override public void onConfigurationChanged(Configuration configuration) {
        super.onConfigurationChanged(configuration);
        configure();
    }

    @Override public void onDestroy() {
        if (screenRegistered) unregisterReceiver(screen);
        if (mic != null) {
            mic.preferences.unregisterOnSharedPreferenceChangeListener(options);
            mic.remove(observer);
            mic.floating = false;
            mic.notifyViews();
        }
        if (bubble != null && bubble.isAttachedToWindow()) windows.removeViewImmediate(bubble);
        bubble = null;
        super.onDestroy();
    }

    private int dp(int value) { return Ui.dp(this, value); }
}
