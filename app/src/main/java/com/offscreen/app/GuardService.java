package com.offscreen.app;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.telecom.TelecomManager;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.HashSet;
import java.util.Set;

/** يحسب الوقت، يرسل الإشعارات، ويقفل التطبيقات. */
public class GuardService extends AccessibilityService {
    static final int STATUS_ID = 1, PROMPT_ID = 2, END_ID = 3;
    static final long HALF_HOUR = 30 * 60_000L;
    static GuardService instance;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Store store;
    private String current = "";
    private long last;
    private boolean wasOn;
    private View overlay;
    private TextView overlayText;
    private TextView resumeButton;
    private String lastStatus = "";

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            step();
            handler.postDelayed(this, 1000);
        }
    };

    @Override protected void onServiceConnected() {
        instance = this;
        store = new Store(this);
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("status", "الوقت المتبقي", NotificationManager.IMPORTANCE_LOW));
        nm.createNotificationChannel(new NotificationChannel("alert", "تنبيهات الوقت", NotificationManager.IMPORTANCE_HIGH));
        last = SystemClock.elapsedRealtime();
        handler.removeCallbacks(tick);
        handler.post(tick);
    }

    private boolean screenInUse() {
        return getSystemService(PowerManager.class).isInteractive()
                && !getSystemService(KeyguardManager.class).isKeyguardLocked();
    }

    private void step() {
        store.rollover();
        long now = SystemClock.elapsedRealtime();
        long delta = Math.min(now - last, 5000);
        last = now;
        boolean on = screenInUse();
        if (on && wasOn) count(delta);
        wasOn = on;
        refresh();
    }

    private void count(long delta) {
        String key = "used_" + Store.day(0);
        store.p.edit().putLong(key, store.used(0) + delta).apply();
        if (!store.active() || store.locked()) return;

        long left = Math.max(0, store.left() - delta);
        long since = store.p.getLong("sincePrompt", 0) + delta;
        if (left == 0) {
            since = 0;
            getSystemService(NotificationManager.class).cancel(PROMPT_ID);
            notify(END_ID, builder("alert").setContentTitle("خلص وقتك")
                    .setContentText("التطبيقات غير الضرورية انقفلت").setAutoCancel(true).build());
        } else if (since >= HALF_HOUR) {
            since = 0;
            notify(PROMPT_ID, builder("alert").setContentTitle("تبغى تكمل أو توقف؟")
                    .setContentText("باقي من وقتك " + Store.clock(left))
                    .addAction(action("continue", "أكمل"))
                    .addAction(action("stop", "أوقف"))
                    .setAutoCancel(true).build());
        }
        store.p.edit().putLong("left", left).putLong("sincePrompt", since).apply();
    }

    private Notification.Builder builder(String channel) {
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, channel)
                .setSmallIcon(R.drawable.ic_stat).setContentIntent(open);
    }

    private Notification.Action action(String name, String label) {
        Intent i = new Intent(this, ActionReceiver.class).setAction(name);
        PendingIntent pi = PendingIntent.getBroadcast(this, 0, i,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Action.Builder(null, label, pi).build();
    }

    private void notify(int id, Notification n) {
        getSystemService(NotificationManager.class).notify(id, n);
    }

    /** يحدث إشعار الوقت وشاشة القفل. */
    void refresh() {
        String status = !store.active() ? "" : "باقي " + Store.clock(store.left() / 60_000 * 60_000)
                + (store.paused() ? " (موقّف)" : "");
        if (!status.equals(lastStatus)) {
            lastStatus = status;
            if (status.isEmpty()) getSystemService(NotificationManager.class).cancel(STATUS_ID);
            else notify(STATUS_ID, builder("status").setContentTitle("off screen")
                    .setContentText(status).setOngoing(true).setOnlyAlertOnce(true).build());
        }
        if (store.locked() && screenInUse() && !isAllowed(current)) show();
        else hide();
    }

    private String homePackage() {
        ResolveInfo r = getPackageManager().resolveActivity(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0);
        return r == null ? "" : r.activityInfo.packageName;
    }

    private Set<String> keyboards() {
        Set<String> s = new HashSet<>();
        for (InputMethodInfo i : getSystemService(InputMethodManager.class).getEnabledInputMethodList())
            s.add(i.getPackageName());
        return s;
    }

    /** المكالمات والشاشة الرئيسية مسموحة دائماً. */
    private boolean isAllowed(String pkg) {
        if (pkg.isEmpty() || pkg.equals(getPackageName()) || pkg.equals(homePackage())) return true;
        String dialer = getSystemService(TelecomManager.class).getDefaultDialerPackage();
        if (pkg.equals(dialer) || pkg.equals("com.android.phone") || pkg.equals("com.android.server.telecom")
                || pkg.contains("incallui") || pkg.contains("emergency")) return true;
        return store.allowed().contains(pkg);
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if (store == null || e.getPackageName() == null) return;
        String pkg = e.getPackageName().toString();
        if (pkg.equals("com.android.systemui") || keyboards().contains(pkg)) return;
        // نتجاهل أحداث شاشة القفل الخاصة فينا
        if (pkg.equals(getPackageName())
                && !String.valueOf(e.getClassName()).endsWith("Activity")) return;
        current = pkg;
        refresh();
    }

    private void show() {
        if (overlay == null) {
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            box.setGravity(Gravity.CENTER);
            box.setPadding(Ui.dp(this, 30), Ui.dp(this, 30), Ui.dp(this, 30), Ui.dp(this, 30));
            box.setBackgroundColor(Ui.BG);
            ImageView moon = new ImageView(this);
            moon.setImageResource(R.drawable.ic_moon);
            moon.setBackground(Ui.round(this, Ui.ACCENT, 60));
            box.addView(moon, new LinearLayout.LayoutParams(Ui.dp(this, 120), Ui.dp(this, 120)));
            overlayText = Ui.text(this, "", 26, Color.WHITE);
            overlayText.setPadding(0, Ui.dp(this, 22), 0, Ui.dp(this, 22));
            box.addView(overlayText);
            resumeButton = Ui.button(this, "أكمل وقتي", 0xFF0F9F8F, v -> { store.pause(false); refresh(); });
            box.addView(resumeButton, Ui.block(this, 10));
            box.addView(Ui.button(this, "تمديد ١٥ دقيقة", Ui.ACCENT, v -> { store.extend(); refresh(); }),
                    Ui.block(this, 10));
            box.addView(Ui.button(this, "الرئيسية", Ui.CARD, v -> {
                performGlobalAction(GLOBAL_ACTION_HOME);
                current = homePackage();
                refresh();
            }), Ui.block(this, 10));
            final boolean[] sure = {false};
            TextView off = Ui.button(this, "إيقاف التنظيم لليوم كامل", Ui.CARD, null);
            off.setTextColor(Ui.RED);
            off.setOnClickListener(v -> {
                if (sure[0]) { store.stopToday(); refresh(); }
                else { sure[0] = true; off.setText("اضغط مرة ثانية للتأكيد"); }
            });
            box.addView(off, Ui.block(this, 10));
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-1, -1,
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
            box.setAlpha(0);
            getSystemService(WindowManager.class).addView(box, lp);
            box.animate().alpha(1).setDuration(250).start();
            Ui.enter(box);
            overlay = box;
        }
        boolean timeLeft = store.left() > 0;
        overlayText.setText(timeLeft ? "أنت موقّف الآن\nباقي " + Store.clock(store.left()) : "خلص وقتك");
        resumeButton.setVisibility(timeLeft ? View.VISIBLE : View.GONE);
    }

    private void hide() {
        if (overlay == null) return;
        final View old = overlay;
        overlay = null;
        old.animate().alpha(0).setDuration(180)
                .withEndAction(() -> getSystemService(WindowManager.class).removeView(old)).start();
    }

    @Override public void onInterrupt() { }

    @Override public boolean onUnbind(Intent i) {
        handler.removeCallbacks(tick);
        hide();
        getSystemService(NotificationManager.class).cancel(STATUS_ID);
        instance = null;
        return false;
    }
}
