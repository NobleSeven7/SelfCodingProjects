package com.nobleseven.expenses;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** A horizontal bar of one or more coloured parts out of a total. Past the total, a notch marks the limit. */
class BarView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int track, ink;
    private final float dp;
    private final long total;
    private final long[] parts;
    private final int[] colors;

    BarView(Ui ui, long total, long[] parts, int[] colors) {
        super(ui.c);
        this.total = total;
        this.parts = parts;
        this.colors = colors;
        track = ui.color(R.color.track);
        ink = ui.color(R.color.ink);
        dp = ui.c.getResources().getDisplayMetrics().density;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); // the numbers beside it say the same
    }

    @Override protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight(), x = 0;
        long sum = 0;
        for (long p : parts) sum += p;
        float scale = w / Math.max(1, Math.max(total, sum));
        Path round = new Path();
        round.addRoundRect(new RectF(0, 0, w, h), h / 2, h / 2, Path.Direction.CW);
        canvas.save();
        canvas.clipPath(round);
        canvas.drawColor(track);
        for (int i = 0; i < parts.length; i++) {
            if (parts[i] <= 0) continue;
            float end = x + Math.max(parts[i] * scale, 3 * dp);
            paint.setColor(colors[i]);
            canvas.drawRect(x, 0, end - (parts.length > 1 ? 2 * dp : 0), h, paint);
            x = end;
        }
        if (sum > total && total > 0) {
            paint.setColor(ink);
            canvas.drawRect(total * scale - dp, 0, total * scale + dp, h, paint);
        }
        canvas.restore();
    }
}
