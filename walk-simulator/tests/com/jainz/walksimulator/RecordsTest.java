package com.jainz.walksimulator;

import static org.junit.Assert.*;

import android.health.connect.datatypes.*;
import com.jainz.walksimulator.core.*;
import java.util.*;
import org.junit.Test;

/** Builds the real Android 14 Health Connect records, whose constructors check the values. */
public class RecordsTest {
    @Test public void recordsMatchThePlanAndAreMarkedAsManual() {
        for (int every : new int[] {1, 7, 10, 60}) {
            List<Preset> presets = Preset.defaults();
            presets.add(Preset.watch(Preset.QUICK, 0, 0));
            presets.add(Preset.watch(Preset.HOLD, 10, 140));
            for (Preset p : presets) {
                p.sampleSeconds = every;
                Written w = Writer.begin(p, 1_700_000_000L);
                Plan plan = Plan.of(p);
                w.minutesWritten = plan.minutes;
                List<android.health.connect.datatypes.Record> all =
                        Health.minuteRecords(w, plan, 0, plan.minutes);
                all.add(Health.sessionRecord(w));
                long steps = 0;
                double metres = 0;
                List<Integer> bpm = new ArrayList<Integer>();
                Set<String> ids = new HashSet<String>();
                for (android.health.connect.datatypes.Record r : all) {
                    assertEquals(Metadata.RECORDING_METHOD_MANUAL_ENTRY, r.getMetadata().getRecordingMethod());
                    assertNull(r.getMetadata().getDevice().getModel());
                    assertEquals(Device.DEVICE_TYPE_UNKNOWN, r.getMetadata().getDevice().getType());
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
                assertTrue(DetailActivity.compare(plan, w, steps, metres, bpm).contains("exactly"));
                assertTrue(DetailActivity.compare(plan, w, steps - 1, metres, bpm).contains("different"));
                ExerciseSessionRecord x = (ExerciseSessionRecord) all.get(all.size() - 1);
                assertEquals("Test: " + p.name, x.getTitle().toString());
                assertTrue(x.getNotes().toString().startsWith("Test data"));
                assertFalse(x.hasRoute());
                assertEquals(p.isHold() ? ExerciseSessionType.EXERCISE_SESSION_TYPE_OTHER_WORKOUT
                        : p.isRun() ? ExerciseSessionType.EXERCISE_SESSION_TYPE_RUNNING
                        : ExerciseSessionType.EXERCISE_SESSION_TYPE_WALKING, x.getExerciseType());
            }
        }
    }

    @Test public void noNameCanRemoveTheTestPrefix() {
        String[] names = {"", "   ", null, "\n\n\nRun", "\u202ERun", "\u2067Run\u2069", "\u0008\u0008\u0008\u0008\u0008\u0008Run",
            "Test: Run", "\u00A0", "\u2028Run", String.join("", Collections.nCopies(200, "Run ")), "Run \uD83C\uDFC3"};
        for (String n : names) {
            Preset p = Preset.watch(Preset.RUN, 5, 0);
            p.name = n;
            Written w = new Written();
            w.id = "x";
            w.preset = p;
            w.start = 1_700_000_000L;
            w.minutesWritten = 5;
            String t = ((ExerciseSessionRecord) Health.sessionRecord(w)).getTitle().toString();
            assertTrue(t, t.startsWith("Test: "));
            assertTrue(t, t.length() > "Test: ".length() && t.length() <= 66);
            assertFalse(t, t.matches("(?s).*[\\p{Cntrl}\\u202A-\\u202E\\u2066-\\u2069\\u2028].*"));
        }
        assertEquals("Test: unnamed", Titles.of(""));
        assertEquals("Test: Run", Titles.of("\n\nRun"));
        assertEquals("Test: Morning run", Titles.of(" Morning  run "));
    }
}
