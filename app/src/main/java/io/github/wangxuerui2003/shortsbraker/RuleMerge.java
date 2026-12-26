package io.github.wangxuerui2003.shortsbraker;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class RuleMerge {
    record Merged(AppRule rule, Evidence evidence) {}

    private RuleMerge() {}

    static Merged merge(AppRule current, Player player, Evidence evidence,
            Evidence storedEvidence, String appLabel, Lesson.Mode mode) {
        if (mode == Lesson.Mode.ADD && current != null) {
            List<Player> players = new ArrayList<>();
            players.add(player);
            for (Player old : current.players()) if (players.size() < 16) players.add(old);
            List<String> versions = new ArrayList<>(current.testedVersions());
            if (!evidence.version().isEmpty() && !versions.contains(evidence.version()))
                versions.add(evidence.version());
            return new Merged(new AppRule(current.pkg(), current.name(), current.scope(), versions, players),
                    mergeEvidence(evidence, storedEvidence));
        }
        Map<String, String> name = current == null ? Map.of("en", appLabel) : current.name();
        Map<String, String> scope = current == null ? Map.of() : current.scope();
        List<String> versions = evidence.version().isEmpty() ? List.of() : List.of(evidence.version());
        return new Merged(new AppRule(evidence.pkg(), name, scope, versions, List.of(player)), evidence);
    }

    private static Evidence mergeEvidence(Evidence fresh, Evidence stored) {
        if (stored == null) return fresh;
        Set<String> scrolled = new LinkedHashSet<>(stored.scrolled());
        scrolled.addAll(fresh.scrolled());
        List<Page> pages = new ArrayList<>(stored.pages());
        pages.addAll(fresh.pages());
        if (pages.size() > 24) pages = new ArrayList<>(pages.subList(pages.size() - 24, pages.size()));
        return new Evidence(fresh.pkg(), fresh.version(), scrolled, pages);
    }
}
