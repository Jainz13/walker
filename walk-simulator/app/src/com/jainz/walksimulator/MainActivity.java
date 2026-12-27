package com.jainz.walksimulator;

import android.Manifest;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.health.connect.HealthConnectManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MenuItem;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;
import com.jainz.walksimulator.core.Gear;
import com.jainz.walksimulator.core.Plan;
import com.jainz.walksimulator.core.Preset;
import com.jainz.walksimulator.core.Written;
import com.jainz.walksimulator.demo.DemoLogActivity;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.json.JSONException;
import org.json.JSONObject;

/** The tests, and on a second tab what they wrote. */
public class MainActivity extends BaseActivity {
    private static final int ASK_HEALTH = 1;
    private static final int ASK_NOTIFY = 2;
    private static final int PICK_GEAR = 3;
    private static final String PREFS = "walk_simulator_prefs";
    private static final String KEY_AUTO = "record_as_automatic";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable refresh = new Runnable() {
        @Override public void run() {
            render();
            if (LiveService.running != null) handler.postDelayed(this, 5000);
        }
    };
    private Ui.Frame frame;
    /** 0 the tests, 1 what was written. */
    private int tab;
    /** The saved test whose details are open. */
    private String opened;
    private boolean asked;
    private String liveAfterAsking;
    /** True while the names of older tests are being changed. */
    private boolean renaming;
    private static final String[] TESTS = {Preset.QUICK, Preset.WALK, Preset.RUN, Preset.HOLD, Preset.DAY};
    private static final String[] TEST_NAMES = {"Quick", "Walk", "Run", "Hold", "Day"};
    private static final String[] RECORD_MODES = {"Manual", "Automatic"};
    private static final int[] LENGTHS = {5, 10, 20, 30};
    private static final int[] TARGETS = {100, 110, 120, 130, 140, 150, 160};
    // The watch app starts on the same choices.
    private int test = 0;
    private int length = 1;
    private int target = 2;
    private SharedPreferences prefs;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        frame = Ui.frame(this);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        Health.setRecordAsAutomatic(prefs.getBoolean(KEY_AUTO, false));
        tab = getIntent().getIntExtra("tab", 0);
        if (b != null) {
            liveAfterAsking = b.getString("live");
            test = b.getInt("test");
            length = b.getInt("length");
            target = b.getInt("target");
            tab = b.getInt("tab");
            opened = b.getString("opened");
        }
    }

    @Override protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putString("live", liveAfterAsking);
        b.putInt("test", test);
        b.putInt("length", length);
        b.putInt("target", target);
        b.putInt("tab", tab);
        b.putString("opened", opened);
    }

    @Override protected void onResume() {
        super.onResume();
        handler.post(refresh);
    }

    @Override protected void onPause() {
        handler.removeCallbacks(refresh);
        super.onPause();
    }

    @Override void render() {
        final int at = frame.scroll.getScrollY();
        frame.clear();
        Written live = null;
        for (Written w : store.written()) {
            if (!w.status.equals(Written.LIVE)) continue;
            if (w.id.equals(LiveService.running)) {
                live = w;
            } else {
                // The phone closed the app during a live test.
                w.status = Written.STOPPED;
                store.saveWritten(w);
            }
        }
        if (tab == 0) tests(live);
        else written(store.written());
        Ui.tabs(frame, tab, new Ui.Picked() {
            @Override public void picked(int i) {
                go(i);
            }
        });
        frame.scroll.setScrollY(at);
    }

    private void go(int to) {
        if (to == 2) {
            startActivity(new Intent(this, ArrivedActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION));
            return;
        }
        tab = to;
        render();
        frame.scroll.setScrollY(0);
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        if (i.hasExtra("tab")) go(i.getIntExtra("tab", 0));
    }

    // ---- Tests ----

    private void tests(Written live) {
        Gear gear = store.gear();
        LinearLayout head = Ui.fieldTitle(frame, "Walk Simulator", 19);
        final TextView[] more = new TextView[1];
        more[0] = Ui.fieldButton(head, "More", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                more(more[0]);
            }
        });
        if (live != null) live(live);
        else composer(gear);

        LinearLayout set = Ui.panel(frame.page);
        Ui.above(set, 16);
        LinearLayout s = Ui.row(set);
        Ui.words(s, "Several runs at once", "Type a list and write it in one tap");
        ((LinearLayout.LayoutParams) Ui.button(s, "Open", true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, SeveralActivity.class));
            }
        }).getLayoutParams()).setMarginStart(Ui.dp(this, 12));

        LinearLayout r = Ui.headingWith(frame.page, "Your tests");
        Ui.button(r, "New test", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, EditActivity.class));
            }
        });
        List<Preset> presets = store.presets();
        for (int i = 0; i < presets.size(); i++) preset(presets.get(i).from(gear), i == 0);

        Ui.heading(frame.page, "Demo log");
        LinearLayout p = Ui.panel(frame.page);
        LinearLayout d = Ui.row(p);
        Ui.words(d, "A run log to show people", "Your own names, kept in this app");
        ((LinearLayout.LayoutParams) Ui.button(d, "Open", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, DemoLogActivity.class));
            }
        }).getLayoutParams()).setMarginStart(Ui.dp(this, 12));
    }

    private void more(View by) {
        PopupMenu m = new PopupMenu(this, by);
        m.getMenu().add(0, 1, 0, "Open Google Fit");
        m.getMenu().add(0, 2, 1, "Open Health Connect");
        m.getMenu().add(0, 3, 2, "About your data");
        m.setOnMenuItemClickListener(new PopupMenu.OnMenuItemClickListener() {
            @Override public boolean onMenuItemClick(MenuItem i) {
                menu(i.getItemId());
                return true;
            }
        });
        m.show();
    }

    private void menu(int id) {
        if (id == 1) {
            Intent i = getPackageManager().getLaunchIntentForPackage("com.google.android.apps.fitness");
            if (i == null) tell("Google Fit isn't installed.");
            else open(i, "Google Fit didn't open.");
        } else if (id == 2) {
            open(new Intent(HealthConnectManager.ACTION_HEALTH_HOME_SETTINGS),
                    "Open Health Connect from the phone's settings.");
        } else {
            startActivity(new Intent(this, PrivacyActivity.class));
        }
    }

    /** The Garmin test app's tests, with its choices and its simulated numbers, and a whole day. */
    private void composer(final Gear gear) {
        LinearLayout f = frame.field;
        final Preset chosen = Preset.watch(TESTS[test], LENGTHS[length], TARGETS[target]).from(gear);
        Plan plan = Plan.of(chosen);
        Ui.segments(f, TEST_NAMES, test, true, new Ui.Picked() {
            @Override public void picked(int i) {
                test = i;
                render();
            }
        });
        Ui.above(Ui.simulated(f, chosen.name, 24, true), 18);
        ChartView.add(f, 150, true).show(plan, plan.minutes);
        Ui.stats(f, plan, plan.minutes, true, 30);
        if (chosen.isHold()) {
            String[] names = new String[TARGETS.length];
            for (int i = 0; i < names.length; i++) names[i] = String.valueOf(TARGETS[i]);
            Ui.above(Ui.text(f, "Target heart rate (bpm)", 14, R.color.field_soft, false), 16);
            Ui.segments(f, names, target, true, new Ui.Picked() {
                @Override public void picked(int i) {
                    target = i;
                    render();
                }
            });
        }
        if (test != 0 && !chosen.isDay()) {
            String[] names = new String[LENGTHS.length];
            for (int i = 0; i < names.length; i++) names[i] = String.valueOf(LENGTHS[i]);
            Ui.above(Ui.text(f, "Minutes", 14, R.color.field_soft, false), 16);
            Ui.segments(f, names, length, true, new Ui.Picked() {
                @Override public void picked(int i) {
                    length = i;
                    render();
                }
            });
        }
        Ui.choice(f, "Device", gear.name(), true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivityForResult(GearActivity.pick(MainActivity.this, gear), PICK_GEAR);
            }
        });
        Ui.above(Ui.text(f, "Recording method (testing)", 14, R.color.field_soft, false), 16);
        Ui.segments(f, RECORD_MODES, Health.isRecordAsAutomatic() ? 1 : 0, true, new Ui.Picked() {
            @Override public void picked(int i) {
                boolean auto = i == 1;
                prefs.edit().putBoolean(KEY_AUTO, auto).apply();
                Health.setRecordAsAutomatic(auto);
                render();
            }
        });
        if (connect(f)) return;
        LinearLayout r = Ui.row(f);
        Ui.above(r, 20);
        Ui.fieldButton(r, "Write", true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                askToWrite(chosen);
            }
        });
        if (!chosen.isDay()) {
            Ui.fieldButton(r, "Run live", false, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    nameThenStart(chosen);
                }
            });
        }
        Ui.spread(r);
    }

    @Override protected void onActivityResult(int code, int result, Intent data) {
        if (code != PICK_GEAR || result != RESULT_OK) return;
        store.putGear(GearActivity.picked(data, store.gear()));
        render();
    }

    /** Takes the place of the buttons until writing is allowed. */
    private boolean connect(LinearLayout f) {
        if (!health.available()) {
            Ui.above(Ui.line(f, "Health Connect isn't on this phone. It comes with Android 14 and "
                    + "later, so check for a system update.", R.color.on_field), 18);
            return true;
        }
        if (health.allowed()) return false;
        Ui.above(Ui.line(f, asked ? "Some access is still off. Turn on steps, distance, exercise and "
                + "heart rate in Health Connect."
                : "To write tests, allow steps, distance, exercise and heart rate.", R.color.on_field), 18);
        TextView allow = Ui.fieldButton(f, asked ? "Open Health Connect" : "Allow access", true,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        if (asked) {
                            open(new Intent(HealthConnectManager.ACTION_MANAGE_HEALTH_PERMISSIONS)
                                    .putExtra(Intent.EXTRA_PACKAGE_NAME, getPackageName()),
                                    "Open Health Connect from the phone's settings.");
                        } else {
                            requestPermissions(Health.PERMISSIONS, ASK_HEALTH);
                        }
                    }
                });
        Ui.wide(allow);
        Ui.above(allow, 12);
        return true;
    }

    private void live(final Written w) {
        LinearLayout f = frame.field;
        Plan plan = Plan.of(w.preset);
        Ui.above(Ui.simulated(f, "Running live: " + w.preset.name, 22, true), 10);
        LinearLayout big = Ui.row(f);
        big.setGravity(Gravity.BOTTOM);
        Ui.above(big, 14);
        Ui.figure(big, String.valueOf(w.minutesWritten), 72, R.color.on_field);
        TextView of = Ui.text(big, "of " + plan.minutes + " minutes written", 17, R.color.field_soft, false);
        ((LinearLayout.LayoutParams) of.getLayoutParams()).setMarginStart(Ui.dp(this, 10));
        of.setPadding(0, 0, 0, Ui.dp(this, 8));
        ChartView.add(f, 130, true).show(plan, w.minutesWritten);
        if (w.minutesWritten == 0) {
            Ui.above(Ui.line(f, "The first minute goes in when it has passed.", R.color.field_soft), 14);
        } else {
            Ui.stats(f, plan, w.minutesWritten, true, 30);
        }
        TextView stop = Ui.fieldButton(f, "Stop", true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                startService(new Intent(MainActivity.this, LiveService.class)
                        .setAction(LiveService.STOP));
                handler.postDelayed(refresh, 800);
            }
        });
        Ui.wide(stop);
        Ui.above(stop, 20);
    }

    /** One line for each saved test; a tap opens its numbers and buttons under it. */
    private void preset(final Preset p, boolean first) {
        final boolean open = p.id.equals(opened);
        Plan plan = Plan.of(p);
        LinearLayout r = Ui.item(frame.page, first, new View.OnClickListener() {
            @Override public void onClick(View v) {
                opened = open ? null : p.id;
                render();
            }
        });
        Ui.words(r, p.name, plan.minutes + " min, " + Ui.count(plan.totalSteps(plan.minutes)) + " steps");
        if (!open) {
            ChartView.thumbnail(r, plan, plan.minutes);
            return;
        }
        Ui.tag(r, false);
        LinearLayout in = Ui.panel(frame.page);
        Ui.above(in, 0);
        ChartView.add(in, 110, false).show(plan, plan.minutes);
        Ui.stats(in, plan, plan.minutes, false, 24);
        LinearLayout b = Ui.row(in);
        Ui.above(b, 16);
        Ui.button(b, "Write", true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                askToWrite(p);
            }
        });
        Ui.button(b, "Run live", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                nameThenStart(p);
            }
        });
        Ui.button(b, "Edit", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, EditActivity.class).putExtra("id", p.id));
            }
        });
        Ui.spread(b);
        // Space before the next row.
        View end = new View(this);
        frame.page.addView(end, new LinearLayout.LayoutParams(-1, Ui.dp(this, 12)));
    }

    private void nameThenStart(Preset p) {
        if (!ready()) return;
        if (LiveService.running != null) {
            alert("A live test is already running", "Stop it before you start another.");
            return;
        }
        askToRunLive(p, new Named() {
            @Override public void go(Preset named) {
                startLive(named);
            }
        });
    }

    private void startLive(Preset preset) {
        String json = preset.toJson().toString();
        if (!ready()) return;
        if (LiveService.running != null) {
            alert("A live test is already running", "Stop it before you start another.");
            return;
        }
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED && liveAfterAsking == null) {
            liveAfterAsking = json;
            requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS}, ASK_NOTIFY);
            return;
        }
        liveAfterAsking = null;
        frame.scroll.setScrollY(0);
        startForegroundService(new Intent(this, LiveService.class)
                .setAction(LiveService.START).putExtra("preset", json));
        handler.removeCallbacks(refresh);
        handler.postDelayed(refresh, 500);
    }

    @Override public void onRequestPermissionsResult(int code, String[] names, int[] results) {
        if (code == ASK_HEALTH) {
            asked = true;
            render();
        } else if (code == ASK_NOTIFY && liveAfterAsking != null) {
            // Without notifications the test still runs; it just can't show its progress there.
            try {
                startLive(Preset.fromJson(new JSONObject(liveAfterAsking)));
            } catch (JSONException e) {
                liveAfterAsking = null;
            }
        }
    }

    // ---- Written ----

    private void written(List<Written> list) {
        // By the time each covers, so a set on past days falls under its own dates.
        Collections.sort(list, new Comparator<Written>() {
            @Override public int compare(Written a, Written b) {
                return Long.compare(b.start, a.start);
            }
        });
        Ui.fieldTitle(frame, "Written tests", 24);
        int count = 0;
        long steps = 0;
        double metres = 0;
        for (Written w : list) {
            if (w.status.equals(Written.REMOVED) || w.status.equals(Written.FAILED)) continue;
            Plan plan = Plan.of(w.preset);
            count++;
            if (w.preset.savesSteps()) steps += plan.totalSteps(w.minutesWritten);
            if (w.preset.savesDistance()) metres += plan.totalMetres(w.minutesWritten);
        }
        Ui.line(frame.field, "Simulated data this app has in Health Connect now", R.color.field_soft);
        LinearLayout r = Ui.row(frame.field);
        Ui.above(r, 14);
        Ui.stat(r, Ui.count(count), "", count == 1 ? "Test" : "Tests", 30, true);
        Ui.stat(r, Ui.count(steps), "", "Steps", 30, true);
        Ui.stat(r, String.format(Locale.getDefault(), "%.2f", metres / 1000), "km", "Distance", 30, true);

        oldNames(list);
        if (list.isEmpty()) {
            Ui.above(Ui.body(frame.page, "Nothing written yet. Write a test and it shows here with its "
                    + "exact numbers."), 24);
        }
        String day = "";
        for (final Written w : list) {
            boolean first = !Ui.day(w.start).equals(day);
            if (first) {
                day = Ui.day(w.start);
                Ui.heading(frame.page, day);
            }
            Plan plan = Plan.of(w.preset);
            LinearLayout i = Ui.item(frame.page, first, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    startActivity(new Intent(MainActivity.this, DetailActivity.class)
                            .putExtra("id", w.id));
                }
            });
            Ui.words(i, w.preset.name, Ui.time(this, w.start) + " to " + Ui.time(this, w.end()) + "\n"
                    + (w.preset.gear.equals(Gear.NONE) ? "" : w.preset.gear.name() + "\n") + label(w));
            LinearLayout n = Ui.column(this);
            n.setGravity(Gravity.END);
            i.addView(n);
            boolean gone = w.status.equals(Written.REMOVED);
            boolean walked = w.preset.savesSteps();
            Ui.figure(n, walked ? Ui.count(plan.totalSteps(w.minutesWritten))
                    : String.valueOf(Math.round(plan.averageHr(0, w.minutesWritten))), 24,
                    gone ? R.color.soft : R.color.ink);
            Ui.text(n, walked ? "steps" : "bpm", 13, R.color.soft, false);
        }
        // Always offered: it also cleans up data from before a reinstall.
        Ui.above(Ui.button(frame.page, "Remove all test data", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                removeEverything();
            }
        }), 24);
    }

    /** Offers to take "Test: " off the workouts that versions before 1.5 wrote. */
    private void oldNames(List<Written> list) {
        final List<Written> old = new ArrayList<Written>();
        for (Written w : list) {
            if (w.hasOldTitle() && !w.status.equals(Written.REMOVED) && !w.id.equals(LiveService.running)) {
                old.add(w);
            }
        }
        if (old.isEmpty()) return;
        LinearLayout p = Ui.panel(frame.page);
        Ui.above(p, 16);
        LinearLayout r = Ui.row(p);
        Ui.words(r, old.size() == 1 ? "1 workout has an old name" : old.size() + " workouts have old names",
                "\"" + old.get(0).title + "\"");
        TextView b = Ui.button(r, renaming ? "Changing" : "Change", true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (!renaming) askToRename(old);
            }
        });
        b.setContentDescription("Change old names");
        ((LinearLayout.LayoutParams) b.getLayoutParams()).setMarginStart(Ui.dp(this, 12));
    }

    private void askToRename(final List<Written> old) {
        if (!ready()) return;
        final Gear gear = store.gear();
        // A device that measures less would take data out of tests that only need a new name.
        final boolean named = gear.workout() && gear.distance() && !gear.equals(Gear.NONE);
        Written w = old.get(0);
        new AlertDialog.Builder(this).setTitle("Change old names?")
                .setMessage("\"" + w.title + "\" becomes \"" + w.preset.name + "\" in Health Connect"
                        + (old.size() == 1 ? "." : ", and so on for all " + old.size() + ".")
                        + (named ? " Those without a device get " + gear.name() + "." : "")
                        + " Times and numbers stay.")
                .setPositiveButton("Change", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        renaming = true;
                        rename(old, 0, named ? gear : Gear.NONE);
                    }
                })
                .setNegativeButton("Cancel", null).show();
    }

    private void rename(final List<Written> old, final int i, final Gear gear) {
        if (i == old.size()) {
            renaming = false;
            tell(old.size() == 1 ? "1 name changed" : old.size() + " names changed");
            render();
            return;
        }
        Written w = old.get(i);
        Writer.change(this, health, w, w.preset.gear.equals(Gear.NONE) ? w.preset.from(gear) : w.preset,
                w.start, new Health.Done() {
                    @Override public void ok() {
                        rename(old, i + 1, gear);
                    }

                    @Override public void failed(String why) {
                        renaming = false;
                        alert("Stopped after " + i + " of " + old.size(), why
                                + "\n\nTap Change again to go on.");
                        render();
                    }
                });
    }

    static String label(Written w) {
        if (w.status.equals(Written.DONE)) return "Simulated, in Health Connect";
        if (w.status.equals(Written.STOPPED)) return "Simulated, stopped early";
        if (w.status.equals(Written.FAILED)) return "Not fully written";
        if (w.status.equals(Written.REMOVED)) return "Removed from Health Connect";
        return "Running";
    }
}
