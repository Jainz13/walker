package com.jainz.walksimulator.demo;

import android.content.Intent;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.jainz.walksimulator.R;
import com.jainz.walksimulator.Ui;

/** One made-up run or walk in full. */
public class DemoRunActivity extends DemoScreen {
    @Override protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        final DemoRun d = store.get(getIntent().getStringExtra("id"));
        if (d == null) {
            finish();
            return;
        }
        frame.clear();
        LinearLayout f = frame.field;
        Ui.fieldButton(Ui.fieldTitle(frame, d.name, 26), "Edit", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(DemoRunActivity.this, DemoEditActivity.class).putExtra("id", d.id));
            }
        });
        Ui.line(f, (d.run ? "Run, " : "Walk, ") + day(d.start) + ", " + time(d.start) + " to "
                + time(d.start + d.seconds), R.color.field_soft);
        LinearLayout big = Ui.row(f);
        big.setGravity(Gravity.NO_GRAVITY);
        Ui.above(big, 14);
        Ui.figure(big, km(d.metres, 2), 84, R.color.on_field);
        TextView unit = Ui.text(big, "km", 26, R.color.field_soft, true);
        ((LinearLayout.LayoutParams) unit.getLayoutParams()).setMarginStart(Ui.dp(this, 6));
        LinearLayout one = Ui.row(f);
        Ui.above(one, 12);
        Ui.stat(one, DemoRun.clock(d.seconds), "", "Time", 30, true);
        Ui.stat(one, DemoRun.clock(d.pace()), "/km", "Average pace", 30, true);
        LinearLayout two = Ui.row(f);
        Ui.above(two, 14);
        Ui.stat(two, Ui.count(d.steps), "", "Steps", 30, true);
        Ui.stat(two, String.valueOf(d.cadence()), "/min", "Cadence", 30, true);

        Ui.heading(page, "Heart rate");
        LinearLayout heart = Ui.panel(page);
        LinearLayout r = Ui.row(heart);
        Ui.stat(r, String.valueOf(d.averageHr), "bpm", "Average", 28, false);
        Ui.stat(r, String.valueOf(d.maxHr), "bpm", "Highest", 28, false);
        DemoCharts.Heart chart = new DemoCharts.Heart(this, d);
        chart.setContentDescription("Heart rate over time, average " + d.averageHr + ", highest " + d.maxHr);
        heart.addView(chart, new LinearLayout.LayoutParams(-1, Ui.dp(this, 190)));
        Ui.above(chart, 14);

        Ui.heading(page, "Kilometres");
        LinearLayout s = Ui.panel(page);
        int[] splits = d.splits();
        int[] paces = new int[splits.length];
        int slowest = 1;
        for (int i = 0; i < splits.length; i++) {
            int metres = Math.min(1000, d.metres - i * 1000);
            paces[i] = (int) Math.round(splits[i] * 1000.0 / metres);
            slowest = Math.max(slowest, paces[i]);
        }
        for (int i = 0; i < splits.length; i++) {
            int metres = Math.min(1000, d.metres - i * 1000);
            split(s, metres == 1000 ? String.valueOf(i + 1) : km(metres, 2), paces[i], slowest);
        }
    }

    private void split(LinearLayout parent, String label, int pace, int slowest) {
        LinearLayout r = Ui.row(parent);
        r.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        TextView n = Ui.text(r, label, 14, R.color.soft, false);
        n.setFontFeatureSettings("tnum");
        n.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 40), -2));
        LinearLayout track = new LinearLayout(this);
        r.addView(track, new LinearLayout.LayoutParams(0, Ui.dp(this, 18), 1));
        View bar = new View(this);
        bar.setBackgroundColor(getColor(R.color.walk));
        // A longer bar is a slower kilometre. Bars start at half, so differences show.
        float share = Math.max(0.05f, 1 - (slowest - pace) / (slowest * 0.5f));
        track.addView(bar, new LinearLayout.LayoutParams(0, -1, share));
        track.addView(new View(this), new LinearLayout.LayoutParams(0, -1, 1 - share));
        TextView t = Ui.figure(r, DemoRun.clock(pace), 16, R.color.ink);
        t.setGravity(Gravity.END);
        t.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 60), -2));
    }
}
