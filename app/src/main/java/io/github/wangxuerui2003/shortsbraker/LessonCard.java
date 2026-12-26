package io.github.wangxuerui2003.shortsbraker;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

@SuppressLint({"ClickableViewAccessibility", "ViewConstructor"}) // Created only by the service, never inflated.
final class LessonCard extends FrameLayout {
    interface Actions {
        void capture();
        void skipOrFinish();
        void startOver();
        void quit();
        void tryAgain();
        void exportFailure();
        void closeResult();
    }

    private enum Mode { STEP, SUCCESS, FAILURE }

    private static final int INK = 0xff162f2b, GREEN = 0xff123f38, WHITE = 0xffffffff;
    private static final int LIME = 0xffbffa91, NOTE = 0xffffc56f, SOFT = 0xffd8eae5;
    private final WindowManager wm;
    private final WindowManager.LayoutParams params;
    private final Actions actions;
    private final TextView step, text, note;
    private final Button primary, secondary, close;
    private Mode mode = Mode.STEP;
    private Lesson lesson;
    private float dragStart;
    private int startY;

    LessonCard(Context context, WindowManager wm, Actions actions) {
        super(context);
        this.wm = wm;
        this.actions = actions;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        setBackground(round(GREEN, 20));
        int pad = dp(18);
        setPadding(pad, dp(14), pad, pad);
        params = new WindowManager.LayoutParams(-2, -2, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                android.graphics.PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        params.y = topInset() + dp(8);
        params.windowAnimations = 0;
        params.setTitle("ShortsBraker");

        var body = new LinearLayout(context);
        body.setOrientation(LinearLayout.VERTICAL);
        var handle = new View(context);
        handle.setBackground(round(0x66d8eae5, 2));
        var handleParams = new LinearLayout.LayoutParams(dp(36), dp(4));
        handleParams.gravity = Gravity.CENTER_HORIZONTAL;
        body.addView(handle, handleParams);
        var top = new LinearLayout(context);
        top.setGravity(Gravity.CENTER_VERTICAL);
        step = label("", 13, LIME, true);
        step.setId(R.id.lesson_step);
        top.addView(step, new LinearLayout.LayoutParams(0, -2, 1));
        close = new Button(context);
        close.setId(R.id.lesson_close);
        close.setText("×");
        close.setContentDescription(getContext().getString(R.string.lesson_quit));
        close.setTextSize(20);
        close.setTextColor(SOFT);
        close.setBackgroundColor(0);
        close.setMinimumWidth(dp(44));
        close.setMinWidth(dp(44));
        close.setMinimumHeight(dp(44));
        close.setMinHeight(dp(44));
        close.setOnClickListener(v -> {
            if (mode == Mode.STEP) actions.quit();
            else actions.closeResult();
        });
        top.addView(close, -2, dp(44));
        body.addView(top);
        text = label("", 16, WHITE, true);
        text.setId(R.id.lesson_text);
        add(body, text, 8);
        note = label("", 14, NOTE, false);
        note.setId(R.id.lesson_note);
        add(body, note, 7);
        primary = button(true);
        primary.setId(R.id.lesson_primary);
        add(body, primary, 14);
        secondary = button(false);
        secondary.setId(R.id.lesson_secondary);
        add(body, secondary, 4);
        addView(body);

        setOnTouchListener((v, event) -> {
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                dragStart = event.getRawY();
                startY = params.y;
                return true;
            }
            if (event.getAction() == MotionEvent.ACTION_MOVE && Math.abs(event.getRawY() - dragStart) > dp(5)) {
                int maxY = Math.max(0, getResources().getDisplayMetrics().heightPixels - getHeight());
                params.y = Math.min(maxY, Math.max(0, startY + Math.round(event.getRawY() - dragStart)));
                try {
                    wm.updateViewLayout(this, params);
                } catch (IllegalArgumentException | IllegalStateException ignored) {
                }
                return true;
            }
            return false;
        });
    }

    WindowManager.LayoutParams params() { return params; }

