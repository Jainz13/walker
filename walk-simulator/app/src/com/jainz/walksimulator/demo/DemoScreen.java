package com.jainz.walksimulator.demo;

import android.app.Activity;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.jainz.walksimulator.R;
import com.jainz.walksimulator.Ui;
import java.util.Date;
import java.util.Locale;

/** The frame of every demo screen: a scrolling page over a fixed "Sample data" line. */
abstract class DemoScreen extends Activity {
    static final String SAMPLE = "Sample data";

    DemoStore store;
    Ui.Frame frame;
    LinearLayout page;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = new DemoStore(this);
        frame = Ui.frame(this);
        page = frame.page;
        LinearLayout root = frame.root;
        // Outside the scrolling part, so it stays on screen wherever the page is.
        View line = new View(this);
        line.setBackgroundColor(getColor(R.color.line));
        root.addView(line, new LinearLayout.LayoutParams(-1, Ui.dp(this, 1)));
        TextView sample = Ui.text(root, SAMPLE, 13, R.color.soft, false);
        sample.setGravity(Gravity.CENTER);
        sample.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        sample.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
    }

    static String km(int metres, int places) {
        return String.format(Locale.getDefault(), "%." + places + "f", metres / 1000.0);
    }

    String day(long at) {
        return DateFormat.format("EEE d MMM", new Date(at * 1000)).toString();
    }

    String time(long at) {
        return DateFormat.getTimeFormat(this).format(new Date(at * 1000));
    }
}
