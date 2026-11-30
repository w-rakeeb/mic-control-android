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
import android.graphics.fonts.Font;
import android.graphics.fonts.FontFamily;
import android.graphics.fonts.FontStyle;
import android.text.TextUtils;
import android.util.SparseArray;
import android.view.Gravity;
import android.view.View;
import android.view.animation.PathInterpolator;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.IOException;

final class Ui {
    static final int INK = 0xfff3f4f6, MUTED = 0xffb8bfcb, RED = 0xffffb7b3;
    static final int MUTE_SURFACE = 0xff2b2228;
    private static final PathInterpolator MOVE = new PathInterpolator(.2f, .72f, .2f, 1);
    private static final String THEME = "appearance_palette";

    enum Palette {
        GLACIER("Glacier", 0xff101216, 0xff1a1e25, 0xff242a34, 0xff383f4c, 0xffb0c8f7, 0xff121b2b),
        GRAPHITE("Graphite", 0xff0a0a0a, 0xff19191a, 0xff2a2a2a, 0xff454545, 0xffe6e3e2, 0xff202020),
        MAUVE("Mauve", 0xff191619, 0xff241e24, 0xff322832, 0xff4d414e, 0xffd7b6c8, 0xff2a1e27),
        AMBER("Amber", 0xff18181a, 0xff211f2a, 0xff302d3d, 0xff474a79, 0xffe7bf5d, 0xff282131),
        INSTRUMENT_SERIF("Instrument Serif", 0xfff2f1ec, 0xfffbfaf6, 0xffe3e0d8, 0xffc7c6c2,
                0xfffdfcf8, 0xff191916, "InstrumentSerif-Regular.ttf", 400, true),
        GENERAL_SANS("General Sans", 0xffd9d2c8, 0xfff0ebe3, 0xffebe4da, 0xffb4ac9f,
                0xfffaf7f1, 0xff1c1a17, "GeneralSans-Variable.ttf", 0, true),
        GEIST("Geist", 0xff1f1f1f, 0xff272727, 0xff343434, 0xff535353,
                0xffefefef, 0xff191919, "Geist-Variable.ttf", 0, false),
        SATOSHI("Satoshi", 0xff3b4fd2, 0xff242d7a, 0xff202a71, 0xff8291e2,
                0xff222e7a, 0xfff5f7ff, "Satoshi-Variable.ttf", 0, false),
        CAL_SANS("Cal Sans", 0xffe2664c, 0xfffcf4f1, 0xfff9d8d1, 0xffb4513a,
                0xff56271d, 0xfffffbf7, "CalSans-SemiBold.ttf", 600, true),
        INTER("Inter", 0xff6f8a6b, 0xffdae1d9, 0xffd1dcce, 0xff3f503e,
                0xff293328, 0xfff5f7f4, "Inter-Variable.ttf", 0, true);

        final String label;
        final int background, surface, raised, divider, accent, onAccent;
        final int ink, muted, alert, muteSurface;
        final boolean lightChrome;
        private final String font;
        private final int staticWeight;
        private final SparseArray<Typeface> faces = new SparseArray<>();

        Palette(String label, int background, int surface, int raised, int divider, int accent, int onAccent) {
            this(label, background, surface, raised, divider, accent, onAccent, null, 0, false);
        }

        Palette(String label, int background, int surface, int raised, int divider, int accent, int onAccent,
                String font, int staticWeight, boolean lightChrome) {
            this.label = label;
            this.background = background;
            this.surface = surface;
            this.raised = raised;
            this.divider = divider;
            this.accent = accent;
            this.onAccent = onAccent;
            this.font = font;
            this.staticWeight = staticWeight;
            this.lightChrome = lightChrome;
            ink = lightChrome ? 0xff151514 : INK;
            int secondary = lightChrome ? 0xff242222 : MUTED;
            muted = contrast(secondary, background) >= 4.5 ? secondary : ink;
            alert = lightChrome ? 0xff762b26 : RED;
            muteSurface = lightChrome ? 0xfff8e2dc : MUTE_SURFACE;
        }

        Typeface face(Context context, int weight) {
            if (font == null) {
                if (weight >= 700) return Typeface.create(Typeface.DEFAULT, weight, false);
                return Typeface.create(weight >= 500 ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL);
            }
            int resolved = staticWeight == 0 ? weight : staticWeight;
            Typeface cached = faces.get(resolved);
            if (cached != null) return cached;
            try {
                Font.Builder builder = new Font.Builder(context.getAssets(), "fonts/" + font).setWeight(resolved);
                if (staticWeight == 0) builder.setFontVariationSettings("'wght' " + resolved);
                FontFamily family = new FontFamily.Builder(builder.build()).build();
                Typeface face = new Typeface.CustomFallbackBuilder(family)
                        .setSystemFallback("sans-serif")
                        .setStyle(new FontStyle(resolved, FontStyle.FONT_SLANT_UPRIGHT)).build();
                faces.put(resolved, face);
                return face;
            } catch (IOException e) {
                throw new IllegalStateException("Unable to load " + font, e);
            }
        }

        int textSize(int size) {
            return font != null && font.startsWith("InstrumentSerif") && size <= 20 ? size + 2 : size;
        }

        int accentFor(int fill) {
            return contrast(accent, fill) >= 4.5 ? accent : ink;
        }

        int alertFor(int fill) {
            return contrast(alert, fill) >= 4.5 ? alert : ink;
        }

        int primaryButtonInk() {
            return font == null ? INK : accent;
        }

        boolean customFont() {
            return font != null;
        }
    }

    private static double contrast(int foreground, int background) {
        double a = Color.luminance(foreground), b = Color.luminance(background);
        return (Math.max(a, b) + .05) / (Math.min(a, b) + .05);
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
            int fore = off ? palette.alertFor(palette.surface) : palette.accentFor(palette.surface);
            int opacityIndex = Math.max(0, Math.min(2, prefs.getInt(FloatingMicService.OPACITY, 2)));
            int opacity = FloatingMicService.OPACITIES[opacityIndex];
            int background = (Math.round(255 * opacity / 100f) << 24) | (palette.surface & 0xffffff);
            Context context = getContext();
            setMinimumWidth(dp(context, width(prefs)));
            setMinimumHeight(dp(context, height(prefs)));
            setBackground(touch(context, background, 14, fore));
            icon.style(off, fore, palette.surface);
            label.setTextColor(palette.ink);
            label.setTypeface(palette.face(context, 500));
            label.setTextSize(palette.textSize(12));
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
