package io.github.wangxuerui2003.shortsbraker;

import android.annotation.SuppressLint;
import android.content.Context;
import android.util.AtomicFile;
import android.util.Log;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.json.JSONException;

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
                    user.add(RuleJson.parse(new String(java.nio.file.Files.readAllBytes(file.toPath()),
                            StandardCharsets.UTF_8)));
                } catch (IOException | RuleException | SecurityException e) {
                    Log.d("ShortsBraker", "skipping broken user rule " + file.getName(), e);
                }
            }
        }
        return new Rulebook(builtIn, user);
    }

    void save(AppRule rule) throws IOException {
        File dir = new File(context.getFilesDir(), "rules");
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Cannot create rules directory");
        AtomicFile file = new AtomicFile(new File(dir, rule.pkg() + ".json"));
        var output = file.startWrite();
        try {
            output.write(RuleJson.write(rule).toString(2).getBytes(StandardCharsets.UTF_8));
            file.finishWrite(output);
        } catch (JSONException e) {
            file.failWrite(output);
            throw new IllegalStateException("Cannot write a valid rule", e);
        } catch (IOException | RuntimeException e) {
            file.failWrite(output);
            throw e;
        }
        rules = null;
    }

    void delete(String pkg) {
        new File(new File(context.getFilesDir(), "rules"), pkg + ".json").delete();
        rules = null;
    }
}
