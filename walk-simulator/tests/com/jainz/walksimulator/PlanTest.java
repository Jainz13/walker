package com.jainz.walksimulator;

import static org.junit.Assert.*;

import com.jainz.walksimulator.core.*;
import java.util.*;
import org.junit.Test;

public class PlanTest {
    static Preset preset(Stage... s) {
        Preset p = new Preset();
        p.id = "t";
        p.name = "t";
        p.stages.addAll(Arrays.asList(s));
        return p;
    }

    @Test public void exactModeGivesFlatKnownNumbers() {
        Preset p = preset(new Stage(false, 10, 100, 100), new Stage(true, 10, 160, 150));
        p.natural = false;
        Plan x = Plan.of(p);
        assertEquals(2600, x.totalSteps(20));
        assertEquals(10 * 75 + 10 * 160, x.totalMetres(20), 1e-6);
        assertEquals(120, x.bpm.length);
        assertEquals(100, x.averageHr(0, 10), 0);
        assertEquals(150, x.averageHr(10, 20), 0);
        assertEquals(125, x.averageHr(0, 20), 0);
    }

    @Test public void rerunIsIdenticalEvenWithVariation() throws Exception {
        for (Preset p : Preset.defaults()) {
            p.variation = 4;
            Preset q = Preset.fromJson(new org.json.JSONObject(p.toJson().toString()));
            assertArrayEquals(Plan.of(p).bpm, Plan.of(q).bpm);
            assertArrayEquals(Plan.of(p).steps, Plan.of(q).steps);
        }
    }

    @Test public void runningHeartRateBehavesLikeRunning() {
        Preset run = preset(new Stage(true, 60, 162, 0), new Stage(false, 5, 100, 0));
        Preset walk = preset(new Stage(false, 60, 120, 0), new Stage(false, 5, 100, 0));
        Plan r = Plan.of(run), w = Plan.of(walk);
        System.out.println("run settles " + r.averageHr(5, 6) + " end " + r.averageHr(59, 60)
                + " 1 min after " + r.averageHr(60, 61) + "; walk settles " + w.averageHr(5, 6)
                + " end " + w.averageHr(59, 60));
        assertEquals(65, r.bpm[0]);
        assertTrue(r.averageHr(5, 6) > 140 && r.averageHr(5, 6) < 185);
        assertTrue(w.averageHr(5, 6) > 80 && w.averageHr(5, 6) < 125);
        assertTrue("creeps up on a long run", r.averageHr(59, 60) - r.averageHr(5, 6) > 5);
        assertEquals("walk stays level", w.averageHr(5, 6), w.averageHr(59, 60), 0.5);
        assertTrue("recovers gradually", r.averageHr(60, 61) > r.averageHr(64, 65) + 15);
        assertTrue(r.maxHr(65) <= run.maxHr);
    }

    @Test public void variationStaysInsideItsLimit() {
        Preset p = preset(new Stage(false, 60, 100, 120));
        p.natural = false;
        p.variation = 5;
        Plan x = Plan.of(p);
        assertTrue(x.minHr(60) >= 115 && x.maxHr(60) <= 125 && x.maxHr(60) > x.minHr(60));
    }

    @Test public void minutesCoverEverySampleOnceAtAnyInterval() {
        for (int every = 1; every <= 60; every++) {
            Preset p = preset(new Stage(true, 7, 160, 0));
            p.sampleSeconds = every;
            Plan x = Plan.of(p);
            assertEquals(x.bpm.length, x.firstSample(7));
            for (int m = 0; m < 7; m++) {
                assertTrue(x.firstSample(m + 1) > x.firstSample(m));
                assertTrue(x.firstSample(m) * every >= m * 60);
                assertTrue((x.firstSample(m + 1) - 1) * every < (m + 1) * 60);
            }
        }
    }

    @Test public void problemsAreCaught() {
        assertNotNull(preset().problem());
        assertNotNull(preset(new Stage(false, 0, 100, 0)).problem());
        assertNotNull(preset(new Stage(false, 5, 0, 0)).problem());
        assertNotNull(preset(new Stage(false, 5, 100, 20)).problem());
        assertNotNull(preset(new Stage(false, 721, 100, 0)).problem());
        assertNotNull(preset(new Stage(false, 536870911, 100, 0), new Stage(false, 536870911, 1, 0),
                new Stage(false, 536870911, 1, 0), new Stage(false, 536870911, 1, 0),
                new Stage(false, 536870911, 1, 0)).problem());
        for (Preset p : Preset.defaults()) assertNull(p.problem());
    }

