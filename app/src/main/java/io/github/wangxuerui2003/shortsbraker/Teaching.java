package io.github.wangxuerui2003.shortsbraker;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.view.inputmethod.InputMethodManager;

final class Teaching {
    private Teaching() {}

    static void choose(Activity activity, String pkg, String label) {
        AppRule existing = RuleStore.get(activity).rules().find(pkg);
        if (existing == null) {
            begin(activity, pkg, label, Lesson.Mode.REPLACE);
            return;
        }
        new AlertDialog.Builder(activity)
                .setTitle(AppRule.localized(existing.name(), language(activity)))
                .setMessage(R.string.add_replace_detail)
                .setPositiveButton(R.string.add_page, (d, w) -> begin(activity, pkg, label, Lesson.Mode.ADD))
                .setNeutralButton(R.string.replace_rule, (d, w) -> begin(activity, pkg, label, Lesson.Mode.REPLACE))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    static void begin(Activity activity, String pkg, String label, Lesson.Mode mode) {
        BrakeService service = BrakeService.live();
        if (service == null) {
            new AlertDialog.Builder(activity).setMessage(R.string.service_needed)
                    .setPositiveButton(R.string.open_settings,
                            (d, w) -> activity.startActivity(new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)))
                    .setNegativeButton(R.string.cancel, null).show();
            return;
        }
        String version = "";
        try {
            version = activity.getPackageManager().getPackageInfo(pkg, 0).versionName;
        } catch (PackageManager.NameNotFoundException ignored) {
        }
        service.startLesson(new Lesson(pkg, version, label, mode));
        var input = activity.getSystemService(InputMethodManager.class);
        if (input != null)
            input.hideSoftInputFromWindow(activity.getWindow().getDecorView().getWindowToken(), 0);
        Intent launch = activity.getPackageManager().getLaunchIntentForPackage(pkg);
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            activity.startActivity(launch);
        }
        if (activity instanceof AppPickerActivity) activity.finish();
    }

    static String language(Activity activity) {
        return activity.getResources().getConfiguration().getLocales().get(0).getLanguage();
    }
}
