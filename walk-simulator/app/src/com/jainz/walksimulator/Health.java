package com.jainz.walksimulator;

import android.content.Context;
import android.content.pm.PackageManager;
import android.health.connect.HealthConnectException;
import android.health.connect.HealthConnectManager;
import android.health.connect.HealthPermissions;
import android.health.connect.InsertRecordsResponse;
import android.health.connect.ReadRecordsRequestUsingFilters;
import android.health.connect.ReadRecordsRequestUsingIds;
import android.health.connect.ReadRecordsResponse;
import android.health.connect.RecordIdFilter;
import android.health.connect.TimeInstantRangeFilter;
import android.health.connect.datatypes.Device;
import android.health.connect.datatypes.DistanceRecord;
import android.health.connect.datatypes.ExerciseSessionRecord;
import android.health.connect.datatypes.ExerciseSessionType;
import android.health.connect.datatypes.HeartRateRecord;
import android.health.connect.datatypes.Metadata;
import android.health.connect.datatypes.Record;
import android.health.connect.datatypes.StepsRecord;
import android.health.connect.datatypes.units.Length;
import android.os.OutcomeReceiver;
import com.jainz.walksimulator.core.Gear;
import com.jainz.walksimulator.core.Plan;
import com.jainz.walksimulator.core.Titles;
import com.jainz.walksimulator.core.Written;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * All traffic with Health Connect. A record can name the phone or watch it stands in for, and
 * uses either manual entry or automatically recorded metadata depending on the toggle setting.
 * It always carries this app's own name as its source.
 */
class Health {
    static final String[] PERMISSIONS = {
        HealthPermissions.WRITE_STEPS, HealthPermissions.WRITE_HEART_RATE,
        HealthPermissions.WRITE_DISTANCE, HealthPermissions.WRITE_EXERCISE,
    };
    /** Asked for only on the "did it arrive" screen; writing tests never needs them. */
    static final String[] READ_PERMISSIONS = {
        HealthPermissions.READ_STEPS, HealthPermissions.READ_HEART_RATE,
        HealthPermissions.READ_DISTANCE, HealthPermissions.READ_EXERCISE,
    };
    private static final int BATCH = 400;
    private static final int PAGE = 1000;
    /** Enough for days of data; past this the screen says the list is cut. */
    static final int MOST = 10_000;

    /** Toggle for testing: false = manual entry (default), true = automatically recorded. */
    private static volatile boolean recordAsAutomatic = false;

    static void setRecordAsAutomatic(boolean automatic) {
        recordAsAutomatic = automatic;
    }

    static boolean isRecordAsAutomatic() {
        return recordAsAutomatic;
    }

    interface Done {
        void ok();

        void failed(String why);
    }

    interface Checked {
        /** What Health Connect holds for this test. */
        void read(long steps, int stepRecords, double metres, List<Integer> bpm);

        void failed(String why);
    }

    private final Context context;
    private final HealthConnectManager manager;

    Health(Context c) {
        this(c, c.getSystemService(HealthConnectManager.class));
    }

    Health(Context c, HealthConnectManager m) {
        context = c.getApplicationContext();
        manager = m;
    }

    boolean available() {
        return manager != null;
    }

    boolean allowed() {
        for (String p : PERMISSIONS) {
            if (context.checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) return false;
        }
        return true;
    }

    // ---- Building records ----

    private static Metadata metadata(Written w, String suffix) {
        return metadata(w, suffix, recordAsAutomatic);
    }

    private static Metadata metadata(Written w, String suffix, boolean automatic) {
        int method = automatic
                ? Metadata.RECORDING_METHOD_AUTOMATICALLY_RECORDED
                : Metadata.RECORDING_METHOD_MANUAL_ENTRY;
        Metadata.Builder b = new Metadata.Builder()
                .setClientRecordId(w.id + suffix)
                .setClientRecordVersion(w.version)
                .setRecordingMethod(method);
        Gear g = w.preset.gear;
        if (!g.kind.isEmpty()) {
            Device.Builder d = new Device.Builder().setType(type(g));
            if (!g.maker.isEmpty()) d.setManufacturer(g.maker);
            if (!g.model.isEmpty()) d.setModel(g.model);
            b.setDevice(d.build());
        }
        return b.build();
    }

    private static int type(Gear g) {
        if (g.kind.equals(Gear.WATCH)) return Device.DEVICE_TYPE_WATCH;
        if (g.kind.equals(Gear.BAND)) return Device.DEVICE_TYPE_FITNESS_BAND;
        if (g.kind.equals(Gear.RING)) return Device.DEVICE_TYPE_RING;
        if (g.kind.equals(Gear.STRAP)) return Device.DEVICE_TYPE_CHEST_STRAP;
        if (g.kind.equals(Gear.PHONE)) return Device.DEVICE_TYPE_PHONE;
        return Device.DEVICE_TYPE_UNKNOWN;
    }

