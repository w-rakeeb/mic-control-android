package com.wrakeeb.miccontrol;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.StateListAnimator;
import android.animation.ValueAnimator;
import android.graphics.*;
import android.graphics.drawable.*;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.animation.PathInterpolator;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

final class Ui {
    static final int INK = 0xfff3f4f6, MUTED = 0xffb8bfcb, RED = 0xffffb7b3;
    static final int HAIRLINE = 0x1af3f4f6;
    private static final PathInterpolator MOVE = new PathInterpolator(.22f, 1, .36f, 1);
    private static final String THEME = "appearance_palette";

    enum Palette {
        GLACIER("Glacier", 0xff101216, 0xff1a1e25, 0xff242a34, 0xff383f4c, 0xffb0c8f7, 0xff121b2b),
        GRAPHITE("Graphite", 0xff0a0a0a, 0xff19191a, 0xff2a2a2a, 0xff454545, 0xffe6e3e2, 0xff202020),
        MAUVE("Mauve", 0xff191619, 0xff241e24, 0xff322832, 0xff4d414e, 0xffd7b6c8, 0xff2a1e27),
        AMBER("Amber", 0xff18181a, 0xff211f2a, 0xff302d3d, 0xff474a79, 0xffe7bf5d, 0xff282131);

        final String label;
        final int background, surface, raised, divider, accent, onAccent;

        Palette(String label, int background, int surface, int raised, int divider, int accent, int onAccent) {
            this.label = label;
            this.background = background;
            this.surface = surface;
            this.raised = raised;
            this.divider = divider;
            this.accent = accent;
            this.onAccent = onAccent;
        }
    }

    enum MicState { CHECKING, UNMUTED, MUTED, BLOCKED }

    static Palette palette(SharedPreferences prefs) {
        String name = prefs.getString(THEME, "");
        for (Palette option : Palette.values()) if (option.name().equals(name)) return option;
        return Palette.GLACIER;
    }

    static void savePalette(SharedPreferences prefs, Palette palette) {
        prefs.edit().putString(THEME, palette.name()).apply();
    }

    static void reveal(View view, float offset, float initialAlpha, int millis) {
        view.animate().cancel();
        if (!ValueAnimator.areAnimatorsEnabled()) {
            view.setAlpha(1);
            view.setTranslationY(0);
            return;
        }
        view.setTranslationY(dp(view.getContext(), offset));
        view.setAlpha(initialAlpha);
        view.animate().translationY(0).alpha(1).setDuration(millis).setInterpolator(MOVE).start();
    }

    static void pressFeedback(View view) {
        if (!ValueAnimator.areAnimatorsEnabled()) return;
        StateListAnimator presses = new StateListAnimator();
        presses.addState(new int[]{android.R.attr.state_pressed, android.R.attr.state_enabled}, scale(view, .97f, 85));
        presses.addState(new int[0], scale(view, 1, 170));
        view.setStateListAnimator(presses);
    }

    private static AnimatorSet scale(View view, float factor, long duration) {
        AnimatorSet animator = new AnimatorSet();
        animator.playTogether(ObjectAnimator.ofFloat(view, View.SCALE_X, factor),
                ObjectAnimator.ofFloat(view, View.SCALE_Y, factor));
        animator.setInterpolator(MOVE);
        animator.setDuration(duration);
        return animator;
    }

    static int dp(Context context, float value) {
        return Math.round(context.getResources().getDisplayMetrics().density * value);
    }

