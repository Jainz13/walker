package com.jainz.walksimulator;

import android.app.Activity;
import android.os.Bundle;
import android.widget.LinearLayout;

/** Shown from Health Connect's permission screens. */
public class PrivacyActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.Frame f = Ui.frame(this);
        Ui.fieldTitle(f, "What this app does with health data", 24);
        LinearLayout col = f.page;
        add(col, "Walk Simulator writes made-up steps, distance, heart rate and exercise sessions "
                + "to Health Connect, so you can test your own apps without exercising.");
        add(col, "Every record is marked as a manual entry from Walk Simulator.");
        add(col, "The arrival check reads steps, heart rate, distance and workouts from every "
                + "app, but only if you allow it, and only while that screen is open. It shows them "
                + "on the screen and doesn't save them.");
        add(col, "The app has no internet access, so nothing leaves your phone through it.");
        add(col, "Don't use it for rewards, step challenges or insurance.");
    }

    private static void add(LinearLayout col, String s) {
        Ui.above(Ui.body(col, s), 16);
    }
}
