package com.jainz.walksimulator;

import android.content.Context;
import android.health.connect.datatypes.Record;
import com.jainz.walksimulator.core.Plan;
import com.jainz.walksimulator.core.Preset;
import com.jainz.walksimulator.core.Titles;
import com.jainz.walksimulator.core.Written;
import java.util.List;

/** Puts a whole finished test into Health Connect and keeps the list of written tests true. */
final class Writer {
    private Writer() {}

    private static long lastId;

    /** Never the same twice, also for two tests within a millisecond. */
    private static synchronized String newId() {
        lastId = Math.max(lastId + 1, System.currentTimeMillis());
        return "wsim-" + lastId;
    }

    static Written begin(Preset p, long start) {
        Written w = new Written();
        w.id = newId();
        w.preset = p.copy();
        w.start = start;
        w.title = Titles.of(p.name);
        return w;
    }

    /** The written test that overlaps this time span, if any. */
    static Written overlapping(Store store, long start, long end) {
        return overlapping(store, start, end, "");
    }

    /** The same, leaving out the test with this id. */
    static Written overlapping(Store store, long start, long end, String but) {
        for (Written w : store.written()) {
            if (w.status.equals(Written.REMOVED) || w.minutesWritten == 0 || w.id.equals(but)) continue;
            if (w.start < end && start < w.end()) return w;
        }
        return null;
    }

    /** Everything a test has in Health Connect. */
    private static List<Record> records(Written w) {
        List<Record> l = Health.minuteRecords(w, Plan.of(w.preset), 0, w.minutesWritten);
        if (w.sessionWritten) l.add(Health.sessionRecord(w));
        return l;
    }

    static void writeWhole(Context c, final Health health, final Written w, final Health.Done done) {
        final Store store = new Store(c);
        // Saved as failed first, so a write cut off half way still shows and can be removed.
        w.minutesWritten = w.preset.totalMinutes();
        w.sessionWritten = w.preset.savesWorkout();
        w.status = Written.FAILED;
        store.saveWritten(w);
        health.insert(records(w), new Health.Done() {
            @Override public void ok() {
                w.status = Written.DONE;
                store.saveWritten(w);
                done.ok();
            }

            @Override public void failed(String why) {
                done.failed(why);
            }
        });
    }

    /**
     * Changes a test that was already written. Its entries keep their ids and get a higher version,
     * so Health Connect and the apps that read it see the same walk changed, not a second one.
     */
    static void change(Context c, final Health health, Written old, Preset p, long start,
            final Health.Done done) {
        final Store store = new Store(c);
        final Written w = new Written();
        w.id = old.id;
        w.set = old.set;
        w.version = old.version + 1;
        w.preset = p.copy();
        w.start = start;
        w.title = Titles.of(p.name);
        int whole = p.totalMinutes();
        // A test that was stopped early stays as long as it got, unless its numbers were typed over.
        boolean stopped = old.status.equals(Written.STOPPED) && p.typed == null;
        w.minutesWritten = stopped ? Math.min(old.minutesWritten, whole) : whole;
        w.sessionWritten = p.savesWorkout();
        w.longest = Math.max(old.longest, Math.max(old.preset.totalMinutes(), whole));
        final String status = stopped ? Written.STOPPED : Written.DONE;
        final List<Record> had;
        final List<Record> has;
        try {
            had = old.status.equals(Written.FAILED) ? null : records(old);
            has = records(w);
        } catch (IllegalArgumentException e) {
            done.failed("Health Connect doesn't accept these numbers: " + e.getMessage());
            return;
        }
        // On the list as unfinished until all of it went through.
        w.status = Written.FAILED;
        store.saveWritten(w);
        health.insert(has, new Health.Done() {
            @Override public void ok() {
                health.removeLeft(w, had, has, new Health.Done() {
                    @Override public void ok() {
                        w.status = status;
                        store.saveWritten(w);
                        done.ok();
                    }

                    @Override public void failed(String why) {
                        done.failed(why);
                    }
                });
            }

            @Override public void failed(String why) {
                done.failed(why);
            }
        });
    }
}
