package com.jainz.walksimulator;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.app.*;
import android.content.Intent;
import android.health.connect.HealthConnectManager;
import android.health.connect.datatypes.*;
import android.widget.*;
import com.jainz.walksimulator.core.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.ShadowDialog;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, shadows = FakeHealthConnect.class, qualifiers = "w384dp-h832dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SeveralTest {
    Application app;
    Store store;
    long now = System.currentTimeMillis() / 1000;

    @Before public void setUp() {
        FakeHealthConnect.reset();
        app = RuntimeEnvironment.getApplication();
        store = new Store(app);
        BaseActivity.override = new Health(app, Shadow.newInstanceOf(HealthConnectManager.class));
        LiveService.running = null;
        SetJob.current = null;
        SetJob.result = null;
        SetJob.watcher = null;
        shadowOf(app).grantPermissions(Health.PERMISSIONS);
    }

    static <T extends Activity> T open(Class<T> c, String id) {
        T a = Robolectric.buildActivity(c, id == null ? new Intent() : new Intent().putExtra("id", id)).setup().get();
        ScreensTest.idle();
        return a;
    }

    static String text(Activity a) {
        return ScreensTest.all(a.getWindow().getDecorView());
    }

    /** Adds up, by workout, what Health Connect holds within each workout's own time. */
    void holdsExactly(List<TypedRun> runs) {
        int sessions = 0;
        for (android.health.connect.datatypes.Record r : FakeHealthConnect.stored.values()) {
            assertEquals(Metadata.RECORDING_METHOD_MANUAL_ENTRY, r.getMetadata().getRecordingMethod());
            if (r instanceof ExerciseSessionRecord) sessions++;
        }
        assertEquals(runs.size(), sessions);
        for (TypedRun d : runs) {
            long steps = 0, end = 0;
            double metres = 0, bpm = 0;
            int n = 0, top = 0;
            ExerciseSessionRecord session = null;
            for (android.health.connect.datatypes.Record x : FakeHealthConnect.stored.values()) {
                IntervalRecord r = (IntervalRecord) x;
                long a = r.getStartTime().getEpochSecond(), b = r.getEndTime().getEpochSecond();
                if (a < d.start || b > d.end()) continue;
                RecordsTest.namesDevice(d.gear, x);
                end = Math.max(end, b);
                if (x instanceof ExerciseSessionRecord) session = (ExerciseSessionRecord) x;
                if (x instanceof StepsRecord) steps += ((StepsRecord) x).getCount();
                if (x instanceof DistanceRecord) metres += ((DistanceRecord) x).getDistance().getInMeters();
                if (x instanceof HeartRateRecord) {
                    for (HeartRateRecord.HeartRateSample s : ((HeartRateRecord) x).getSamples()) {
                        n++;
                        bpm += s.getBeatsPerMinute();
                        top = (int) Math.max(top, s.getBeatsPerMinute());
                    }
                }
            }
            assertNotNull(d.name, session);
            assertEquals(d.name, session.getTitle().toString());
            assertTrue(session.getNotes().toString().startsWith("Test data"));
            assertEquals(d.run ? ExerciseSessionType.EXERCISE_SESSION_TYPE_RUNNING
                    : ExerciseSessionType.EXERCISE_SESSION_TYPE_WALKING, session.getExerciseType());
            assertEquals(d.start, session.getStartTime().getEpochSecond());
            assertEquals(d.end(), session.getEndTime().getEpochSecond());
            assertEquals(d.end(), end);
            assertEquals(d.steps, steps);
            assertEquals(d.metres, metres, 0.001);
            assertEquals(d.averageHr, bpm / n, 0);
            assertEquals(d.maxHr, top);
        }
    }

    @Test public void oneTapWritesTheReadySetExactlyAndOneTapRemovesIt() throws Exception {
        MainActivity m = open(MainActivity.class, null);
        assertTrue(text(m).contains("Several runs at once"));
        ScreensTest.shot(m, "main-14");
        SeveralActivity a = open(SeveralActivity.class, null);
        ScreensTest.shot(a, "several-empty");
        ScreensTest.tap(a, "Load a ready set");
        assertEquals(0, FakeHealthConnect.stored.size());
        ScreensTest.shot(a, "several");
        ScreensTest.tap(a, "Write all 8");
        assertNull(SetJob.current);
        assertTrue(text(a), text(a).contains("8 runs written. Read back, they hold exactly the numbers you typed."));
        assertTrue(text(a).contains("SIMULATED"));
        for (TypedRun d : store.typed()) assertEquals(Gear.FIRST, d.gear);
        holdsExactly(store.typed());
        for (Written w : store.written()) assertEquals(Written.DONE, w.status);
        ScreensTest.shot(a, "several-written");
        DetailActivity d = open(DetailActivity.class, store.written().get(0).id);
        ScreensTest.tap(d, "Check what's stored");
        assertTrue(text(d), text(d).contains("exactly these numbers"));
        ScreensTest.shot(d, "several-detail");
        ScreensTest.tap(m, "Written");
        ScreensTest.shot(m, "several-in-written");
        ScreensTest.tap(a, "Remove set");
        assertEquals(0, FakeHealthConnect.stored.size());
        assertEquals(0, store.written().size());
        assertEquals("the list stays for another go", 8, store.typed().size());
        assertTrue(text(a).contains("8 runs removed from Health Connect."));
    }

    @Test public void writingAgainReplacesInsteadOfDoubling() {
        store.putTyped(TypedRun.readySet(now));
        SeveralActivity a = open(SeveralActivity.class, null);
        ScreensTest.tap(a, "Write all 8");
        TypedRun d = store.typed().get(0);
        d.steps += 111;
        store.saveTyped(d);
        a.render();
        ScreensTest.tap(a, "Write all 8");
        ScreensTest.dialog(AlertDialog.BUTTON_POSITIVE);
        holdsExactly(store.typed());
        assertEquals(8, store.written().size());
    }

    @Test public void aFailurePartWayLeavesNothingBehind() {
        for (int at = 0; at < 8; at++) {
            FakeHealthConnect.reset();
            store.putTyped(TypedRun.readySet(now));
            SeveralActivity a = open(SeveralActivity.class, null);
            FakeHealthConnect.failAfterInserts = at;
            ScreensTest.tap(a, "Write all 8");
            assertEquals(0, FakeHealthConnect.stored.size());
            assertEquals(0, store.written().size());
            assertTrue(text(a).contains("Nothing was written."));
            assertEquals(8, store.typed().size());
        }
    }

    @Test public void aFailedCleanUpStaysListedAndRemovable() {
        store.putTyped(TypedRun.readySet(now));
        SeveralActivity a = open(SeveralActivity.class, null);
        FakeHealthConnect.failAfterInserts = 3;
        FakeHealthConnect.failAfterDeletes = 1;
        ScreensTest.tap(a, "Write all 8");
        assertTrue(text(a), text(a).contains("part of the set may still be in Health Connect"));
        assertTrue(text(a).contains("Not fully written"));
        assertFalse(FakeHealthConnect.stored.isEmpty());
        FakeHealthConnect.failAfterDeletes = Integer.MAX_VALUE;
        ScreensTest.tap(a, "Remove set");
        assertEquals(0, FakeHealthConnect.stored.size());
        assertEquals(0, store.written().size());
    }

    @Test public void aSetCutOffByThePhoneCanBeRemoved() {
        List<TypedRun> runs = TypedRun.readySet(now);
        SetJob.write(app, BaseActivity.override, runs, new ArrayList<Written>());
        // The first run has gone to Health Connect, and then the app is closed.
        assertNotNull(SetJob.current);
        assertEquals(8, store.written().size());
        for (Written w : store.written()) assertEquals(Written.FAILED, w.status);
        SetJob.current = null;
        SeveralActivity a = open(SeveralActivity.class, null);
        SetJob.current = null;
        a.render();
        ScreensTest.tap(a, "Remove set");
        assertEquals(0, FakeHealthConnect.stored.size());
    }

    @Test public void progressShowsAndOtherWritingWaits() throws Exception {
        store.putTyped(TypedRun.readySet(now));
        SeveralActivity a = open(SeveralActivity.class, null);
        SetJob.write(app, BaseActivity.override, store.typed(), new ArrayList<Written>());
        assertTrue(text(a), text(a).contains("of 8\nWriting. Keep the app open."));
        assertFalse(a.ready());
        ScreensTest.shot(a, "several-writing");
        ScreensTest.idle();
        assertTrue(a.ready());
    }

    @Test public void overlapsFutureAndOldDatesAreStopped() {
        List<TypedRun> l = TypedRun.readySet(now);
        l.get(1).start = l.get(0).start + 60;
        store.putTyped(l);
        SeveralActivity a = open(SeveralActivity.class, null);
        assertTrue(text(a).contains("It overlaps Morning run."));
        ScreensTest.tap(a, "Write all 8");
        assertEquals(0, store.written().size());
        TypedRun d = TypedRun.fresh("x", now);
        List<TypedRun> one = Collections.singletonList(d);
        assertNull(d.problemIn(one, now));
        d.start = now - d.seconds + 5;
        assertEquals("It ends in the future.", d.problemIn(one, now));
        d.start = now - d.seconds;
        assertNull(d.problemIn(one, now));
        d.start = now - 31 * 86400L;
        assertTrue(d.problemIn(one, now).contains("30 days"));
    }

    @Test public void typingAndDuplicating() throws Exception {
        TypedRunActivity e = open(TypedRunActivity.class, null);
        ((EditText) ScreensTest.byDescription(e.getWindow().getDecorView(), "Name")).setText("Track 3 km");
        ((EditText) ScreensTest.byDescription(e.getWindow().getDecorView(), "Distance")).setText("3.07");
        ((EditText) ScreensTest.byDescription(e.getWindow().getDecorView(), "Minutes")).setText("17");
        ((EditText) ScreensTest.byDescription(e.getWindow().getDecorView(), "Seconds")).setText("43");
        ((EditText) ScreensTest.byDescription(e.getWindow().getDecorView(), "Steps")).setText("2899");
        assertTrue(text(e), text(e).contains("Saved as \"Track 3 km\""));
        assertTrue(text(e), text(e).contains("Device\nGarmin Forerunner 265\nChange"));
        ScreensTest.shot(e, "several-edit");
        ((EditText) ScreensTest.byDescription(e.getWindow().getDecorView(), "Highest heart rate")).setText("100");
        ScreensTest.tap(e, "Save");
        assertFalse(e.isFinishing());
        ((EditText) ScreensTest.byDescription(e.getWindow().getDecorView(), "Highest heart rate")).setText("171");
        ScreensTest.tap(e, "Save");
        assertTrue(e.isFinishing());
        SeveralActivity a = open(SeveralActivity.class, null);
        for (int i = 0; i < 5; i++) ScreensTest.tap(a, "Duplicate");
        List<TypedRun> l = store.typed();
        assertEquals(6, l.size());
        for (TypedRun d : l) {
            assertNull(d.problemIn(l, now));
            assertEquals(3070, d.metres);
            assertEquals(17 * 60 + 43, d.seconds);
        }
        ScreensTest.tap(a, "Write all 6");
        holdsExactly(l);
    }

    @Test public void eachRunOfASetCanHaveItsOwnDevice() throws Exception {
        List<TypedRun> l = TypedRun.readySet(now);
        l.get(0).gear = new Gear(Gear.WATCH, "Garmin", "Venu 4");
        l.get(1).gear = new Gear(Gear.PHONE, "Samsung", "SM-S928B");
        l.get(2).gear = new Gear(Gear.STRAP, "Garmin", "HRM 600");
        store.putTyped(l);
        SeveralActivity a = open(SeveralActivity.class, null);
        assertTrue(text(a), text(a).contains("Garmin Venu 4"));
        ScreensTest.shot(a, "several-devices");
        ScreensTest.tap(a, "Write all 8");
        assertTrue(text(a), text(a).contains("they hold exactly the numbers you typed."));
        int phone = 0;
        for (android.health.connect.datatypes.Record r : FakeHealthConnect.stored.values()) {
            if (r.getMetadata().getDevice().getType() != Device.DEVICE_TYPE_PHONE) continue;
            phone++;
            assertTrue(r instanceof StepsRecord);
        }
        assertEquals(36, phone);
        for (Written w : store.written()) {
            DetailActivity d = open(DetailActivity.class, w.id);
            ScreensTest.tap(d, "Check what's stored");
            assertTrue(text(d), text(d).contains("holds exactly these numbers"));
        }
    }

    @Test public void anyTypedNumbersComeOutExactly() {
        Random r = new Random(4);
        for (int i = 0; i < 400; i++) {
            TypedRun d = TypedRun.fresh("z" + i, now);
            d.start = now - 86400L * 20 + r.nextInt(86400);
            d.seconds = 60 + r.nextInt(i % 10 == 0 ? 43000 : 7000);
            d.metres = 10 + r.nextInt(30000);
            int minutes = (d.seconds + 59) / 60;
            d.steps = minutes + r.nextInt(d.seconds * 5 - minutes + 1);
            d.averageHr = 50 + r.nextInt(171);
            d.maxHr = d.averageHr + r.nextInt(Math.min(100, 231 - d.averageHr));
            assertNull(d.problem());
            Plan p = Plan.of(d.toPreset());
            assertEquals(d.steps, p.totalSteps(p.minutes));
            assertEquals(d.metres, p.totalMetres(p.minutes), 0.001);
            List<Integer> bpm = new ArrayList<Integer>();
            for (int b : p.bpm) bpm.add(b);
            assertTrue(d.toJson() + " " + p.averageHr(0, p.minutes) + " " + p.maxHr(p.minutes),
                    SetJob.matches(d, d.steps, d.metres, bpm));
            for (int s : p.steps) assertTrue(s >= 0 && s <= 301);
        }
    }

    /** The demo log is not a source: its entries never turn up here. */
    @Test public void demoEntriesStayOut() {
        app.getSharedPreferences("demo", 0).edit().putString("runs", "[" + TypedRun.fresh("demo", now).toJson() + "]").commit();
        assertEquals(0, store.typed().size());
        assertTrue(text(open(SeveralActivity.class, null)).contains("Load a ready set"));
    }
}
