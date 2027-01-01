package com.offscreen.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/** العداد الدائري. */
class RingView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();
    private float shown, target;
    private String big = "--", small = "";
    private int color = Ui.ACCENT;
    private ValueAnimator anim;

    RingView(Context c) { super(c); }

    void set(float fraction, String big, String small, int color) {
        this.big = big;
        this.small = small;
        this.color = color;
        if (Math.abs(fraction - target) > .0001f) {
            target = fraction;
            if (anim != null) anim.cancel();
            anim = ValueAnimator.ofFloat(shown, target);
            anim.setDuration(700);
            anim.setInterpolator(new DecelerateInterpolator());
            anim.addUpdateListener(a -> { shown = (float) a.getAnimatedValue(); invalidate(); });
            anim.start();
        }
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        float size = Math.min(getWidth(), getHeight()), stroke = size * .06f;
        float cx = getWidth() / 2f, cy = getHeight() / 2f, r = size / 2f - stroke;
        oval.set(cx - r, cy - r, cx + r, cy + r);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(stroke);
        paint.setColor(Ui.CARD);
        canvas.drawOval(oval, paint);
        paint.setColor(color);
        if (shown > 0) canvas.drawArc(oval, -90, 360 * Math.min(1, shown), false, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setColor(0xFFFFFFFF);
        paint.setTextSize(size * .15f);
        paint.setFakeBoldText(true);
        canvas.drawText(big, cx, cy + size * .03f, paint);
        paint.setFakeBoldText(false);
        paint.setColor(Ui.MUTED);
        paint.setTextSize(size * .06f);
        canvas.drawText(small, cx, cy + size * .15f, paint);
    }
}
