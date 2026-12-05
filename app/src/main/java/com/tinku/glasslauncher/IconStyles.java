package com.tinku.glasslauncher;

import android.content.Context;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;
import java.util.HashMap;

/**
 * Har app ko aafno icon bata banaune icon style haru (Material, Sticker, Outline ...).
 * Niagara ko Anycons jastai kalakar le banako icon haina; app ko aafno glyph (icon ko chitra)
 * lai naya background / outline / rang diyera banincha.
 */
final class IconStyles {
    static final String[][] LIST = {
        { "material", "Material" },
        { "sticker", "Sticker" },
        { "dots", "Dots" },
        { "outline", "Outline" },
        { "watercolor", "Watercolor" },
        { "marble", "Marble" },
        { "bright", "Bright" },
        { "stellar", "Stellar" },
        { "outlinechroma", "Outline Chroma" }
    };

    private static final int S = 128;
    private static final HashMap<String, Bitmap> CACHE = new HashMap<String, Bitmap>();

    private IconStyles() {}

    static void clearCache() {
        synchronized (CACHE) {
            CACHE.clear();
        }
    }

    /** Naya (bitmap wala) style ho ki? "dot"/"diamond"/"dots" yaha pardaina. */
    static boolean isBitmapStyle(String style) {
        for (String[] s : LIST) {
            if (s[0].equals(style) && !"dots".equals(s[0])) return true;
        }
        return false;
    }

    static Drawable make(Context ctx, ResolveInfo info, String style, int tone) {
        String key = info.activityInfo.packageName + "|" + style + "|" + tone;
        Bitmap bmp;
        synchronized (CACHE) {
            bmp = CACHE.get(key);
        }
        if (bmp == null) {
            try {
                bmp = render(ctx, info, style, tone);
            } catch (Throwable t) {
                return info.loadIcon(ctx.getPackageManager());
            }
            synchronized (CACHE) {
                CACHE.put(key, bmp);
            }
        }
        return new BitmapDrawable(ctx.getResources(), bmp);
    }

    // ---------- glyph (icon ko chitra, pachhadi ko background bina) ----------

    private static Bitmap glyph(Context ctx, ResolveInfo info) {
        Drawable d = info.loadIcon(ctx.getPackageManager());
        Bitmap out = Bitmap.createBitmap(S, S, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(out);
        if (Build.VERSION.SDK_INT >= 26 && d instanceof AdaptiveIconDrawable) {
            Drawable fg = ((AdaptiveIconDrawable) d).getForeground();
            if (fg != null) {
                // Adaptive icon ko layer 108 unit ko hunchha, dekhine bhag 66 unit: manjhako bhag matra liney
                int full = Math.round(S * 108f / 66f);
                int off = (full - S) / 2;
                fg.setBounds(-off, -off, S + off, S + off);
                fg.draw(cv);
                return out;
            }
        }
        d.setBounds(0, 0, S, S);
        d.draw(cv);
        return out;
    }

    private static Bitmap tinted(Bitmap g, int color) {
        Bitmap o = Bitmap.createBitmap(S, S, Bitmap.Config.ARGB_8888);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColorFilter(new PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN));
        new Canvas(o).drawBitmap(g, 0, 0, p);
        return o;
    }

    private static void drawScaled(Canvas c, Bitmap b, float scale) {
        float size = S * scale;
        float o = (S - size) / 2f;
        c.drawBitmap(b, null, new RectF(o, o, o + size, o + size), new Paint(Paint.FILTER_BITMAP_FLAG));
    }

    private static Bitmap scaled(Bitmap b, float scale) {
        Bitmap o = Bitmap.createBitmap(S, S, Bitmap.Config.ARGB_8888);
        drawScaled(new Canvas(o), b, scale);
        return o;
    }

    private static Bitmap dilate(Bitmap mask, float r) {
        Bitmap o = Bitmap.createBitmap(S, S, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(o);
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
        for (int i = 0; i < 16; i++) {
            double a = i * Math.PI / 8.0;
            c.drawBitmap(mask, (float) (Math.cos(a) * r), (float) (Math.sin(a) * r), p);
        }
        return o;
    }

    private static Bitmap roundBg(int color, int strokeColor) {
        Bitmap o = Bitmap.createBitmap(S, S, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(o);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        float r = S * 0.30f;
        c.drawRoundRect(new RectF(1, 1, S - 1, S - 1), r, r, p);
        if (strokeColor != 0) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2f);
            p.setColor(strokeColor);
            c.drawRoundRect(new RectF(2, 2, S - 2, S - 2), r, r, p);
        }
        return o;
    }

