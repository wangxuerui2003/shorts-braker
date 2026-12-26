package io.github.wangxuerui2003.shortsbraker;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import org.json.JSONException;
import org.json.JSONObject;

/** A status screen, deliberately without a quick bypass switch. */
public final class MainActivity extends Activity {
    static final String EXTRA_EXPORT_FAILED = "io.github.wangxuerui2003.shortsbraker.EXPORT_FAILED";
    private static final int CREATE_RULE = 31, OPEN_RULE = 32, EXPORT_LIMIT = 2 * 1024 * 1024;
    private static final String FAILED = "failed-lesson";
    private static final int INK = 0xff162f2b, MUTED = 0xff506661, GREEN = 0xff123f38;
    private static final int WHITE = 0xffffffff, LIME = 0xffbffa91;
    private TextView status, detail;
    private Button setup;
    private LinearLayout apps;
    private RuleStore store;
    private String pendingExport;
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
        store = RuleStore.get(this);
        getWindow().setDecorFitsSystemWindows(false);
        if (saved != null) pendingExport = saved.getString("pendingExport");
        buildScreen();
        var bars = getWindow().getInsetsController();
        if (bars != null) bars.setSystemBarsAppearance(
                WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
                WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
        handleExportFailure(getIntent());
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleExportFailure(intent);
    }

    private void handleExportFailure(Intent intent) {
        if (intent != null && intent.getBooleanExtra(EXTRA_EXPORT_FAILED, false) && store.failedLesson() != null) {
            intent.removeExtra(EXTRA_EXPORT_FAILED);
            exportJson(FAILED);
        }
    }

    private void buildScreen() {
        var scroll = new ScrollView(this);
        scroll.setScrollBarStyle(View.SCROLLBARS_OUTSIDE_OVERLAY);
        scroll.setOnApplyWindowInsetsListener((v, insets) -> {
            var safe = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            int side = Math.max(dp(22), (v.getWidth() - dp(510)) / 2);
            v.setPadding(side + safe.left, safe.top, side + safe.right, safe.bottom);
            return insets;
        });
        var body = column();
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
        setup.setBackground(rippleRound(LIME, 15));
        setup.setStateListAnimator(null);
        setup.setText(R.string.open_settings);
        setup.setTextColor(INK);
        setup.setTextSize(16);
        setup.setTypeface(Typeface.DEFAULT_BOLD);
        setup.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        add(hero, setup, 18);
        add(body, hero, 24);

        add(body, text(getString(R.string.coverage), 17, INK, true), 25);
        apps = column();
        apps.setBackground(round(WHITE, 20));
        apps.setPadding(dp(18), dp(4), dp(18), dp(4));
        add(body, apps, 12);

        Button teach = actionButton(getString(R.string.teach), true);
        teach.setId(R.id.main_teach);
        teach.setOnClickListener(v -> teachNew());
        add(body, teach, 14);
        Button importRule = actionButton(getString(R.string.import_rule), false);
        importRule.setId(R.id.main_import);
        importRule.setOnClickListener(v -> openImport());
        add(body, importRule, 10);
        add(body, text(getString(R.string.how), 14, MUTED, false), 12);
        add(body, text(getString(R.string.privacy), 17, INK, true), 25);
        add(body, text(getString(R.string.explanation), 14, MUTED, false), 8);
        add(body, text(getString(R.string.help), 14, MUTED, false), 12);
        setContentView(scroll);
        fillRules();
    }

    private void fillRules() {
        apps.removeAllViews();
        String language = language();
        for (var rule : store.rules().all()) {
            if (apps.getChildCount() > 0) {
                var line = new View(this);
                line.setBackgroundColor(0xffe5ece7);
                apps.addView(line, -1, dp(1));
            }
            var row = new LinearLayout(this);
            row.setId(R.id.rule_row);
            row.setPadding(0, dp(17), 0, dp(17));
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(dp(48));
            row.setBackgroundResource(ripple());
            var nameParams = new LinearLayout.LayoutParams(0, -2, 1);
            nameParams.setMarginEnd(dp(12));
            row.addView(text(AppRule.localized(rule.name(), language), 16, INK, true), nameParams);
            String side = store.rules().isCustom(rule.pkg()) ? getString(R.string.taught)
                    : AppRule.localized(rule.scope(), language);
            var scope = text(side, 14, MUTED, false);
            scope.setGravity(Gravity.END);
            scope.setMaxWidth(dp(170));
            row.addView(scope);
            row.setOnClickListener(v -> ruleDialog(rule));
            apps.addView(row);
        }
    }

