package com.jainz.walksimulator.core;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import org.json.JSONException;
import org.json.JSONObject;

/** One run or walk of a set, as typed. What is written adds up to exactly these numbers. */
public final class TypedRun {
    public static final int DAYS_BACK = 30;

    public String id = "";
    public String name = "";
    public boolean run = true;
    public long start; // epoch second
    public int seconds;
    public int metres;
    public int steps;
    public int averageHr;
    public int maxHr;
    /** The device it is written as coming from. */
    public Gear gear = Gear.NONE;

    public long end() {
        return start + seconds;
    }

    /** Seconds per kilometre. */
    public int pace() {
        return metres == 0 ? 0 : (int) Math.round(seconds * 1000.0 / metres);
    }

    /** What is wrong with the numbers themselves, or null. */
    public String problem() {
        if (name.trim().isEmpty()) return "Give it a name.";
        if (seconds < 60 || seconds > 12 * 3600) return "Duration must be 1 minute to 12 hours.";
        if (metres < 10 || metres > 200_000) return "Distance must be 0.01 to 200 km.";
        int minutes = (seconds + 59) / 60;
        // 300 steps a minute is more than a sprint.
        if (steps < minutes || steps > seconds * 5) {
            return "Steps must be " + minutes + " to " + seconds * 5 + " for this duration.";
        }
        if (averageHr < 50 || averageHr > 220) return "Average heart rate must be 50 to 220.";
        if (maxHr < averageHr || maxHr > 230) {
            return "Highest heart rate must be from the average up to 230.";
        }
        return null;
    }

    /** What is wrong with when it is, or null. */
    public String problemWithTime(long now) {
        if (end() > now) return "It ends in the future.";
        if (start < now - DAYS_BACK * 86400L) return "It is more than " + DAYS_BACK + " days ago.";
        return null;
    }

    /** What is wrong with its place in the list or in time, or null. */
    public String problemIn(List<TypedRun> all, long now) {
        String p = problem();
        if (p == null) p = problemWithTime(now);
        if (p != null) return p;
        for (TypedRun o : all) {
            if (!o.id.equals(id) && o.start < end() && start < o.end()) return "It overlaps " + o.name + ".";
        }
        return null;
    }

    public Preset toPreset() {
        Preset p = new Preset();
        p.id = "typed-" + id;
        p.name = name;
        p.typed = copy();
        p.gear = gear;
        int minutes = (seconds + 59) / 60;
        p.stages.add(new Stage(run, minutes, Math.max(1, Math.round(steps * 60f / seconds)), averageHr));
        return p;
    }

    /** The numbers a written test holds now, for typing over. */
    public static TypedRun of(Written w) {
        Plan plan = Plan.of(w.preset);
        int n = w.minutesWritten;
        TypedRun d = new TypedRun();
        d.id = w.id;
        d.name = w.preset.name;
        d.run = w.preset.isRun();
        d.start = w.start;
        d.seconds = plan.secondsAt(n);
        d.metres = (int) Math.round(plan.totalMetres(n));
        d.steps = plan.totalSteps(n);
        d.averageHr = (int) Math.round(plan.averageHr(0, n));
        d.maxHr = plan.maxHr(n);
        d.gear = w.preset.gear;
        return d;
    }

    public boolean sameNumbers(TypedRun o) {
        return run == o.run && seconds == o.seconds && metres == o.metres && steps == o.steps
                && averageHr == o.averageHr && maxHr == o.maxHr;
    }

    /** The written test with these numbers. What wasn't typed over stays, its pattern too. */
    public Preset over(Written w) {
        TypedRun was = of(w);
        Preset p = w.preset.from(gear);
        p.name = name;
        if (sameNumbers(was)) return p;
        boolean heart = averageHr == was.averageHr && maxHr == was.maxHr;
        if (p.typed == null) {
            p.patternSeconds = was.seconds;
            p.ownHeart = heart;
        } else {
            p.ownHeart &= heart;
        }
        p.typed = copy();
        return p;
    }

