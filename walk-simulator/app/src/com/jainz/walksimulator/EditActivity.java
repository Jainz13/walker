package com.jainz.walksimulator;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import com.jainz.walksimulator.core.Plan;
import com.jainz.walksimulator.core.Preset;
import com.jainz.walksimulator.core.Stage;
import org.json.JSONException;
import org.json.JSONObject;

/** Sets the values of one test, with the result drawn as they change. */
public class EditActivity extends BaseActivity {
    private Preset preset;
    private boolean isNew;
    private Ui.Frame frame;
    private LinearLayout page;
    private LinearLayout stages;
    private TextView totals;
    private LinearLayout numbers;
    private ChartView chart;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        String id = getIntent().getStringExtra("id");
        isNew = id == null;
        if (b != null) {
            try {
                preset = Preset.fromJson(new JSONObject(b.getString("preset")));
            } catch (JSONException e) {
                preset = null;
            }
        }
        if (preset == null && !isNew) preset = store.preset(id);
        if (preset == null) {
            isNew = true;
            preset = new Preset();
            preset.id = "p" + System.currentTimeMillis();
            preset.name = "New test";
            preset.stages.add(new Stage(false, 5, 110, 0));
            preset.stages.add(new Stage(true, 10, 160, 0));
        }
        frame = Ui.frame(this);
        page = frame.page;
        render();
    }

    @Override protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putString("preset", preset.toJson().toString());
    }

    @Override void render() {
        frame.clear();
        Ui.fieldTitle(frame, isNew ? "New test" : "Edit test", 24);
        chart = ChartView.add(frame.field, 130, true);
        numbers = Ui.column(this);
        frame.field.addView(numbers, new LinearLayout.LayoutParams(-1, -2));
        totals = Ui.line(frame.field, "", R.color.field_heart);
        LinearLayout top = Ui.panel(page);
        Ui.above(top, 16);
        Ui.text(top, "Name", 14, R.color.soft, false);
        EditText name = new EditText(this);
        name.setText(preset.name);
        name.setTextSize(18);
        name.setSingleLine(true);
        name.setContentDescription("Test name");
        name.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        name.setSaveEnabled(false);
        name.addTextChangedListener(new Typed() {
            @Override void typed(String s) {
                preset.name = s;
                refresh();
            }
        });
        top.addView(name, new LinearLayout.LayoutParams(-1, -2));

        Ui.heading(page, "Stages");
        Ui.body(page, "Leave heart rate empty to have it follow the effort.");
        stages = new LinearLayout(this);
        stages.setOrientation(LinearLayout.VERTICAL);
        page.addView(stages, new LinearLayout.LayoutParams(-1, -2));
        renderStages();
        LinearLayout add = Ui.row(page);
        Ui.above(add, 12);
        Ui.button(add, "Add walk", false, adder(false));
        Ui.button(add, "Add run", false, adder(true));
        Ui.spread(add);

        Ui.heading(page, "Heart rate");
        LinearLayout heart = Ui.panel(page);
        toggle(heart, "Natural curve", "Rises, recovers and creeps up on long runs. Turn off for exact "
                + "flat values.", preset.natural, new Flag() {
                    @Override public void set(boolean v) {
                        preset.natural = v;
                    }
                });
        number(heart, "Random variation (bpm)", preset.variation, new Number() {
            @Override public void set(int v) {
                preset.variation = v;
            }
        });
        number(heart, "Seconds between readings", preset.sampleSeconds, new Number() {
            @Override public void set(int v) {
                preset.sampleSeconds = v;
            }
        });
        number(heart, "Resting heart rate", preset.restingHr, new Number() {
            @Override public void set(int v) {
                preset.restingHr = v;
            }
        });
        number(heart, "Maximum heart rate", preset.maxHr, new Number() {
            @Override public void set(int v) {
                preset.maxHr = v;
            }
        });
        number(heart, "Fitness (VO2 max)", preset.fitness, new Number() {
            @Override public void set(int v) {
                preset.fitness = v;
            }
        });

        Ui.heading(page, "Distance and session");
        LinearLayout more = Ui.panel(page);
        number(more, "Walking step (cm)", preset.walkStepCm, new Number() {
            @Override public void set(int v) {
                preset.walkStepCm = v;
            }
        });
        number(more, "Running step (cm)", preset.runStepCm, new Number() {
            @Override public void set(int v) {
                preset.runStepCm = v;
            }
        });
        toggle(more, "Write distance", "Steps times step length.", preset.writeDistance, new Flag() {
            @Override public void set(boolean v) {
                preset.writeDistance = v;
            }
        });
        toggle(more, "Write a workout", "Adds one walking or running session around the steps.",
                preset.writeSession, new Flag() {
                    @Override public void set(boolean v) {
                        preset.writeSession = v;
                    }
                });

        LinearLayout r = Ui.row(page);
        Ui.above(r, 20);
        Ui.button(r, "Save", true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                save();
            }
        });
        if (!isNew) {
            Ui.button(r, "Copy", false, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    preset = preset.copy();
                    preset.id = "p" + System.currentTimeMillis();
                    preset.name = preset.name + " copy";
                    isNew = true;
                    render();
                    tell("This is a copy. Save it to keep it.");
                }
            });
            Ui.button(r, "Delete", false, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    delete();
                }
            });
        }
        Ui.spread(r);
        refresh();
    }

    private void renderStages() {
        stages.removeAllViews();
        for (int i = 0; i < preset.stages.size(); i++) stage(i);
    }

    private void stage(final int index) {
        final Stage s = preset.stages.get(index);
        LinearLayout p = Ui.panel(stages);
        LinearLayout head = Ui.row(p);
        TextView t = Ui.text(head, (index + 1) + ". " + (s.run ? "Run" : "Walk"), 16, R.color.ink, true);
        t.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        TextView swap = Ui.button(head, s.run ? "Make it a walk" : "Make it a run", false,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        s.run = !s.run;
                        s.cadence = s.run ? 160 : 110;
                        renderStages();
                        refresh();
                    }
                });
        TextView drop = Ui.button(head, "Remove", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                preset.stages.remove(index);
                renderStages();
                refresh();
            }
        });
        drop.setContentDescription("Remove stage " + (index + 1));
        swap.setContentDescription("Stage " + (index + 1) + ": " + swap.getText());
        ((LinearLayout.LayoutParams) drop.getLayoutParams()).setMarginStart(Ui.dp(this, 8));
        number(p, "Minutes", s.minutes, new Number() {
            @Override public void set(int v) {
                s.minutes = v;
            }
        });
        number(p, "Steps per minute", s.cadence, new Number() {
            @Override public void set(int v) {
                s.cadence = v;
            }
        });
        number(p, "Heart rate (bpm)", s.targetHr, new Number() {
            @Override public void set(int v) {
                s.targetHr = v;
            }
        }).setHint("auto");
    }

    private View.OnClickListener adder(final boolean run) {
        return new View.OnClickListener() {
            @Override public void onClick(View v) {
                preset.stages.add(new Stage(run, 5, run ? 160 : 110, 0));
                renderStages();
                refresh();
            }
        };
    }

    private void refresh() {
        String problem = preset.problem();
        totals.setText(problem == null ? "" : problem);
        totals.setVisibility(problem == null ? View.GONE : View.VISIBLE);
        chart.setVisibility(problem == null ? View.VISIBLE : View.INVISIBLE);
        numbers.removeAllViews();
        if (problem != null) return;
        Plan plan = Plan.of(preset);
        chart.show(plan, plan.minutes);
        Ui.stats(numbers, plan, plan.minutes, true, 30);
    }

    private void save() {
        String problem = preset.problem();
        if (problem != null) {
            alert("Not saved yet", problem);
            return;
        }
        preset.name = preset.name.trim();
        store.savePreset(preset);
        finish();
    }

    private void delete() {
        new AlertDialog.Builder(this).setTitle("Delete " + preset.name + "?")
                .setMessage("Anything it already wrote stays in the list until you remove it there.")
                .setPositiveButton("Delete", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        store.deletePreset(preset.id);
                        finish();
                    }
                })
                .setNegativeButton("Cancel", null).show();
    }

    // ---- Fields ----

    private interface Number {
        void set(int v);
    }

    private interface Flag {
        void set(boolean v);
    }

    private abstract static class Typed implements TextWatcher {
        abstract void typed(String s);

        @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}

        @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}

        @Override public void afterTextChanged(Editable e) {
            typed(e.toString());
        }
    }

    private EditText number(LinearLayout parent, String label, int value, final Number to) {
        LinearLayout r = Ui.row(parent);
        TextView t = Ui.text(r, label, 15, R.color.ink, false);
        t.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_NUMBER);
        e.setGravity(Gravity.END);
        e.setTextSize(16);
        e.setMinHeight(Ui.dp(this, 48));
        e.setSaveEnabled(false);
        e.setSelectAllOnFocus(true);
        e.setContentDescription(label);
        if (value != 0 || !label.startsWith("Heart rate")) e.setText(String.valueOf(value));
        e.addTextChangedListener(new Typed() {
            @Override void typed(String s) {
                int v = 0;
                try {
                    if (!s.isEmpty()) v = Integer.parseInt(s);
                } catch (NumberFormatException x) {
                    v = Integer.MAX_VALUE / 4;
                }
                to.set(v);
                refresh();
            }
        });
        r.addView(e, new LinearLayout.LayoutParams(Ui.dp(this, 84), -2));
        return e;
    }

    private void toggle(LinearLayout parent, String label, String help, boolean on, final Flag to) {
        LinearLayout r = Ui.row(parent);
        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        r.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        Ui.text(words, label, 15, R.color.ink, false);
        Ui.text(words, help, 13, R.color.soft, false);
        Switch s = new Switch(this);
        s.setChecked(on);
        s.setSaveEnabled(false);
        s.setMinHeight(Ui.dp(this, 48));
        s.setContentDescription(label);
        s.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton b, boolean v) {
                to.set(v);
                refresh();
            }
        });
        r.addView(s);
        r.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
    }
}
