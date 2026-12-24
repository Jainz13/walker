package com.jainz.walksimulator.demo;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.DialogInterface;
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
import com.jainz.walksimulator.R;
import com.jainz.walksimulator.Ui;
import java.util.Calendar;
import java.util.Locale;
import org.json.JSONException;
import org.json.JSONObject;

/** Changes one entry of the demo log. */
public class DemoEditActivity extends DemoScreen {
    private DemoRun d;
    private boolean isNew;
    private TextView status;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        String id = getIntent().getStringExtra("id");
        isNew = id == null;
        if (b != null) {
            try {
                d = DemoRun.fromJson(new JSONObject(b.getString("entry")));
            } catch (JSONException e) {
                d = null;
            }
        }
        if (d == null && !isNew) d = store.get(id);
        if (d == null) {
            isNew = true;
            d = new DemoRun();
            d.id = "d" + System.currentTimeMillis();
            d.seed = (int) (System.currentTimeMillis() % 100_000);
            d.name = "Run";
            d.metres = 5000;
            d.seconds = 1800;
            d.steps = 4900;
            d.averageHr = 146;
            d.maxHr = 165;
            d.start = System.currentTimeMillis() / 1000 / 60 * 60 - 3600;
        }
        render();
    }

    @Override protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putString("entry", d.toJson().toString());
    }

    private void render() {
        frame.clear();
        Ui.fieldTitle(frame, isNew ? "New activity" : "Edit activity", 24);
        LinearLayout p = Ui.panel(page);
        Ui.above(p, 16);
        Ui.text(p, "Name", 14, R.color.soft, false);
        EditText name = field(d.name, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES,
                "Name", new Typed() {
                    @Override void typed(String s) {
                        d.name = s;
                    }
                });
        name.setFilters(new InputFilter[] {new InputFilter.LengthFilter(DemoRun.LONGEST_NAME)});
        p.addView(name, new LinearLayout.LayoutParams(-1, -2));
        Ui.segments(p, new String[] {"Run", "Walk"}, d.run ? 0 : 1, false, new Ui.Picked() {
            @Override public void picked(int i) {
                d.run = i == 0;
                render();
            }
        });
        LinearLayout when = Ui.row(p);
        Ui.above(when, 8);
        Ui.button(when, day(d.start), false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                pickDay();
            }
        });
        Ui.button(when, time(d.start), false, new View.OnClickListener() {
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
                if (d.problem() != null) {
                    new AlertDialog.Builder(DemoEditActivity.this).setTitle("Not saved yet")
                            .setMessage(d.problem()).setPositiveButton("OK", null).show();
                    return;
                }
                store.save(d);
                finish();
            }
        });
        if (!isNew) {
            Ui.button(r, "Delete", false, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    new AlertDialog.Builder(DemoEditActivity.this).setTitle("Delete " + d.name + "?")
                            .setPositiveButton("Delete", new DialogInterface.OnClickListener() {
                                @Override public void onClick(DialogInterface x, int which) {
                                    store.delete(d.id);
                                    finish();
                                }
                            })
                            .setNegativeButton("Cancel", null).show();
                }
            });
        }
        Ui.spread(r);
        refresh();
    }

    private void refresh() {
        if (status == null) return;
        String problem = d.problem();
        status.setText(problem != null ? problem : "Pace " + DemoRun.clock(d.pace()) + " /km, "
                + d.cadence() + " steps per minute");
        status.setTextColor(getColor(problem != null ? R.color.heart : R.color.soft));
    }

    private void pickDay() {
        final Calendar c = Calendar.getInstance();
        c.setTimeInMillis(d.start * 1000);
        new DatePickerDialog(this, new DatePickerDialog.OnDateSetListener() {
            @Override public void onDateSet(DatePicker v, int year, int month, int day) {
                c.set(year, month, day);
                d.start = c.getTimeInMillis() / 1000;
                render();
            }
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void pickTime() {
        final Calendar c = Calendar.getInstance();
        c.setTimeInMillis(d.start * 1000);
        new TimePickerDialog(this, new TimePickerDialog.OnTimeSetListener() {
            @Override public void onTimeSet(TimePicker v, int hour, int minute) {
                c.set(Calendar.HOUR_OF_DAY, hour);
                c.set(Calendar.MINUTE, minute);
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
        // Six digits at most, so the total never runs over.
        e.setFilters(new InputFilter[] {new InputFilter.LengthFilter(6)});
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
