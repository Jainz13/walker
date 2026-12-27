package com.jainz.walksimulator;

import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import com.jainz.walksimulator.core.Gear;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.json.JSONException;
import org.json.JSONObject;

/** Picks the device a test is written as coming from. A tap on one is all it takes. */
public class GearActivity extends BaseActivity {
    private static final String GEAR = "gear";
    private static final String[] SHORT_KINDS = {"Watch", "Band", "Ring", "Strap", "Phone"};

    private Ui.Frame frame;
    private Gear chosen;
    private int group;
    /** What is being typed for a device that isn't listed. */
    private int kind;
    private String maker = "";
    private String model = "";

    static Intent pick(Context c, Gear now) {
        return new Intent(c, GearActivity.class).putExtra(GEAR, now.toJson().toString());
    }

    /** The device in a result or a request, or otherwise if there is none. */
    static Gear picked(Intent i, Gear otherwise) {
        String s = i == null ? null : i.getStringExtra(GEAR);
        if (s == null) return otherwise;
        try {
            return Gear.fromJson(new JSONObject(s));
        } catch (JSONException e) {
            return otherwise;
        }
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        frame = Ui.frame(this);
        chosen = picked(getIntent(), store.gear());
        if (b != null) {
            group = b.getInt("group");
            kind = b.getInt("kind");
            maker = b.getString("maker");
            model = b.getString("model");
        } else {
            open();
        }
        render();
    }

    @Override protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putInt("group", group);
        b.putInt("kind", kind);
        b.putString("maker", maker);
        b.putString("model", model);
    }

    /**
     * Starts on the group that holds the chosen device, or on the first when there is none yet. One
     * that was typed is filled in again.
     */
    private void open() {
        if (chosen.equals(Gear.NONE)) return;
        for (int i = 0; i < Gear.GROUPS.length; i++) {
            if (devices(i).contains(chosen)) {
                group = i;
                return;
            }
        }
        for (int i = 0; i < Gear.KINDS.length; i++) if (Gear.KINDS[i].equals(chosen.kind)) kind = i;
        maker = chosen.maker;
        model = chosen.model;
    }

    private static Gear thisPhone() {
        return new Gear(Gear.PHONE, Build.MANUFACTURER, Build.MODEL);
    }

    private static List<Gear> devices(int group) {
        List<Gear> l = new ArrayList<Gear>();
        if (group == 1) l.add(thisPhone());
        l.addAll(Arrays.asList(Gear.group(group)));
        return l;
    }

    @Override void render() {
        frame.clear();
        Ui.fieldTitle(frame, "Device", 24);
        Ui.line(frame.field, "Every entry names the device you pick.", R.color.field_soft);
        Ui.above(Ui.segments(frame.field, Gear.GROUPS, group, true, new Ui.Picked() {
            @Override public void picked(int i) {
                group = i;
                render();
            }
        }), 14);
        List<Gear> l = devices(group);
        for (int i = 0; i < l.size(); i++) row(l.get(i), i == 0);

        Ui.heading(frame.page, "Not on the list?");
        LinearLayout p = Ui.panel(frame.page);
        Ui.segments(p, SHORT_KINDS, kind, false, new Ui.Picked() {
            @Override public void picked(int i) {
                kind = i;
                render();
            }
        });
        field(p, "Brand", maker, new Typed() {
            @Override void typed(String s) {
                maker = s;
            }
        });
        field(p, "Model", model, new Typed() {
            @Override void typed(String s) {
                model = s;
            }
        });
        View use = Ui.button(p, "Use this device", true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                choose(new Gear(Gear.KINDS[kind], maker, model));
            }
        });
        Ui.wide(use);
        Ui.above(use, 12);
    }

    private void row(final Gear g, boolean first) {
        LinearLayout r = Ui.item(frame.page, first, new View.OnClickListener() {
            @Override public void onClick(View v) {
                choose(g);
            }
        });
        boolean phone = g.equals(thisPhone());
        boolean garmin = group == 0 && g.maker.isEmpty();
        Ui.words(r, phone ? "This phone" : g.name(), phone ? g.name() + ". " + g.about()
                : garmin ? "Like Garmin Connect's own entries" : g.about());
        if (g.equals(chosen)) Ui.text(r, "Chosen", 14, R.color.action, true);
    }

    private void choose(Gear g) {
        setResult(RESULT_OK, new Intent().putExtra(GEAR, g.toJson().toString()));
        finish();
    }

    private abstract static class Typed implements TextWatcher {
        abstract void typed(String s);

        @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}

        @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}

        @Override public void afterTextChanged(Editable e) {
            typed(e.toString());
        }
    }

    private void field(LinearLayout parent, String label, String value, Typed to) {
        Ui.above(Ui.text(parent, label, 14, R.color.soft, false), 12);
        EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        e.setSingleLine(true);
        e.setTextSize(16);
        e.setMinHeight(Ui.dp(this, 48));
        e.setSaveEnabled(false);
        e.setContentDescription(label);
        e.setFilters(new InputFilter[] {new InputFilter.LengthFilter(Gear.LONGEST)});
        e.setText(value);
        e.addTextChangedListener(to);
        parent.addView(e, new LinearLayout.LayoutParams(-1, -2));
    }
}