    private void teachNew() {
        if (BrakeService.live() == null) {
            new AlertDialog.Builder(this).setMessage(R.string.service_needed)
                    .setPositiveButton(R.string.open_settings,
                            (d, w) -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)))
                    .setNegativeButton(R.string.cancel, null).show();
        } else startActivity(new Intent(this, AppPickerActivity.class));
    }

    private void ruleDialog(AppRule rule) {
        String language = language();
        String tested = rule.testedVersions().isEmpty() ? getString(R.string.no_versions)
                : String.join(", ", rule.testedVersions());
        String installed = getString(R.string.not_installed);
        boolean installedApp = true;
        try {
            installed = getPackageManager().getPackageInfo(rule.pkg(), 0).versionName;
        } catch (PackageManager.NameNotFoundException ignored) {
            installedApp = false;
        }
        boolean custom = store.rules().isCustom(rule.pkg());
        ArrayList<String> actions = new ArrayList<>();
        if (installedApp) actions.add(getString(R.string.teach_again));
        if (custom) actions.add(getString(R.string.export));
        if (custom) actions.add(store.rules().builtIn(rule.pkg()) == null
                ? getString(R.string.delete) : getString(R.string.restore_builtin));
        var content = column();
        content.setPadding(dp(22), dp(4), dp(22), dp(8));
        content.addView(text(getString(R.string.versions_detail, tested, installed), 15, MUTED, false));
        var dialog = new AlertDialog.Builder(this)
                .setTitle(AppRule.localized(rule.name(), language))
                .setView(content)
                .show();
        for (String action : actions) {
            var item = text(action, 16, INK, true);
            item.setPadding(0, dp(15), 0, dp(15));
            item.setMinimumHeight(dp(48));
            item.setGravity(Gravity.CENTER_VERTICAL);
            item.setBackgroundResource(ripple());
            item.setOnClickListener(v -> {
                dialog.dismiss();
                if (action.equals(getString(R.string.teach_again)))
                    Teaching.choose(this, rule.pkg(), AppRule.localized(rule.name(), language));
                else if (action.equals(getString(R.string.export))) exportRule(rule);
                else confirmDelete(rule);
            });
            content.addView(item);
        }
    }

    private void confirmDelete(AppRule rule) {
        String name = AppRule.localized(rule.name(), language());
        boolean restoring = store.rules().builtIn(rule.pkg()) != null;
        new AlertDialog.Builder(this)
                .setMessage(getString(restoring ? R.string.restore_builtin_confirm : R.string.delete_confirm, name))
                .setPositiveButton(restoring ? R.string.restore : R.string.delete, (d, w) -> {
                    store.delete(rule.pkg());
                    if (BrakeService.live() != null) BrakeService.live().reloadRules();
                    fillRules();
                })
                .setNegativeButton(R.string.cancel, null).show();
    }

    private void exportRule(AppRule rule) {
        pendingExport = rule.pkg();
        exportJson(rule.pkg());
    }

    private void exportJson(String name) {
        pendingExport = name;
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType("application/json")
                .putExtra(Intent.EXTRA_TITLE, name + ".json");
        startActivityForResult(intent, CREATE_RULE);
    }

    private void openImport() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType("*/*");
        startActivityForResult(intent, OPEN_RULE);
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        if (request == CREATE_RULE) copyExport(data.getData());
        else if (request == OPEN_RULE) readImport(data.getData());
    }

    private void copyExport(Uri target) {
        String name = pendingExport;
        if (name == null) return;
        try {
            JSONObject json;
            if (FAILED.equals(name)) json = ExportJson.write(null, store.failedLesson());
            else {
                AppRule rule = store.rules().find(name);
                if (rule == null) throw new IOException("Rule is gone");
                json = ExportJson.write(rule, store.evidence(name));
            }
            try (var output = getContentResolver().openOutputStream(target)) {
                if (output == null) throw new IOException("No output stream");
                output.write(json.toString(2).getBytes(StandardCharsets.UTF_8));
            }
            Toast.makeText(this, R.string.export_done, Toast.LENGTH_SHORT).show();
        } catch (IOException | RuntimeException | JSONException e) {
            Toast.makeText(this, R.string.rule_save_failed, Toast.LENGTH_LONG).show();
        }
    }

    private void readImport(Uri uri) {
        try (var input = getContentResolver().openInputStream(uri)) {
            if (input == null) throw new IOException("No input stream");
            byte[] bytes = input.readNBytes(EXPORT_LIMIT + 1);
            if (bytes.length > EXPORT_LIMIT) {
                new AlertDialog.Builder(this).setMessage(R.string.file_too_large)
                        .setPositiveButton(R.string.ok, null).show();
                return;
            }
            ExportJson.Export export = ExportJson.read(new String(bytes, StandardCharsets.UTF_8));
            confirmImport(export);
        } catch (RuleException e) {
            showImportError(e);
        } catch (IOException | RuntimeException e) {
            showImportError(new RuleException("file: file cannot be read"));
        }
    }

    private void confirmImport(ExportJson.Export export) {
        AppRule rule = export.rule();
        if (!store.allowed(rule.pkg())) {
            new AlertDialog.Builder(this).setMessage(R.string.app_not_allowed)
                    .setPositiveButton(R.string.ok, null).show();
            return;
        }
        String name = AppRule.localized(rule.name(), language());
        String message = getString(R.string.import_confirm, name, rule.pkg());
        if (store.rules().find(rule.pkg()) != null) message += "\n\n" + getString(R.string.import_replace);
        new AlertDialog.Builder(this).setTitle(R.string.import_rule).setMessage(message)
                .setPositiveButton(R.string.import_rule, (d, w) -> importNow(export))
                .setNegativeButton(R.string.cancel, null).show();
    }

    private void importNow(ExportJson.Export export) {
        try {
            store.save(export.rule(), export.evidence());
            if (BrakeService.live() != null) BrakeService.live().reloadRules();
            fillRules();
            Toast.makeText(this, R.string.import_done, Toast.LENGTH_SHORT).show();
        } catch (IOException | RuntimeException e) {
            Toast.makeText(this, R.string.rule_save_failed, Toast.LENGTH_LONG).show();
        }
    }

    private void showImportError(RuleException error) {
        new AlertDialog.Builder(this).setTitle(R.string.import_rule).setMessage(error.getMessage())
                .setPositiveButton(R.string.ok, null).show();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("pendingExport", pendingExport);
    }

    @Override protected void onResume() {
        super.onResume();
        BrakeService.ownScreen(true);
        monitor.run();
        fillRules();
    }

    @Override protected void onPause() {
        BrakeService.ownScreen(false);
        status.removeCallbacks(monitor);
        super.onPause();
    }

    private String language() {
        return getResources().getConfiguration().getLocales().get(0).getLanguage();
    }

    private int ripple() {
        var value = new android.util.TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground, value, true);
        return value.resourceId;
    }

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

    private Button actionButton(String label, boolean filled) {
        var button = new Button(this);
        button.setText(label);
        button.setTextSize(15);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setAllCaps(false);
        button.setMinHeight(dp(48));
        if (filled) {
            button.setTextColor(INK);
            button.setBackground(rippleRound(LIME, 15));
        } else {
            button.setTextColor(GREEN);
            button.setBackground(rippleRound(0xffe4eee7, 15));
        }
        button.setStateListAnimator(null);
        return button;
    }

    private RippleDrawable rippleRound(int color, int radius) {
        return new RippleDrawable(ColorStateList.valueOf(0x2e123f38), round(color, radius), round(0xffffffff, radius));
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
