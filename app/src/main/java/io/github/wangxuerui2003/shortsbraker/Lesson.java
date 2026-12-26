package io.github.wangxuerui2003.shortsbraker;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

final class Lesson {
    enum Step { VIDEO, NEXT_VIDEO, COMMENTS, OTHER, DONE }
    enum Mode { ADD, REPLACE }

    private final String pkg;
    private final String version;
    private final String label;
    private final Mode mode;
    private final Set<String> scrolled = new LinkedHashSet<>();
    private final List<Page> pages = new ArrayList<>();
    private Step step = Step.VIDEO;
    private int otherPages;

    Lesson(String pkg, String version, String label, Mode mode) {
        if (pkg == null || pkg.isBlank()) throw new IllegalArgumentException("A lesson needs a package");
        this.pkg = pkg;
        this.version = version == null ? "" : version;
        this.label = label == null || label.isBlank() ? pkg : label;
        this.mode = mode == null ? Mode.REPLACE : mode;
    }

    String pkg() { return pkg; }
    String version() { return version; }
    String label() { return label; }
    Mode mode() { return mode; }
    Step step() { return step; }
    int otherPages() { return otherPages; }

    Problem accept(Page page) {
        if (step == Step.DONE) throw new IllegalStateException("Lesson is already finished");
        if (step == Step.VIDEO || step == Step.NEXT_VIDEO) {
            Problem structure = RuleLearner.structureProblem(page);
            if (structure != null) return structure;
            if (step == Step.NEXT_VIDEO) {
                Evidence pair = new Evidence(pkg, version, scrolled, List.of(pages.get(0), page));
                RuleLearner.Result result = RuleLearner.learn(pair);
                if (result.problem() == Problem.VIDEOS_DIFFER || result.problem() == Problem.NO_SWIPE)
                    return result.problem();
            }
        }
        pages.add(page);
        if (step == Step.VIDEO) step = Step.NEXT_VIDEO;
        else if (step == Step.NEXT_VIDEO) step = Step.COMMENTS;
        else if (step == Step.COMMENTS) step = Step.OTHER;
        else if (step == Step.OTHER && ++otherPages == 3) step = Step.DONE;
        return null;
    }

    void skipComments() {
        if (step == Step.COMMENTS) step = Step.OTHER;
    }

    void scrolled(String id) {
        if (step == Step.NEXT_VIDEO && id != null && !id.isBlank()) scrolled.add(id);
    }

    Evidence evidence() {
        return new Evidence(pkg, version, scrolled, pages);
    }

    RuleLearner.Result finish() {
        if (step != Step.DONE && (step != Step.OTHER || otherPages == 0))
            throw new IllegalStateException("Lesson needs one normal page before it can finish");
        step = Step.DONE;
        return RuleLearner.learn(evidence());
    }
}
