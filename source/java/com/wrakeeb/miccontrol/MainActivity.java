package com.wrakeeb.miccontrol;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.function.IntConsumer;

public final class MainActivity extends Activity {
    private static final int NOTIFICATIONS = 3;
    private MicController mic;
    private TextView status, description, accessValue, notice, floatingValue;
    private Button mute, access, floating;
    private Ui.MicIcon micIcon;
    private boolean awaitingOverlay;
    private AlertDialog customization;
    private final Runnable observer = this::render;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        mic = MicController.of(this);
        awaitingOverlay = saved != null && saved.getBoolean("awaitingOverlay");
        setContentView(makeScreen());
    }

    @Override protected void onResume() {
        super.onResume();
        mic.customizing = customization != null && customization.isShowing();
        mic.observe(observer);
        mic.notifyViews();
        mic.refresh();
        if (awaitingOverlay) {
            awaitingOverlay = false;
            if (Settings.canDrawOverlays(this)) enableFloating();
        }
    }

    @Override protected void onPause() {
        mic.remove(observer);
        mic.customizing = false;
        mic.notifyViews();
        super.onPause();
    }

    @Override protected void onDestroy() {
        if (customization != null) customization.dismiss();
        super.onDestroy();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putBoolean("awaitingOverlay", awaitingOverlay);
        super.onSaveInstanceState(state);
    }

    private ScrollView makeScreen() {
        ScrollView page = new ScrollView(this);
        page.setBackgroundColor(Ui.BG);
        page.setFillViewport(true);
        page.setClipToPadding(false);
        LinearLayout outer = column();
        outer.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        outer.setPadding(dp(20), dp(8), dp(20), dp(28));
        page.addView(outer);
        LinearLayout content = column();
        int width = Math.min(getResources().getDisplayMetrics().widthPixels - dp(40), dp(520));
        outer.addView(content, new LinearLayout.LayoutParams(width, -2));

        LinearLayout header = row();
        ImageView mark = new ImageView(this);
        mark.setImageResource(R.drawable.ic_app);
        mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        header.addView(mark, new LinearLayout.LayoutParams(dp(40), dp(40)));
        TextView name = text("Mic Control", 25, Ui.INK, true);
        name.setPadding(dp(13), 0, 0, 0);
        name.setAccessibilityHeading(true);
        header.addView(name, weighted());
        content.addView(header, margin(8, 22));

        LinearLayout primary = card();
        LinearLayout identity = row();
        LinearLayout titles = column();
        titles.addView(text("Microphone", 13, Ui.MUTED, true));
        status = text("Checking…", 32, Ui.INK, true);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        titles.addView(status, margin(3, 0));
        identity.addView(titles, weighted());
        micIcon = new Ui.MicIcon(this);
        LinearLayout.LayoutParams emblem = new LinearLayout.LayoutParams(dp(45), dp(45));
        emblem.leftMargin = dp(8);
        identity.addView(micIcon, emblem);
        primary.addView(identity);
        description = text("", 14, Ui.MUTED, false);
        primary.addView(description, margin(7, 15));
        mute = button("Mute microphone", () -> mic.toggle(false), true);
        primary.addView(mute, new LinearLayout.LayoutParams(-1, -2));
        content.addView(primary);

        LinearLayout privacy = card();
        LinearLayout privacyHeading = row();
        heading(privacyHeading, "Microphone access");
        accessValue = text("", 13, Ui.ACCENT, true);
        accessValue.setGravity(Gravity.END);
        privacyHeading.addView(accessValue);
        privacy.addView(privacyHeading);
        privacy.addView(text("Android’s privacy control for apps that use the microphone.", 14, Ui.MUTED, false), margin(4, 12));
        access = button("Connect Shizuku", this::handleAccess, false);
        privacy.addView(access, new LinearLayout.LayoutParams(-1, -2));
        content.addView(privacy, margin(12, 0));

        LinearLayout quick = card();
        LinearLayout floatingHeading = row();
        heading(floatingHeading, "Floating button");
        floatingValue = text("Off", 13, Ui.MUTED, true);
        floatingHeading.addView(floatingValue);
        quick.addView(floatingHeading);
        quick.addView(text("Tap to toggle. Drag to move it out of the way.", 14, Ui.MUTED, false), margin(4, 12));
        LinearLayout actions = row();
        floating = button("Show button", this::toggleFloating, false);
        actions.addView(floating, weighted());
        Button custom = button("Customize", this::customize, false);
        LinearLayout.LayoutParams customSpace = new LinearLayout.LayoutParams(-2, -2);
        customSpace.leftMargin = dp(8);
        actions.addView(custom, customSpace);
        quick.addView(actions);
        content.addView(quick, margin(12, 0));

        notice = text("", 14, Ui.ACCENT, false);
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
        int ink = blocked || muted ? Ui.RED : Ui.ACCENT;
        status.setText(blocked ? "Access blocked" : !mic.muteKnown ? "Checking…" : muted ? "Mic muted" : "Mic unmuted");
        status.setTextColor(ink);
        micIcon.style(blocked || muted, ink, Ui.PANEL);
        description.setText(blocked ? "Use Microphone access to let apps use the mic again."
                : !mic.muteKnown ? "Waiting for Android audio status."
                : muted ? "Android audio mute is on." : "Android audio mute is off.");
        mute.setText(muted ? "Unmute microphone" : "Mute microphone");
        mute.setEnabled(mic.muteKnown && !blocked && !mic.busy);
        accessValue.setText(mic.privacyKnown() ? blocked ? "Blocked" : "Allowed" : "—");
        accessValue.setTextColor(blocked ? Ui.RED : Ui.ACCENT);
        if (!mic.supportsPrivacy) access.setText("Open Android privacy settings");
        else if (mic.connecting()) access.setText("Connecting to Shizuku…");
        else if (mic.privacyKnown()) {
            if ((mic.privacy & PrivacyState.HARDWARE) != 0 && !mic.softwareBlocked()) access.setText("Hardware switch is off");
            else access.setText(mic.softwareBlocked() ? "Allow mic access" : "Block mic access");
        } else access.setText(mic.hasBridge() ? "Refresh mic access" : "Connect Shizuku");
        access.setEnabled(!mic.busy && !mic.connecting()
                && (!mic.privacyKnown() || (mic.privacy & PrivacyState.HARDWARE) == 0 || mic.softwareBlocked()));

        floatingValue.setText(mic.floating ? "On" : "Off");
        floatingValue.setTextColor(mic.floating ? Ui.ACCENT : Ui.MUTED);
        floating.setText(mic.floating ? "Hide button" : "Show button");
        notice.setText(mic.notice);
        notice.setVisibility(mic.notice.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void handleAccess() {
        if (!mic.supportsPrivacy) open(new Intent(Settings.ACTION_PRIVACY_SETTINGS));
        else if (!mic.privacyKnown()) mic.requestAccess(this);
        else mic.toggle(true);
    }

    private void toggleFloating() {
        Intent service = new Intent(this, FloatingMicService.class);
        if (mic.floating) {
            stopService(service);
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
        ScrollView scroll = new ScrollView(this);
        LinearLayout options = column();
        options.setPadding(dp(20), dp(8), dp(20), dp(12));
        scroll.addView(options);
        group(options, "Tap action", new String[]{"Quick mute", "Mic access"},
                prefs.getBoolean(FloatingMicService.MODE, false) ? 1 : 0,
                value -> prefs.edit().putBoolean(FloatingMicService.MODE, value == 1).apply());
        group(options, "Appearance", new String[]{"Icon only", "With label"},
                prefs.getBoolean(FloatingMicService.LABEL, false) ? 1 : 0,
                value -> prefs.edit().putBoolean(FloatingMicService.LABEL, value == 1).apply());
        group(options, "Button size", new String[]{"Small", "Medium", "Large"},
                prefs.getInt(FloatingMicService.SIZE, 1),
                value -> prefs.edit().putInt(FloatingMicService.SIZE, value).apply());
        group(options, "Opacity", new String[]{"70%", "85%", "100%"},
                prefs.getInt(FloatingMicService.OPACITY, 2),
                value -> prefs.edit().putInt(FloatingMicService.OPACITY, value).apply());

        Switch snap = new Switch(this);
        snap.setText("Snap to screen edge");
        snap.setTextColor(Ui.INK);
        snap.setTextSize(15);
        snap.setMinHeight(dp(48));
        snap.setChecked(prefs.getBoolean(FloatingMicService.SNAP, true));
        snap.setOnCheckedChangeListener((view, checked) -> prefs.edit().putBoolean(FloatingMicService.SNAP, checked).apply());
        options.addView(snap, margin(4, 6));
        options.addView(button("Reset position", () -> {
            prefs.edit().remove(FloatingMicService.X).remove(FloatingMicService.Y).apply();
            Toast.makeText(this, "Floating button position reset", Toast.LENGTH_SHORT).show();
        }, false), new LinearLayout.LayoutParams(-1, -2));
        customization = new AlertDialog.Builder(this).setTitle("Customize floating button")
                .setView(scroll).setPositiveButton("Done", null).create();
        customization.setOnDismissListener(dialog -> {
            customization = null;
            mic.customizing = false;
            mic.notifyViews();
        });
        mic.customizing = true;
        mic.notifyViews();
        customization.show();
        customization.getWindow().setBackgroundDrawable(Ui.shape(this, Ui.PANEL, 16, Ui.RULE));
    }

    private void group(LinearLayout parent, String title, String[] labels, int value, IntConsumer change) {
        TextView header = text(title, 14, Ui.MUTED, true);
        header.setAccessibilityHeading(true);
        parent.addView(header, margin(12, 6));
        LinearLayout row = row();
        Button[] choices = new Button[labels.length];
        for (int i = 0; i < labels.length; i++) {
            int selected = i;
            choices[i] = button(labels[i], () -> {
                change.accept(selected);
                select(choices, selected);
            }, false);
            LinearLayout.LayoutParams space = weighted();
            if (i > 0) space.leftMargin = dp(6);
            row.addView(choices[i], space);
        }
        select(choices, value);
        parent.addView(row);
    }

    private void select(Button[] choices, int value) {
        for (int i = 0; i < choices.length; i++) {
            boolean selected = value == i;
            choices[i].setSelected(selected);
            choices[i].setTextColor(selected ? Ui.BG : Ui.INK);
            choices[i].setBackground(Ui.touch(this, selected ? Ui.ACCENT : Ui.RAISED, 8, selected ? 0 : Ui.RULE));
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

    private LinearLayout card() {
        LinearLayout card = column();
        card.setPadding(dp(16), dp(13), dp(16), dp(15));
        card.setBackground(Ui.shape(this, Ui.PANEL, 12, Ui.RULE));
        return card;
    }

    private void heading(LinearLayout parent, String name) {
        TextView title = text(name, 16, Ui.INK, true);
        title.setAccessibilityHeading(true);
        parent.addView(title, weighted());
    }

    private TextView text(String value, int sp, int color, boolean medium) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(sp);
        view.setTextColor(color);
        view.setTypeface(Typeface.create(medium ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        return view;
    }

    private Button button(String value, Runnable action, boolean primary) {
        Button button = new Button(this);
        button.setAllCaps(false);
        button.setText(value);
        button.setTextSize(14);
        button.setTextColor(primary ? Ui.BG : Ui.INK);
        button.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        button.setStateListAnimator(null);
        button.setMinimumWidth(0);
        button.setMinWidth(0);
        button.setMinimumHeight(dp(48));
        button.setMinHeight(dp(48));
        button.setPadding(dp(10), dp(6), dp(10), dp(6));
        button.setBackground(Ui.touch(this, primary ? Ui.INK : Ui.RAISED, 8, primary ? 0 : Ui.RULE));
        int[][] states = {{-android.R.attr.state_enabled}, {}};
        button.setTextColor(new android.content.res.ColorStateList(states,
                new int[]{primary ? 0xff595c63 : Ui.MUTED, primary ? Ui.BG : Ui.INK}));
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
