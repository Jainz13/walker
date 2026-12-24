package com.jainz.walksimulator.demo;

import com.jainz.walksimulator.core.HeartCurve;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import org.json.JSONException;
import org.json.JSONObject;

/** One made-up entry of the demo log. It exists only inside this app. */
public final class DemoRun {
    public static final int LONGEST_NAME = 60;

    public String id = "";
    /** Shown exactly as typed. */
    public String name = "";
    public boolean run = true;
    public long start; // epoch second
    public int seconds;
    public int metres;
    public int steps;
    public int averageHr;
    public int maxHr;
    /** Decides the small ups and downs, so a run looks the same each time it is opened. */
    public int seed = 1;

    /** Seconds per kilometre. */
    public int pace() {
        return metres == 0 ? 0 : (int) Math.round(seconds * 1000.0 / metres);
    }

    public int cadence() {
        return seconds == 0 ? 0 : (int) Math.round(steps * 60.0 / seconds);
    }

    public String problem() {
        if (name.trim().isEmpty()) return "Give it a name.";
        if (metres < 100 || metres > 200_000) return "Distance must be 0.1 to 200 km.";
        if (seconds < 60 || seconds > 24 * 3600) return "Duration must be 1 minute to 24 hours.";
        if (steps < 1 || steps > 300_000) return "Steps must be 1 to 300,000.";
        if (averageHr < 50 || averageHr > 220) return "Average heart rate must be 50 to 220.";
        if (maxHr < averageHr || maxHr > 230) return "Highest heart rate must be at least the average, and 230 at most.";
        return null;
    }

    /**
     * A heart rate line whose highest point and average match the entry: a quick rise, a slow
     * climb with small waves, and a short ease at the end.
     */
    public int[] heartRate(int points) {
        double[] shape = HeartCurve.shape(points, seed);
        double top = 0, gap = 0;
        for (double s : shape) top = Math.max(top, s);
        for (double s : shape) gap += (top - s) / points;
        int[] out = new int[points];
        for (int i = 0; i < points; i++) {
            out[i] = (int) Math.max(45, Math.round(maxHr - (maxHr - averageHr) * (top - shape[i]) / gap));
        }
        return out;
    }

    /** Seconds for each kilometre, the last one often a part. They add up to the duration. */
    public int[] splits() {
        int n = (metres + 999) / 1000;
        double[] weight = new double[n];
        double all = 0;
        Random r = new Random(seed + 7);
        for (int i = 0; i < n; i++) {
            weight[i] = Math.min(1000, metres - i * 1000) * (1 + (r.nextDouble() - 0.5) * 0.09);
            all += weight[i];
        }
        int[] out = new int[n];
        double done = 0;
        int before = 0;
        for (int i = 0; i < n; i++) {
            done += weight[i];
            int upTo = i == n - 1 ? seconds : (int) Math.round(seconds * done / all);
            out[i] = upTo - before;
            before = upTo;
        }
        return out;
    }

    public static String clock(int seconds) {
        return seconds >= 3600
                ? String.format(Locale.US, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
                : String.format(Locale.US, "%d:%02d", seconds / 60, seconds % 60);
    }

    public JSONObject toJson() {
        try {
            return new JSONObject().put("id", id).put("name", name).put("run", run).put("start", start)
                    .put("seconds", seconds).put("metres", metres).put("steps", steps)
                    .put("averageHr", averageHr).put("maxHr", maxHr).put("seed", seed);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    public static DemoRun fromJson(JSONObject o) throws JSONException {
        DemoRun d = new DemoRun();
        d.id = o.getString("id");
        d.name = o.getString("name");
        d.run = o.getBoolean("run");
        d.start = o.getLong("start");
        d.seconds = o.getInt("seconds");
        d.metres = o.getInt("metres");
        d.steps = o.getInt("steps");
        d.averageHr = o.getInt("averageHr");
        d.maxHr = o.getInt("maxHr");
        d.seed = o.optInt("seed", 1);
        return d;
    }

    /** About three weeks of runs and walks, the newest yesterday. */
    public static List<DemoRun> samples(long now) {
        List<DemoRun> l = new ArrayList<DemoRun>();
        add(l, now, 1, 6, 12, "Morning run", true, 6240, 2061, 5610, 148, 166);
        add(l, now, 2, 18, 5, "Evening walk", false, 3410, 2418, 4580, 98, 114);
        add(l, now, 3, 5, 58, "Tempo run", true, 8050, 2392, 6820, 161, 179);
        add(l, now, 5, 6, 20, "Easy run", true, 5120, 1843, 4870, 139, 153);
        add(l, now, 6, 5, 41, "Long run", true, 14300, 5034, 13480, 151, 172);
        add(l, now, 8, 19, 2, "Walk after dinner", false, 2680, 1987, 3650, 94, 109);
        add(l, now, 9, 6, 8, "Morning run", true, 6480, 2170, 5890, 147, 165);
        add(l, now, 11, 18, 34, "Hill run", true, 7260, 2519, 7050, 158, 181);
        add(l, now, 13, 5, 49, "Long run", true, 12150, 4338, 11590, 149, 169);
        add(l, now, 15, 6, 15, "Easy run", true, 5010, 1836, 4850, 138, 151);
        add(l, now, 17, 17, 55, "Evening walk", false, 4120, 2905, 5530, 101, 118);
        add(l, now, 20, 6, 3, "5 km run", true, 5000, 1522, 4310, 164, 183);
        return l;
    }

    private static void add(List<DemoRun> l, long now, int daysAgo, int hour, int minute, String name,
            boolean run, int metres, int seconds, int steps, int average, int max) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(now * 1000);
        c.add(Calendar.DAY_OF_MONTH, -daysAgo);
        c.set(Calendar.HOUR_OF_DAY, hour);
        c.set(Calendar.MINUTE, minute);
        c.set(Calendar.SECOND, 0);
        DemoRun d = new DemoRun();
        d.id = "d" + now + "-" + l.size();
        d.name = name;
        d.run = run;
        d.start = c.getTimeInMillis() / 1000;
        d.seconds = seconds;
        d.metres = metres;
        d.steps = steps;
        d.averageHr = average;
        d.maxHr = max;
        d.seed = 31 * l.size() + 5;
        l.add(d);
    }
}
