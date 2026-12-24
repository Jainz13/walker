package com.jainz.walksimulator;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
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
import com.jainz.walksimulator.core.Titles;
import com.jainz.walksimulator.core.TypedRun;
import java.util.Calendar;
import java.util.Locale;
import org.json.JSONException;
import org.json.JSONObject;

/** Types one run or walk of the list. */
public class TypedRunActivity extends BaseActivity {
    private Ui.Frame frame;
    private TypedRun d;
    private boolean isNew;
    private TextView title;
    private TextView status;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        frame = Ui.frame(this);
        String id = getIntent().getStringExtra("id");
        if (b != null) {
            try {
                d = TypedRun.fromJson(new JSONObject(b.getString("entry")));
            } catch (JSONException e) {
                d = null;
            }
        }
        if (d == null && id != null) for (TypedRun x : store.typed()) if (x.id.equals(id)) d = x;
        isNew = id == null || d == null;
        if (d == null) d = TypedRun.fresh("t" + System.currentTimeMillis(), now());
        render();
    }

    private static long now() {
        return System.currentTimeMillis() / 1000;
    }

    @Override protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putString("entry", d.toJson().toString());
    }

    @Override void render() {
        frame.clear();
        LinearLayout page = frame.page;
        Ui.fieldTitle(frame, isNew ? "New run" : "Edit run", 24);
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
        Ui.segments(p, new String[] {"Run", "Walk"}, d.run ? 0 : 1, false, new Ui.Picked() {
            @Override public void picked(int i) {
                d.run = i == 0;
                render();
            }
        });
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
        Ui.button(r, "Save", true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                String problem = d.problemIn(store.typed(), now());
                if (problem != null) {
                    alert("Not saved yet", problem);
                    return;
                }
                SetJob.result = null;
                store.saveTyped(d);
                finish();
            }
        });
        if (!isNew) {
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
        title.setText("Saved as \"" + Titles.of(d.name) + "\"");
        String problem = d.problemIn(store.typed(), now());
        status.setText(problem != null ? problem : "Pace " + Ui.clock(d.pace()) + " /km, "
                + Math.round(d.steps * 60f / d.seconds) + " steps per minute");
        status.setTextColor(getColor(problem != null ? R.color.heart : R.color.soft));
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
