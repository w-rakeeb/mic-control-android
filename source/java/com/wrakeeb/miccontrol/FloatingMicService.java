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
    static final String HIDE = "hide_floating", PROTECT = "protect_microphone";
    static final String MONITOR = "monitor_mute";
    static final String UNLOCK_BY_TAPS = "unlock_touches_by_taps";
    private static final String CHANNEL = "floating_control";
    static final String SIZE = "size", LABEL = "label", OPACITY = "opacity", SNAP = "snap", MODE = "mode";
    static final String ACTION = "floating_action", CARD = "card_color";
    static final String KEEP = "keep_after_recents", HOLD_MENU = "hold_menu", CLASSIC = "classic_icon";
    private static final String SHOWING = "floating_requested";
    static final int QUICK = 0, ACCESS = 1, TALK = 2;
    static final String X = "position_x", Y = "position_y";
    static final int[] SIZES = {48, 56, 68};
    static final int[] OPACITIES = {70, 85, 100};
    private MicController mic;
    private MuteWatchdog watchdog;
    private WindowManager windows;
    private WindowManager.LayoutParams layout;
    private Ui.Bubble bubble;
    private View menu;
    private boolean observed, stopWhenIdle, dragging, menuOpened, cancelled;
    private String notificationTitle;
    private final Runnable observer = this::render;
    private final Runnable openHoldMenu = () -> {
        menuOpened = true;
        showMenu();
    };
    private final Runnable beginTalk = () -> {
        if (bubble != null && bubble.isShown() && !dragging
                && !getSystemService(KeyguardManager.class).isKeyguardLocked()) mic.talk(this, true);
    };
    private final SharedPreferences.OnSharedPreferenceChangeListener options = (p, key) -> {
        if (ACTION.equals(key) || HOLD_MENU.equals(key) || RadialMenu.KEY.equals(key)) {
            cancelHold();
            closeMenu();
            mic.cancelConfirmation();
        }
        if (SIZE.equals(key) || LABEL.equals(key) || OPACITY.equals(key) || CARD.equals(key)
                || ACTION.equals(key) || HOLD_MENU.equals(key) || CLASSIC.equals(key) || MicController.ADVANCED.equals(key)
                || X.equals(key) || Y.equals(key) || "appearance_palette".equals(key)) {
            closeMenu();
            configure();
        }
    };
    private final BroadcastReceiver screen = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) {
                cancelHold();
                mic.cancelConfirmation();
                closeMenu();
                if (bubble != null) bubble.setVisibility(View.INVISIBLE);
            }
            else if (bubble != null) visibleWhenUnlocked();
        }
    };
    private boolean screenRegistered;
    private float downX, downY;
    private int startX, startY;

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        mic = MicController.of(this);
        watchdog = new MuteWatchdog(this, mic);
    }

    static int action(SharedPreferences prefs) {
        int saved = prefs.getInt(ACTION, prefs.getBoolean(MODE, false) ? ACCESS : QUICK);
        return saved == ACCESS && !MicController.advancedRequested(prefs) ? QUICK : saved;
    }

    @Override public int onStartCommand(Intent intent, int flags, int id) {
        String action = intent == null ? null : intent.getAction();
        if (HIDE.equals(action) || intent == null && !keepFloating() && !mic.needsProtection()) {
            hide();
            return START_NOT_STICKY;
        }
        boolean show = intent == null ? keepFloating() : action == null;
        startControls(show, PROTECT.equals(action));
        return bubble != null || mic.needsProtection() || PROTECT.equals(action) || MONITOR.equals(action)
                ? START_STICKY : START_NOT_STICKY;
    }

    private void startControls(boolean show, boolean protect) {
        stopWhenIdle = false;
        if (show && !Settings.canDrawOverlays(this)) {
            mic.notice = "Allow display over other apps to show the floating button.";
            mic.notifyViews();
            hide();
            return;
        }
        try {
            String title = protectionTitle();
            Notification notification = notification(title);
            if (Build.VERSION.SDK_INT >= 34) startForeground(41, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            else startForeground(41, notification);
            notificationTitle = title;
            if (!observed) {
                observed = true;
                mic.observe(observer);
                IntentFilter events = new IntentFilter(Intent.ACTION_SCREEN_OFF);
                events.addAction(Intent.ACTION_SCREEN_ON);
                events.addAction(Intent.ACTION_USER_PRESENT);
                if (Build.VERSION.SDK_INT >= 33) registerReceiver(screen, events, Context.RECEIVER_EXPORTED);
                else registerReceiver(screen, events);
                screenRegistered = true;
            }
            if (protect && !mic.hardLock) mic.setHardLock(true);
            if (show && bubble == null) {
                attach();
                mic.armTalk();
                mic.preferences.edit().putBoolean(SHOWING, true).apply();
            }
            stopWhenIdle = bubble == null;
            render();
        } catch (RuntimeException e) {
            android.util.Log.w("MicControl", "Floating button failed", e);
            mic.notice = "Android couldn’t show the floating button.";
            mic.notifyViews();
            hide();
        }
    }

    private String protectionTitle() {
        if (mic.hardLock) return mic.lockVerified() ? "Microphone locked" : "Hard Lock needs attention";
        if (mic.talking()) return "Push to talk active";
        if (mic.keepingMute() || mic.talkArmed()) return !mic.muteKnown ? "Checking microphone mute"
                : mic.muted ? "Microphone muted" : "Check microphone mute";
        return "Floating microphone control";
    }

    private Notification notification(String title) {
        NotificationManager manager = getSystemService(NotificationManager.class);
        NotificationChannel channel = new NotificationChannel(CHANNEL, "Floating microphone control", NotificationManager.IMPORTANCE_LOW);
        channel.setShowBadge(false);
        manager.createNotificationChannel(channel);
        PendingIntent open = PendingIntent.getActivity(this, 1,
                new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        PendingIntent hide = PendingIntent.getService(this, 2,
                new Intent(this, FloatingMicService.class).setAction(HIDE), PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder notice = new Notification.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_status)
                .setContentTitle(title)
                .setOngoing(true).setOnlyAlertOnce(true).setVisibility(Notification.VISIBILITY_SECRET);
        notice.setContentIntent(open);
        if (bubble != null || !mic.needsProtection()) {
            notice.addAction(new Notification.Action.Builder(null, "Hide button", hide).build());
        }
        return notice.build();
    }

    private void attach() {
        windows = getSystemService(WindowManager.class);
        bubble = new Ui.Bubble(this);
        bubble.setFocusable(true);
        Ui.pressFeedback(bubble);
        bubble.setMenuAction(this::showMenu);
        bubble.setOnLongClickListener(view -> {
            if (!holdMenu() || mic.talkMode()) return false;
            showMenu();
            return true;
        });
        bubble.setOnClickListener(view -> {
            int action = action(mic.preferences);
            boolean access = action == ACCESS;
            if (getSystemService(KeyguardManager.class).isKeyguardLocked() || mic.busy) return;
            if (mic.hardLock || action == TALK) {
                Toast.makeText(this, mic.hardLock ? "Unlock from Mic Control."
                        : mic.blocked() ? "Allow mic access in Mic Control first." : "Touch and hold to talk.", Toast.LENGTH_SHORT).show();
                return;
            }
            if ((access && !mic.privacyKnown()) || (!access && mic.blocked())) {
                Toast.makeText(this, access ? "Open Mic Control to connect Shizuku."
                        : "Allow microphone access in Mic Control first.", Toast.LENGTH_SHORT).show();
                return;
            }
            mic.toggle(this, access);
            if (mic.pending(this, access)) {
                bubble.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK);
                if (!mic.preferences.getBoolean(LABEL, false)) {
                    Toast.makeText(this, access ? "Tap again to allow mic access" : "Tap again to unmute", Toast.LENGTH_SHORT).show();
                }
            }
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
        mic.floating = true;
        mic.notifyViews();
    }

    private void configure() {
        if (bubble == null || layout == null) return;
        SharedPreferences prefs = mic.preferences;
        layout.height = dp(Ui.Bubble.height(prefs));
        layout.width = dp(Ui.Bubble.width(prefs));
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
                if (menu != null) {
                    cancelled = true;
                    closeMenu();
                    return true;
                }
                downX = event.getRawX();
                downY = event.getRawY();
                startX = layout.x;
                startY = layout.y;
                dragging = false;
                menuOpened = false;
                cancelled = false;
                bubble.setPressed(true);
                // Let movement cancel the opening before a drag can hot-mic the user.
                if (mic.talkMode() && !mic.hardLock) bubble.postDelayed(beginTalk, 170);
                else if (holdMenu()) bubble.postDelayed(openHoldMenu, 650);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (menuOpened || cancelled) return true;
                float dx = event.getRawX() - downX, dy = event.getRawY() - downY;
                if (!dragging && Math.hypot(dx, dy) > ViewConfiguration.get(this).getScaledTouchSlop()) dragging = true;
                if (dragging) {
                    cancelHold();
                    mic.cancelConfirmation();
                    bubble.setPressed(false);
                    Rect space = travel();
                    layout.x = Math.max(space.left, Math.min(space.right, startX + Math.round(dx)));
                    layout.y = Math.max(space.top, Math.min(space.bottom, startY + Math.round(dy)));
                    updateWindow();
                }
                return true;
            case MotionEvent.ACTION_UP:
                boolean talked = cancelHold();
                bubble.setPressed(false);
                if (menuOpened || cancelled) return true;
                if (dragging) {
                    Rect space = travel();
                    if (mic.preferences.getBoolean(SNAP, true)) {
                        layout.x = layout.x - space.left < space.right - layout.x ? space.left : space.right;
                    }
                    float x = space.width() == 0 ? 1 : (layout.x - space.left) / (float) space.width();
                    float y = space.height() == 0 ? 0 : (layout.y - space.top) / (float) space.height();
                    mic.preferences.edit().putFloat(X, x).putFloat(Y, y).apply();
                    updateWindow();
                } else if (!talked) bubble.performClick();
                return true;
            case MotionEvent.ACTION_CANCEL:
            case MotionEvent.ACTION_POINTER_DOWN:
                cancelled = true;
                cancelHold();
                bubble.setPressed(false);
                configure();
                return true;
            default:
                return true;
        }
    }

    private boolean cancelHold() {
        if (bubble != null) {
            bubble.removeCallbacks(beginTalk);
            bubble.removeCallbacks(openHoldMenu);
        }
        return mic.talk(this, false);
    }

    private boolean holdMenu() { return mic.preferences.getBoolean(HOLD_MENU, false); }

    private void showMenu() {
        if (bubble == null || !bubble.isShown() || !holdMenu() || menu != null
                || getSystemService(KeyguardManager.class).isKeyguardLocked()) return;
        cancelHold();
        mic.cancelConfirmation();
        Ui.Palette palette = Ui.palette(mic.preferences);
        FrameLayout panel = new FrameLayout(this) {
            @Override public boolean dispatchKeyEvent(KeyEvent event) {
                if (event.getKeyCode() != KeyEvent.KEYCODE_BACK) return super.dispatchKeyEvent(event);
                if (event.getAction() == KeyEvent.ACTION_UP) closeMenu();
                return true;
            }
        };
        panel.setOnClickListener(view -> closeMenu());
        panel.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        panel.setOnTouchListener((view, event) -> {
            if (event.getActionMasked() != MotionEvent.ACTION_OUTSIDE) return false;
            closeMenu();
            return true;
        });
        String order = RadialMenu.order(mic.preferences.getString(RadialMenu.KEY, RadialMenu.ALL), mic.advanced());
        for (char key : order.toCharArray()) {
            switch (key) {
                case 'A':
                    boolean allow = mic.softwareBlocked();
                    menuAction(panel, palette, allow ? R.drawable.menu_mic : R.drawable.menu_mic_block,
                            mic.hardLock ? "Mic access locked" : !mic.privacyKnown() ? "Android mic access"
                            : allow ? "Allow mic access" : "Block mic access", !mic.hardLock && !mic.busy, () -> {
                        if (!mic.privacyKnown() || mic.softwareBlocked() && mic.guarded()) openApp(MainActivity.OPEN_ACCESS);
                        else if (allow == mic.softwareBlocked()) mic.toggle(this, true);
                    });
                    break;
                case 'L':
                    menuAction(panel, palette, R.drawable.menu_lock,
                            mic.hardLock ? "Release Hard Lock" : "Enable Hard Lock", !mic.busy, () -> {
                        if (mic.hardLock || !mic.privacyKnown()) openApp(MainActivity.OPEN_LOCK);
                        else mic.setHardLock(true);
                    });
                    break;
                case 'T':
                    menuAction(panel, palette, R.drawable.menu_touch, "Lock touches", true, this::lockTouches);
                    break;
                case 'H':
                    menuAction(panel, palette, R.drawable.menu_hide, "Hide floating", true, this::hide);
                    break;
                case 'Q':
                    menuAction(panel, palette, R.drawable.menu_exit, "Quit app", !mic.busy, () -> openApp(MainActivity.OPEN_QUIT));
                    break;
            }
        }

        Rect limits = travel();
        int right = limits.right + layout.width, bottom = limits.bottom + layout.height;
        int count = panel.getChildCount(), size = dp(48);
        int[][] points = RadialMenu.place(new int[]{limits.left, limits.top, right, bottom},
                new int[]{layout.x, layout.y, layout.x + layout.width, layout.y + layout.height},
                count, size, dp(3));
        if (points == null) {
            // An unusually tight safe area still gets the same accessible circular controls.
            points = new int[count][2];
            int columns = Math.min(count, (right - limits.left) / size);
            if (columns == 0 || ((count + columns - 1) / columns) * size > bottom - limits.top) return;
            for (int i = 0; i < count; i++) {
                points[i] = new int[]{limits.left + i % columns * size, limits.top + i / columns * size};
            }
        }
        Rect frame = new Rect();
        for (int[] point : points) frame.union(point[0], point[1], point[0] + size, point[1] + size);
        for (int i = 0; i < count; i++) {
            FrameLayout.LayoutParams target = new FrameLayout.LayoutParams(size, size, Gravity.TOP | Gravity.LEFT);
            target.leftMargin = points[i][0] - frame.left;
            target.topMargin = points[i][1] - frame.top;
            panel.getChildAt(i).setLayoutParams(target);
        }
        WindowManager.LayoutParams pop = new WindowManager.LayoutParams(frame.width(), frame.height(),
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT);
        pop.gravity = Gravity.TOP | Gravity.LEFT;
        pop.x = frame.left;
        pop.y = frame.top;
        pop.setTitle("Mic Control floating menu");
        try {
            windows.addView(panel, pop);
            menu = panel;
            bubble.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            Ui.reveal(panel, 2, .72f, 160);
        } catch (IllegalArgumentException | SecurityException e) {
            android.util.Log.w("MicControl", "Cannot open floating menu", e);
        }
    }

    private void menuAction(FrameLayout panel, Ui.Palette palette, int icon, String label, boolean enabled, Runnable action) {
        ImageButton button = new ImageButton(this);
        button.setContentDescription(label);
        button.setTooltipText(label);
        button.setImageResource(icon);
        button.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        button.setPadding(dp(12), dp(12), dp(12), dp(12));
        button.setStateListAnimator(null);
        int color = icon == R.drawable.menu_exit ? palette.alertFor(palette.surface)
                : enabled ? palette.ink : palette.muted;
        button.setColorFilter(color);
        button.setAlpha(enabled ? 1f : .65f);
        boolean primary = icon == R.drawable.menu_mic || icon == R.drawable.menu_mic_block;
        button.setBackground(Ui.touch(this, primary ? palette.raised : palette.surface, 24, palette.divider));
        button.setEnabled(enabled);
        button.setOnClickListener(view -> {
            closeMenu();
            action.run();
        });
        panel.addView(button);
    }

    private void openApp(String action) {
        mic.floatingDestination = action;
        startActivity(new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
    }

    private void closeMenu() {
        View panel = menu;
        menu = null;
        if (panel != null && panel.isAttachedToWindow()) windows.removeViewImmediate(panel);
    }

    private void lockTouches() {
        cancelHold();
        if (!TouchLockService.ready()) openApp(MainActivity.OPEN_TOUCH_SETUP);
        else if (!TouchLockService.lock()) {
            Toast.makeText(this, "Couldn’t lock screen touches.", Toast.LENGTH_SHORT).show();
        }
    }

    private void render() {
        watchdog.evaluate(false);
        if (stopWhenIdle && !mic.needsProtection() && !mic.busy && bubble == null) stopSelf();
        if (notificationTitle != null) {
            String title = protectionTitle();
            if (!title.equals(notificationTitle)) {
                notificationTitle = title;
                getSystemService(NotificationManager.class).notify(41, notification(title));
            }
        }
        if (bubble == null) return;
        bubble.render(mic);
        if (mic.pending(this, action(mic.preferences) == ACCESS)) bubble.confirming();
        visibleWhenUnlocked();
    }

    private void visibleWhenUnlocked() {
        boolean visible = !TouchLockService.locked() && !mic.customizing && getSystemService(PowerManager.class).isInteractive()
                && !getSystemService(KeyguardManager.class).isKeyguardLocked();
        if (!visible) {
            cancelHold();
            closeMenu();
        }
        bubble.setVisibility(visible ? View.VISIBLE : View.INVISIBLE);
    }

    private void updateWindow() {
        if (bubble.isAttachedToWindow()) {
            try { windows.updateViewLayout(bubble, layout); }
            catch (IllegalArgumentException | SecurityException e) { hide(); }
        }
    }

    @Override public void onConfigurationChanged(Configuration configuration) {
        super.onConfigurationChanged(configuration);
        closeMenu();
        configure();
    }

    @Override public void onTaskRemoved(Intent rootIntent) {
        if (keepFloating()) {
            // OxygenOS can deliver task removal to a recreated service before any start command.
            if (bubble == null) startControls(true, false);
            else {
                cancelHold();
                closeMenu();
            }
        } else if (!observed && mic.needsProtection()) startControls(false, false);
        else hide();
        super.onTaskRemoved(rootIntent);
    }

    static boolean requested(SharedPreferences prefs) { return prefs.getBoolean(SHOWING, false); }

    private boolean keepFloating() { return mic.preferences.getBoolean(KEEP, true) && requested(mic.preferences); }

    static void restoreRecents(Context context) {
        for (ActivityManager.AppTask task : context.getSystemService(ActivityManager.class).getAppTasks()) {
            try {
                if ((task.getTaskInfo().baseIntent.getFlags() & Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS) != 0) {
                    task.setExcludeFromRecents(false);
                }
            }
            catch (IllegalArgumentException | SecurityException ignored) { /* Task was removed in the meantime. */ }
        }
    }

    static void clearFloating(SharedPreferences prefs) {
        prefs.edit().remove(SHOWING).apply();
    }

    private void hide() {
        clearFloating(mic.preferences);
        stopWhenIdle = true;
        detach();
        if (!observed || !mic.needsProtection() && !mic.busy) stopSelf();
        else if (notificationTitle != null) {
            getSystemService(NotificationManager.class).notify(41, notification(notificationTitle));
        }
    }

    private void detach() {
        closeMenu();
        Ui.Bubble attached = bubble;
        bubble = null;
        if (attached != null) {
            mic.preferences.unregisterOnSharedPreferenceChangeListener(options);
            mic.floating = false;
            if (mic.pending(this, false) || mic.pending(this, true)) mic.cancelConfirmation();
            attached.removeCallbacks(beginTalk);
            attached.removeCallbacks(openHoldMenu);
            mic.talk(this, false);
            if (attached.isAttachedToWindow()) windows.removeViewImmediate(attached);
            mic.notifyViews();
        }
    }

    @Override public void onDestroy() {
        if (screenRegistered) unregisterReceiver(screen);
        watchdog.clear();
        notificationTitle = null;
        stopWhenIdle = false;
        if (observed) mic.remove(observer);
        detach();
        super.onDestroy();
    }

    private int dp(int value) { return Ui.dp(this, value); }
}