    @Test public void csvHoldsEveryValue() {
        Preset p = Preset.defaults().get(3);
        Plan x = Plan.of(p);
        String[] lines = x.toCsv("id", 1_700_000_000L, 20, true).split("\n");
        assertEquals(1 + 1 + 20 + 20 + 120, lines.length);
        long steps = 0, hr = 0;
        for (String l : lines) {
            String[] c = l.split(",", -1);
            assertEquals(6, c.length);
            if (c[0].equals("steps")) steps += Long.parseLong(c[4]);
            if (c[0].equals("heart_rate")) hr += Long.parseLong(c[4]);
        }
        assertEquals(2600, steps);
        assertEquals(125 * 120, hr);
        assertTrue(lines[1].startsWith("exercise_session,id-x,2023-11-14T22:13:20Z,2023-11-14T22:33:20Z,running"));
    }

    @Test public void watchTestsMatchTheGarminAppsChoicesAndCurve() throws Exception {
        Plan q = Plan.of(Preset.watch(Preset.QUICK, 30, 0));
        assertEquals(2, q.minutes);
        assertEquals(220, q.totalSteps(2));
        Plan r = Plan.of(Preset.watch(Preset.RUN, 5, 0));
        assertEquals(820, r.totalSteps(5));
        assertEquals(82, r.bpm[0]);
        assertEquals(153, r.bpm[196]); // 152 plus the wobble's 1
        Plan h = Plan.of(Preset.watch(Preset.HOLD, 10, 130));
        assertEquals(600, h.bpm.length);
        assertTrue(h.percentOnTarget(10) > 80 && h.percentOnTarget(10) < 100);
        Preset back = Preset.fromJson(new org.json.JSONObject(h.preset.toJson().toString()));
        assertArrayEquals(h.bpm, Plan.of(back).bpm);
        for (String t : new String[] {Preset.QUICK, Preset.WALK, Preset.RUN, Preset.HOLD}) {
            for (int m : new int[] {5, 10, 20, 30}) assertNull(Preset.watch(t, m, 160).problem());
        }
        // For comparing with the Garmin app's own code, value by value.
        String out = System.getProperty("curves");
        if (out == null) return;
        try (java.io.PrintWriter w = new java.io.PrintWriter(out)) {
            String[] kinds = {Preset.QUICK, Preset.WALK, Preset.RUN, Preset.HOLD};
            for (int k = 0; k < 4; k++) for (int target = 100; target <= 160; target += 10) {
                Plan p = Plan.of(Preset.watch(kinds[k], 5, target));
                for (int i = 0; i < p.bpm.length; i++) {
                    w.println(k + " " + target + " " + i + " " + p.bpm[i] + " "
                            + (i % 60 == 0 ? p.totalSteps(i / 60) : -1));
                }
            }
        }
    }

    @Test public void testsSavedByVersionOneStillLoad() throws Exception {
        Preset p = Preset.fromJson(new org.json.JSONObject("{\"id\":\"a\",\"name\":\"Old\",\"stages\":"
                + "[{\"run\":true,\"minutes\":5,\"cadence\":160,\"targetHr\":0}]}"));
        assertNull(p.watchTest);
        assertNull(p.problem());
        assertEquals(Gear.NONE, p.gear);
        assertTrue(p.savesSteps() && p.savesDistance() && p.savesHeart() && p.savesWorkout());
    }

    @Test public void namesAreSavedAsTyped() {
        assertEquals("Morning 5 km", Titles.of("Morning 5 km"));
        assertEquals("Test: Run", Titles.of("Test: Run"));
        assertEquals("Run \uD83C\uDFC3", Titles.of("Run \uD83C\uDFC3"));
        assertEquals("Morning run", Titles.of(" Morning\n run "));
        assertEquals("Run", Titles.of("\u202ERun\u0008"));
        assertEquals("", Titles.of("  \u00A0"));
        assertEquals("", Titles.of(null));
        assertEquals(Titles.LONGEST, Titles.of(String.join("", Collections.nCopies(99, "x"))).length());
    }

