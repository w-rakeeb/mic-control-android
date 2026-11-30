package com.wrakeeb.miccontrol;

import android.Manifest;
import android.animation.ValueAnimator;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.function.IntConsumer;

public final class MainActivity extends Activity {
    private static final int NOTIFICATIONS = 3;
    private MicController mic;
    private Ui.Palette palette;
    private TextView status, description, accessValue, notice, floatingValue;
    private LinearLayout primary;
    private Button mute, access, floating;
    private Ui.SignalPath signal;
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

    private void showScreen() {
        micState = null;
        getWindow().setStatusBarColor(palette.background);
        getWindow().setNavigationBarColor(palette.background);
        setContentView(makeScreen());
        Ui.reveal(primary, 8, .88f, 240);
    }

    private ScrollView makeScreen() {
        ScrollView page = new ScrollView(this);
        page.setBackgroundColor(palette.background);
        page.setFillViewport(true);
        page.setClipToPadding(false);
        LinearLayout outer = column();
        outer.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        outer.setPadding(dp(20), dp(8), dp(20), dp(24));
        page.addView(outer);
        LinearLayout content = column();
        int width = Math.min(getResources().getDisplayMetrics().widthPixels - dp(40), dp(520));
        outer.addView(content, new LinearLayout.LayoutParams(width, -2));

        LinearLayout header = row();
        TextView name = text("Mic Control", 18, Ui.INK, true);
        name.setAccessibilityHeading(true);
        header.addView(name, weighted());
        Button theme = button("Theme", this::chooseTheme);
        Ui.buttonStyle(theme, palette.background, Ui.MUTED);
        GradientDrawable themeDot = Ui.shape(this, palette.accent, 4, 0);
        themeDot.setBounds(0, 0, dp(8), dp(8));
        theme.setCompoundDrawablePadding(dp(8));
        theme.setCompoundDrawablesRelative(themeDot, null, null, null);
        theme.setContentDescription("Theme, " + palette.label);
        header.addView(theme, new LinearLayout.LayoutParams(-2, -2));
        content.addView(header, margin(0, 16));

        primary = column();
        primary.setPadding(dp(20), dp(20), dp(20), dp(20));
        primary.setBackground(Ui.shape(this, palette.surface, 16, Ui.HAIRLINE));
        primary.addView(text("Quick mute", 14, Ui.MUTED, true));
        status = text("Checking…", 36, Ui.INK, true);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        primary.addView(status, margin(4, 0));
        signal = new Ui.SignalPath(this, palette);
        LinearLayout.LayoutParams channel = new LinearLayout.LayoutParams(-1, dp(56));
        channel.topMargin = dp(12);
        primary.addView(signal, channel);
        description = text("", 14, Ui.MUTED, false);
        description.setVisibility(View.GONE);
        primary.addView(description, margin(12, 0));
        mute = button("Mute microphone", () -> mic.toggle(false));
        mute.setMinHeight(dp(52));
        Ui.buttonStyle(mute, Ui.INK, palette.onAccent);
        primary.addView(mute, margin(16, 0));
        content.addView(primary);

        LinearLayout privacy = column();
        LinearLayout privacyHeading = row();
        heading(privacyHeading, "Microphone access", "Apps receive silence while blocked");
        accessValue = sectionValue(privacyHeading);
        privacy.addView(privacyHeading);
        access = button("Connect Shizuku", this::handleAccess);
        LinearLayout.LayoutParams accessSpace = new LinearLayout.LayoutParams(-2, -2);
        accessSpace.topMargin = dp(12);
        privacy.addView(access, accessSpace);
        content.addView(privacy, margin(24, 0));
        divider(content, 20);

        LinearLayout quick = column();
        LinearLayout floatingHeading = row();
        heading(floatingHeading, "Floating button", "Tap to toggle, drag to move");
        floatingValue = sectionValue(floatingHeading);
        quick.addView(floatingHeading);
        LinearLayout actions = row();
        floating = button("Show button", this::toggleFloating);
        floating.setMaxWidth((width - dp(8)) / 2);
        actions.addView(floating, new LinearLayout.LayoutParams(-2, -2));
        Button custom = button("Customize", this::customize);
        custom.setMaxWidth((width - dp(8)) / 2);
        Ui.buttonStyle(custom, palette.background, Ui.INK);
        LinearLayout.LayoutParams customSpace = new LinearLayout.LayoutParams(-2, -2);
        customSpace.setMarginStart(dp(8));
        actions.addView(custom, customSpace);
        quick.addView(actions, margin(12, 0));
        content.addView(quick, margin(20, 0));

        notice = text("", 14, palette.accent, false);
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
        Ui.MicState state = blocked ? Ui.MicState.BLOCKED : !mic.muteKnown ? Ui.MicState.CHECKING
                : muted ? Ui.MicState.MUTED : Ui.MicState.UNMUTED;
        if (state != micState) {
            boolean animate = micState != null && status.isShown();
            micState = state;
            signal.showState(state);
            status.setText(blocked ? "Access blocked" : !mic.muteKnown ? "Checking…" : muted ? "Muted" : "Unmuted");
            if (animate) Ui.reveal(status, 4, .8f, 200);
        }
        boolean hardwareOnly = mic.privacyKnown() && (mic.privacy & PrivacyState.HARDWARE) != 0 && !mic.softwareBlocked();
        description.setText(hardwareOnly ? "Turn the hardware switch back on"
                : blocked ? "Allow mic access below to use Quick mute" : "");
        description.setVisibility(blocked ? View.VISIBLE : View.GONE);
        mute.setText(muted ? "Unmute microphone" : "Mute microphone");
        mute.setVisibility(blocked ? View.GONE : View.VISIBLE);
        mute.setEnabled(mic.muteKnown && !blocked && !mic.busy);
        accessValue.setText(mic.privacyKnown() ? blocked ? "Blocked" : "Allowed"
                : mic.connecting() ? "Connecting…" : mic.hasBridge() ? "Unknown"
                : !mic.supportsPrivacy ? "In Settings" : "Needs setup");
        accessValue.setTextColor(blocked ? Ui.RED : Ui.MUTED);
        if (!mic.supportsPrivacy) access.setText("Open Android privacy settings");
        else if (mic.connecting()) access.setText("Connecting to Shizuku…");
        else if (mic.privacyKnown()) {
            if (hardwareOnly) access.setText("Hardware switch is off");
            else access.setText(mic.softwareBlocked() ? "Allow mic access" : "Block mic access");
        } else access.setText(mic.hasBridge() ? "Refresh mic access" : "Connect Shizuku");
        access.setEnabled(!mic.busy && !mic.connecting()
                && (!mic.privacyKnown() || (mic.privacy & PrivacyState.HARDWARE) == 0 || mic.softwareBlocked()));

        floatingValue.setText(mic.floating ? "On" : "Off");
        floatingValue.setTextColor(mic.floating ? Ui.INK : Ui.MUTED);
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
        sheet.addView(panelHeader("Floating button", () -> customization.dismiss()));

        ScrollView scroll = new ScrollView(this);
        scroll.setClipToPadding(false);
        LinearLayout options = column();
        options.setPadding(dp(20), dp(8), dp(20), dp(20));
        scroll.addView(options);
        sheet.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        FrameLayout previewSurface = new FrameLayout(this);
        previewSurface.setBackground(Ui.shape(this, palette.background, 12, 0));
        TextView previewLabel = text("Preview", 13, Ui.MUTED, true);
        FrameLayout.LayoutParams labelSpace = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START);
        labelSpace.setMargins(dp(12), dp(8), dp(12), 0);
        previewSurface.addView(previewLabel, labelSpace);
        preview = new Ui.Bubble(this);
        FrameLayout.LayoutParams previewSpace = new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER);
        previewSpace.topMargin = dp(12);
        previewSurface.addView(preview, previewSpace);
        options.addView(previewSurface, new LinearLayout.LayoutParams(-1, dp(104)));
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
        snap.setThumbTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{palette.accent, Ui.MUTED}));
        snap.setTrackTintList(ColorStateList.valueOf(palette.divider));
        snap.setChecked(prefs.getBoolean(FloatingMicService.SNAP, true));
        snap.setOnCheckedChangeListener((view, checked) -> prefs.edit().putBoolean(FloatingMicService.SNAP, checked).apply());
        options.addView(snap, margin(4, 8));
        options.addView(button("Reset position", () -> {
            prefs.edit().remove(FloatingMicService.X).remove(FloatingMicService.Y).apply();
            Toast.makeText(this, "Floating button position reset", Toast.LENGTH_SHORT).show();
        }), new LinearLayout.LayoutParams(-1, -2));
        showPanel(sheet, 664);
    }

    private void chooseTheme() {
        LinearLayout sheet = column();
        RadioGroup choices = new RadioGroup(this);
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
        choices.setPadding(dp(20), dp(8), dp(20), dp(20));
        scroll.addView(choices);
        sheet.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        for (Ui.Palette option : options) {
            RadioButton choice = new RadioButton(this);
            choice.setId(View.generateViewId());
            choice.setText(option.label);
            choice.setTextSize(16);
            choice.setTextColor(Ui.INK);
            choice.setMinHeight(dp(56));
            choice.setGravity(Gravity.CENTER_VERTICAL);
            choice.setPadding(dp(12), dp(8), dp(12), dp(8));
            choice.setCompoundDrawablePadding(dp(8));
            choice.setButtonTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked}, {}},
                    new int[]{option.accent, Ui.MUTED}));
            GradientDrawable swatch = Ui.shape(this, option.accent, 6, 0);
            swatch.setBounds(0, 0, dp(32), dp(20));
            choice.setCompoundDrawablesRelative(null, null, swatch, null);
            choice.setBackground(Ui.touch(this, palette.raised, 8, Ui.HAIRLINE));
            RadioGroup.LayoutParams spacing = new RadioGroup.LayoutParams(-1, -2);
            spacing.bottomMargin = dp(8);
            choices.addView(choice, spacing);
            if (option == palette) choices.check(choice.getId());
        }
        showPanel(sheet, 368);
    }

    private LinearLayout panelHeader(String label, Runnable finish) {
        LinearLayout toolbar = row();
        toolbar.setPadding(dp(20), dp(12), dp(16), dp(8));
        TextView title = text(label, 20, Ui.INK, true);
        title.setAccessibilityHeading(true);
        toolbar.addView(title, weighted());
        Button done = button("Done", finish);
        Ui.buttonStyle(done, Ui.INK, palette.onAccent);
        toolbar.addView(done, new LinearLayout.LayoutParams(-2, -2));
        return toolbar;
    }

    private void showPanel(LinearLayout sheet, int maxHeight) {
        sheet.setBackground(Ui.shape(this, palette.surface, 20, Ui.HAIRLINE));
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
        Window window = customization.getWindow();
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
        customization.show();
    }

    private void group(LinearLayout parent, String title, String[] labels, int value, IntConsumer change) {
        TextView header = text(title, 14, Ui.MUTED, true);
        header.setAccessibilityHeading(true);
        parent.addView(header, margin(12, 4));
        RadioGroup choices = new RadioGroup(this);
        choices.setOrientation(LinearLayout.HORIZONTAL);
        choices.setBackground(Ui.shape(this, palette.background, 12, 0));
        choices.setPadding(dp(4), dp(4), dp(4), dp(4));
        int initial = Math.max(0, Math.min(labels.length - 1, value));
        for (int i = 0; i < labels.length; i++) {
            RadioButton choice = new RadioButton(this);
            choice.setId(View.generateViewId());
            choice.setButtonDrawable((android.graphics.drawable.Drawable) null);
            choice.setText(labels[i]);
            choice.setTextSize(14);
            choice.setMinimumHeight(dp(48));
            choice.setGravity(Gravity.CENTER);
            choice.setPadding(dp(4), dp(4), dp(4), dp(4));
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
            Ui.reveal(preview, 4, .8f, 200);
        });
        parent.addView(choices);
    }

    private void select(RadioGroup choices) {
        for (int i = 0; i < choices.getChildCount(); i++) {
            RadioButton choice = (RadioButton) choices.getChildAt(i);
            boolean selected = choice.isChecked();
            choice.setTextColor(selected ? palette.accent : Ui.MUTED);
            choice.setBackground(Ui.touch(this, selected ? palette.raised : palette.background, 8, selected ? Ui.HAIRLINE : 0));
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
        line.setBackgroundColor(Ui.HAIRLINE);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(1));
        params.topMargin = dp(top);
        parent.addView(line, params);
    }

    private void heading(LinearLayout parent, String name, String subline) {
        LinearLayout labels = column();
        TextView title = text(name, 16, Ui.INK, true);
        title.setAccessibilityHeading(true);
        labels.addView(title);
        labels.addView(text(subline, 14, Ui.MUTED, false), margin(4, 0));
        parent.addView(labels, weighted());
    }

    private TextView sectionValue(LinearLayout heading) {
        TextView value = text("", 14, Ui.MUTED, true);
        value.setGravity(Gravity.END);
        value.setMaxWidth(dp(112));
        LinearLayout.LayoutParams space = new LinearLayout.LayoutParams(-2, -2);
        space.setMarginStart(dp(12));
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
        button.setPadding(dp(12), dp(8), dp(12), dp(8));
        Ui.buttonStyle(button, palette.raised, Ui.INK);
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
