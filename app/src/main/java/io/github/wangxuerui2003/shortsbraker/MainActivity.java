package io.github.wangxuerui2003.shortsbraker;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** A status screen, deliberately without a quick bypass switch. */
public final class MainActivity extends Activity {
    private static final int INK = 0xff162f2b, MUTED = 0xff506661, GREEN = 0xff123f38;
    private static final int WHITE = 0xffffffff, LIME = 0xffbffa91;
    private TextView status, detail;
    private Button setup;
    private final Runnable monitor = new Runnable() {
        @Override public void run() {
            boolean live = BrakeService.live() != null;
            status.setText(live ? R.string.on : R.string.off);
            detail.setText(live ? R.string.live_detail : R.string.setup_detail);
            setup.setVisibility(live ? View.GONE : View.VISIBLE);
            status.postDelayed(this, 1000);
        }
    };

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().setDecorFitsSystemWindows(false);
        var scroll = new ScrollView(this);
        scroll.setOnApplyWindowInsetsListener((v, insets) -> {
            var safe = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            int side = Math.max(dp(22), (v.getWidth() - dp(510)) / 2);
            v.setPadding(side + safe.left, safe.top, side + safe.right, safe.bottom);
            return insets;
        });
        LinearLayout body = column();
        body.setPadding(0, dp(28), 0, dp(30));
        scroll.addView(body);
        var heading = new LinearLayout(this);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        var icon = new ImageView(this);
        icon.setImageResource(R.mipmap.ic_launcher);
        heading.addView(icon, dp(45), dp(45));
        var title = text(getString(R.string.app_name), 23, INK, true);
        title.setPadding(dp(11), 0, 0, 0);
        heading.addView(title);
        body.addView(heading);

        var hero = column();
        hero.setPadding(dp(22), dp(22), dp(22), dp(22));
        hero.setBackground(round(GREEN, 24));
        status = text("", 15, LIME, true);
        hero.addView(status);
        add(hero, text(getString(R.string.headline), 25, WHITE, true), 14);
        detail = text("", 15, 0xffd8eae5, false);
        add(hero, detail, 8);
        setup = new Button(this);
        setup.setBackground(round(LIME, 15));
        setup.setText(R.string.open_settings);
        setup.setTextColor(INK);
        setup.setTextSize(16);
        setup.setTypeface(Typeface.DEFAULT_BOLD);
        setup.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        add(hero, setup, 18);
        add(body, hero, 24);

        add(body, text(getString(R.string.coverage), 17, INK, true), 25);
        var apps = column();
        apps.setBackground(round(WHITE, 20));
        apps.setPadding(dp(18), dp(4), dp(18), dp(4));
        String language = getResources().getConfiguration().getLocales().get(0).getLanguage();
        for (var rule : RuleStore.get(this).rules().all()) {
            if (apps.getChildCount() > 0) {
                var line = new View(this);
                line.setBackgroundColor(0xffe5ece7);
                apps.addView(line, -1, dp(1));
            }
            var row = new LinearLayout(this);
            row.setPadding(0, dp(17), 0, dp(17));
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.addView(text(AppRule.localized(rule.name(), language), 16, INK, true), new LinearLayout.LayoutParams(0, -2, 1));
            var scope = text(AppRule.localized(rule.scope(), language), 14, MUTED, false);
            scope.setMaxWidth(dp(170));
            row.addView(scope);
            apps.addView(row);
        }
        add(body, apps, 12);
        add(body, text(getString(R.string.how), 14, MUTED, false), 12);
        add(body, text(getString(R.string.privacy), 17, INK, true), 25);
        add(body, text(getString(R.string.explanation), 14, MUTED, false), 8);
        add(body, text(getString(R.string.help), 14, MUTED, false), 12);
        setContentView(scroll);
    }

    @Override protected void onResume() { super.onResume(); monitor.run(); }
    @Override protected void onPause() { status.removeCallbacks(monitor); super.onPause(); }

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    private LinearLayout column() {
        var column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        return column;
    }

    private GradientDrawable round(int color, int radius) {
        var bg = new GradientDrawable();
        bg.setCornerRadius(dp(radius));
        bg.setColor(color);
        return bg;
    }

    private void add(LinearLayout parent, View child, int top) {
        var params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(top);
        parent.addView(child, params);
    }

    private TextView text(String content, int size, int color, boolean bold) {
        var label = new TextView(this);
        label.setTextSize(size);
        label.setTextColor(color);
        label.setText(content);
        label.setLineSpacing(0, 1.16f);
        if (bold) label.setTypeface(Typeface.DEFAULT_BOLD);
        return label;
    }
}