    @Test public void aDeviceDecidesWhatIsSaved() throws Exception {
        Preset p = Preset.defaults().get(0);
        for (int i = 0; i < Gear.GROUPS.length; i++) {
            for (Gear g : Gear.group(i)) {
                Preset q = Preset.fromJson(new org.json.JSONObject(p.from(g).toJson().toString()));
                assertEquals(g, q.gear);
                boolean phone = g.kind.equals(Gear.PHONE), strap = g.kind.equals(Gear.STRAP);
                assertEquals(!strap, q.savesSteps());
                assertEquals(!strap && !phone, q.savesDistance());
                assertEquals(!phone, q.savesHeart());
                assertEquals(!phone, q.savesWorkout());
                assertFalse(g.name().isEmpty());
                // The numbers themselves never depend on the device.
                assertArrayEquals(Plan.of(p).steps, Plan.of(q).steps);
                String csv = Plan.of(q).toCsv("id", 1_700_000_000L, 30, q.savesWorkout());
                assertEquals(q.savesSteps(), csv.contains("\nsteps,"));
                assertEquals(q.savesDistance(), csv.contains("\ndistance,"));
                assertEquals(q.savesHeart(), csv.contains("\nheart_rate,"));
                assertEquals(q.savesWorkout(), csv.contains("\nexercise_session,"));
            }
        }
        assertEquals("Garmin", Gear.GROUPS[0]);
        assertEquals("Garmin Forerunner 265", Gear.group(0)[0].name());
        assertEquals("Watch, no brand or model", new Gear(Gear.WATCH, " ", "").name());
        assertEquals(Gear.NONE, Gear.fromJson(new org.json.JSONObject("{\"kind\":\"car\"}")));
    }

    @Test public void aDayIsMostlyStillWithAFewWalks() throws Exception {
        Preset p = Preset.watch(Preset.DAY, 5, 0);
        assertNull(p.problem());
        assertFalse(p.savesWorkout());
        Plan x = Plan.of(p);
        assertEquals(720, x.minutes);
        int still = 0;
        for (int s : x.steps) if (s == 0) still++;
        System.out.println("day: " + x.totalSteps(720) + " steps, " + still + " still minutes, heart "
                + x.minHr(720) + " to " + x.maxHr(720) + ", average " + x.averageHr(0, 720));
        assertTrue(still > 600);
        assertTrue(x.totalSteps(720) > 9000 && x.totalSteps(720) < 10_500);
        assertEquals(x.totalSteps(720) * 0.75, x.totalMetres(720), 1e-6);
        assertEquals(720, x.bpm.length);
        assertTrue(x.minHr(720) >= 60 && x.maxHr(720) <= 130 && x.maxHr(720) - x.minHr(720) > 20);
        assertArrayEquals(x.bpm, Plan.of(p.copy()).bpm);
        assertArrayEquals(x.steps, Plan.of(p.copy()).steps);
    }

    static List<Written> writtenTests() {
        List<Preset> l = Preset.defaults();
        for (String t : new String[] {Preset.QUICK, Preset.WALK, Preset.RUN, Preset.HOLD, Preset.DAY}) {
            l.add(Preset.watch(t, 10, 140));
        }
        for (TypedRun d : TypedRun.readySet(1_800_000_000L)) l.add(d.toPreset());
        List<Written> out = new ArrayList<Written>();
        for (Preset p : l) {
            Written w = new Written();
            w.id = "w" + out.size();
            w.preset = p;
            w.start = 1_800_000_000L;
            w.minutesWritten = p.totalMinutes();
            w.sessionWritten = p.savesWorkout();
            out.add(w);
        }
        return out;
    }

    @Test public void aNewNameDeviceOrDayLeavesTheNumbersAlone() {
        for (Written w : writtenTests()) {
            TypedRun d = TypedRun.of(w);
            d.name = "Lunch walk";
            d.gear = Gear.group(0)[4];
            d.start -= 86400;
            Preset p = d.over(w);
            assertEquals("Lunch walk", p.name);
            assertEquals(Gear.group(0)[4], p.gear);
            Plan before = Plan.of(w.preset), after = Plan.of(p);
            assertArrayEquals(before.steps, after.steps);
            assertArrayEquals(before.metres, after.metres, 0);
            assertArrayEquals(before.bpm, after.bpm);
            assertEquals(w.preset.isRun(), p.isRun());
            assertEquals(w.preset.isHold(), p.isHold());
        }
    }

