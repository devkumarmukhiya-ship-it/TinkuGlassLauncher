package com.tinku.glasslauncher;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

/** Rang chunne dialog: dherai rang (swatch) + Hue / Saturation / Brightness slider + Auto. */
public class ColorDialog {

    /** color == 0 bhaneko "Auto" (default rang) */
    public interface Callback {
        void onColor(int color);
    }

    private static final int[] PRESETS = {
        0xFFFFFFFF, 0xFF000000, 0xFF9E9E9E, 0xFF607D8B, 0xFF795548, 0xFF6A1B9A,
        0xFFE53935, 0xFFD81B60, 0xFFFF5252, 0xFFFF7043, 0xFFFB8C00, 0xFFFFB300,
        0xFFFDD835, 0xFFC0CA33, 0xFF7CB342, 0xFF43A047, 0xFF00897B, 0xFF00E5FF,
        0xFF00ACC1, 0xFF1E88E5, 0xFF3949AB, 0xFF5E35B1, 0xFFAB47BC, 0xFFF48FB1
    };

    private static int dp(Activity a, int v) {
        return (int) (v * a.getResources().getDisplayMetrics().density);
    }

    /** Dialog banaune (show garne kaam caller ko). */
    public static Dialog create(final Activity a, String title, int current, final Callback cb) {
        final Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);

