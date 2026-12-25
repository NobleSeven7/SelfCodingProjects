package com.nobleseven.expenses;

import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.View;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.Locale;

/**
 * This week, Monday to Sunday. Each bar is a day's C1 spending, the dashed line is that day's allowance
 * (missing on days that add nothing), and the circles below are KFC visits.
 */
class WeekView extends View {
    private static final int WHITE = 0xFFFFFFFF, SOFT = 0xFFD3DCF8, OVER = 0xFFFFC94D;

    final long[] spent = new long[7];
    final boolean[] adds = new boolean[7], kfc = new boolean[7];
    long perDay;
    LocalDate monday, today;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Ui ui;
    private final Drawable bucket;

    WeekView(Ui ui) {
        super(ui.c);
        this.ui = ui;
        bucket = ui.c.getDrawable(R.drawable.cat_kfc).mutate();
        paint.setTextAlign(Paint.Align.CENTER);
    }

    /** Says the same as the drawing, for a screen reader. */
    void describe() {
        StringBuilder s = new StringBuilder("C1 this week.");
        for (int i = 0; i < 7; i++) {
            if (spent[i] > 0) s.append(' ').append(name(i, TextStyle.FULL)).append(": ").append(MainActivity.money(spent[i])).append('.');
            if (kfc[i]) s.append(" KFC on ").append(name(i, TextStyle.FULL)).append('.');
        }
        setContentDescription(s);
    }

    private String name(int day, TextStyle style) {
        return monday.plusDays(day).getDayOfWeek().getDisplayName(style, Locale.ENGLISH);
    }

    private float sp(float n) { return n * getResources().getDisplayMetrics().scaledDensity; }

    @Override protected void onMeasure(int width, int height) {
        setMeasuredDimension(MeasureSpec.getSize(width), Math.round(ui.dp(72 + 34 + 14) + sp(11) + sp(13)));
    }

    @Override protected void onDraw(Canvas canvas) {
        float column = getWidth() / 7f, bar = Math.min(column * 0.56f, ui.dp(26));
        float top = sp(11) + ui.dp(6), base = top + ui.dp(72);
        long max = Math.max(1, perDay * 3 / 2);
        for (long s : spent) max = Math.max(max, s);
        float scale = ui.dp(72) / (float) max;

        for (int i = 0; i < 7; i++) {
            float x = column * i + column / 2;
            boolean isToday = monday.plusDays(i).equals(today);
            float line = base - perDay * scale;

            // The bar: amber where it goes past the day's allowance.
            paint.setStyle(Paint.Style.FILL);
            float y = base - Math.max(spent[i] * scale, ui.dp(3));
            paint.setColor(spent[i] == 0 ? 0x59FFFFFF : isToday ? WHITE : SOFT);
            canvas.drawRoundRect(new RectF(x - bar / 2, y, x + bar / 2, base), ui.dp(3), ui.dp(3), paint);
            if (adds[i] && spent[i] > perDay) {
                paint.setColor(OVER);
                canvas.drawRoundRect(new RectF(x - bar / 2, y, x + bar / 2, line - ui.dp(1)), ui.dp(3), ui.dp(3), paint);
            }
            if (adds[i]) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(ui.dp(1.5f));
                paint.setColor(WHITE);
                paint.setPathEffect(new DashPathEffect(new float[]{ui.dp(4), ui.dp(3)}, 0));
                canvas.drawLine(x - column * 0.42f, line, x + column * 0.42f, line, paint);
                paint.setPathEffect(null);
                paint.setStyle(Paint.Style.FILL);
            }

            paint.setColor(WHITE);
            paint.setTypeface(getResources().getFont(Ui.BOLD));
            paint.setTextSize(sp(11));
            if (spent[i] > 0) {
                float label = y - ui.dp(4);
                if (adds[i] && label > line - ui.dp(2) && label - sp(10) < line + ui.dp(2)) label = line - ui.dp(4); // clear of the dashes
                canvas.drawText(String.format(Locale.US, "%,d", spent[i] / 100), x, label, paint);
            }

            paint.setTextSize(sp(13));
            paint.setColor(isToday ? WHITE : SOFT);
            paint.setTypeface(getResources().getFont(isToday ? Ui.BOLD : Ui.REGULAR));
            float dayY = base + sp(13) + ui.dp(4);
            canvas.drawText(name(i, TextStyle.SHORT), x, dayY, paint);

            // KFC: Friday always has a circle, filled once used. Any other day only shows if I went.
            if (i == 4 || kfc[i]) {
                float r = ui.dp(13), cy = dayY + ui.dp(9) + r;
                paint.setStyle(kfc[i] ? Paint.Style.FILL : Paint.Style.STROKE);
                paint.setStrokeWidth(ui.dp(1.5f));
                paint.setColor(i == 4 ? WHITE : OVER);
                canvas.drawCircle(x, cy, r - ui.dp(1), paint);
                paint.setStyle(Paint.Style.FILL);
                int half = ui.dp(8);
                bucket.setBounds((int) x - half, (int) cy - half, (int) x + half, (int) cy + half);
                bucket.setTint(kfc[i] ? 0xFF161C38 : WHITE);
                bucket.draw(canvas);
            }
        }
    }
}