    void showStep(Lesson lesson, Problem feedback, boolean wrongApp) {
        this.lesson = lesson;
        mode = Mode.STEP;
        step.setText(stepNumber(lesson));
        int instruction = switch (lesson.step()) {
            case VIDEO -> R.string.lesson_video;
            case NEXT_VIDEO -> R.string.lesson_next;
            case COMMENTS -> R.string.lesson_comments;
            case OTHER -> lesson.otherPages() == 0 ? R.string.lesson_other : R.string.lesson_other_more;
            case DONE -> R.string.lesson_finish;
        };
        text.setText(getContext().getString(instruction, lesson.label()));
        if (wrongApp) note.setText(getContext().getString(R.string.lesson_wrong_app, lesson.label()));
        else if (feedback != null) note.setText(problemText(feedback, lesson.label()));
        else note.setText("");
        note.setVisibility(note.getText().length() == 0 ? GONE : VISIBLE);
        primary.setText(lesson.step() == Lesson.Step.OTHER && lesson.otherPages() > 0
                ? R.string.lesson_more : R.string.lesson_capture);
        primary.setOnClickListener(v -> actions.capture());
        if (lesson.step() == Lesson.Step.NEXT_VIDEO && feedback == Problem.VIDEOS_DIFFER) {
            secondary.setText(R.string.start_over);
            secondary.setVisibility(VISIBLE);
            secondary.setOnClickListener(v -> actions.startOver());
        } else if (lesson.step() == Lesson.Step.COMMENTS) {
            secondary.setText(R.string.lesson_skip);
            secondary.setVisibility(VISIBLE);
            secondary.setOnClickListener(v -> actions.skipOrFinish());
        } else if (lesson.step() == Lesson.Step.OTHER && lesson.otherPages() > 0) {
            secondary.setText(R.string.lesson_finish);
            secondary.setVisibility(VISIBLE);
            secondary.setOnClickListener(v -> actions.skipOrFinish());
        } else secondary.setVisibility(GONE);
    }

    void showSuccess(String label, boolean noProgress) {
        mode = Mode.SUCCESS;
        close.setContentDescription(getContext().getString(R.string.close));
        step.setText("");
        text.setText(getContext().getString(R.string.lesson_done, label));
        if (noProgress) {
            note.setText(R.string.lesson_no_progress);
            note.setVisibility(VISIBLE);
        } else note.setVisibility(GONE);
        primary.setText(R.string.close);
        primary.setOnClickListener(v -> actions.closeResult());
        secondary.setVisibility(GONE);
    }

    void showFailure(String label, Problem problem) {
        mode = Mode.FAILURE;
        close.setContentDescription(getContext().getString(R.string.close));
        step.setText("");
        text.setText(problemText(problem, label));
        note.setVisibility(GONE);
        primary.setText(R.string.try_again);
        primary.setOnClickListener(v -> actions.tryAgain());
        secondary.setText(R.string.export_seen);
        secondary.setVisibility(VISIBLE);
        secondary.setOnClickListener(v -> actions.exportFailure());
    }

    private String stepNumber(Lesson lesson) {
        int index = switch (lesson.step()) {
            case VIDEO -> 1;
            case NEXT_VIDEO -> 2;
            case COMMENTS -> 3;
            case OTHER, DONE -> 4;
        };
        return index + " / 4";
    }

    private String problemText(Problem problem, String label) {
        int id = switch (problem) {
            case NO_STRUCTURE -> R.string.problem_no_structure;
            case NO_SWIPE -> R.string.problem_no_swipe;
            case VIDEOS_DIFFER -> R.string.problem_videos_differ;
            case COMMENTS_LOOK_LIKE_VIDEO -> R.string.problem_comments;
            case OTHER_LOOKS_LIKE_VIDEO -> R.string.problem_other;
        };
        return getContext().getString(id, label);
    }

    boolean succeeded() { return mode == Mode.SUCCESS; }
    boolean failed() { return mode == Mode.FAILURE; }

    private int topInset() {
        return wm.getCurrentWindowMetrics().getWindowInsets()
                .getInsets(WindowInsets.Type.statusBars() | WindowInsets.Type.displayCutout()).top;
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int max = Math.min(dp(420), getResources().getDisplayMetrics().widthPixels - dp(32));
        super.onMeasure(MeasureSpec.makeMeasureSpec(max, MeasureSpec.EXACTLY), heightSpec);
    }

    private void add(LinearLayout parent, View child, int top) {
        var params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(top);
        parent.addView(child, params);
    }

    private Button button(boolean filled) {
        var button = new Button(getContext());
        button.setTextSize(15);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setAllCaps(false);
        button.setMinHeight(dp(46));
        button.setMinimumHeight(dp(46));
        if (filled) {
            button.setTextColor(INK);
            button.setBackground(round(LIME, 15));
        } else {
            button.setTextColor(LIME);
            button.setBackgroundColor(0);
        }
        return button;
    }

    private TextView label(String content, int size, int color, boolean bold) {
        var label = new TextView(getContext());
        label.setText(content);
        label.setTextSize(size);
        label.setTextColor(color);
        label.setLineSpacing(0, 1.15f);
        if (bold) label.setTypeface(Typeface.DEFAULT_BOLD);
        return label;
    }

    private GradientDrawable round(int color, int radius) {
        var bg = new GradientDrawable();
        bg.setCornerRadius(dp(radius));
        bg.setColor(color);
        return bg;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
