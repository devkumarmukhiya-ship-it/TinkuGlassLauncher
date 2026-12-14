package com.tinku.glasslauncher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.TypedValue;
import android.view.View;

/** Home ko page (clock / THURSDAY) dekhaune sano dot haru. */
public class PageDots extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int page = 0;
    private int count = 2;
    private int color = Color.WHITE;

    public PageDots(Context c) {
        super(c);
    }

    private float dp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    public void setPage(int pg) {
        page = pg;
        invalidate();
    }

    public void setColor(int c) {
        color = c;
        invalidate();
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        setMeasuredDimension((int) (count * dp(10)), (int) dp(8));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        p.setColor(color);
        for (int i = 0; i < count; i++) {
            p.setAlpha(i == page ? 255 : 100);
            canvas.drawCircle(dp(5) + i * dp(10), dp(4), dp(2.5f), p);
        }
    }
}
