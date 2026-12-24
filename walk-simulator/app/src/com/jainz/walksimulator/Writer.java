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

    static Written begin(Preset p, long start) {
        Written w = new Written();
        w.id = "wsim-" + System.currentTimeMillis();
        w.preset = p.copy();
        w.start = start;
        w.title = Titles.of(p.name);
        return w;
    }

    /** The written test that overlaps this time span, if any. */
    static Written overlapping(Store store, long start, long end) {
        for (Written w : store.written()) {
            if (w.status.equals(Written.REMOVED) || w.minutesWritten == 0) continue;
            if (w.start < end && start < w.end()) return w;
        }
        return null;
    }

    static void writeWhole(Context c, final Health health, final Written w, final Health.Done done) {
        final Store store = new Store(c);
        Plan plan = Plan.of(w.preset);
        // Saved as failed first, so a write cut off half way still shows and can be removed.
        w.minutesWritten = plan.minutes;
        w.sessionWritten = w.preset.writeSession;
        w.status = Written.FAILED;
        store.saveWritten(w);
        List<Record> records = Health.minuteRecords(w, plan, 0, plan.minutes);
        if (w.preset.writeSession) records.add(Health.sessionRecord(w));
        health.insert(records, new Health.Done() {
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
}
