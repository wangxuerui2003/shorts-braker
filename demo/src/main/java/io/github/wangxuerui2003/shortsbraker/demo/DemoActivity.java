package io.github.wangxuerui2003.shortsbraker.demo;

import android.app.Activity;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.ViewPager2;

public final class DemoActivity extends Activity {
    private FrameLayout feed, comments;
    private ViewPager2 pager;
    private ScrollView home, commentList;
    private final java.util.Map<Integer, TextView> pauseIcons = new java.util.HashMap<>();

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        if (getIntent().hasExtra("nameless")) DemoState.nameless.set(getIntent().getBooleanExtra("nameless", false));
        FrameLayout root = new FrameLayout(this);
        home = home();
        root.addView(home, -1, -1);
        feed = feed();
        feed.setVisibility(View.GONE);
        root.addView(feed, -1, -1);
        setContentView(root);
        systemBars(false);
        getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                OnBackInvokedDispatcher.PRIORITY_DEFAULT, backCallback);
    }

    private ScrollView home() {
        ScrollView scroll = new ScrollView(this);
        identify(scroll, R.id.home_list, "demo home list");
        scroll.setBackgroundColor(0xfff4f1e9);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(18), dp(26), dp(18), dp(30));
        scroll.addView(body);
        TextView title = text("Demo Feed", 28, 0xff17251f, true);
        body.addView(title);
        Button open = new Button(this);
        identify(open, R.id.open_feed, "demo open feed");
        open.setText("Open vertical feed");
        open.setOnClickListener(v -> openFeed());
        LinearLayout.LayoutParams openParams = new LinearLayout.LayoutParams(-1, dp(52));
        openParams.topMargin = dp(18);
        body.addView(open, openParams);
        for (int i = 1; i <= 40; i++) {
            TextView item = text("Home story " + i, 18, 0xff25362f, false);
            item.setPadding(0, dp(20), 0, dp(20));
            body.addView(item);
        }
        scroll.setOnScrollChangeListener((v, x, y, oldX, oldY) -> DemoState.homeScroll.set(y));
        scroll.setOnApplyWindowInsetsListener((v, insets) -> {
            var safe = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            v.setPadding(safe.left, safe.top, safe.right, safe.bottom);
            return insets;
        });
        return scroll;
    }

    private FrameLayout feed() {
        FrameLayout container = new FrameLayout(this);
        container.setBackgroundColor(Color.BLACK);
        pager = new ViewPager2(this);
        identify(pager, R.id.feed_pager, "demo feed pager");
        pager.setOrientation(ViewPager2.ORIENTATION_VERTICAL);
        pager.setAdapter(new FeedAdapter());
        pager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override public void onPageSelected(int position) {
                DemoState.page.set(position);
                setPaused(false);
            }
        });
        container.addView(pager, -1, -1);
        comments = comments();
        comments.setVisibility(View.GONE);
        container.addView(comments, -1, -1);
        return container;
    }

    private FrameLayout comments() {
        FrameLayout dim = new FrameLayout(this);
        dim.setBackgroundColor(0x55000000);
        LinearLayout sheet = new LinearLayout(this);
        identify(sheet, R.id.comment_panel, "demo comment panel");
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackgroundColor(0xff202826);
        sheet.setPadding(dp(16), dp(10), dp(16), dp(10));
        FrameLayout.LayoutParams place = new FrameLayout.LayoutParams(-1, dp(430), Gravity.BOTTOM);
        dim.addView(sheet, place);
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = text("Comments", 20, Color.WHITE, true);
        top.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        Button close = new Button(this);
        identify(close, R.id.close_comments, "demo close comments");
        close.setText("Close");
        close.setOnClickListener(v -> closeComments());
        top.addView(close, -2, dp(46));
        sheet.addView(top);
        commentList = new ScrollView(this);
        identify(commentList, R.id.comment_list, "demo comment list");
        LinearLayout rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        for (int i = 1; i <= 35; i++) {
            TextView row = text("Comment " + i, 17, 0xffe8eeee, false);
            row.setPadding(0, dp(18), 0, dp(18));
            rows.addView(row);
        }
        commentList.addView(rows);
        commentList.setOnScrollChangeListener((v, x, y, oldX, oldY) -> DemoState.commentScroll.set(y));
        sheet.addView(commentList, new LinearLayout.LayoutParams(-1, 0, 1));
        return dim;
    }

    private void openFeed() {
        pager.setCurrentItem(0, false);
        home.setVisibility(View.INVISIBLE);
        feed.setVisibility(View.VISIBLE);
        DemoState.feedOpen.set(true);
        systemBars(true);
    }

    private void closeFeed() {
        feed.setVisibility(View.INVISIBLE);
        home.setVisibility(View.VISIBLE);
        DemoState.feedOpen.set(false);
        systemBars(false);
    }

    private void systemBars(boolean darkContent) {
        var bars = getWindow().getInsetsController();
        if (bars == null) return;
        int light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
        bars.setSystemBarsAppearance(darkContent ? 0 : light, light);
    }

    private void openComments() {
        comments.setVisibility(View.VISIBLE);
        DemoState.commentsOpen.set(true);
    }

    private void closeComments() {
        comments.setVisibility(View.GONE);
        DemoState.commentsOpen.set(false);
    }

    private void setPaused(boolean paused) {
        DemoState.paused.set(paused);
        for (TextView icon : pauseIcons.values()) icon.setVisibility(paused ? View.VISIBLE : View.GONE);
    }

    private final OnBackInvokedCallback backCallback = () -> {
        if (DemoState.commentsOpen.get()) closeComments();
        else if (DemoState.feedOpen.get()) closeFeed();
        else finish();
    };

    @Override protected void onDestroy() {
        getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(backCallback);
        super.onDestroy();
    }

    private void identify(View view, int id, String description) {
        if (!DemoState.nameless.get()) view.setId(id);
        view.setContentDescription(description);
    }

    private TextView text(String content, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(content);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.DEFAULT_BOLD);
        return view;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private final class FeedAdapter extends RecyclerView.Adapter<FeedAdapter.Holder> {
        @NonNull @Override public Holder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            FrameLayout page = new FrameLayout(parent.getContext());
            page.setLayoutParams(new ViewGroup.LayoutParams(-1, -1));
            return new Holder(page);
        }

        @Override public void onBindViewHolder(@NonNull Holder holder, int position) {
            FrameLayout page = (FrameLayout) holder.itemView;
            page.removeAllViews();
            page.setBackgroundColor(position % 2 == 0 ? 0xff101820 : 0xff181018);
            FrameLayout surface = new FrameLayout(page.getContext());
            identify(surface, R.id.video_surface, "demo video surface");
            surface.setOnClickListener(v -> setPaused(!DemoState.paused.get()));
            page.addView(surface, -1, -1);
            TextView title = text("Vertical video " + (position + 1), 22, Color.WHITE, true);
            identify(title, R.id.video_title, "demo video title");
            FrameLayout.LayoutParams titleParams = new FrameLayout.LayoutParams(-2, -2,
                    Gravity.START | Gravity.BOTTOM);
            titleParams.leftMargin = dp(18);
            titleParams.bottomMargin = dp(92);
            page.addView(title, titleParams);
            TextView pauseIcon = text("Ⅱ", 52, Color.WHITE, true);
            identify(pauseIcon, R.id.pause_icon, "demo pause icon");
            pauseIcon.setVisibility(DemoState.paused.get() ? View.VISIBLE : View.GONE);
            pauseIcons.put(position, pauseIcon);
            page.addView(pauseIcon, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
            Button like = new Button(page.getContext());
            identify(like, R.id.like_button, "demo like button");
            like.setText("Like");
            FrameLayout.LayoutParams likeParams = new FrameLayout.LayoutParams(dp(82), dp(48),
                    Gravity.END | Gravity.CENTER_VERTICAL);
            likeParams.rightMargin = dp(14);
            page.addView(like, likeParams);
            Button comment = new Button(page.getContext());
            identify(comment, R.id.comment_button, "demo comment button");
            comment.setText("Comments");
            comment.setOnClickListener(v -> openComments());
            FrameLayout.LayoutParams commentParams = new FrameLayout.LayoutParams(dp(108), dp(48),
                    Gravity.END | Gravity.CENTER_VERTICAL);
            commentParams.rightMargin = dp(14);
            commentParams.topMargin = dp(100);
            page.addView(comment, commentParams);
            SeekBar seek = new SeekBar(page.getContext());
            identify(seek, R.id.seek_bar, "demo seek bar");
            seek.setMax(100);
            seek.setProgress(DemoState.progress.get());
            seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar bar, int value, boolean user) {
                    if (user) DemoState.progress.set(value);
                }
                @Override public void onStartTrackingTouch(SeekBar bar) {}
                @Override public void onStopTrackingTouch(SeekBar bar) {}
            });
            FrameLayout.LayoutParams seekParams = new FrameLayout.LayoutParams(-1, dp(34), Gravity.BOTTOM);
            seekParams.leftMargin = dp(14);
            seekParams.rightMargin = dp(14);
            seekParams.bottomMargin = dp(20);
            page.addView(seek, seekParams);
        }

        @Override public int getItemCount() { return 12; }
        final class Holder extends RecyclerView.ViewHolder {
            Holder(View view) { super(view); }
        }
    }
}
