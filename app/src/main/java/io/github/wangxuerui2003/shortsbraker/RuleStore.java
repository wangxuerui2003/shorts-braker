package io.github.wangxuerui2003.shortsbraker;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.provider.Settings;
import android.util.AtomicFile;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.json.JSONException;
import org.json.JSONObject;

/** Shared on the main thread by the activity and service in one process. */
@SuppressLint("StaticFieldLeak")
final class RuleStore {
    private static RuleStore shared;
    private final Context context;
    private Rulebook rules;

    static RuleStore get(Context context) {
        if (shared == null) shared = new RuleStore(context.getApplicationContext());
        return shared;
    }

    private RuleStore(Context context) { this.context = context; }

    Rulebook rules() {
        if (rules == null) rules = load();
        return rules;
    }

    Rulebook reload() {
        rules = null;
        return rules();
    }

    private Rulebook load() {
        List<AppRule> builtIn = new ArrayList<>();
        try {
            String[] names = context.getAssets().list("rules");
            if (names == null) names = new String[0];
            Arrays.sort(names);
            for (String name : names) {
                if (!name.endsWith(".json")) continue;
                try (var input = context.getAssets().open("rules/" + name)) {
                    builtIn.add(RuleJson.parse(new String(input.readAllBytes(), StandardCharsets.UTF_8)));
                } catch (IOException | RuleException e) {
                    throw new IllegalStateException("Broken built-in rule " + name, e);
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("Cannot list built-in rules", e);
        }
        List<AppRule> user = new ArrayList<>();
        File dir = new File(context.getFilesDir(), "rules");
        File[] files = dir.listFiles((file, name) -> name.endsWith(".json"));
        if (files != null) {
            Arrays.sort(files);
            for (File file : files) {
                try {
                    user.add(RuleJson.parse(new String(new AtomicFile(file).readFully(), StandardCharsets.UTF_8)));
                } catch (IOException | RuleException | SecurityException e) {
                    BrakeService.trace("skipping broken user rule " + file.getName());
                }
            }
        }
        return new Rulebook(builtIn, user);
    }

    void save(AppRule rule, Evidence evidence) throws IOException {
        if (evidence != null && !rule.pkg().equals(evidence.pkg()))
            throw new IllegalArgumentException("Evidence package differs from the rule package");
        try {
            RuleJson.read(RuleJson.write(rule));
        } catch (RuleException e) {
            throw new IllegalStateException("Cannot write a loadable rule", e);
        }
        File dir = new File(context.getFilesDir(), "rules");
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Cannot create rules directory");
        write(new File(dir, rule.pkg() + ".json"), RuleJson.write(rule));
        if (evidence == null) deleteEvidence(rule.pkg());
        else writeEvidence(evidence);
        rules = null;
    }

    void delete(String pkg) {
        new AtomicFile(file("rules", pkg)).delete();
        deleteEvidence(pkg);
        rules = null;
    }

    private void writeEvidence(Evidence evidence) throws IOException {
        File dir = new File(context.getFilesDir(), "evidence");
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Cannot create evidence directory");
        try {
            write(new File(dir, evidence.pkg() + ".json"), ExportJson.writeEvidence(evidence));
        } catch (JSONException e) {
            throw new IllegalStateException("Cannot write valid evidence", e);
        }
    }

    Evidence evidence(String pkg) {
        try {
            JSONObject object = new JSONObject(new String(new AtomicFile(file("evidence", pkg)).readFully(),
                    StandardCharsets.UTF_8));
            return ExportJson.readEvidence(object);
        } catch (IOException | RuleException | JSONException | SecurityException e) {
            return null;
        }
    }

    private void deleteEvidence(String pkg) {
        new AtomicFile(file("evidence", pkg)).delete();
    }

    void saveFailedLesson(Evidence evidence) throws IOException {
        write(new File(context.getFilesDir(), "failed-lesson.json"), ExportJson.write(null, evidence));
    }

    Evidence failedLesson() {
        try {
            JSONObject object = new JSONObject(new String(
                    new AtomicFile(new File(context.getFilesDir(), "failed-lesson.json")).readFully(),
                    StandardCharsets.UTF_8));
            return ExportJson.readEvidence(object.getJSONObject("evidence"));
        } catch (IOException | RuleException | JSONException | SecurityException e) {
            return null;
        }
    }

    void deleteFailedLesson() {
        new AtomicFile(new File(context.getFilesDir(), "failed-lesson.json")).delete();
    }

    boolean allowed(String pkg) {
        if (pkg == null || pkg.equals(context.getPackageName()) || pkg.equals("android")
                || pkg.equals("com.android.systemui") || pkg.equals("com.android.settings")) return false;
        PackageManager pm = context.getPackageManager();
        for (Intent intent : new Intent[] {
                new Intent(Settings.ACTION_SETTINGS),
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)}) {
            var resolved = intent.resolveActivity(pm);
            if (resolved != null && pkg.equals(resolved.getPackageName())) return false;
        }
        return true;
    }

    private File file(String folder, String pkg) {
        return new File(new File(context.getFilesDir(), folder), pkg + ".json");
    }

    private void write(File target, JSONObject json) throws IOException {
        AtomicFile file = new AtomicFile(target);
        var output = file.startWrite();
        try {
            output.write(json.toString(2).getBytes(StandardCharsets.UTF_8));
            file.finishWrite(output);
        } catch (JSONException e) {
            file.failWrite(output);
            throw new IllegalStateException("Cannot write valid JSON", e);
        } catch (IOException | RuntimeException e) {
            file.failWrite(output);
            throw e;
        }
    }
}
