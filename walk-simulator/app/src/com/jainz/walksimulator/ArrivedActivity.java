package com.jainz.walksimulator;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.health.connect.HealthConnectManager;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.view.View;
import android.widget.DatePicker;
import android.widget.LinearLayout;
import android.widget.TimePicker;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Shows what is in Health Connect for a chosen time, and where each entry came from. Read only. */
public class ArrivedActivity extends BaseActivity {
    static final String GARMIN = "com.garmin.android.apps.connectmobile";
    /**
     * Android's own step count carries a name like this since June 2026, with a code after it that
     * differs for each phone and app. Before that it was just "android".
     */
    static final String PHONE_STEPS = "com.android.healthconnect.phone.";
    private static final int ASK = 1;
    private static final int LIST = 60;
    private static final String[] KINDS = {"Steps", "Heart rate", "Distance", "Workouts"};

    private Ui.Frame frame;
    private LinearLayout page;
    private boolean asked;
    /** 0 last hour, 1 today, 2 last 24 hours, -1 a time picked by hand. */
    private int span = 1;
    private long from;
    private long to;
    private final List<List<Entry>> found = new ArrayList<List<Entry>>();
    private final String[] problems = new String[4];
    private boolean reading;
    private boolean done;
    /** Goes up with each check, so an older answer can't overwrite a newer one. */
    private int round;
    private final Set<String> opened = new HashSet<String>();

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        frame = Ui.frame(this);
        page = frame.page;
        if (b != null) {
            asked = b.getBoolean("asked");
            span = b.getInt("span");
            from = b.getLong("from");
            to = b.getLong("to");
        }
        setSpan();
    }

    @Override protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putBoolean("asked", asked);
        b.putInt("span", span);
        b.putLong("from", from);
        b.putLong("to", to);
    }

    @Override protected void onResume() {
        super.onResume();
        if (mayReadAny() && !done && !reading) check();
        else render();
    }

    private boolean mayReadAny() {
        if (!health.available()) return false;
        for (int k = 0; k < 4; k++) if (health.mayRead(k)) return true;
        return false;
    }

    private void setSpan() {
        if (span < 0) return;
        to = System.currentTimeMillis() / 1000;
        if (span == 0) from = to - 3600;
        if (span == 2) from = to - 86400;
        if (span == 1) {
            Calendar c = Calendar.getInstance();
            c.set(Calendar.HOUR_OF_DAY, 0);
            c.set(Calendar.MINUTE, 0);
            c.set(Calendar.SECOND, 0);
            from = c.getTimeInMillis() / 1000;
        }
    }

    // ---- Reading ----

    private void check() {
        setSpan();
        found.clear();
        opened.clear();
        reading = true;
        done = false;
        render();
        read(0, ++round);
    }

    private void read(final int kind, final int mine) {
        if (mine != round) return;
        if (kind == 4) {
            reading = false;
            done = true;
            render();
            return;
        }
        problems[kind] = null;
        if (!health.mayRead(kind)) {
            problems[kind] = "Not allowed to read this. Turn it on in Health Connect.";
            found.add(new ArrayList<Entry>());
            read(kind + 1, mine);
            return;
        }
        health.arrived(kind, from, to, new Health.Arrived() {
            @Override public void read(List<Entry> entries, boolean cut) {
                if (mine != round) return;
                if (cut) problems[kind] = "Too many entries to show them all. Pick a shorter time.";
                found.add(entries);
                ArrivedActivity.this.read(kind + 1, mine);
            }

            @Override public void failed(String why) {
                if (mine != round) return;
                problems[kind] = why;
                found.add(new ArrayList<Entry>());
                ArrivedActivity.this.read(kind + 1, mine);
            }
        });
    }

    // ---- Drawing ----

    @Override void render() {
        frame.clear();
        Ui.tabs(frame, 2, new Ui.Picked() {
            @Override public void picked(int i) {
                if (i == 2) return;
                startActivity(new Intent(ArrivedActivity.this, MainActivity.class).putExtra("tab", i)
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP
                                | Intent.FLAG_ACTIVITY_NO_ANIMATION));
                finish();
            }
        });
        LinearLayout f = frame.field;
        LinearLayout head = Ui.fieldTitle(frame, "What arrived", 24);
        if (!health.available()) {
            Ui.line(f, "Health Connect isn't on this phone.", R.color.on_field);
            return;
        }
        if (!mayReadAny()) {
            permission(f);
            return;
        }
        Ui.fieldButton(head, reading ? "Checking" : "Check again", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (!reading) check();
            }
        });
        Ui.segments(f, new String[] {"Last hour", "Today", "24 hours"}, span, true, new Ui.Picked() {
            @Override public void picked(int i) {
                span = i;
                check();
            }
        });
        LinearLayout r = Ui.row(f);
        Ui.above(r, 8);
        Ui.fieldButton(r, "From " + Ui.when(this, from), false, picker(true));
        Ui.fieldButton(r, "To " + Ui.when(this, to), false, picker(false));
        Ui.spread(r);
        if (!done) return;
        garmin(f);
        for (int k = 0; k < 4; k++) kind(k);
        openButton("Open Health Connect");
    }

    private void permission(LinearLayout f) {
        Ui.line(f, "See which steps, heart rate, distance and workouts reached this phone, and which "
                + "app and device they came from.", R.color.field_soft);
        Ui.above(Ui.line(f, asked ? "Reading is still off. Turn it on for Walk Simulator in Health "
                + "Connect." : "This needs reading access. Writing tests works without it.",
                R.color.on_field), 14);
        if (asked) {
            openPermissions(f);
            return;
        }
        Ui.above(Ui.fieldButton(f, "Allow reading", true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                requestPermissions(Health.READ_PERMISSIONS, ASK);
            }
        }), 16);
    }

    private void openPermissions(LinearLayout parent) {
        Ui.above(Ui.fieldButton(parent, "Open Health Connect", true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                open(new Intent(HealthConnectManager.ACTION_MANAGE_HEALTH_PERMISSIONS)
                        .putExtra(Intent.EXTRA_PACKAGE_NAME, getPackageName()),
                        "Open Health Connect from the phone's settings.");
            }
        }), 12);
    }

    private void openButton(String label) {
        Ui.above(Ui.button(page, label, false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                open(new Intent(HealthConnectManager.ACTION_HEALTH_HOME_SETTINGS),
                        "Open Health Connect from the phone's settings.");
            }
        }), 16);
    }

    @Override public void onRequestPermissionsResult(int code, String[] names, int[] results) {
        if (code != ASK) return;
        asked = true;
        if (mayReadAny()) check();
        else render();
    }

    /** The answer the person came for, ahead of the details: what Garmin Connect brought. */
    private void garmin(LinearLayout f) {
        String[] value = {"None", "None", "None", "None"};
        String[] unit = {"", "", "", ""};
        boolean any = false;
        for (int k = 0; k < 4; k++) {
            long sum = 0;
            int readings = 0;
            double metres = 0;
            int count = 0;
            for (Entry e : found.get(k)) {
                if (!e.source.equals(GARMIN)) continue;
                count++;
                sum += k == Entry.STEPS ? e.steps : e.bpmSum;
                readings += e.readings;
                metres += e.metres;
            }
            if (!health.mayRead(k)) value[k] = "Off";
            if (count == 0) continue;
            any = true;
            if (k == Entry.STEPS) value[k] = Ui.count(sum);
            if (k == Entry.HEART) value[k] = String.valueOf(Math.round((double) sum / readings));
            if (k == Entry.DISTANCE) value[k] = String.format(java.util.Locale.getDefault(), "%.2f", metres / 1000);
            if (k == Entry.EXERCISE) value[k] = String.valueOf(count);
            unit[k] = k == Entry.HEART ? "bpm" : k == Entry.DISTANCE ? "km" : "";
        }
        Ui.above(Ui.text(f, any ? "From Garmin Connect" : "Nothing from Garmin Connect", 19,
                R.color.on_field, true), 20);
        if (!any) {
            Ui.line(f, "Sync the watch in Garmin Connect. Then check in Health Connect that Garmin "
                    + "Connect may write steps, heart rate, distance and exercise.", R.color.field_soft);
            return;
        }
        LinearLayout r = Ui.row(f);
        Ui.above(r, 10);
        for (int k = 0; k < 4; k++) Ui.stat(r, value[k], unit[k], KINDS[k], 26, true);
    }

    private void kind(int k) {
        Ui.heading(page, KINDS[k]);
        if (problems[k] != null) Ui.body(page, problems[k]);
        else if (found.get(k).isEmpty()) Ui.body(page, "Nothing in this time.");
        List<List<Entry>> groups = Entry.groups(found.get(k));
        for (int i = 0; i < groups.size(); i++) group(k + "/" + i, groups.get(i));
    }

    private void group(final String key, List<Entry> l) {
        Entry e = l.get(0);
        LinearLayout p = Ui.panel(page);
        if (e.source.equals(getPackageName())) Ui.simulated(p, "Walk Simulator", 17, false);
        else Ui.text(p, appName(e.source), 17, R.color.ink, true);
        long first = Long.MAX_VALUE, last = 0;
        for (Entry x : l) {
            first = Math.min(first, x.start);
            last = Math.max(last, x.end);
        }
        Ui.line(p, Entry.sum(l), R.color.ink);
        Ui.body(p, "Method: " + e.method + "\nDevice: " + e.device + "\n" + Ui.when(this, first)
                + " to " + (Ui.day(first).equals(Ui.day(last)) ? Ui.time(this, last) : Ui.when(this, last)));
        final boolean open = opened.contains(key);
        Ui.above(Ui.button(p, open ? "Hide entries" : "Show entries", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (open) opened.remove(key);
                else opened.add(key);
                render();
            }
        }), 10);
        if (!open) return;
        for (int i = 0; i < Math.min(l.size(), LIST); i++) {
            Entry x = l.get(i);
            Ui.above(Ui.text(p, Ui.when(this, x.start) + " to " + Ui.time(this, x.end) + "\n"
                    + x.value(), 14, R.color.ink, false), 10);
        }
        if (l.size() > LIST) Ui.body(p, "These are the newest " + LIST + " of " + Ui.count(l.size()) + ".");
    }

    private String appName(String pkg) {
        if (pkg.equals("android") || pkg.startsWith(PHONE_STEPS)) return "Phone step counter (Android)";
        if (pkg.isEmpty()) return "App not given";
        try {
            PackageManager pm = getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)) + " (" + pkg + ")";
        } catch (PackageManager.NameNotFoundException e) {
            return pkg;
        }
    }

    // ---- Picking a time ----

    private View.OnClickListener picker(final boolean start) {
        return new View.OnClickListener() {
            @Override public void onClick(View v) {
                pick(start);
            }
        };
    }

    private void pick(final boolean start) {
        final Calendar c = Calendar.getInstance();
        c.setTimeInMillis((start ? from : to) * 1000);
        DatePickerDialog d = new DatePickerDialog(this, new DatePickerDialog.OnDateSetListener() {
            @Override public void onDateSet(DatePicker v, int year, int month, int day) {
                c.set(year, month, day);
                new TimePickerDialog(ArrivedActivity.this, new TimePickerDialog.OnTimeSetListener() {
                    @Override public void onTimeSet(TimePicker v, int hour, int minute) {
                        c.set(Calendar.HOUR_OF_DAY, hour);
                        c.set(Calendar.MINUTE, minute);
                        c.set(Calendar.SECOND, 0);
                        choose(start, c.getTimeInMillis() / 1000);
                    }
                }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE),
                        DateFormat.is24HourFormat(ArrivedActivity.this)).show();
            }
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH));
        d.getDatePicker().setMaxDate(System.currentTimeMillis());
        // Health Connect shows an app only about the 30 days before it was first allowed.
        d.getDatePicker().setMinDate(System.currentTimeMillis() - 30L * 86400_000);
        d.show();
    }

    void choose(boolean start, long at) {
        long a = start ? at : from, b = start ? to : at;
        if (a >= b) {
            alert("Pick another time", "The start has to be before the end.");
            return;
        }
        span = -1;
        from = a;
        to = b;
        check();
    }
}
