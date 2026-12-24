package com.jainz.walksimulator.core;

import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Everything that defines a test. The same preset always produces the same numbers. */
public final class Preset {
    public static final int MAX_TOTAL_MINUTES = 12 * 60;

    public String id = "";
    public String name = "";
    public final List<Stage> stages = new ArrayList<Stage>();

    /** Heart rate eases between stages, drifts up on long runs. Off = exact flat values. */
    public boolean natural = true;
    /** Beat-to-beat wobble in bpm, 0 = none. Seeded, so it repeats exactly. */
    public int variation = 0;
    public int seed = 1;
    public int sampleSeconds = 10;
    public boolean writeSession = true;
    public boolean writeDistance = true;

    public int restingHr = 65;
    public int maxHr = 185;
    /** VO2 max in ml/kg/min: a fitter person has a lower heart rate at the same pace. */
    public int fitness = 42;
    /**
     * Set for the tests that match the Garmin test app, whose simulated heart rate has its own
     * simple curve. Null for a person's own tests.
     */
    public String watchTest;
    public static final String QUICK = "quick";
    public static final String WALK = "walk";
    public static final String RUN = "run";
    public static final String HOLD = "hold";
    /** Beats either side of the target that count as on target, as on the watch. */
    public static final int BAND = 5;

    public int walkStepCm = 75;
    public int runStepCm = 100;

    public int totalMinutes() {
        int t = 0;
        for (Stage s : stages) t += s.minutes;
        return t;
    }

    public int runMinutes() {
        int t = 0;
        for (Stage s : stages) if (s.run) t += s.minutes;
        return t;
    }

    /** A test counts as a run when at least half of it is running. */
    public boolean isRun() {
        return runMinutes() * 2 >= totalMinutes() && runMinutes() > 0;
    }

    /** Set for a run typed with its totals, which decide everything that is written. */
    public TypedRun typed;

    /** How long the test lasts; only a typed run can end part way through a minute. */
    public int totalSeconds() {
        return typed != null ? typed.seconds : totalMinutes() * 60;
    }

    public boolean isHold() {
        return HOLD.equals(watchTest);
    }

    /** One of the watch's tests. Minutes are ignored for the 2-minute quick check. */
    public static Preset watch(String test, int minutes, int target) {
        Preset p = new Preset();
        p.id = "watch-" + test;
        p.watchTest = test;
        // Every value the watch would show is kept, so the two can be compared directly.
        p.sampleSeconds = 1;
        if (test.equals(QUICK)) {
            p.name = "Quick check";
            p.stages.add(new Stage(false, 2, 110, 0));
        } else if (test.equals(WALK)) {
            p.name = "Walk, " + minutes + " min";
            p.stages.add(new Stage(false, minutes, 110, 0));
        } else if (test.equals(RUN)) {
            p.name = "Run, " + minutes + " min";
            p.stages.add(new Stage(true, minutes, 164, 0));
        } else {
            p.name = "Hold " + target + " bpm, " + minutes + " min";
            p.stages.add(new Stage(false, minutes, 120, target));
        }
        return p;
    }

    public Stage stageAt(int minute) {
        int t = 0;
        for (Stage s : stages) {
            t += s.minutes;
            if (minute < t) return s;
        }
        return stages.get(stages.size() - 1);
    }

    /** Returns a plain-language problem, or null when the preset can be written. */
    public String problem() {
        if (typed != null) return typed.problem();
        if (name.trim().isEmpty()) return "Give the test a name.";
        if (stages.isEmpty()) return "Add at least one stage.";
        for (int i = 0; i < stages.size(); i++) {
            Stage s = stages.get(i);
            String at = "Stage " + (i + 1) + ": ";
            if (s.minutes < 1 || s.minutes > MAX_TOTAL_MINUTES) return at + "minutes must be 1 to 720.";
            if (s.cadence < 1 || s.cadence > 300) return at + "steps per minute must be 1 to 300.";
            if (s.targetHr != 0 && (s.targetHr < 30 || s.targetHr > 230))
                return at + "heart rate must be 30 to 230, or empty.";
        }
        if (totalMinutes() > MAX_TOTAL_MINUTES) return "A test can last 12 hours at most.";
        if (restingHr < 30 || restingHr > 120) return "Resting heart rate must be 30 to 120.";
        if (maxHr < 120 || maxHr > 230) return "Maximum heart rate must be 120 to 230.";
        if (fitness < 15 || fitness > 90) return "Fitness (VO2 max) must be 15 to 90.";
        if (walkStepCm < 20 || walkStepCm > 150) return "Walking step length must be 20 to 150 cm.";
        if (runStepCm < 20 || runStepCm > 250) return "Running step length must be 20 to 250 cm.";
        if (variation < 0 || variation > 15) return "Variation must be 0 to 15 bpm.";
        if (sampleSeconds < 1 || sampleSeconds > 60) return "Heart rate interval must be 1 to 60 seconds.";
        return null;
    }

