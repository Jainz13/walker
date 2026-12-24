package com.jainz.walksimulator.core;

import java.time.Instant;
import java.util.Locale;
import java.util.Random;

/**
 * The exact numbers a preset produces, minute by minute. No clock and no unseeded
 * randomness, so a rerun of the same preset gives the same steps and heart rate.
 */
public final class Plan {
    public final Preset preset;
    /** Minutes, the last of them part of one when the test ends between two. */
    public final int minutes;
    public final int seconds;
    /** Steps in each minute. */
    public final int[] steps;
    /** Metres in each minute. */
    public final double[] metres;
    /** Heart rate samples; sample i is at i * preset.sampleSeconds from the start. */
    public final int[] bpm;

    private Plan(Preset p) {
        preset = p;
        minutes = p.totalMinutes();
        steps = new int[minutes];
        metres = new double[minutes];
        seconds = p.totalSeconds();
        if (p.typed != null) {
            // Shared out evenly by time; running totals keep the sums exact.
            for (int m = 0; m < minutes; m++) {
                double a = secondsAt(m) / (double) seconds, b = secondsAt(m + 1) / (double) seconds;
                steps[m] = (int) (Math.round(p.typed.steps * b) - Math.round(p.typed.steps * a));
                metres[m] = p.typed.metres * b - p.typed.metres * a;
            }
            bpm = HeartCurve.exact((seconds + p.sampleSeconds - 1) / p.sampleSeconds,
                    (int) (p.typed.start / 60 % 100_000), p.typed.averageHr, p.typed.maxHr);
            return;
        }
        for (int m = 0; m < minutes; m++) {
            Stage s = p.stageAt(m);
            steps[m] = s.cadence;
            metres[m] = s.cadence * (s.run ? p.runStepCm : p.walkStepCm) / 100.0;
        }
        bpm = p.watchTest != null ? watchHeartRate(p, minutes) : heartRate(p, minutes);
    }

    public static Plan of(Preset p) {
        return new Plan(p);
    }

    /**
     * Heart rate a stage settles at. Oxygen cost comes from the ACSM walking and running
     * equations on level ground, and heart rate reserve is taken as equal to VO2 reserve.
     */
    public static int settledHr(Preset p, Stage s) {
        if (s.targetHr > 0) return s.targetHr;
        double speed = s.cadence * (s.run ? p.runStepCm : p.walkStepCm) / 100.0; // m/min
        double vo2 = 3.5 + (s.run ? 0.2 : 0.1) * speed;
        double effort = (vo2 - 3.5) / (p.fitness - 3.5);
        effort = Math.max(0, Math.min(1, effort));
        return (int) Math.round(p.restingHr + effort * (p.maxHr - p.restingHr));
    }

    /** The Garmin test app's simulated heart rate, value for value (its SimSource). */
    private static int[] watchHeartRate(Preset p, int minutes) {
        int from = 78, to = 108, ramp = 120;
        if (p.watchTest.equals(Preset.RUN)) {
            from = 82;
            to = 152;
            ramp = 180;
        } else if (p.isHold()) {
            from = 80;
            to = p.stages.get(0).targetHr;
            ramp = 90;
        }
        int[] wobble = {0, 1, 2, 1, 0, -1, -2, -1};
        int[] out = new int[(minutes * 60 + p.sampleSeconds - 1) / p.sampleSeconds];
        for (int i = 0; i < out.length; i++) {
            int second = i * p.sampleSeconds;
            out[i] = from + (to - from) * Math.min(second, ramp) / ramp + wobble[second / 4 % 8];
        }
        return out;
    }

    /** Share of readings within 5 bpm of the target, in percent, for a heart rate test. */
    public int percentOnTarget(int upToMinute) {
        int n = firstSample(upToMinute), on = 0;
        int target = preset.stages.get(0).targetHr;
        for (int i = 0; i < n; i++) if (Math.abs(bpm[i] - target) <= Preset.BAND) on++;
        return n == 0 ? 0 : on * 100 / n;
    }