    /** Steps, distance and heart rate for minutes [from, to), as far as its device has them. */
    static List<Record> minuteRecords(Written w, Plan plan, int from, int to) {
        return minuteRecords(w, plan, from, to, recordAsAutomatic);
    }

    static List<Record> minuteRecords(Written w, Plan plan, int from, int to, boolean automatic) {
        List<Record> out = new ArrayList<Record>();
        for (int m = from; m < to; m++) {
            Instant a = Instant.ofEpochSecond(w.start + m * 60L);
            Instant b = Instant.ofEpochSecond(w.start + plan.secondsAt(m + 1));
            if (w.preset.savesSteps() && plan.steps[m] > 0) {
                out.add(new StepsRecord.Builder(metadata(w, "-s" + m, automatic), a, b, plan.steps[m]).build());
            }
            if (w.preset.savesDistance() && plan.metres[m] > 0) {
                out.add(new DistanceRecord.Builder(metadata(w, "-d" + m, automatic), a, b,
                        Length.fromMeters(plan.metres[m])).build());
            }
            if (!w.preset.savesHeart()) continue;
            List<HeartRateRecord.HeartRateSample> samples =
                    new ArrayList<HeartRateRecord.HeartRateSample>();
            for (int i = plan.firstSample(m); i < plan.firstSample(m + 1); i++) {
                samples.add(new HeartRateRecord.HeartRateSample(plan.bpm[i],
                        Instant.ofEpochSecond(w.start + (long) i * w.preset.sampleSeconds)));
            }
            if (!samples.isEmpty()) {
                out.add(new HeartRateRecord.Builder(metadata(w, "-h" + m, automatic), a, b, samples).build());
            }
        }
        return out;
    }

    static Record sessionRecord(Written w) {
        return sessionRecord(w, recordAsAutomatic);
    }

    static Record sessionRecord(Written w, boolean automatic) {
        // The watch saves its heart rate test as cardio training, not as a walk or a run.
        int type = w.preset.isHold() ? ExerciseSessionType.EXERCISE_SESSION_TYPE_OTHER_WORKOUT
                : w.preset.isRun() ? ExerciseSessionType.EXERCISE_SESSION_TYPE_RUNNING
                : ExerciseSessionType.EXERCISE_SESSION_TYPE_WALKING;
        ExerciseSessionRecord.Builder b = new ExerciseSessionRecord.Builder(metadata(w, "-x", automatic),
                Instant.ofEpochSecond(w.start), Instant.ofEpochSecond(w.end()), type)
                .setNotes("Test data written by Walk Simulator. Not real exercise.");
        String title = Titles.of(w.preset.name);
        if (!title.isEmpty()) b.setTitle(title);
        return b.build();
    }

    // ---- Writing ----

    void insert(final List<Record> records, final Done done) {
        insertFrom(records, 0, done);
    }

    private void insertFrom(final List<Record> records, final int from, final Done done) {
        if (from >= records.size()) {
            done.ok();
            return;
        }
        final int to = Math.min(records.size(), from + BATCH);
        try {
            manager.insertRecords(new ArrayList<Record>(records.subList(from, to)),
                    context.getMainExecutor(),
                    new OutcomeReceiver<InsertRecordsResponse, HealthConnectException>() {
                        @Override public void onResult(InsertRecordsResponse r) {
                            insertFrom(records, to, done);
                        }

                        @Override public void onError(HealthConnectException e) {
                            done.failed(explain(e));
                        }
                    });
        } catch (RuntimeException e) {
            done.failed(explain(e));
        }
    }

    // ---- Removing ----

    /** Removes one test, including any part of it left by a write that failed half way. */
    void remove(Written w, Done done) {
        removeFrom(everything(w), 0, done);
    }

    /** The ids of all that a test may ever have had. */
    private static List<RecordIdFilter> everything(Written w) {
        List<RecordIdFilter> ids = new ArrayList<RecordIdFilter>();
        // An earlier version may have had more minutes, or a device that measured more.
        boolean changed = w.version > 0;
        for (int m = 0; m < Math.max(w.longest, w.preset.totalMinutes()); m++) {
            ids.add(RecordIdFilter.fromClientRecordId(StepsRecord.class, w.id + "-s" + m));
            ids.add(RecordIdFilter.fromClientRecordId(HeartRateRecord.class, w.id + "-h" + m));
            if (changed || w.preset.savesDistance()) {
                ids.add(RecordIdFilter.fromClientRecordId(DistanceRecord.class, w.id + "-d" + m));
            }
        }
        if (changed || w.preset.savesWorkout()) {
            ids.add(RecordIdFilter.fromClientRecordId(ExerciseSessionRecord.class, w.id + "-x"));
        }
        return ids;
    }

