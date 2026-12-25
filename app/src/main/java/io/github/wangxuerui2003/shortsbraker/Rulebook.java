package io.github.wangxuerui2003.shortsbraker;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class Rulebook {
    private final List<AppRule> all;
    private final Map<String, AppRule> effective = new LinkedHashMap<>();
    private final Map<String, AppRule> builtIn = new LinkedHashMap<>();
    private final Set<String> custom = new LinkedHashSet<>();

    Rulebook(List<AppRule> builtInRules, List<AppRule> userRules) {
        Map<String, AppRule> users = new LinkedHashMap<>();
        for (AppRule rule : userRules) users.put(rule.pkg(), rule);
        List<AppRule> ordered = new ArrayList<>();
        for (AppRule rule : builtInRules) {
            builtIn.put(rule.pkg(), rule);
            AppRule effectiveRule = users.getOrDefault(rule.pkg(), rule);
            effective.put(rule.pkg(), effectiveRule);
            ordered.add(effectiveRule);
        }
        List<AppRule> extra = new ArrayList<>();
        for (AppRule rule : userRules) {
            custom.add(rule.pkg());
            if (!builtIn.containsKey(rule.pkg())) {
                effective.put(rule.pkg(), rule);
                extra.add(rule);
            }
        }
        extra.sort((a, b) -> a.pkg().compareTo(b.pkg()));
        ordered.addAll(extra);
        all = Collections.unmodifiableList(ordered);
    }

    AppRule find(CharSequence pkg) {
        return pkg == null ? null : effective.get(pkg.toString());
    }

    List<AppRule> all() { return all; }

    Set<String> packages() { return Set.copyOf(effective.keySet()); }

    boolean isCustom(String pkg) { return custom.contains(pkg); }

    AppRule builtIn(String pkg) { return builtIn.get(pkg); }
}
