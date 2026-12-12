package com.tinku.glasslauncher;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.widget.SeekBar;

/** Bajeko bhag curly (wave), baki sidha line. Gana chalda wave hallinchha. */
public class WavySeekBar extends SeekBar {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private int last = -1;
    private long moved;
    private float phase;

    public WavySeekBar(Context c) { super(c); }

    @Override
    protected synchronized void onDraw(Canvas c) {
        float d = getResources().getDisplayMetrics().density;
        float l = getPaddingLeft(), r = getWidth() - getPaddingRight(), y = getHeight() / 2f;
        float x = l + (r - l) * (getMax() > 0 ? getProgress() / (float) getMax() : 0);
        long now = SystemClock.uptimeMillis();
        if (getProgress() != last) { last = getProgress(); moved = now; }
        boolean live = now - moved < 1500;
        if (live) phase += 0.12f;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(3 * d);
        p.setColor(0x55FFFFFF);
        c.drawLine(x, y, r, y, p);
        p.setColor(0xFFFFFFFF);
        path.reset();
        for (float i = l; i <= x; i += d) {
            float wy = y + (float) Math.sin((i - l) / (22 * d) * 2 * Math.PI - phase) * 3 * d;
            if (i == l) path.moveTo(i, wy); else path.lineTo(i, wy);
        }
        c.drawPath(path, p);
        p.setStrokeWidth(5 * d);
        c.drawLine(x, y - 7 * d, x, y + 7 * d, p);
        if (live) postInvalidateOnAnimation();
    }
}