    static GradientDrawable shape(Context context, int fill, int radius, int stroke) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(fill);
        shape.setCornerRadius(dp(context, radius));
        if (stroke != 0) shape.setStroke(dp(context, 1), stroke);
        return shape;
    }

    static RippleDrawable touch(Context context, int fill, int radius, int stroke) {
        return new RippleDrawable(ColorStateList.valueOf(Color.luminance(fill) > .5f ? 0x26000000 : 0x29ffffff),
                shape(context, fill, radius, stroke), shape(context, Color.WHITE, radius, 0));
    }

    static void buttonStyle(Button button, int fill, int ink) {
        button.setBackground(touch(button.getContext(), fill, 8, 0));
        int disabledInk = Color.luminance(fill) > .5f ? 0xff4b566b : MUTED;
        button.setTextColor(new ColorStateList(new int[][]{{-android.R.attr.state_enabled}, {}},
                new int[]{disabledInk, ink}));
    }

    static final class SignalPath extends FrameLayout {
        private final Palette palette;
        private final MicIcon icon;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private MicState state = MicState.CHECKING;

        SignalPath(Context context, Palette palette) {
            super(context);
            this.palette = palette;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            setBackground(shape(context, palette.background, 12, 0));
            setWillNotDraw(false);
            icon = new MicIcon(context);
            FrameLayout.LayoutParams iconSpace = new FrameLayout.LayoutParams(dp(context, 32), dp(context, 32),
                    Gravity.LEFT | Gravity.CENTER_VERTICAL);
            iconSpace.leftMargin = dp(context, 12);
            addView(icon, iconSpace);
        }

        void showState(MicState state) {
            this.state = state;
            boolean cut = state == MicState.MUTED || state == MicState.BLOCKED;
            icon.style(cut, state == MicState.UNMUTED ? palette.accent : cut ? RED : MUTED, palette.background);
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            Context context = getContext();
            float start = dp(context, 52), end = getWidth() - dp(context, 20), y = getHeight() / 2f;
            if (end <= start) return;
            float gate = (start + end) / 2f;
            float gap = Math.min(dp(context, 12), (end - start) / 4f);
            boolean open = state == MicState.UNMUTED;
            boolean cut = state == MicState.MUTED || state == MicState.BLOCKED;
            int input = open ? palette.accent : cut ? RED : MUTED;
            int output = open ? palette.accent : MUTED;

            paint.setStrokeWidth(dp(context, 1.5f));
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(input);
            canvas.drawLine(start, y, gate - gap, y, paint);
            if (open || cut) canvas.drawLine(gate - gap, y, gate + gap, open ? y : y - dp(context, 10), paint);
            paint.setColor(output);
            canvas.drawLine(gate + gap, y, end - dp(context, 4), y, paint);
            canvas.drawCircle(end, y, dp(context, 4), paint);
            paint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(gate + gap, y, dp(context, 3), paint);
            paint.setColor(input);
            canvas.drawCircle(gate - gap, y, dp(context, 3), paint);
        }
    }

    static final class Bubble extends LinearLayout {
        private final MicIcon icon;
        private final TextView label;

        Bubble(Context context) {
            super(context);
            setGravity(Gravity.CENTER);
            setPadding(dp(context, 8), 0, dp(context, 8), 0);
            icon = new MicIcon(context);
            addView(icon, new LayoutParams(dp(context, 24), dp(context, 24)));
            label = new TextView(context);
            label.setTextSize(12);
            label.setTextColor(INK);
            label.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            label.setSingleLine();
            label.setEllipsize(TextUtils.TruncateAt.END);
            label.setPadding(dp(context, 6), 0, 0, 0);
            label.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            addView(label);
        }

        static int height(SharedPreferences prefs) {
            int index = Math.max(0, Math.min(2, prefs.getInt(FloatingMicService.SIZE, 1)));
            return FloatingMicService.SIZES[index];
        }

        static int width(SharedPreferences prefs) {
            return height(prefs) + (prefs.getBoolean(FloatingMicService.LABEL, false) ? 63 : 0);
        }

        void render(MicController mic) {
            SharedPreferences prefs = mic.preferences;
            Palette palette = palette(prefs);
            boolean access = prefs.getBoolean(FloatingMicService.MODE, false);
            boolean off = mic.blocked() || mic.muted;
            String state = access && !mic.privacyKnown() ? "Setup"
                    : mic.blocked() ? "Blocked" : !mic.muteKnown ? "Checking" : mic.muted ? "Muted" : "Unmuted";
            String action = access ? (mic.softwareBlocked() ? "allow microphone access" : "block microphone access")
                    : (mic.muted ? "unmute microphone" : "mute microphone");
            int fore = off ? RED : palette.accent;
            int opacityIndex = Math.max(0, Math.min(2, prefs.getInt(FloatingMicService.OPACITY, 2)));
            int opacity = FloatingMicService.OPACITIES[opacityIndex];
            int background = (Math.round(255 * opacity / 100f) << 24) | (palette.surface & 0xffffff);
            Context context = getContext();
            setMinimumWidth(dp(context, width(prefs)));
            setMinimumHeight(dp(context, height(prefs)));
            setBackground(touch(context, background, 14, fore));
            icon.style(off, fore, palette.surface);
            label.setText(state);
            label.setVisibility(prefs.getBoolean(FloatingMicService.LABEL, false) ? VISIBLE : GONE);
            setContentDescription("Mic Control floating button, " + state + ", " + action);
        }
    }

    static final class MicIcon extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private boolean slashed;
        private int ink = INK;
        private int ground = Palette.GLACIER.surface;
        private float slash;
        private ValueAnimator slashMotion;

        MicIcon(Context context) {
            super(context);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        void style(boolean off, int foreground, int background) {
            if (slashed == off && ink == foreground && ground == background) return;
            boolean stateChanged = slashed != off;
            slashed = off;
            ink = foreground;
            ground = background;
            if (stateChanged) updateSlash(off ? 1f : 0f);
            invalidate();
        }

        private void updateSlash(float end) {
            if (slashMotion != null) slashMotion.cancel();
            if (!isAttachedToWindow() || !isShown() || !ValueAnimator.areAnimatorsEnabled()) {
                slash = end;
                return;
            }
            slashMotion = ValueAnimator.ofFloat(slash, end);
            slashMotion.setDuration(240);
            slashMotion.setInterpolator(MOVE);
            slashMotion.addUpdateListener(frame -> {
                slash = (float) frame.getAnimatedValue();
                invalidate();
            });
            slashMotion.start();
        }

        @Override protected void onDetachedFromWindow() {
            if (slashMotion != null) slashMotion.cancel();
            slash = slashed ? 1f : 0f;
            super.onDetachedFromWindow();
        }

        @Override protected void onDraw(Canvas canvas) {
            float size = Math.min(getWidth(), getHeight());
            canvas.save();
            canvas.translate((getWidth() - size) / 2, (getHeight() - size) / 2);
            canvas.scale(size / 24f, size / 24f);
            paint.setColor(ink);
            paint.setStyle(Paint.Style.FILL);
            canvas.drawRoundRect(9, 3, 15, 14, 3, 3, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.55f);
            paint.setStrokeCap(Paint.Cap.ROUND);
            canvas.drawArc(5.8f, 6.4f, 18.2f, 17.5f, 0, 180, false, paint);
            canvas.drawLine(12, 17.6f, 12, 21, paint);
            canvas.drawLine(9.5f, 21, 14.5f, 21, paint);
            if (slash > 0) {
                float end = 4.2f + 15.6f * slash;
                paint.setColor(ground);
                paint.setStrokeWidth(3.7f);
                canvas.drawLine(4.2f, 4.2f, end, end, paint);
                paint.setColor(ink);
                paint.setStrokeWidth(1.55f);
                canvas.drawLine(4.2f, 4.2f, end, end, paint);
            }
            canvas.restore();
        }
    }
}
