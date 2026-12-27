package com.jainz.walksimulator;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.View;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.TimePicker;
import com.jainz.walksimulator.core.Gear;
import com.jainz.walksimulator.core.Preset;
import com.jainz.walksimulator.core.Titles;
import com.jainz.walksimulator.core.TypedRun;
import com.jainz.walksimulator.core.Written;
import java.util.Calendar;
import java.util.Collections;
import java.util.Locale;
import org.json.JSONException;
import org.json.JSONObject;

/** Types one run or walk: one of the list, or over the numbers of a test that is already written. */
public class TypedRunActivity extends BaseActivity {
    private static final int PICK_GEAR = 1;
    private static final String WRITTEN = "written";

    private Ui.Frame frame;
    /** The written test being changed, or null for a run of the list. */
    private Written written;
    /** Its numbers before anything was typed. */
    private TypedRun was;
    private boolean changing;
    private TypedRun d;
    private boolean isNew;
    private TextView title;
    private TextView status;

    /** Opens a written test for changing. */
    static Intent edit(Context c, Written w) {
        return new Intent(c, TypedRunActivity.class).putExtra(WRITTEN, w.id);
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        frame = Ui.frame(this);
        String id = getIntent().getStringExtra("id");
        String w = getIntent().getStringExtra(WRITTEN);
        if (w != null) {
            written = store.written(w);
            if (written == null) {
                finish();
                return;
            }
        }
        if (b != null) {
            try {
                d = TypedRun.fromJson(new JSONObject(b.getString("entry", "{}")));
            } catch (JSONException e) {
                d = null;
            }
        }
        if (d == null && id != null) for (TypedRun x : store.typed()) if (x.id.equals(id)) d = x;
        if (written != null) {
            was = TypedRun.of(written);
            if (d == null) d = was.copy();
        }
        isNew = written == null && (id == null || d == null);
        if (d == null) {
            d = TypedRun.fresh("t" + System.currentTimeMillis(), now());
            d.gear = store.gear();
        }
        render();
    }

    /** What is wrong, or null. */
    private String problem() {
        if (written == null) return d.problemIn(store.typed(), now());
        // Numbers that were accepted once can stay, also where typing them anew would be refused.
        if (!d.sameNumbers(was)) return d.problemIn(Collections.<TypedRun>emptyList(), now());
        return Titles.of(d.name).isEmpty() ? "Give it a name." : d.problemWithTime(now());
    }

    @Override protected void onActivityResult(int code, int result, Intent data) {
        if (code != PICK_GEAR || result != RESULT_OK) return;
        d.gear = GearActivity.picked(data, d.gear);
        render();
    }

    private static long now() {
        return System.currentTimeMillis() / 1000;
    }

