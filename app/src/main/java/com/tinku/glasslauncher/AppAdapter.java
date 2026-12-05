package com.tinku.glasslauncher;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.InsetDrawable;
import android.os.Build;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.TextView;
import java.util.HashMap;
import java.util.List;

public class AppAdapter extends BaseAdapter {
    private Context context;
    private List<ResolveInfo> apps;
    private PackageManager pm;
    private int layoutRes;

    public AppAdapter(Context context, List<ResolveInfo> apps) {
        this(context, apps, R.layout.item_app);
    }

    public AppAdapter(Context context, List<ResolveInfo> apps, int layoutRes) {
        this.context = context;
        this.apps = apps;
        this.pm = context.getPackageManager();
        this.layoutRes = layoutRes;
    }

    public static String labelOf(Context ctx, ResolveInfo info) {
        SharedPreferences p = ctx.getSharedPreferences("tinku", Context.MODE_PRIVATE);
        String custom = p.getString("name:" + info.activityInfo.packageName, null);
        if (custom != null && custom.trim().length() > 0) {
            return custom;
        }
        String key = info.activityInfo.packageName + "/" + info.activityInfo.name;
        synchronized (LABEL_CACHE) {
            String cached = LABEL_CACHE.get(key);
            if (cached != null) return cached;
        }
        String label = info.loadLabel(ctx.getPackageManager()).toString();
        synchronized (LABEL_CACHE) {
            LABEL_CACHE.put(key, label);
        }
        return label;
    }

    /** App ko system label ek patak matra load hunchha; app list reload huda yo khali garne. */
    private static final HashMap<String, String> LABEL_CACHE = new HashMap<String, String>();

    public static void clearLabelCache() {
        synchronized (LABEL_CACHE) {
            LABEL_CACHE.clear();
        }
        synchronized (COLOR_CACHE) {
            COLOR_CACHE.clear();
        }
    }

    // ----- Per-app icon style: "" (original) | "dot" | "diamond" -----
    public static String iconStyle(Context ctx, String pkg) {
        return ctx.getSharedPreferences("tinku", Context.MODE_PRIVATE).getString("icstyle:" + pkg, "");
    }

    /** "app" = app ko aafno rang, "theme" = launcher ko text rang */
    public static String iconColorMode(Context ctx, String pkg) {
        return ctx.getSharedPreferences("tinku", Context.MODE_PRIVATE).getString("iccolor:" + pkg, "app");
    }

    public static void setIconStyle(Context ctx, String pkg, String style, String colorMode) {
        SharedPreferences.Editor ed = ctx.getSharedPreferences("tinku", Context.MODE_PRIVATE).edit();
        if (style == null || style.length() == 0) {
            ed.remove("icstyle:" + pkg).remove("iccolor:" + pkg);
        } else {
            ed.putString("icstyle:" + pkg, style).putString("iccolor:" + pkg, colorMode);
        }
        ed.apply();
    }

    private static final HashMap<String, Integer> COLOR_CACHE = new HashMap<String, Integer>();

    /** App icon ko mukhya rang (dherai rangin pixel haru ko aausat). */
    public static int appColorOf(Context ctx, ResolveInfo info) {
        String key = info.activityInfo.packageName;
        synchronized (COLOR_CACHE) {
            Integer c = COLOR_CACHE.get(key);
            if (c != null) return c;
        }
        int result = 0xFFFFFFFF;
        try {
            Drawable d = info.loadIcon(ctx.getPackageManager());
            int n = 32;
            Bitmap bmp = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
            Canvas cv = new Canvas(bmp);
            d.setBounds(0, 0, n, n);
            d.draw(cv);
            float[] hsv = new float[3];
            double wr = 0, wg = 0, wb = 0, wt = 0;
            double ar = 0, ag = 0, ab = 0, at = 0;
            for (int y = 0; y < n; y++) {
                for (int x = 0; x < n; x++) {
                    int px = bmp.getPixel(x, y);
                    if (Color.alpha(px) < 128) continue;
                    Color.colorToHSV(px, hsv);
                    double w = hsv[1] * hsv[2];
                    wr += Color.red(px) * w;
                    wg += Color.green(px) * w;
                    wb += Color.blue(px) * w;
                    wt += w;
                    ar += Color.red(px);
                    ag += Color.green(px);
                    ab += Color.blue(px);
                    at += 1;
                }
            }
            if (wt > 3) {
                result = Color.rgb((int) (wr / wt), (int) (wg / wt), (int) (wb / wt));
            } else if (at > 0) {
                result = Color.rgb((int) (ar / at), (int) (ag / at), (int) (ab / at));
            }
            bmp.recycle();
        } catch (Exception e) {
            // rang paina sakiyena: sadai seto
        }
        synchronized (COLOR_CACHE) {
            COLOR_CACHE.put(key, result);
        }
        return result;
    }

