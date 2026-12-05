package com.tinku.glasslauncher;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;

/** App icon ko satta sano dot ya diamond (ek rang) dekhaune icon. */
public class DotIconDrawable extends Drawable {
    private final boolean diamond;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

    public DotIconDrawable(boolean diamond, int color) {
        this.diamond = diamond;
        paint.setColor(color);
        paint.setStyle(Paint.Style.FILL);
    }

    @Override
    public void draw(Canvas c) {
        float w = getBounds().width();
        float h = getBounds().height();
        float cx = getBounds().left + w / 2f;
        float cy = getBounds().top + h / 2f;
        float m = Math.min(w, h);
        if (diamond) {
            float r = m * 0.27f;
            path.reset();
            path.moveTo(cx, cy - r);
            path.lineTo(cx + r, cy);
            path.lineTo(cx, cy + r);
            path.lineTo(cx - r, cy);
            path.close();
            c.drawPath(path, paint);
        } else {
            c.drawCircle(cx, cy, m * 0.21f, paint);
        }
    }

    @Override
    public void setAlpha(int alpha) {
        paint.setAlpha(alpha);
        invalidateSelf();
    }

    @Override
    public void setColorFilter(ColorFilter cf) {
        paint.setColorFilter(cf);
        invalidateSelf();
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
