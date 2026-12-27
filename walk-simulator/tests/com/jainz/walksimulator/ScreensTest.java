package com.jainz.walksimulator;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.app.*;
import android.content.Intent;
import android.graphics.*;
import android.health.connect.HealthConnectManager;
import android.health.connect.datatypes.*;
import android.os.Looper;
import android.view.*;
import android.widget.*;
import com.jainz.walksimulator.core.*;
import java.io.*;
import java.time.Duration;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.*;
import org.robolectric.annotation.*;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, shadows = FakeHealthConnect.class, qualifiers = "w384dp-h832dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
public class ScreensTest {
    Application app;

    @Before public void setUp() {
        FakeHealthConnect.reset();
        app = RuntimeEnvironment.getApplication();
        BaseActivity.override = new Health(app, Shadow.newInstanceOf(HealthConnectManager.class));
        LiveService.running = null;
        SetJob.current = null;
        shadowOf(app).grantPermissions(Health.PERMISSIONS);
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS);
    }

    public static void idle() {
        shadowOf(Looper.getMainLooper()).idle();
    }

    public static TextView find(View v, String text) {
        if (v instanceof TextView && ((TextView) v).getText().toString().equals(text)) return (TextView) v;
        if (v instanceof ViewGroup) {
            for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) {
                TextView t = find(((ViewGroup) v).getChildAt(i), text);
                if (t != null) return t;
            }
        }
        return null;
    }

    public static String all(View v) {
        if (v instanceof TextView) return ((TextView) v).getText() + "\n";
        StringBuilder b = new StringBuilder();
        if (v instanceof ViewGroup) {
            for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) b.append(all(((ViewGroup) v).getChildAt(i)));
        }
        return b.toString();
    }

    public static void tap(Activity a, String text) {
        tap(a, text, 0);
    }

    /** Taps the nth thing with this text, or the row that holds it. */
    public static void tap(Activity a, String text, int nth) {
        List<View> found = new ArrayList<>();
        collect(a.getWindow().getDecorView(), text, found);
        assertTrue("no " + text + " number " + nth, found.size() > nth);
        View v = found.get(nth);
        while (!v.isClickable()) v = (View) v.getParent();
        assertTrue(v.performClick());
        idle();
    }

    static void collect(View v, String text, List<View> into) {
        if (v instanceof TextView && ((TextView) v).getText().toString().equals(text)) into.add(v);
        if (v instanceof ViewGroup) {
            for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) collect(((ViewGroup) v).getChildAt(i), text, into);
        }
    }

    public static void dialog(int button) {
        AlertDialog d = (AlertDialog) ShadowDialog.getLatestDialog();
        assertNotNull(d);
        assertTrue(d.isShowing());
        d.getButton(button).performClick();
        idle();
    }

    /** Two pictures: the screen as the phone shows it, and all of it. */
    public static void shot(Activity a, String name) throws IOException {
        String dir = System.getProperty("shots");
        if (dir == null) return;
        View root = ((ViewGroup) a.findViewById(android.R.id.content)).getChildAt(0);
        int w = a.getResources().getDisplayMetrics().widthPixels;
        int phone = Math.round(800 * a.getResources().getDisplayMetrics().density);
        draw(a, root, w, View.MeasureSpec.makeMeasureSpec(phone, View.MeasureSpec.EXACTLY), dir, name);
        List<String> cut = new ArrayList<>();
        findCut(root, cut);
        assertTrue(name + " cuts text: " + cut, cut.isEmpty());
        draw(a, root, w, View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED), dir, name + "-all");
    }

    /** Finds text that doesn't fit: a single line wider than its place, or a word broken in two. */
    static void findCut(View v, List<String> into) {
        if (v.getVisibility() != View.VISIBLE) return;
        if (v instanceof ViewGroup) {
            for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) findCut(((ViewGroup) v).getChildAt(i), into);
        }
        if (!(v instanceof TextView) || v instanceof EditText) return;
        android.text.Layout l = ((TextView) v).getLayout();
        if (l == null || l.getText().length() == 0) return;
        String s = l.getText().toString();
        int room = v.getWidth() - ((TextView) v).getCompoundPaddingLeft() - ((TextView) v).getCompoundPaddingRight();
        for (int i = 0; i < l.getLineCount(); i++) {
            // The width without the space a line ends with.
            if (l.getLineMax(i) > room + 1) into.add("\"" + s + "\" needs " + l.getLineMax(i) + ", has " + room);
            int end = l.getLineEnd(i), from = end, to = end;
            while (from > 0 && !Character.isWhitespace(s.charAt(from - 1))) from--;
            while (to < s.length() && !Character.isWhitespace(s.charAt(to))) to++;
            // A package name is too long for any line and may break.
            if (from < end && to > end && to - from < 25) into.add("\"" + s.substring(from, to) + "\" is broken in two");
        }
    }

    static void draw(Activity a, View root, int w, int high, String dir, String name) throws IOException {
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), high);
        root.layout(0, 0, w, root.getMeasuredHeight());
        Bitmap b = Bitmap.createBitmap(w, Math.min(root.getMeasuredHeight(), 8000), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(a.getColor(R.color.ground));
        root.draw(c);
        try (OutputStream o = new FileOutputStream(new File(dir, name + ".png"))) {
            b.compress(Bitmap.CompressFormat.PNG, 100, o);
        }
    }

    MainActivity main() {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        idle();
        return a;
    }

    @Test public void writesChecksAndRemovesATest() throws Exception {
        MainActivity a = main();
        shot(a, "main");
        tap(a, "Brisk walk");
        shot(a, "main-open");
        tap(a, "Write", 1);
        dialog(AlertDialog.BUTTON_POSITIVE);
        List<Written> w = new Store(app).written();
        assertEquals(1, w.size());
        assertEquals(Written.DONE, w.get(0).status);
        assertEquals(30 * 3 + 1, FakeHealthConnect.stored.size());
        assertTrue(w.get(0).end() <= System.currentTimeMillis() / 1000);
        tap(a, "Written");
        assertTrue(all(a.getWindow().getDecorView()).contains("Simulated, in Health Connect"));
        shot(a, "written");

        DetailActivity d = Robolectric.buildActivity(DetailActivity.class,
                new Intent().putExtra("id", w.get(0).id)).setup().get();
        idle();
        tap(d, "Check what's stored");
        assertTrue(all(d.getWindow().getDecorView()).contains("holds exactly these numbers: 3,375 steps"));
        shot(d, "detail");
        FakeHealthConnect.stored.remove("StepsRecord/" + w.get(0).id + "-s3");
        tap(d, "Check what's stored");
        assertTrue(all(d.getWindow().getDecorView()).contains("something different"));
        tap(d, "Remove");
        assertEquals(0, FakeHealthConnect.stored.size());
        assertEquals(Written.REMOVED, new Store(app).written().get(0).status);
        assertNotNull(find(d.getWindow().getDecorView(), "Take off this list"));
        assertNull(find(d.getWindow().getDecorView(), "Remove"));
    }

    @Test public void overlapAsksFirst() {
        MainActivity a = main();
        tap(a, "Write");
        dialog(AlertDialog.BUTTON_POSITIVE);
        tap(a, "Write");
        dialog(AlertDialog.BUTTON_POSITIVE);
        assertEquals(1, new Store(app).written().size());
        dialog(AlertDialog.BUTTON_NEGATIVE);
        assertEquals(1, new Store(app).written().size());
    }

    @Test public void futureAndVeryOldStartsAreRefused() {
        MainActivity a = main();
        long now = System.currentTimeMillis() / 1000;
        Preset p = Preset.defaults().get(0);
        a.write(p, now - 60);
        a.write(p, now - 40 * 86400L);
        assertEquals(0, new Store(app).written().size());
        a.write(p, now - 86400);
        idle();
        assertEquals(1, new Store(app).written().size());
    }

    @Test public void aFailedWriteShowsAndCanBeCleanedUp() {
        MainActivity a = main();
        Preset p = Preset.defaults().get(0);
        p.stages.get(1).minutes = 300;
        FakeHealthConnect.failAfterInserts = 1;
        a.write(p, System.currentTimeMillis() / 1000 - 400 * 60);
        idle();
        Written w = new Store(app).written().get(0);
        assertEquals(Written.FAILED, w.status);
        assertEquals(400, FakeHealthConnect.stored.size());
        a.remove(w);
        idle();
        assertEquals(0, FakeHealthConnect.stored.size());
    }

    @Test public void longTestsAreWrittenInBatchesAndRemoveAllClears() {
        MainActivity a = main();
        Preset p = Preset.defaults().get(1);
        p.stages.get(1).minutes = 700;
        p.sampleSeconds = 1;
        a.write(p, System.currentTimeMillis() / 1000 - 711 * 60);
        idle();
        assertEquals(710 * 3 + 1, FakeHealthConnect.stored.size());
        assertEquals(400, FakeHealthConnect.biggestBatch);
        tap(a, "Written");
        tap(a, "Remove all test data");
        dialog(AlertDialog.BUTTON_POSITIVE);
        assertEquals(0, FakeHealthConnect.stored.size());
    }

    @Test public void editingSavesAndShowsProblems() throws Exception {
        EditActivity e = Robolectric.buildActivity(EditActivity.class,
                new Intent().putExtra("id", "steady-run")).setup().get();
        idle();
        shot(e, "edit");
        EditText minutes = (EditText) byDescription(e.getWindow().getDecorView(), "Minutes");
        minutes.setText("");
        assertTrue(all(e.getWindow().getDecorView()).contains("Stage 1: minutes must be"));
        tap(e, "Save");
        assertFalse(e.isFinishing());
        minutes.setText("8");
        tap(e, "Make it a run");
        tap(e, "Save");
        assertTrue(e.isFinishing());
        Preset p = new Store(app).preset("steady-run");
        assertEquals(8, p.stages.get(0).minutes);
        assertTrue(p.stages.get(0).run);
        assertEquals(4, new Store(app).presets().size());
    }

    public static View byDescription(View v, String d) {
        if (d.contentEquals(v.getContentDescription() == null ? "" : v.getContentDescription())) return v;
        if (v instanceof ViewGroup) {
            for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) {
                View x = byDescription(((ViewGroup) v).getChildAt(i), d);
                if (x != null) return x;
            }
        }
        return null;
    }

    @Test public void asksForAccessBeforeAnythingElse() throws Exception {
        shadowOf(app).denyPermissions(Health.PERMISSIONS);
        MainActivity a = main();
        assertNotNull(find(a.getWindow().getDecorView(), "Allow access"));
        assertNull(find(a.getWindow().getDecorView(), "Write"));
        shot(a, "connect");
        tap(a, "Brisk walk");
        tap(a, "Write");
        assertEquals("Not connected yet", shadowOf((AlertDialog) ShadowDialog.getLatestDialog()).getTitle());
        a.onRequestPermissionsResult(1, new String[0], new int[0]);
        assertNotNull(find(a.getWindow().getDecorView(), "Open Health Connect"));
    }

    @Test public void aLiveTestLeftByAKilledAppIsMarkedStopped() {
        Written w = Writer.begin(Preset.defaults().get(0), 1000);
        w.status = Written.LIVE;
        w.minutesWritten = 3;
        new Store(app).saveWritten(w);
        main();
        assertEquals(Written.STOPPED, new Store(app).written().get(0).status);
    }

    @Test @Config(qualifiers = "+night") public void nightLooks() throws Exception {
        shot(main(), "main-night");
    }

    void pass(int seconds) {
        for (int i = 0; i < seconds; i += 10) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(10));
        }
    }

    @Test public void liveWritesEachMinuteAsItPassesThenTheSession() throws Exception {
        ServiceController<LiveService> c = Robolectric.buildService(LiveService.class,
                new Intent(LiveService.START).putExtra("preset", Preset.defaults().get(3).toJson().toString()));
        c.create().startCommand(0, 1);
        // Only the running clock moves in these tests, so the wall-clock start is put in the past.
        c.get().test.start -= 7200;
        idle();
        assertEquals(0, FakeHealthConnect.stored.size());
        pass(150);
        Written w = new Store(app).written().get(0);
        assertEquals(2, w.minutesWritten);
        assertEquals(6, FakeHealthConnect.stored.size());
        shot(main(), "live");
        c.get().onStartCommand(new Intent(LiveService.STOP), 0, 2);
        idle();
        w = new Store(app).written().get(0);
        assertEquals(Written.STOPPED, w.status);
        assertTrue(w.sessionWritten);
        assertEquals(7, FakeHealthConnect.stored.size());
        assertNull(LiveService.running);
        assertTrue(shadowOf(c.get()).isStoppedBySelf());
    }

    @Test public void liveRunsToTheEndAndRetriesAFailedMinute() {
        ServiceController<LiveService> c = Robolectric.buildService(LiveService.class,
                new Intent(LiveService.START).putExtra("preset", Preset.defaults().get(3).toJson().toString()));
        c.create().startCommand(0, 1);
        // Only the running clock moves in these tests, so the wall-clock start is put in the past.
        c.get().test.start -= 7200;
        FakeHealthConnect.failAfterInserts = 0;
        pass(70);
        assertEquals(0, FakeHealthConnect.stored.size());
        FakeHealthConnect.failAfterInserts = Integer.MAX_VALUE;
        pass(20 * 60);
        Written w = new Store(app).written().get(0);
        assertEquals(Written.DONE, w.status);
        assertEquals(20, w.minutesWritten);
        assertEquals(61, FakeHealthConnect.stored.size());
    }

    @Test public void aClockSetBackDoesNotCrashALiveTest() {
        ServiceController<LiveService> c = Robolectric.buildService(LiveService.class,
                new Intent(LiveService.START).putExtra("preset", Preset.defaults().get(3).toJson().toString()));
        c.create().startCommand(0, 1);
        c.get().test.start += 3600;
        pass(130);
        assertEquals(0, FakeHealthConnect.stored.size());
        c.get().test.start -= 7200;
        pass(30);
        assertEquals(6, FakeHealthConnect.stored.size());
    }

    @Test public void watchTestsWriteWithTheSameChoices() throws Exception {
        MainActivity a = main();
        assertNull(find(a.getWindow().getDecorView(), "Target heart rate (bpm)"));
        tap(a, "Hold");
        assertNotNull(find(a.getWindow().getDecorView(), "Hold 120 bpm, 10 min"));
        tap(a, "140");
        tap(a, "5");
        assertNotNull(find(a.getWindow().getDecorView(), "Hold 140 bpm, 5 min"));
        shot(a, "watch-hold");
        tap(a, "Write");
        dialog(AlertDialog.BUTTON_POSITIVE);
        Written w = new Store(app).written().get(0);
        assertEquals("Hold 140 bpm, 5 min", w.preset.name);
        assertEquals(5 * 3 + 1, FakeHealthConnect.stored.size());
        tap(a, "Quick");
        assertNull(find(a.getWindow().getDecorView(), "Minutes"));
        DetailActivity d = Robolectric.buildActivity(DetailActivity.class,
                new Intent().putExtra("id", w.id)).setup().get();
        idle();
        tap(d, "Check what's stored");
        String text = all(d.getWindow().getDecorView());
        assertTrue(text, text.contains("holds exactly these numbers: 600 steps and 300 heart"));
        assertTrue(text.contains("SIMULATED"));
    }

    // ---- The arrival check ----

    /** As Garmin Connect would leave it: its own package, a watch, and a sensor-style method. */
    static void garmin(String id, long start, int minutes, int count) {
        for (int kind = 0; kind < 3; kind++) {
            Metadata m = new Metadata.Builder().setClientRecordId(id)
                    .setDataOrigin(new DataOrigin.Builder().setPackageName(ArrivedActivity.GARMIN).build())
                    .setDevice(new Device.Builder().setManufacturer("Garmin").setModel("Instinct 3")
                            .setType(Device.DEVICE_TYPE_WATCH).build())
                    .setRecordingMethod(Metadata.RECORDING_METHOD_ACTIVELY_RECORDED).build();
            java.time.Instant a = java.time.Instant.ofEpochSecond(start), b = a.plusSeconds(minutes * 60L);
            android.health.connect.datatypes.Record r = kind == 0
                    ? new StepsRecord.Builder(m, a, b, count).build()
                    : kind == 1 ? new HeartRateRecord.Builder(m, a, b, Arrays.asList(
                            new HeartRateRecord.HeartRateSample(90, a),
                            new HeartRateRecord.HeartRateSample(110, a.plusSeconds(30)))).build()
                    : new ExerciseSessionRecord.Builder(m, a, b,
                            ExerciseSessionType.EXERCISE_SESSION_TYPE_WALKING).setTitle("Walk test").build();
            FakeHealthConnect.stored.put(r.getClass().getSimpleName() + "/" + id, r);
        }
    }

    ArrivedActivity arrived() {
        ArrivedActivity a = Robolectric.buildActivity(ArrivedActivity.class).setup().get();
        idle();
        return a;
    }

    @Test public void arrivalAsksOnlyWhenOpenedAndNeverWrites() throws Exception {
        MainActivity a = main();
        assertEquals(0, FakeHealthConnect.reads);
        assertNull(shadowOf(a).getLastRequestedPermission());
        tap(a, "Arrived");
        assertEquals(ArrivedActivity.class.getName(),
                shadowOf(a).getNextStartedActivity().getComponent().getClassName());
        ArrivedActivity x = arrived();
        assertEquals(0, FakeHealthConnect.reads);
        tap(x, "Allow reading");
        assertArrayEquals(Health.READ_PERMISSIONS,
                shadowOf(x).getLastRequestedPermission().requestedPermissions);
        x.onRequestPermissionsResult(1, new String[0], new int[0]);
        assertNotNull(find(x.getWindow().getDecorView(), "Open Health Connect"));
        shadowOf(app).grantPermissions(Health.READ_PERMISSIONS);
        x.onRequestPermissionsResult(1, new String[0], new int[0]);
        idle();
        assertNotNull(find(x.getWindow().getDecorView(), "Nothing from Garmin Connect"));
        assertEquals(0, FakeHealthConnect.stored.size());
    }

    @Test public void arrivalShowsEachSourceSeparately() throws Exception {
        shadowOf(app).grantPermissions(Health.READ_PERMISSIONS);
        long now = System.currentTimeMillis() / 1000;
        garmin("g1", now - 600, 2, 231);
        garmin("old", now - 3 * 3600, 2, 999);
        MainActivity a = main();
        a.write(Preset.watch(Preset.QUICK, 0, 0), now - 1200);
        idle();
        int before = FakeHealthConnect.stored.size();
        ArrivedActivity x = arrived();
        tap(x, "Last hour");
        String t = all(x.getWindow().getDecorView());
        assertTrue(t, t.contains("From Garmin Connect\n231\nSteps\n100\nbpm\nHeart rate\nNone\nDistance\n1\nWorkouts"));
        assertTrue(t, t.contains("231 steps in 1 entry\nMethod: Actively recorded\nDevice: Garmin Instinct 3, watch"));
        assertTrue(t, t.contains("220 steps in 2 entries\nMethod: Manual entry\nDevice: no device given"));
        assertTrue(t, t.contains("2 readings, 90 to 110, average 100.0 bpm"));
        assertFalse(t, t.contains("999"));
        tap(x, "Show entries");
        assertNotNull(find(x.getWindow().getDecorView(), "Hide entries"));
        shot(x, "arrived");
        tap(x, "24 hours");
        assertTrue(all(x.getWindow().getDecorView()).contains("1,230 steps in 2 entries"));
        assertEquals("the check changes nothing", before, FakeHealthConnect.stored.size());
        x.choose(true, now + 9999);
        assertEquals("Pick another time", shadowOf((AlertDialog) ShadowDialog.getLatestDialog()).getTitle());
        x.choose(false, now - 2 * 3600);
        idle();
        assertTrue(all(x.getWindow().getDecorView()).contains("999 steps in 1 entry"));
    }

    @Test public void arrivalReadsManyPagesAndPartialAccess() {
        shadowOf(app).grantPermissions(Health.READ_PERMISSIONS[0]);
        long now = System.currentTimeMillis() / 1000;
        for (int i = 0; i < 2500; i++) garmin("m" + i, now - 80000 + i * 10, 1, 1);
        ArrivedActivity x = arrived();
        tap(x, "24 hours");
        String t = all(x.getWindow().getDecorView());
        assertTrue(t, t.contains("2,500 steps in 2,500 entries"));
        assertTrue(t, t.contains("Heart rate\nNot allowed to read this."));
        assertTrue(t, t.contains("From Garmin Connect\n2,500\nSteps\nOff\nHeart rate"));
        tap(x, "Show entries");
        assertTrue(all(x.getWindow().getDecorView()).contains("newest 60 of 2,500"));
    }

    /** The real Health Connect stamps each record with the app that wrote it; the stand-in doesn't. */
    @Test public void arrivalMarksThisAppsOwnDataAsSimulated() {
        shadowOf(app).grantPermissions(Health.READ_PERMISSIONS);
        long at = System.currentTimeMillis() / 1000 - 600;
        Metadata m = new Metadata.Builder().setClientRecordId("own")
                .setDataOrigin(new DataOrigin.Builder().setPackageName(app.getPackageName()).build())
                .setRecordingMethod(Metadata.RECORDING_METHOD_MANUAL_ENTRY).build();
        FakeHealthConnect.stored.put("StepsRecord/own", new StepsRecord.Builder(m,
                java.time.Instant.ofEpochSecond(at), java.time.Instant.ofEpochSecond(at + 60), 110).build());
        ArrivedActivity x = arrived();
        tap(x, "Last hour");
        String t = all(x.getWindow().getDecorView());
        assertTrue(t, t.contains("Walk Simulator\nSIMULATED\n110 steps in 1 entry\nMethod: Manual entry"));
        assertTrue(t, t.contains("Nothing from Garmin Connect"));
    }

    static EditText nameBox() {
        View v = ShadowDialog.getLatestDialog().getWindow().getDecorView();
        return (EditText) byDescription(v, "Name of this test");
    }

    static String savedTitle() {
        for (android.health.connect.datatypes.Record r : FakeHealthConnect.stored.values()) {
            if (r instanceof ExerciseSessionRecord) return ((ExerciseSessionRecord) r).getTitle().toString();
        }
        return null;
    }

    @Test public void namingATestPreviewsAndSavesTheFullTitle() throws Exception {
        MainActivity a = main();
        tap(a, "Run");
        tap(a, "Write");
        View box = ShadowDialog.getLatestDialog().getWindow().getDecorView();
        assertEquals("Run, 10 min", nameBox().getText().toString());
        assertTrue(all(box).contains("Saved as \"Run, 10 min\""));
        nameBox().setText("");
        assertTrue(all(box).contains("Saved as \"Run, 10 min\""));
        nameBox().setText("Client sync 1");
        assertTrue(all(box).contains("Saved as \"Client sync 1\""));
        assertTrue(all(box), all(box).contains("Device: Garmin Forerunner 265"));
        dialogShot(a, "name");
        dialog(AlertDialog.BUTTON_POSITIVE);
        assertEquals("Client sync 1", savedTitle());
        Written w = new Store(app).written().get(0);
        assertEquals("Client sync 1", w.preset.name);
        DetailActivity d = Robolectric.buildActivity(DetailActivity.class,
                new Intent().putExtra("id", w.id)).setup().get();
        idle();
        assertTrue(all(d.getWindow().getDecorView()).contains(
                "Workout name: Client sync 1\nDevice: Garmin Forerunner 265"));
        // The saved tests themselves keep their names.
        assertEquals("Brisk walk", new Store(app).presets().get(0).name);
    }

    static void dialogShot(Activity a, String name) throws IOException {
        String dir = System.getProperty("shots");
        if (dir == null) return;
        View v = ShadowDialog.getLatestDialog().getWindow().getDecorView();
        int w = a.getResources().getDisplayMetrics().widthPixels;
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.AT_MOST));
        v.layout(0, 0, w, v.getMeasuredHeight());
        Bitmap b = Bitmap.createBitmap(w, v.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(0xFF888888);
        v.draw(c);
        try (OutputStream o = new FileOutputStream(new File(dir, name + ".png"))) {
            b.compress(Bitmap.CompressFormat.PNG, 100, o);
        }
    }

    @Test public void aLiveTestIsNamedBeforeItStarts() throws Exception {
        MainActivity a = main();
        tap(a, "Run live");
        assertNull(shadowOf(a).getNextStartedService());
        nameBox().setText("Live check");
        dialog(AlertDialog.BUTTON_POSITIVE);
        Intent i = shadowOf(a).getNextStartedService();
        assertEquals("Live check", Preset.fromJson(new org.json.JSONObject(i.getStringExtra("preset"))).name);
        ServiceController<LiveService> c = Robolectric.buildService(LiveService.class, i);
        c.create().startCommand(0, 1);
        c.get().test.start -= 7200;
        pass(130);
        assertEquals("Live check", savedTitle());
        assertEquals("Live check", new Store(app).written().get(0).title);
    }

    @Test public void listEntriesFromOlderVersionsKeepTheirTitle() throws Exception {
        Written w = Writer.begin(Preset.defaults().get(0), 1000);
        org.json.JSONObject o = w.toJson();
        o.remove("title");
        assertEquals("Simulated: Brisk walk", Written.fromJson(o).title);
    }

    // ---- The device ----

    /** Drops the screens opened so far, so that the next one is the only one. */
    static void forget(Activity a) {
        while (shadowOf(a).getNextStartedActivityForResult() != null) {}
        while (shadowOf(a).getNextStartedActivity() != null) {}
    }

    /** Taps Change, opens the picker, and leaves it on its first screen. */
    GearActivity picker(Activity from) {
        forget(from);
        tap(from, "Change");
        Intent i = shadowOf(from).getNextStartedActivityForResult().intent;
        assertEquals(GearActivity.class.getName(), i.getComponent().getClassName());
        GearActivity g = Robolectric.buildActivity(GearActivity.class, i).setup().get();
        idle();
        return g;
    }

    /** Hands the picker's answer back, as the phone does when it closes. */
    static void answer(Activity to, GearActivity g) {
        assertTrue(g.isFinishing());
        shadowOf(to).receiveResult(g.getIntent(), Activity.RESULT_OK, shadowOf(g).getResultIntent());
        idle();
    }

    @Test public void theChosenDeviceIsNamedInEveryEntry() throws Exception {
        MainActivity a = main();
        assertTrue(all(a.getWindow().getDecorView()).contains("Device\nGarmin Forerunner 265\nChange"));
        GearActivity g = picker(a);
        shot(g, "device");
        String t = all(g.getWindow().getDecorView());
        assertTrue(t, t.contains("Garmin Forerunner 265\nWatch\nChosen"));
        assertTrue(t, t.contains("Watch, no brand or model\nLike Garmin Connect's own entries"));
        tap(g, "Garmin Fenix 8");
        answer(a, g);
        assertNotNull(find(a.getWindow().getDecorView(), "Garmin Fenix 8"));
        tap(a, "Write");
        dialog(AlertDialog.BUTTON_POSITIVE);
        assertEquals(2 * 3 + 1, FakeHealthConnect.stored.size());
        for (android.health.connect.datatypes.Record r : FakeHealthConnect.stored.values()) {
            RecordsTest.namesDevice(new Gear(Gear.WATCH, "Garmin", "Fenix 8"), r);
            assertEquals(Metadata.RECORDING_METHOD_MANUAL_ENTRY, r.getMetadata().getRecordingMethod());
        }
        tap(a, "Written");
        assertTrue(all(a.getWindow().getDecorView()).contains("Garmin Fenix 8\nSimulated, in Health Connect"));
        shot(a, "written-device");
        // It is remembered.
        assertNotNull(find(main().getWindow().getDecorView(), "Garmin Fenix 8"));
    }

    @Test public void aPhoneWritesOnlySteps() throws Exception {
        MainActivity a = main();
        GearActivity g = picker(a);
        tap(g, "Phone");
        shot(g, "device-phone");
        tap(g, "This phone");
        answer(a, g);
        tap(a, "Walk");
        shot(a, "main-phone");
        String t = all(a.getWindow().getDecorView());
        assertTrue(t, t.contains("1,100\nSteps\nMinutes"));
        tap(a, "Write");
        t = all(ShadowDialog.getLatestDialog().getWindow().getDecorView());
        assertTrue(t, t.contains("10 min, 1,100 steps\nDevice: "));
        assertTrue(t, t.contains("A phone saves no workout"));
        dialog(AlertDialog.BUTTON_POSITIVE);
        assertEquals(10, FakeHealthConnect.stored.size());
        for (android.health.connect.datatypes.Record r : FakeHealthConnect.stored.values()) {
            assertTrue(r instanceof StepsRecord);
            assertEquals(Device.DEVICE_TYPE_PHONE, r.getMetadata().getDevice().getType());
        }
        DetailActivity d = Robolectric.buildActivity(DetailActivity.class,
                new Intent().putExtra("id", new Store(app).written().get(0).id)).setup().get();
        idle();
        tap(d, "Check what's stored");
        t = all(d.getWindow().getDecorView());
        assertTrue(t, t.contains("holds exactly these numbers: 1,100 steps."));
        shot(d, "detail-phone");
    }

    @Test public void aDeviceThatIsNotListedCanBeTyped() throws Exception {
        MainActivity a = main();
        GearActivity g = picker(a);
        tap(g, "Band");
        ((EditText) byDescription(g.getWindow().getDecorView(), "Brand")).setText("Garmin ");
        ((EditText) byDescription(g.getWindow().getDecorView(), "Model")).setText("CIRQA");
        tap(g, "Use this device");
        answer(a, g);
        assertEquals(new Gear(Gear.BAND, "Garmin", "CIRQA"), new Store(app).gear());
        assertNotNull(find(a.getWindow().getDecorView(), "Garmin CIRQA"));
        // Opened again, it is filled in for changing.
        g = picker(a);
        assertEquals("CIRQA", ((EditText) byDescription(g.getWindow().getDecorView(), "Model")).getText().toString());
        shot(g, "device-typed");
    }

    @Test public void aDayOfStepsGoesInForYesterday() throws Exception {
        MainActivity a = main();
        tap(a, "Day");
        shot(a, "main-day");
        assertNull(find(a.getWindow().getDecorView(), "Run live"));
        assertNull(find(a.getWindow().getDecorView(), "Minutes"));
        tap(a, "Write");
        dialogShot(a, "write-day");
        dialog(AlertDialog.BUTTON_POSITIVE);
        Written w = new Store(app).written().get(0);
        assertEquals(BaseActivity.yesterdayMorning(), w.start);
        assertEquals(Written.DONE, w.status);
        long steps = 0;
        for (android.health.connect.datatypes.Record r : FakeHealthConnect.stored.values()) {
            assertFalse(r instanceof ExerciseSessionRecord);
            if (r instanceof StepsRecord) steps += ((StepsRecord) r).getCount();
        }
        assertEquals(Plan.of(Preset.day()).totalSteps(720), steps);
        assertNull(savedTitle());
        DetailActivity d = Robolectric.buildActivity(DetailActivity.class,
                new Intent().putExtra("id", w.id)).setup().get();
        idle();
        tap(d, "Check what's stored");
        assertTrue(all(d.getWindow().getDecorView()).contains("holds exactly these numbers"));
        shot(d, "detail-day");
    }

    // ---- Changing what is written ----

    /** Opens a written test for changing, by way of its own screen. */
    TypedRunActivity editing(String id) {
        DetailActivity d = Robolectric.buildActivity(DetailActivity.class,
                new Intent().putExtra("id", id)).setup().get();
        idle();
        forget(d);
        tap(d, "Edit");
        Intent i = shadowOf(d).getNextStartedActivity();
        assertEquals(TypedRunActivity.class.getName(), i.getComponent().getClassName());
        TypedRunActivity e = Robolectric.buildActivity(TypedRunActivity.class, i).setup().get();
        idle();
        return e;
    }

    static void type(Activity a, String field, String value) {
        ((EditText) byDescription(a.getWindow().getDecorView(), field)).setText(value);
    }

    /** What Health Connect holds: steps, metres, heart rate readings, workouts. */
    static long[] sums() {
        long[] n = new long[4];
        double metres = 0;
        for (android.health.connect.datatypes.Record r : FakeHealthConnect.stored.values()) {
            if (r instanceof StepsRecord) n[0] += ((StepsRecord) r).getCount();
            if (r instanceof DistanceRecord) metres += ((DistanceRecord) r).getDistance().getInMeters();
            if (r instanceof HeartRateRecord) n[2] += ((HeartRateRecord) r).getSamples().size();
            if (r instanceof ExerciseSessionRecord) n[3]++;
        }
        n[1] = Math.round(metres);
        return n;
    }

    @Test public void aWrittenTestCanBeChangedInPlace() throws Exception {
        MainActivity a = main();
        a.write(Preset.defaults().get(0), System.currentTimeMillis() / 1000 - 2 * 86400);
        idle();
        Written w = new Store(app).written().get(0);
        Set<String> ids = new TreeSet<>(FakeHealthConnect.stored.keySet());
        TypedRunActivity e = editing(w.id);
        String t = all(e.getWindow().getDecorView());
        assertTrue(t, t.contains("Edit what's written") && t.contains("Saved as \"Brisk walk\""));
        assertEquals("3375", ((EditText) byDescription(e.getWindow().getDecorView(), "Steps")).getText().toString());
        assertEquals("2.53", ((EditText) byDescription(e.getWindow().getDecorView(), "Distance")).getText().toString());
        shot(e, "edit-written");
        type(e, "Name", "Lunch walk");
        type(e, "Steps", "4000");
        GearActivity g = picker(e);
        tap(g, "Garmin Venu 4");
        answer(e, g);
        tap(e, "Save changes");
        assertTrue(e.isFinishing());
        assertEquals("the same entries, not new ones", ids, new TreeSet<>(FakeHealthConnect.stored.keySet()));
        assertArrayEquals(new long[] {4000, 2531, 180, 1}, sums());
        assertEquals("Lunch walk", savedTitle());
        for (android.health.connect.datatypes.Record r : FakeHealthConnect.stored.values()) {
            assertEquals(1, r.getMetadata().getClientRecordVersion());
            RecordsTest.namesDevice(new Gear(Gear.WATCH, "Garmin", "Venu 4"), r);
        }
        assertEquals(1, new Store(app).written().size());
        Written n = new Store(app).written().get(0);
        assertEquals(Written.DONE, n.status);
        assertEquals(w.start, n.start);
        assertEquals("Lunch walk", n.title);
        DetailActivity d = Robolectric.buildActivity(DetailActivity.class,
                new Intent().putExtra("id", n.id)).setup().get();
        idle();
        tap(d, "Check what's stored");
        t = all(d.getWindow().getDecorView());
        assertTrue(t, t.contains("holds exactly these numbers: 4,000 steps and 180 heart"));
        shot(d, "detail-changed");
        // A second change goes over the first.
        e = editing(n.id);
        type(e, "Steps", "4100");
        tap(e, "Save changes");
        assertEquals(4100, sums()[0]);
        tap(d, "Remove");
        assertEquals(0, FakeHealthConnect.stored.size());
    }

    @Test public void aChangeLeavesNothingOfTheOldBehind() {
        MainActivity a = main();
        a.write(Preset.watch(Preset.RUN, 30, 0), System.currentTimeMillis() / 1000 - 86400);
        idle();
        assertEquals(91, FakeHealthConnect.stored.size());
        String id = new Store(app).written().get(0).id;
        TypedRunActivity e = editing(id);
        type(e, "Minutes", "20");
        tap(e, "Save changes");
        assertTrue(e.isFinishing());
        assertEquals("20 minutes, not 30", 61, FakeHealthConnect.stored.size());
        assertEquals(30 * 164, sums()[0]);
        e = editing(id);
        GearActivity g = picker(e);
        tap(g, "Phone");
        tap(g, "This phone");
        answer(e, g);
        assertTrue(all(e.getWindow().getDecorView()).contains("Phone, writes steps only."));
        tap(e, "Save changes");
        assertEquals("steps only", 20, FakeHealthConnect.stored.size());
        assertArrayEquals(new long[] {30 * 164, 0, 0, 0}, sums());
        a.remove(new Store(app).written().get(0));
        idle();
        assertEquals(0, FakeHealthConnect.stored.size());
    }

    @Test public void aChangeCanMoveATestButNotIntoTheFuture() {
        MainActivity a = main();
        long now = System.currentTimeMillis() / 1000;
        a.write(Preset.defaults().get(0), now - 3 * 86400);
        a.write(Preset.defaults().get(1), now - 5 * 86400);
        idle();
        Store store = new Store(app);
        Written w = store.written().get(0);
        TypedRunActivity e = editing(w.id);
        type(e, "Hours", "11");
        type(e, "Minutes", "0");
        assertFalse(e.isFinishing());
        // Five days ago plus eleven hours is still past, and nothing else is in the way.
        tap(e, "Save changes");
        assertTrue(e.isFinishing());
        assertEquals(11 * 3600, store.written().get(0).preset.totalSeconds());
        Written same = store.written().get(0);
        same.start = now - 3 * 86400 - 3600;
        store.saveWritten(same);
        e = editing(same.id);
        type(e, "Steps", "9000");
        tap(e, "Save changes");
        assertFalse("asks about the overlap first", e.isFinishing());
        dialog(AlertDialog.BUTTON_POSITIVE);
        assertTrue(e.isFinishing());
        same = store.written().get(0);
        same.start = now - 60;
        store.saveWritten(same);
        e = editing(same.id);
        tap(e, "Save changes");
        assertFalse(e.isFinishing());
        assertTrue(all(e.getWindow().getDecorView()).contains("It ends in the future."));
    }

    @Test public void aFailedChangeCanBeTriedAgain() {
        MainActivity a = main();
        a.write(Preset.defaults().get(0), System.currentTimeMillis() / 1000 - 86400);
        idle();
        TypedRunActivity e = editing(new Store(app).written().get(0).id);
        type(e, "Steps", "3500");
        FakeHealthConnect.failAfterInserts = 0;
        tap(e, "Save changes");
        assertFalse(e.isFinishing());
        assertEquals(Written.FAILED, new Store(app).written().get(0).status);
        assertEquals("the old numbers are still there", 3375, sums()[0]);
        FakeHealthConnect.failAfterInserts = Integer.MAX_VALUE;
        // Shorter on the second try: the last ten minutes of the first version have to go too.
        type(e, "Minutes", "20");
        tap(e, "Save changes");
        assertTrue(e.isFinishing());
        assertEquals(3500, sums()[0]);
        assertEquals(Written.DONE, new Store(app).written().get(0).status);
        assertEquals(61, FakeHealthConnect.stored.size());
    }

    /** As version 1.4 left them: "Test: " before the name, and no device. */
    @Test public void oldNamesAreChangedInOneTap() throws Exception {
        MainActivity a = main();
        long now = System.currentTimeMillis() / 1000;
        for (int i = 0; i < 3; i++) {
            Preset p = Preset.watch(Preset.WALK, 5, 0);
            p.name = "Walk " + i;
            a.write(p, now - (i + 1) * 86400);
            idle();
        }
        Store store = new Store(app);
        for (Written w : store.written()) {
            w.title = "Test: " + w.preset.name;
            store.saveWritten(w);
        }
        long[] before = sums();
        tap(a, "Written");
        String t = all(a.getWindow().getDecorView());
        assertTrue(t, t.contains("3 workouts have old names\n\"Test: Walk 0\"\nChange"));
        shot(a, "old-names");
        tap(a, "Change");
        dialog(AlertDialog.BUTTON_POSITIVE);
        assertArrayEquals(before, sums());
        Set<String> titles = new TreeSet<>();
        for (android.health.connect.datatypes.Record r : FakeHealthConnect.stored.values()) {
            RecordsTest.namesDevice(Gear.FIRST, r);
            if (r instanceof ExerciseSessionRecord) titles.add(((ExerciseSessionRecord) r).getTitle().toString());
        }
        assertEquals("[Walk 0, Walk 1, Walk 2]", titles.toString());
        for (Written w : store.written()) assertEquals(Written.DONE, w.status);
        assertFalse(all(a.getWindow().getDecorView()).contains("old names"));
    }

    @Test public void thePhonesOwnStepsAreRecognised() throws Exception {
        shadowOf(app).grantPermissions(Health.READ_PERMISSIONS);
        long at = System.currentTimeMillis() / 1000 - 600;
        String[] sources = {"android", "com.android.healthconnect.phone.jd5bdd37e1a8d3667a05d0abebfc4a89e"};
        for (String source : sources) {
            Metadata m = new Metadata.Builder()
                    .setDataOrigin(new DataOrigin.Builder().setPackageName(source).build())
                    .setDevice(new Device.Builder().setManufacturer("samsung").setModel("SM-S928B")
                            .setType(Device.DEVICE_TYPE_PHONE).build())
                    .setRecordingMethod(Metadata.RECORDING_METHOD_AUTOMATICALLY_RECORDED).build();
            FakeHealthConnect.stored.put("StepsRecord/" + source, new StepsRecord.Builder(m,
                    java.time.Instant.ofEpochSecond(at), java.time.Instant.ofEpochSecond(at + 60), 80).build());
        }
        ArrivedActivity x = arrived();
        tap(x, "Last hour");
        String t = all(x.getWindow().getDecorView());
        assertEquals(t, 3, t.split("Phone step counter \\(Android\\)", -1).length);
        assertTrue(t, t.contains("Method: Automatically recorded\nDevice: samsung SM-S928B, phone"));
        assertFalse(t, t.contains("com.android.healthconnect"));
        shot(x, "arrived-phone");
    }

    @Test public void theTabsLeadToEachOther() {
        MainActivity a = main();
        tap(a, "Arrived");
        assertEquals(ArrivedActivity.class.getName(), shadowOf(a).getNextStartedActivity().getComponent().getClassName());
        ArrivedActivity x = arrived();
        tap(x, "Written");
        Intent i = shadowOf(x).getNextStartedActivity();
        assertEquals(1, i.getIntExtra("tab", -1));
        assertTrue(x.isFinishing());
        a.onNewIntent(i);
        assertNotNull(find(a.getWindow().getDecorView(), "Written tests"));
        tap(a, "Tests", 1); // The first is the count on the page.
        assertNotNull(find(a.getWindow().getDecorView(), "Your tests"));
    }
}
