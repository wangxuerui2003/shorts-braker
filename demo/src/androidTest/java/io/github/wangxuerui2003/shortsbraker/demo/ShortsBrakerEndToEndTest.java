package io.github.wangxuerui2003.shortsbraker.demo;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.UiAutomation;
import android.content.Intent;
import android.os.SystemClock;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.By;
import androidx.test.uiautomator.BySelector;
import androidx.test.uiautomator.Configurator;
import androidx.test.uiautomator.StaleObjectException;
import androidx.test.uiautomator.UiDevice;
import androidx.test.uiautomator.UiObject2;
import androidx.test.uiautomator.Until;
import java.io.IOException;
import org.junit.After;
import org.junit.Before;
import org.junit.FixMethodOrder;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.MethodSorters;

@RunWith(AndroidJUnit4.class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
public final class ShortsBrakerEndToEndTest {
    private static final String APP = "io.github.wangxuerui2003.shortsbraker";
    private static final String DEMO = "io.github.wangxuerui2003.shortsbraker.demo";
    private static final String COMPONENT = APP + "/" + APP + ".BrakeService";
    private static boolean flags;
    private UiDevice device;
    private String servicesBefore, enabledBefore;

    @Before public void setUp() throws Exception {
        if (!flags) {
            Configurator.getInstance().setUiAutomationFlags(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES);
            flags = true;
        }
        device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());
        device.wakeUp();
        servicesBefore = shell("settings get secure enabled_accessibility_services");
        enabledBefore = shell("settings get secure accessibility_enabled");
        shell("pm clear " + APP);
        shell("settings delete secure enabled_accessibility_services");
        shell("settings put secure accessibility_enabled 0");
        SystemClock.sleep(500);
        long processEnd = SystemClock.uptimeMillis() + 6000;
        long startAgain = 0;
        while (SystemClock.uptimeMillis() < processEnd) {
            if (!shell("pidof " + APP).isEmpty()) break;
            if (SystemClock.uptimeMillis() >= startAgain) {
                shell("am start -n " + APP + "/.MainActivity");
                startAgain = SystemClock.uptimeMillis() + 1500;
            }
            SystemClock.sleep(200);
        }
        boolean connected = false;
        long end = SystemClock.uptimeMillis() + 15000;
        long retry = 0;
        while (SystemClock.uptimeMillis() < end) {
            if (shell("dumpsys accessibility").contains("Bound services:{Service[label=Shorts Braker")) {
                connected = true;
                break;
            }
            if (SystemClock.uptimeMillis() >= retry) {
                if (shell("pidof " + APP).isEmpty()) shell("am start -n " + APP + "/.MainActivity");
                shell("settings delete secure enabled_accessibility_services");
                shell("settings put secure accessibility_enabled 0");
                SystemClock.sleep(150);
                shell("settings put secure enabled_accessibility_services " + COMPONENT);
                shell("settings put secure accessibility_enabled 1");
                retry = SystemClock.uptimeMillis() + 2500;
            }
            SystemClock.sleep(250);
        }
        assertTrue("Shorts Braker service did not connect", connected);
        SystemClock.sleep(1500);
        shell("logcat -c");
        resetDemoState();
        launch(DEMO);
    }

    @After public void tearDown() throws Exception {
        if (servicesBefore == null || servicesBefore.isEmpty() || servicesBefore.equals("null")) {
            shell("settings delete secure enabled_accessibility_services");
        } else {
            shell("settings put secure enabled_accessibility_services " + servicesBefore);
        }
        shell("settings put secure accessibility_enabled " +
                (enabledBefore == null || enabledBefore.equals("null") ? "0" : enabledBefore));
    }

    @Test public void t01_controlSwipeChangesPageWithoutRule() {
        assertSystemAppsAreNotPickable();
        launch(DEMO);
        openFeed();
        swipeChangesPage(35, "control swipe did not change the page");
    }

    @Test public void t02_lessonBlocksSwipesButKeepsControls() {
        lessonBlocksSwipesButKeepsControls();
    }

    private void lessonBlocksSwipesButKeepsControls() {
        teachLesson(true);
        openFeed();
        waitForGuard();
        int page = DemoState.page.get();
        for (int i = 0; i < 4; i++) swipeUp(18);
        for (int i = 0; i < 2; i++) swipeDown(10);
        for (int i = 0; i < 3; i++) swipeSlanted(12);
        edgeSwipe();
        seekSwipe(false);
        seekVerticalSwipe();
        seekVerticalSwipe();
        edgeSwipe();
        SystemClock.sleep(1000);
        assertEquals(page, DemoState.page.get());

        tapVideo();
        waitFor(() -> DemoState.paused.get(), 1600, "tap did not pause");
        assertTrue(DemoState.paused.get());
        int before = DemoState.progress.get();
        seekSwipe(true);
        waitFor(() -> DemoState.progress.get() != before, 1600, "seek drag did not change progress");
        assertNotEquals(before, DemoState.progress.get());

        clickDemo("comment_button");
        waitFor(() -> DemoState.commentsOpen.get(), 1600, "comments did not open");
        assertTrue(DemoState.commentsOpen.get());
        int offset = DemoState.commentScroll.get();
        commentSwipe();
        waitFor(() -> DemoState.commentScroll.get() > offset, 1600, "comments did not scroll");
        clickDemo("close_comments");
        waitFor(() -> !DemoState.commentsOpen.get(), 1600, "comments did not close");
        SystemClock.sleep(700);
        swipeUp(14);
        SystemClock.sleep(500);
        assertEquals(page, DemoState.page.get());

        device.pressBack();
        waitFor(() -> !DemoState.feedOpen.get(), 1600, "feed did not close");
        int home = DemoState.homeScroll.get();
        homeSwipe();
        waitFor(() -> DemoState.homeScroll.get() > home, 1600, "home did not scroll");
    }

    @Test public void t03_deletingRuleLetsSwipesThroughAgain() {
        teachLesson(true);
        launch(APP);
        clickMainText("Demo Feed");
        clickText("Delete");
        clickText("DELETE");
        launch(DEMO);
        openFeed();
        swipeChangesPage(35, "swipe stayed blocked after delete");
    }

    @Test public void t04_allHomeCapturesFailAndSaveNoRule() throws Exception {
        startLessonFromPicker();
        for (int i = 0; i < 4; i++) {
            clickRes(APP, "lesson_primary");
            SystemClock.sleep(450);
        }
        clickRes(APP, "lesson_secondary");
        SystemClock.sleep(700);
        assertNotNull("failure card primary button missing", waitRes(APP, "lesson_primary", 5000));
        assertNotNull("Try again is missing", device.findObject(By.text("Try again")));
        String rules = shell("run-as " + APP + " ls files/rules");
        assertFalse("a rule was saved: " + rules, rules.contains(DEMO));
        clickRes(APP, "lesson_close");
        SystemClock.sleep(400);
        openFeed();
        swipeChangesPage(35, "swipe was blocked although no rule was saved");
    }

    @Test public void t05_captureInWrongAppRecordsNothing() {
        startLessonFromPicker();
        device.pressHome();
        SystemClock.sleep(500);
        clickRes(APP, "lesson_primary");
        assertNotNull("wrong-app note missing", waitRes(APP, "lesson_note", 1500));
        UiObject2 step = waitRes(APP, "lesson_step", 1500);
        assertNotNull(step);
        assertEquals("1 / 4", step.getText());
        launch(DEMO);
        openFeed();
        clickRes(APP, "lesson_primary");
        waitFor(() -> device.findObject(By.res(APP, "lesson_note")) == null, 1500,
                "wrong-app note did not disappear");
        step = waitRes(APP, "lesson_step", 1500);
        assertNotNull(step);
        assertEquals("2 / 4", step.getText());
        clickRes(APP, "lesson_close");
    }

    @Test public void t06_wrongFirstCaptureOffersStartOver() {
        startLessonFromPicker();
        capture();
        openFeed();
        capture();
        UiObject2 startOver = device.wait(Until.findObject(By.text("Start over")), 5000);
        assertNotNull("Start over did not appear", startOver);
        startOver.click();
        SystemClock.sleep(400);
        UiObject2 step = waitRes(APP, "lesson_step", 1500);
        assertNotNull(step);
        assertEquals("1 / 4", step.getText());
        finishLessonFromCurrentPosition(true);
        openFeed();
        waitForGuard();
        int page = DemoState.page.get();
        swipeUp(18);
        SystemClock.sleep(500);
        assertEquals(page, DemoState.page.get());
    }

    @Test public void t07_rotationKeepsLessonCardAndStep() throws Exception {
        startLessonFromPicker();
        try {
            device.setOrientationLeft();
            SystemClock.sleep(900);
            UiObject2 step = waitRes(APP, "lesson_step", 3000);
            assertNotNull("card vanished after rotating left", step);
            assertEquals("1 / 4", step.getText());
            device.setOrientationNatural();
            SystemClock.sleep(900);
            step = waitRes(APP, "lesson_step", 3000);
            assertNotNull("card vanished after rotating back", step);
            assertEquals("1 / 4", step.getText());
        } finally {
            device.setOrientationNatural();
        }
        clickRes(APP, "lesson_close");
    }

    @Test public void t08_namelessLessonBlocksSwipesButKeepsControls() {
        DemoState.nameless.set(true);
        launch(DEMO);
        lessonBlocksSwipesButKeepsControls();
    }

    @Test public void t09_lessonCardHidesOnOwnScreens() {
        startLessonFromPicker();
        assertNotNull(waitRes(APP, "lesson_step", 1500));
        launch(APP);
        waitFor(() -> device.findObject(By.res(APP, "lesson_step")) == null, 2000,
                "lesson card stayed visible over MainActivity");
        device.pressBack();
        device.wait(Until.hasObject(By.pkg(DEMO)), 4000);
        UiObject2 step = waitRes(APP, "lesson_step", 3000);
        assertNotNull("lesson card did not return over the demo", step);
        assertEquals("1 / 4", step.getText());
        clickRes(APP, "lesson_close");
    }

    private void assertSystemAppsAreNotPickable() {
        launch(APP);
        UiObject2 search = openPicker();
        search.setText("com.android.settings");
        waitFor(() -> device.findObjects(By.res(APP, "picker_row")).isEmpty(), 1500,
                "Settings appeared in the app picker");
        Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        var resolved = InstrumentationRegistry.getInstrumentation().getTargetContext()
                .getPackageManager().resolveActivity(home, 0);
        assertNotNull(resolved);
        search.setText(resolved.activityInfo.packageName);
        waitFor(() -> device.findObjects(By.res(APP, "picker_row")).isEmpty(), 1500,
                "launcher appeared in the app picker");
        device.pressBack();
        SystemClock.sleep(300);
    }

    private void teachLesson(boolean comments) {
        startLessonFromPicker();
        finishLessonFromCurrentPosition(comments);
    }

    private void finishLessonFromCurrentPosition(boolean comments) {
        openFeed();
        captureToStep("2 / 4");
        int beforeSwipe = DemoState.page.get();
        swipeUp(35);
        waitFor(() -> DemoState.page.get() != beforeSwipe, 3000, "swipe to the next video did not happen");
        tapVideo();
        SystemClock.sleep(350);
        captureToStep("3 / 4");
        if (comments) {
            clickDemo("comment_button");
            waitFor(() -> DemoState.commentsOpen.get(), 2000, "comments did not open for capture");
            captureToStep("4 / 4");
        } else clickRes(APP, "lesson_secondary");
        device.pressBack();
        SystemClock.sleep(250);
        device.pressBack();
        waitFor(() -> !DemoState.feedOpen.get(), 2000, "feed did not close for normal-page capture");
        capture();
        waitFor(() -> {
            UiObject2 primary = device.findObject(By.res(APP, "lesson_primary"));
            return primary != null && "Add this page too".equals(primary.getText());
        }, 2000, "normal-page capture was not recorded");
        clickRes(APP, "lesson_secondary");
        SystemClock.sleep(800);
        clickRes(APP, "lesson_primary");
        SystemClock.sleep(500);
    }

    private UiObject2 openPicker() {
        UiObject2 search = null;
        for (int attempt = 0; attempt < 2 && search == null; attempt++) {
            clickMainRes("main_teach");
            search = waitRes(APP, "picker_search", 7000);
        }
        assertNotNull("picker did not open" + traceTail(), search);
        return search;
    }

    private void startLessonFromPicker() {
        launch(APP);
        UiObject2 search = openPicker();
        search.setText("Demo Feed");
        SystemClock.sleep(300);
        UiObject2 row = device.wait(Until.findObject(By.clazz("android.widget.TextView").text("Demo Feed")), 7000);
        assertNotNull(row);
        row.click();
        device.wait(Until.hasObject(By.pkg(DEMO)), 5000);
        waitFor(() -> !keyboardShown(), 3000, "keyboard stayed open over the demo");
        moveCardDown();
    }

    private void moveCardDown() {
        UiObject2 text = waitRes(APP, "lesson_text", 5000);
        assertNotNull(text);
        android.graphics.Rect bounds = text.getVisibleBounds();
        int x = bounds.centerX();
        int y = Math.max(1, bounds.top - 4);
        device.swipe(x, y, x, Math.min(device.getDisplayHeight() - 20, y + 520), 10);
        SystemClock.sleep(250);
    }


    private void captureToStep(String expected) {
        clickRes(APP, "lesson_primary");
        waitFor(() -> {
            UiObject2 step = device.findObject(By.res(APP, "lesson_step"));
            return step != null && expected.equals(step.getText());
        }, 2500, "capture did not reach step " + expected + lessonCardState());
    }

    private String lessonCardState() {
        UiObject2 step = device.findObject(By.res(APP, "lesson_step"));
        UiObject2 note = device.findObject(By.res(APP, "lesson_note"));
        UiObject2 text = device.findObject(By.res(APP, "lesson_text"));
        return " step=" + (step == null ? null : step.getText())
                + " note=" + (note == null ? null : note.getText())
                + " text=" + (text == null ? null : text.getText());
    }

    private void capture() {
        clickRes(APP, "lesson_primary");
        SystemClock.sleep(350);
    }

    private void openFeed() {
        if (!DemoState.feedOpen.get()) clickDemo("open_feed");
        waitFor(() -> DemoState.feedOpen.get(), 2000, "feed did not open");
        assertNotNull(waitDemo("video_title", 3000));
        SystemClock.sleep(250);
    }

    private void waitForGuard() {
        waitFor(() -> {
            try {
                String log = shell("logcat -d -s ShortsBraker:I");
                int on = log.lastIndexOf("guard on"), off = log.lastIndexOf("guard off");
                return on >= 0 && on > off;
            } catch (IOException e) {
                return false;
            }
        }, 8000, "guard did not turn on");
        SystemClock.sleep(600);
    }

    private void launch(String pkg) {
        Intent intent = InstrumentationRegistry.getInstrumentation().getTargetContext()
                .getPackageManager().getLaunchIntentForPackage(pkg);
        assertNotNull(intent);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        if (DEMO.equals(pkg)) intent.putExtra("nameless", DemoState.nameless.get());
        boolean opened = false;
        for (int attempt = 0; attempt < 3 && !opened; attempt++) {
            InstrumentationRegistry.getInstrumentation().getTargetContext().startActivity(intent);
            opened = waitForFocus(pkg, 5000);
        }
        if (opened) {
            device.wait(Until.hasObject(By.pkg(pkg)), 4000);
            device.waitForIdle(2000);
        }
        assertTrue(pkg + " did not open; last reporting package=" + device.getCurrentPackageName()
                + " focus=" + windowFocus(), opened);
        SystemClock.sleep(300);
    }

    private boolean waitForFocus(String pkg, long timeout) {
        long end = SystemClock.uptimeMillis() + timeout;
        while (SystemClock.uptimeMillis() < end) {
            String focus = windowFocus();
            int windows = focus.indexOf("windows=");
            String applications = windows >= 0 ? focus.substring(0, windows) : focus;
            if (applications.contains(pkg + "/")
                    || (applications.equals("applications=") && focus.contains(pkg + "/"))) return true;
            SystemClock.sleep(150);
        }
        return false;
    }

    private String windowFocus() {
        StringBuilder applications = new StringBuilder();
        StringBuilder windows = new StringBuilder();
        int section = 0;
        for (String line : shellQuiet("dumpsys input").split("\\n")) {
            boolean applicationHeader = line.contains("FocusedApplications");
            boolean windowHeader = line.contains("FocusedWindows");
            if (applicationHeader) {
                section = 1;
            } else if (windowHeader) {
                section = 2;
            } else if (line.contains("FocusRequests")) {
                break;
            }
            int colon = line.indexOf(':');
            String value = colon >= 0 ? line.substring(colon + 1).trim() : line.trim();
            if (value.isEmpty()) continue;
            if (section == 1 && (!applicationHeader || applications.length() == 0)) applications.append(value).append(' ');
            if (section == 2 && (!windowHeader || windows.length() == 0)) windows.append(value).append(' ');
        }
        if (windows.length() == 0) {
            for (String line : shellQuiet("dumpsys window").split("\\n")) {
                if (line.contains("mCurrentFocus")) windows.append(line.trim());
            }
        }
        return "applications=" + applications + "windows=" + windows;
    }

    private UiObject2 waitDemo(String control, long timeout) {
        device.wait(Until.hasObject(By.desc(description(control))), timeout);
        return device.findObject(By.desc(description(control)));
    }

    private void clickDemo(String control) {
        UiObject2 object = waitDemo(control, 8000);
        assertNotNull(control, object);
        object.click();
    }

    private static String description(String control) {
        return switch (control) {
            case "open_feed" -> "demo open feed";
            case "video_title" -> "demo video title";
            case "comment_button" -> "demo comment button";
            case "close_comments" -> "demo close comments";
            case "seek_bar" -> "demo seek bar";
            case "home_list" -> "demo home list";
            case "comment_list" -> "demo comment list";
            default -> throw new IllegalArgumentException(control);
        };
    }

    private UiObject2 waitRes(String pkg, String id, long timeout) {
        device.wait(Until.hasObject(By.res(pkg, id)), timeout);
        return device.findObject(By.res(pkg, id));
    }

    private void clickRes(String pkg, String id) {
        UiObject2 object = waitRes(pkg, id, 5000);
        assertNotNull(pkg + ":id/" + id, object);
        object.click();
    }

    private void clickMainRes(String id) {
        UiObject2 object = findInMain(By.res(APP, id));
        assertNotNull(APP + ":id/" + id, object);
        object.click();
    }

    private void clickMainText(String text) {
        UiObject2 object = findInMain(By.text(text));
        assertNotNull(text, object);
        object.click();
    }

    private UiObject2 findInMain(BySelector selector) {
        assertNotNull("main rule list did not load; last reporting package=" + device.getCurrentPackageName()
                + " appPid=" + shellQuiet("pidof " + APP)
                + " nodes=" + device.findObjects(By.pkg(APP)).size()
                + " focus=" + windowFocus(),
                waitRes(APP, "rule_row", 12000));
        for (int i = 0; i < 7; i++) {
            UiObject2 object = device.findObject(selector);
            if (visible(object)) return object;
            int x = device.getDisplayWidth() / 2, h = device.getDisplayHeight();
            device.swipe(x, (int) (h * .72), x, (int) (h * .42), 35);
            SystemClock.sleep(350);
        }
        UiObject2 object = device.findObject(selector);
        return visible(object) ? object : null;
    }

    private boolean visible(UiObject2 object) {
        if (object == null) return false;
        try {
            return !object.getVisibleBounds().isEmpty();
        } catch (StaleObjectException e) {
            return false;
        }
    }

    private void clickText(String text) {
        UiObject2 object = device.wait(Until.findObject(By.text(text)), 5000);
        assertNotNull(text, object);
        object.click();
    }

    private void tapVideo() {
        device.click(24, device.getDisplayHeight() / 2);
        SystemClock.sleep(120);
    }

    private void swipeUp(int steps) {
        int x = device.getDisplayWidth() / 2, h = device.getDisplayHeight();
        device.swipe(x, (int) (h * .76), x, (int) (h * .2), steps);
        SystemClock.sleep(140);
    }

    // A slow emulator can drop one quick swipe. A blocked page would drop all three.
    private void swipeChangesPage(int steps, String message) {
        int page = DemoState.page.get();
        for (int i = 0; i < 3 && DemoState.page.get() == page; i++) {
            swipeUp(steps);
            SystemClock.sleep(900);
        }
        assertNotEquals(message, page, DemoState.page.get());
    }

    private void swipeDown(int steps) {
        int x = device.getDisplayWidth() / 2, h = device.getDisplayHeight();
        device.swipe(x, (int) (h * .3), x, (int) (h * .72), steps);
        SystemClock.sleep(140);
    }

    private void swipeSlanted(int steps) {
        int w = device.getDisplayWidth(), h = device.getDisplayHeight();
        device.swipe((int) (w * .75), (int) (h * .74), (int) (w * .32), (int) (h * .3), steps);
        SystemClock.sleep(140);
    }

    private void edgeSwipe() {
        int h = device.getDisplayHeight();
        device.swipe(4, (int) (h * .72), 4, (int) (h * .28), 14);
        SystemClock.sleep(140);
    }

    private void seekSwipe(boolean drag) {
        UiObject2 bar = waitDemo("seek_bar", 3000);
        assertNotNull(bar);
        android.graphics.Rect bounds = bar.getVisibleBounds();
        int y = bounds.centerY();
        device.swipe((int) (bounds.left + bounds.width() * .25), y,
                (int) (bounds.left + bounds.width() * .75), y, drag ? 18 : 8);
        SystemClock.sleep(140);
    }

    private void homeSwipe() {
        UiObject2 list = waitDemo("home_list", 3000);
        assertNotNull(list);
        android.graphics.Rect bounds = list.getVisibleBounds();
        int x = bounds.centerX();
        device.swipe(x, (int) (bounds.top + bounds.height() * .78), x,
                (int) (bounds.top + bounds.height() * .25), 28);
        SystemClock.sleep(160);
    }

    private void commentSwipe() {
        UiObject2 list = waitDemo("comment_list", 3000);
        assertNotNull(list);
        android.graphics.Rect bounds = list.getVisibleBounds();
        int x = bounds.centerX();
        device.swipe(x, (int) (bounds.top + bounds.height() * .75), x,
                (int) (bounds.top + bounds.height() * .25), 14);
        SystemClock.sleep(140);
    }

    private void seekVerticalSwipe() {
        UiObject2 bar = waitDemo("seek_bar", 3000);
        assertNotNull(bar);
        android.graphics.Rect bounds = bar.getVisibleBounds();
        int x = bounds.centerX(), y = bounds.centerY();
        device.swipe(x, y, x, Math.max(1, y - 520), 12);
        SystemClock.sleep(140);
    }


    private boolean keyboardShown() {
        try {
            return shell("dumpsys input_method").contains("mInputShown=true");
        } catch (IOException e) {
            return false;
        }
    }

    private void waitFor(Check check, long timeout, String message) {
        long end = SystemClock.uptimeMillis() + timeout;
        while (SystemClock.uptimeMillis() < end) {
            if (check.ok()) return;
            SystemClock.sleep(100);
        }
        org.junit.Assert.fail(message + traceTail());
    }

    private String traceTail() {
        try {
            String log = shell("logcat -d -s ShortsBraker:I");
            return log.isEmpty() ? "" : " log=" + log;
        } catch (IOException e) {
            return "";
        }
    }

    private interface Check { boolean ok(); }

    private String shellQuiet(String command) {
        try {
            return shell(command);
        } catch (IOException e) {
            return "unavailable";
        }
    }

    private String shell(String command) throws IOException {
        return device.executeShellCommand(command).trim();
    }

    private void resetDemoState() {
        DemoState.page.set(0);
        DemoState.progress.set(0);
        DemoState.homeScroll.set(0);
        DemoState.commentScroll.set(0);
        DemoState.paused.set(false);
        DemoState.commentsOpen.set(false);
        DemoState.feedOpen.set(false);
        DemoState.nameless.set(false);
    }
}
