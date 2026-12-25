package io.github.wangxuerui2003.shortsbraker;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

final class RuleAssets {
    private static final Path DIR = Path.of("src/main/assets/rules");

    private RuleAssets() {}

    static List<Path> files() throws IOException {
        try (var stream = Files.list(DIR)) {
            return stream.filter(path -> path.getFileName().toString().endsWith(".json"))
                    .sorted(Comparator.comparing(path -> path.getFileName().toString())).toList();
        }
    }

    static List<AppRule> all() throws IOException, RuleException {
        List<AppRule> rules = new ArrayList<>();
        for (Path file : files()) rules.add(RuleJson.parse(new String(Files.readAllBytes(file), java.nio.charset.StandardCharsets.UTF_8)));
        return rules;
    }

    static AppRule rule(String pkg) throws IOException, RuleException {
        for (AppRule rule : all()) if (rule.pkg().equals(pkg)) return rule;
        throw new AssertionError("missing bundled rule " + pkg);
    }
}
