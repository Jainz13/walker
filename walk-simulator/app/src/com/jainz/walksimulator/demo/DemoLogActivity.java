package com.jainz.walksimulator.demo;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.jainz.walksimulator.R;
import com.jainz.walksimulator.Ui;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

/** A clean log of made-up runs and walks to show to people. */
public class DemoLogActivity extends DemoScreen {
    private boolean editing;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (b != null) editing = b.getBoolean("editing");
    }

    @Override protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putBoolean("editing", editing);
    }

    @Override protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        final List<DemoRun> runs = store.all();
        frame.clear();
        LinearLayout head = Ui.fieldTitle(frame, "Activities", 24);
        if (runs.isEmpty()) {
            empty();
            return;
        }
        Ui.fieldButton(head, editing ? "Done" : "Edit", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                editing = !editing;
                render();
            }
        });
        if (editing) tools(runs);
        else week(runs);
        String month = "";
        for (int i = 0; i < runs.size(); i++) {
            DemoRun d = runs.get(i);
            String m = DateFormat.format("MMMM yyyy", new Date(d.start * 1000)).toString();
            if (!m.equals(month)) {
                month = m;
                LinearLayout r = Ui.row(page);
                Ui.above(r, 26);
                TextView n = Ui.text(r, m, 17, R.color.ink, true);
                n.setAccessibilityHeading(true);
                n.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
                int metres = 0;
                for (DemoRun x : runs) {
                    if (DateFormat.format("MMMM yyyy", new Date(x.start * 1000)).toString().equals(m)) {
                        metres += x.metres;
                    }
                }
                Ui.text(r, km(metres, 1) + " km", 14, R.color.soft, false);
            }
            entry(d);
        }
    }

    private void empty() {
        LinearLayout p = frame.field;
        Ui.line(p, "Fill the log with sample runs and walks, then change any of them. It all stays "
                + "in this app.", R.color.field_soft);
        Ui.above(Ui.fieldButton(p, "Fill with sample runs", true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                fill();
            }
        }), 14);
        Ui.above(Ui.fieldButton(p, "Add one myself", false, adder()), 8);
        for (int i = 1; i < 3; i++) {
            View v = p.getChildAt(p.getChildCount() - i);
            Ui.wide(v);
            Ui.above(v, i == 1 ? 8 : 20);
        }
    }

    private void fill() {
        store.put(DemoRun.samples(System.currentTimeMillis() / 1000));
        editing = false;
        render();
    }

    private View.OnClickListener adder() {
        return new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(DemoLogActivity.this, DemoEditActivity.class));
            }
        };
    }

    private void tools(final List<DemoRun> runs) {
        Ui.line(frame.field, "Tap an activity to change or delete it.", R.color.field_soft);
        LinearLayout r = Ui.row(frame.field);
        Ui.above(r, 14);
        Ui.fieldButton(r, "Add", true, adder());
        Ui.fieldButton(r, "Start over", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                new AlertDialog.Builder(DemoLogActivity.this).setTitle("Start the log over?")
                        .setMessage("This replaces all " + runs.size() + " activities in this log.")
                        .setPositiveButton("Fill with samples", new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int which) {
                                fill();
                            }
                        })
                        .setNeutralButton("Empty it", new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int which) {
                                store.put(new java.util.ArrayList<DemoRun>());
                                editing = false;
                                render();
                            }
                        })
                        .setNegativeButton("Cancel", null).show();
            }
        });
        Ui.spread(r);
    }

    /** The last seven days, today included: total distance and a bar a day. */
    private void week(List<DemoRun> runs) {
        int[] metres = new int[7];
        String[] names = new String[7];
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        c.add(Calendar.DAY_OF_MONTH, 1);
        long end = c.getTimeInMillis() / 1000;
        int total = 0, seconds = 0, count = 0;
        for (int i = 6; i >= 0; i--) {
            c.add(Calendar.DAY_OF_MONTH, -1);
            long from = c.getTimeInMillis() / 1000;
            names[i] = DateFormat.format("EEEEE", c).toString();
            for (DemoRun d : runs) {
                if (d.start < from || d.start >= end) continue;
                metres[i] += d.metres;
                total += d.metres;
                seconds += d.seconds;
                count++;
            }
            end = from;
        }
        LinearLayout box = new LinearLayout(this);
        box.setGravity(Gravity.BOTTOM);
        frame.field.addView(box, new LinearLayout.LayoutParams(-1, -2));
        Ui.above(box, 6);
        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        box.addView(left, new LinearLayout.LayoutParams(0, -2, 1));
        Ui.text(left, "Last 7 days", 15, R.color.field_soft, false);
        LinearLayout big = Ui.row(left);
        big.setGravity(Gravity.NO_GRAVITY);
        Ui.figure(big, km(total, 1), 60, R.color.on_field);
        TextView unit = Ui.text(big, "km", 20, R.color.field_soft, true);
        ((LinearLayout.LayoutParams) unit.getLayoutParams()).setMarginStart(Ui.dp(this, 4));
        Ui.text(left, count + (count == 1 ? " activity, " : " activities, ") + DemoRun.clock(seconds),
                15, R.color.field_soft, false);
        DemoCharts.Bars bars = new DemoCharts.Bars(this, metres, names);
        bars.setContentDescription("Distance for each of the last 7 days");
        box.addView(bars, new LinearLayout.LayoutParams(Ui.dp(this, 150), Ui.dp(this, 96)));
    }

    private void entry(final DemoRun d) {
        LinearLayout p = Ui.panel(page);
        LinearLayout top = Ui.row(p);
        View dot = new View(this);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(getColor(d.run ? R.color.run : R.color.walk));
        dot.setBackground(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(this, 10), Ui.dp(this, 10));
        lp.setMarginEnd(Ui.dp(this, 9));
        top.addView(dot, lp);
        TextView n = Ui.text(top, d.name, 17, R.color.ink, true);
        n.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        TextView when = Ui.text(top, day(d.start) + ", " + time(d.start), 13, R.color.soft, false);
        ((LinearLayout.LayoutParams) when.getLayoutParams()).setMarginStart(Ui.dp(this, 8));
        LinearLayout r = Ui.row(p);
        Ui.above(r, 12);
        Ui.stat(r, km(d.metres, 2), "km", "Distance", 24, false);
        Ui.stat(r, DemoRun.clock(d.seconds), "", "Time", 24, false);
        Ui.stat(r, DemoRun.clock(d.pace()), "", "Pace /km", 24, false);
        Ui.stat(r, String.valueOf(d.averageHr), "bpm", "Heart rate", 24, false);
        p.setClickable(true);
        p.setFocusable(true);
        p.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(DemoLogActivity.this,
                        editing ? DemoEditActivity.class : DemoRunActivity.class).putExtra("id", d.id));
            }
        });
    }
}
