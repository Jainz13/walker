package com.jainz.walksimulator.core;

/** One part of a test: a number of minutes walking or running at a fixed pace. */
public final class Stage {
    public boolean run;
    public int minutes;
    /** Steps per minute. */
    public int cadence;
    /** Heart rate to settle at, or 0 to work it out from the effort. */
    public int targetHr;

    public Stage(boolean run, int minutes, int cadence, int targetHr) {
        this.run = run;
        this.minutes = minutes;
        this.cadence = cadence;
        this.targetHr = targetHr;
    }

    public Stage copy() {
        return new Stage(run, minutes, cadence, targetHr);
    }
}