    @Override protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        if (d != null) b.putString("entry", d.toJson().toString());
    }

    @Override void render() {
        frame.clear();
        LinearLayout page = frame.page;
        Ui.fieldTitle(frame, written != null ? "Edit what's written" : isNew ? "New run" : "Edit run", 24);
        title = Ui.line(frame.field, "", R.color.field_soft);

        LinearLayout p = Ui.panel(page);
        Ui.above(p, 16);
        Ui.text(p, "Name", 14, R.color.soft, false);
        EditText name = field(d.name, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES,
                "Name", new Typed() {
                    @Override void typed(String s) {
                        d.name = s;
                    }
                });
        name.setFilters(new InputFilter[] {new InputFilter.LengthFilter(Titles.LONGEST)});
        p.addView(name, new LinearLayout.LayoutParams(-1, -2));
        // The watch's heart rate test and a day of steps are neither.
        if (written == null || !written.preset.isHold() && !written.preset.isDay()) {
            Ui.segments(p, new String[] {"Run", "Walk"}, d.run ? 0 : 1, false, new Ui.Picked() {
                @Override public void picked(int i) {
                    d.run = i == 0;
                    render();
                }
            });
        }
        LinearLayout when = Ui.row(p);
        Ui.above(when, 8);
        Ui.button(when, Ui.day(d.start), false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                pickDay();
            }
        });
        Ui.button(when, Ui.time(this, d.start), false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                pickTime();
            }
        });
        Ui.spread(when);
        Ui.choice(p, "Device", d.gear.name(), false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivityForResult(GearActivity.pick(TypedRunActivity.this, d.gear), PICK_GEAR);
            }
        });
        if (!d.gear.workout() || !d.gear.steps()) Ui.body(p, d.gear.about() + ".");

        LinearLayout n = Ui.panel(page);
        line(n, "Distance (km)", field(String.format(Locale.US, "%.2f", d.metres / 1000.0),
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL, "Distance", new Typed() {
                    @Override void typed(String s) {
                        try {
                            d.metres = (int) Math.min(1e9, Math.round(Double.parseDouble(s) * 1000));
                        } catch (NumberFormatException e) {
                            d.metres = 0;
                        }
                    }
                }));
        final int[] hms = {d.seconds / 3600, d.seconds / 60 % 60, d.seconds % 60};
        String[] parts = {"Hours", "Minutes", "Seconds"};
        for (int i = 0; i < 3; i++) {
            final int part = i;
            line(n, parts[i], number(hms[i], parts[i], new Number() {
                @Override public void set(int v) {
                    hms[part] = v;
                    d.seconds = hms[0] * 3600 + hms[1] * 60 + hms[2];
                }
            }));
        }
        line(n, "Steps", number(d.steps, "Steps", new Number() {
            @Override public void set(int v) {
                d.steps = v;
            }
        }));
        line(n, "Average heart rate", number(d.averageHr, "Average heart rate", new Number() {
            @Override public void set(int v) {
                d.averageHr = v;
            }
        }));
        line(n, "Highest heart rate", number(d.maxHr, "Highest heart rate", new Number() {
            @Override public void set(int v) {
                d.maxHr = v;
            }
        }));
        status = Ui.body(n, "");

        LinearLayout r = Ui.row(page);
        Ui.above(r, 20);
        Ui.button(r, written != null ? "Save changes" : "Save", true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                String problem = problem();
                if (problem != null) {
                    alert("Not saved yet", problem);
                    return;
                }
                if (written != null) {
                    askToChange();
                    return;
                }
                SetJob.result = null;
                store.saveTyped(d);
                finish();
            }
        });
        if (written != null) {
            Ui.button(r, "Cancel", false, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    finish();
                }
            });
        } else if (!isNew) {
            Ui.button(r, "Delete", false, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    SetJob.result = null;
                    store.deleteTyped(d.id);
                    finish();
                }
            });
        }
        Ui.spread(r);
        refresh();
    }

    private void refresh() {
        if (status == null) return;
        boolean workout = d.gear.workout() && (written == null || written.preset.writeSession);
        title.setText(workout ? "Saved as \"" + Titles.of(d.name) + "\""
                : "No workout is saved, so the name shows only in this app.");
        String problem = problem();
        status.setText(problem != null ? problem : "Pace " + Ui.clock(d.pace()) + " /km, "
                + Math.round(d.steps * 60f / d.seconds) + " steps per minute");
        status.setTextColor(getColor(problem != null ? R.color.heart : R.color.soft));
    }

    // ---- Changing what is written ----

    private void askToChange() {
        if (!ready() || changing) return;
        Written other = Writer.overlapping(store, d.start, d.end(), written.id);
        if (other == null) {
            change();
            return;
        }
        new AlertDialog.Builder(this).setTitle("This overlaps another test")
                .setMessage(other.preset.name + " already covers " + Ui.when(this, other.start) + " to "
                        + Ui.time(this, other.end()) + ". The totals for that time would mix both.")
                .setPositiveButton("Save anyway", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface i, int which) {
                        change();
                    }
                })
                .setNegativeButton("Cancel", null).show();
    }

    private void change() {
        changing = true;
        final Preset p = d.over(written);
        Writer.change(this, health, written, p, d.start, new Health.Done() {
            @Override public void ok() {
                tell(p.name + " changed");
                finish();
            }

            @Override public void failed(String why) {
                changing = false;
                // The list may hold the newer version by now, which the next try has to go over.
                Written w = store.written(written.id);
                if (w != null) written = w;
                alert("Not fully changed", why + "\n\nPart of the change may be in Health Connect. "
                        + "Save again, or remove the test.");
            }
        });
    }

    private void pickDay() {
        final Calendar c = Calendar.getInstance();
        c.setTimeInMillis(d.start * 1000);
        DatePickerDialog p = new DatePickerDialog(this, new DatePickerDialog.OnDateSetListener() {
            @Override public void onDateSet(DatePicker v, int year, int month, int day) {
                c.set(year, month, day);
                d.start = c.getTimeInMillis() / 1000;
                render();
            }
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH));
        p.getDatePicker().setMaxDate(System.currentTimeMillis());
        p.getDatePicker().setMinDate(System.currentTimeMillis() - TypedRun.DAYS_BACK * 86400_000L);
        p.show();
    }

    private void pickTime() {
        final Calendar c = Calendar.getInstance();
        c.setTimeInMillis(d.start * 1000);
        new TimePickerDialog(this, new TimePickerDialog.OnTimeSetListener() {
            @Override public void onTimeSet(TimePicker v, int hour, int minute) {
                c.set(Calendar.HOUR_OF_DAY, hour);
                c.set(Calendar.MINUTE, minute);
                c.set(Calendar.SECOND, 0);
                d.start = c.getTimeInMillis() / 1000;
                render();
            }
        }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), DateFormat.is24HourFormat(this)).show();
    }

    // ---- Fields ----

    private interface Number {
        void set(int v);
    }

    private abstract class Typed implements TextWatcher {
        abstract void typed(String s);

        @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}

        @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}

        @Override public void afterTextChanged(Editable e) {
            typed(e.toString());
            refresh();
        }
    }

    private EditText field(String value, int type, String label, Typed to) {
        EditText e = new EditText(this);
        e.setInputType(type);
        e.setSingleLine(true);
        e.setTextSize(16);
        e.setMinHeight(Ui.dp(this, 48));
        e.setSaveEnabled(false);
        e.setContentDescription(label);
        e.setText(value);
        e.addTextChangedListener(to);
        return e;
    }

    private EditText number(int value, String label, final Number to) {
        EditText e = field(String.valueOf(value), InputType.TYPE_CLASS_NUMBER, label, new Typed() {
            @Override void typed(String s) {
                to.set(s.isEmpty() ? 0 : Integer.parseInt(s));
            }
        });
        // Five digits at most, so no total can run over.
        e.setFilters(new InputFilter[] {new InputFilter.LengthFilter(5)});
        e.setSelectAllOnFocus(true);
        return e;
    }

    private void line(LinearLayout parent, String label, EditText e) {
        LinearLayout r = Ui.row(parent);
        TextView t = Ui.text(r, label, 15, R.color.ink, false);
        t.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        e.setGravity(Gravity.END);
        r.addView(e, new LinearLayout.LayoutParams(Ui.dp(this, 96), -2));
    }
}
