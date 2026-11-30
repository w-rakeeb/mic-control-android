package com.wrakeeb.miccontrol;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Insets;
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
    private TextView quickLabel, status, description, accessValue, notice, floatingValue;
    private LinearLayout primary;
    private Button mute, access, floating;
    private Ui.MicIcon micIcon;
    private Ui.MicActionStyle muteStyle;
    private boolean awaitingOverlay;
    private Dialog customization;
    private Ui.Bubble preview;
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
        TextView name = text("Mic Control", 21, Ui.INK, true);
        name.setPadding(dp(10), 0, 0, 0);
        name.setAccessibilityHeading(true);
        header.addView(name, weighted());
        content.addView(header, margin(7, 24));

        primary = column();
        primary.setPadding(dp(18), dp(19), dp(18), dp(16));
        LinearLayout identity = row();
        LinearLayout titles = column();
        quickLabel = text("Quick mute", 15, Ui.BLUE_INK, true);
        titles.addView(quickLabel);
        status = text("Checking…", 38, Ui.BLUE_INK, true);
        status.setTypeface(Typeface.create(Typeface.DEFAULT, 700, false));
        status.setLetterSpacing(-.045f);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        titles.addView(status, margin(6, 0));
        identity.addView(titles, weighted());
        micIcon = new Ui.MicIcon(this);
        LinearLayout.LayoutParams emblem = new LinearLayout.LayoutParams(dp(53), dp(53));
        emblem.leftMargin = dp(10);
        identity.addView(micIcon, emblem);
        primary.addView(identity);
        description = text("", 14, Ui.MUTED, false);
        description.setVisibility(View.GONE);
        primary.addView(description, margin(4, 0));
        mute = button("Mute microphone", () -> mic.toggle(false));
        mute.setMinHeight(dp(54));
        primary.addView(mute, margin(18, 0));
        content.addView(primary);

        LinearLayout privacy = column();
        LinearLayout privacyHeading = row();
        heading(privacyHeading, "Microphone access", "Android privacy switch");
        accessValue = sectionValue(privacyHeading);
        privacy.addView(privacyHeading);
        access = button("Connect Shizuku", this::handleAccess);
        privacy.addView(access, margin(12, 0));
        content.addView(privacy, margin(23, 0));
        divider(content, 19);

        LinearLayout quick = column();
        LinearLayout floatingHeading = row();
        heading(floatingHeading, "Floating button", "Tap to toggle. Drag to move.");
        floatingValue = sectionValue(floatingHeading);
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
        Ui.MicActionStyle style = blocked || muted ? Ui.MicActionStyle.OFF
                : mic.muteKnown ? Ui.MicActionStyle.ON : Ui.MicActionStyle.WAITING;
        if (style != muteStyle) {
            muteStyle = style;
            primary.setBackground(Ui.shape(this, style.surface, 16, 0));
            quickLabel.setTextColor(style.ink);
            status.setTextColor(style.ink);
            description.setTextColor(style.ink);
            micIcon.style(blocked || muted, style.ink, style.surface);
            Ui.buttonStyle(mute, style.action, style.actionInk);
        }
        status.setText(blocked ? "Access blocked" : !mic.muteKnown ? "Checking…" : muted ? "Muted" : "Unmuted");
        boolean hardwareOnly = mic.privacyKnown() && (mic.privacy & PrivacyState.HARDWARE) != 0 && !mic.softwareBlocked();
        description.setText(hardwareOnly ? "Turn the hardware switch back on."
                : blocked ? "Allow access under Microphone access." : "");
        description.setVisibility(blocked ? View.VISIBLE : View.GONE);
        mute.setText(muted ? "Unmute microphone" : "Mute microphone");
        mute.setVisibility(blocked ? View.GONE : View.VISIBLE);
        mute.setEnabled(mic.muteKnown && !blocked && !mic.busy);
        accessValue.setText(mic.privacyKnown() ? blocked ? "Blocked" : "Allowed"
                : mic.connecting() ? "Connecting…" : !mic.supportsPrivacy ? "In Settings" : "Needs setup");
        accessValue.setTextColor(blocked ? Ui.RED : mic.privacyKnown() ? Ui.ACCENT : Ui.MUTED);
        if (!mic.supportsPrivacy) access.setText("Open Android privacy settings");
        else if (mic.connecting()) access.setText("Connecting to Shizuku…");
        else if (mic.privacyKnown()) {
            if (hardwareOnly) access.setText("Hardware switch is off");
            else access.setText(mic.softwareBlocked() ? "Allow mic access" : "Block mic access");
        } else access.setText(mic.hasBridge() ? "Refresh mic access" : "Connect Shizuku");
        access.setEnabled(!mic.busy && !mic.connecting()
                && (!mic.privacyKnown() || (mic.privacy & PrivacyState.HARDWARE) == 0 || mic.softwareBlocked()));

        floatingValue.setText(mic.floating ? "On" : "Off");
        floatingValue.setTextColor(mic.floating ? Ui.ACCENT : Ui.MUTED);
        floating.setText(mic.floating ? "Hide button" : "Show button");
        notice.setText(mic.notice);
        notice.setVisibility(mic.notice.isEmpty() ? View.GONE : View.VISIBLE);
        if (preview != null) preview.render(mic);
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
        LinearLayout sheet = column();
        sheet.setBackground(Ui.shape(this, Ui.PANEL, 20, Ui.RULE));
        LinearLayout toolbar = row();
        toolbar.setPadding(dp(20), dp(12), dp(14), dp(7));
        TextView title = text("Floating button", 23, Ui.INK, true);
        title.setAccessibilityHeading(true);
        toolbar.addView(title, weighted());
        Button done = button("Done", () -> customization.dismiss());
        Ui.buttonStyle(done, Ui.ACCENT, Ui.BLUE_INK);
        toolbar.addView(done, new LinearLayout.LayoutParams(-2, -2));
        sheet.addView(toolbar);

        ScrollView scroll = new ScrollView(this);
        scroll.setClipToPadding(false);
        LinearLayout options = column();
        options.setPadding(dp(20), dp(6), dp(20), dp(20));
        scroll.addView(options);
        sheet.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        FrameLayout previewSurface = new FrameLayout(this);
        previewSurface.setBackground(Ui.shape(this, Ui.BG, 12, 0));
        TextView previewLabel = text("Preview", 13, Ui.MUTED, true);
        FrameLayout.LayoutParams labelSpace = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START);
        labelSpace.setMargins(dp(12), dp(9), dp(12), 0);
        previewSurface.addView(previewLabel, labelSpace);
        preview = new Ui.Bubble(this);
        FrameLayout.LayoutParams previewSpace = new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER);
        previewSpace.topMargin = dp(13);
        previewSurface.addView(preview, previewSpace);
        options.addView(previewSurface, new LinearLayout.LayoutParams(-1, dp(106)));
        preview.render(mic);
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
        }), new LinearLayout.LayoutParams(-1, -2));
        customization = new Dialog(this);
        customization.requestWindowFeature(Window.FEATURE_NO_TITLE);
        customization.setContentView(sheet);
        customization.setCanceledOnTouchOutside(true);
        customization.setOnDismissListener(dialog -> {
            customization = null;
            preview = null;
            mic.customizing = false;
            mic.notifyViews();
        });
        mic.customizing = true;
        mic.notifyViews();
        customization.show();
        Window window = customization.getWindow();
        WindowMetrics metrics = getWindowManager().getCurrentWindowMetrics();
        Insets insets = metrics.getWindowInsets().getInsetsIgnoringVisibility(
                WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
        int width = metrics.getBounds().width() - insets.left - insets.right;
        int height = metrics.getBounds().height() - insets.top - insets.bottom;
        window.setBackgroundDrawableResource(android.R.color.transparent);
        window.setGravity(Gravity.BOTTOM);
        window.setDimAmount(.62f);
        window.setLayout(Math.min(width - dp(16), dp(520)), Math.min(dp(664), (int) (height * .91f)));
    }

    private void group(LinearLayout parent, String title, String[] labels, int value, IntConsumer change) {
        TextView header = text(title, 14, Ui.MUTED, true);
        header.setAccessibilityHeading(true);
        parent.addView(header, margin(13, 5));
        RadioGroup choices = new RadioGroup(this);
        choices.setOrientation(LinearLayout.HORIZONTAL);
        choices.setBackground(Ui.shape(this, Ui.BG, 10, 0));
        choices.setPadding(dp(3), dp(3), dp(3), dp(3));
        int initial = Math.max(0, Math.min(labels.length - 1, value));
        for (int i = 0; i < labels.length; i++) {
            RadioButton choice = new RadioButton(this);
            choice.setId(View.generateViewId());
            choice.setButtonDrawable((android.graphics.drawable.Drawable) null);
            choice.setText(labels[i]);
            choice.setTextSize(14);
            choice.setMinimumHeight(dp(48));
            choice.setGravity(Gravity.CENTER);
            choice.setPadding(dp(4), dp(5), dp(4), dp(5));
            choice.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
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
            preview.render(mic);
        });
        parent.addView(choices);
    }

    private void select(RadioGroup choices) {
        for (int i = 0; i < choices.getChildCount(); i++) {
            RadioButton choice = (RadioButton) choices.getChildAt(i);
            boolean selected = choice.isChecked();
            choice.setTextColor(selected ? Ui.BLUE_INK : Ui.INK);
            choice.setBackground(Ui.touch(this, selected ? Ui.ACCENT : Ui.BG, 7, 0));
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
        line.setBackgroundColor(Ui.RULE);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(1));
        params.topMargin = dp(top);
        parent.addView(line, params);
    }

    private void heading(LinearLayout parent, String name, String subline) {
        LinearLayout labels = column();
        TextView title = text(name, 18, Ui.INK, true);
        title.setAccessibilityHeading(true);
        labels.addView(title);
        labels.addView(text(subline, 14, Ui.MUTED, false), margin(2, 0));
        parent.addView(labels, weighted());
    }

    private TextView sectionValue(LinearLayout heading) {
        TextView value = text("", 14, Ui.MUTED, true);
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
        view.setTextSize(sp);
        view.setTextColor(color);
        view.setTypeface(Typeface.create(medium ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        return view;
    }

    private Button button(String value, Runnable action) {
        Button button = new Button(this);
        button.setAllCaps(false);
        button.setText(value);
        button.setTextSize(15);
        button.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        button.setStateListAnimator(null);
        button.setMinimumWidth(0);
        button.setMinWidth(0);
        button.setMinimumHeight(dp(48));
        button.setMinHeight(dp(48));
        button.setPadding(dp(10), dp(6), dp(10), dp(6));
        Ui.buttonStyle(button, Ui.RAISED, Ui.INK);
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
