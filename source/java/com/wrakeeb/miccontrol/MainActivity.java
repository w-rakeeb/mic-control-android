package com.wrakeeb.miccontrol;

import android.Manifest;
import android.animation.ValueAnimator;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Insets;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.function.IntConsumer;

public final class MainActivity extends Activity {
    private static final int NOTIFICATIONS = 3;
    static final String OPEN_ACCESS = "com.wrakeeb.miccontrol.ACCESS",
            OPEN_LOCK = "com.wrakeeb.miccontrol.LOCK", OPEN_QUIT = "com.wrakeeb.miccontrol.QUIT",
            OPEN_TOUCH_SETUP = "com.wrakeeb.miccontrol.TOUCH_SETUP";
    private MicController mic;
    private Ui.Palette palette;
    private TextView quickLabel, status, description, accessValue, notice, floatingHint, lockValue;
    private LinearLayout primary, lockHeading;
    private Button mute, access, floating, lock, quit;
    private Ui.LiquidToggle floatingSwitch;
    private Ui.MicIcon micIcon;
    private Ui.MicState micState;
    private boolean awaitingOverlay;
    private Dialog customization;
    private Ui.Bubble preview;
    private final Runnable observer = this::render;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        mic = MicController.of(this);
        awaitingOverlay = saved != null && saved.getBoolean("awaitingOverlay");
        palette = Ui.palette(mic.preferences);
        showScreen();
    }

    @Override protected void onResume() {
        super.onResume();
        mic.customizing = customization != null && customization.isShowing();
        mic.observe(observer);
        mic.notifyViews();
        mic.refresh();
        if (!mic.floating && mic.preferences.getBoolean(FloatingMicService.KEEP, true)
                && FloatingMicService.requested(mic.preferences) && Settings.canDrawOverlays(this)) startFloating();
        else if (mic.needsProtection()) startControl(FloatingMicService.MONITOR);
        else mic.armTalk();
        FloatingMicService.restoreRecents(this);
        if (awaitingOverlay) {
            awaitingOverlay = false;
            if (Settings.canDrawOverlays(this)) enableFloating();
        }
        String action = mic.floatingDestination;
        mic.floatingDestination = null;
        if (action != null) {
            if (customization != null) customization.dismiss();
            if (OPEN_ACCESS.equals(action)) {
                if (mic.advanced()) mic.requestAccess(this);
                else handleAccess();
            }
            else if (OPEN_LOCK.equals(action)) handleHardLock();
            else if (OPEN_TOUCH_SETUP.equals(action)) {
                showSettings();
                lockTouches();
            }
            else confirmQuit();
        }
    }

    @Override protected void onPause() {
        mic.talk(this, false);
        mic.cancelConfirmation();
        mic.remove(observer);
        mic.customizing = false;
        mic.notifyViews();
        super.onPause();
    }

    @Override public void onBackPressed() {
        moveTaskToBack(true);
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (!focused && mic != null) mic.talk(this, false);
    }

    @Override protected void onDestroy() {
        if (customization != null) customization.dismiss();
        super.onDestroy();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putBoolean("awaitingOverlay", awaitingOverlay);
        super.onSaveInstanceState(state);
    }

    private void showScreen() {
        micState = null;
        getWindow().setStatusBarColor(palette.background);
        getWindow().setNavigationBarColor(palette.background);
        setContentView(makeScreen());
        setSystemBarIcons(getWindow());
        Ui.reveal(primary, 10, .78f, 310);
    }

    private void setSystemBarIcons(Window window) {
        WindowInsetsController controller = window.getInsetsController();
        if (controller == null) return;
        int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
        controller.setSystemBarsAppearance(palette.lightChrome ? mask : 0, mask);
    }

    private ScrollView makeScreen() {
        ScrollView page = new ScrollView(this);
        page.setBackgroundColor(palette.background);
        page.setFillViewport(true);
        page.setClipToPadding(false);
        LinearLayout outer = column();
        outer.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        outer.setPadding(dp(20), dp(10), dp(20), dp(24));
        page.addView(outer);
        LinearLayout content = column();
        int width = Math.min(getResources().getDisplayMetrics().widthPixels - dp(40), dp(520));
        outer.addView(content, new LinearLayout.LayoutParams(width, -2));

        LinearLayout header = row();
        ImageView mark = new ImageView(this);
        mark.setImageResource(R.drawable.ic_app);
        mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        header.addView(mark, new LinearLayout.LayoutParams(dp(32), dp(32)));
        TextView name = text("Mic Control", 21, palette.ink, true);
        name.setPadding(dp(10), 0, 0, 0);
        name.setAccessibilityHeading(true);
        header.addView(name, weighted());
        Button settings = button("Settings", this::showSettings);
        header.addView(settings, new LinearLayout.LayoutParams(-2, -2));
        content.addView(header, margin(7, 24));

        primary = column();
        primary.setPadding(dp(18), dp(19), dp(18), dp(16));
        LinearLayout identity = row();
        LinearLayout titles = column();
        quickLabel = text("Quick mute", 15, palette.onAccent, true);
        titles.addView(quickLabel);
        status = text("Checking…", 38, palette.onAccent, true);
        status.setTypeface(palette.face(this, 700));
        status.setLetterSpacing(palette.customFont() ? 0 : -.045f);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        titles.addView(status, margin(6, 0));
        identity.addView(titles, weighted());
        micIcon = new Ui.MicIcon(this);
        LinearLayout.LayoutParams emblem = new LinearLayout.LayoutParams(dp(53), dp(53));
        emblem.leftMargin = dp(10);
        identity.addView(micIcon, emblem);
        primary.addView(identity);
        description = text("", 14, palette.muted, false);
        description.setVisibility(View.GONE);
        primary.addView(description, margin(4, 0));
        mute = button("Mute microphone", () -> {
            if (mic.talkMode()) Toast.makeText(this, "Touch and hold to talk.", Toast.LENGTH_SHORT).show();
            else mic.toggle(this, false);
        });
        mute.setOnTouchListener((view, event) -> {
            if (!mic.talkMode()) return false;
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    mute.setPressed(mic.talk(this, true));
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (event.getX() < 0 || event.getX() > view.getWidth()
                            || event.getY() < 0 || event.getY() > view.getHeight()) {
                        mic.talk(this, false);
                        mute.setPressed(false);
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                case MotionEvent.ACTION_POINTER_DOWN:
                    mic.talk(this, false);
                    mute.setPressed(false);
                    return true;
                default: return true;
            }
        });
        mute.setOnKeyListener((view, key, event) -> {
            if (!mic.talkMode() || key != KeyEvent.KEYCODE_SPACE && key != KeyEvent.KEYCODE_ENTER
                    && key != KeyEvent.KEYCODE_DPAD_CENTER) return false;
            if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) mic.talk(this, true);
            if (event.getAction() == KeyEvent.ACTION_UP) mic.talk(this, false);
            return true;
        });
        mute.setMinHeight(dp(54));
        primary.addView(mute, margin(18, 0));
        content.addView(primary);

        LinearLayout privacy = column();
        LinearLayout privacyHeading = row();
        heading(privacyHeading, "Microphone access", "Apps receive silence while blocked.");
        accessValue = sectionValue(privacyHeading);
        privacy.addView(privacyHeading);
        access = button("Connect Shizuku", this::handleAccess);
        privacy.addView(access, margin(12, 0));
        content.addView(privacy, margin(23, 0));
        divider(content, 19);

        LinearLayout quick = column();
        LinearLayout floatingHeading = row();
        floatingHint = heading(floatingHeading, "Floating button", "Tap to toggle. Drag to move.");
        floatingSwitch = new Ui.LiquidToggle(this);
        floatingSwitch.setContentDescription("Show or hide floating button");
        floatingSwitch.setFocusable(true);
        floatingSwitch.setOnClickListener(view -> toggleFloating());
        LinearLayout.LayoutParams switchSpace = new LinearLayout.LayoutParams(dp(48), dp(48));
        switchSpace.leftMargin = dp(8);
        floatingHeading.addView(floatingSwitch, switchSpace);
        quick.addView(floatingHeading);
        LinearLayout actions = row();
        floating = button("Show button", this::toggleFloating);
        actions.addView(floating, weighted());
        Button custom = button("Customize", this::customize);
        LinearLayout.LayoutParams customSpace = weighted();
        customSpace.leftMargin = dp(8);
        actions.addView(custom, customSpace);
        quick.addView(actions, margin(12, 0));
        content.addView(quick, margin(17, 0));

        divider(content, 19);
        lockHeading = row();
        heading(lockHeading, "Hard Lock", "Use Android’s privacy switch to keep apps muted.");
        lockValue = sectionValue(lockHeading);
        content.addView(lockHeading, margin(17, 0));
        lock = button("Enable Hard Lock", this::handleHardLock);
        content.addView(lock, margin(12, 0));
        quit = button("Quit app", this::confirmQuit);
        content.addView(quit, margin(10, 0));

        notice = text("", 14, palette.accentFor(palette.background), false);
        notice.setVisibility(View.GONE);
        notice.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        content.addView(notice, margin(12, 0));
        render();
        return page;
    }

    private void render() {
        if (status == null) return;
        boolean blocked = mic.blocked();
        boolean muted = mic.muted;
        boolean talkMode = mic.talkMode();
        quickLabel.setText(talkMode ? "Push to talk" : mic.keepingMute() && mic.muteKnown && muted
                ? "Maintained mute" : "Quick mute");
        Ui.MicState state = blocked ? Ui.MicState.BLOCKED : !mic.muteKnown ? Ui.MicState.CHECKING
                : muted ? Ui.MicState.MUTED : Ui.MicState.UNMUTED;
        if (state != micState) {
            boolean animate = micState != null && status.isShown();
            micState = state;
            boolean open = state == Ui.MicState.UNMUTED;
            boolean closed = state == Ui.MicState.BLOCKED || state == Ui.MicState.MUTED;
            int surface = open ? palette.accent : closed ? palette.muteSurface : palette.surface;
            int ink = open ? palette.onAccent : closed ? palette.alert : palette.ink;
            primary.setBackground(Ui.shape(this, surface, 16, 0));
            quickLabel.setTextColor(ink);
            status.setTextColor(ink);
            description.setTextColor(ink);
            micIcon.style(closed, ink, surface);
            Ui.buttonStyle(mute, open ? palette.onAccent : closed ? palette.alert : palette.raised,
                    open ? palette.primaryButtonInk() : closed ? palette.muteSurface : palette.ink);
            if (animate) Ui.reveal(status, 6, .48f, 255);
        }
        status.setText(mic.hardLock ? mic.lockVerified() ? "Mic locked" : "Check Hard Lock"
                : blocked ? "Access blocked" : !mic.muteKnown ? "Checking…" : muted ? "Muted"
                : talkMode && mic.talking() ? "Talking" : "Unmuted");
        micIcon.locked(mic.lockVerified());
        boolean hardwareOnly = mic.privacyKnown() && (mic.privacy & PrivacyState.HARDWARE) != 0 && !mic.softwareBlocked();
        description.setText(mic.hardLock ? "Release Hard Lock below to change microphone access."
                : hardwareOnly ? "Turn the hardware switch back on."
                : blocked ? "Allow access under Microphone access." : "Release to mute. Holds end after 30 seconds.");
        description.setVisibility(blocked || mic.hardLock || talkMode ? View.VISIBLE : View.GONE);
        mute.setText(talkMode ? mic.talking() ? "Release to mute" : "Hold to talk"
                : mic.pending(this, false) ? "Tap again to unmute"
                : muted ? mic.guarded() ? "Double tap to unmute" : "Unmute microphone" : "Mute microphone");
        mute.setVisibility(blocked || mic.hardLock ? View.GONE : View.VISIBLE);
        mute.setEnabled(mic.muteKnown && !blocked && (!mic.busy || mic.talking()) && !mic.quitting);
        accessValue.setText(mic.privacyKnown() ? blocked ? "Blocked" : "Allowed"
                : mic.connecting() ? "Connecting…" : !mic.advanced() || !mic.supportsPrivacy ? "In Settings" : "Needs setup");
        accessValue.setTextColor(blocked ? palette.alertFor(palette.background)
                : mic.privacyKnown() ? palette.accentFor(palette.background) : palette.muted);
        if (!mic.advanced() || !mic.supportsPrivacy) access.setText("Open Android privacy settings");
        else if (mic.connecting()) access.setText("Connecting to Shizuku…");
        else if (mic.privacyKnown()) {
            if (hardwareOnly) access.setText("Hardware switch is off");
            else access.setText(mic.pending(this, true) ? "Tap again to allow access"
                    : mic.softwareBlocked() ? mic.guarded() ? "Double tap to allow access" : "Allow mic access" : "Block mic access");
        } else access.setText(mic.hasBridge() ? "Refresh mic access" : "Connect Shizuku");
        access.setEnabled(!mic.hardLock && !mic.talking() && !mic.busy && !mic.quitting && !mic.connecting()
                && (!mic.privacyKnown() || (mic.privacy & PrivacyState.HARDWARE) == 0 || mic.softwareBlocked()));

        floatingHint.setText(talkMode ? "Hold to talk. Drag to move."
                : mic.guarded() ? "Tap to mute. Double tap to unmute." : "Tap to toggle. Drag to move.");
        floatingSwitch.show(mic.floating, palette.divider,
                Ui.blend(palette.background, palette.accentFor(palette.background), .50f),
                palette.lightChrome ? 0xff151820 : 0xfffafbfc);
        floating.setText(mic.floating ? "Hide button" : "Show button");
        if (mic.hardLock && !mic.privacyKnown()) lock.setText("Reconnect Shizuku");
        else lock.setText(mic.hardLock ? "Release Hard Lock" : "Enable Hard Lock");
        lockValue.setText(mic.hardLock ? mic.lockVerified() ? "Locked" : "Check lock" : "Off");
        lockValue.setTextColor(mic.hardLock ? palette.alertFor(palette.background) : palette.muted);
        lock.setEnabled(!mic.busy && !mic.talking() && !mic.quitting && !mic.connecting());
        lock.setVisibility(mic.advanced() ? View.VISIBLE : View.GONE);
        lockHeading.setVisibility(mic.advanced() ? View.VISIBLE : View.GONE);
        quit.setEnabled(!mic.busy && !mic.quitting);
        notice.setText(mic.notice);
        notice.setVisibility(mic.notice.isEmpty() ? View.GONE : View.VISIBLE);
        if (preview != null) preview.render(mic);
    }

    private void handleHardLock() {
        if (!mic.supportsPrivacy) {
            open(new Intent(Settings.ACTION_PRIVACY_SETTINGS));
        } else if (!mic.privacyKnown()) {
            mic.requestAccess(this);
        } else if (mic.hardLock) {
            new AlertDialog.Builder(this).setTitle("Release Hard Lock?")
                    .setMessage("The previous Android mic access setting will be restored. Apps may be able to use your microphone again.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Release lock", (dialog, which) -> mic.setHardLock(false))
                    .show();
        } else startControl(FloatingMicService.PROTECT);
    }

    private void startControl(String action) {
        try {
            startForegroundService(new Intent(this, FloatingMicService.class).setAction(action));
        } catch (RuntimeException e) {
            mic.notice = "Android couldn’t start the background control.";
            render();
        }
    }

    private void lockTouches() {
        if (!TouchLockService.ready()) {
            new AlertDialog.Builder(this).setTitle("Enable Touch Lock")
                    .setMessage("Enable Mic Control Touch Lock in Android Accessibility. It only shows a touch shield when you start it. Return here and choose Lock touches again.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Open Accessibility", (dialog, which) -> open(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)))
                    .show();
        } else if (TouchLockService.lock()) {
            if (customization != null) customization.dismiss();
        } else {
            Toast.makeText(this, "Couldn’t lock screen touches.", Toast.LENGTH_SHORT).show();
        }
    }

    private void confirmQuit() {
        new AlertDialog.Builder(this).setTitle("Quit Mic Control?")
                .setMessage("The floating button will close and the microphone settings will return to their pre-session state.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Restore and quit", (dialog, which) -> mic.quit(() -> {
                    TouchLockService.release();
                    FloatingMicService.clearFloating(mic.preferences);
                    stopService(new Intent(this, FloatingMicService.class));
                    finishAndRemoveTask();
                }))
                .show();
    }

    private void handleAccess() {
        if (!mic.advanced() || !mic.supportsPrivacy) open(new Intent(Settings.ACTION_PRIVACY_SETTINGS));
        else if (!mic.privacyKnown()) mic.requestAccess(this);
        else mic.toggle(this, true);
    }

    private void toggleFloating() {
        Intent service = new Intent(this, FloatingMicService.class);
        if (mic.floating) {
            startService(service.setAction(FloatingMicService.HIDE));
        } else if (!Settings.canDrawOverlays(this)) {
            awaitingOverlay = true;
            open(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
        } else enableFloating();
    }

    private void enableFloating() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                && !mic.preferences.getBoolean("notification_prompted", false)) {
            mic.preferences.edit().putBoolean("notification_prompted", true).apply();
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, NOTIFICATIONS);
        } else startFloating();
    }

    @Override public void onRequestPermissionsResult(int request, String[] permissions, int[] grants) {
        super.onRequestPermissionsResult(request, permissions, grants);
        if (request == NOTIFICATIONS) startFloating();
    }

    private void startFloating() {
        if (!Settings.canDrawOverlays(this)) return;
        try {
            startForegroundService(new Intent(this, FloatingMicService.class));
        } catch (RuntimeException e) {
            mic.notice = "Android couldn’t start the floating button.";
            render();
        }
    }

    private void customize() {
        SharedPreferences prefs = mic.preferences;
        LinearLayout sheet = column();
        sheet.addView(panelHeader("Floating button", () -> customization.dismiss()));

        ScrollView scroll = new ScrollView(this);
        scroll.setClipToPadding(false);
        LinearLayout options = column();
        options.setPadding(dp(20), dp(6), dp(20), dp(20));
        scroll.addView(options);
        sheet.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        FrameLayout previewSurface = new FrameLayout(this);
        previewSurface.setBackground(Ui.shape(this, palette.background, 12, 0));
        TextView previewLabel = text("Preview", 13, palette.muted, true);
        FrameLayout.LayoutParams labelSpace = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START);
        labelSpace.setMargins(dp(12), dp(9), dp(12), 0);
        previewSurface.addView(previewLabel, labelSpace);
        preview = new Ui.Bubble(this);
        FrameLayout.LayoutParams previewSpace = new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER);
        previewSpace.topMargin = dp(13);
        previewSurface.addView(preview, previewSpace);
        options.addView(previewSurface, new LinearLayout.LayoutParams(-1, dp(106)));
        preview.render(mic);
        boolean advanced = MicController.advancedRequested(prefs);
        int action = FloatingMicService.action(prefs);
        group(options, "Button action", advanced ? new String[]{"Quick mute", "Mic access", "Push to talk"}
                        : new String[]{"Quick mute", "Push to talk"},
                advanced ? action : action == FloatingMicService.TALK ? 1 : 0, value -> {
                    mic.changeMode(!advanced && value == 1 ? FloatingMicService.TALK : value);
                    mic.armTalk();
                    mic.notifyViews();
                });
        group(options, "Appearance", new String[]{"Icon only", "With label"},
                prefs.getBoolean(FloatingMicService.LABEL, false) ? 1 : 0,
                value -> prefs.edit().putBoolean(FloatingMicService.LABEL, value == 1).apply());
        group(options, "Mic icon", new String[]{"Classic", "Current"},
                prefs.getBoolean(FloatingMicService.CLASSIC, false) ? 0 : 1,
                value -> prefs.edit().putBoolean(FloatingMicService.CLASSIC, value == 0).apply());
        options.addView(optionSwitch("Hold for floating menu", FloatingMicService.HOLD_MENU, false), margin(10, 0));
        settingsItem(options, "Menu shortcuts", "Choose and reorder the icons.", this::editShortcuts);
        group(options, "Button size", new String[]{"Small", "Medium", "Large"},
                prefs.getInt(FloatingMicService.SIZE, 1),
                value -> prefs.edit().putInt(FloatingMicService.SIZE, value).apply());
        group(options, "Opacity", new String[]{"70%", "85%", "100%"},
                prefs.getInt(FloatingMicService.OPACITY, 2),
                value -> prefs.edit().putInt(FloatingMicService.OPACITY, value).apply());
        group(options, "Card color", Ui.Bubble.COLORS, prefs.getInt(FloatingMicService.CARD, 0),
                value -> prefs.edit().putInt(FloatingMicService.CARD, value).apply());

        options.addView(optionSwitch("Snap to screen edge", FloatingMicService.SNAP, true), margin(4, 6));
        options.addView(button("Reset position", () -> {
            prefs.edit().remove(FloatingMicService.X).remove(FloatingMicService.Y).apply();
            Toast.makeText(this, "Floating button position reset", Toast.LENGTH_SHORT).show();
        }), new LinearLayout.LayoutParams(-1, -2));
        showPanel(sheet, 664);
    }

    private Switch styledSwitch(String label) {
        Switch control = new Switch(this);
        control.setText(label);
        control.setTextColor(palette.ink);
        control.setTextSize(palette.textSize(15));
        control.setTypeface(palette.face(this, 500));
        control.setMinHeight(dp(48));
        control.setThumbTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{palette.accentFor(palette.surface), palette.muted}));
        control.setTrackTintList(ColorStateList.valueOf(palette.divider));
        return control;
    }

    private Switch optionSwitch(String label, String key, boolean initial) {
        Switch control = styledSwitch(label);
        control.setSwitchPadding(dp(8));
        control.setChecked(mic.preferences.getBoolean(key, initial));
        control.setOnCheckedChangeListener((view, checked) -> {
            mic.preferences.edit().putBoolean(key, checked).apply();
            if (MicController.ADVANCED.equals(key)) mic.updateAdvanced();
            if (MicController.ALERTS.equals(key) && checked && !getSystemService(NotificationManager.class).areNotificationsEnabled())
                openAlertSettings();
            mic.cancelConfirmation();
            mic.notifyViews();
            if (preview != null) preview.render(mic);
        });
        return control;
    }

    private void showSettings() {
        LinearLayout sheet = column();
        sheet.addView(panelHeader("Settings", () -> customization.dismiss()));
        ScrollView scroll = new ScrollView(this);
        LinearLayout settings = column();
        settings.setPadding(dp(20), dp(4), dp(20), dp(20));
        scroll.addView(settings);
        sheet.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        settingsItem(settings, "Theme", palette.label, () -> {
            customization.dismiss();
            chooseTheme();
        });
        settingsItem(settings, "Mute protection", "Unmute gesture, audio routes and alerts", this::showProtection);
        settingsItem(settings, "Quick Settings tile", "Add Mic mute to the notification shade.", this::addTile);
        settingsHeading(settings, "Floating button");
        settingsItem(settings, "Customize floating button", null, () -> {
            customization.dismiss();
            customize();
        });
        settings.addView(optionSwitch("Keep floating after Recents clear", FloatingMicService.KEEP, true), margin(0, 0));

        settingsHeading(settings, "Touch lock");
        group(settings, "Unlock gesture", new String[]{"Hold", "3 taps"},
                mic.preferences.getBoolean(FloatingMicService.UNLOCK_BY_TAPS, false) ? 1 : 0,
                index -> mic.preferences.edit().putBoolean(FloatingMicService.UNLOCK_BY_TAPS, index == 1).apply());
        settingsItem(settings, "Lock touches", TouchLockService.ready()
                ? "Resumes after you unlock the phone." : "Requires Android Accessibility setup.", this::lockTouches);

        settingsHeading(settings, "Audio & privacy");
        settingsItem(settings, "Per-app audio settings", null, this::showAppList);
        Switch advanced = optionSwitch("Advanced controls with Shizuku", MicController.ADVANCED, mic.hasPrivacySession());
        if (mic.hardLock) {
            advanced.setOnCheckedChangeListener(null);
            advanced.setChecked(true);
            advanced.setEnabled(false);
        }
        settings.addView(advanced, margin(0, 0));
        if (mic.hardLock) settings.addView(text("Release Hard Lock before turning off advanced controls.",
                13, palette.muted, false), margin(0, 8));

        settingsHeading(settings, "About");
        settingsItem(settings, "Source on GitHub", "Mic Control " + versionName(),
                () -> openLink("https://github.com/w-rakeeb/mic-control-android"));
        settingsItem(settings, "Shizuku setup", null, () -> openLink("https://shizuku.rikka.app/guide/setup/"));
        showPanel(sheet, 660);
    }

    private void addTile() {
        if (Build.VERSION.SDK_INT >= 33) {
            try {
                getSystemService(StatusBarManager.class).requestAddTileService(
                        new ComponentName(this, MicTileService.class), "Mic mute",
                        android.graphics.drawable.Icon.createWithResource(this, R.drawable.menu_mic_block),
                        getMainExecutor(), result -> {
                    String message = result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED
                            ? "Mic mute added" : result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED
                            ? "Already in Quick Settings" : "Use Edit in Quick Settings to add Mic mute.";
                    Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
                });
                return;
            } catch (RuntimeException ignored) { /* Fall back to Android’s tile editor. */ }
        }
        new AlertDialog.Builder(this).setTitle("Add Mic mute")
                .setMessage("Swipe down twice, tap Edit, then drag Mic mute into your active tiles.")
                .setPositiveButton("Done", null).show();
    }

    private void openAlertSettings() {
        NotificationManager manager = getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel(MuteWatchdog.CHANNEL,
                "Mute protection alerts", NotificationManager.IMPORTANCE_HIGH));
        Intent intent = new Intent(manager.areNotificationsEnabled()
                ? Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS : Settings.ACTION_APP_NOTIFICATION_SETTINGS);
        open(intent.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName())
                .putExtra(Settings.EXTRA_CHANNEL_ID, MuteWatchdog.CHANNEL));
    }

    private LinearLayout editor(String title, Runnable back, int height) {
        customization.dismiss();
        preview = null;
        LinearLayout sheet = column();
        sheet.addView(panelHeader(title, () -> {
            customization.dismiss();
            back.run();
        }));
        ScrollView scroll = new ScrollView(this);
        LinearLayout content = column();
        content.setPadding(dp(20), dp(4), dp(20), dp(18));
        scroll.addView(content);
        sheet.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        showPanel(sheet, height);
        customization.setOnCancelListener(dialog -> {
            if (customization == dialog) back.run();
        });
        return content;
    }

    private void showProtection() {
        LinearLayout settings = editor("Mute protection", this::showSettings, 498);
        settings.addView(optionSwitch("Double tap to unmute", MicController.CONFIRM, true));
        settings.addView(text("Mute with one tap. Tap the same control twice to unmute or allow access.", 14, palette.muted, false));
        divider(settings, 15);
        settings.addView(optionSwitch("Audio route protection", MicController.ROUTES, true), margin(5, 0));
        settings.addView(text("Recheck mute when Bluetooth, wired audio or the call device changes.", 14, palette.muted, false));
        divider(settings, 15);
        settings.addView(optionSwitch("Mute alerts", MicController.ALERTS, true), margin(5, 0));
        settings.addView(text("Get notified if mute or Hard Lock is interrupted or can’t be verified.", 14, palette.muted, false));
        NotificationManager manager = getSystemService(NotificationManager.class);
        NotificationChannel channel = manager.getNotificationChannel(MuteWatchdog.CHANNEL);
        boolean disabled = !manager.areNotificationsEnabled() || channel != null && channel.getImportance() == NotificationManager.IMPORTANCE_NONE;
        divider(settings, 15);
        settingsItem(settings, disabled ? "Enable notifications" : "Alert sound & vibration",
                disabled ? "Android is blocking alerts." : null, this::openAlertSettings);
    }

    private void editShortcuts() {
        LinearLayout body = editor("Menu shortcuts", this::customize, 546);
        body.addView(optionSwitch("Hold for floating menu", FloatingMicService.HOLD_MENU, false));
        body.addView(text(mic.talkMode() ? "Use the three dots while in Push to talk." :
                "Hold the floating button to open these shortcuts.", 14, palette.muted, false));
        divider(body, 12);
        LinearLayout items = column();
        body.addView(items, margin(8, 10));
        fillShortcuts(items);
        if (!mic.advanced()) body.addView(text("Hard Lock requires advanced controls.", 13, palette.muted, false), margin(0, 10));
        body.addView(button("Reset shortcuts", () -> {
            mic.preferences.edit().remove(RadialMenu.KEY).apply();
            fillShortcuts(items);
        }), margin(4, 0));
    }

    private void saveShortcuts(LinearLayout parent, String keys) {
        mic.preferences.edit().putString(RadialMenu.KEY, keys).apply();
        fillShortcuts(parent);
    }

    private void fillShortcuts(LinearLayout parent) {
        parent.removeAllViews();
        String saved = RadialMenu.order(mic.preferences.getString(RadialMenu.KEY, RadialMenu.ALL), true);
        String selected = RadialMenu.order(saved, mic.advanced());
        String hiddenLock = !mic.advanced() && saved.contains("L") ? "L" : "";
        String all = RadialMenu.order(selected + RadialMenu.ALL, mic.advanced());
        int[] icons = {R.drawable.menu_mic_block, R.drawable.menu_lock, R.drawable.menu_touch,
                R.drawable.menu_hide, R.drawable.menu_exit};
        for (int i = 0; i < all.length(); i++) {
            final int index = i;
            String key = all.substring(i, i + 1);
            int type = RadialMenu.ALL.indexOf(key);
            String name = RadialMenu.LABELS[type];
            boolean enabled = selected.contains(key);
            LinearLayout line = row();
            line.setMinimumHeight(dp(58));
            ImageView icon = new ImageView(this);
            icon.setImageResource(icons[type]);
            icon.setColorFilter(!enabled ? palette.muted : key.equals("Q") ? palette.alertFor(palette.surface) : palette.ink);
            icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            line.addView(icon, new LinearLayout.LayoutParams(dp(21), dp(21)));
            TextView label = text(name, 15, enabled ? palette.ink : palette.muted, true);
            label.setPaddingRelative(dp(9), 0, dp(2), 0);
            line.addView(label, weighted());
            for (int delta : new int[]{-1, 1}) {
                int next = index + delta;
                ImageButton arrow = new ImageButton(this);
                arrow.setImageResource(R.drawable.ic_order);
                arrow.setRotation(delta < 0 ? 0 : 180);
                arrow.setColorFilter(palette.ink);
                arrow.setContentDescription("Move " + name + (delta < 0 ? " up" : " down"));
                arrow.setBackground(Ui.touch(this, palette.surface, 10, 0));
                arrow.setEnabled(enabled && next >= 0 && next < selected.length());
                arrow.setAlpha(arrow.isEnabled() ? 1f : .22f);
                if (!enabled) arrow.setVisibility(View.INVISIBLE);
                arrow.setOnClickListener(v -> saveShortcuts(parent, RadialMenu.move(selected, index, next) + hiddenLock));
                line.addView(arrow, new LinearLayout.LayoutParams(dp(44), dp(48)));
            }
            Switch toggle = styledSwitch("");
            toggle.setContentDescription(name);
            toggle.setChecked(enabled);
            toggle.setEnabled(!enabled || selected.length() > 1);
            toggle.setOnCheckedChangeListener((b, checked) -> saveShortcuts(parent,
                    (checked ? selected + key : selected.replace(key, "")) + hiddenLock));
            line.addView(toggle);
            parent.addView(line);
        }
    }

    private void settingsHeading(LinearLayout parent, String title) {
        divider(parent, 8);
        TextView label = text(title, 14, palette.muted, true);
        label.setAccessibilityHeading(true);
        parent.addView(label, margin(10, 0));
    }

    private void settingsItem(LinearLayout parent, String title, String detail, Runnable action) {
        LinearLayout item = row();
        item.setMinimumHeight(dp(52));
        item.setPaddingRelative(0, dp(8), 0, dp(8));
        item.setBackground(Ui.touch(this, palette.surface, 8, 0));
        item.setFocusable(true);
        LinearLayout labels = column();
        labels.addView(text(title, 15, palette.ink, true));
        if (detail != null) labels.addView(text(detail, 13, palette.muted, false), margin(2, 0));
        item.addView(labels, weighted());
        TextView arrow = text("›", 20, palette.muted, false);
        arrow.setPaddingRelative(dp(8), 0, 0, 0);
        arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        item.addView(arrow);
        item.setOnClickListener(view -> action.run());
        parent.addView(item, margin(0, 0));
    }

    private void showAppList() {
        java.util.Map<String, String> names = new java.util.LinkedHashMap<>();
        Intent launcher = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        android.content.pm.ResolveInfo.DisplayNameComparator byName =
                new android.content.pm.ResolveInfo.DisplayNameComparator(getPackageManager());
        var installed = getPackageManager().queryIntentActivities(launcher, 0);
        installed.sort(byName);
        for (var entry : installed) {
            String pkg = entry.activityInfo.packageName;
            if (!getPackageName().equals(pkg)) names.putIfAbsent(pkg, entry.loadLabel(getPackageManager()).toString());
        }
        customization.dismiss();
        LinearLayout sheet = column();
        sheet.addView(panelHeader("Per-app audio", () -> {
            customization.dismiss();
            showSettings();
        }));
        ListView list = new ListView(this);
        list.setDivider(null);
        var adapter = new ArrayAdapter<String>(this, android.R.layout.simple_list_item_1,
                new java.util.ArrayList<>(names.keySet())) {
            @Override public View getView(int index, View recycled, ViewGroup parent) {
                TextView label = recycled instanceof TextView ? (TextView) recycled : text("", 16, palette.ink, true);
                label.setText(names.get(getItem(index)));
                label.setMinHeight(dp(52));
                label.setGravity(Gravity.CENTER_VERTICAL);
                label.setPaddingRelative(dp(20), dp(4), dp(20), dp(4));
                return label;
            }
        };
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, index, id) -> {
            String pkg = adapter.getItem(index);
            showAppAudio(pkg, names.get(pkg));
        });
        SearchView search = new SearchView(this);
        search.setQueryHint("Find an app");
        search.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override public boolean onQueryTextSubmit(String input) { search.clearFocus(); return true; }
            @Override public boolean onQueryTextChange(String input) {
                String query = input.trim().toLowerCase(java.util.Locale.ROOT);
                adapter.setNotifyOnChange(false);
                adapter.clear();
                names.forEach((pkg, label) -> {
                    if (label.toLowerCase(java.util.Locale.ROOT).contains(query) || pkg.contains(query)) adapter.add(pkg);
                });
                adapter.notifyDataSetChanged();
                return true;
            }
        });
        sheet.addView(search, new LinearLayout.LayoutParams(-1, -2));
        sheet.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
        showPanel(sheet, 660);
    }

    private void showAppAudio(String pkg, String name) {
        customization.dismiss();
        LinearLayout sheet = column();
        sheet.addView(panelHeader(name, this::showAppList));
        LinearLayout actions = column();
        actions.setPadding(dp(20), dp(6), dp(20), dp(16));
        settingsItem(actions, "Microphone permission", "In Android App info, open Permissions → Microphone.",
                () -> open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", pkg, null))));
        settingsItem(actions, "Notification sounds", "Manage which notifications can make a sound.",
                () -> open(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, pkg)));
        settingsItem(actions, "Media volume", "On OxygenOS, look for App-specific volume under Sound & vibration.",
                () -> open(new Intent(Settings.ACTION_SOUND_SETTINGS)));
        sheet.addView(actions);
        showPanel(sheet, 370);
    }

    private String versionName() {
        try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; }
        catch (PackageManager.NameNotFoundException e) { return ""; }
    }

    private void openLink(String url) {
        open(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
    }

    private void chooseTheme() {
        LinearLayout sheet = column();
        RadioGroup choices = new RadioGroup(this);
        choices.setOrientation(LinearLayout.VERTICAL);
        Ui.Palette[] options = Ui.Palette.values();
        sheet.addView(panelHeader("Theme", () -> {
            int selected = choices.indexOfChild(choices.findViewById(choices.getCheckedRadioButtonId()));
            customization.dismiss();
            if (selected < 0 || options[selected] == palette) return;
            palette = options[selected];
            Ui.savePalette(mic.preferences, palette);
            showScreen();
        }));
        ScrollView scroll = new ScrollView(this);
        choices.setPadding(dp(20), dp(6), dp(20), dp(20));
        scroll.addView(choices);
        sheet.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        for (Ui.Palette option : options) {
            RadioButton choice = new RadioButton(this);
            choice.setId(View.generateViewId());
            choice.setText(option.label);
            choice.setTextSize(option.textSize(16));
            choice.setTypeface(option.face(this, 500));
            choice.setTextColor(option.ink);
            choice.setMinHeight(dp(58));
            choice.setGravity(Gravity.CENTER_VERTICAL);
            choice.setPadding(dp(12), dp(6), dp(14), dp(6));
            choice.setCompoundDrawablePadding(dp(10));
            choice.setButtonTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked}, {}},
                    new int[]{option.accentFor(option.raised), option.muted}));
            GradientDrawable swatch = Ui.shape(this, option.customFont() ? option.background : option.accent,
                    6, option.divider);
            swatch.setBounds(0, 0, dp(42), dp(24));
            choice.setCompoundDrawablesRelative(null, null, swatch, null);
            choice.setBackground(Ui.touch(this, option.raised, 10, option.divider));
            RadioGroup.LayoutParams spacing = new RadioGroup.LayoutParams(-1, -2);
            spacing.bottomMargin = dp(8);
            choices.addView(choice, spacing);
            if (option == palette) choices.check(choice.getId());
        }
        showPanel(sheet, 664);
        scroll.post(() -> {
            View selected = choices.findViewById(choices.getCheckedRadioButtonId());
            if (selected != null && selected.getBottom() > scroll.getHeight()) {
                scroll.scrollTo(0, selected.getTop() - dp(16));
            }
        });
    }

    private LinearLayout panelHeader(String label, Runnable finish) {
        LinearLayout toolbar = row();
        toolbar.setPadding(dp(20), dp(12), dp(14), dp(7));
        TextView title = text(label, 23, palette.ink, true);
        title.setAccessibilityHeading(true);
        toolbar.addView(title, weighted());
        Button done = button("Done", finish);
        Ui.buttonStyle(done, palette.accent, palette.onAccent);
        toolbar.addView(done, new LinearLayout.LayoutParams(-2, -2));
        return toolbar;
    }

    private void showPanel(LinearLayout sheet, int maxHeight) {
        sheet.setBackground(Ui.shape(this, palette.surface, 20, palette.divider));
        Dialog panel = new Dialog(this);
        customization = panel;
        panel.requestWindowFeature(Window.FEATURE_NO_TITLE);
        panel.setContentView(sheet);
        panel.setCanceledOnTouchOutside(true);
        panel.setOnDismissListener(dialog -> {
            if (customization != panel) return;
            customization = null;
            preview = null;
            mic.customizing = false;
            mic.notifyViews();
        });
        mic.customizing = true;
        mic.notifyViews();
        Window window = panel.getWindow();
        WindowMetrics metrics = getWindowManager().getCurrentWindowMetrics();
        Insets insets = metrics.getWindowInsets().getInsetsIgnoringVisibility(
                WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
        int width = metrics.getBounds().width() - insets.left - insets.right;
        int height = metrics.getBounds().height() - insets.top - insets.bottom;
        window.setBackgroundDrawableResource(android.R.color.transparent);
        window.setGravity(Gravity.BOTTOM);
        window.setDimAmount(.62f);
        window.setWindowAnimations(ValueAnimator.areAnimatorsEnabled() ? R.style.PanelMotion : 0);
        window.setLayout(Math.min(width - dp(16), dp(520)), Math.min(dp(maxHeight), (int) (height * .91f)));
        panel.show();
        setSystemBarIcons(window);
    }

    private void group(LinearLayout parent, String title, String[] labels, int value, IntConsumer change) {
        TextView header = text(title, 14, palette.muted, true);
        header.setAccessibilityHeading(true);
        parent.addView(header, margin(13, 5));
        RadioGroup choices = new RadioGroup(this);
        choices.setOrientation(LinearLayout.HORIZONTAL);
        choices.setBackground(Ui.shape(this, palette.background, 10, 0));
        choices.setPadding(dp(3), dp(3), dp(3), dp(3));
        int initial = Math.max(0, Math.min(labels.length - 1, value));
        for (int i = 0; i < labels.length; i++) {
            RadioButton choice = new RadioButton(this);
            choice.setId(View.generateViewId());
            choice.setButtonDrawable((android.graphics.drawable.Drawable) null);
            choice.setText(labels[i]);
            choice.setTextSize(palette.textSize(14));
            choice.setMinimumHeight(dp(48));
            choice.setGravity(Gravity.CENTER);
            choice.setPadding(dp(4), dp(5), dp(4), dp(5));
            choice.setTypeface(palette.face(this, 500));
            RadioGroup.LayoutParams space = new RadioGroup.LayoutParams(0, -2, 1);
            if (i > 0) space.leftMargin = dp(4);
            choices.addView(choice, space);
        }
        choices.check(choices.getChildAt(initial).getId());
        select(choices);
        choices.setOnCheckedChangeListener((group, checkedId) -> {
            int selected = group.indexOfChild(group.findViewById(checkedId));
            if (selected < 0) return;
            change.accept(selected);
            select(group);
            if (preview != null) {
                preview.render(mic);
                Ui.reveal(preview, 4, .68f, 225);
            }
        });
        parent.addView(choices);
    }

    private void select(RadioGroup choices) {
        for (int i = 0; i < choices.getChildCount(); i++) {
            RadioButton choice = (RadioButton) choices.getChildAt(i);
            boolean selected = choice.isChecked();
            choice.setTextColor(selected ? palette.onAccent : palette.ink);
            choice.setBackground(Ui.touch(this, selected ? palette.accent : palette.background, 7, 0));
        }
    }

    private void open(Intent intent) {
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            awaitingOverlay = false;
            mic.notice = "Android couldn’t open that settings screen.";
            render();
        }
    }

    private void divider(LinearLayout parent, int top) {
        View line = new View(this);
        line.setBackgroundColor(palette.divider);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(1));
        params.topMargin = dp(top);
        parent.addView(line, params);
    }

    private TextView heading(LinearLayout parent, String name, String subline) {
        LinearLayout labels = column();
        TextView title = text(name, 18, palette.ink, true);
        title.setAccessibilityHeading(true);
        labels.addView(title);
        TextView detail = text(subline, 14, palette.muted, false);
        labels.addView(detail, margin(2, 0));
        parent.addView(labels, weighted());
        return detail;
    }

    private TextView sectionValue(LinearLayout heading) {
        TextView value = text("", 14, palette.muted, true);
        value.setGravity(Gravity.END);
        value.setMaxWidth(dp(112));
        LinearLayout.LayoutParams space = new LinearLayout.LayoutParams(-2, -2);
        space.leftMargin = dp(10);
        heading.addView(value, space);
        return value;
    }

    private TextView text(String value, int sp, int color, boolean medium) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(palette.textSize(sp));
        view.setTextColor(color);
        view.setTypeface(palette.face(this, medium ? 500 : 400));
        return view;
    }

    private Button button(String value, Runnable action) {
        Button button = new Button(this);
        button.setAllCaps(false);
        button.setText(value);
        button.setTextSize(palette.textSize(15));
        button.setTypeface(palette.face(this, 500));
        button.setStateListAnimator(null);
        button.setMinimumWidth(0);
        button.setMinWidth(0);
        button.setMinimumHeight(dp(48));
        button.setMinHeight(dp(48));
        button.setPadding(dp(10), dp(6), dp(10), dp(6));
        Ui.buttonStyle(button, palette.raised, palette.ink);
        Ui.pressFeedback(button);
        button.setOnClickListener(view -> action.run());
        return button;
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private LinearLayout row() {
        LinearLayout layout = new LinearLayout(this);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        return layout;
    }

    private LinearLayout.LayoutParams margin(int top, int bottom) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, dp(top), 0, dp(bottom));
        return params;
    }

    private LinearLayout.LayoutParams weighted() { return new LinearLayout.LayoutParams(0, -2, 1); }
    private int dp(int value) { return Ui.dp(this, value); }
}
