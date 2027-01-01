package com.offscreen.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

/** استخدام آخر ٧ أيام. */
class BarsView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final long[] values = new long[7];

    BarsView(Context c) { super(c); }

    void set(Store s) {
        for (int i = 0; i < 7; i++) values[i] = s.used(i);
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        long max = 1;
        for (long v : values) max = Math.max(max, v);
        float slot = getWidth() / 7f, label = Ui.dp(getContext(), 18), top = Ui.dp(getContext(), 18);
        float bottom = getHeight() - label, bar = slot * .45f;
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(Ui.dp(getContext(), 10));
        SimpleDateFormat day = new SimpleDateFormat("EEE", new Locale("ar"));
        for (int i = 0; i < 7; i++) {
            // اليوم على اليسار والأقدم على اليمين
            float x = slot * i + slot / 2;
            float h = Math.max(Ui.dp(getContext(), 4), (bottom - top) * values[i] / max);
            paint.setColor(i == 0 ? Ui.TEAL : Ui.ACCENT);
            canvas.drawRoundRect(x - bar / 2, bottom - h, x + bar / 2, bottom, bar / 3, bar / 3, paint);
            paint.setColor(Ui.MUTED);
            Calendar c = Calendar.getInstance();
            c.add(Calendar.DAY_OF_YEAR, -i);
            canvas.drawText(i == 0 ? "اليوم" : day.format(c.getTime()), x, getHeight() - 4, paint);
            if (values[i] >= 60_000)
                canvas.drawText(String.format(Locale.US, "%d:%02d", values[i] / 3_600_000, values[i] / 60_000 % 60),
                        x, bottom - h - 8, paint);
        }
    }
}
