package com.offscreen.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class MainActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Store store;
    private LinearLayout box;
    private TextView info;
    private Button resume;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            render();
            handler.postDelayed(this, 1000);
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = new Store(this);
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(50, 80, 50, 80);
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        TextView title = new TextView(this);
        title.setText("off screen");
        title.setTextSize(32);
        title.setGravity(Gravity.CENTER);
        box.addView(title);
        info = new TextView(this);
        info.setTextSize(18);
        info.setGravity(Gravity.CENTER);
        info.setPadding(0, 40, 0, 40);
        box.addView(info);

        button("تنظيم الوقت", v -> askHours());
        button("تطبيقات ضرورية جداً", v -> chooseApps());
        resume = button("أكمل وقتي", v -> { store.pause(false); changed(); });
        button("تمديد ١٥ دقيقة", v -> { store.extend(); changed(); });
        button("إيقاف التنظيم لليوم كامل", v -> new AlertDialog.Builder(this)
                .setMessage("متأكد تبغى توقف التنظيم لباقي اليوم؟")
                .setPositiveButton("إيقاف", (d, w) -> { store.stopToday(); changed(); })
                .setNegativeButton("لا", null).show());
        button("فعّل صلاحية القفل (مرة وحدة)",
                v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        button("حقوق الملكية", v -> new AlertDialog.Builder(this)
                .setTitle("حقوق الملكية")
                .setMessage("Abo7MD")
                .setPositiveButton("تمام", null).show());

        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        setContentView(scroll);
        if (Build.VERSION.SDK_INT >= 33)
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
    }

    private Button button(String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setOnClickListener(l);
        box.addView(b, new LinearLayout.LayoutParams(-1, -2));
        return b;
    }

    private void changed() {
        if (GuardService.instance != null) GuardService.instance.refresh();
        render();
    }

    private void render() {
        store.rollover();
        StringBuilder s = new StringBuilder();
        if (GuardService.instance == null) s.append("⚠️ صلاحية القفل غير مفعّلة\n\n");
        if (store.budget() == 0) s.append("اضغط تنظيم الوقت للبدء");
        else if (store.offToday()) s.append("التنظيم موقوف لليوم");
        else s.append("باقي من وقتك\n").append(Store.clock(store.left()))
                    .append(store.paused() ? "\n(موقّف)" : "");
        s.append("\n\nاستخدامك اليوم: ").append(Store.clock(store.used(0)));
        long week = 0;
        for (int i = 0; i < 7; i++) week += store.used(i);
        s.append("\nآخر ٧ أيام: ").append(Store.clock(week));
        info.setText(s);
        resume.setVisibility(store.active() && store.paused() ? View.VISIBLE : View.GONE);
    }

    private void askHours() {
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        input.setHint("مثلاً 3 أو 2.5");
        new AlertDialog.Builder(this).setTitle("كم ساعة تبي باليوم؟").setView(input)
                .setPositiveButton("ابدأ", (d, w) -> {
                    try {
                        StringBuilder t = new StringBuilder();
                        for (char ch : input.getText().toString().toCharArray())
                            t.append(Character.isDigit(ch) ? String.valueOf(Character.digit(ch, 10))
                                    : ch == '٫' || ch == ',' ? "." : String.valueOf(ch));
                        double h = Double.parseDouble(t.toString());
                        if (h > 0 && h <= 24) { store.setBudget(Math.round(h * 3_600_000)); changed(); }
                    } catch (NumberFormatException ignored) { }
                })
                .setNegativeButton("إلغاء", null).show();
    }

    private void chooseApps() {
        PackageManager pm = getPackageManager();
        List<ResolveInfo> apps = pm.queryIntentActivities(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
        apps.sort((a, b) -> a.loadLabel(pm).toString().compareToIgnoreCase(b.loadLabel(pm).toString()));
        List<String> names = new ArrayList<>(), packages = new ArrayList<>();
        for (ResolveInfo r : apps) {
            String p = r.activityInfo.packageName;
            if (p.equals(getPackageName()) || packages.contains(p)) continue;
            packages.add(p);
            names.add(r.loadLabel(pm).toString());
        }
        Set<String> allowed = store.allowed();
        boolean[] checked = new boolean[packages.size()];
        for (int i = 0; i < checked.length; i++) checked[i] = allowed.contains(packages.get(i));
        new AlertDialog.Builder(this).setTitle("ضرورية جداً")
                .setMultiChoiceItems(names.toArray(new String[0]), checked, (d, i, on) -> {
                    if (on) allowed.add(packages.get(i)); else allowed.remove(packages.get(i));
                })
                .setPositiveButton("حفظ", (d, w) -> { store.setAllowed(allowed); changed(); })
                .setNegativeButton("إلغاء", null).show();
    }

    @Override protected void onResume() { super.onResume(); handler.post(tick); }
    @Override protected void onPause() { super.onPause(); handler.removeCallbacks(tick); }
}
