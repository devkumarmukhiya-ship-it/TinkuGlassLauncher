package com.tinku.glasslauncher;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ScrollView;

/**
 * Tala bata uthne dark sheet.
 *  - peek < 1: suru ma tala ko kehi bhag matra dekhinchha; mathi tanda (scroll up) pura khulchha.
 *  - tala tanda (scroll down), Back thichda, ya mathi ko khali thau thichda: onBack ma jancha
 *    (onBack null bhaye matra band hunchha).
 */
final class SheetDialog extends Dialog {
    private static final int BG = 0xFF121212;

    private final Activity act;
    private final Runnable onBack;
    private final ScrollView scroll;
    private final FrameLayout sheet;
    private final FrameLayout root;
    private final int expandedH;
    private final int collapsedTy;
    private final int slop;
    private float downRawY;
    private float startTy;
    private boolean dragging;
    private boolean outsideDown;
    private boolean closing;
    private VelocityTracker vt;

    SheetDialog(Activity a, View content, float peek, Runnable onBack, boolean keyboard) {
        super(a, android.R.style.Theme_Translucent_NoTitleBar);
        this.act = a;
        this.onBack = onBack;
        this.slop = ViewConfiguration.get(a).getScaledTouchSlop();

        DisplayMetrics dm = a.getResources().getDisplayMetrics();
        content.measure(View.MeasureSpec.makeMeasureSpec(dm.widthPixels, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int contentH = content.getMeasuredHeight();
        int maxH = (int) (dm.heightPixels * 0.92f);
        expandedH = Math.min(contentH, maxH);
        int peekH = (int) (dm.heightPixels * peek);
        collapsedTy = (peek >= 1f || expandedH <= peekH) ? 0 : expandedH - peekH;

        scroll = new ScrollView(a);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.addView(content);

        sheet = new FrameLayout(a);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(BG);
        float r = 28 * dm.density;
        bg.setCornerRadii(new float[] { r, r, r, r, 0, 0, 0, 0 });
        sheet.setBackground(bg);
        sheet.addView(scroll, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        root = new FrameLayout(a) {
            @Override
            public boolean onInterceptTouchEvent(MotionEvent e) {
                return handleIntercept(e);
            }

            @Override
            public boolean onTouchEvent(MotionEvent e) {
                return handleTouch(e);
            }
        };
        root.setBackgroundColor(0x77000000);
        root.addView(sheet, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, expandedH, Gravity.BOTTOM));

        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setContentView(root);
        Window w = getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        if (keyboard) {
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        }
        setCanceledOnTouchOutside(false);
    }

    /** Sheet kholne (tala bata mathi aaune animation sanga). */
    void open() {
        show();
        FontKit.apply(act, getWindow().getDecorView(), FontKit.ALL);
        sheet.setTranslationY(expandedH);
        sheet.animate().translationY(collapsedTy).setDuration(220).start();
    }

    /** Pachhadi (parent) ma jane; parent chhaina bhane matra band. */
    void back() {
        if (closing) return;
        closing = true;
        sheet.animate().translationY(expandedH).setDuration(160).withEndAction(new Runnable() {
            @Override
            public void run() {
                dismiss();
                if (onBack != null) onBack.run();
            }
        }).start();
    }

    @Override
    public void onBackPressed() {
        back();
    }

    private void track(MotionEvent e) {
        if (vt == null) vt = VelocityTracker.obtain();
        vt.addMovement(e);
    }

    private boolean handleIntercept(MotionEvent e) {
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            if (vt != null) vt.recycle();
            vt = null;
            track(e);
            downRawY = e.getRawY();
            startTy = sheet.getTranslationY();
            dragging = false;
            float sheetTop = root.getHeight() - expandedH + sheet.getTranslationY();
            outsideDown = e.getY() < sheetTop;
            return outsideDown;
        }
        track(e);
        if (action == MotionEvent.ACTION_MOVE && !dragging) {
            float dy = e.getRawY() - downRawY;
            if (Math.abs(dy) > slop) {
                boolean collapsedNow = sheet.getTranslationY() > 1f;
                if (collapsedNow || (dy > 0 && scroll.getScrollY() == 0)) {
                    dragging = true;
                    downRawY = e.getRawY();
                    startTy = sheet.getTranslationY();
                    return true;
                }
            }
        }
        return false;
    }

    private boolean handleTouch(MotionEvent e) {
        int action = e.getActionMasked();
        track(e);
        if (action == MotionEvent.ACTION_MOVE) {
            if (dragging) {
                float ty = startTy + (e.getRawY() - downRawY);
                ty = Math.max(0f, Math.min((float) expandedH, ty));
                sheet.setTranslationY(ty);
            }
            return true;
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            if (dragging) {
                settle();
            } else if (outsideDown && action == MotionEvent.ACTION_UP
                && Math.abs(e.getRawY() - downRawY) < slop) {
                back();
            }
            dragging = false;
            outsideDown = false;
        }
        return true;
    }

    private void settle() {
        float vy = 0f;
        if (vt != null) {
            vt.computeCurrentVelocity(1000);
            vy = vt.getYVelocity();
        }
        float ty = sheet.getTranslationY();
        float dismissLine = collapsedTy + (expandedH - collapsedTy) * 0.45f;
        float target;
        if (vy > 1800f) {
            if (collapsedTy > 0 && ty < collapsedTy - 8 * act.getResources().getDisplayMetrics().density) {
                target = collapsedTy;
            } else {
                back();
                return;
            }
        } else if (vy < -1800f) {
            target = 0f;
        } else if (ty > dismissLine) {
            back();
            return;
        } else if (collapsedTy > 0 && ty > collapsedTy / 2f) {
            target = collapsedTy;
        } else {
            target = 0f;
        }
        sheet.animate().translationY(target).setDuration(180).start();
    }
}
