package com.jainz.walksimulator;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;
import android.widget.LinearLayout;
import com.jainz.walksimulator.core.Plan;

/** Steps per minute as bars, heart rate as a line over them. */
final class ChartView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final boolean onField;
    /** A thumbnail has no numbers. */
    private final boolean small;
    private Plan plan;
    private int shown;

    ChartView(Context c, boolean onField, boolean small) {
        super(c);
        this.onField = onField;
        this.small = small;
    }

    void show(Plan p, int minutes) {
        plan = p;
        shown = minutes;
        String heart = Ui.heart(p, minutes);
        setContentDescription(Ui.totals(p, minutes) + (heart.isEmpty() ? "" : ". " + heart));
        invalidate();
    }

    private int color(int field, int page) {
        return getContext().getColor(onField ? field : page);
    }

    @Override protected void onDraw(Canvas canvas) {
        if (plan == null || plan.minutes == 0) return;
        Context c = getContext();
        float text = 13 * getResources().getDisplayMetrics().scaledDensity;
        float w = getWidth() - (small ? 0 : text * 2.5f), h = getHeight();
        int most = 1;
        for (int s : plan.steps) most = Math.max(most, s);
        float each = w / plan.minutes;
        float gap = each > Ui.dp(c, 4) ? Ui.dp(c, 1.5f) : 0;
        boolean line = plan.preset.savesHeart();
        paint.setStyle(Paint.Style.FILL);
        for (int m = 0; m < plan.minutes && plan.preset.savesSteps(); m++) {
            paint.setColor(plan.preset.runsAt(m) ? color(R.color.field_run, R.color.run)
                    : color(R.color.field_walk, R.color.walk));
            paint.setAlpha(m < shown ? 255 : 80);
            canvas.drawRect(m * each, h - plan.steps[m] / (float) most * h * (line ? 0.5f : 0.9f),
                    (m + 1) * each - gap, h, paint);
        }
        if (!line) return;
        int lo = Integer.MAX_VALUE, hi = 0;
        for (int b : plan.bpm) {
            lo = Math.min(lo, b);
            hi = Math.max(hi, b);
        }
        float pad = small ? Ui.dp(c, 2) : text * 0.6f, span = Math.max(20, hi - lo);
        float fall = h * (small ? 0.75f : 0.72f) - pad;
        Path path = new Path();
        float lastY = 0;
        for (int i = 0; i < plan.bpm.length; i++) {
            float x = w * i * plan.preset.sampleSeconds / (plan.minutes * 60f);
            lastY = pad + (hi - plan.bpm[i]) / span * fall;
            if (i == 0) path.moveTo(x, lastY);
            else path.lineTo(x, lastY);
        }
        path.lineTo(w, lastY);
        // An outline in the background's color keeps the line clear of the bars.
        paint.setColor(color(R.color.field, small ? R.color.ground : R.color.panel));
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStrokeWidth(Ui.dp(c, small ? 4 : 7));
        canvas.drawPath(path, paint);
        paint.setColor(color(R.color.field_heart, R.color.heart));
        paint.setStrokeWidth(Ui.dp(c, small ? 1.5f : 3));
        canvas.drawPath(path, paint);
        if (small) return;
        paint.setStyle(Paint.Style.FILL);
        paint.setTextSize(text);
        paint.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(String.valueOf(hi), getWidth(), pad + text * 0.35f, paint);
        if (hi - lo >= 8) {
            canvas.drawText(String.valueOf(lo), getWidth(), pad + (hi - lo) / span * fall + text * 0.35f,
                    paint);
        }
    }

    static ChartView add(LinearLayout parent, int heightDp, boolean onField) {
        ChartView v = new ChartView(parent.getContext(), onField, false);
        parent.addView(v, new LinearLayout.LayoutParams(-1, Ui.dp(parent.getContext(), heightDp)));
        Ui.above(v, 14);
        return v;
    }

    static void thumbnail(LinearLayout row, Plan p, int minutes) {
        Context c = row.getContext();
        ChartView v = new ChartView(c, false, true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(c, 92), Ui.dp(c, 38));
        lp.setMarginStart(Ui.dp(c, 12));
        row.addView(v, lp);
        v.show(p, minutes);
    }
}