        final float[] hsv = new float[3];
        Color.colorToHSV(current == 0 ? Color.WHITE : current, hsv);

        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(a, 16), dp(a, 18), dp(a, 16), dp(a, 16));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFFF1F1F1);
        bg.setCornerRadius(dp(a, 24));
        box.setBackground(bg);

        TextView t = new TextView(a);
        t.setText(title);
        t.setTextSize(20);
        t.setTextColor(0xFF111111);
        t.setPadding(dp(a, 6), 0, 0, dp(a, 10));
        box.addView(t);

        // preview + hex
        LinearLayout pr = new LinearLayout(a);
        pr.setOrientation(LinearLayout.HORIZONTAL);
        pr.setGravity(Gravity.CENTER_VERTICAL);
        final View preview = new View(a);
        final GradientDrawable pg = new GradientDrawable();
        pg.setCornerRadius(dp(a, 12));
        pg.setStroke(dp(a, 2), 0x33000000);
        preview.setBackground(pg);
        pr.addView(preview, new LinearLayout.LayoutParams(dp(a, 84), dp(a, 44)));
        final TextView hex = new TextView(a);
        hex.setTextSize(16);
        hex.setTextColor(0xFF333333);
        hex.setPadding(dp(a, 14), 0, 0, 0);
        pr.addView(hex);
        box.addView(pr);

        // seekbars (Hue / Saturation / Brightness)
        final SeekBar sbH = new SeekBar(a);
        final SeekBar sbS = new SeekBar(a);
        final SeekBar sbV = new SeekBar(a);
        sbH.setMax(360);
        sbS.setMax(100);
        sbV.setMax(100);

        final Runnable refresh = new Runnable() {
            @Override
            public void run() {
                int c = Color.HSVToColor(hsv);
                pg.setColor(c);
                hex.setText(String.format("#%06X", c & 0xFFFFFF));
            }
        };
        final boolean[] busy = { false };
        SeekBar.OnSeekBarChangeListener ch = new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                if (!fromUser || busy[0]) return;
                hsv[0] = sbH.getProgress();
                hsv[1] = sbS.getProgress() / 100f;
                hsv[2] = sbV.getProgress() / 100f;
                refresh.run();
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
            }
        };
        sbH.setOnSeekBarChangeListener(ch);
        sbS.setOnSeekBarChangeListener(ch);
        sbV.setOnSeekBarChangeListener(ch);

        final Runnable sync = new Runnable() {
            @Override
            public void run() {
                busy[0] = true;
                sbH.setProgress(Math.round(hsv[0]));
                sbS.setProgress(Math.round(hsv[1] * 100f));
                sbV.setProgress(Math.round(hsv[2] * 100f));
                busy[0] = false;
                refresh.run();
            }
        };

        // Hue ko tala indradhanush
        GradientDrawable rainbow = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
            new int[] { 0xFFFF0000, 0xFFFFFF00, 0xFF00FF00, 0xFF00FFFF, 0xFF0000FF, 0xFFFF00FF, 0xFFFF0000 });
        rainbow.setCornerRadius(dp(a, 8));
        sbH.setProgressDrawable(new ColorDrawable(Color.TRANSPARENT));
        sbH.setBackground(rainbow);
        sbH.setPadding(dp(a, 14), dp(a, 8), dp(a, 14), dp(a, 8));

        addLabel(a, box, "Colour (hue)");
        box.addView(sbH, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 34)));
        addLabel(a, box, "Light  /  Pale");
        box.addView(sbS, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addLabel(a, box, "Dark  /  Bright");
        box.addView(sbV, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // swatches
        TextView sl = new TextView(a);
        sl.setText("Quick colours");
        sl.setTextSize(13);
        sl.setTextColor(0xFF666666);
        sl.setPadding(dp(a, 6), dp(a, 12), 0, dp(a, 2));
        box.addView(sl);
        LinearLayout row = null;
        for (int i = 0; i < PRESETS.length; i++) {
            if (i % 6 == 0) {
                row = new LinearLayout(a);
                row.setOrientation(LinearLayout.HORIZONTAL);
                box.addView(row);
            }
            final int c = PRESETS[i];
            View sw = new View(a);
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(c);
            g.setStroke(dp(a, 2), 0x33000000);
            sw.setBackground(g);
            sw.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Color.colorToHSV(c, hsv);
                    sync.run();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(a, 40), dp(a, 40));
            lp.setMargins(dp(a, 6), dp(a, 5), dp(a, 6), dp(a, 5));
            row.addView(sw, lp);
        }

        // buttons
        LinearLayout btns = new LinearLayout(a);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        btns.setGravity(Gravity.CENTER_VERTICAL);
        btns.setPadding(0, dp(a, 14), 0, 0);
        TextView auto = button(a, "Auto", 0xFF00695C, 0xFFD7E8E5);
        auto.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                d.dismiss();
                cb.onColor(0);
            }
        });
        TextView cancel = button(a, "Cancel", 0xFF444444, 0xFFE0E0E0);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                d.dismiss();
            }
        });
        TextView ok = button(a, "OK", 0xFFFFFFFF, 0xFF00695C);
        ok.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                d.dismiss();
                cb.onColor(Color.HSVToColor(hsv) | 0xFF000000);
            }
        });
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        bl.setMargins(dp(a, 3), 0, dp(a, 3), 0);
        btns.addView(auto, bl);
        btns.addView(cancel, bl);
        btns.addView(ok, bl);
        box.addView(btns);

        android.widget.ScrollView sv = new android.widget.ScrollView(a);
        sv.addView(box);
        d.setContentView(sv);
        Window w = d.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        sync.run();
        return d;
    }

    private static void addLabel(Activity a, LinearLayout box, String s) {
        TextView t = new TextView(a);
        t.setText(s);
        t.setTextSize(13);
        t.setTextColor(0xFF666666);
        t.setPadding(dp(a, 6), dp(a, 10), 0, dp(a, 2));
        box.addView(t);
    }

    private static TextView button(Activity a, String text, int fg, int bgc) {
        TextView b = new TextView(a);
        b.setText(text);
        b.setTextSize(15);
        b.setTextColor(fg);
        b.setGravity(Gravity.CENTER);
        b.setPadding(0, dp(a, 12), 0, dp(a, 12));
        GradientDrawable g = new GradientDrawable();
        g.setColor(bgc);
        g.setCornerRadius(dp(a, 20));
        b.setBackground(g);
        return b;
    }
}