    @Test public void totalsTypedOverATestComeOutExactly() throws Exception {
        Random r = new Random(9);
        for (Written w : writtenTests()) {
            for (int i = 0; i < 60; i++) {
                TypedRun d = TypedRun.of(w);
                if (i % 3 != 0) d.seconds = Math.min(12 * 3600, Math.max(120, d.seconds / 2 + r.nextInt(d.seconds)));
                int minutes = (d.seconds + 59) / 60;
                d.steps = Math.min(d.seconds * 5, Math.max(minutes, d.steps / 2 + r.nextInt(d.steps)));
                if (i % 2 == 0) d.metres = 100 + r.nextInt(20_000);
                d.averageHr = 70 + r.nextInt(100);
                d.maxHr = d.averageHr + 1 + r.nextInt(50);
                assertNull(d.problem());
                Preset p = Preset.fromJson(new org.json.JSONObject(d.over(w).toJson().toString()));
                assertNull(p.problem());
                Plan x = Plan.of(p);
                assertEquals(minutes, x.minutes);
                assertEquals(d.seconds, x.seconds);
                assertEquals(d.steps, x.totalSteps(minutes));
                assertEquals(d.metres, x.totalMetres(minutes), 0.001);
                assertEquals(w.id + " " + d.toJson(), d.averageHr, x.averageHr(0, minutes), 0);
                assertEquals(d.maxHr, x.maxHr(minutes));
                for (int s : x.steps) assertTrue(s >= 0);
                // Typed over once more, it starts from the numbers it has now.
                Written again = new Written();
                again.id = w.id;
                again.preset = p;
                again.start = w.start;
                again.minutesWritten = minutes;
                TypedRun e = TypedRun.of(again);
                assertTrue(e.sameNumbers(d));
                e.steps += 60;
                e.seconds += 30;
                Plan y = Plan.of(e.over(again));
                assertEquals(d.steps + 60, y.totalSteps(y.minutes));
                assertEquals(d.averageHr, y.averageHr(0, y.minutes), 0);
            }
        }
    }

    @Test public void aTestKeepsItsPatternUnderNewTotals() {
        for (Written w : writtenTests()) {
            if (w.preset.typed != null) continue;
            TypedRun d = TypedRun.of(w);
            d.steps *= 2;
            if (d.problem() != null) continue;
            Plan before = Plan.of(w.preset), after = Plan.of(d.over(w));
            for (int m = 0; m < before.minutes; m++) assertEquals(before.steps[m] * 2, after.steps[m], 1);
            assertArrayEquals("the heart rate wasn't touched", before.bpm, after.bpm);
            for (int m = 0; m < before.minutes; m++) {
                assertEquals(w.preset.runsAt(m), after.preset.runsAt(m));
            }
            // A longer test stretches it, a new average shifts it.
            d.seconds *= 2;
            if (d.problem() != null) continue;
            after = Plan.of(d.over(w));
            assertEquals(before.averageHr(0, before.minutes), after.averageHr(0, after.minutes), 1);
            assertEquals(before.maxHr(before.minutes), after.maxHr(after.minutes));
            d.averageHr--;
            assertEquals(d.averageHr, Plan.of(d.over(w)).averageHr(0, after.minutes), 0);
        }
    }

    @Test public void aTestStoppedEarlyIsChangedAsFarAsItGot() {
        Written w = writtenTests().get(2);
        w.minutesWritten = 9;
        TypedRun d = TypedRun.of(w);
        assertEquals(540, d.seconds);
        assertEquals(5 * 115 + 3 * 172 + 105, d.steps);
        d.steps += 10;
        Plan x = Plan.of(d.over(w));
        assertEquals(9, x.minutes);
        assertEquals(d.steps, x.totalSteps(9));
        assertEquals(172, x.steps[6], 3);
    }

    @Test public void onlyTitlesOfOlderVersionsCountAsOld() throws Exception {
        Written w = writtenTests().get(0);
        w.title = Titles.of(w.preset.name);
        assertFalse(w.hasOldTitle());
        w.title = "Test: Brisk walk";
        assertTrue(Written.fromJson(new org.json.JSONObject(w.toJson().toString())).hasOldTitle());
        w.preset.name = "Test: Brisk walk";
        assertFalse("typed that way", w.hasOldTitle());
        w.sessionWritten = false;
        w.title = "Test: other";
        assertFalse("nothing in Health Connect carries it", w.hasOldTitle());
    }
}
