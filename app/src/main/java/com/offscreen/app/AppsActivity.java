package com.offscreen.app;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.Switch;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** اختيار التطبيقات الضرورية. */
public class AppsActivity extends Activity {
    private static final class Item {
        String name, pkg;
        Drawable icon;
    }

    private final List<Item> all = new ArrayList<>(), shown = new ArrayList<>();
    private Store store;
    private Set<String> allowed;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = new Store(this);
        allowed = store.allowed();
        PackageManager pm = getPackageManager();
        Set<String> seen = new HashSet<>();
        for (ResolveInfo r : pm.queryIntentActivities(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
            Item i = new Item();
            i.pkg = r.activityInfo.packageName;
            if (i.pkg.equals(getPackageName()) || !seen.add(i.pkg)) continue;
            i.name = r.loadLabel(pm).toString();
            i.icon = r.loadIcon(pm);
            all.add(i);
        }
        // المختارة أولاً ثم أبجدياً
        all.sort((x, y) -> {
            int c = Boolean.compare(allowed.contains(y.pkg), allowed.contains(x.pkg));
            return c != 0 ? c : x.name.compareToIgnoreCase(y.name);
        });
        shown.addAll(all);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        box.setPadding(Ui.dp(this, 18), Ui.dp(this, 22), Ui.dp(this, 18), 0);
        box.addView(Ui.text(this, "تطبيقات ضرورية جداً", 22, 0xFFFFFFFF));
        box.addView(Ui.text(this, "اللي تختارها ما تنقفل", 14, Ui.MUTED));
        EditText search = new EditText(this);
        search.setHint("بحث");
        search.setSingleLine();
        search.setBackground(Ui.round(this, Ui.CARD, 14));
        search.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 12));
        box.addView(search, Ui.block(this, 14));

        BaseAdapter adapter = new BaseAdapter() {
            @Override public int getCount() { return shown.size(); }
            @Override public Object getItem(int p) { return shown.get(p); }
            @Override public long getItemId(int p) { return p; }
            @Override public View getView(int p, View old, ViewGroup parent) {
                Item item = shown.get(p);
                LinearLayout row = new LinearLayout(AppsActivity.this);
                row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(0, Ui.dp(AppsActivity.this, 10), 0, Ui.dp(AppsActivity.this, 10));
                ImageView icon = new ImageView(AppsActivity.this);
                icon.setImageDrawable(item.icon);
                row.addView(icon, new LinearLayout.LayoutParams(Ui.dp(AppsActivity.this, 40), Ui.dp(AppsActivity.this, 40)));
                TextView name = Ui.text(AppsActivity.this, item.name, 16, 0xFFFFFFFF);
                name.setGravity(Gravity.START);
                name.setPadding(Ui.dp(AppsActivity.this, 14), 0, Ui.dp(AppsActivity.this, 14), 0);
                row.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
                Switch s = new Switch(AppsActivity.this);
                s.setChecked(allowed.contains(item.pkg));
                s.setClickable(false);
                s.setFocusable(false);
                row.addView(s);
                return row;
            }
        };
        ListView list = new ListView(this);
        list.setDivider(null);
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, p, id) -> {
            String pkg = shown.get(p).pkg;
            if (!allowed.remove(pkg)) allowed.add(pkg);
            store.setAllowed(new HashSet<>(allowed));
            adapter.notifyDataSetChanged();
        });
        box.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int c, int d) { }
            @Override public void onTextChanged(CharSequence s, int a, int c, int d) { }
            @Override public void afterTextChanged(Editable e) {
                String q = e.toString().trim().toLowerCase();
                shown.clear();
                for (Item i : all) if (i.name.toLowerCase().contains(q)) shown.add(i);
                adapter.notifyDataSetChanged();
            }
        });
        setContentView(box);
    }

    @Override public void finish() {
        super.finish();
        overridePendingTransition(R.anim.in_left, R.anim.out_right);
    }
}
