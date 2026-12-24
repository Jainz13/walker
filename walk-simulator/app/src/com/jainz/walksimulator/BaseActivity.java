package com.jainz.walksimulator;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.format.DateFormat;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.TimePicker;
import android.widget.Toast;
import com.jainz.walksimulator.core.Plan;
import com.jainz.walksimulator.core.Preset;
import com.jainz.walksimulator.core.Titles;
import com.jainz.walksimulator.core.Written;
import java.util.Calendar;

/** What the screens share: writing a test, removing one, and telling the person what happened. */
abstract class BaseActivity extends Activity {
    /** Tests replace this with a stand-in for Health Connect. */
    static Health override;

    Store store;
    Health health;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = new Store(this);
        health = override != null ? override : new Health(this);
    }

    /** Redraws the screen from what is stored. */
    abstract void render();

    void tell(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }

    void alert(String title, String message) {
        if (isFinishing()) return;
        new AlertDialog.Builder(this).setTitle(title).setMessage(message)
                .setPositiveButton("OK", null).show();
    }

    boolean ready() {
        if (SetJob.current != null) {
            alert("One moment", "Several runs are being written or removed. Wait until that is done.");
            return false;
        }
        if (health.available() && health.allowed()) return true;
        alert("Not connected yet", "Allow access to Health Connect on the main screen first.");
        return false;
    }

    // ---- Writing ----

    /** The name box of a dialog, with the title it will be saved under shown below it. */
    private EditText nameBox(AlertDialog.Builder d, final Preset p) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(Ui.dp(this, 24), Ui.dp(this, 12), Ui.dp(this, 24), 0);
        Ui.text(col, "Name", 14, R.color.soft, true);
        EditText name = new EditText(this);
        name.setText(p.name);
        name.setSingleLine(true);
        name.setSelectAllOnFocus(true);
        name.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        name.setFilters(new InputFilter[] {new InputFilter.LengthFilter(Titles.LONGEST)});
        name.setContentDescription("Name of this test");
        col.addView(name, new LinearLayout.LayoutParams(-1, -2));
        final TextView preview = Ui.body(col, preview(p, p.name));
        name.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}

            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}

            @Override public void afterTextChanged(Editable e) {
                preview.setText(preview(p, e.toString()));
            }
        });
        d.setView(col);
        return name;
    }

    private static String preview(Preset p, String name) {
        return p.writeSession ? "Saved as \"" + Titles.of(name) + "\""
                : "This test saves no workout, so the name shows only in this app.";
    }

    private static Preset named(Preset p, EditText name) {
        Preset n = p.copy();
        n.name = Titles.clean(name.getText().toString());
        return n;
    }

    void askToWrite(final Preset p) {
        if (!ready()) return;
        Plan plan = Plan.of(p);
        AlertDialog.Builder ask = new AlertDialog.Builder(this);
        final EditText name = nameBox(ask, p);
        ask.setTitle("Write this test")
                .setMessage(Ui.totals(plan, plan.minutes) + "\n" + Ui.heart(plan, plan.minutes)
                        + "\n\nIt goes in as finished, all at once.")
                .setPositiveButton("End it now", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        write(named(p, name),
                                System.currentTimeMillis() / 1000 - p.totalSeconds());
                    }
                })
                .setNeutralButton("Choose start", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        chooseStart(named(p, name));
                    }
                })
                .setNegativeButton("Cancel", null).show();
    }

    interface Named {
        void go(Preset p);
    }

    void askToRunLive(final Preset p, final Named then) {
        if (!ready()) return;
        AlertDialog.Builder ask = new AlertDialog.Builder(this);
        final EditText name = nameBox(ask, p);
        ask.setTitle("Run this test live")
                .setMessage("Each minute is written as it passes, for " + p.totalMinutes() + " minutes.")
                .setPositiveButton("Start", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        then.go(named(p, name));
                    }
                })
                .setNegativeButton("Cancel", null).show();
    }

    private void chooseStart(final Preset p) {
        final Calendar c = Calendar.getInstance();
        c.add(Calendar.MINUTE, -p.totalMinutes());
        DatePickerDialog date = new DatePickerDialog(this, new DatePickerDialog.OnDateSetListener() {
            @Override public void onDateSet(DatePicker v, int year, int month, int day) {
                c.set(year, month, day);
                new TimePickerDialog(BaseActivity.this, new TimePickerDialog.OnTimeSetListener() {
                    @Override public void onTimeSet(TimePicker v, int hour, int minute) {
                        c.set(Calendar.HOUR_OF_DAY, hour);
                        c.set(Calendar.MINUTE, minute);
                        c.set(Calendar.SECOND, 0);
                        write(p, c.getTimeInMillis() / 1000);
                    }
                }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE),
                        DateFormat.is24HourFormat(BaseActivity.this)).show();
            }
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH));
        date.getDatePicker().setMaxDate(System.currentTimeMillis());
        date.show();
    }

    void write(final Preset p, final long start) {
        long now = System.currentTimeMillis() / 1000;
        long end = start + p.totalSeconds();
        if (end > now) {
            alert("That ends in the future", "Pick a start at least " + p.totalMinutes()
                    + " minutes ago, or use Run live.");
            return;
        }
        if (start < now - 30 * 86400L) {
            alert("That is too long ago", "Apps read only about the last 30 days from Health "
                    + "Connect, so pick a more recent start.");
            return;
        }
        Written other = Writer.overlapping(store, start, end);
        if (other == null) {
            writeNow(p, start);
            return;
        }
        new AlertDialog.Builder(this).setTitle("This overlaps another test")
                .setMessage(other.preset.name + " already covers " + Ui.when(this, other.start) + " to "
                        + Ui.time(this, other.end()) + ". The totals for that time would mix both.")
                .setPositiveButton("Write anyway", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        writeNow(p, start);
                    }
                })
                .setNegativeButton("Cancel", null).show();
    }

    private void writeNow(Preset p, long start) {
        final Written w = Writer.begin(p, start);
        Writer.writeWhole(this, health, w, new Health.Done() {
            @Override public void ok() {
                tell(w.preset.name + " written");
                render();
            }

            @Override public void failed(String why) {
                alert("Not fully written", why + "\n\nPart of it may be in Health Connect. "
                        + "Remove it from the list below to clean up.");
                render();
            }
        });
    }

    // ---- Removing ----

    void remove(final Written w) {
        if (!ready()) return;
        health.remove(w, new Health.Done() {
            @Override public void ok() {
                w.status = Written.REMOVED;
                store.saveWritten(w);
                render();
                removedNote();
            }

            @Override public void failed(String why) {
                alert("Not removed", why);
            }
        });
    }

    void removeEverything() {
        if (!ready()) return;
        if (LiveService.running != null) {
            alert("A live test is running", "Stop it first, then remove everything.");
            return;
        }
        new AlertDialog.Builder(this).setTitle("Remove all test data?")
                .setMessage("This removes everything Walk Simulator wrote to Health Connect. "
                        + "Your real steps and heart rate stay.")
                .setPositiveButton("Remove all", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        health.removeAll(new Health.Done() {
                            @Override public void ok() {
                                store.markAllRemoved();
                                render();
                                removedNote();
                            }

                            @Override public void failed(String why) {
                                alert("Not removed", why);
                            }
                        });
                    }
                })
                .setNegativeButton("Cancel", null).show();
    }

    private void removedNote() {
        alert("Removed from Health Connect", "Google Fit keeps its own copy of what it read. If the "
                + "test still shows there later, delete it in Google Fit as well.");
    }

    void open(Intent i, String missing) {
        try {
            startActivity(i);
        } catch (RuntimeException e) {
            tell(missing);
        }
    }
}
