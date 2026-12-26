package io.github.wangxuerui2003.shortsbraker;

import android.content.Intent;
import android.os.SystemClock;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Toast;
import java.io.IOException;

/** One on-device lesson, its card, captures and result state. */
final class LessonRunner {
    private final BrakeService service;
    private final WindowManager wm;
    private Lesson lesson;
    private LessonCard card;
    private Problem feedback;
    private boolean wrongApp;
    private String lastPackage, lastVersion, lastLabel;
    private Lesson.Mode lastMode = Lesson.Mode.REPLACE;
    private int ownScreens;

    LessonRunner(BrakeService service, WindowManager wm) {
        this.service = service;
        this.wm = wm;
    }

    boolean teaching() { return lesson != null; }
    Lesson lesson() { return lesson; }

    void ownScreens(int count) {
        ownScreens = Math.max(0, count);
        updateCardVisibility();
    }

    void start(Lesson next) {
        service.hide();
        service.resetSession();
        lesson = next;
        feedback = null;
        wrongApp = false;
        service.subscribe();
        updateCard();
    }

    void cancel() {
        lesson = null;
        feedback = null;
        wrongApp = false;
        removeCard();
        service.subscribe();
        service.refresh();
    }

    void shutdown() {
        lesson = null;
        removeCard();
    }

    void onEvent(AccessibilityEvent event) {
        if (lesson == null || event.getEventType() != AccessibilityEvent.TYPE_VIEW_SCROLLED
                || event.getScrollDeltaX() != 0 && event.getScrollDeltaY() == 0
                || !lesson.pkg().equals(String.valueOf(event.getPackageName()))) return;
        AccessibilityNodeInfo node = event.getSource();
        if (node == null) return;
        var screen = wm.getCurrentWindowMetrics().getBounds();
        Box sourceBounds = PlayerReader.bounds(node);
        boolean sourceFills = sourceBounds.fills(screen.width(), screen.height());
        AccessibilityNodeInfo candidate = node;
        String resource = candidate.getViewIdResourceName();
        Box bounds = sourceBounds;
        for (int i = 0; missingId(resource) && i < 4; i++) {
            AccessibilityNodeInfo parent = candidate.getParent();
            if (parent == null) break;
            Box parentBounds = PlayerReader.bounds(parent);
            if (Math.abs(parentBounds.left() - bounds.left()) > 4 || Math.abs(parentBounds.top() - bounds.top()) > 4
                    || Math.abs(parentBounds.right() - bounds.right()) > 4
                    || Math.abs(parentBounds.bottom() - bounds.bottom()) > 4) break;
            candidate = parent;
            resource = candidate.getViewIdResourceName();
            bounds = parentBounds;
        }
        String named = null;
        if (!missingId(resource) && bounds.fills(screen.width(), screen.height())) {
            String prefix = lesson.pkg() + ":id/";
            named = resource.startsWith(prefix) ? resource.substring(prefix.length()) : resource;
        }
        if (named != null) lesson.scrolled(named);
        if (sourceFills) {
            String ref = "class:" + String.valueOf(node.getClassName());
            if (Refs.valid(ref, Refs.Kind.CLASS)) lesson.scrolled(ref);
        }
    }

    private static boolean missingId(String resource) {
        if (resource == null || !resource.contains(":id/") || !RuleJson.validId(resource)) return true;
        return resource.startsWith("android:id/")
                || RuleLearner.generic(resource.substring(resource.indexOf(":id/") + 4));
    }

