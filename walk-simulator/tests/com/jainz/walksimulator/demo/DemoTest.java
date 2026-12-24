package com.jainz.walksimulator.demo;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.app.*;
import android.content.Intent;
import android.view.*;
import android.widget.*;
import com.jainz.walksimulator.*;
import java.nio.file.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, shadows = FakeHealthConnect.class, qualifiers = "w384dp-h832dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class DemoTest {
    static View root(Activity a) {
        return a.getWindow().getDecorView();
    }

    static <T extends Activity> T open(Class<T> c, String id) {
        Intent i = new Intent();
        if (id != null) i.putExtra("id", id);
        T a = Robolectric.buildActivity(c, i).setup().get();
        ScreensTest.idle();
        return a;
    }

    /** The line is there, readable, and outside whatever scrolls. */
    static void sampleLine(Activity a) {
        TextView t = ScreensTest.find(root(a), "Sample data");
        assertNotNull(t);
        assertEquals(View.VISIBLE, t.getVisibility());
        assertTrue(t.getTextSize() >= 12 * a.getResources().getDisplayMetrics().density);
        for (ViewParent p = t.getParent(); p != null; p = p.getParent()) assertFalse(p instanceof ScrollView);
    }

    @Test public void fillsShowsAndEditsWithoutTouchingHealthConnect() throws Exception {
        FakeHealthConnect.reset();
        DemoLogActivity a = open(DemoLogActivity.class, null);
        sampleLine(a);
        ScreensTest.shot(a, "demo-empty");
        ScreensTest.tap(a, "Fill with sample runs");
        assertEquals(12, new DemoStore(a).all().size());
        sampleLine(a);
        ScreensTest.shot(a, "demo-log");
        ScreensTest.tap(a, "Long run");
        Intent i = shadowOf(a).getNextStartedActivity();
        assertEquals(DemoRunActivity.class.getName(), i.getComponent().getClassName());
        DemoRunActivity r = open(DemoRunActivity.class, i.getStringExtra("id"));
        sampleLine(r);
        String t = ScreensTest.all(root(r));
        assertTrue(t, t.contains("14.30") && t.contains("1:23:54") && t.contains("5:52") && t.contains("13,480"));
        ScreensTest.shot(r, "demo-run");

        ScreensTest.tap(a, "Edit");
        sampleLine(a);
        ScreensTest.tap(a, "Long run");
        assertEquals(DemoEditActivity.class.getName(),
                shadowOf(a).getNextStartedActivity().getComponent().getClassName());
        DemoEditActivity e = open(DemoEditActivity.class, i.getStringExtra("id"));
        sampleLine(e);
        ((EditText) ScreensTest.byDescription(root(e), "Name")).setText("Run");
        ((EditText) ScreensTest.byDescription(root(e), "Distance")).setText("");
        ScreensTest.tap(e, "Save");
        assertFalse(e.isFinishing());
        ((EditText) ScreensTest.byDescription(root(e), "Distance")).setText("10.5");
        ScreensTest.shot(e, "demo-edit");
        ScreensTest.tap(e, "Save");
        assertTrue(e.isFinishing());
        DemoRun d = new DemoStore(a).get(i.getStringExtra("id"));
        assertEquals("Run", d.name);
        assertEquals(10500, d.metres);
        // The name stands on the screen exactly as typed.
        assertNotNull(ScreensTest.find(root(open(DemoRunActivity.class, d.id)), "Run"));

        assertEquals(0, FakeHealthConnect.stored.size());
        assertEquals(0, FakeHealthConnect.reads);
        assertEquals(0, FakeHealthConnect.biggestBatch);
    }

    @Test public void addAndDelete() {
        DemoEditActivity e = open(DemoEditActivity.class, null);
        ((EditText) ScreensTest.byDescription(root(e), "Name")).setText("Lunch run");
        ScreensTest.tap(e, "Save");
        List<DemoRun> l = new DemoStore(e).all();
        assertEquals(1, l.size());
        DemoEditActivity x = open(DemoEditActivity.class, l.get(0).id);
        ScreensTest.tap(x, "Delete");
        ScreensTest.dialog(AlertDialog.BUTTON_POSITIVE);
        assertEquals(0, new DemoStore(x).all().size());
    }

    /** No route out: the screens' code names neither Health Connect nor any way to share or export. */
    @Test public void theDemoCodeCannotWriteOrShare() throws Exception {
        int files = 0;
        try (DirectoryStream<Path> dir = Files.newDirectoryStream(
                Paths.get(System.getProperty("classes"), "com/jainz/walksimulator/demo"))) {
            for (Path p : dir) {
                files++;
                String s = new String(Files.readAllBytes(p), "ISO-8859-1");
                for (String no : new String[] {"android/health", "walksimulator/Health", "walksimulator/Writer",
                    "action.SEND", "CREATE_DOCUMENT", "OutputStream", "Garmin", "garmin"}) {
                    assertFalse(p + " mentions " + no, s.contains(no));
                }
            }
        }
        assertTrue(files > 8);
    }

    @Test public void numbersAgreeWithEachOther() {
        for (DemoRun d : DemoRun.samples(1_800_000_000L)) {
            assertNull(d.name, d.problem());
            assertTrue(d.start < 1_800_000_000L);
            int sum = 0, top = 0;
            for (int s : d.splits()) {
                assertTrue(s > 0);
                sum += s;
            }
            assertEquals(d.seconds, sum);
            double all = 0;
            int[] h = d.heartRate(160);
            for (int b : h) {
                all += b;
                top = Math.max(top, b);
                assertTrue(b >= 45);
            }
            assertEquals(d.maxHr, top);
            assertEquals(d.averageHr, all / h.length, 1);
        }
        assertEquals("1:23:54", DemoRun.clock(5034));
    }
}
