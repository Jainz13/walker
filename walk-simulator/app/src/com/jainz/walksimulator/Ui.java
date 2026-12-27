package com.jainz.walksimulator;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.jainz.walksimulator.core.Plan;
import java.util.Date;
import java.util.Locale;

/**
 * The look of every screen in one place: a deep teal field at the top that holds the numbers and
 * the chart, and a quiet page under it.
 */
public final class Ui {
    private Ui() {}

    public static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    // ---- The frame of a screen ----

    /** root holds the scrolling part and, under it, anything that stays put. */
    public static final class Frame {
        public LinearLayout root;
        public ScrollView scroll;
        public LinearLayout field;
        public LinearLayout page;

        public void clear() {
            field.removeAllViews();
            page.removeAllViews();
        }
    }

    public static Frame frame(Activity a) {
        Frame f = new Frame();
        f.root = column(a);
        f.scroll = new ScrollView(a);
        f.scroll.setFillViewport(true);
        f.scroll.setVerticalScrollBarEnabled(false);
        LinearLayout all = column(a);
        f.field = column(a);
        f.field.setPadding(dp(a, 20), dp(a, 12), dp(a, 20), dp(a, 20));
        f.field.setBackgroundColor(a.getColor(R.color.field));
        f.page = column(a);
        f.page.setPadding(dp(a, 20), 0, dp(a, 20), dp(a, 32));
        all.addView(f.field, new LinearLayout.LayoutParams(-1, -2));
        all.addView(f.page, new LinearLayout.LayoutParams(-1, -2));
        f.scroll.addView(all, new ScrollView.LayoutParams(-1, -2));
        f.root.addView(f.scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        a.setContentView(f.root);
        return f;
    }

    public static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    /** The screen's name in the field; returns the row, so an action can sit beside it. */
    public static LinearLayout fieldTitle(Frame f, CharSequence s, float sp) {
        LinearLayout r = row(f.field);
        r.setMinimumHeight(dp(r.getContext(), 48));
        TextView t = text(r, s, sp, R.color.on_field, true);
        t.setAccessibilityHeading(true);
        t.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        return r;
    }

    public static final String[] TABS = {"Tests", "Written", "Arrived"};

    /** The three places of the app, fixed at the bottom. */
    static void tabs(Frame f, int chosen, final Picked l) {
        Context c = f.root.getContext();
        while (f.root.getChildCount() > 1) f.root.removeViewAt(1);
        View line = new View(c);
        line.setBackgroundColor(c.getColor(R.color.line));
        f.root.addView(line, new LinearLayout.LayoutParams(-1, dp(c, 1)));
        LinearLayout r = row(f.root);
        r.setPadding(dp(c, 12), dp(c, 6), dp(c, 12), dp(c, 6));
        for (int i = 0; i < TABS.length; i++) {
            final int index = i;
            boolean on = i == chosen;
            TextView t = text(r, TABS[i], 15, on ? R.color.action : R.color.soft, true);
            t.setGravity(Gravity.CENTER);
            t.setMinHeight(dp(c, 48));
            t.setBackground(press(c, on ? R.color.tonal : 0, 24));
            t.setSelected(on);
            asButton(t);
            t.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    l.picked(index);
                }
            });
        }
    }

    // ---- Parts ----

    public static LinearLayout panel(LinearLayout parent) {
        Context c = parent.getContext();
        LinearLayout p = column(c);
        p.setPadding(dp(c, 16), dp(c, 14), dp(c, 16), dp(c, 14));
        p.setBackground(shape(c, R.color.panel, 14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(c, 10);
        parent.addView(p, lp);
        return p;
    }

    public static LinearLayout row(LinearLayout parent) {
        LinearLayout r = new LinearLayout(parent.getContext());
        r.setGravity(Gravity.CENTER_VERTICAL);
        parent.addView(r, new LinearLayout.LayoutParams(-1, -2));
        return r;
    }

    public static TextView text(ViewGroup parent, CharSequence s, float sp, int color, boolean bold) {
        TextView t = new TextView(parent.getContext());
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(parent.getContext().getColor(color));
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        parent.addView(t);
        return t;
    }

    public static TextView heading(LinearLayout parent, CharSequence s) {
        TextView t = text(parent, s, 19, R.color.ink, true);
        t.setAccessibilityHeading(true);
        above(t, 26);
        return t;
    }

    /** A heading with a small action at its right end. */
    public static LinearLayout headingWith(LinearLayout parent, CharSequence s) {
        LinearLayout r = row(parent);
        above(r, 18);
        TextView t = text(r, s, 19, R.color.ink, true);
        t.setAccessibilityHeading(true);
        t.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        return r;
    }

    public static TextView body(LinearLayout parent, CharSequence s) {
        return line(parent, s, R.color.soft);
    }

    public static TextView line(LinearLayout parent, CharSequence s, int color) {
        TextView t = text(parent, s, 15, color, false);
        t.setLineSpacing(0, 1.12f);
        above(t, 4);
        return t;
    }

    /** Numbers are set in a condensed bold, so they carry the screen. */
    public static TextView figure(LinearLayout parent, String s, float sp, int color) {
        TextView t = text(parent, s, sp, color, true);
        t.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        t.setFontFeatureSettings("tnum");
        t.setSingleLine(true);
        t.setIncludeFontPadding(false);
        return t;
    }

    /** A number with its unit, and a small label under it. */
    public static void stat(LinearLayout row, String value, String unit, String label, float sp,
            boolean onField) {
        Context c = row.getContext();
        int soft = onField ? R.color.field_soft : R.color.soft;
        LinearLayout cell = column(c);
        row.addView(cell, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout top = new LinearLayout(c);
        cell.addView(top);
        figure(top, value, sp, onField ? R.color.on_field : R.color.ink);
        if (!unit.isEmpty()) {
            TextView u = text(top, unit, Math.max(12, sp * 0.5f), soft, false);
            u.setSingleLine(true);
            ((LinearLayout.LayoutParams) u.getLayoutParams()).setMarginStart(dp(c, 3));
        }
        above(text(cell, label, 13, soft, false), 2);
        cell.setContentDescription(label + " " + value + " " + unit);
    }

    /** Steps, distance and average heart rate of a plan, up to a minute, as far as they are saved. */
    static void stats(LinearLayout parent, Plan p, int minutes, boolean onField, float sp) {
        LinearLayout r = row(parent);
        above(r, 14);
        // Four numbers share the width that three have otherwise.
        if (p.preset.isHold()) sp *= 0.78f;
        if (p.preset.savesSteps()) stat(r, count(p.totalSteps(minutes)), "", "Steps", sp, onField);
        if (p.preset.savesDistance()) {
            stat(r, String.format(Locale.getDefault(), "%.2f", p.totalMetres(minutes) / 1000), "km",
                    "Distance", sp, onField);
        }
        if (!p.preset.savesHeart()) return;
        stat(r, String.format(Locale.getDefault(), "%.1f", p.averageHr(0, minutes)), "bpm",
                "Average", sp, onField);
        if (p.preset.isHold()) {
            stat(r, String.valueOf(p.percentOnTarget(minutes)), "%", "On target", sp, onField);
        }
    }

    /** A label over the value it has now, with a button that changes it. */
    static void choice(LinearLayout parent, String label, String value, boolean onField,
            View.OnClickListener l) {
        Context c = parent.getContext();
        LinearLayout r = row(parent);
        above(r, 16);
        LinearLayout w = column(c);
        r.addView(w, new LinearLayout.LayoutParams(0, -2, 1));
        text(w, label, 13, onField ? R.color.field_soft : R.color.soft, false);
        text(w, value, 16, onField ? R.color.on_field : R.color.ink, true);
        TextView b = onField ? fieldButton(r, "Change", false, l) : button(r, "Change", false, l);
        b.setContentDescription("Change " + label.toLowerCase(Locale.ROOT));
        ((LinearLayout.LayoutParams) b.getLayoutParams()).setMarginStart(dp(c, 12));
    }

    public static void above(View v, int dp) {
        ViewGroup.LayoutParams lp = v.getLayoutParams();
        if (lp instanceof ViewGroup.MarginLayoutParams) {
            ((ViewGroup.MarginLayoutParams) lp).topMargin = dp(v.getContext(), dp);
            v.setLayoutParams(lp);
        }
    }

    /** The SIMULATED mark, used wherever made-up data is shown. */
    static TextView tag(LinearLayout row, boolean onField) {
        Context c = row.getContext();
        int color = onField ? R.color.field_heart : R.color.heart;
        TextView tag = text(row, "SIMULATED", 11, color, true);
        tag.setLetterSpacing(0.05f);
        tag.setPadding(dp(c, 7), dp(c, 3), dp(c, 7), dp(c, 3));
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(c, 4));
        d.setStroke(dp(c, 1), c.getColor(color));
        tag.setBackground(d);
        ((LinearLayout.LayoutParams) tag.getLayoutParams()).setMarginStart(dp(c, 8));
        return tag;
    }

    /** A name with the SIMULATED mark beside it. */
    static LinearLayout simulated(LinearLayout parent, CharSequence name, float sp, boolean onField) {
        LinearLayout r = row(parent);
        TextView t = text(r, name, sp, onField ? R.color.on_field : R.color.ink, true);
        t.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        tag(r, onField);
        return r;
    }

    // ---- Buttons ----

    static GradientDrawable shape(Context c, int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(c, radius));
        d.setColor(color == 0 ? 0 : c.getColor(color));
        return d;
    }

    static Drawable press(Context c, int color, int radius) {
        return new RippleDrawable(ColorStateList.valueOf(c.getColor(R.color.soft) & 0x40FFFFFF),
                shape(c, color, radius), shape(c, R.color.ink, radius));
    }

    private static void asButton(View v) {
        v.setClickable(true);
        v.setFocusable(true);
        v.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View v,
                    android.view.accessibility.AccessibilityNodeInfo i) {
                super.onInitializeAccessibilityNodeInfo(v, i);
                i.setClassName("android.widget.Button");
            }
        });
    }

    private static TextView button(ViewGroup parent, CharSequence s, int fill, int ink,
            View.OnClickListener l) {
        Context c = parent.getContext();
        TextView b = text(parent, s, 15, ink, true);
        b.setGravity(Gravity.CENTER);
        b.setMinHeight(dp(c, 48));
        b.setPadding(dp(c, 16), dp(c, 6), dp(c, 16), dp(c, 6));
        b.setBackground(press(c, fill, 12));
        asButton(b);
        b.setOnClickListener(l);
        b.setLayoutParams(new LinearLayout.LayoutParams(-2, -2));
        return b;
    }

    /** main is the one thing a screen is for; the rest are quieter. */
    public static TextView button(ViewGroup parent, CharSequence s, boolean main, View.OnClickListener l) {
        return button(parent, s, main ? R.color.action : R.color.tonal,
                main ? R.color.on_action : R.color.action, l);
    }

    public static TextView fieldButton(ViewGroup parent, CharSequence s, boolean main,
            View.OnClickListener l) {
        return button(parent, s, main ? R.color.on_field : R.color.field_tonal,
                main ? R.color.field : R.color.on_field, l);
    }

    /** Makes a button that stands alone as wide as its column. */
    public static void wide(View v) {
        v.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
    }

    /** Lets the buttons of a row share its width, with gaps between them. */
    public static void spread(LinearLayout row) {
        for (int i = 0; i < row.getChildCount(); i++) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1);
            if (i > 0) lp.setMarginStart(dp(row.getContext(), 8));
            row.getChildAt(i).setLayoutParams(lp);
        }
    }

    public interface Picked {
        void picked(int index);
    }

    /** One bar of choices with one picked. */
    public static LinearLayout segments(LinearLayout parent, String[] labels, int chosen,
            boolean onField, final Picked l) {
        Context c = parent.getContext();
        LinearLayout r = row(parent);
        above(r, 8);
        r.setBackground(shape(c, onField ? R.color.field_tonal : R.color.tonal, 12));
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            boolean on = i == chosen;
            TextView t = text(r, labels[i], 15, onField ? (on ? R.color.field : R.color.on_field)
                    : (on ? R.color.on_action : R.color.action), true);
            t.setGravity(Gravity.CENTER);
            // Before the height, which a change of lines would reset.
            t.setSingleLine(true);
            t.setMinHeight(dp(c, 48));
            t.setBackground(press(c, on ? (onField ? R.color.on_field : R.color.action) : 0, 12));
            t.setSelected(on);
            asButton(t);
            t.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    l.picked(index);
                }
            });
        }
        return r;
    }

    /** A row that opens something, with a hairline above it when it isn't the first. */
    static LinearLayout item(LinearLayout parent, boolean first, View.OnClickListener l) {
        Context c = parent.getContext();
        if (!first) {
            View line = new View(c);
            line.setBackgroundColor(c.getColor(R.color.line));
            parent.addView(line, new LinearLayout.LayoutParams(-1, dp(c, 1)));
        }
        LinearLayout r = row(parent);
        r.setMinimumHeight(dp(c, 64));
        r.setPadding(0, dp(c, 10), 0, dp(c, 10));
        if (l != null) {
            r.setBackground(press(c, 0, 8));
            asButton(r);
            r.setOnClickListener(l);
        }
        return r;
    }

    /** Two lines of text that take the free width of a row. */
    static void words(LinearLayout row, CharSequence name, CharSequence under) {
        LinearLayout w = column(row.getContext());
        row.addView(w, new LinearLayout.LayoutParams(0, -2, 1));
        text(w, name, 17, R.color.ink, true);
        text(w, under, 14, R.color.soft, false);
    }

    // ---- Words for numbers and times ----

    static String when(Context c, long epochSecond) {
        return day(epochSecond) + ", " + time(c, epochSecond);
    }

    static String day(long epochSecond) {
        return DateFormat.format("EEE d MMM", new Date(epochSecond * 1000)).toString();
    }

    static String time(Context c, long epochSecond) {
        return DateFormat.getTimeFormat(c).format(new Date(epochSecond * 1000));
    }

    static String clock(int seconds) {
        return seconds >= 3600
                ? String.format(Locale.US, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
                : String.format(Locale.US, "%d:%02d", seconds / 60, seconds % 60);
    }

    public static String count(long n) {
        return String.format(Locale.getDefault(), "%,d", n);
    }

    static String km(double metres) {
        return String.format(Locale.getDefault(), "%.2f km", metres / 1000);
    }

    static String totals(Plan p, int minutes) {
        return minutes + " min"
                + (p.preset.savesSteps() ? ", " + count(p.totalSteps(minutes)) + " steps" : "")
                + (p.preset.savesDistance() ? ", " + km(p.totalMetres(minutes)) : "");
    }

    /** Empty when the test saves no heart rate. */
    static String heart(Plan p, int minutes) {
        if (!p.preset.savesHeart()) return "";
        return String.format(Locale.getDefault(), "Heart rate %d to %d, average %.1f bpm",
                p.minHr(minutes), p.maxHr(minutes), p.averageHr(0, minutes))
                + (p.preset.isHold() ? ", on target " + p.percentOnTarget(minutes) + "%" : "");
    }
}
