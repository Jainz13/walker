package com.jainz.walksimulator.demo;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;
import com.jainz.walksimulator.R;
import com.jainz.walksimulator.Ui;

/** The demo log's two drawings. */
final class DemoCharts {
    private DemoCharts() {}

    private static float sp(View v, float s) {
        return s * v.getResources().getDisplayMetrics().scaledDensity;
    }

    /** A bar for each day. */
    static final class Bars extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int[] values;
        private final String[] names;

        Bars(Context c, int[] values, String[] names) {
            super(c);
            this.values = values;
            this.names = names;
        }

        @Override protected void onDraw(Canvas canvas) {
            Context c = getContext();
            int most = 1;
            for (int v : values) most = Math.max(most, v);
            paint.setTextSize(sp(this, 11));
            paint.setTextAlign(Paint.Align.CENTER);
            float base = getHeight() - sp(this, 16), each = getWidth() / (float) values.length;
            float wide = Ui.dp(c, 12), round = Ui.dp(c, 3);
            for (int i = 0; i < values.length; i++) {
                float x = (i + 0.5f) * each;
                paint.setColor(c.getColor(values[i] > 0 ? R.color.field_run : R.color.field_line));
                float top = values[i] > 0 ? base - Math.max(round * 2, base * values[i] / most)
                        : base - Ui.dp(c, 3);
                canvas.drawRoundRect(x - wide / 2, top, x + wide / 2, base, round, round, paint);
                paint.setColor(c.getColor(R.color.field_soft));
                canvas.drawText(names[i], x, getHeight() - Ui.dp(c, 2), paint);
            }
        }
    }

    /** Heart rate over the length of the run, with the average marked. */
    static final class Heart extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final DemoRun run;
        private final int[] bpm;

        Heart(Context c, DemoRun d) {
            super(c);
            run = d;
            bpm = d.heartRate(160);
        }

        @Override protected void onDraw(Canvas canvas) {
            Context c = getContext();
            int lo = Integer.MAX_VALUE;
            for (int b : bpm) lo = Math.min(lo, b);
            int from = lo / 20 * 20, to = (run.maxHr + 19) / 20 * 20;
            if (to - from < 40) to = from + 40;
            float left = sp(this, 26), right = getWidth(), top = sp(this, 7);
            float base = getHeight() - sp(this, 20);
            int step = to - from > 100 ? 40 : 20;
            paint.setTextSize(sp(this, 11));
            for (int v = from; v <= to; v += step) {
                float y = base - (v - from) / (float) (to - from) * (base - top);
                paint.setColor(c.getColor(R.color.line));
                paint.setStrokeWidth(Ui.dp(c, 1));
                canvas.drawLine(left, y, right, y, paint);
                paint.setColor(c.getColor(R.color.soft));
                paint.setTextAlign(Paint.Align.LEFT);
                canvas.drawText(String.valueOf(v), 0, y + sp(this, 4), paint);
            }
            Path line = new Path();
            for (int i = 0; i < bpm.length; i++) {
                float x = left + (right - left) * i / (bpm.length - 1);
                float y = base - (bpm[i] - from) / (float) (to - from) * (base - top);
                if (i == 0) line.moveTo(x, y);
                else line.lineTo(x, y);
            }
            int heart = c.getColor(R.color.heart);
            Path area = new Path(line);
            area.lineTo(right, base);
            area.lineTo(left, base);
            area.close();
            paint.setShader(new LinearGradient(0, top, 0, base, heart & 0x00FFFFFF | 0x55000000,
                    heart & 0x00FFFFFF, Shader.TileMode.CLAMP));
            canvas.drawPath(area, paint);
            paint.setShader(null);
            float avg = base - (run.averageHr - from) / (float) (to - from) * (base - top);
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(c.getColor(R.color.soft));
            paint.setStrokeWidth(Ui.dp(c, 1));
            paint.setPathEffect(new DashPathEffect(new float[] {Ui.dp(c, 5), Ui.dp(c, 4)}, 0));
            canvas.drawLine(left, avg, right, avg, paint);
            paint.setPathEffect(null);
            paint.setColor(heart);
            paint.setStrokeWidth(Ui.dp(c, 2.5f));
            paint.setStrokeJoin(Paint.Join.ROUND);
            canvas.drawPath(line, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(c.getColor(R.color.soft));
            paint.setTypeface(Typeface.DEFAULT);
            float y = getHeight() - sp(this, 3);
            canvas.drawText("0:00", left, y, paint);
            paint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText(DemoRun.clock(run.seconds / 2), (left + right) / 2, y, paint);
            paint.setTextAlign(Paint.Align.RIGHT);
            canvas.drawText(DemoRun.clock(run.seconds), right, y, paint);
            paint.setTextAlign(Paint.Align.LEFT);
        }
    }
}
