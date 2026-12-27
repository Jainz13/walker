package com.jainz.walksimulator.core;

import java.util.Random;

/** The outline of heart rate over a run: a quick rise, a slow climb with small waves, a short ease. */
public final class HeartCurve {
    private HeartCurve() {}

    /** Relative heights only; the caller fits them to the numbers it needs. */
    public static double[] shape(int points, int seed) {
        double[] shape = new double[points];
        Random r = new Random(seed);
        double a = r.nextDouble() * 6.28, b = r.nextDouble() * 6.28, noise = 0;
        for (int i = 0; i < points; i++) {
            double t = i / (double) Math.max(1, points - 1);
            noise = 0.7 * noise + 0.3 * (r.nextDouble() * 2 - 1);
            double s = 0.67 + 0.21 * (1 - Math.exp(-t / 0.05)) + 0.1 * t
                    + 0.018 * Math.sin(t * 19 + a) + 0.012 * Math.sin(t * 43 + b) + 0.02 * noise;
            if (t > 0.96) s -= (t - 0.96) * 2;
            shape[i] = s;
        }
        return shape;
    }

    /** The outline above, fitted to an average and a highest value. */
    public static int[] exact(int points, int seed, int average, int max) {
        return fit(shape(points, seed), average, max);
    }

    /** A shape as whole beats whose mean is exactly average and whose highest is exactly max. */
    public static int[] fit(double[] shape, int average, int max) {
        int points = shape.length;
        int peak = 0;
        double gap = 0;
        for (int i = 0; i < points; i++) if (shape[i] > shape[peak]) peak = i;
        for (double s : shape) gap += (shape[peak] - s) / points;
        int[] out = new int[points];
        long off = (long) average * points;
        for (int i = 0; i < points; i++) {
            double v = gap == 0 ? average : max - (max - average) * (shape[peak] - shape[i]) / gap;
            out[i] = i == peak ? max : (int) Math.max(LOWEST, Math.min(max, Math.round(v)));
            off -= out[i];
        }
        // Rounding leaves the sum a little off. Single beats, spread out, make up the difference.
        int stride = Math.max(1, points * 5 / 13);
        while (gcd(stride, points) != 1) stride++;
        for (int i = stride % points, idle = 0; off != 0 && idle < points; i = (i + stride) % points) {
            int step = off > 0 ? 1 : -1;
            boolean room = step > 0 ? out[i] < max : out[i] > LOWEST;
            if (i == peak || !room) {
                idle++;
                continue;
            }
            idle = 0;
            out[i] += step;
            off -= step;
        }
        return out;
    }

    private static final int LOWEST = 35;

    private static int gcd(int a, int b) {
        return b == 0 ? a : gcd(b, a % b);
    }
}
