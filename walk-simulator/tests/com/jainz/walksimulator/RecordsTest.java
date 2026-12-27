package com.jainz.walksimulator;

import static org.junit.Assert.*;

import android.health.connect.datatypes.*;
import com.jainz.walksimulator.core.*;
import java.util.*;
import org.junit.Test;

/** Builds the real Android 14 Health Connect records, whose constructors check the values. */
public class RecordsTest {
    static List<Gear> devices() {
        List<Gear> l = new ArrayList<Gear>();
        for (int i = 0; i < Gear.GROUPS.length; i++) l.addAll(Arrays.asList(Gear.group(i)));
        return l;
    }

    static void namesDevice(Gear g, android.health.connect.datatypes.Record r) {
        Device d = r.getMetadata().getDevice();
        int type = g.kind.equals(Gear.WATCH) ? Device.DEVICE_TYPE_WATCH
                : g.kind.equals(Gear.BAND) ? Device.DEVICE_TYPE_FITNESS_BAND
                : g.kind.equals(Gear.RING) ? Device.DEVICE_TYPE_RING
                : g.kind.equals(Gear.STRAP) ? Device.DEVICE_TYPE_CHEST_STRAP
                : g.kind.equals(Gear.PHONE) ? Device.DEVICE_TYPE_PHONE : Device.DEVICE_TYPE_UNKNOWN;
        assertEquals(g.name(), type, d.getType());
        assertEquals(g.maker.isEmpty() ? null : g.maker, d.getManufacturer());
        assertEquals(g.model.isEmpty() ? null : g.model, d.getModel());
    }

    @Test public void recordsMatchThePlanAndAreMarkedAsManual() {
        for (int every : new int[] {1, 7, 10, 60}) {
            List<Preset> presets = Preset.defaults();
            presets.add(Preset.watch(Preset.QUICK, 0, 0));
            presets.add(Preset.watch(Preset.HOLD, 10, 140));
            for (Preset one : presets) for (Gear g : devices()) {
                Preset p = one.from(g);
                p.sampleSeconds = every;
                Written w = Writer.begin(p, 1_700_000_000L);
                w.version = 3;
                Plan plan = Plan.of(p);
                w.minutesWritten = plan.minutes;
                List<android.health.connect.datatypes.Record> all =
                        Health.minuteRecords(w, plan, 0, plan.minutes);
                if (p.savesWorkout()) all.add(Health.sessionRecord(w));
                long steps = 0;
                double metres = 0;
                List<Integer> bpm = new ArrayList<Integer>();
                Set<String> ids = new HashSet<String>();
                for (android.health.connect.datatypes.Record r : all) {
                    assertEquals(Metadata.RECORDING_METHOD_MANUAL_ENTRY, r.getMetadata().getRecordingMethod());
                    assertEquals(3, r.getMetadata().getClientRecordVersion());
                    namesDevice(g, r);
                    assertTrue(ids.add(r.getMetadata().getClientRecordId()));
                    if (r instanceof StepsRecord) steps += ((StepsRecord) r).getCount();
                    if (r instanceof DistanceRecord) metres += ((DistanceRecord) r).getDistance().getInMeters();
                    if (r instanceof HeartRateRecord) {
                        for (HeartRateRecord.HeartRateSample s : ((HeartRateRecord) r).getSamples()) {
                            assertEquals(1_700_000_000L + (long) bpm.size() * every, s.getTime().getEpochSecond());
                            bpm.add((int) s.getBeatsPerMinute());
                        }
                    }
                }
                assertEquals(p.savesSteps() ? plan.totalSteps(plan.minutes) : 0, steps);
                assertEquals(p.savesDistance(), metres > 0);
                assertEquals(p.savesHeart(), !bpm.isEmpty());
                assertTrue(DetailActivity.compare(plan, w, steps, metres, bpm).contains("exactly"));
                assertTrue(DetailActivity.compare(plan, w, steps + 1, metres, bpm).contains("different"));
                if (!p.savesWorkout()) continue;
                ExerciseSessionRecord x = (ExerciseSessionRecord) all.get(all.size() - 1);
                assertEquals(p.name, x.getTitle().toString());
                assertTrue(x.getNotes().toString().startsWith("Test data"));
                assertFalse(x.hasRoute());
                assertEquals(p.isHold() ? ExerciseSessionType.EXERCISE_SESSION_TYPE_OTHER_WORKOUT
                        : p.isRun() ? ExerciseSessionType.EXERCISE_SESSION_TYPE_RUNNING
                        : ExerciseSessionType.EXERCISE_SESSION_TYPE_WALKING, x.getExerciseType());
            }
        }
    }

    @Test public void aPhoneSavesStepsAndNothingElse() {
        Preset p = Preset.day().from(new Gear(Gear.PHONE, "Samsung", "SM-S928B"));
        Written w = Writer.begin(p, 1_700_000_000L);
        Plan plan = Plan.of(p);
        int walked = 0;
        for (int s : plan.steps) if (s > 0) walked++;
        List<android.health.connect.datatypes.Record> all = Health.minuteRecords(w, plan, 0, plan.minutes);
        assertEquals("one entry for each minute with steps", walked, all.size());
        for (android.health.connect.datatypes.Record r : all) assertTrue(r instanceof StepsRecord);
    }

    @Test public void namesGoInAsTypedAndTheNoteStays() {
        String[] names = {"Morning 5 km", "Test: Run", "Run \uD83C\uDFC3", "Evening walk with J."};
        for (String n : names) {
            Preset p = Preset.watch(Preset.RUN, 5, 0);
            p.name = n;
            Written w = Writer.begin(p, 1_700_000_000L);
            w.minutesWritten = 5;
            ExerciseSessionRecord x = (ExerciseSessionRecord) Health.sessionRecord(w);
            assertEquals(n, x.getTitle().toString());
            assertEquals(n, w.title);
            assertEquals("Test data written by Walk Simulator. Not real exercise.", x.getNotes().toString());
        }
    }
}
