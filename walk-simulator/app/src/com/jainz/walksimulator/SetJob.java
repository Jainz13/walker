package com.jainz.walksimulator;

import android.content.Context;
import android.health.connect.datatypes.Record;
import com.jainz.walksimulator.core.Plan;
import com.jainz.walksimulator.core.TypedRun;
import com.jainz.walksimulator.core.Written;
import java.util.ArrayList;
import java.util.List;

/**
 * Writes or removes a whole set, one run after another. It belongs to the app and not to a
 * screen, so turning the phone or leaving the screen doesn't cut it off.
 *
 * A set is all or nothing: when one run fails, everything the set wrote is taken out again.
 */
final class SetJob {
    interface Watcher {
        void changed();
    }

    /** The job at work, or null. */
    static SetJob current;
    /** How the last job ended, for the screen to show. */
    static String result;
    static boolean resultGood;
    static Watcher watcher;

    String doing;
    int done;
    int total;

    private final Health health;
    private final Store store;
    private final List<Written> set = new ArrayList<Written>();
    private boolean replaced;

    private SetJob(Context c, Health h) {
        health = h;
        store = new Store(c);
    }

    /** Tests already written that share time with a run on the list. */
    static List<Written> overlapping(Store store, List<TypedRun> runs) {
        List<Written> l = new ArrayList<Written>();
        for (Written w : store.written()) {
            if (w.status.equals(Written.REMOVED)) continue;
            for (TypedRun d : runs) {
                if (w.start < d.end() && d.start < w.end()) {
                    l.add(w);
                    break;
                }
            }
        }
        return l;
    }

    /** The runs must have been checked. old is taken out first, so nothing is counted twice. */
    static void write(Context c, Health h, List<TypedRun> runs, List<Written> old) {
        if (current != null) return;
        SetJob j = new SetJob(c, h);
        String id = "set-" + System.currentTimeMillis();
        for (int i = 0; i < runs.size(); i++) {
            Written w = Writer.begin(runs.get(i).toPreset(), runs.get(i).start);
            w.id = "wsim-" + System.currentTimeMillis() + "-" + i;
            w.set = id;
            w.minutesWritten = w.preset.totalMinutes();
            w.sessionWritten = w.preset.savesWorkout();
            w.status = Written.FAILED;
            j.set.add(w);
        }
        current = j;
        j.clearOld(old, 0);
    }

    static void remove(Context c, Health h, List<Written> which) {
        if (current != null) return;
        SetJob j = new SetJob(c, h);
        current = j;
        j.set.addAll(which);
        j.removeNext(0);
    }

    private void step(String what, int at, int of) {
        doing = what;
        done = at;
        total = of;
        if (watcher != null) watcher.changed();
    }

    private void end(boolean good, String text) {
        current = null;
        resultGood = good;
        result = text;
        if (watcher != null) watcher.changed();
    }

    private static String runs(int n) {
        return n == 1 ? "1 run" : n + " runs";
    }

    // ---- Writing ----

    private void clearOld(final List<Written> old, final int i) {
        if (i == old.size()) {
            // On the list as unfinished from the start, so if the phone closes the app part way,
            // the set still shows and can be removed.
            store.saveWritten(set);
            writeNext(0);
            return;
        }
        step("Replacing", i, old.size());
        health.remove(old.get(i), new Health.Done() {
            @Override public void ok() {
                store.forgetWritten(old.get(i).id);
                replaced = true;
                clearOld(old, i + 1);
            }

            @Override public void failed(String why) {
                end(false, "Nothing new was written, because an older test couldn't be removed. " + why);
            }
        });
    }

    private void writeNext(final int i) {
        if (i == set.size()) {
            for (Written w : set) {
                w.status = Written.DONE;
                store.saveWritten(w);
            }
            checkNext(0, new ArrayList<String>());
            return;
        }
        step("Writing", i, set.size());
        final Written w = set.get(i);
        Health.Done next = new Health.Done() {
            @Override public void ok() {
                writeNext(i + 1);
            }

            @Override public void failed(String why) {
                // The runs after this one never started, so there is nothing of them to take out.
                for (int k = set.size() - 1; k > i; k--) store.forgetWritten(set.remove(k).id);
                undo(0, why);
            }
        };
        List<Record> records;
        try {
            Plan plan = Plan.of(w.preset);
            records = Health.minuteRecords(w, plan, 0, plan.minutes);
            if (w.preset.savesWorkout()) records.add(Health.sessionRecord(w));
        } catch (IllegalArgumentException e) {
            next.failed("Health Connect doesn't accept \"" + w.preset.name + "\": " + e.getMessage());
            return;
        }
        health.insert(records, next);
    }

    /** Takes out all of the set, the runs that went in whole and the one that didn't. */
    private void undo(final int i, final String why) {
        if (i == set.size()) {
            end(false, "Nothing was written. " + why
                    + (replaced ? " The older tests on those times are already removed." : ""));
            return;
        }
        step("Undoing", i, set.size());
        health.remove(set.get(i), new Health.Done() {
            @Override public void ok() {
                store.forgetWritten(set.get(i).id);
                undo(i + 1, why);
            }

            @Override public void failed(String undoWhy) {
                end(false, "Writing stopped, and part of the set may still be in Health Connect. "
                        + "Remove it below. " + why);
            }
        });
    }

    /** Reads each run back and compares it with what was typed. */
    private void checkNext(final int i, final List<String> wrong) {
        if (i == set.size()) {
            if (wrong.isEmpty()) {
                end(true, runs(set.size()) + " written. Read back, they hold exactly the numbers you typed.");
            } else {
                end(false, runs(set.size()) + " written, but these hold other numbers than you typed: "
                        + wrong.toString().replaceAll("[\\[\\]]", "") + ".");
            }
            return;
        }
        step("Checking", i, set.size());
        final Written w = set.get(i);
        health.check(w, new Health.Checked() {
            @Override public void read(long steps, int records, double metres, List<Integer> bpm) {
                if (!matches(w.preset.typed, steps, metres, bpm)) wrong.add(w.preset.name);
                checkNext(i + 1, wrong);
            }

            @Override public void failed(String why) {
                end(true, runs(set.size()) + " written. They couldn't be read back to check them. " + why);
            }
        });
    }

    /** What a device can't measure must not be there at all. */
    static boolean matches(TypedRun d, long steps, double metres, List<Integer> bpm) {
        long sum = 0;
        int top = 0;
        for (int b : bpm) {
            sum += b;
            top = Math.max(top, b);
        }
        return steps == (d.gear.steps() ? d.steps : 0)
                && Math.abs(metres - (d.gear.distance() ? d.metres : 0)) < 0.01
                && (d.gear.heart() ? !bpm.isEmpty() && sum == (long) d.averageHr * bpm.size()
                && top == d.maxHr : bpm.isEmpty());
    }

    // ---- Removing ----

    private void removeNext(final int i) {
        if (i == set.size()) {
            end(true, runs(set.size()) + " removed from Health Connect. Google Fit keeps its own copy "
                    + "of what it read, so look there too.");
            return;
        }
        step("Removing", i, set.size());
        health.remove(set.get(i), new Health.Done() {
            @Override public void ok() {
                store.forgetWritten(set.get(i).id);
                removeNext(i + 1);
            }

            @Override public void failed(String why) {
                end(false, i + " of " + runs(set.size()) + " removed. " + why
                        + " The rest are still listed below.");
            }
        });
    }
}
