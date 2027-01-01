package com.offscreen.app;

import android.content.Context;
import android.content.SharedPreferences;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** كل بيانات التطبيق محفوظة في الجوال فقط. */
final class Store {
    final SharedPreferences p;

    Store(Context c) { p = c.getSharedPreferences("offscreen", Context.MODE_PRIVATE); }

    static String day(int back) {
        Calendar c = Calendar.getInstance();
        c.add(Calendar.DAY_OF_YEAR, -back);
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(c.getTime());
    }

    /** بداية يوم جديد: يرجع الرصيد كامل. */
    void rollover() {
        if (day(0).equals(p.getString("day", ""))) return;
        p.edit().putString("day", day(0))
                .putLong("left", budget())
                .putLong("sincePrompt", 0)
                .putBoolean("paused", false)
                .putBoolean("offToday", false).apply();
    }

    long budget() { return p.getLong("budget", 0); }          // بالملي ثانية
    long left() { return p.getLong("left", 0); }
    long used(int back) { return p.getLong("used_" + day(back), 0); }
    boolean paused() { return p.getBoolean("paused", false); }
    boolean offToday() { return p.getBoolean("offToday", false); }
    boolean active() { return budget() > 0 && !offToday(); }
    boolean locked() { return active() && (paused() || left() <= 0); }

    void setBudget(long ms) {
        rollover();
        p.edit().putLong("budget", ms).putLong("left", ms).putLong("sincePrompt", 0)
                .putBoolean("paused", false).putBoolean("offToday", false).apply();
    }
    void extend() {
        rollover();
        p.edit().putLong("left", Math.max(0, left()) + 15 * 60_000L)
                .putBoolean("paused", false).apply();
    }
    void pause(boolean v) { p.edit().putBoolean("paused", v).apply(); }
    void stopToday() { rollover(); p.edit().putBoolean("offToday", true).putBoolean("paused", false).apply(); }

    Set<String> allowed() { return new HashSet<>(p.getStringSet("allowed", new HashSet<String>())); }
    void setAllowed(Set<String> s) { p.edit().putStringSet("allowed", s).apply(); }

    static String clock(long ms) {
        long s = (Math.max(0, ms) + 999) / 1000;
        return String.format(Locale.US, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60);
    }
}