    /**
     * After a change: removes what the test had before and doesn't have now. had is null when
     * nobody can say what is there, because an earlier change was cut off.
     */
    void removeLeft(Written now, List<Record> had, List<Record> has, Done done) {
        List<RecordIdFilter> before = new ArrayList<RecordIdFilter>();
        if (had == null) before = everything(now);
        else for (Record r : had) {
            before.add(RecordIdFilter.fromClientRecordId(r.getClass(), r.getMetadata().getClientRecordId()));
        }
        Set<String> keep = new HashSet<String>();
        for (Record r : has) keep.add(r.getMetadata().getClientRecordId());
        List<RecordIdFilter> ids = new ArrayList<RecordIdFilter>();
        for (RecordIdFilter f : before) if (!keep.contains(f.getClientRecordId())) ids.add(f);
        removeFrom(ids, 0, done);
    }

    private void removeFrom(final List<RecordIdFilter> ids, final int from, final Done done) {
        if (from >= ids.size()) {
            done.ok();
            return;
        }
        final int to = Math.min(ids.size(), from + BATCH);
        try {
            manager.deleteRecords(new ArrayList<RecordIdFilter>(ids.subList(from, to)),
                    context.getMainExecutor(), new OutcomeReceiver<Void, HealthConnectException>() {
                        @Override public void onResult(Void v) {
                            removeFrom(ids, to, done);
                        }

                        @Override public void onError(HealthConnectException e) {
                            done.failed(explain(e));
                        }
                    });
        } catch (RuntimeException e) {
            done.failed(explain(e));
        }
    }

    /** Removes everything this app ever wrote. Health Connect never lets it touch other apps' data. */
    void removeAll(Done done) {
        List<Class<? extends Record>> types = new ArrayList<Class<? extends Record>>();
        types.add(StepsRecord.class);
        types.add(HeartRateRecord.class);
        types.add(DistanceRecord.class);
        types.add(ExerciseSessionRecord.class);
        removeType(types, 0, done);
    }

    private void removeType(final List<Class<? extends Record>> types, final int i, final Done done) {
        if (i >= types.size()) {
            done.ok();
            return;
        }
        try {
            manager.deleteRecords(types.get(i),
                    new TimeInstantRangeFilter.Builder().setStartTime(Instant.EPOCH)
                            .setEndTime(Instant.now().plusSeconds(86400)).build(),
                    context.getMainExecutor(), new OutcomeReceiver<Void, HealthConnectException>() {
                        @Override public void onResult(Void v) {
                            removeType(types, i + 1, done);
                        }

                        @Override public void onError(HealthConnectException e) {
                            done.failed(explain(e));
                        }
                    });
        } catch (RuntimeException e) {
            done.failed(explain(e));
        }
    }

    // ---- Reading back ----

    /** Reads this test's own records back, so they can be compared with the plan. */
    void check(final Written w, final Checked out) {
        final long[] steps = new long[1];
        final int[] count = new int[1];
        final double[] metres = new double[1];
        final List<Integer> bpm = new ArrayList<Integer>();
        readMinutes(StepsRecord.class, w, "-s", 0, new Each<StepsRecord>() {
            @Override void each(StepsRecord r) {
                steps[0] += r.getCount();
                count[0]++;
            }

            @Override void end() {
                readMinutes(HeartRateRecord.class, w, "-h", 0, new Each<HeartRateRecord>() {
                    @Override void each(HeartRateRecord r) {
                        for (HeartRateRecord.HeartRateSample s : r.getSamples()) {
                            bpm.add((int) s.getBeatsPerMinute());
                        }
                    }

                    @Override void end() {
                        if (!w.preset.savesDistance()) {
                            out.read(steps[0], count[0], 0, bpm);
                            return;
                        }
                        readMinutes(DistanceRecord.class, w, "-d", 0, new Each<DistanceRecord>() {
                            @Override void each(DistanceRecord r) {
                                metres[0] += r.getDistance().getInMeters();
                            }

                            @Override void end() {
                                out.read(steps[0], count[0], metres[0], bpm);
                            }

                            @Override void failed(String why) {
                                out.failed(why);
                            }
                        });
                    }

                    @Override void failed(String why) {
                        out.failed(why);
                    }
                });
            }

            @Override void failed(String why) {
                out.failed(why);
            }
        });
    }

