package io.github.wangxuerui2003.shortsbraker;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;
import java.text.Collator;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Locale;

/** Launchable apps that may safely receive a rule. */
public final class AppPickerActivity extends Activity {
    private record Entry(String pkg, String label) {}

    private static final int INK = 0xff162f2b;
    private final List<Entry> all = new ArrayList<>();
    private final List<Entry> visible = new ArrayList<>();
    private EditText search;
    private ProgressBar loading;
    private RuleStore store;
    private final Map<String, android.graphics.drawable.Drawable> icons = new ConcurrentHashMap<>();
    private final BaseAdapter adapter = new BaseAdapter() {
        @Override public int getCount() { return visible.size(); }
        @Override public Object getItem(int position) { return visible.get(position); }
        @Override public long getItemId(int position) { return position; }
        @Override public View getView(int position, View convert, ViewGroup parent) {
            LinearLayout row = convert instanceof LinearLayout ? (LinearLayout) convert : newRow();
            Entry entry = visible.get(position);
            ImageView icon = (ImageView) row.getChildAt(0);
            TextView name = (TextView) row.getChildAt(1);
            icon.setImageDrawable(icons.get(entry.pkg()));
            name.setText(entry.label());
            row.setOnClickListener(v -> Teaching.choose(AppPickerActivity.this, entry.pkg(), entry.label()));
            return row;
        }
    };

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        store = RuleStore.get(this);
        getWindow().setDecorFitsSystemWindows(false);
        var body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setOnApplyWindowInsetsListener((v, insets) -> {
            var safe = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            int side = Math.max(dp(18), (v.getWidth() - dp(520)) / 2);
            v.setPadding(side + safe.left, safe.top + dp(12), side + safe.right, safe.bottom);
            return insets;
        });
        search = new EditText(this);
        search.setId(R.id.picker_search);
        search.setHint(R.string.picker_hint);
        search.setSingleLine();
        search.setPadding(dp(14), 0, dp(14), 0);
        search.setMinHeight(dp(48));
        body.addView(search, new LinearLayout.LayoutParams(-1, dp(52)));
        loading = new ProgressBar(this);
        loading.setIndeterminate(true);
        var loadingParams = new LinearLayout.LayoutParams(-2, -2, 1);
        loadingParams.gravity = Gravity.CENTER;
        body.addView(loading, loadingParams);
        ListView list = new ListView(this);
        list.setId(R.id.picker_list);
        list.setAdapter(adapter);
        var listParams = new LinearLayout.LayoutParams(-1, 0, 1);
        listParams.topMargin = dp(10);
        body.addView(list, listParams);
        setContentView(body);
        var bars = getWindow().getInsetsController();
        if (bars != null) bars.setSystemBarsAppearance(
                WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
                WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { filter(); }
            @Override public void afterTextChanged(Editable s) {}
        });
        new Thread(this::load, "app-picker").start();
    }

    private LinearLayout newRow() {
        var row = new LinearLayout(this);
        row.setId(R.id.picker_row);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(9), 0, dp(9));
        row.setMinimumHeight(dp(56));
        row.setBackgroundResource(ripple());
        var icon = new ImageView(this);
        row.addView(icon, dp(38), dp(38));
        var name = text("", 16, INK, true);
        name.setPadding(dp(13), 0, 0, 0);
        row.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
        return row;
    }

    private void load() {
        PackageManager pm = getPackageManager();
        Intent intent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        record Found(String pkg, String label, android.content.pm.ResolveInfo info) {}
        List<Found> resolved = new ArrayList<>();
        for (var info : pm.queryIntentActivities(intent, 0)) {
            String pkg = info.activityInfo.packageName;
            if (!store.allowed(pkg)) continue;
            boolean duplicate = false;
            for (Found entry : resolved) if (entry.pkg().equals(pkg)) duplicate = true;
            if (!duplicate) resolved.add(new Found(pkg, String.valueOf(info.loadLabel(pm)), info));
        }
        Collator collator = Collator.getInstance(getResources().getConfiguration().getLocales().get(0));
        resolved.sort((a, b) -> collator.compare(a.label(), b.label()));
        List<Entry> found = new ArrayList<>();
        for (Found entry : resolved) found.add(new Entry(entry.pkg(), entry.label()));
        runOnUiThread(() -> {
            all.clear();
            all.addAll(found);
            filter();
            loading.setVisibility(View.GONE);
        });
        int batch = 0;
        for (Found entry : resolved) {
            android.graphics.drawable.Drawable icon = entry.info().loadIcon(pm);
            icons.put(entry.pkg(), icon);
            if (++batch % 12 == 0) runOnUiThread(adapter::notifyDataSetChanged);
        }
        runOnUiThread(adapter::notifyDataSetChanged);
    }

    private void filter() {
        visible.clear();
        String needle = String.valueOf(search.getText()).toLowerCase(Locale.ROOT);
        for (Entry entry : all) {
            if (needle.isEmpty() || entry.label().toLowerCase(Locale.ROOT).contains(needle)
                    || entry.pkg().toLowerCase(Locale.ROOT).contains(needle)) visible.add(entry);
        }
        adapter.notifyDataSetChanged();
    }

    @Override protected void onResume() {
        super.onResume();
        BrakeService.ownScreen(true);
    }

    @Override protected void onPause() {
        BrakeService.ownScreen(false);
        super.onPause();
    }

    private int ripple() {
        var value = new android.util.TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground, value, true);
        return value.resourceId;
    }

    private TextView text(String content, int size, int color, boolean bold) {
        var label = new TextView(this);
        label.setText(content);
        label.setTextSize(size);
        label.setTextColor(color);
        if (bold) label.setTypeface(Typeface.DEFAULT_BOLD);
        return label;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
