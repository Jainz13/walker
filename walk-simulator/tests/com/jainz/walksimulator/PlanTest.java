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
    }
}
