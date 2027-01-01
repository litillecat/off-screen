package com.offscreen.app;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.LinearLayout;
import android.widget.TextView;

/** ألوان وعناصر الواجهة. */
final class Ui {
    static final int BG = 0xFF0B1020, CARD = 0xFF171E36, ACCENT = 0xFF7C6CFF, TEAL = 0xFF2DD4BF,
            MUTED = 0xFF95A0BF, RED = 0xFFFB7185;

    static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    static GradientDrawable round(Context c, int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, radius));
        return g;
    }

    static TextView text(Context c, String s, float size, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    static TextView button(Context c, String label, int color, View.OnClickListener l) {
        TextView b = text(c, label, 16, Color.WHITE);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x40FFFFFF), round(c, color, 16), null));
        b.setPadding(dp(c, 16), dp(c, 15), dp(c, 16), dp(c, 15));
        b.setClickable(true);
        b.setFocusable(true);
        b.setOnClickListener(l);
        b.setOnTouchListener((v, e) -> {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) v.animate().scaleX(.96f).scaleY(.96f).setDuration(90).start();
            else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL)
                v.animate().scaleX(1).scaleY(1).setDuration(140).start();
            return false;
        });
        return b;
    }

    static LinearLayout.LayoutParams block(Context c, float top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(c, top);
        return p;
    }

    /** ظهور متتابع للعناصر. */
    static void enter(LinearLayout box) {
        for (int i = 0; i < box.getChildCount(); i++) {
            View v = box.getChildAt(i);
            v.setAlpha(0);
            v.setTranslationY(dp(box.getContext(), 24));
            v.animate().alpha(1).translationY(0).setStartDelay(i * 60L).setDuration(380)
                    .setInterpolator(new DecelerateInterpolator()).start();
        }
    }
}
