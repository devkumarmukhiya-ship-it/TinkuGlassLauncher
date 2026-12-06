package com.tinku.glasslauncher;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/** Chhoto line-icon haru (24x24 ko box ma, stroke style): pencil, folder, hourglass, music, popup. */
final class Glyphs extends Drawable {
    static final int PENCIL = 0, FOLDER = 1, HOURGLASS = 2, MUSIC = 3, POPUP = 4,
        STAR = 5, CHECKCIRCLE = 6, SORT = 7;

    private final int kind;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

    Glyphs(int kind, int color) {
        this.kind = kind;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor(color);
    }

    @Override
    public void draw(Canvas c) {
        float s = Math.min(getBounds().width(), getBounds().height()) / 24f;
        c.save();
        c.translate(getBounds().left + (getBounds().width() - 24 * s) / 2f,
            getBounds().top + (getBounds().height() - 24 * s) / 2f);
        c.scale(s, s);
        p.setStrokeWidth(1.8f);
        path.reset();
        switch (kind) {
            case PENCIL:
                path.moveTo(3.2f, 20.8f);
                path.lineTo(4.4f, 15.6f);
                path.lineTo(15.8f, 4.2f);
                path.quadTo(17.4f, 2.6f, 19.4f, 4.6f);
                path.quadTo(21.4f, 6.6f, 19.8f, 8.2f);
                path.lineTo(8.4f, 19.6f);
                path.close();
                c.drawPath(path, p);
                path.reset();
                path.moveTo(14f, 6f);
                path.lineTo(18f, 10f);
                c.drawPath(path, p);
                break;
            case FOLDER:
                path.moveTo(3f, 6.5f);
                path.quadTo(3f, 4.5f, 5f, 4.5f);
                path.lineTo(9.5f, 4.5f);
                path.lineTo(11.5f, 7f);
                path.lineTo(19f, 7f);
                path.quadTo(21f, 7f, 21f, 9f);
                path.lineTo(21f, 18f);
                path.quadTo(21f, 20f, 19f, 20f);
                path.lineTo(5f, 20f);
                path.quadTo(3f, 20f, 3f, 18f);
                path.close();
                c.drawPath(path, p);
                break;
            case HOURGLASS:
                c.drawLine(6.5f, 3f, 17.5f, 3f, p);
                c.drawLine(6.5f, 21f, 17.5f, 21f, p);
                path.moveTo(7.5f, 3f);
                path.lineTo(7.5f, 7f);
                path.lineTo(12f, 12f);
                path.lineTo(7.5f, 17f);
                path.lineTo(7.5f, 21f);
                c.drawPath(path, p);
                path.reset();
                path.moveTo(16.5f, 3f);
                path.lineTo(16.5f, 7f);
                path.lineTo(12f, 12f);
                path.lineTo(16.5f, 17f);
                path.lineTo(16.5f, 21f);
                c.drawPath(path, p);
                break;
            case MUSIC:
                c.drawCircle(7f, 18f, 2.6f, p);
                c.drawCircle(17f, 16f, 2.6f, p);
                path.moveTo(9.6f, 18f);
                path.lineTo(9.6f, 5.5f);
                path.lineTo(19.6f, 3.5f);
                path.lineTo(19.6f, 16f);
                c.drawPath(path, p);
                break;
            case STAR:
                for (int i = 0; i < 10; i++) {
                    double ang = -Math.PI / 2 + i * Math.PI / 5;
                    float r = (i % 2 == 0) ? 9.6f : 4.2f;
                    float x = 12f + (float) Math.cos(ang) * r;
                    float y = 12.8f + (float) Math.sin(ang) * r;
                    if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
                }
                path.close();
                c.drawPath(path, p);
                break;
            case CHECKCIRCLE:
                c.drawCircle(12f, 12f, 9f, p);
                path.moveTo(7.6f, 12.4f);
                path.lineTo(10.6f, 15.4f);
                path.lineTo(16.6f, 9f);
                c.drawPath(path, p);
                break;
            case SORT:
                c.drawLine(8f, 19f, 8f, 5f, p);
                path.moveTo(4.5f, 8.5f);
                path.lineTo(8f, 5f);
                path.lineTo(11.5f, 8.5f);
                c.drawPath(path, p);
                path.reset();
                c.drawLine(16f, 5f, 16f, 19f, p);
                path.moveTo(12.5f, 15.5f);
                path.lineTo(16f, 19f);
                path.lineTo(19.5f, 15.5f);
                c.drawPath(path, p);
                break;
            default: // POPUP
                path.moveTo(10f, 6f);
                path.lineTo(5f, 6f);
                path.quadTo(3f, 6f, 3f, 8f);
                path.lineTo(3f, 19f);
                path.quadTo(3f, 21f, 5f, 21f);
                path.lineTo(16f, 21f);
                path.quadTo(18f, 21f, 18f, 19f);
                path.lineTo(18f, 14f);
                c.drawPath(path, p);
                path.reset();
                path.moveTo(14f, 3f);
                path.lineTo(21f, 3f);
                path.lineTo(21f, 10f);
                c.drawPath(path, p);
                c.drawLine(21f, 3f, 11f, 13f, p);
                break;
        }
        c.restore();
    }

    @Override
    public void setAlpha(int alpha) {
        p.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(ColorFilter cf) {
        p.setColorFilter(cf);
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
