package io.github.wangxuerui2003.shortsbraker;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

record AppRule(String pkg, Map<String, String> name, Map<String, String> scope,
               List<String> testedVersions, List<Player> players) {
    private static final Pattern PACKAGE = Pattern.compile("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+");

    AppRule {
        if (!validPackage(pkg))
            throw new IllegalArgumentException("Invalid package name");
        if (players == null || players.isEmpty() || players.size() > 16)
            throw new IllegalArgumentException("An app rule needs between 1 and 16 players");
        name = immutableMap(name);
        scope = immutableMap(scope);
        testedVersions = testedVersions == null ? List.of() : List.copyOf(testedVersions);
        players = Collections.unmodifiableList(new ArrayList<>(players));
    }

    static boolean validPackage(String pkg) {
        return pkg != null && PACKAGE.matcher(pkg).matches();
    }

    private static Map<String, String> immutableMap(Map<String, String> input) {
        if (input == null) return Map.of();
        return Collections.unmodifiableMap(new LinkedHashMap<>(input));
    }

    boolean accepts(String activity) {
        for (Player player : players) if (player.accepts(activity)) return true;
        return false;
    }

    Player opening(String activity) {
        for (Player player : players)
            if (player.openingActivity() != null && player.openingActivity().equals(activity)) return player;
        return null;
    }

    boolean lists(String activity) {
        for (Player player : players) if (player.activities().contains(activity)) return true;
        return false;
    }

    Player feed(String activity) {
        for (Player player : players) if (player.events() != null && player.accepts(activity)) return player;
        return null;
    }

    String fullId(String id) {
        return id.contains(":id/") ? id : pkg + ":id/" + id;
    }

    boolean usesStructure() {
        for (Player player : players) {
            if (Refs.reference(player.pager()) || Refs.reference(player.progress())) return true;
            for (String ref : player.required()) if (Refs.reference(ref)) return true;
            for (String ref : player.excluded()) if (Refs.reference(ref)) return true;
        }
        return false;
    }

    static String localized(Map<String, String> text, String language) {
        if (text == null || text.isEmpty()) return "";
        String value = text.get(language);
        if (value != null) return value;
        value = text.get("en");
        return value != null ? value : text.values().iterator().next();
    }
}
