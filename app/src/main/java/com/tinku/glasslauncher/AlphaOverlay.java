package com.tinku.glasslauncher;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Dialog;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.ColorDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Alphabet bar ko curve ra bubble drawer ko panel ko mathi (alag window ma) banaune.
 * Yo window thichda chhuidaina (NOT_TOUCHABLE), tesaile touch purano bar le nai paunchha.
 * Bar aafai chhipeko rahancha; thichda yo dekhinchha, chhadepachhi pharkera lukchha.
 */
final class AlphaOverlay {
    private final Activity a;
    private final float density;
    private Dialog dialog;
    private OverlayView view;
    private ValueAnimator anim;
    private boolean active;

    private String[] labels = new String[0];
    private final Paint letterPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bubblePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bubbleText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int letterColor = Color.WHITE;

    private float centerX;
    private float topEff;
    private float step;
    private float pull;
    private float sigma = 4f;
    private float sel;
    private float t;
    private float fingerY;
    private String selLabel = "";
    private float progress;

    AlphaOverlay(Activity a) {
        this.a = a;
        this.density = a.getResources().getDisplayMetrics().density;
        letterPaint.setTextAlign(Paint.Align.CENTER);
        bubblePaint.setColor(0xEE1E1E1E);
        bubbleText.setTextAlign(Paint.Align.CENTER);
        bubbleText.setColor(0xFFB0B0B0);
        bubbleText.setTextSize(28f * a.getResources().getDisplayMetrics().scaledDensity);
    }

    boolean isActive() {
        return active;
    }

    private void ensureDialog() {
        if (dialog != null) return;
        dialog = new Dialog(a, android.R.style.Theme_Translucent_NoTitleBar);
        view = new OverlayView(a);
        dialog.setContentView(view);
        Window w = dialog.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        w.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL);
        w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        dialog.setCancelable(false);
    }

    /** Bar ko letter haru (text, font, rang) padhera dekhaunna suru garne. */
    void begin(LinearLayout bar) {
        if (anim != null) anim.cancel();
        int n = bar.getChildCount();
        labels = new String[n];
        for (int i = 0; i < n; i++) {
            View c = bar.getChildAt(i);
            labels[i] = (c instanceof TextView) ? ((TextView) c).getText().toString() : "";
        }
        if (n > 0 && bar.getChildAt(0) instanceof TextView) {
            TextView c0 = (TextView) bar.getChildAt(0);
            letterPaint.setTypeface(c0.getTypeface());
            letterPaint.setTextSize(c0.getTextSize());
            letterColor = c0.getCurrentTextColor();
            letterPaint.setShadowLayer(4f, 0f, 0f, 0x88000000);
            bubbleText.setTypeface(c0.getTypeface());
        }
        ensureDialog();
        active = true;
        if (!dialog.isShowing()) dialog.show();
        animateTo(1f, 130);
    }

    void update(float centerX, float topEff, float step, float pull, float sigma,
                float sel, float t, float fingerY, String selLabel) {
        this.centerX = centerX;
        this.topEff = topEff;
        this.step = step;
        this.pull = pull;
        this.sigma = sigma;
        this.sel = sel;
        this.t = t;
        this.fingerY = fingerY;
        this.selLabel = selLabel;
        if (view != null) view.invalidate();
    }

    /** Chhadepachhi: letter haru pahilako thau ma pharkera lukchhan. */
    void end() {
        active = false;
        animateTo(0f, 300);
    }

    private void animateTo(float target, long ms) {
        if (anim != null) anim.cancel();
        anim = ValueAnimator.ofFloat(progress, target);
        anim.setDuration(ms);
        if (target == 0f) {
            anim.setInterpolator(new android.view.animation.OvershootInterpolator(1.0f));
        }
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator va) {
                progress = (Float) va.getAnimatedValue();
                if (view != null) view.invalidate();
            }
        });
        final boolean hide = target == 0f;
        anim.addListener(new AnimatorListenerAdapter() {
            private boolean cancelled;

            @Override
            public void onAnimationCancel(Animator animation) {
                cancelled = true;
            }

            @Override
            public void onAnimationEnd(Animator animation) {
                if (hide && !cancelled && !active && dialog != null && dialog.isShowing()) {
                    progress = 0f;
                    dialog.dismiss();
                }
            }
        });
        anim.start();
    }

    private final class OverlayView extends View {
        OverlayView(Activity a) {
            super(a);
        }

        @Override
        protected void onDraw(Canvas c) {
            if (labels.length == 0 || progress <= 0f && !active) return;
            int[] loc = new int[2];
            getLocationOnScreen(loc);
            float p = progress;
            float alpha = Math.max(0f, Math.min(1f, p));
            int a255 = (int) (255 * alpha);

            letterPaint.setColor(letterColor);
            letterPaint.setAlpha(a255);
            Paint.FontMetrics fm = letterPaint.getFontMetrics();
            float baseOff = -(fm.ascent + fm.descent) / 2f;
            for (int i = 0; i < labels.length; i++) {
                float d = i - sel;
                float w = (float) Math.exp(-(d * d) / (2f * sigma * sigma));
                float x = centerX - p * pull * w;
                float y = topEff + (i + 0.5f) * step + p * t;
                c.drawText(labels[i], x - loc[0], y - loc[1] + baseOff, letterPaint);
            }

            // bubble: chuneko letter ko 36dp bayatira, finger ko uchai ma
            float bx = centerX - p * pull - 36f * density;
            float by = Math.max(30f * density, Math.min(
                getResources().getDisplayMetrics().heightPixels - 30f * density, fingerY));
            bubblePaint.setAlpha((int) (0xEE * alpha));
            bubbleText.setAlpha(a255);
            c.drawCircle(bx - loc[0], by - loc[1], 22f * density, bubblePaint);
            Paint.FontMetrics bf = bubbleText.getFontMetrics();
            c.drawText(selLabel, bx - loc[0], by - loc[1] - (bf.ascent + bf.descent) / 2f, bubbleText);
        }
    }
}