    private static int[] heartRate(Preset p, int minutes) {
        int seconds = minutes * 60;
        int[] out = new int[(seconds + p.sampleSeconds - 1) / p.sampleSeconds];
        double hr = p.restingHr;
        double ranSeconds = 0;
        double wobble = 0;
        Random random = new Random(p.seed);
        for (int t = 0, i = 0; t < seconds; t++) {
            Stage s = p.stageAt(t / 60);
            double target = settledHr(p, s);
            if (s.run) ranSeconds++;
            if (!p.natural) {
                hr = target;
            } else {
                // Running heart rate creeps up over a long effort: 1 bpm per 5 minutes
                // of running after the first 10, up to 10 bpm. Not when a rate was set.
                if (s.run && s.targetHr == 0) {
                    target += Math.min(10, Math.max(0, (ranSeconds - 600) / 300));
                    target = Math.min(target, p.maxHr);
                }
                // It climbs faster in a run than a walk, and recovers more slowly.
                double lag = target > hr ? (s.run ? 35 : 45) : 60;
                if (t > 0) hr += (target - hr) / lag;
            }
            if (t % p.sampleSeconds == 0) {
                if (p.variation > 0) {
                    wobble = 0.8 * wobble + 0.2 * (random.nextDouble() * 2 - 1) * p.variation * 3;
                    wobble = Math.max(-p.variation, Math.min(p.variation, wobble));
                }
                out[i++] = (int) Math.max(30, Math.min(230, Math.round(hr + wobble)));
            }
        }
        return out;
    }

    /** Seconds from the start to the start of a minute, or to the end of the test. */
    public int secondsAt(int minute) {
        return Math.min(minute * 60, seconds);
    }

    /** Index of the first sample at or after the start of a minute. */
    public int firstSample(int minute) {
        return Math.min(bpm.length, (minute * 60 + preset.sampleSeconds - 1) / preset.sampleSeconds);
    }

    public int totalSteps(int upToMinute) {
        int t = 0;
        for (int m = 0; m < upToMinute; m++) t += steps[m];
        return t;
    }

    public double totalMetres(int upToMinute) {
        double t = 0;
        for (int m = 0; m < upToMinute; m++) t += metres[m];
        return t;
    }

    /** Mean of the samples in [fromMinute, toMinute), or 0 when there are none. */
    public double averageHr(int fromMinute, int toMinute) {
        int a = firstSample(fromMinute), b = firstSample(toMinute);
        long t = 0;
        for (int i = a; i < b; i++) t += bpm[i];
        return b > a ? (double) t / (b - a) : 0;
    }

    public int minHr(int upToMinute) {
        int v = Integer.MAX_VALUE;
        for (int i = 0; i < firstSample(upToMinute); i++) v = Math.min(v, bpm[i]);
        return v == Integer.MAX_VALUE ? 0 : v;
    }

    public int maxHr(int upToMinute) {
        int v = 0;
        for (int i = 0; i < firstSample(upToMinute); i++) v = Math.max(v, bpm[i]);
        return v;
    }

    /** Every value written, one line each, for comparing with another app's results. */
    public String toCsv(String testId, long startEpochSecond, int upToMinute, boolean session) {
        StringBuilder b = new StringBuilder("type,record_id,start_utc,end_utc,value,unit\n");
        if (session) {
            line(b, "exercise_session", testId + "-x", startEpochSecond,
                    startEpochSecond + secondsAt(upToMinute), preset.isHold() ? "workout" : preset.isRun() ? "running" : "walking", "");
        }
        for (int m = 0; m < upToMinute; m++) {
            long s = startEpochSecond + m * 60L;
            line(b, "steps", testId + "-s" + m, s, startEpochSecond + secondsAt(m + 1), String.valueOf(steps[m]), "steps");
        }
        if (preset.writeDistance) {
            for (int m = 0; m < upToMinute; m++) {
                long s = startEpochSecond + m * 60L;
                line(b, "distance", testId + "-d" + m, s, startEpochSecond + secondsAt(m + 1),
                        String.format(Locale.US, "%.2f", metres[m]), "m");
            }
        }
        for (int m = 0; m < upToMinute; m++) {
            for (int i = firstSample(m); i < firstSample(m + 1); i++) {
                long at = startEpochSecond + (long) i * preset.sampleSeconds;
                line(b, "heart_rate", testId + "-h" + m, at, at, String.valueOf(bpm[i]), "bpm");
            }
        }
        return b.toString();
    }

    private static void line(StringBuilder b, String type, String id, long start, long end,
            String value, String unit) {
        b.append(type).append(',').append(id).append(',').append(Instant.ofEpochSecond(start))
                .append(',').append(Instant.ofEpochSecond(end)).append(',').append(value)
                .append(',').append(unit).append('\n');
    }
}