    public JSONObject toJson() {
        try {
            JSONArray a = new JSONArray();
            for (Stage s : stages) {
                a.put(new JSONObject().put("run", s.run).put("minutes", s.minutes)
                        .put("cadence", s.cadence).put("targetHr", s.targetHr));
            }
            return new JSONObject().put("id", id).put("name", name).put("stages", a)
                    .put("natural", natural).put("variation", variation).put("seed", seed)
                    .put("sampleSeconds", sampleSeconds).put("writeSession", writeSession)
                    .put("writeDistance", writeDistance).put("restingHr", restingHr)
                    .put("maxHr", maxHr).put("fitness", fitness)
                    .putOpt("watchTest", watchTest)
                    .putOpt("typed", typed == null ? null : typed.toJson()).put("walkStepCm", walkStepCm).put("runStepCm", runStepCm);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    public static Preset fromJson(JSONObject o) throws JSONException {
        Preset p = new Preset();
        p.id = o.getString("id");
        p.name = o.getString("name");
        JSONArray a = o.getJSONArray("stages");
        for (int i = 0; i < a.length(); i++) {
            JSONObject s = a.getJSONObject(i);
            p.stages.add(new Stage(s.getBoolean("run"), s.getInt("minutes"),
                    s.getInt("cadence"), s.optInt("targetHr", 0)));
        }
        p.watchTest = o.has("watchTest") ? o.getString("watchTest") : null;
        p.typed = o.has("typed") ? TypedRun.fromJson(o.getJSONObject("typed")) : null;
        p.natural = o.optBoolean("natural", p.natural);
        p.variation = o.optInt("variation", p.variation);
        p.seed = o.optInt("seed", p.seed);
        p.sampleSeconds = o.optInt("sampleSeconds", p.sampleSeconds);
        p.writeSession = o.optBoolean("writeSession", p.writeSession);
        p.writeDistance = o.optBoolean("writeDistance", p.writeDistance);
        p.restingHr = o.optInt("restingHr", p.restingHr);
        p.maxHr = o.optInt("maxHr", p.maxHr);
        p.fitness = o.optInt("fitness", p.fitness);
        p.walkStepCm = o.optInt("walkStepCm", p.walkStepCm);
        p.runStepCm = o.optInt("runStepCm", p.runStepCm);
        return p;
    }

    public Preset copy() {
        try {
            return fromJson(new JSONObject(toJson().toString()));
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    public static List<Preset> defaults() {
        List<Preset> l = new ArrayList<Preset>();
        l.add(make("brisk-walk", "Brisk walk", new Stage(false, 5, 100, 0),
                new Stage(false, 20, 120, 0), new Stage(false, 5, 95, 0)));
        l.add(make("steady-run", "Steady run", new Stage(false, 5, 115, 0),
                new Stage(true, 20, 162, 0), new Stage(false, 5, 100, 0)));
        l.add(make("run-intervals", "Run intervals", new Stage(false, 5, 115, 0),
                new Stage(true, 3, 172, 0), new Stage(false, 2, 105, 0),
                new Stage(true, 3, 172, 0), new Stage(false, 2, 105, 0),
                new Stage(true, 3, 172, 0), new Stage(false, 5, 100, 0)));
        Preset exact = make("exact-check", "Exact numbers check",
                new Stage(false, 10, 100, 100), new Stage(true, 10, 160, 150));
        exact.natural = false;
        l.add(exact);
        return l;
    }

    private static Preset make(String id, String name, Stage... stages) {
        Preset p = new Preset();
        p.id = id;
        p.name = name;
        for (Stage s : stages) p.stages.add(s);
        return p;
    }
}