    private final LessonCard.Actions actions = new LessonCard.Actions() {
        @Override public void capture() { LessonRunner.this.capture(); }
        @Override public void skipOrFinish() {
            if (lesson == null) return;
            if (lesson.step() == Lesson.Step.COMMENTS) {
                lesson.skipComments();
                updateCard();
            } else finish();
        }
        @Override public void startOver() {
            if (lesson != null) start(new Lesson(lesson.pkg(), lesson.version(), lesson.label(), lesson.mode()));
        }
        @Override public void quit() { cancel(); }
        @Override public void tryAgain() {
            if (lastPackage != null) start(new Lesson(lastPackage, lastVersion, lastLabel, lastMode));
        }
        @Override public void exportFailure() {
            removeCard();
            Intent intent = new Intent(service, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    .putExtra(MainActivity.EXTRA_EXPORT_FAILED, true);
            service.startActivity(intent);
        }
        @Override public void closeResult() {
            removeCard();
            service.refresh();
        }
    };

    private void updateCard() {
        if (lesson == null) return;
        if (!addCard()) return;
        updateCardVisibility();
        card.showStep(lesson, feedback, wrongApp);
    }

    private boolean addCard() {
        if (card != null) return true;
        card = new LessonCard(service, wm, actions);
        try {
            wm.addView(card, card.params());
            return true;
        } catch (WindowManager.BadTokenException | WindowManager.InvalidDisplayException e) {
            card = null;
            return false;
        }
    }

    private void capture() {
        if (lesson == null) return;
        AccessibilityNodeInfo root = service.focusedApplicationRoot();
        if (root == null || !lesson.pkg().equals(String.valueOf(root.getPackageName()))) {
            wrongApp = true;
            updateCard();
            return;
        }
        wrongApp = false;
        Page.Kind kind = switch (lesson.step()) {
            case VIDEO, NEXT_VIDEO -> Page.Kind.VIDEO;
            case COMMENTS -> Page.Kind.COMMENTS;
            case OTHER, DONE -> Page.Kind.OTHER;
        };
        var bounds = wm.getCurrentWindowMetrics().getBounds();
        long started = SystemClock.uptimeMillis();
        Page page;
        service.setCacheEnabled(true);
        try {
            page = PlayerReader.record(root, kind, lesson.pkg(), bounds.width(), bounds.height());
        } finally {
            service.setCacheEnabled(false);
        }
        BrakeService.trace("recorded " + (SystemClock.uptimeMillis() - started) + " ms");
        Problem problem = lesson.accept(page);
        if (problem == null) {
            feedback = null;
            if (lesson.step() == Lesson.Step.DONE) {
                finish();
                return;
            }
        } else feedback = problem;
        updateCard();
    }

    private void finish() {
        if (lesson == null) return;
        Lesson finished = lesson;
        lastPackage = finished.pkg();
        lastVersion = finished.version();
        lastLabel = finished.label();
        lastMode = finished.mode();
        RuleLearner.Result result = finished.finish();
        if (result.player() != null) {
            try {
                AppRule current = service.rulebook().find(finished.pkg());
                RuleMerge.Merged merged = RuleMerge.merge(current, result.player(), finished.evidence(),
                        service.store().evidence(finished.pkg()), finished.label(), finished.mode());
                service.store().save(merged.rule(), merged.evidence());
                service.store().deleteFailedLesson();
                lesson = null;
                feedback = null;
                wrongApp = false;
                service.reloadRules();
                if (addCard()) card.showSuccess(finished.label(), result.player().progress() == null);
                BrakeService.trace("lesson learned");
                return;
            } catch (IOException | IllegalStateException e) {
                Toast.makeText(service, R.string.rule_save_failed, Toast.LENGTH_LONG).show();
                lesson = null;
                removeCard();
                service.subscribe();
                service.refresh();
                return;
            }
        }
        try {
            service.store().saveFailedLesson(finished.evidence());
        } catch (IOException | IllegalStateException e) {
            Toast.makeText(service, R.string.rule_save_failed, Toast.LENGTH_LONG).show();
        }
        lesson = null;
        feedback = null;
        wrongApp = false;
        service.subscribe();
        if (addCard()) card.showFailure(finished.label(), result.problem());
    }

    void shieldAttached() {
        if (card == null) return;
        if (card.succeeded()) removeCard();
        else if (card.failed()) {
            LessonCard old = card;
            try {
                wm.removeViewImmediate(old);
                wm.addView(old, old.params());
            } catch (IllegalArgumentException | IllegalStateException ignored) {
            }
        }
    }

    private void updateCardVisibility() {
        if (card == null) return;
        boolean hidden = ownScreens > 0;
        card.setVisibility(hidden ? android.view.View.INVISIBLE : android.view.View.VISIBLE);
        var params = card.params();
        int touchable = ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        int flags = hidden ? params.flags | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE : params.flags & touchable;
        if (flags != params.flags) {
            params.flags = flags;
            try {
                wm.updateViewLayout(card, params);
            } catch (IllegalArgumentException | IllegalStateException ignored) {
            }
        }
    }

    private void removeCard() {
        if (card == null) return;
        LessonCard old = card;
        card = null;
        try {
            wm.removeViewImmediate(old);
        } catch (IllegalArgumentException | IllegalStateException ignored) {
        }
    }
}
