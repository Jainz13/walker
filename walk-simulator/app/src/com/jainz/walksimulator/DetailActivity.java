package com.jainz.walksimulator;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.jainz.walksimulator.core.Gear;
import com.jainz.walksimulator.core.Plan;
import com.jainz.walksimulator.core.Preset;
import com.jainz.walksimulator.core.Stage;
import com.jainz.walksimulator.core.Written;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The exact numbers of one written test. */
public class DetailActivity extends BaseActivity {
    private static final int SAVE = 1;
    private Ui.Frame frame;
    private LinearLayout page;
    private Written test;
    private Plan plan;
    private String checked;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        frame = Ui.frame(this);
        page = frame.page;
    }

    @Override protected void onResume() {
        super.onResume();
        render();
    }

    @Override void render() {
        test = store.written(getIntent().getStringExtra("id"));
        if (test == null) {
            finish();
            return;
        }
        plan = Plan.of(test.preset);
        final int n = test.minutesWritten;
        final boolean removed = test.status.equals(Written.REMOVED);
        frame.clear();
        LinearLayout f = frame.field;
        Ui.above(Ui.simulated(f, test.preset.name, 26, true), 8);
        Ui.line(f, Ui.when(this, test.start) + " to " + Ui.time(this, test.end()) + "\n"
                + MainActivity.label(test)
                + (test.sessionWritten ? "\nWorkout name: " + test.title : "")
                + (test.preset.gear.equals(Gear.NONE) ? "" : "\nDevice: " + test.preset.gear.name()),
                R.color.field_soft);
        ChartView.add(f, 150, true).show(plan, n);
        Ui.stats(f, plan, n, true, 30);
        if (!removed) {
            LinearLayout r = Ui.row(f);
            Ui.above(r, 20);
            if (n > 0) {
                Ui.fieldButton(r, "Edit", true, new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        if (test.id.equals(LiveService.running)) alert("Still running", "Stop it first.");
                        else startActivity(TypedRunActivity.edit(DetailActivity.this, test));
                    }
                });
            }
            Ui.fieldButton(r, "Remove", false, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (test.id.equals(LiveService.running)) alert("Still running", "Stop it first.");
                    else remove(test);
                }
            });
            Ui.spread(r);
            TextView check = Ui.fieldButton(f, "Check what's stored", false, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    check();
                }
            });
            Ui.wide(check);
            Ui.above(check, 8);
        }
        if (checked != null) Ui.above(Ui.line(f, checked, R.color.on_field), 14);

        LinearLayout r = Ui.row(page);
        Ui.above(r, 16);
        Ui.button(r, "Write again", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                askToWrite(test.preset);
            }
        });
        Ui.button(r, "Save as CSV", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                save();
            }
        });
        Ui.spread(r);
        Ui.above(Ui.body(page, (test.preset.savesHeart() ? "One heart rate reading every "
                + (test.preset.sampleSeconds == 1 ? "second" : test.preset.sampleSeconds + " seconds")
                + ", " + Ui.count(plan.firstSample(n)) + " in all, from " + plan.minHr(n) + " to "
                + plan.maxHr(n) + " bpm. " : "") + "All of it is labelled as a manual entry."), 14);

        Ui.heading(page, "By stage");
        LinearLayout stages = Ui.panel(page);
        cells(stages, true, "Stage", "Steps", "Distance", "Avg bpm");
        if (test.preset.typed != null) {
            // Typed totals stretch or shrink the stages, so there is one line for all of it.
            stage(stages, test.preset.isRun(), 0, n);
        } else {
            int m = 0;
            for (Stage s : test.preset.stages) {
                int to = Math.min(n, m + s.minutes);
                if (to <= m) break;
                stage(stages, s.run, m, to);
                m += s.minutes;
            }
        }
        Ui.heading(page, "By minute");
        LinearLayout minutes = Ui.panel(page);
        cells(minutes, true, "Starts", "Steps", "Metres", "Avg bpm");
        int most = Math.min(n, 180);
        for (int i = 0; i < most; i++) {
            cells(minutes, false, Ui.time(this, test.start + i * 60L),
                    or(test.preset.savesSteps(), String.valueOf(plan.steps[i])),
                    or(test.preset.savesDistance(), String.format(Locale.getDefault(), "%.1f", plan.metres[i])),
                    or(test.preset.savesHeart(), bpm(plan.averageHr(i, i + 1))));
        }
        if (n > most) Ui.body(minutes, "The CSV has all " + n + " minutes.");
        if (removed) {
            Ui.above(Ui.button(page, "Take off this list", false, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    store.forgetWritten(test.id);
                    finish();
                }
            }), 16);
        }
    }

    private static String bpm(double v) {
        return String.format(Locale.getDefault(), "%.1f", v);
    }

    /** A value, or a dash where nothing was saved. */
    private static String or(boolean saved, String value) {
        return saved ? value : "-";
    }

    private void stage(LinearLayout parent, boolean run, int from, int to) {
        Preset p = test.preset;
        cells(parent, false, (p.isHold() ? "Hold " : p.isDay() ? "Day, " : run ? "Run " : "Walk ")
                + (to - from) + " min",
                or(p.savesSteps(), Ui.count(plan.totalSteps(to) - plan.totalSteps(from))),
                or(p.savesDistance(), Ui.km(plan.totalMetres(to) - plan.totalMetres(from))),
                or(p.savesHeart(), bpm(plan.averageHr(from, to))));
    }

    private void cells(LinearLayout parent, boolean head, String... values) {
        LinearLayout r = Ui.row(parent);
        for (int i = 0; i < values.length; i++) {
            TextView t = Ui.text(r, values[i], 14, head ? R.color.soft : R.color.ink, head);
            t.setGravity(i == 0 ? Gravity.START : Gravity.END);
            t.setFontFeatureSettings("tnum");
            t.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 5));
            t.setLayoutParams(new LinearLayout.LayoutParams(0, -2, i == 0 ? 1.3f : 1));
        }
    }

    private void check() {
        if (!ready()) return;
        health.check(test, new Health.Checked() {
            @Override public void read(long steps, int records, double metres, List<Integer> bpm) {
                checked = compare(plan, test, steps, metres, bpm);
                render();
            }

            @Override public void failed(String why) {
                alert("Couldn't check", why);
            }
        });
    }

    /** Says whether Health Connect holds exactly what the plan says. */
    static String compare(Plan plan, Written w, long steps, double metres, List<Integer> bpm) {
        int n = w.minutesWritten;
        Preset p = w.preset;
        int walked = p.savesSteps() ? plan.totalSteps(n) : 0;
        int samples = p.savesHeart() ? plan.firstSample(n) : 0;
        long sum = 0, planned = 0;
        for (int b : bpm) sum += b;
        for (int i = 0; i < samples; i++) planned += plan.bpm[i];
        boolean distance = Math.abs(metres - (p.savesDistance() ? plan.totalMetres(n) : 0)) < 0.5;
        boolean same = steps == walked && bpm.size() == samples && sum == planned && distance;
        List<String> parts = new ArrayList<String>();
        if (walked > 0 || steps > 0) {
            parts.add((same ? "" : Ui.count(steps) + " of ") + Ui.count(walked) + " steps");
        }
        if (samples > 0 || !bpm.isEmpty()) {
            parts.add((same ? "" : Ui.count(bpm.size()) + " of ") + Ui.count(samples) + " heart rate readings");
        }
        return (same ? "Health Connect holds exactly these numbers: "
                : "Health Connect holds something different: ")
                + (parts.isEmpty() ? "none" : parts.size() == 1 ? parts.get(0)
                : parts.get(0) + " and " + parts.get(1)) + ".";
    }

    private void save() {
        String name = test.preset.name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-");
        try {
            startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE).setType("text/csv")
                    .putExtra(Intent.EXTRA_TITLE, name + "-" + test.start + ".csv"), SAVE);
        } catch (RuntimeException e) {
            tell("No app here can save files.");
        }
    }

    @Override protected void onActivityResult(int code, int result, Intent data) {
        if (code != SAVE || result != RESULT_OK || data == null || data.getData() == null) return;
        Uri to = data.getData();
        try (OutputStream o = getContentResolver().openOutputStream(to, "wt")) {
            o.write(plan.toCsv(test.id, test.start, test.minutesWritten, test.sessionWritten)
                    .getBytes(StandardCharsets.UTF_8));
            tell("Saved");
        } catch (Exception e) {
            alert("Not saved", "The file couldn't be written there.");
        }
    }
}