    private static final HashMap<String, Boolean> GLYPH_CACHE = new HashMap<String, Boolean>();

    /** True when the icon's foreground layer is just a glyph (not a full-bleed picture). */
    private static boolean foregroundIsGlyph(String key, Drawable fg) {
        Boolean cached = GLYPH_CACHE.get(key);
        if (cached != null) return cached;
        boolean ok = false;
        try {
            int n = 108;
            Bitmap bmp = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
            Canvas cv = new Canvas(bmp);
            Drawable t = fg;
            if (fg.getConstantState() != null) {
                t = fg.getConstantState().newDrawable().mutate();
            }
            t.setBounds(0, 0, n, n);
            t.draw(cv);
            int lo = 21;
            int hi = 87;
            int solid = 0;
            int total = 0;
            for (int y = lo; y < hi; y += 3) {
                for (int x = lo; x < hi; x += 3) {
                    total++;
                    if (Color.alpha(bmp.getPixel(x, y)) > 200) solid++;
                }
            }
            bmp.recycle();
            ok = solid > 0 && total > 0 && (solid / (float) total) < 0.8f;
        } catch (Throwable e) {
            ok = false;
        }
        GLYPH_CACHE.put(key, ok);
        return ok;
    }

    /** App icon, optionally turned into a single-colour (monochrome) icon. */
    public static int tone(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences("tinku", Context.MODE_PRIVATE);
        return sp.getBoolean("darktext", false) ? 0xFF1B1F27 : 0xFFFFFFFF;
    }

    public static Drawable iconOf(Context ctx, ResolveInfo info) {
        return iconOf(ctx, info, tone(ctx));
    }

    public static Drawable iconOf(Context ctx, ResolveInfo info, int tint) {
        String style = iconStyle(ctx, info.activityInfo.packageName);
        if (IconStyles.isBitmapStyle(style)) {
            return IconStyles.make(ctx, info, style, tint);
        }
        if (style.length() > 0) {
            boolean theme = "theme".equals(iconColorMode(ctx, info.activityInfo.packageName));
            return new DotIconDrawable("diamond".equals(style), theme ? tint : appColorOf(ctx, info));
        }
        Drawable d = info.loadIcon(ctx.getPackageManager());
        SharedPreferences p = ctx.getSharedPreferences("tinku", Context.MODE_PRIVATE);
        if (!p.getBoolean("mono", false)) {
            return d;
        }
        if (Build.VERSION.SDK_INT >= 26 && d instanceof AdaptiveIconDrawable) {
            AdaptiveIconDrawable ai = (AdaptiveIconDrawable) d;
            if (Build.VERSION.SDK_INT >= 33) {
                Drawable m = ai.getMonochrome();
                if (m != null) {
                    m = m.mutate();
                    m.setTint(tint);
                    return new InsetDrawable(m, -0.2f);
                }
            }
            Drawable fg = ai.getForeground();
            String key = info.activityInfo.packageName + "/" + info.activityInfo.name;
            if (fg != null && foregroundIsGlyph(key, fg)) {
                Drawable w = fg.mutate();
                w.setTint(tint);
                return new InsetDrawable(w, -0.2f);
            }
        }
        Drawable g = d.mutate();
        ColorMatrix cm = new ColorMatrix();
        cm.setSaturation(0f);
        g.setColorFilter(new ColorMatrixColorFilter(cm));
        return g;
    }

    @Override
    public int getCount() {
        return apps.size();
    }

    @Override
    public Object getItem(int position) {
        return apps.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        if (convertView == null) {
            convertView = LayoutInflater.from(context).inflate(layoutRes, parent, false);
        }

        ResolveInfo info = apps.get(position);
        ImageView icon = convertView.findViewById(R.id.imageViewAppIcon);
        TextView name = convertView.findViewById(R.id.textViewAppName);

        name.setText(labelOf(context, info));
        icon.setImageDrawable(iconOf(context, info, 0xFFFFFFFF));

        return convertView;
    }
}
