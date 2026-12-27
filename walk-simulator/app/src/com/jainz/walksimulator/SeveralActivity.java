package com.jainz.walksimulator;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import com.jainz.walksimulator.core.Gear;
import com.jainz.walksimulator.core.TypedRun;
import com.jainz.walksimulator.core.Written;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** A typed list of runs and walks that goes into Health Connect, or out of it, in one tap. */
public class SeveralActivity extends BaseActivity implements SetJob.Watcher {
    private Ui.Frame frame;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        frame = Ui.frame(this);
    }

    @Override protected void onResume() {
        super.onResume();
        SetJob.watcher = this;
        render();
    }

    @Override protected void onPause() {
        if (SetJob.watcher == this) SetJob.watcher = null;
        super.onPause();
    }

    @Override public void changed() {
        render();
    }

    private static long now() {
        return System.currentTimeMillis() / 1000;
    }

    @Override void render() {
        int at = frame.scroll.getScrollY();
        frame.clear();
        LinearLayout f = frame.field;
        Ui.tag(Ui.fieldTitle(frame, "Several runs", 24), true);
        if (SetJob.current != null) {
            working(f, SetJob.current);
            return;
        }
        final List<TypedRun> runs = store.typed();
        if (runs.isEmpty()) empty(f);
        else summary(f, runs);
        if (SetJob.result != null) {
            Ui.above(Ui.line(f, SetJob.result,
                    SetJob.resultGood ? R.color.on_field : R.color.field_heart), 16);
        }
        sets();
        if (!runs.isEmpty()) {
            LinearLayout h = Ui.headingWith(frame.page, "Your list");
            Ui.button(h, "Add a run", false, adder());
            for (TypedRun d : runs) entry(d, runs);
            Ui.above(Ui.button(frame.page, "Start the list over", false, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    startOver(runs.size());
                }
            }), 20);
        }
        frame.scroll.setScrollY(at);
    }

    private void working(LinearLayout f, SetJob j) {
        LinearLayout big = Ui.row(f);
        big.setGravity(Gravity.BOTTOM);
        Ui.above(big, 14);
        Ui.figure(big, String.valueOf(j.done), 72, R.color.on_field);
        TextView of = Ui.text(big, "of " + j.total, 20, R.color.field_soft, false);
        ((LinearLayout.LayoutParams) of.getLayoutParams()).setMarginStart(Ui.dp(this, 8));
        of.setPadding(0, 0, 0, Ui.dp(this, 8));
        Ui.line(f, j.doing + ". Keep the app open.", R.color.field_soft);
        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(j.total);
        bar.setProgress(j.done);
        bar.setProgressTintList(ColorStateList.valueOf(getColor(R.color.on_field)));
        bar.setProgressBackgroundTintList(ColorStateList.valueOf(getColor(R.color.field_soft)));
        f.addView(bar, new LinearLayout.LayoutParams(-1, -2));
        Ui.above(bar, 14);
    }

    private void empty(LinearLayout f) {
        Ui.line(f, "List runs and walks with their dates and numbers, then write them all in one tap.",
                R.color.field_soft);
        TextView ready = Ui.fieldButton(f, "Load a ready set", true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                load();
            }
        });
        Ui.wide(ready);
        Ui.above(ready, 20);
        TextView own = Ui.fieldButton(f, "Type my own", false, adder());
        Ui.wide(own);
        Ui.above(own, 8);
    }

    private void load() {
        SetJob.result = null;
        List<TypedRun> l = TypedRun.readySet(now());
        for (TypedRun d : l) d.gear = store.gear();
        store.putTyped(l);
        render();
    }

    private View.OnClickListener adder() {
        return new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(SeveralActivity.this, TypedRunActivity.class));
            }
        };
    }

    private void summary(LinearLayout f, final List<TypedRun> runs) {
        int steps = 0;
        double metres = 0;
        for (TypedRun d : runs) {
            if (d.gear.steps()) steps += d.steps;
            if (d.gear.distance()) metres += d.metres;
        }
        LinearLayout r = Ui.row(f);
        Ui.above(r, 12);
        Ui.stat(r, String.valueOf(runs.size()), "", "On the list", 34, true);
        Ui.stat(r, String.format(Locale.getDefault(), "%.1f", metres / 1000), "km", "Distance", 34, true);
        Ui.stat(r, Ui.count(steps), "", "Steps", 34, true);
        TextView all = Ui.fieldButton(f, "Write all " + runs.size(), true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                askToWriteAll(runs);
            }
        });
        Ui.wide(all);
        Ui.above(all, 20);
    }

    /** What earlier taps wrote, each set with its own way out. */
    private void sets() {
        Map<String, List<Written>> m = new LinkedHashMap<String, List<Written>>();
        for (Written w : store.written()) {
            if (w.set.isEmpty() || w.status.equals(Written.REMOVED)) continue;
            if (!m.containsKey(w.set)) m.put(w.set, new ArrayList<Written>());
            m.get(w.set).add(w);
        }
        if (m.isEmpty()) return;
        Ui.heading(frame.page, "In Health Connect");
        for (final List<Written> l : m.values()) {
            long first = Long.MAX_VALUE, last = 0;
            boolean whole = true;
            for (Written w : l) {
                first = Math.min(first, w.start);
                last = Math.max(last, w.end());
                if (!w.status.equals(Written.DONE)) whole = false;
            }
            LinearLayout p = Ui.panel(frame.page);
            LinearLayout r = Ui.row(p);
            Ui.words(r, l.size() + (l.size() == 1 ? " simulated run" : " simulated runs"),
                    Ui.day(first) + " to " + Ui.day(last) + (whole ? "" : "\nNot fully written"));
            ((LinearLayout.LayoutParams) Ui.button(r, "Remove set", false, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (!ready()) return;
                    SetJob.remove(SeveralActivity.this, health, l);
                }
            }).getLayoutParams()).setMarginStart(Ui.dp(this, 12));
        }
    }

    private void entry(final TypedRun d, final List<TypedRun> runs) {
        LinearLayout p = Ui.panel(frame.page);
        LinearLayout top = Ui.row(p);
        Ui.words(top, d.name, (d.run ? "Run, " : "Walk, ") + Ui.when(this, d.start)
                + (d.gear.equals(Gear.NONE) ? "" : "\n" + d.gear.name()));
        TextView copy = Ui.button(top, "Duplicate", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                SetJob.result = null;
                store.saveTyped(d.duplicate(runs, "t" + System.currentTimeMillis(), now()));
                render();
            }
        });
        copy.setContentDescription("Duplicate " + d.name + ", " + Ui.when(this, d.start));
        ((LinearLayout.LayoutParams) copy.getLayoutParams()).setMarginStart(Ui.dp(this, 8));
        LinearLayout r = Ui.row(p);
        Ui.above(r, 10);
        if (d.gear.distance()) {
            Ui.stat(r, String.format(Locale.getDefault(), "%.2f", d.metres / 1000.0), "km", "Distance", 22, false);
        }
        Ui.stat(r, Ui.clock(d.seconds), "", "Time", 22, false);
        if (d.gear.steps()) Ui.stat(r, Ui.count(d.steps), "", "Steps", 22, false);
        if (d.gear.heart()) Ui.stat(r, d.averageHr + "/" + d.maxHr, "", "Avg/max", 22, false);
        String problem = d.problemIn(runs, now());
        if (problem != null) Ui.above(Ui.line(p, problem, R.color.heart), 8);
        p.setClickable(true);
        p.setFocusable(true);
        p.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(SeveralActivity.this, TypedRunActivity.class).putExtra("id", d.id));
            }
        });
    }

    // ---- Writing ----

    private void askToWriteAll(final List<TypedRun> runs) {
        if (!ready()) return;
        for (TypedRun d : runs) {
            String p = d.problemIn(runs, now());
            if (p != null) {
                alert("Fix " + d.name + " first", p);
                return;
            }
        }
        final List<Written> old = SetJob.overlapping(store, runs);
        for (Written w : old) {
            if (w.id.equals(LiveService.running)) {
                alert("A live test is running", "It covers the same time as one of these. Stop it first.");
                return;
            }
        }
        if (old.isEmpty()) {
            SetJob.write(this, health, runs, old);
            return;
        }
        new AlertDialog.Builder(this).setTitle("Replace what's there?")
                .setMessage((old.size() == 1 ? "1 test you wrote before covers" : old.size()
                        + " tests you wrote before cover") + " the same times. Replacing removes "
                        + (old.size() == 1 ? "it" : "them") + " and writes this list.")
                .setPositiveButton("Replace", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        SetJob.write(SeveralActivity.this, health, runs, old);
                    }
                })
                .setNegativeButton("Cancel", null).show();
    }

    private void startOver(int size) {
        new AlertDialog.Builder(this).setTitle("Start the list over?")
                .setMessage("This clears the " + size + " on your list. Runs already in Health Connect stay "
                        + "there until you remove their set.")
                .setPositiveButton("Load a ready set", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        load();
                    }
                })
                .setNeutralButton("Empty it", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        SetJob.result = null;
                        store.putTyped(new ArrayList<TypedRun>());
                        render();
                    }
                })
                .setNegativeButton("Cancel", null).show();
    }
}
