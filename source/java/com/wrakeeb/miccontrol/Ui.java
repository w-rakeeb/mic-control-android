package com.wrakeeb.miccontrol;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

final class Ui {
    static final int BG = 0xff101216, PANEL = 0xff1a1e25, RAISED = 0xff242a34, RULE = 0xff383f4c;
    static final int INK = 0xfff3f4f6, MUTED = 0xffb8bfcb, ACCENT = 0xffb0c8f7, RED = 0xffffb7b3;
    static final int BLUE_INK = 0xff121b2b;

    enum MicActionStyle {
        ON(ACCENT, BLUE_INK, BLUE_INK, INK),
        OFF(0xff2b2228, RED, RED, 0xff2b2228),
        WAITING(PANEL, INK, RAISED, INK);

        final int surface, ink, action, actionInk;
        MicActionStyle(int surface, int ink, int action, int actionInk) {
            this.surface = surface;
            this.ink = ink;
            this.action = action;
            this.actionInk = actionInk;
        }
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
            boolean access = prefs.getBoolean(FloatingMicService.MODE, false);
            boolean off = mic.blocked() || mic.muted;
            String state = access && !mic.privacyKnown() ? "Setup"
                    : mic.blocked() ? "Blocked" : !mic.muteKnown ? "Checking" : mic.muted ? "Muted" : "Unmuted";
            String action = access ? (mic.softwareBlocked() ? "allow microphone access" : "block microphone access")
                    : (mic.muted ? "unmute microphone" : "mute microphone");
            int fore = off ? RED : ACCENT;
            int opacityIndex = Math.max(0, Math.min(2, prefs.getInt(FloatingMicService.OPACITY, 2)));
            int opacity = FloatingMicService.OPACITIES[opacityIndex];
            int background = (Math.round(255 * opacity / 100f) << 24) | (PANEL & 0xffffff);
            Context context = getContext();
            setMinimumWidth(dp(context, width(prefs)));
            setMinimumHeight(dp(context, height(prefs)));
            setBackground(touch(context, background, 14, fore));
            icon.style(off, fore, PANEL);
            label.setText(state);
            label.setVisibility(prefs.getBoolean(FloatingMicService.LABEL, false) ? VISIBLE : GONE);
            setContentDescription("Mic Control floating button, " + state + ", " + action);
        }
    }

    static final class MicIcon extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private boolean slashed;
        private int ink = INK;
        private int ground = PANEL;

        MicIcon(Context context) {
            super(context);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        void style(boolean off, int foreground, int background) {
            if (slashed == off && ink == foreground && ground == background) return;
            slashed = off;
            ink = foreground;
            ground = background;
            invalidate();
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
            if (slashed) {
                paint.setColor(ground);
                paint.setStrokeWidth(3.7f);
                canvas.drawLine(4.2f, 4.2f, 19.8f, 19.8f, paint);
                paint.setColor(ink);
                paint.setStrokeWidth(1.55f);
                canvas.drawLine(4.2f, 4.2f, 19.8f, 19.8f, paint);
            }
            canvas.restore();
        }
    }
}
