package com.wrakeeb.miccontrol;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.View;

final class Ui {
    static final int BG = 0xff0b0c0e, PANEL = 0xff14161a, RAISED = 0xff1d2025, RULE = 0xff30343b;
    static final int INK = 0xffeeeef1, MUTED = 0xffaaaeb8, ACCENT = 0xffadc8ff, RED = 0xffffaaa6;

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
        return new RippleDrawable(ColorStateList.valueOf(fill == INK ? 0x26000000 : 0x29ffffff),
                shape(context, fill, radius, stroke), shape(context, Color.WHITE, radius, 0));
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
