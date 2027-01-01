package com.offscreen.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.NumberPicker;
import android.widget.ScrollView;
import android.widget.TextView;

public class MainActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Store store;
    private RingView ring;
    private BarsView bars;
    private TextView warning, resume, extend, stop;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            render();
            handler.postDelayed(this, 1000);
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = new Store(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        box.setPadding(Ui.dp(this, 22), Ui.dp(this, 28), Ui.dp(this, 22), Ui.dp(this, 28));

        TextView title = Ui.text(this, "off screen", 30, 0xFFFFFFFF);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        box.addView(title);

        warning = Ui.button(this, "⚠️  فعّل صلاحية القفل من هنا", 0xFF9F2D4A,
                v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        box.addView(warning, Ui.block(this, 16));

        ring = new RingView(this);
        box.addView(ring, new LinearLayout.LayoutParams(-1, Ui.dp(this, 270)));

        resume = Ui.button(this, "أكمل وقتي", Ui.TEAL & 0xFF0F9F8F, v -> { store.pause(false); changed(); });
        box.addView(resume, Ui.block(this, 8));
        box.addView(Ui.button(this, "تنظيم الوقت", Ui.ACCENT, v -> askTime()), Ui.block(this, 10));
        box.addView(Ui.button(this, "تطبيقات ضرورية جداً", Ui.CARD, v -> {
            startActivity(new Intent(this, AppsActivity.class));
            overridePendingTransition(R.anim.in_right, R.anim.out_left);
        }), Ui.block(this, 10));

        LinearLayout row = new LinearLayout(this);
        extend = Ui.button(this, "تمديد ١٥ دقيقة", Ui.CARD, v -> { store.extend(); changed(); });
        stop = Ui.button(this, "إيقاف لليوم", Ui.CARD, v -> new AlertDialog.Builder(this)
                .setMessage("متأكد تبغى توقف التنظيم لباقي اليوم؟")
                .setPositiveButton("إيقاف", (d, w) -> { store.stopToday(); changed(); })
                .setNegativeButton("لا", null).show());
        stop.setTextColor(Ui.RED);
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, -2, 1);
        half.setMarginEnd(Ui.dp(this, 10));
        row.addView(extend, half);
        row.addView(stop, new LinearLayout.LayoutParams(0, -2, 1));
        box.addView(row, Ui.block(this, 10));

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.round(this, Ui.CARD, 20));
        card.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 10));
        card.addView(Ui.text(this, "استخدامك آخر ٧ أيام", 15, Ui.MUTED));
        bars = new BarsView(this);
        card.addView(bars, new LinearLayout.LayoutParams(-1, Ui.dp(this, 140)));
        box.addView(card, Ui.block(this, 18));

        TextView rights = Ui.text(this, "حقوق الملكية", 14, Ui.MUTED);
        rights.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 14));
        rights.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("حقوق الملكية")
                .setMessage("Abo7MD")
                .setPositiveButton("تمام", null).show());
        box.addView(rights, Ui.block(this, 8));

        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        setContentView(scroll);
        Ui.enter(box);
        if (Build.VERSION.SDK_INT >= 33)
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
    }

    private void changed() {
        if (GuardService.instance != null) GuardService.instance.refresh();
        render();
    }

    private void render() {
        store.rollover();
        warning.setVisibility(GuardService.instance == null ? View.VISIBLE : View.GONE);
        if (store.budget() == 0) ring.set(0, "--:--", "اضغط تنظيم الوقت للبدء", Ui.ACCENT);
        else if (store.offToday()) ring.set(0, "موقوف", "التنظيم موقوف لليوم", Ui.MUTED);
        else {
            float f = Math.min(1f, store.left() / (float) store.budget());
            String small = store.paused() ? "موقّف مؤقتاً" : store.left() == 0 ? "خلص وقتك" : "باقي من وقتك";
            ring.set(f, Store.clock(store.left()), small, f > .25f ? Ui.ACCENT : Ui.RED);
        }
        resume.setVisibility(store.active() && store.paused() && store.left() > 0 ? View.VISIBLE : View.GONE);
        View row = (View) extend.getParent();
        row.setVisibility(store.active() ? View.VISIBLE : View.GONE);
        bars.set(store);
    }

    private NumberPicker picker(LinearLayout row, String label, int max, int value) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        col.addView(Ui.text(this, label, 14, Ui.MUTED));
        NumberPicker n = new NumberPicker(this);
        n.setMaxValue(max);
        n.setValue(value);
        col.addView(n, new LinearLayout.LayoutParams(-2, -2));
        row.addView(col, new LinearLayout.LayoutParams(0, -2, 1));
        return n;
    }

    private void askTime() {
        LinearLayout row = new LinearLayout(this);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        row.setPadding(0, Ui.dp(this, 16), 0, 0);
        long now = store.budget() == 0 ? 3 * 3_600_000L : store.budget();
        NumberPicker h = picker(row, "ساعة", 24, (int) (now / 3_600_000));
        NumberPicker m = picker(row, "دقيقة", 59, (int) (now / 60_000 % 60));
        new AlertDialog.Builder(this).setTitle("كم وقتك باليوم؟").setView(row)
                .setPositiveButton("ابدأ", (d, w) -> {
                    h.clearFocus();
                    m.clearFocus();
                    long ms = Math.min(24 * 3_600_000L, h.getValue() * 3_600_000L + m.getValue() * 60_000L);
                    if (ms > 0) { store.setBudget(ms); changed(); }
                })
                .setNegativeButton("إلغاء", null).show();
    }

    @Override protected void onResume() { super.onResume(); handler.post(tick); }
    @Override protected void onPause() { super.onPause(); handler.removeCallbacks(tick); }
}