    /** Silhouette ko bhitri kinara (outline) matra: glyph - erosion(glyph). */
    private static Bitmap outlineOf(Bitmap g, int color) {
        float t = 2.2f;
        Paint dstOut = new Paint(Paint.ANTI_ALIAS_FLAG);
        dstOut.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
        // inv = 1 - alpha(g)
        Bitmap inv = Bitmap.createBitmap(S, S, Bitmap.Config.ARGB_8888);
        Canvas ci = new Canvas(inv);
        ci.drawColor(Color.WHITE);
        ci.drawBitmap(g, 0, 0, dstOut);
        // dilate(inv) = 1 - erosion(g)
        Bitmap dInv = dilate(inv, t);
        Bitmap erosion = Bitmap.createBitmap(S, S, Bitmap.Config.ARGB_8888);
        Canvas ce = new Canvas(erosion);
        ce.drawColor(Color.WHITE);
        ce.drawBitmap(dInv, 0, 0, dstOut);
        Bitmap edge = tinted(g, color);
        new Canvas(edge).drawBitmap(erosion, 0, 0, dstOut);
        return edge;
    }

    private static Bitmap render(Context ctx, ResolveInfo info, String style, int tone) {
        Bitmap g = glyph(ctx, info);
        Bitmap out = Bitmap.createBitmap(S, S, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        if ("material".equals(style)) {
            c.drawBitmap(roundBg(0xFFE8E8E8, 0), 0, 0, null);
            drawScaled(c, tinted(g, 0xFF2A2A2A), 0.60f);
        } else if ("marble".equals(style)) {
            c.drawBitmap(roundBg(0xFFF7F7F7, 0xFFBDBDBD), 0, 0, null);
            drawScaled(c, tinted(g, 0xFF1B1B1B), 0.60f);
        } else if ("bright".equals(style)) {
            c.drawBitmap(roundBg(0xFF2D8CFF, 0), 0, 0, null);
            drawScaled(c, tinted(g, 0xFFFFFFFF), 0.60f);
        } else if ("stellar".equals(style)) {
            c.drawBitmap(roundBg(0xFF161616, 0), 0, 0, null);
            p.setColor(0xAAFFFFFF);
            float[][] stars = { { 22, 26, 2 }, { 98, 20, 1.6f }, { 108, 70, 2.2f }, { 30, 98, 1.8f },
                { 86, 108, 1.5f }, { 14, 62, 1.4f }, { 64, 14, 1.3f } };
            for (float[] s : stars) c.drawCircle(s[0], s[1], s[2], p);
            drawScaled(c, tinted(g, 0xFFEDEDED), 0.58f);
        } else if ("sticker".equals(style)) {
            Bitmap sg = scaled(g, 0.74f);
            drawScaled(c, dilate(tinted(sg, 0xFFFFFFFF), 3.5f), 1f);
            c.drawBitmap(sg, 0, 0, null);
        } else if ("outline".equals(style)) {
            drawScaled(c, outlineOf(scaled(g, 0.78f), tone), 1f);
        } else if ("outlinechroma".equals(style)) {
            drawScaled(c, outlineOf(scaled(g, 0.78f), AppAdapter.appColorOf(ctx, info)), 1f);
        } else if ("watercolor".equals(style)) {
            int col = AppAdapter.appColorOf(ctx, info);
            Paint b = new Paint(Paint.ANTI_ALIAS_FLAG);
            b.setMaskFilter(new BlurMaskFilter(12f, BlurMaskFilter.Blur.NORMAL));
            b.setColor((col & 0x00FFFFFF) | 0xE0000000);
            c.drawCircle(S * 0.50f, S * 0.52f, S * 0.34f, b);
            b.setColor((lighten(col) & 0x00FFFFFF) | 0xA0000000);
            c.drawCircle(S * 0.62f, S * 0.40f, S * 0.22f, b);
            drawScaled(c, tinted(g, 0xFFFFFFFF), 0.56f);
        } else {
            return g;
        }
        return out;
    }

    private static int lighten(int c) {
        float[] hsv = new float[3];
        Color.colorToHSV(c, hsv);
        hsv[2] = Math.min(1f, hsv[2] * 1.25f + 0.1f);
        hsv[1] = hsv[1] * 0.8f;
        return Color.HSVToColor(hsv);
    }
}
