package com.tinku.glasslauncher;

import android.content.Context;
import android.graphics.*;
import android.widget.SeekBar;

/** Moto gol bar, bich ma thado thumb */
public class PillBar extends SeekBar {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    public PillBar(Context c) {
        super(c);
        int pad = (int) (8 * c.getResources().getDisplayMetrics().density);
        setPadding(pad, 0, pad, 0);
        setMinimumHeight(pad * 6);
    }

    @Override
    protected synchronized void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getSize(w),
            (int) (44 * getResources().getDisplayMetrics().density));
    }

    @Override
    protected synchronized void onDraw(Canvas c) {
        float d = getResources().getDisplayMetrics().density;
        float l = getPaddingLeft(), r = getWidth() - getPaddingRight(), y = getHeight() / 2f;
        float x = l + (r - l) * (getMax() > 0 ? getProgress() / (float) getMax() : 0);
        float t = 7.5f * d, gap = 8 * d;
        p.setColor(0xFFFFFFFF);
        if (x - gap > l) c.drawRoundRect(l, y - t, x - gap, y + t, t, t, p);
        p.setColor(0xFF4D4D4D);
        if (x + gap < r) c.drawRoundRect(x + gap, y - t, r, y + t, t, t, p);
        p.setColor(0xFFFFFFFF);
        if (x + gap < r - t) c.drawCircle(r - t, y, 2 * d, p);
        c.drawRoundRect(x - 2 * d, y - 21 * d, x + 2 * d, y + 21 * d, 2 * d, 2 * d, p);
    }
}