    public JSONObject toJson() {
        try {
            return new JSONObject().put("id", id).put("name", name).put("run", run).put("start", start)
                    .put("seconds", seconds).put("metres", metres).put("steps", steps)
                    .put("averageHr", averageHr).put("maxHr", maxHr).put("gear", gear.toJson());
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    public static TypedRun fromJson(JSONObject o) throws JSONException {
        TypedRun d = new TypedRun();
        d.id = o.getString("id");
        d.name = o.getString("name");
        d.run = o.getBoolean("run");
        d.start = o.getLong("start");
        d.seconds = o.getInt("seconds");
        d.metres = o.getInt("metres");
        d.steps = o.getInt("steps");
        d.averageHr = o.getInt("averageHr");
        d.maxHr = o.getInt("maxHr");
        d.gear = Gear.fromJson(o.optJSONObject("gear"));
        return d;
    }

    public TypedRun copy() {
        try {
            return fromJson(toJson());
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    /** A copy on the nearest earlier day, at the same time, where it fits; else on the same day. */
    public TypedRun duplicate(List<TypedRun> all, String newId, long now) {
        TypedRun d = copy();
        d.id = newId;
        Calendar c = Calendar.getInstance();
        for (int back = 1; back < DAYS_BACK; back++) {
            c.setTimeInMillis(start * 1000);
            c.add(Calendar.DAY_OF_MONTH, -back);
            d.start = c.getTimeInMillis() / 1000;
            if (d.problemIn(all, now) == null) return d;
        }
        d.start = start;
        return d;
    }

    /** A new entry with everyday numbers: yesterday morning, 5 km. */
    public static TypedRun fresh(String id, long now) {
        return at(id, now, 1, 6, 30, "Run", true, 5000, 1800, 4900, 146, 165);
    }

    /** Eight runs and walks over the last two weeks. */
    public static List<TypedRun> readySet(long now) {
        List<TypedRun> l = new ArrayList<TypedRun>();
        l.add(at("r" + now + "-0", now, 1, 6, 10, "Morning run", true, 5200, 1716, 4700, 149, 168));
        l.add(at("r" + now + "-1", now, 2, 18, 20, "Evening walk", false, 3000, 2160, 4050, 99, 115));
        l.add(at("r" + now + "-2", now, 4, 5, 55, "Tempo run", true, 7000, 2100, 5950, 162, 180));
        l.add(at("r" + now + "-3", now, 5, 18, 5, "Afternoon walk", false, 2200, 1620, 3000, 96, 110));
        l.add(at("r" + now + "-4", now, 7, 5, 40, "Long run", true, 12000, 4320, 11500, 150, 171));
        l.add(at("r" + now + "-5", now, 9, 6, 15, "Easy run", true, 5000, 1850, 4850, 138, 152));
        l.add(at("r" + now + "-6", now, 11, 18, 30, "Hill run", true, 6400, 2240, 6200, 158, 182));
        l.add(at("r" + now + "-7", now, 13, 17, 50, "Evening walk", false, 4000, 2820, 5380, 101, 118));
        return l;
    }

    private static TypedRun at(String id, long now, int daysAgo, int hour, int minute, String name,
            boolean run, int metres, int seconds, int steps, int average, int max) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(now * 1000);
        c.add(Calendar.DAY_OF_MONTH, -daysAgo);
        c.set(Calendar.HOUR_OF_DAY, hour);
        c.set(Calendar.MINUTE, minute);
        c.set(Calendar.SECOND, 0);
        TypedRun d = new TypedRun();
        d.id = id;
        d.name = name;
        d.run = run;
        d.start = c.getTimeInMillis() / 1000;
        d.metres = metres;
        d.seconds = seconds;
        d.steps = steps;
        d.averageHr = average;
        d.maxHr = max;
        return d;
    }
}