    private abstract static class Each<T> {
        abstract void each(T record);

        abstract void end();

        abstract void failed(String why);
    }

    private <T extends Record> void readMinutes(final Class<T> type, final Written w,
            final String suffix, final int from, final Each<T> each) {
        if (from >= w.minutesWritten) {
            each.end();
            return;
        }
        final int to = Math.min(w.minutesWritten, from + BATCH);
        ReadRecordsRequestUsingIds.Builder<T> b = new ReadRecordsRequestUsingIds.Builder<T>(type);
        for (int m = from; m < to; m++) b.addClientRecordId(w.id + suffix + m);
        try {
            manager.readRecords(b.build(), context.getMainExecutor(),
                    new OutcomeReceiver<ReadRecordsResponse<T>, HealthConnectException>() {
                        @Override public void onResult(ReadRecordsResponse<T> r) {
                            for (T record : r.getRecords()) each.each(record);
                            readMinutes(type, w, suffix, to, each);
                        }

                        @Override public void onError(HealthConnectException e) {
                            each.failed(explain(e));
                        }
                    });
        } catch (RuntimeException e) {
            each.failed(explain(e));
        }
    }

    // ---- What other apps wrote ----

    interface Arrived {
        /** Entries of one kind, newest first. cut is true when there were too many to read. */
        void read(List<Entry> entries, boolean cut);

        void failed(String why);
    }

    boolean mayRead(int kind) {
        return context.checkSelfPermission(READ_PERMISSIONS[kind])
                == PackageManager.PERMISSION_GRANTED;
    }

    /** Everything of one kind that overlaps the time from..to, from every app. Read only. */
    void arrived(int kind, long from, long to, Arrived out) {
        switch (kind) {
            case Entry.STEPS:
                page(StepsRecord.class, from, to, -1, 0, new ArrayList<Entry>(), out);
                break;
            case Entry.HEART:
                page(HeartRateRecord.class, from, to, -1, 0, new ArrayList<Entry>(), out);
                break;
            case Entry.DISTANCE:
                page(DistanceRecord.class, from, to, -1, 0, new ArrayList<Entry>(), out);
                break;
            default:
                page(ExerciseSessionRecord.class, from, to, -1, 0, new ArrayList<Entry>(), out);
        }
    }

    private <T extends Record> void page(final Class<T> type, final long from, final long to,
            long token, final int seen, final List<Entry> found, final Arrived out) {
        ReadRecordsRequestUsingFilters.Builder<T> b =
                new ReadRecordsRequestUsingFilters.Builder<T>(type)
                        // Starts a day early to catch a long entry that began before the window.
                        .setTimeRangeFilter(new TimeInstantRangeFilter.Builder()
                                .setStartTime(Instant.ofEpochSecond(from - 86400))
                                .setEndTime(Instant.ofEpochSecond(to)).build())
                        .setPageSize(PAGE);
        // The order may be set only on the first page; the token carries it on.
        if (token == -1) b.setAscending(false);
        else b.setPageToken(token);
        try {
            manager.readRecords(b.build(), context.getMainExecutor(),
                    new OutcomeReceiver<ReadRecordsResponse<T>, HealthConnectException>() {
                        @Override public void onResult(ReadRecordsResponse<T> r) {
                            for (T record : r.getRecords()) {
                                Entry e = Entry.of(record, from, to);
                                if (e != null) found.add(e);
                            }
                            int total = seen + r.getRecords().size();
                            if (r.getNextPageToken() == -1) out.read(found, false);
                            else if (total >= MOST) out.read(found, true);
                            else page(type, from, to, r.getNextPageToken(), total, found, out);
                        }

                        @Override public void onError(HealthConnectException e) {
                            out.failed(explain(e));
                        }
                    });
        } catch (RuntimeException e) {
            out.failed(explain(e));
        }
    }

    private static String explain(Exception e) {
        if (e instanceof HealthConnectException) {
            switch (((HealthConnectException) e).getErrorCode()) {
                case HealthConnectException.ERROR_SECURITY:
                    return "Health Connect says this app isn't allowed. Check its access there.";
                case HealthConnectException.ERROR_RATE_LIMIT_EXCEEDED:
                    return "Health Connect is limiting how much can be written. Wait a while and try again.";
                case HealthConnectException.ERROR_DATA_SYNC_IN_PROGRESS:
                    return "Health Connect is busy syncing. Try again in a few minutes.";
                default:
                    break;
            }
        }
        if (e instanceof SecurityException) {
            return "Health Connect says this app isn't allowed. Check its access there.";
        }
        String m = e.getMessage();
        return "Health Connect reported a problem" + (m == null ? "." : ": " + m);
    }
}
